package nl.timon.aispeler;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import java.util.*;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;

/** Echte Minecraft-client: de AI bedient kisten, shulkers en de werkbank met zijn virtuele handen.
 * Starten met tools/clienttest/all.sh (zie docs/CLIENTTEST.md). */
public class ClientTests implements FabricClientGameTest {
    static volatile net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext DS;
    static volatile net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection CONN;
    static final List<String> results = new ArrayList<>();
    @Override public void runTest(ClientGameTestContext ctx) {
        boolean server = Boolean.getBoolean("aispeler.server");
        try {
            if (server) {
                var props = new Properties();
                props.setProperty("level-type", "minecraft:flat");
                props.setProperty("gamemode", "survival");
                props.setProperty("difficulty", "peaceful");
                props.setProperty("online-mode", "false");
                props.setProperty("spawn-protection", "0");
                props.setProperty("view-distance", "6");
                props.setProperty("white-list", "false");
                props.setProperty("enforce-whitelist", "false");
                try (var ds = ctx.worldBuilder().createServer(props)) {
                    DS = ds; CONN = ds.connect();
                    try {
                        CONN.waitForChunksRender();
                        say(ctx, "@ai server toestaan");
                        run(ctx, ds);
                    } finally { if (CONN != null) CONN.close(); }
                }
            } else {
                try (TestSingleplayerContext sp = ctx.worldBuilder().adjustSettings(s -> {
                        s.setGameMode(net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode.SURVIVAL);
                        s.setWorldType(s.getNormalPresetList().stream().filter(p -> p.preset() != null && p.preset().is(net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT)).findFirst().orElse(s.getWorldType()));
                    }).create()) {
                    run(ctx, sp.getServer());
                }
            }
        } finally {
            System.out.println("CLIENTTEST RESULTATEN (" + (server ? "server, vertraging " + Integer.getInteger("aispeler.lag", 0) + " ms" : "singleplayer") + "):");
            for (var r : results) System.out.println("CLIENTTEST " + r);
        }
    }
    static void run(ClientGameTestContext ctx, TestServerContext srv) {
        for (String cmd : List.of("gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule doMobSpawning false", "difficulty peaceful", "time set day"))
            srv.runCommand(cmd);
        ctx.waitTicks(100);
        String onlyS = System.getProperty("aispeler.test", "");
        var only = onlyS.isEmpty() ? Set.<String>of() : Set.of(onlyS.split(","));
        if (only.isEmpty() || only.contains("craft")) craft(ctx, srv);
        if (only.isEmpty() || only.contains("shulker")) intoShulker(ctx, srv);
        if (only.isEmpty() || only.contains("keten")) chain(ctx, srv);
        if (only.contains("pumpkin")) pumpkin(ctx, srv);
        Scenarios.run(ctx, srv, onlyS);
    }

