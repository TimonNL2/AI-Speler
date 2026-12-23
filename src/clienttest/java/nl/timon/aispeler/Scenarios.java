package nl.timon.aispeler;

import static nl.timon.aispeler.ClientTests.*;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import java.util.*;

/** Scenario's met de materialenlijsten van timons andere schematics: alles in kisten, alleen in shulkers, volle
 * inventaris, volle doelkist, half ontbrekend met pauze en iemand die iets uit een kist pakt, en opnieuw verbinden. */
final class Scenarios {
    static void run(ClientGameTestContext ctx, TestServerContext sp, String onlyS) {
        var only = Set.of(onlyS.split(","));
        if (only.contains("alles")) inChests(ctx, sp);
        if (only.contains("inshulkers")) inShulkers(ctx, sp);
        if (only.contains("vol")) fullInventory(ctx, sp);
        if (only.contains("doelvol")) targetFull(ctx, sp);
        if (only.contains("mix")) mixed(ctx, sp);
        if (only.contains("verbinding")) reconnect(ctx, sp);
    }

    static Map<String, Integer> list(String file, int div, int maxTypes) {
        Map<String, Integer> all;
        try { all = Schem.read(SCHEMS.resolve(file)).materials(); } catch (Exception e) { throw new RuntimeException(e); }
        var out = new LinkedHashMap<String, Integer>();
        all.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(maxTypes)
            .forEach(e -> out.put(e.getKey(), Math.max(1, e.getValue() / div)));
        return out;
    }
    /** Een stuk vlakke grond vrijmaken (in stukken, /fill mag niet te groot). */
    static void clear(TestServerContext sp, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x += 30) for (int z = z0; z <= z1; z += 30)
            cmd(sp, "fill " + x + " -60 " + z + " " + Math.min(x1, x + 29) + " -50 " + Math.min(z1, z + 29) + " air");
    }
    /** Stapels van een lijst: id + aantal per stapel (max 64, of 16/1 voor wat minder stapelt). */
    static List<String> stacks(Map<String, Integer> items) {
        var out = new ArrayList<String>();
        for (var e : items.entrySet()) {
            String id = e.getKey().replace("minecraft:", "");
            var proto = new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(e.getKey())));
            int max = Math.max(1, proto.getMaxStackSize());
            for (int left = e.getValue(); left > 0; left -= max) out.add(id + " " + Math.min(max, left));
        }
        return out;
    }
    /** Kisten op een rij (om de 3 blokken) met deze stapels. Geeft de plekken terug. */
    static List<BlockPos> chests(TestServerContext sp, int x, int y, int z, List<String> stacks) {
        var out = new ArrayList<BlockPos>();
        if (stacks.isEmpty()) { cmd(sp, "setblock " + x + " " + y + " " + z + " chest"); out.add(new BlockPos(x, y, z)); return out; }
        for (int i = 0; i < stacks.size(); i += 27) {
            var p = new BlockPos(x + out.size() * 3, y, z);
            chestWith(sp, p.getX(), p.getY(), p.getZ(), stacks.subList(i, Math.min(stacks.size(), i + 27)).toArray(String[]::new));
            out.add(p);
        }
        return out;
    }
    /** Stapels in shulkers (27 per shulker), de shulkers in kisten. */
    static List<BlockPos> shulkersInChests(TestServerContext sp, int x, int y, int z, List<String> stacks, String color) {
        var boxes = new ArrayList<String>();
        for (int i = 0; i < stacks.size(); i += 27) boxes.add(shulkerWith(color, stacks.subList(i, Math.min(stacks.size(), i + 27)).toArray(String[]::new)));
        return chests(sp, x, y, z, boxes);
    }
    static void know(ClientGameTestContext ctx, TestServerContext sp, List<BlockPos> ps) {
        for (var q : ps) { tp(ctx, sp, q.getX() + .5, q.getY(), q.getZ() - 1.5); open(ctx, q.getX(), q.getY(), q.getZ()); }
    }
    static void label(BlockPos p, String l) { try { memory().label(OW, p.getX(), p.getY(), p.getZ(), l); } catch (Exception e) { throw new RuntimeException(e); } }
    static Map<String, Integer> inLabelled(TestServerContext sp, List<BlockPos> ps) {
        var all = new TreeMap<String, Integer>();
        for (var p : ps) contents(sp, p.getX(), p.getY(), p.getZ()).forEach((k, v) -> all.merge(k, v, Integer::sum));
        return all;
    }
    /** Hoeveel soorten compleet in shulkers in de doelkisten; logt wat mist. */
    static int complete(String name, Map<String, Integer> want, Map<String, Integer> got) {
        int ok = 0;
        for (var e : want.entrySet()) {
            int g = got.getOrDefault(e.getKey() + "@shulker", 0) + (e.getKey().endsWith("shulker_box") ? got.getOrDefault(e.getKey(), 0) : 0); // een shulker mag niet in een shulker: los in de kist
            if (g >= e.getValue()) ok++; else log(name + " mist: " + e.getKey() + " " + g + " van " + e.getValue());
        }
        return ok;
    }
    static void order(ClientGameTestContext ctx, String schem, String label, Map<String, Integer> want, int minutes) {
        ClientMods.testMaterials = new ClientMods.Materials(schem, want, false);
        say(ctx, "@ai haal en craft al deze items van deze schematic met de naam " + schem + " stop alles in shulkerboxes en stop alle shulker boxes in de kist met tag " + label);
        ctx.waitTicks(60);
        say(ctx, "@ai ja");
        untilIdle(ctx, 20 * 60 * minutes);
        ClientMods.testMaterials = null;
    }
    /** De laatste n dingen die de AI zei (uit zijn logboek). */
    static String lastSaid(ClientGameTestContext ctx, int n) {
        try {
            var lines = java.nio.file.Files.readAllLines(java.nio.file.Path.of("aispeler/logboek.log"));
            var out = new ArrayList<String>();
            for (int i = lines.size() - 1; i >= 0 && out.size() < n; i--) if (lines.get(i).contains(" ZEGT ")) out.add(0, lines.get(i).replaceFirst(".*ZEGT\\s+", ""));
            return String.join(" | ", out);
        } catch (Exception e) { return "(logboek niet leesbaar: " + e + ")"; }
    }

    // 1. Alles ligt al in kisten (cobblestone farm, 1/8).
    static void inChests(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 600; area(ctx, sp, X, 0, 40); clear(sp, X - 30, -30, X + 30, 30); cmd(sp, "clear " + player(ctx));
        var want = list("2025.11.23 cobblestone farm 128.2k.litematic", 8, 30);
        log("alles-in-kisten lijst: " + want);
        var stock = chests(sp, X - 20, -60, -15, stacks(want));
        var empties = chests(sp, X + 10, -60, -15, List.of("white_shulker_box", "white_shulker_box", "white_shulker_box", "white_shulker_box", "white_shulker_box", "white_shulker_box"));
        cmd(sp, "setblock " + X + " -60 12 crafting_table");
        var target = chests(sp, X + 5, -60, 15, List.of());
        var all = new ArrayList<>(stock); all.addAll(empties); all.addAll(target);
        know(ctx, sp, all); label(target.getFirst(), "farm");
        tp(ctx, sp, X + .5, -60, .5);
        order(ctx, "2025.11.23 cobblestone farm 128.2k", "farm", want, 20);
        int ok = complete("alles-in-kisten", want, inLabelled(sp, target));
        check(ok == want.size(), "alles in kisten (cobblestone farm): " + ok + " van " + want.size() + " soorten in shulkers in de kist met label farm");
        check(ctx.computeOnClient(c -> c.gui.screen() == null), "alles in kisten: menu dicht");
    }
    // 2. Voorraad alleen in shulkers in kisten (world eater, 1/4).
    static void inShulkers(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 800; area(ctx, sp, X, 0, 40); clear(sp, X - 30, -30, X + 30, 30); cmd(sp, "clear " + player(ctx));
        var want = list("simple world eater.litematic", 4, 30);
        log("alleen-in-shulkers lijst: " + want);
        var stock = shulkersInChests(sp, X - 20, -60, -15, stacks(want), "orange");
        var empties = chests(sp, X + 10, -60, -15, List.of("white_shulker_box", "white_shulker_box", "white_shulker_box", "white_shulker_box"));
        cmd(sp, "setblock " + X + " -60 12 crafting_table");
        var target = chests(sp, X + 5, -60, 15, List.of());
        var all = new ArrayList<>(stock); all.addAll(empties); all.addAll(target);
        know(ctx, sp, all); label(target.getFirst(), "eater");
        tp(ctx, sp, X + .5, -60, .5);
        order(ctx, "simple world eater", "eater", want, 20);
        int ok = complete("alleen-in-shulkers", want, inLabelled(sp, target));
        check(ok == want.size(), "alleen in shulkers (world eater): " + ok + " van " + want.size() + " soorten in shulkers in de kist met label eater");
        int back = 0; for (var p : stock) back += contents(sp, p.getX(), p.getY(), p.getZ()).getOrDefault("minecraft:orange_shulker_box", 0);
        check(back == stock.size(), "alleen in shulkers: de oranje voorraadshulkers liggen terug in hun kist (" + back + " van " + stock.size() + ")");
        check(count(ctx, "orange_shulker_box") == 0, "alleen in shulkers: geen voorraadshulker meer in mijn inventaris");
    }
    // 3. Volle inventaris bij het begin (MWWE, 1/16).
    static void fullInventory(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 1000; area(ctx, sp, X, 0, 40); clear(sp, X - 30, -30, X + 30, 30); cmd(sp, "clear " + player(ctx));
        var want = list("MWWE 272.litematic", 16, 20);
        log("volle-inventaris lijst: " + want);
        var stock = chests(sp, X - 20, -60, -15, stacks(want));
        var empties = chests(sp, X + 10, -60, -15, List.of("white_shulker_box", "white_shulker_box", "white_shulker_box", "white_shulker_box"));
        var spare = chests(sp, X - 20, -60, 10, List.of());
        cmd(sp, "setblock " + X + " -60 12 crafting_table");
        var target = chests(sp, X + 5, -60, 15, List.of());
        var all = new ArrayList<>(stock); all.addAll(empties); all.addAll(spare); all.addAll(target);
        know(ctx, sp, all); label(target.getFirst(), "mwwe");
        String me = player(ctx);
        cmd(sp, "item replace entity " + me + " container.0 with " + shulkerWith("purple", "wither_rose 64"));
        for (int i = 0; i < 34; i++) cmd(sp, "item replace entity " + me + " container." + (i + 1) + " with " + (i % 3 == 0 ? "dirt 64" : i % 3 == 1 ? "andesite 64" : "rotten_flesh 64"));
        tp(ctx, sp, X + .5, -60, .5);
        order(ctx, "MWWE 272", "mwwe", want, 20);
        int ok = complete("volle-inventaris", want, inLabelled(sp, target));
        check(ok == want.size(), "volle inventaris (MWWE): " + ok + " van " + want.size() + " soorten in shulkers in de kist met label mwwe");
        check(count(ctx, "purple_shulker_box") == 1, "volle inventaris: mijn eigen shulker met wither roses is nog bij me");
    }
    // 4. Doelkist bijna vol: de volgende kist met hetzelfde label (sorteersysteem, 1/8).
    static void targetFull(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 1200; area(ctx, sp, X, 0, 40); clear(sp, X - 30, -30, X + 30, 30); cmd(sp, "clear " + player(ctx));
        var want = list("MH004_Sorting_precision_hybrid_box_loader.litematic", 8, 25);
        log("doelkist-vol lijst: " + want);
        var stock = chests(sp, X - 20, -60, -15, stacks(want));
        var empties = chests(sp, X + 10, -60, -15, List.of("white_shulker_box", "white_shulker_box", "white_shulker_box", "white_shulker_box", "white_shulker_box", "white_shulker_box"));
        cmd(sp, "setblock " + X + " -60 12 crafting_table");
        var filler = new ArrayList<String>(); for (int i = 0; i < 26; i++) filler.add("stone 64");
        var target = chests(sp, X + 5, -60, 15, filler);
        var target2 = chests(sp, X + 5, -60, 20, List.of());
        var all = new ArrayList<>(stock); all.addAll(empties); all.addAll(target); all.addAll(target2);
        know(ctx, sp, all); label(target.getFirst(), "sorteer"); label(target2.getFirst(), "sorteer");
        tp(ctx, sp, X + .5, -60, .5);
        order(ctx, "MH004_Sorting_precision_hybrid_box_loader", "sorteer", want, 20);
        var both = new ArrayList<>(target); both.addAll(target2);
        int ok = complete("doelkist-vol", want, inLabelled(sp, both));
        check(ok == want.size(), "doelkist bijna vol (sorteersysteem): " + ok + " van " + want.size() + " soorten in shulkers in de kisten met label sorteer");
        check(count(ctx, "white_shulker_box") == 0, "doelkist bijna vol: geen gevulde shulker meer in mijn inventaris");
    }
    // 5. Half ontbrekend + iets wat niet bestaat, pauze met F10, en iemand die een kist leeghaalt (dirt farm, 1/2).
    static void mixed(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 1400; area(ctx, sp, X, 0, 40); clear(sp, X - 30, -30, X + 30, 30); cmd(sp, "clear " + player(ctx));
        var want = list("Encryptd Dirt Farm 1.20.5+.litematic", 8, 16);
        log("gemengd lijst: " + want);
        // De helft van de soorten in kisten, van de rest de grondstoffen (hout, keien, ijzer, redstone).
        var have = new LinkedHashMap<String, Integer>(); int i = 0;
        for (var e : want.entrySet()) if (i++ % 2 == 0) have.put(e.getKey(), e.getValue());
        var stock = chests(sp, X - 20, -60, -15, stacks(have));
        var raw = chests(sp, X - 20, -60, 15, List.of("oak_log 64", "oak_log 64", "cobblestone 64", "cobblestone 64", "iron_ingot 64", "redstone 64", "quartz 64", "string 16", "slime_ball 16", "sand 64"));
        var empties = chests(sp, X + 10, -60, -15, List.of("white_shulker_box", "white_shulker_box", "white_shulker_box", "white_shulker_box"));
        cmd(sp, "setblock " + X + " -60 12 crafting_table");
        var target = chests(sp, X + 5, -60, 15, List.of());
        var all = new ArrayList<>(stock); all.addAll(raw); all.addAll(empties); all.addAll(target);
        know(ctx, sp, all); label(target.getFirst(), "dirt");
        tp(ctx, sp, X + .5, -60, .5);
        var order = new LinkedHashMap<>(want); order.put("minecraft:dragon_egg", 1);
        ClientMods.testMaterials = new ClientMods.Materials("Encryptd Dirt Farm 1.20.5+", order, false);
        say(ctx, "@ai haal en craft al deze items van deze schematic met de naam Encryptd Dirt Farm 1.20.5+ stop alles in shulkerboxes en stop alle shulker boxes in de kist met tag dirt");
        ctx.waitTicks(60);
        say(ctx, "@ai ja");
        ctx.waitTicks(20 * 40);
        f10(ctx); ctx.waitTicks(20);
        boolean paused = ctx.computeOnClient(c -> { try { return (boolean) brain().getClass().getDeclaredMethod("paused").invoke(brain()); } catch (Exception e) { return false; } });
        var pos1 = ctx.computeOnClient(c -> c.player.position());
        ctx.waitTicks(20 * 8);
        var pos2 = ctx.computeOnClient(c -> c.player.position());
        check(paused && pos1.distanceTo(pos2) < 0.3, "gemengd: F10 pauzeert (staat stil: " + String.format(Locale.ROOT, "%.2f", pos1.distanceTo(pos2)) + " blok bewogen)");
        f10(ctx);
        // Iemand anders haalt de raw-kist met ijzer en redstone leeg.
        var rawChest = raw.getFirst();
        ctx.waitTicks(20 * 20);
        for (int s = 0; s < 27; s++) cmd(sp, "item replace block " + rawChest.getX() + " " + rawChest.getY() + " " + rawChest.getZ() + " container." + s + " with air");
        log("gemengd: kist met grondstoffen leeggehaald door 'iemand anders'");
        untilIdle(ctx, 20 * 60 * 20);
        ClientMods.testMaterials = null;
        var got = inLabelled(sp, target);
        int ok = complete("gemengd", have, got);
        check(ok == have.size(), "gemengd: alle " + have.size() + " soorten die in kisten lagen zijn geleverd (" + ok + ")");
        log("gemengd: geleverd " + got);
        log("gemengd: laatste meldingen: " + lastSaid(ctx, 6));
        check(ctx.computeOnClient(c -> c.gui.screen() == null), "gemengd: menu dicht");
    }
    static void f10(ClientGameTestContext ctx) {
        ctx.runOnClient(c -> { try { var m = AiSpeler.class.getDeclaredMethod("f10", net.minecraft.client.Minecraft.class); m.setAccessible(true); m.invoke(selfMod(), c); } catch (Exception e) { throw new RuntimeException(e); } });
    }
    static Object selfMod() throws Exception { var f = AiSpeler.class.getDeclaredField("self"); f.setAccessible(true); return f.get(null); }
    // 6. Verbinding valt weg midden in een opdracht (alleen op de server).
    static void reconnect(ClientGameTestContext ctx, TestServerContext sp) {
        if (DS == null) { log("verbinding: alleen op een losse server"); return; }
        int X = 1600; area(ctx, sp, X, 0, 40); clear(sp, X - 30, -30, X + 30, 30); cmd(sp, "clear " + player(ctx));
        var want = new LinkedHashMap<String, Integer>(); want.put("minecraft:chest", 4); want.put("minecraft:hopper", 2); want.put("minecraft:piston", 2);
        var stock = chests(sp, X - 10, -60, -10, List.of("oak_log 32", "iron_ingot 32", "cobblestone 64", "redstone 16"));
        var empties = chests(sp, X + 10, -60, -10, List.of("white_shulker_box", "white_shulker_box"));
        cmd(sp, "setblock " + X + " -60 8 crafting_table");
        var target = chests(sp, X + 5, -60, 12, List.of());
        var all = new ArrayList<>(stock); all.addAll(empties); all.addAll(target);
        know(ctx, sp, all); label(target.getFirst(), "net");
        tp(ctx, sp, X + .5, -60, .5);
        ClientMods.testMaterials = new ClientMods.Materials("net", want, false);
        say(ctx, "@ai haal en craft al deze items van deze schematic met de naam net stop alles in shulkerboxes en stop alle shulker boxes in de kist met tag net");
        ctx.waitTicks(60); say(ctx, "@ai ja");
        ctx.waitTicks(20 * 25);
        CONN.close(); CONN = null;
        ctx.waitTicks(40);
        CONN = DS.connect(); CONN.waitForChunksRender(); ctx.waitTicks(60);
        log("verbinding: na opnieuw verbinden: " + lastSaid(ctx, 4));
        boolean active = ctx.computeOnClient(c -> { try { return (boolean) brain().getClass().getDeclaredMethod("active").invoke(brain()); } catch (Exception e) { return false; } });
        log("verbinding: taak nog actief na opnieuw verbinden: " + active);
        say(ctx, "@ai verder"); ctx.waitTicks(60);
        say(ctx, "@ai ja"); 
        untilIdle(ctx, 20 * 60 * 8);
        ClientMods.testMaterials = null;
        var got = inLabelled(sp, target);
        log("verbinding: in de kist net: " + got);
        check(complete("verbinding", want, got) == want.size(), "verbinding: na wegvallen en opnieuw verbinden is de opdracht af te maken");
        check(ctx.computeOnClient(c -> c.player.getInventory().getNonEquipmentItems().stream().noneMatch(s -> s.getItem() instanceof net.minecraft.world.item.BlockItem b && b.getBlock() instanceof net.minecraft.world.level.block.ShulkerBoxBlock && !s.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME) && Skills.shulkerRoom(s) < 27)),
            "verbinding: geen gevulde shulker in mijn inventaris blijven hangen");
    }
}
