package nl.timon.aispeler;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import java.util.*;

/** Echte Minecraft-client: de AI bedient kisten, shulkers en de werkbank met zijn virtuele handen.
 * Starten met tools/clienttest.py (zie docs/CLIENTTEST.md). */
public class ClientTests implements FabricClientGameTest {
    static final List<String> results = new ArrayList<>();
    @Override public void runTest(ClientGameTestContext ctx) {
        try (TestSingleplayerContext sp = ctx.worldBuilder().adjustSettings(s -> {
                s.setGameMode(net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode.SURVIVAL);
                s.setWorldType(s.getNormalPresetList().stream().filter(p -> p.preset() != null && p.preset().is(net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT)).findFirst().orElse(s.getWorldType()));
            }).create()) {
            var srv = sp.getServer();
            for (String cmd : List.of("gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule doMobSpawning false", "difficulty peaceful", "time set day"))
                srv.runCommand(cmd);
            ctx.waitTicks(100);
            String only = System.getProperty("aispeler.test", "");
            if (only.isEmpty() || only.contains("craft")) craft(ctx, sp);
            if (only.isEmpty() || only.contains("shulker")) intoShulker(ctx, sp);
            if (only.isEmpty() || only.contains("keten")) chain(ctx, sp);
        } finally {
            System.out.println("CLIENTTEST RESULTATEN:");
            for (var r : results) System.out.println("CLIENTTEST " + r);
        }
    }

    static String player(ClientGameTestContext ctx) { return ctx.computeOnClient(c -> c.player.getName().getString()); }
    static void cmd(TestSingleplayerContext sp, String s) { sp.getServer().runCommand(s); }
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
        ctx.waitFor(ClientTests::idle, t);
        ctx.waitTicks(10);
    }
    /** Als speler (niet de AI) een kist openen en weer sluiten. */
    static void open(ClientGameTestContext ctx, int x, int y, int z) {
        ctx.runOnClient(c -> c.gameMode.useItemOn(c.player, net.minecraft.world.InteractionHand.MAIN_HAND,
            new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(new net.minecraft.core.BlockPos(x, y, z)), net.minecraft.core.Direction.UP, new net.minecraft.core.BlockPos(x, y, z), false)));
        ctx.waitFor(c -> c.player.containerMenu != c.player.inventoryMenu, 100);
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
    static void tp(ClientGameTestContext ctx, TestSingleplayerContext sp, double x, double y, double z) { cmd(sp, "tp " + player(ctx) + " " + x + " " + y + " " + z + " 0 30"); ctx.waitTicks(20); }
    /** Inhoud van een container in de wereld (op de server), als item → aantal; shulkers tellen ook mee met hun inhoud als "x@shulker". */
    static Map<String, Integer> contents(TestSingleplayerContext sp, int x, int y, int z) {
        return sp.getServer().computeOnServer(s -> {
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
    static void area(ClientGameTestContext ctx, TestSingleplayerContext sp, int x, int z, int r) {
        cmd(sp, "forceload add " + (x - r) + " " + (z - r) + " " + (x + r) + " " + (z + r));
        tp(ctx, sp, x + .5, -61, z + .5);
        ctx.waitTicks(80);
    }
    static int inv(ClientGameTestContext ctx, String id) { return count(ctx, id); }
    static void log(String s) { System.out.println("CLIENTTEST info " + s); }

    // ---------------------------------------------------------------- in een shulker met een nummer
    static void intoShulker(ClientGameTestContext ctx, TestSingleplayerContext sp) {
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
    static void chain(ClientGameTestContext ctx, TestSingleplayerContext sp) {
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

    // ---------------------------------------------------------------- craften
    static void craft(ClientGameTestContext ctx, TestSingleplayerContext sp) {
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