    static String player(ClientGameTestContext ctx) { return ctx.computeOnClient(c -> c.player.getName().getString()); }
    static void cmd(TestServerContext sp, String s) { sp.runCommand(s); }
    static int count(ClientGameTestContext ctx, String id) {
        return ctx.computeOnClient(c -> { int n = 0; for (ItemStack s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty() && Workbench.id(s).equals("minecraft:" + id)) n += s.getCount(); return n; });
    }
    static void say(ClientGameTestContext ctx, String text) { ctx.runOnClient(c -> c.player.connection.sendChat(text)); }
    static Object brain() throws Exception {
        var f = AiSpeler.class.getDeclaredField("self"); f.setAccessible(true); var ai = f.get(null);
        var b = AiSpeler.class.getDeclaredField("brain"); b.setAccessible(true); return b.get(ai);
    }
    static boolean idle(Minecraft c) {
        try { var b = (Brain) brain(); return b.plan() == null || b.paused() || b.waitingHelp(); } catch (Exception e) { throw new RuntimeException(e); }
    }
    /** Wacht tot de AI klaar is (of pauzeert / om hulp vraagt), maximaal t tikken. */
    static void untilIdle(ClientGameTestContext ctx, int t) {
        ctx.waitTicks(10);
        int shot = Integer.getInteger("aispeler.shots", 0), n = 0;
        if (shot <= 0) ctx.waitFor(ClientTests::idle, t);
        else for (int done = 0; ; done += 20 * shot) {
            if (done >= t) throw new AssertionError("AI werd niet klaar binnen " + t / 20 + " s");
            try { ctx.waitFor(ClientTests::idle, 20 * shot); break; }
            catch (AssertionError e) { ctx.takeScreenshot("bezig-" + (n++)); }
        }
        ctx.waitTicks(10);
    }
    /** Als speler (niet de AI) een kist openen en weer sluiten. */
    static void open(ClientGameTestContext ctx, int x, int y, int z) {
        ctx.runOnClient(c -> c.gameMode.useItemOn(c.player, net.minecraft.world.InteractionHand.MAIN_HAND,
            new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(new net.minecraft.core.BlockPos(x, y, z)), net.minecraft.core.Direction.UP, new net.minecraft.core.BlockPos(x, y, z), false)));
        try { ctx.waitFor(c -> c.player.containerMenu != c.player.inventoryMenu, 100); }
        catch (AssertionError e) { log("kist " + x + "," + y + "," + z + " ging niet open voor de speler"); ctx.takeScreenshot("open-mislukt-" + x + "_" + y + "_" + z); return; }
        ctx.waitTicks(25);
        ctx.runOnClient(c -> { if (c.player.containerMenu != c.player.inventoryMenu) c.player.closeContainer(); });
        ctx.waitTicks(10);
        boolean known; try { known = memory().chestAt(OW, x, y, z) != null; } catch (Exception e) { throw new RuntimeException(e); }
        if (!known) log("kist " + x + "," + y + "," + z + " is na openen niet bekend bij de AI");
    }
    static void check(boolean ok, String what) { results.add((ok ? "OK    " : "FOUT  ") + what); System.out.println("CLIENTTEST " + (ok ? "OK " : "FOUT ") + what); }

    static Memory memory() throws Exception {
        var f = AiSpeler.class.getDeclaredField("self"); f.setAccessible(true); var ai = f.get(null);
        var m = AiSpeler.class.getDeclaredField("memory"); m.setAccessible(true); return (Memory) m.get(ai);
    }
    static final String OW = "minecraft:overworld";
    static void tp(ClientGameTestContext ctx, TestServerContext sp, double x, double y, double z) { cmd(sp, "tp " + player(ctx) + " " + x + " " + y + " " + z + " 0 30"); ctx.waitTicks(20); }
    /** Inhoud van een container in de wereld (op de server), als item → aantal; shulkers tellen ook mee met hun inhoud als "x@shulker". */
    static Map<String, Integer> contents(TestServerContext sp, int x, int y, int z) {
        return sp.computeOnServer(s -> {
            var out = new TreeMap<String, Integer>();
            var be = s.overworld().getBlockEntity(new net.minecraft.core.BlockPos(x, y, z));
            if (be instanceof net.minecraft.world.Container ct) for (int i = 0; i < ct.getContainerSize(); i++) {
                var st = ct.getItem(i); if (st.isEmpty()) continue;
                out.merge(Workbench.id(st), st.getCount(), Integer::sum);
                var cc = st.get(net.minecraft.core.component.DataComponents.CONTAINER);
                if (cc != null) cc.nonEmptyItemCopyStream().forEach(q -> out.merge(Workbench.id(q) + "@shulker", q.getCount(), Integer::sum));
            }
            return out;
        });
    }
    /** Een stuk wereld laden (forceload) en er heen gaan, zodat commando's daar werken en de client het ziet. */
    static void area(ClientGameTestContext ctx, TestServerContext sp, int x, int z, int r) {
        cmd(sp, "forceload add " + (x - r) + " " + (z - r) + " " + (x + r) + " " + (z + r));
        tp(ctx, sp, x + .5, -61, z + .5);
        ctx.waitTicks(80);
    }
    static int inv(ClientGameTestContext ctx, String id) { return count(ctx, id); }
    static void log(String s) { System.out.println("CLIENTTEST info " + s); }

    // ---------------------------------------------------------------- in een shulker met een nummer
    static void intoShulker(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 100;
        area(ctx, sp, X, 0, 16);
        cmd(sp, "fill " + (X - 8) + " -61 -8 " + (X + 8) + " -55 8 air"); cmd(sp, "fill " + (X - 8) + " -62 -8 " + (X + 8) + " -62 8 grass_block");
        cmd(sp, "setblock " + (X + 2) + " -61 3 chest");
        cmd(sp, "item replace block " + (X + 2) + " -61 3 container.0 with oak_log 16");
        cmd(sp, "setblock " + (X + 3) + " -61 3 crafting_table");
        cmd(sp, "setblock " + (X - 3) + " -61 2 red_shulker_box");
        cmd(sp, "item replace block " + (X - 3) + " -61 2 container.0 with dirt 1");
        tp(ctx, sp, X + .5, -61, .5);
        open(ctx, X + 2, -61, 3); open(ctx, X - 3, -61, 2);
        String id;
        try { var r = memory().shulkerAt(OW, X - 3, -61, 2); id = r == null ? null : r.id(); } catch (Exception e) { throw new RuntimeException(e); }
        check(id != null, "neergezette shulker met inhoud kreeg een ID: " + id);
        if (id == null) return;
        say(ctx, "@ai craft 4 chests en doe ze in shulker " + id);
        untilIdle(ctx, 20 * 120);
        ctx.takeScreenshot("in-shulker");
        var in = contents(sp, X - 3, -61, 2);
        check(in.getOrDefault("minecraft:chest", 0) >= 4, "craft 4 chests en doe ze in shulker " + id + ": shulker bevat " + in);
        check(ctx.computeOnClient(c -> c.gui.screen() == null), "menu dicht na in shulker doen");
    }

    // ---------------------------------------------------------------- de hele keten
    static void chain(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 200;
        area(ctx, sp, X, 0, 40);
        cmd(sp, "fill " + (X - 30) + " -61 -30 " + (X + 30) + " -50 30 air"); cmd(sp, "fill " + (X - 30) + " -62 -30 " + (X + 30) + " -62 30 grass_block");
        // Voorraad verspreid: hout dichtbij, keien verder weg, ijzer in een shulker in een kist, lege shulkers in een kist.
        cmd(sp, "setblock " + (X + 4) + " -61 0 chest");
        cmd(sp, "item replace block " + (X + 4) + " -61 0 container.0 with oak_log 32");
        cmd(sp, "setblock " + (X - 18) + " -61 12 chest");
        cmd(sp, "item replace block " + (X - 18) + " -61 12 container.0 with cobblestone 64");
        cmd(sp, "setblock " + (X + 15) + " -61 -14 chest");
        cmd(sp, "item replace block " + (X + 15) + " -61 -14 container.0 with blue_shulker_box[container=[{slot:0,item:{id:\"minecraft:iron_ingot\",count:20}},{slot:1,item:{id:\"minecraft:redstone\",count:12}}]]");
        cmd(sp, "setblock " + (X - 6) + " -61 -6 chest");
        cmd(sp, "item replace block " + (X - 6) + " -61 -6 container.0 with white_shulker_box");
        cmd(sp, "item replace block " + (X - 6) + " -61 -6 container.1 with white_shulker_box");
        cmd(sp, "setblock " + (X + 2) + " -61 4 crafting_table");
        cmd(sp, "setblock " + (X + 22) + " -61 20 chest");
        tp(ctx, sp, X + .5, -61, .5);
        for (int[] q : new int[][] { { X + 4, -61, 0 }, { X - 18, -61, 12 }, { X + 15, -61, -14 }, { X - 6, -61, -6 }, { X + 22, -61, 20 } }) { tp(ctx, sp, q[0] + .5, -61, q[2] - 1.5); open(ctx, q[0], q[1], q[2]); }
        try { memory().label(OW, X + 22, -61, 20, "bouw"); } catch (Exception e) { throw new RuntimeException(e); }
        tp(ctx, sp, X + .5, -61, .5);
        var want = new LinkedHashMap<String, Integer>();
        want.put("minecraft:chest", 6); want.put("minecraft:oak_planks", 20); want.put("minecraft:stick", 8);
        want.put("minecraft:cobblestone_slab", 12); want.put("minecraft:piston", 2); want.put("minecraft:iron_bars", 16);
        ClientMods.testMaterials = new ClientMods.Materials("test", want, false);
        say(ctx, "@ai haal en craft al deze items van deze schematic met de naam test stop alles in shulkerboxes en stop alle shulker boxes in de kist met tag bouw");
        ctx.waitTicks(40);
        // Risico-plan: bevestigen.
        say(ctx, "@ai ja");
        untilIdle(ctx, 20 * 600);
        ctx.takeScreenshot("keten");
        var box = contents(sp, X + 22, -61, 20);
        log("kist opslag: " + box);
        boolean all = true;
        for (var e : want.entrySet()) if (box.getOrDefault(e.getKey() + "@shulker", 0) < e.getValue()) { all = false; check(false, "keten: " + e.getKey() + " " + box.getOrDefault(e.getKey() + "@shulker", 0) + " van " + e.getValue() + " in shulkers in de kist bouw"); }
        check(all, "keten: alle materialen in shulkers in de kist met label bouw");
        check(ctx.computeOnClient(c -> c.gui.screen() == null), "keten: menu dicht aan het eind");
        var src = contents(sp, X + 15, -61, -14);
        try { var mc = memory().chestAt(OW, X + 15, -61, -14); log("geheugen van de ijzerkist: " + (mc == null ? "onbekend" : mc.items())); } catch (Exception e) { }
        check(src.getOrDefault("minecraft:blue_shulker_box", 0) == 1, "keten: de shulker met ijzer is terug in zijn kist: " + src);
        check(count(ctx, "white_shulker_box") == 0 && count(ctx, "blue_shulker_box") == 0, "keten: geen shulkers van de opdracht meer in de inventaris");
        ClientMods.testMaterials = null;
    }

    static final Path SCHEMS = Path.of(System.getProperty("aispeler.schems", "/tmp/schem"));
    static void item(TestServerContext sp, int x, int y, int z, int slot, String what) { cmd(sp, "item replace block " + x + " " + y + " " + z + " container." + slot + " with " + what); }
    static void chestWith(TestServerContext sp, int x, int y, int z, String... items) {
        cmd(sp, "setblock " + x + " " + y + " " + z + " chest");
        for (int i = 0; i < items.length; i++) item(sp, x, y, z, i, items[i]);
    }
    static String shulkerWith(String color, String... items) {
        var b = new StringBuilder(color + "_shulker_box[container=[");
        for (int i = 0; i < items.length; i++) { var p = items[i].split(" "); if (i > 0) b.append(','); b.append("{slot:").append(i).append(",item:{id:\"minecraft:").append(p[0]).append("\",count:").append(p.length > 1 ? p[1] : "1").append("}}"); }
        return b.append("]]").toString();
    }
    /** Jouw smelter neerzetten (uit de schematic), alle furnaces en de hoppers aan de zijkant vol brown carpet, en de
     * invoer- en uitvoerkist een label geven. Geeft de plek van de hoek terug. */
    static void smelter(ClientGameTestContext ctx, TestServerContext sp, BlockPos at) {
        Schem sm;
        try { sm = Schem.read(SCHEMS.resolve("smelter.litematic")); } catch (Exception e) { throw new RuntimeException(e); }
        sp.runOnServer(s -> sm.paste(s.overworld(), at));
        ctx.waitTicks(20);
        int furnaces = 0, hoppers = 0;
        for (int i = 0; i < sm.pos.size(); i++) {
            var st = sm.state.get(i); var q = at.offset(sm.pos.get(i));
            if (st.is(net.minecraft.world.level.block.Blocks.FURNACE)) { item(sp, q.getX(), q.getY(), q.getZ(), 1, "brown_carpet 64"); furnaces++; }
            if (st.is(net.minecraft.world.level.block.Blocks.HOPPER)) {
                var f = st.getValue(net.minecraft.world.level.block.HopperBlock.FACING);
                if (f.getAxis().isHorizontal()) {
                    var target = at.offset(sm.pos.get(i).relative(f));
                    int ti = sm.pos.indexOf(sm.pos.get(i).relative(f));
                    if (ti >= 0 && sm.state.get(ti).is(net.minecraft.world.level.block.Blocks.FURNACE)) { for (int k = 0; k < 5; k++) item(sp, q.getX(), q.getY(), q.getZ(), k, "brown_carpet 64"); hoppers++; }
                }
            }
        }
        // De vergrendeling van de hoppers hangt aan een schakeling die in mijn kopie stil blijft staan (bij jou loopt die via de
        // rest van je opstelling). Voor de test haal ik de 8 fakkels weg die de toevoer dan op slot houden.
        int torches = 0;
        if (!Boolean.getBoolean("aispeler.smelterOrigineel")) for (int i = 0; i < sm.pos.size(); i++)
            if (sm.state.get(i).is(net.minecraft.world.level.block.Blocks.REDSTONE_WALL_TORCH)) { var q = at.offset(sm.pos.get(i)); cmd(sp, "setblock " + q.getX() + " " + q.getY() + " " + q.getZ() + " air"); torches++; }
        if (torches > 0) log("smelter: " + torches + " fakkels weggehaald (vergrendeling)");
        for (int i = 0; i < sm.entityIds.size(); i++) {
            var e = sm.entityPos.get(i);
            cmd(sp, "summon " + sm.entityIds.get(i) + " " + (at.getX() + e[0]) + " " + (at.getY() + e[1]) + " " + (at.getZ() + e[2]));
        }
        log("smelter neergezet bij " + at.toShortString() + ": " + sm.entityIds.size() + " entiteiten, " + furnaces + " furnaces en " + hoppers + " hoppers vol brown carpet");
    }

    // ---------------------------------------------------------------- jouw schematic, met de voorraad verspreid
    static void pumpkin(ClientGameTestContext ctx, TestServerContext sp) {
        // Superflat: gras op -61, dus alles staat vanaf -60 op de grond.
        int X = 400, Y = -60;
        area(ctx, sp, X + 20, 0, 80);
        var sm = new BlockPos(X + 40, Y, 0);
        smelter(ctx, sp, sm);
        // Een vloertje voor de invoerkist (5 hoog) met een trap van de zijkant, zodat de uitvoerkist eronder vrij blijft.
        cmd(sp, "fill " + (sm.getX() + 12) + " " + (Y + 4) + " " + (sm.getZ() - 1) + " " + (sm.getX() + 17) + " " + (Y + 4) + " " + sm.getZ() + " stone");
        for (int s = 0; s < 5; s++) cmd(sp, "fill " + (sm.getX() + 7 + s) + " " + Y + " " + (sm.getZ() - 1) + " " + (sm.getX() + 7 + s) + " " + (Y + s) + " " + (sm.getZ() - 1) + " stone");
        // Voorraad:
        chestWith(sp, X + 8, Y, 3, "oak_log 16", "birch_log 32", "cobblestone 64", "cobblestone 64", "iron_ingot 64", "iron_ingot 32", "redstone 64", "gold_ingot 16", "string 16", "slime_ball 16");
        // Een hutje met een deur, met een kist erin.
        cmd(sp, "fill " + (X - 25) + " " + Y + " 8 " + (X - 21) + " " + (Y + 3) + " 12 oak_planks hollow");
        cmd(sp, "setblock " + (X - 21) + " " + Y + " 10 oak_door[facing=west,half=lower]");
        cmd(sp, "setblock " + (X - 21) + " " + (Y + 1) + " 10 oak_door[facing=west,half=upper]");
        chestWith(sp, X - 24, Y, 10, "quartz 64", "quartz 64", "bamboo 32", "brick 16", "stone 32", "sand 64", "netherrack 64");
        // Hoog op een platform (4 hoog) met een trap.
        cmd(sp, "fill " + (X + 2) + " " + Y + " -22 " + (X + 6) + " " + (Y + 3) + " -18 stone");
        for (int s = 0; s < 4; s++) cmd(sp, "fill " + (X + 3) + " " + Y + " " + (-17 + 3 - s) + " " + (X + 3) + " " + (Y + s) + " " + (-17 + 3 - s) + " stone");
        chestWith(sp, X + 4, Y + 4, -20, "warped_stem 8", "coal 16", "bone_meal 16", "oak_log 8", "nether_brick 64", "nether_brick 64", "nether_brick 64", "nether_brick 64", "nether_brick 64", "nether_brick 64");
        // Over water: een kanaal van 3 breed.
        cmd(sp, "fill " + (X - 12) + " " + (Y - 1) + " -30 " + (X - 10) + " " + (Y - 1) + " 30 water");
        chestWith(sp, X - 18, Y, -6, "dirt 64", "moss_block 4", "packed_ice 4", "blue_ice 4", "soul_sand 4", "sand 32", "netherrack 64", "netherrack 64");
        // Shulker in een kist: dingen die niet te maken zijn.
        chestWith(sp, X + 15, Y, -12, shulkerWith("blue", "wither_rose 30", "powder_snow_bucket 1", "wither_skeleton_skull 1", "soul_sand 2"));
        // Lege shulkers om te vullen, en de kist met label waar ze aan het eind in moeten.
        chestWith(sp, X - 6, Y, -6, "white_shulker_box", "white_shulker_box", "white_shulker_box", "white_shulker_box", "white_shulker_box", "white_shulker_box");
        cmd(sp, "setblock " + (X + 30) + " " + Y + " 30 chest[type=left,facing=north]");
        cmd(sp, "setblock " + (X + 31) + " " + Y + " 30 chest[type=right,facing=north]");
        cmd(sp, "setblock " + (X + 2) + " " + Y + " 4 crafting_table");
        // Bomen om te hakken.
        for (int t = 0; t < 4; t++) cmd(sp, "place feature minecraft:oak " + (X - 30 + t * 5) + " " + Y + " -30");
        // Jouw shulker met wither roses in je inventaris (zoals bij jou).
        cmd(sp, "give " + player(ctx) + " " + shulkerWith("purple", "wither_rose 64", "wither_rose 64"));
        ctx.waitTicks(40);
        // Je opent de kisten een keer, dan kent de AI ze.
        int[][] known = { { X + 8, Y, 3 }, { X - 24, Y, 10 }, { X + 4, Y + 4, -20 }, { X - 18, Y, -6 }, { X + 15, Y, -12 }, { X - 6, Y, -6 }, { X + 30, Y, 30 },
            { sm.getX() + 14, Y + 5, sm.getZ() + 1 }, { sm.getX() + 14, Y, sm.getZ() + 1 } };
        for (var q : known) { tp(ctx, sp, q[0] + .5, q[1] + 1.5, q[2] - 1.5); cmd(sp, "fill " + q[0] + " " + (q[1] + 1) + " " + (q[2] - 2) + " " + q[0] + " " + (q[1] + 2) + " " + (q[2] - 1) + " air"); open(ctx, q[0], q[1], q[2]); }
        try {
            var m = memory();
            m.label(OW, X + 30, Y, 30, "pumpkin");
            for (int dx : new int[] { 14, 15 }) { m.label(OW, sm.getX() + dx, Y + 5, sm.getZ() + 1, "smelter invoer"); m.label(OW, sm.getX() + dx, Y, sm.getZ() + 1, "smelter uitvoer"); }
        } catch (Exception e) { throw new RuntimeException(e); }
        if (Boolean.getBoolean("aispeler.smeltertest")) {
            item(sp, sm.getX() + 14, Y + 5, sm.getZ() + 1, 0, "sand 16");
            ctx.waitTicks(20 * 30);
            var out = contents(sp, sm.getX() + 14, Y, sm.getZ() + 1); var out2 = contents(sp, sm.getX() + 15, Y, sm.getZ() + 1);
            for (int t = 0; t < 3; t++) {
                var where = sp.computeOnServer(sv -> {
                    var w = new TreeMap<String, Integer>(); var lv = sv.overworld();
                    for (var q : BlockPos.betweenClosed(sm.offset(-1, -1, -1), sm.offset(30, 14, 37))) {
                        if (lv.getBlockEntity(q) instanceof net.minecraft.world.Container ct) for (int i = 0; i < ct.getContainerSize(); i++) {
                            var st = ct.getItem(i); String id = Workbench.id(st);
                            if (id.endsWith("sand") || id.endsWith("glass")) w.merge(lv.getBlockState(q).toString().replace("Block{minecraft:", "").replace("}", "") + "@" + q.subtract(sm).toShortString() + ":" + id, st.getCount(), Integer::sum);
                        }
                    }
                    for (var e : lv.getEntitiesOfClass(net.minecraft.world.entity.vehicle.minecart.MinecartHopper.class, new net.minecraft.world.phys.AABB(sm).inflate(40))) w.put("minecart@" + e.blockPosition().subtract(sm).toShortString() + ":" + e.getItem(0), 1);
                    return w;
                });
                log("smeltertest na " + (30 + t * 15) + " s: " + where);
                ctx.waitTicks(20 * 15);
            }
            log("smeltertest: 16 zand erin, na 30 s in de uitvoer " + out + " " + out2 + ", invoer nog " + contents(sp, sm.getX() + 14, Y + 5, sm.getZ() + 1));
        }
        tp(ctx, sp, X + .5, Y, .5);
        Map<String, Integer> want;
        try { var sch = Schem.read(SCHEMS.resolve("p.litematic")); want = sch.materials(); } catch (Exception e) { throw new RuntimeException(e); }
        int div = Integer.getInteger("aispeler.deel", 32);
        var scaled = new LinkedHashMap<String, Integer>();
        want.forEach((k, v) -> scaled.put(k, Math.max(1, v / div)));
        log("materialenlijst (1/" + div + "): " + scaled);
        ClientMods.testMaterials = new ClientMods.Materials("Pumpkin_Dispensing_Variant", scaled, false);
        ctx.takeScreenshot("pumpkin-start");
        say(ctx, "@ai haal en craft al deze items van deze schemetic met de naam Pumpkin_Dispensing_Variant stop alles in shulkerboxes en stop alle shulker boxes in de kist met tag pumpkin");
        ctx.waitTicks(60);
        say(ctx, "@ai ja");
        untilIdle(ctx, 20 * 60 * Integer.getInteger("aispeler.minuten", 25));
        ctx.takeScreenshot("pumpkin-eind");
        var box = contents(sp, X + 30, Y, 30); var box2 = contents(sp, X + 31, Y, 30);
        box2.forEach((k, v) -> box.merge(k, v, Integer::sum));
        log("kist pumpkin: " + box);
        int okN = 0;
        for (var e : scaled.entrySet()) {
            int got = box.getOrDefault(e.getKey() + "@shulker", 0);
            if (got >= e.getValue()) okN++; else log("pumpkin mist: " + e.getKey() + " " + got + " van " + e.getValue());
        }
        check(okN == scaled.size(), "pumpkin: " + okN + " van " + scaled.size() + " soorten compleet in shulkers in de kist met label pumpkin");
        check(count(ctx, "purple_shulker_box") == 1, "pumpkin: jouw shulker met wither roses is nog bij je");
        check(ctx.computeOnClient(c -> c.gui.screen() == null), "pumpkin: menu dicht aan het eind");
        ClientMods.testMaterials = null;
    }

    // ---------------------------------------------------------------- craften
    static void craft(ClientGameTestContext ctx, TestServerContext sp) {
        String p = player(ctx);
        cmd(sp, "tp " + p + " 0 -60 0 0 0");
        cmd(sp, "fill -6 -61 -6 6 -55 6 air");
        cmd(sp, "setblock 2 -60 3 chest");
        cmd(sp, "item replace block 2 -60 3 container.0 with oak_log 16");
        cmd(sp, "item replace block 2 -60 3 container.1 with birch_log 8");
        cmd(sp, "setblock 3 -60 3 crafting_table");
        cmd(sp, "setblock 4 -60 3 chest");
        cmd(sp, "item replace block 4 -60 3 container.0 with cobblestone 64");
        ctx.waitTicks(20);
        // Kisten leren kennen: de speler opent ze een keer (zoals jij doet), dan onthoudt de AI wat erin zit.
        open(ctx, 2, -60, 3); open(ctx, 4, -60, 3);
        say(ctx, "@ai craft 4 chests");
        untilIdle(ctx, 20 * 90);
        ctx.takeScreenshot("craft-4-chests");
        int chests = count(ctx, "chest");
        check(chests >= 4, "craft 4 chests: " + chests + " chests in inventaris");
        check(ctx.computeOnClient(c -> c.gui.screen() == null), "na craften is het menu dicht");
    }
}
