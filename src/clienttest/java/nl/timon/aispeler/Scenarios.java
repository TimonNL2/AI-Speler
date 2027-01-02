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
        if (only.contains("basis")) base(ctx, sp);
        if (only.contains("muur")) walls(ctx, sp);
        if (only.contains("nis")) niche(ctx, sp);
        if (only.contains("draai")) turnAround(ctx, sp);
        if (only.contains("verdwaald")) lost(ctx, sp);
        if (only.contains("buckets")) fullBuckets(ctx, sp);
        if (only.contains("ingesloten")) walledIn(ctx, sp);
        if (only.contains("veldje")) farAway(ctx, sp);
        if (only.contains("eigengear")) ownBack(ctx, sp);
        if (only.contains("omleiding")) detour(ctx, sp, false);
        if (only.contains("omweg")) detour(ctx, sp, true);
        if (only.contains("phantoms")) phantoms(ctx, sp, 2200, true);
        if (only.contains("schuilgat")) phantoms(ctx, sp, 2600, false);
        if (only.contains("spullen")) lostGear(ctx, sp);
        if (only.contains("bulk")) bulk(ctx, sp, "minecraft:cobblestone", "minecraft:stone", "stone", 320);
        if (only.contains("heelsteen")) wholeStone(ctx, sp);
        if (only.contains("linkerhand")) leftHandFood(ctx, sp);
        if (only.contains("opknappen")) fixPick(ctx, sp);
        if (only.contains("nieuwepick")) newPick(ctx, sp);
        if (only.contains("heks")) witch(ctx, sp);
        if (only.contains("zwaardweg")) swordInBag(ctx, sp);
        if (only.contains("bowtas")) bowsInBag(ctx, sp);
        if (only.contains("geeneten")) noFood(ctx, sp);
        if (only.contains("geenshulker")) makeBoxes(ctx, sp);
        if (only.contains("leegplek")) emptySpot(ctx, sp);
        if (only.contains("volgat")) fullInCave(ctx, sp);
        if (only.contains("kistenvloed")) chestFlood(ctx, sp);
        if (only.contains("concrete")) concrete(ctx, sp);
        if (only.contains("concreteveel")) concreteSeries(ctx, sp);
        if (only.contains("grasje")) grass(ctx, sp);
        if (only.contains("schep")) shovel(ctx, sp);
        if (only.contains("grotuit")) caveMouth(ctx, sp);
        if (only.contains("shulkerdicht")) stuckBox(ctx, sp);
        if (only.contains("kistgrens")) chestLimit(ctx, sp);
        if (only.contains("volletas")) fullOfItself(ctx, sp);
        if (only.contains("zijdezacht")) silkOnly(ctx, sp);
        if (only.contains("bulkwater")) bulkWater(ctx, sp);
        if (only.contains("bulklava")) bulkLava(ctx, sp);
        if (only.contains("helling")) digHill(ctx, sp);
        if (only.contains("groterit")) bigTrip(ctx, sp);
        if (only.contains("portie")) portions(ctx, sp);
        if (only.contains("heelijs")) packedIce(ctx, sp);
        if (only.contains("smelterbij")) smeltAside(ctx, sp, false);
        if (only.contains("smelterstil")) smeltAside(ctx, sp, true);
        if (only.contains("klei")) digClay(ctx, sp);
        if (only.contains("bulkdiep")) bulk(ctx, sp, "minecraft:cobbled_deepslate", "minecraft:deepslate", "deepslate", 320);
    }

    /** 29-12: tas vol dubbel gereedschap, en elke ronde een nieuwe lege chest. Nu: het gaat erin, en daarna ruimt hij alleen zijn eigen chests op. */
    static void chestFlood(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 7000; String me = player(ctx); area(ctx, sp, X, 0, 64); clear(sp, X - 48, -48, X + 48, 48); cmd(sp, "clear " + me);
        cmd(sp, "give " + me + " diamond_axe[enchantments={efficiency:5}]"); cmd(sp, "give " + me + " cooked_beef 32"); cmd(sp, "give " + me + " chest 40"); cmd(sp, "give " + me + " iron_shovel 33");
        sp.runOnServer(s -> { var p = s.getPlayerList().getPlayers().getFirst(); p.getAbilities().mayfly = true; p.onUpdateAbilities(); });
        tp(ctx, sp, X + .5, -60, .5); ctx.waitTicks(60); int vrij = ctx.computeOnClient(Skills::free);
        java.util.function.IntSupplier eigen = () -> ctx.computeOnClient(c -> OwnChests.all().size());
        for (int ronde = 0; ronde < 3; ronde++) {
            say(ctx, "@ai ga naar " + (X + (ronde % 2 == 0 ? 12 : -12)) + " -60 12"); ctx.waitTicks(3);
            ctx.runOnClient(c -> { try { var m = Brain.class.getDeclaredMethod("fullBag", net.minecraft.client.Minecraft.class, String.class); m.setAccessible(true); m.invoke(brain(), c, "test"); } catch (Exception e) { throw new RuntimeException(e); } });
            ctx.waitTicks(20 * 25); log("ronde " + ronde + ": vrij " + ctx.computeOnClient(Skills::free) + ", eigen chests " + eigen.getAsInt() + ", tas " + ctx.computeOnClient(c -> Skills.count(c, Skills.item("minecraft:iron_shovel"))) + " shovels"); say(ctx, "@ai stop"); ctx.waitTicks(10);
            cmd(sp, "clear " + me + " iron_shovel"); cmd(sp, "kill @e[type=item]"); cmd(sp, "give " + me + " iron_shovel 33"); ctx.waitTicks(10);
        }
        int n = eigen.getAsInt(); ctx.takeScreenshot("kistenvloed1"); check(vrij == 0 && n >= 1 && n <= OwnChests.DAG, "drie keer een volle tas: " + n + " chests bijgezet (vrij was " + vrij + ")");
        // Opruimen: twee chests van timon (een met spullen), een van mij met een label, en een van mij met inhoud.
        cmd(sp, "clear " + me + " iron_shovel"); cmd(sp, "kill @e[type=item]"); if (Boolean.getBoolean("aispeler.kort")) return; var op1 = chests(sp, X - 26, -60, 20, List.of()); var op2 = chests(sp, X - 32, -60, 20, List.of()); var jouw = chests(sp, X - 20, -60, 20, List.of("diamond 5")); var leeg = chests(sp, X - 14, -60, 20, List.of());
        var vol = chests(sp, X + 14, -60, 20, List.of("cobblestone 64", "oak_log 32")); var los = chests(sp, X + 8, -60, 26, List.of()); var lijst = chests(sp, X + 20, -60, 20, List.of("stone 64"));
        for (var q : List.of(jouw, leeg, vol, los, lijst)) know(ctx, sp, q);
        ctx.runOnClient(c -> { for (var q : List.of(vol.getFirst(), lijst.getFirst())) OwnChests.add(q, OW, OwnChests.VOL); OwnChests.add(jouw.getFirst(), OW, OwnChests.LEEG); OwnChests.add(los.getFirst(), OW, OwnChests.LEEG); }); label(lijst.getFirst(), "farm");
        tp(ctx, sp, X + .5, -60, 8.5); ctx.waitTicks(40); say(ctx, "@ai ruim je kisten op");
        int t = 0; for (; t < 20 * 150 && eigen.getAsInt() > 2; t += 20) ctx.waitTicks(20);
        ctx.waitTicks(20 * 15); ctx.takeScreenshot("kistenvloed2");
        var in = inLabelled(sp, List.of(jouw.getFirst(), leeg.getFirst(), op1.getFirst(), op2.getFirst()));
        boolean blijft = ctx.computeOnClient(c -> OwnChests.chest(c, jouw.getFirst()) && OwnChests.chest(c, leeg.getFirst()) && OwnChests.chest(c, lijst.getFirst()) && !OwnChests.chest(c, vol.getFirst()) && !OwnChests.chest(c, los.getFirst()));
        check(eigen.getAsInt() == 2 && blijft && in.getOrDefault("minecraft:cobblestone", 0) == 64 && in.getOrDefault("minecraft:oak_log", 0) == 32 && in.getOrDefault("minecraft:diamond", 0) == 5,
            "alleen eigen chests weg, inhoud bewaard: nog " + eigen.getAsInt() + " op de lijst, anderen blijven " + blijft + ", inhoud " + in + " in " + t / 20 + " s");
        say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** 2-1: concrete tussen de kisten en zonder bucket: naar open gras, zelf een bucket maken. */
    static void concrete(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 9000; String me = player(ctx); area(ctx, sp, X, 0, 64); clear(sp, X - 48, -48, X + 48, 48); cmd(sp, "clear " + me);
        for (int x = -10; x <= 10; x += 2) for (int z = -10; z <= 10; z += 2) if (x != 0 || z != 0) cmd(sp, "setblock " + (X + x) + " -60 " + z + " barrel");
        cmd(sp, "fill " + (X + 24) + " -61 -12 " + (X + 44) + " -61 12 grass_block"); cmd(sp, "fill " + (X + 24) + " -61 20 " + (X + 27) + " -61 23 water");
        cmd(sp, "give " + me + " orange_concrete_powder 8"); cmd(sp, "give " + me + " iron_ingot 3"); cmd(sp, "give " + me + " crafting_table"); cmd(sp, "give " + me + " iron_pickaxe"); cmd(sp, "give " + me + " cooked_beef 32");
        sp.runOnServer(s -> { var p = s.getPlayerList().getPlayers().getFirst(); p.getAbilities().mayfly = true; p.onUpdateAbilities(); });
        tp(ctx, sp, X + .5, -60, .5); ctx.waitTicks(60); say(ctx, "@ai craft 8 orange_concrete"); int t = 0, n = 0;
        for (; t < 20 * 150 && n < 8; t += 10) { ctx.waitTicks(10); n = ctx.computeOnClient(c -> Skills.count(c, Skills.item("minecraft:orange_concrete"))); }
        ctx.takeScreenshot("concrete"); check(n >= 8, "concrete op open gras met een eigen bucket: " + n + "/8 in " + t / 20 + " s"); say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** 2-1: 535 gray_concrete ging per blok, steeds op een nieuwe plek. Nu in serie vanaf een vaste plek, daarna losse kleuren. */
    static void concreteSeries(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 9400, N = Integer.getInteger("aispeler.stuks", 535); String me = player(ctx); area(ctx, sp, X, 0, 48); clear(sp, X - 32, -32, X + 32, 32); cmd(sp, "clear " + me);
        cmd(sp, "fill " + (X - 20) + " -61 -20 " + (X + 20) + " -61 20 grass_block");
        cmd(sp, "give " + me + " gray_concrete_powder " + N); cmd(sp, "give " + me + " red_concrete_powder 1"); cmd(sp, "give " + me + " lime_concrete_powder 1"); cmd(sp, "give " + me + " water_bucket");
        cmd(sp, "give " + me + " diamond_pickaxe[enchantments={efficiency:5}]"); cmd(sp, "give " + me + " cooked_beef 32");
        sp.runOnServer(s -> { var p = s.getPlayerList().getPlayers().getFirst(); p.getAbilities().mayfly = true; p.onUpdateAbilities(); });
        tp(ctx, sp, X + .5, -60, .5); ctx.waitTicks(60);
        for (var w : List.of(Map.entry("gray_concrete", N), Map.entry("red_concrete", 1), Map.entry("lime_concrete", 1))) {
            say(ctx, "@ai craft " + w.getValue() + " " + w.getKey()); int t = 0, n = 0, eerste = -1; boolean weg = false; var plekken = new HashSet<Object>();
            for (; t < 20 * 480 && n < w.getValue(); t += 5) { ctx.waitTicks(5); n = ctx.computeOnClient(c -> Skills.count(c, Skills.item(w.getKey()))); if (n > 0) { if (eerste < 0) eerste = t; plekken.add(ctx.computeOnClient(c -> c.player.blockPosition())); } if (t == 600) ctx.takeScreenshot("concreteveel");
                if (!weg && n >= 20) { weg = true; tp(ctx, sp, X - 14.5, -60, 12.5); } } // halverwege weg van zijn plek, met losse blokken in het water
            check(n == w.getValue() && t / 20 <= 25 + w.getValue() * .8, w.getKey() + ": " + n + "/" + w.getValue() + " in " + t / 20 + " s (eerste na " + eerste / 20 + " s), plekken " + plekken.size());
            ctx.waitTicks(200);
        }
        int gaten = ctx.computeOnClient(c -> { int k = 0; for (var q : net.minecraft.core.BlockPos.betweenClosed(X - 20, -61, -20, X + 20, -61, 20)) if (!c.level.getBlockState(q).isCollisionShapeFullBlock(c.level, q)) k++; return k; });
        ctx.takeScreenshot("concreteveel-na"); check(gaten == 0 && ctx.computeOnClient(c -> Skills.count(c, Skills.item("minecraft:water_bucket"))) == 1, "kuiltjes weer dicht en water mee: " + gaten + " gaten"); say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** 2-1: short_grass werd overgeslagen. Met shears van een veld halen. */
    static void grass(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 8600; String me = player(ctx); area(ctx, sp, X, 0, 48); clear(sp, X - 32, -32, X + 32, 32); cmd(sp, "clear " + me);
        for (int i = 0; i < 60; i++) { int gx = X - 14 + (i % 10) * 2, gz = -14 + (i / 10) * 4; cmd(sp, "setblock " + gx + " -61 " + gz + " grass_block"); cmd(sp, "setblock " + gx + " -60 " + gz + " short_grass"); }
        cmd(sp, "give " + me + " shears"); cmd(sp, "give " + me + " cooked_beef 32"); tp(ctx, sp, X + .5, -60, .5); ctx.waitTicks(60); say(ctx, "@ai ga naar " + (X + 2) + " -60 2"); ctx.waitTicks(3);
        ctx.runOnClient(c -> { try { var f = Brain.class.getDeclaredField("extra"); f.setAccessible(true); @SuppressWarnings("unchecked") var q = (Deque<Skills.Task>) f.get(brain()); q.push(Resources.obtain("minecraft:short_grass", 24, List.of())); } catch (Exception e) { throw new RuntimeException(e); } });
        int t = 0, n = 0; for (; t < 20 * 90 && n < 24; t += 10) { ctx.waitTicks(10); n = ctx.computeOnClient(c -> Skills.count(c, Skills.item("minecraft:short_grass"))); }
        ctx.takeScreenshot("grasje"); check(n >= 24, "short grass met shears: " + n + "/24 in " + t / 20 + " s"); say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** 2-1: na "Naar boven" vloog hij vanuit de opening dezelfde grot weer in. Nu eerst boven het land uit, dan pas op weg. */
    static void caveMouth(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 8200; String me = player(ctx); area(ctx, sp, X, 0, 64); clear(sp, X - 48, -48, X + 48, 48); cmd(sp, "clear " + me);
        for (int y = -60; y < -36; y += 8) cmd(sp, "fill " + (X - 20) + " " + y + " -20 " + (X + 20) + " " + (y + 7) + " 20 stone");
        cmd(sp, "fill " + (X - 3) + " -59 -3 " + (X + 19) + " -52 3 air"); cmd(sp, "fill " + X + " -52 0 " + X + " -37 0 air");
        cmd(sp, "give " + me + " diamond_pickaxe[enchantments={efficiency:5}]"); cmd(sp, "give " + me + " cooked_beef 64");
        sp.runOnServer(s -> { var p = s.getPlayerList().getPlayers().getFirst(); p.getAbilities().mayfly = true; p.onUpdateAbilities(); });
        tp(ctx, sp, X + .5, -59, .5); ctx.waitTicks(60); say(ctx, "@ai ga naar " + X + " -59 2"); ctx.waitTicks(3);
        ctx.runOnClient(c -> { try { var f = Brain.class.getDeclaredField("extra"); f.setAccessible(true); @SuppressWarnings("unchecked") var q = (Deque<Skills.Task>) f.get(brain()); q.push(Skills.travel(c, new net.minecraft.core.BlockPos(X + 44, -58, 0), "naar huis om weg te leggen")); q.push(DigOut.toSurface()); } catch (Exception e) { throw new RuntimeException(e); } });
        boolean uit = false; double laagst = 99, ver = 0; int t = 0;
        for (; t < 20 * 60 && ver < X + 42; t++) { ctx.waitTicks(1); double y = ctx.computeOnClient(c -> c.player.getY()); ver = Math.max(ver, ctx.computeOnClient(c -> c.player.getX())); if (y > -35) uit = true; if (uit && ver < X + 20) laagst = Math.min(laagst, y); }
        ctx.takeScreenshot("grotuit"); check(uit && ver >= X + 42 && laagst > -37.5, "uit de grot en niet weer omlaag: laagst " + laagst + ", aangekomen " + (ver >= X + 42) + " in " + t / 20 + " s"); say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** 2-1: zijn eigen shulker ging niet open. Hier komt er een blok op het deksel zodra de eerste staat: hij moet hem elders neerzetten. */
    static void stuckBox(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 7800; String me = player(ctx); area(ctx, sp, X, 0, 64); clear(sp, X - 48, -48, X + 48, 48); cmd(sp, "clear " + me);
        var doel = chests(sp, X + 10, -60, 6, List.of()); know(ctx, sp, doel); label(doel.getFirst(), "farm");
        cmd(sp, "give " + me + " cooked_beef 32"); cmd(sp, "give " + me + " oak_planks 192"); cmd(sp, "give " + me + " shulker_box 2"); cmd(sp, "give " + me + " netherite_pickaxe");
        tp(ctx, sp, X + .5, -60, .5); ctx.waitTicks(60); say(ctx, "@ai verzamel 64 oak_planks in kist farm");
        boolean dicht = false; int t = 0, in = 0;
        for (; t < 20 * 90 && in < 64; t++) {
            ctx.waitTicks(1);
            if (!dicht) {
                var q = ctx.computeOnClient(c -> { for (var p : net.minecraft.core.BlockPos.betweenClosed(X - 20, -61, -20, X + 20, -57, 20)) if (World.id(c.level.getBlockState(p)).endsWith("shulker_box")) return p.immutable(); return null; });
                if (q != null) { dicht = true; cmd(sp, "setblock " + q.getX() + " " + (q.getY() + 1) + " " + q.getZ() + " stone"); log("deksel dicht op " + q.toShortString()); }
            }
            if (t % 20 == 0) in = inLabelled(sp, List.of(doel.getFirst(), doel.getFirst().east())).getOrDefault("minecraft:oak_planks@shulker", 0);
        }
        ctx.takeScreenshot("shulkerdicht"); check(dicht && in >= 64, "shulker die niet opengaat ergens anders neergezet: " + in + "/64 in " + t / 20 + " s"); say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** Daggrens: 7 doelkisten vandaag, dan mag er voor een lijst nog één bij en geen tweede. */
    static void chestLimit(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 7400; String me = player(ctx); area(ctx, sp, X, 0, 64); clear(sp, X - 48, -48, X + 48, 48); cmd(sp, "clear " + me);
        ctx.runOnClient(c -> { for (int i = 0; i < OwnChests.DAG - 1; i++) OwnChests.add(new net.minecraft.core.BlockPos(X + 200 + i * 3, -60, 200), OW, "kist \"oud\""); });
        cmd(sp, "give " + me + " chest 16"); cmd(sp, "give " + me + " cooked_beef 32"); cmd(sp, "give " + me + " oak_planks 256"); cmd(sp, "give " + me + " shulker_box 4");
        tp(ctx, sp, X + .5, -60, .5); ctx.waitTicks(60);
        for (var doel : List.of("nieuwa", "nieuwb")) { say(ctx, "@ai verzamel 64 oak_planks in kist " + doel); ctx.waitTicks(20 * 40); say(ctx, "@ai stop"); ctx.waitTicks(20); }
        int lijst = ctx.computeOnClient(c -> OwnChests.all().size());
        int echt = ctx.computeOnClient(c -> { int n = 0; for (var q : net.minecraft.core.BlockPos.betweenClosed(X - 40, -62, -40, X + 40, -55, 40)) if (OwnChests.chest(c, q)) n++; return n; });
        ctx.takeScreenshot("kistgrens"); check(lijst == OwnChests.DAG && echt == 1, "daggrens voor doelkisten: " + echt + " neergezet, " + lijst + " op de lijst");
    }
    /** Stone met de silk touch pickaxe heel hakken, ook met een snellere fortune pickaxe erbij; bijna op: stoppen. */
    static void wholeStone(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 6600; String me = player(ctx); area(ctx, sp, X, 0, 48); clear(sp, X - 32, -32, X + 32, 32); cmd(sp, "clear " + me);
        cmd(sp, "fill " + (X + 4) + " -60 -14 " + (X + 28) + " -50 14 stone");
        cmd(sp, "give " + me + " diamond_pickaxe[enchantments={silk_touch:1,efficiency:5}]"); cmd(sp, "give " + me + " diamond_pickaxe[enchantments={fortune:3,efficiency:5}]"); cmd(sp, "give " + me + " cooked_beef 32");
        sp.runOnServer(s -> { var p = s.getPlayerList().getPlayers().getFirst(); p.getAbilities().mayfly = true; p.onUpdateAbilities(); });
        tp(ctx, sp, X + .5, -60, .5); ctx.waitTicks(60);
        for (boolean op : new boolean[] { false, true }) {
            if (op) { cmd(sp, "clear " + me); cmd(sp, "give " + me + " diamond_pickaxe[enchantments={silk_touch:1,efficiency:5},damage=1470]"); cmd(sp, "give " + me + " cooked_beef 32"); ctx.waitTicks(20); }
            say(ctx, "@ai ga naar " + X + " -60 3"); ctx.waitTicks(3); var dig = new Resources.Dig("minecraft:stone", "minecraft:stone", 200, List.of());
            ctx.runOnClient(c -> { Resources.rawWanted = "minecraft:tuff"; try { var f = Brain.class.getDeclaredField("extra"); f.setAccessible(true); @SuppressWarnings("unchecked") var q = (Deque<Skills.Task>) f.get(brain()); q.push(dig); } catch (Exception e) { throw new RuntimeException(e); } });
            int t = 0; boolean klaar = false; for (; t < 20 * 120 && !klaar; t += 5) { ctx.waitTicks(5); klaar = ctx.computeOnClient(c -> { try { var f = Brain.class.getDeclaredField("extra"); f.setAccessible(true); return !((Deque<?>) f.get(brain())).contains(dig); } catch (Exception e) { throw new RuntimeException(e); } }); }
            int n = ctx.computeOnClient(c -> Skills.count(c, Skills.item("minecraft:stone"))), kei = ctx.computeOnClient(c -> Skills.count(c, Skills.item("minecraft:cobblestone")));
            int over = ctx.computeOnClient(c -> { int r = 0; for (int i = 0; i < 36; i++) { var st = c.player.getInventory().getItem(i); if (Skills.silk(st)) r = st.getMaxDamage() - st.getDamageValue(); } return r; });
            check(klaar && kei < 10 && (op ? over >= 50 && over <= 61 : n >= 200), (op ? "bijna op: " : "stone heel: ") + n + " stone, " + kei + " cobblestone, pickaxe nog " + over + ", " + t / 20 + " s"); say(ctx, "@ai stop"); ctx.waitTicks(20);
        }
        ctx.takeScreenshot("heelsteen");
    }
    /** Honger en alleen eten in de linkerhand: dat opeten en gewoon doorgaan (30-12: 9001 keer "Geen eten bij me"). */
    static void leftHandFood(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 7000; String me = player(ctx); area(ctx, sp, X, 0, 48); clear(sp, X - 32, -32, X + 32, 32); cmd(sp, "clear " + me); cmd(sp, "difficulty normal");
        cmd(sp, "give " + me + " diamond_shovel"); cmd(sp, "give " + me + " cobblestone 20"); cmd(sp, "give " + me + " diamond_pickaxe"); cmd(sp, "item replace entity " + me + " weapon.offhand with cod 60");
        tp(ctx, sp, X + .5, -60, .5); cmd(sp, "effect give " + me + " hunger 7 255 true"); ctx.waitTicks(150); cmd(sp, "effect clear " + me); int van = ctx.computeOnClient(c -> c.player.getFoodData().getFoodLevel());
        say(ctx, "@ai ga naar " + (X + 25) + " -60 20"); int t = 0, tot = 0; double ver = 99;
        for (; t < 20 * 60 && (tot < 15 || ver > 3); t += 10) { ctx.waitTicks(10); tot = ctx.computeOnClient(c -> c.player.getFoodData().getFoodLevel()); ver = ctx.computeOnClient(c -> c.player.position().distanceTo(new net.minecraft.world.phys.Vec3(X + 25.5, -60, 20.5))); }
        ctx.takeScreenshot("linkerhand"); check(van <= 14 && tot >= 15 && ver <= 3, "eten uit de linkerhand: honger " + van + " naar " + tot + ", nog " + (int) ver + " blokken, " + t / 20 + " s"); say(ctx, "@ai stop"); ctx.waitTicks(20); cmd(sp, "difficulty peaceful");
    }
    /** De eigen silk touch pickaxe is bijna op: hij maakt hem zelf heel met 4 diamonds op het anvil en gaat daarna verder. */
    static void fixPick(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 7400; String me = player(ctx); area(ctx, sp, X, 0, 48); clear(sp, X - 32, -32, X + 32, 32); cmd(sp, "clear " + me);
        cmd(sp, "setblock " + (X + 5) + " -60 5 anvil"); cmd(sp, "give " + me + " diamond_pickaxe[enchantments={silk_touch:1,efficiency:5,unbreaking:3},damage=1471,repair_cost=7]"); cmd(sp, "give " + me + " diamond 9"); cmd(sp, "give " + me + " cooked_beef 32");
        cmd(sp, "xp set " + me + " 0 levels"); cmd(sp, "xp add " + me + " 20 levels"); tp(ctx, sp, X + .5, -60, .5); ctx.waitTicks(40);
        ctx.runOnClient(c -> { try { memory().ownGear(Owned.player(c), Owned.gearAll(c)); } catch (Exception e) { throw new RuntimeException(e); } });
        say(ctx, "@ai ga naar " + (X - 20) + " -60 -20"); int t = 0; String nu = "";
        for (; t < 20 * 60; t += 10) { ctx.waitTicks(10); nu = ctx.computeOnClient(c -> { for (var s : c.player.getInventory().getNonEquipmentItems()) if (Skills.silk(s)) return s.getDamageValue() + " " + s.getEnchantments().size() + " " + Skills.count(c, Skills.item("minecraft:diamond")) + " " + Owned.ownTool(s) + " " + (c.player.position().distanceTo(new net.minecraft.world.phys.Vec3(X - 19.5, -60, -19.5)) < 3); return "weg"; }); if (nu.startsWith("0 ") && nu.endsWith("true true")) break; }
        ctx.takeScreenshot("opknappen"); check(nu.equals("0 3 5 true true"), "silk touch pickaxe heel gemaakt en weer verder (slijtage, enchants, diamonds over, van hem, aangekomen): " + nu + " in " + t / 20 + " s"); say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** Geen lege shulkers, wel shells en chests in een kist: hij maakt er zelf een paar en de lijst loopt door (1-1: de hele lijst stopte). */
    static void makeBoxes(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 9000; area(ctx, sp, X, 0, 60); clear(sp, X - 40, -40, X + 40, 40); String me = player(ctx); cmd(sp, "clear " + me);
        var want = new LinkedHashMap<String, Integer>(); want.put("minecraft:dirt", 64 * 27); want.put("minecraft:granite", 64 * 27); want.put("minecraft:diorite", 64 * 10);
        var all = new ArrayList<>(chests(sp, X - 12, -60, -8, stacks(want))); all.addAll(chests(sp, X + 8, -60, -8, List.of("shulker_shell 20", "chest 12", "crafting_table 1")));
        var target = chests(sp, X + 5, -60, 10, List.of()); all.addAll(target); know(ctx, sp, all); label(target.getFirst(), "doosjes"); cmd(sp, "give " + me + " cooked_beef 16"); tp(ctx, sp, X + .5, -60, .5);
        ClientMods.testMaterials = new ClientMods.Materials("Doosjes", want, false);
        say(ctx, "@ai haal en craft al deze items van deze schematic met de naam Doosjes stop alles in shulkerboxes en stop alle shulker boxes in de kist met tag doosjes"); ctx.waitTicks(60); say(ctx, "@ai ja");
        untilIdle(ctx, 20 * 240); ClientMods.testMaterials = null; var beide = new ArrayList<BlockPos>(); for (int d = -1; d <= 1; d++) beide.add(target.getFirst().offset(d, 0, 0)); var in = inLabelled(sp, beide); // hij maakt er een dubbele chest van
        check(want.entrySet().stream().allMatch(e -> in.getOrDefault(e.getKey() + "@shulker", 0) >= e.getValue()), "zelf shulkers gemaakt en de lijst afgemaakt: " + in); say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** De onthouden plek voor deepslate is leeg: hij graaft zelf verder en onthoudt de nieuwe plek. */
    static void emptySpot(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 9600; String me = player(ctx); area(ctx, sp, X, 0, 90); clear(sp, X - 32, -32, X + 90, 32); cmd(sp, "clear " + me);
        for (int x = -32; x < 80; x += 16) for (int z = -32; z < 32; z += 16) cmd(sp, "fill " + (X + x) + " -60 " + z + " " + (X + x + 15) + " -46 " + (z + 15) + " " + (x >= 32 ? "deepslate" : "dirt"));
        cmd(sp, "fill " + (X - 2) + " -50 -2 " + (X + 2) + " -44 2 air"); cmd(sp, "give " + me + " diamond_pickaxe[enchantments={efficiency:5,unbreaking:3}]"); cmd(sp, "give " + me + " diamond_shovel[enchantments={efficiency:5}]"); cmd(sp, "give " + me + " cooked_beef 32");
        sp.runOnServer(s -> { var p = s.getPlayerList().getPlayers().getFirst(); p.getAbilities().mayfly = true; p.onUpdateAbilities(); }); tp(ctx, sp, X + .5, -50, .5); ctx.waitTicks(60);
        ctx.runOnClient(c -> { try { memory().remember("deepslate", "minecraft:overworld", X, -50, 0, 1); } catch (Exception e) { throw new RuntimeException(e); } });
        say(ctx, "@ai ga naar " + (X - 20) + " -44 25"); ctx.waitTicks(3); int[] keer = { 0 };
        ctx.runOnClient(c -> { try { java.util.function.Supplier<Skills.Task> mk = () -> keer[0]++ < 2 ? Skills.failing("Geen vrijliggend deepslate gevonden.") : new Resources.Dig("minecraft:cobbled_deepslate", "minecraft:deepslate", 128, List.of());
            var f = Brain.class.getDeclaredField("extra"); f.setAccessible(true); @SuppressWarnings("unchecked") var q = (Deque<Skills.Task>) f.get(brain()); q.push(Resources.Seek.of("minecraft:cobbled_deepslate", "minecraft:deepslate", () -> Skills.failing("hier niet"), mk)); } catch (Exception e) { throw new RuntimeException(e); } });
        int t = 0, n = 0; for (; t < 20 * 150 && n < 128; t += 10) { ctx.waitTicks(10); n = ctx.computeOnClient(c -> Skills.count(c, Skills.item("minecraft:cobbled_deepslate"))); }
        int px = ctx.computeOnClient(c -> { try { return memory().vindplaats("deepslate").x(); } catch (Exception e) { throw new RuntimeException(e); } });
        check(n >= 128 && px > X + 20, "lege vindplaats: " + n + " deepslate op een nieuwe plek, " + (px - X) + " blokken verder, in " + t / 20 + " s"); say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** 1-1: een witch in een grot maakte hem dood terwijl hij ernaast at, en daarna was zijn opdracht weg. */
    static void witch(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 8200; String me = player(ctx); area(ctx, sp, X, 0, 48); clear(sp, X - 40, -40, X + 40, 40); cmd(sp, "clear " + me); cmd(sp, "gamemode survival " + me);
        for (int vol = 0; vol < 2; vol++) {
            cmd(sp, "fill " + (X - 9) + " -60 -9 " + (X + 9) + " -54 9 stone"); cmd(sp, "fill " + (X - 8) + " -60 -8 " + (X + 8) + " -57 8 air"); cmd(sp, "fill " + (X - 9) + " -60 -1 " + (X - 9) + " -58 1 air"); cmd(sp, "fill " + (X + 4) + " -60 -8 " + (X + 8) + " -60 8 stone");
            cmd(sp, "clear " + me); for (var a : new String[][] { { "head", "helmet" }, { "chest", "chestplate" }, { "legs", "leggings" }, { "feet", "boots" } }) cmd(sp, "item replace entity " + me + " armor." + a[0] + " with diamond_" + a[1]);
            cmd(sp, "give " + me + " diamond_pickaxe"); cmd(sp, "give " + me + " diamond_sword"); cmd(sp, "give " + me + " cooked_beef 32"); cmd(sp, "difficulty hard"); tp(ctx, sp, X - 5.5, -60, .5); cmd(sp, "effect give " + me + " instant_health 1 5"); ctx.waitTicks(30);
            if (vol == 1) cmd(sp, "damage " + me + " 11 generic"); // al gewond: toch vechten, niet ernaast eten
            say(ctx, "@ai ga naar " + (X - 30) + " -60 20"); cmd(sp, "summon witch " + (X + 2) + " -60 3 {PersistenceRequired:1b}"); if (vol == 0) cmd(sp, "summon witch " + (X + 5) + " -59 -4 {PersistenceRequired:1b}");
            float laagst = 20; int t = 0, n = 9; boolean dood = false;
            for (; t < 20 * 60 && !dood; t += 5) { ctx.waitTicks(5); float hp = ctx.computeOnClient(c -> c.player.getHealth()); laagst = Math.min(laagst, hp); dood = hp <= 0;
                n = ctx.computeOnClient(c -> c.level.getEntitiesOfClass(net.minecraft.world.entity.monster.Witch.class, c.player.getBoundingBox().inflate(60), e -> e.isAlive()).size());
                if (ctx.computeOnClient(c -> c.player.position().distanceTo(new net.minecraft.world.phys.Vec3(X - 29.5, -60, 20.5)) < 3)) break; }
            check(!dood && t < 20 * 60, "witch overleefd" + (vol == 1 ? " met weinig levens" : "") + ": laagste hp " + laagst + ", nog " + n + " witches, aangekomen na " + t / 20 + " s"); say(ctx, "@ai stop"); cmd(sp, "kill @e[type=witch]"); ctx.waitTicks(40);
        }
        // Dood midden in een opdracht: spullen halen en daarna vanzelf verder.
        clear(sp, X - 40, -40, X + 40, 40); cmd(sp, "difficulty peaceful"); cmd(sp, "spawnpoint " + me + " " + X + " -60 30"); tp(ctx, sp, X - 30.5, -60, -20.5); ctx.waitTicks(30);
        say(ctx, "@ai ga naar " + (X + 35) + " -60 -35"); ctx.waitTicks(20); cmd(sp, "kill " + me);
        boolean ok = true; try { ctx.waitFor(c -> c.player != null && c.player.isAlive() && inHand(c) >= 6 && c.player.position().distanceTo(new net.minecraft.world.phys.Vec3(X + 35.5, -60, -34.5)) < 3, 20 * 90); } catch (AssertionError e) { ok = false; }
        check(ok, "na doodgaan vanzelf verder: " + ctx.computeOnClient(Scenarios::inHand) + " soorten, plek " + ctx.computeOnClient(c -> c.player.blockPosition().toShortString())); say(ctx, "@ai stop"); ctx.waitTicks(40);
    }
    /** 1-1: drie zombies en een witch in een grot, het sword in de tas en bows in de hotbar. */
    static void swordInBag(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 8600; String me = player(ctx); area(ctx, sp, X, 0, 48); clear(sp, X - 40, -40, X + 40, 40); cmd(sp, "clear " + me); cmd(sp, "gamemode survival " + me);
        cmd(sp, "fill " + (X - 9) + " -60 -9 " + (X + 9) + " -54 9 stone"); cmd(sp, "fill " + (X - 8) + " -60 -8 " + (X + 8) + " -57 8 air"); cmd(sp, "fill " + (X - 9) + " -60 -1 " + (X - 9) + " -58 1 air");
        for (var a : new String[][] { { "head", "helmet" }, { "chest", "chestplate" }, { "legs", "leggings" }, { "feet", "boots" } }) cmd(sp, "item replace entity " + me + " armor." + a[0] + " with diamond_" + a[1]);
        for (int i = 0; i < 9; i++) cmd(sp, "item replace entity " + me + " hotbar." + i + " with " + (i == 1 ? "diamond_pickaxe" : i == 7 ? "cooked_beef 32" : "bow"));
        cmd(sp, "item replace entity " + me + " inventory.15 with diamond_sword"); cmd(sp, "difficulty hard"); tp(ctx, sp, X - 3.5, -60, .5); cmd(sp, "effect give " + me + " instant_health 1 5"); ctx.waitTicks(30);
        for (int z = -3; z <= 3; z += 3) cmd(sp, "summon zombie " + (X + 1) + " -60 " + z + " {PersistenceRequired:1b}"); cmd(sp, "summon witch " + (X + 6) + " -60 0 {PersistenceRequired:1b}");
        say(ctx, "@ai ga naar " + (X - 30) + " -60 20"); float laagst = 20; int t = 0; boolean zwaard = false;
        for (; t < 20 * 60 && laagst > 0; t += 5) { ctx.waitTicks(5); laagst = Math.min(laagst, ctx.computeOnClient(c -> c.player.getHealth())); zwaard |= ctx.computeOnClient(c -> c.player.getMainHandItem().is(net.minecraft.world.item.Items.DIAMOND_SWORD));
            if (ctx.computeOnClient(c -> c.player.position().distanceTo(new net.minecraft.world.phys.Vec3(X - 29.5, -60, 20.5)) < 3)) break; }
        check(zwaard && laagst > 4 && t < 20 * 60, "sword uit de tas in een grot met mobs: gepakt " + zwaard + ", laagste hp " + laagst + ", klaar na " + t / 20 + " s"); say(ctx, "@ai stop"); cmd(sp, "kill @e[type=witch]"); cmd(sp, "kill @e[type=zombie]"); ctx.waitTicks(40);
    }
    /** 2-1: 13 bows en dubbel gereedschap in de tas, dus geen plek voor de lijst. Eerst weg, op één na. */
    static void bowsInBag(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 9000; String me = player(ctx); area(ctx, sp, X, 0, 64); clear(sp, X - 48, -48, X + 48, 48); cmd(sp, "clear " + me); cmd(sp, "difficulty peaceful");
        var target = chests(sp, X - 5, -60, 15, List.of("white_shulker_box", "white_shulker_box")); var store = chests(sp, X - 12, -60, 15, List.of("oak_log 64")); var all = new ArrayList<>(target); all.addAll(store); know(ctx, sp, all); label(target.getFirst(), "farm");
        cmd(sp, "give " + me + " diamond_pickaxe"); cmd(sp, "give " + me + " cooked_beef 32"); for (int i = 0; i < 14; i++) cmd(sp, "give " + me + " bow[damage=" + (i * 20) + "]");
        cmd(sp, "give " + me + " diorite " + 64 * 18); tp(ctx, sp, X + .5, -60, .5); ctx.waitTicks(40);
        int vrij = ctx.computeOnClient(Skills::free); say(ctx, "@ai verzamel 192 oak_planks in kist farm"); int t = 0, in = 0;
        for (; t < 20 * 90 && in < 192; t += 20) { ctx.waitTicks(20); in = inLabelled(sp, List.of(target.getFirst(), target.getFirst().east())) /* hij maakt hem dubbel */.getOrDefault("minecraft:oak_planks@shulker", 0); }
        int bij = ctx.computeOnClient(c -> Skills.count(c, Skills.item("minecraft:bow"))), weg = inLabelled(sp, all).getOrDefault("minecraft:bow", 0);
        check(in >= 192 && bij == 1 && weg == 13, "bows uit de tas: " + bij + " bij me, " + weg + " in de kist, " + in + "/192 oak_planks in " + t / 20 + " s (vrij was " + vrij + ")"); say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** 2-1: gevlucht met 6,9 levens en zonder eten, en meteen terug de grot in. Nu eerst eten halen en herstellen. Daarna een skeleton verderop. */
    static void noFood(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 9400, N = Integer.getInteger("aispeler.stuks", 535); String me = player(ctx); area(ctx, sp, X, 0, 64); clear(sp, X - 48, -48, X + 48, 48); cmd(sp, "clear " + me); cmd(sp, "gamemode survival " + me); cmd(sp, "difficulty normal");
        var weinig = chests(sp, X + 3, -60, 3, List.of("carrot 1")); var veel = chests(sp, X - 15, -60, 15, List.of("cooked_porkchop 64")); var all = new ArrayList<>(weinig); all.addAll(veel); know(ctx, sp, all);
        cmd(sp, "give " + me + " diamond_sword"); tp(ctx, sp, X + .5, -60, .5); cmd(sp, "effect give " + me + " hunger 5 120"); ctx.waitTicks(110); cmd(sp, "effect clear " + me); cmd(sp, "effect give " + me + " instant_health 1 5"); ctx.waitTicks(25); cmd(sp, "damage " + me + " 13 generic"); ctx.waitTicks(10);
        float begin = ctx.computeOnClient(c -> c.player.getHealth()); ctx.runOnClient(c -> Skills.Flee.ended = System.currentTimeMillis());
        say(ctx, "@ai ga naar " + (X + 35) + " -60 -35"); int t = 0; float bij = 0;
        for (; t < 20 * 120; t += 5) { ctx.waitTicks(5); if (ctx.computeOnClient(c -> c.player.position().distanceTo(new net.minecraft.world.phys.Vec3(X + 35.5, -60, -34.5)) < 4)) { bij = ctx.computeOnClient(c -> c.player.getHealth()); break; } }
        int eten = ctx.computeOnClient(c -> Skills.count(c, Skills::food));
        check(bij >= 14 && eten >= 8, "gewond zonder eten: van " + begin + " naar " + bij + " levens voor hij verder ging, " + eten + " eten bij me, " + t / 20 + " s"); say(ctx, "@ai stop"); ctx.waitTicks(20);
        cmd(sp, "time set midnight"); tp(ctx, sp, X + .5, -60, -20.5); cmd(sp, "fill " + (X + 4) + " -60 -24 " + (X + 4) + " -58 -21 stone"); ctx.waitTicks(20);
        cmd(sp, "summon skeleton " + (X + 11) + " -60 -19 {PersistenceRequired:1b}"); say(ctx, "@ai volg mij niet, wacht 40 seconden"); float laagst = 20; int n = 1;
        for (t = 0; t < 20 * 40 && n > 0; t += 5) { ctx.waitTicks(5); laagst = Math.min(laagst, ctx.computeOnClient(c -> c.player.getHealth())); n = ctx.computeOnClient(c -> c.level.getEntitiesOfClass(net.minecraft.world.entity.monster.skeleton.Skeleton.class, c.player.getBoundingBox().inflate(40), e -> e.isAlive()).size()); }
        check(n == 0 && laagst > 6, "skeleton op 11 blokken: nog " + n + ", laagste hp " + laagst + " na " + t / 20 + " s"); say(ctx, "@ai stop"); cmd(sp, "kill @e[type=skeleton]"); cmd(sp, "time set day"); ctx.waitTicks(20);
    }
    /** De oude silk touch pickaxe kan niet meer op het anvil: midden in zijn werk zelf een nieuwe maken, zonder mending. */
    static void newPick(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 7800; String me = player(ctx); area(ctx, sp, X, 0, 48); clear(sp, X - 32, -32, X + 32, 32); cmd(sp, "clear " + me);
        cmd(sp, "fill " + (X + 6) + " -60 6 " + (X + 10) + " -59 10 bookshelf"); cmd(sp, "fill " + (X + 7) + " -60 6 " + (X + 9) + " -59 9 air"); cmd(sp, "setblock " + (X + 8) + " -60 8 enchanting_table");
        cmd(sp, "setblock " + (X + 3) + " -60 5 anvil"); cmd(sp, "setblock " + (X + 1) + " -60 5 grindstone[face=floor]"); cmd(sp, "setblock " + (X - 1) + " -60 5 crafting_table");
        String[] boeken = { "silk_touch\":1", "efficiency\":5", "unbreaking\":3" };
        for (int i = 0; i < 3; i++) cmd(sp, "summon villager " + (X - 6 - 2 * i) + ".5 -60 6.5 {NoAI:1b,VillagerData:{profession:\"librarian\",level:5,type:\"plains\"},Offers:{Recipes:[{buy:{id:\"emerald\",count:9},buyB:{id:\"book\",count:1},sell:{id:\"enchanted_book\",count:1,components:{\"stored_enchantments\":{\"minecraft:" + boeken[i] + "}}},maxUses:99,rewardExp:0b}]}}");
        cmd(sp, "give " + me + " diamond_pickaxe[enchantments={silk_touch:1,efficiency:5,unbreaking:3},damage=1490,repair_cost=63]"); cmd(sp, "give " + me + " netherite_pickaxe[enchantments={fortune:3,efficiency:5,unbreaking:3}]"); cmd(sp, "give " + me + " netherite_sword"); cmd(sp, "give " + me + " oak_log 16"); cmd(sp, "give " + me + " cooked_beef 64");
        cmd(sp, "give " + me + " diamond 20"); cmd(sp, "give " + me + " stick 16"); cmd(sp, "give " + me + " lapis_lazuli 64"); cmd(sp, "give " + me + " emerald 128"); cmd(sp, "give " + me + " book 16"); cmd(sp, "xp add " + me + " 120 levels");
        tp(ctx, sp, X + .5, -60, .5); ctx.waitTicks(60);
        ctx.runOnClient(c -> { try { var m = memory(); m.ownGear(Owned.player(c), Owned.gearAll(c)); m.remember("villagers", "minecraft:overworld", X - 8, -60, 4, System.currentTimeMillis()); m.remember("xp farm", "minecraft:overworld", X + 5, -60, 3, System.currentTimeMillis()); } catch (Exception e) { throw new RuntimeException(e); } });
        say(ctx, "@ai ga naar " + (X - 20) + " -60 -20"); int t = 0; String nu = "";
        for (; t < 20 * 420; t += 20) { ctx.waitTicks(20); nu = ctx.computeOnClient(c -> { int nieuw = 0, eigen = 0; for (var s : c.player.getInventory().getNonEquipmentItems()) if (Resources.goodSilk(s) && s.getDamageValue() < 50 && Stations.level(s, "minecraft:efficiency") >= 5 && Stations.level(s, "minecraft:unbreaking") >= 3) { nieuw++; if (Owned.ownTool(s)) eigen++; } return nieuw + " " + eigen + " " + (c.player.position().distanceTo(new net.minecraft.world.phys.Vec3(X - 19.5, -60, -19.5)) < 3); }); if (nu.equals("1 1 true")) break; }
        ctx.takeScreenshot("nieuwepick"); check(nu.equals("1 1 true"), "nieuwe silk touch pickaxe en weer verder (nieuw, van hem, aangekomen): " + nu + " in " + t / 20 + " s"); say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** Met een volle tas in een dichte grot: toch naar buiten hakken (30-12: "Naar boven" stopte meteen omdat de tas vol was). */
    static void fullInCave(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 6200; String me = player(ctx); area(ctx, sp, X, 0, 48); clear(sp, X - 32, -32, X + 32, 32); cmd(sp, "clear " + me);
        for (int y = -60; y < -36; y += 8) cmd(sp, "fill " + (X - 20) + " " + y + " -20 " + (X + 20) + " " + (y + 7) + " 20 stone");
        cmd(sp, "fill " + (X - 3) + " -59 -3 " + (X + 3) + " -57 3 air");
        cmd(sp, "give " + me + " diamond_pickaxe[enchantments={efficiency:5}]"); cmd(sp, "give " + me + " cooked_beef 64"); cmd(sp, "give " + me + " gravel 2176");
        sp.runOnServer(s -> { var p = s.getPlayerList().getPlayers().getFirst(); p.getAbilities().mayfly = true; p.onUpdateAbilities(); });
        tp(ctx, sp, X + .5, -59, .5); ctx.waitTicks(60); int vrij = ctx.computeOnClient(Skills::free);
        say(ctx, "@ai ga naar " + X + " -59 2"); ctx.waitTicks(3);
        ctx.runOnClient(c -> { try { var f = Brain.class.getDeclaredField("extra"); f.setAccessible(true); @SuppressWarnings("unchecked") var q = (Deque<Skills.Task>) f.get(brain()); q.push(DigOut.toSurface()); } catch (Exception e) { throw new RuntimeException(e); } });
        int t = 0; double hoog = -99; for (; t < 20 * 90 && hoog < -37; t += 5) { ctx.waitTicks(5); hoog = Math.max(hoog, ctx.computeOnClient(c -> c.player.getY())); }
        ctx.takeScreenshot("volgat"); check(vrij == 0 && hoog >= -37, "met een volle tas uit de grot: vrij " + vrij + ", hoogte " + hoog + " na " + t / 20 + " s"); say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** Tas vol cobblestone terwijl de lijst cobblestone wil (30-12: ritten van 64, en na het wegleggen bleef de teller op 0/64). */
    static void fullOfItself(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 5400; String me = player(ctx); area(ctx, sp, X, 0, 64); clear(sp, X - 48, -48, X + 48, 48); cmd(sp, "clear " + me);
        var target = chests(sp, X - 5, -60, 15, List.of("white_shulker_box", "white_shulker_box", "white_shulker_box")); var spare = chests(sp, X - 12, -60, 15, List.of());
        var all = new ArrayList<>(target); all.addAll(spare); know(ctx, sp, all); label(target.getFirst(), "farm");
        cmd(sp, "give " + me + " diamond_pickaxe[enchantments={efficiency:5,unbreaking:3}]"); cmd(sp, "give " + me + " cooked_beef 32"); cmd(sp, "give " + me + " cobblestone 1117");
        cmd(sp, "item replace entity " + me + " container.35 with iron_axe"); for (String w : List.of("iron_shovel", "iron_sword", "iron_hoe", "shears", "flint_and_steel", "bow", "iron_pickaxe", "fishing_rod", "brush")) cmd(sp, "give " + me + " " + w);
        tp(ctx, sp, X + .5, -60, .5); ctx.waitTicks(40);
        log("volle tas: vrij " + ctx.computeOnClient(Skills::free));
        say(ctx, "@ai verzamel 1500 cobblestone in kist farm"); int t = 0, in = 0;
        for (; t < 20 * 60 && in < 1117; t += 40) { ctx.waitTicks(40); in = inLabelled(sp, target).getOrDefault("minecraft:cobblestone@shulker", 0); if (t % 1200 == 0) log("volle tas na " + t / 20 + " s: " + in + ", " + lastSaid(ctx, 1)); }
        ctx.takeScreenshot("volletas"); check(in >= 1117, "volle tas met het item zelf eerst ingepakt: " + in + "/1117 in " + t / 20 + " s"); say(ctx, "@ai stop"); ctx.waitTicks(20);
        // Midden in het hakken gaat alles in een kist: de teller loopt door.
        int Y = X + 400; area(ctx, sp, Y, 0, 64); clear(sp, Y - 48, -48, Y + 48, 48); cmd(sp, "fill " + (Y + 4) + " -60 -14 " + (Y + 28) + " -50 14 stone");
        cmd(sp, "clear " + me + " cobblestone"); cmd(sp, "give " + me + " cobblestone 640"); tp(ctx, sp, Y + .5, -60, .5); ctx.waitTicks(60);
        say(ctx, "@ai ga naar " + Y + " -60 3"); ctx.waitTicks(3);
        var dig = new Resources.Dig("minecraft:cobblestone", "minecraft:stone", 64, List.of());
        ctx.runOnClient(c -> { try { var f = Brain.class.getDeclaredField("extra"); f.setAccessible(true); @SuppressWarnings("unchecked") var q = (Deque<Skills.Task>) f.get(brain()); q.push(dig); } catch (Exception e) { throw new RuntimeException(e); } });
        boolean weg = false, klaar = false; int na = 0;
        for (t = 0; t < 20 * 90 && !klaar; t += 5) {
            ctx.waitTicks(5); int n = ctx.computeOnClient(c -> Skills.count(c, Skills.item("minecraft:cobblestone")));
            if (!weg && n >= 650) { weg = true; cmd(sp, "clear " + me + " cobblestone"); }
            else if (weg) { na = n; klaar = ctx.computeOnClient(c -> { try { var f = Brain.class.getDeclaredField("extra"); f.setAccessible(true); return !((Deque<?>) f.get(brain())).contains(dig); } catch (Exception e) { throw new RuntimeException(e); } }); }
        }
        check(weg && klaar && na < 200, "teller loopt door na het wegleggen: klaar " + klaar + ", daarna nog " + na + " gehakt in " + t / 20 + " s"); say(ctx, "@ai stop"); ctx.waitTicks(20);
    }

    /** 's Nachts vliegend aangevallen door phantoms met weinig levens en eten (30-12: dood in volle netherite). */
    static void phantoms(ClientGameTestContext ctx, TestServerContext sp, int X, boolean dak) {
        String me = player(ctx), hoe = dak ? "met een dak" : "zonder dak"; area(ctx, sp, X, 0, 60); clear(sp, X - 40, -40, X + 40, 40); cmd(sp, "clear " + me);
        if (dak) cmd(sp, "fill " + (X + 17) + " -57 -3 " + (X + 23) + " -57 3 stone");
        else cmd(sp, "fill " + (X - 24) + " -60 -24 " + (X + 24) + " -55 24 dirt"); // dik genoeg voor een gat
        for (var a : new String[][] { { "head", "helmet" }, { "chest", "chestplate" }, { "legs", "leggings" }, { "feet", "boots" } }) cmd(sp, "item replace entity " + me + " armor." + a[0] + " with iron_" + a[1]);
        cmd(sp, "give " + me + " iron_sword"); cmd(sp, "give " + me + " cooked_beef 16"); cmd(sp, "give " + me + " cobblestone 32");
        cmd(sp, "difficulty normal"); cmd(sp, "time set midnight"); tp(ctx, sp, X + .5, dak ? -60 : -54, .5);
        cmd(sp, "effect give " + me + " hunger 6 200 true"); ctx.waitTicks(130); cmd(sp, "effect clear " + me);
        say(ctx, "@ai ga naar " + X + (dak ? " -60 -200" : " -54 -20")); ctx.waitTicks(40);
        cmd(sp, "damage " + me + " 14 generic");
        for (int k = 0; k < 4; k++) cmd(sp, "execute at " + me + " run summon phantom ~" + (k * 3 - 5) + " ~12 ~6 {PersistenceRequired:1b}");
        boolean dood = false; float laagst = 20; int t = 0;
        for (; t < 20 * 100; t += 10) {
            ctx.waitTicks(10); float hp = ctx.computeOnClient(c -> c.player.getHealth()); laagst = Math.min(laagst, hp); if (hp <= 0) { dood = true; break; }
            if (t % 300 == 0) { log("phantoms " + hoe + " na " + t / 20 + " s: hp " + hp + ", eten " + ctx.computeOnClient(c -> c.player.getFoodData().getFoodLevel()) + ", plek " + ctx.computeOnClient(c -> c.player.blockPosition().toShortString())); }
            if (t > 200 && hp >= 19) break;
        }
        if (!dak) { cmd(sp, "kill @e[type=phantom]"); ctx.waitTicks(200); check(ctx.computeOnClient(c -> c.player.getZ() < -5), "weer uit het gat en onderweg: " + ctx.computeOnClient(c -> c.player.blockPosition().toShortString())); }
        ctx.takeScreenshot("phantoms-" + (dak ? "dak" : "gat")); check(!dood && t < 20 * 100, "phantoms " + hoe + ": " + (dood ? "dood" : "hersteld") + " na " + t / 20 + " s, laagste hp " + laagst);
        cmd(sp, "kill @e[type=phantom]"); cmd(sp, "difficulty peaceful"); cmd(sp, "time set day"); say(ctx, "@ai stop"); ctx.waitTicks(100);
    }
    /** Alleen een silk touch pickaxe en een shovel: stone gaat met de pickaxe, maar voor cobblestone is er een andere nodig. */
    static void silkOnly(ClientGameTestContext ctx, TestServerContext sp) {
        String me = player(ctx); cmd(sp, "clear " + me); cmd(sp, "give " + me + " diamond_shovel"); cmd(sp, "give " + me + " diamond_pickaxe[enchantments={silk_touch:1,efficiency:5}]"); ctx.waitTicks(20);
        var r = ctx.computeOnClient(c -> { var old = Resources.rawWanted; try {
            Resources.rawWanted = "minecraft:cobblestone"; boolean kei = Resources.Dig.noPick(c, "minecraft:stone"); int t = Skills.bestTool(c, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            Resources.rawWanted = "minecraft:stone"; return kei + " " + Resources.Dig.noPick(c, "minecraft:stone") + " " + (t < 0 ? "niets" : Workbench.id(c.player.getInventory().getItem(t))); } finally { Resources.rawWanted = old; } });
        check(r.equals("true false minecraft:diamond_pickaxe"), "alleen silk touch: " + r);
    }
    /** Steen vol waterbronnen (30-12: 5 keer een gang met hetzelfde water), en halverwege 70 s weg zoals bij het wegleggen: daarna terug naar zijn gang. */
    static void bulkWater(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 5400; String me = player(ctx); area(ctx, sp, X, 0, 64); clear(sp, X - 48, -48, X + 48, 48); cmd(sp, "clear " + me);
        for (int x = -32; x < 32; x += 16) for (int z = -32; z < 32; z += 16) cmd(sp, "fill " + (X + x) + " -60 " + z + " " + (X + x + 15) + " -50 " + (z + 15) + " stone");
        var rnd = new Random(5); for (int k = 0; k < 30; k++) { int x = X - 30 + rnd.nextInt(60), y = -58 + rnd.nextInt(7), z = -30 + rnd.nextInt(60); if (Math.hypot(x - X, z) > 5) cmd(sp, "setblock " + x + " " + y + " " + z + " water"); }
        cmd(sp, "give " + me + " diamond_pickaxe[enchantments={efficiency:5,unbreaking:3}]"); cmd(sp, "give " + me + " cooked_beef 32"); cmd(sp, "give " + me + " cobblestone 32");
        sp.runOnServer(s -> { var p = s.getPlayerList().getPlayers().getFirst(); p.getAbilities().mayfly = true; p.onUpdateAbilities(); });
        tp(ctx, sp, X + .5, -46, .5); ctx.waitTicks(60); say(ctx, "@ai ga naar " + X + " -46 3"); ctx.waitTicks(3);
        var dig = new Resources.Dig("minecraft:cobblestone", "minecraft:stone", 700, List.of());
        java.util.function.Consumer<Skills.Task> duw = t -> ctx.runOnClient(c -> { try { var f = Brain.class.getDeclaredField("extra"); f.setAccessible(true); @SuppressWarnings("unchecked") var q = (Deque<Skills.Task>) f.get(brain()); q.push(t); } catch (Exception e) { throw new RuntimeException(e); } });
        duw.accept(dig); int got = 0, t = 0, los = 0, werk = 0, bron = 0; boolean weg = false;
        for (; t < 20 * 260 && got < 420; t += 5) {
            ctx.waitTicks(5); got = ctx.computeOnClient(c -> Skills.count(c, Skills.item("minecraft:cobblestone"))) - 32; werk += 5; if (!ctx.computeOnClient(c -> dig.doing()).contains("gang")) los++;
            if (got >= 60 + 130 * bron && bron < 3) { var r = ctx.computeOnClient(c -> new Object[] { c.player.blockPosition(), c.player.getDirection() }); var q = ((BlockPos) r[0]).relative((net.minecraft.core.Direction) r[1], 2).above(); bron++; cmd(sp, "setblock " + q.getX() + " " + q.getY() + " " + q.getZ() + " water"); log("water " + bron + " bij " + q.toShortString()); }
            if (!weg && got >= 200) { weg = true; log("na 200 weg, " + werk / 20 + " s"); duw.accept(new Skills.Wait(70)); ctx.waitTicks(20); tp(ctx, sp, X + 60.5, -60, 40.5); ctx.waitTicks(20 * 70); }
        }
        ctx.takeScreenshot("bulkwater"); check(got >= 420 && weg && bron == 3 && los < 60, "steen met water: " + got + " cobblestone in " + werk / 20 + " s, buiten een gang " + los / 4 + " s");
        say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** Lava die de client pas ziet als hij er vlakbij is (zoals een server die ore en lava verbergt): elke keer dat hij in een gang staat komt er
     * lava in het blok naast of voor hem. Hij moet dat dichtmaken of weggaan, zonder schade, en daarna verder minen. */
    static void bulkLava(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 5000; String me = player(ctx); area(ctx, sp, X, 0, 64); clear(sp, X - 48, -48, X + 48, 48); cmd(sp, "clear " + me);
        for (int x = -32; x < 32; x += 16) for (int z = -32; z < 32; z += 16) cmd(sp, "fill " + (X + x) + " -60 " + z + " " + (X + x + 15) + " -50 " + (z + 15) + " stone");
        cmd(sp, "give " + me + " diamond_pickaxe[enchantments={efficiency:5,unbreaking:3}]"); cmd(sp, "give " + me + " cooked_beef 32"); cmd(sp, "give " + me + " cobblestone 32"); cmd(sp, "difficulty normal"); cmd(sp, "gamerule spawn_mobs false");
        sp.runOnServer(s -> { var p = s.getPlayerList().getPlayers().getFirst(); p.getAbilities().mayfly = true; p.onUpdateAbilities(); });
        tp(ctx, sp, X + .5, -46, .5); ctx.waitTicks(60); say(ctx, "@ai ga naar " + X + " -46 3"); ctx.waitTicks(3);
        var dig = new Resources.Dig("minecraft:cobblestone", "minecraft:stone", 700, List.of());
        ctx.runOnClient(c -> { try { var f = Brain.class.getDeclaredField("extra"); f.setAccessible(true); @SuppressWarnings("unchecked") var q = (Deque<Skills.Task>) f.get(brain()); q.push(dig); } catch (Exception e) { throw new RuntimeException(e); } });
        float hp = 20; int got = 0, t = 0, keer = 0, brand = 0;
        for (; t < 20 * 200 && got < 400; t += 5) {
            ctx.waitTicks(5); var r = ctx.computeOnClient(c -> new Object[] { c.player.getHealth(), Skills.count(c, Skills.item("minecraft:cobblestone")), c.player.isOnFire(), c.player.blockPosition(), c.player.getDirection() });
            hp = Math.min(hp, (float) r[0]); got = (int) r[1]; if ((boolean) r[2]) brand++;
            if (t % 500 == 495 && keer < 5) { var q = ((BlockPos) r[3]).relative((net.minecraft.core.Direction) r[4], 2).above(keer % 3); keer++; cmd(sp, "setblock " + q.getX() + " " + q.getY() + " " + q.getZ() + " lava"); log("lava " + keer + " bij " + q.toShortString() + ", ik sta op " + ((BlockPos) r[3]).toShortString()); }
        }
        ctx.takeScreenshot("bulklava"); check(got >= 400 && keer >= 3 && hp >= 18 && brand == 0, "verborgen lava in de gang: " + got + " cobblestone in " + t / 20 + " s, laagste hp " + hp + ", in brand " + brand);
        say(ctx, "@ai stop"); ctx.waitTicks(20); cmd(sp, "difficulty peaceful");
    }
    /** Grondstof ver van huis met een tas vol spullen (2-1: 96 clay balls per rit): eerst de tas leeg, lege shulkers mee, ter plekke vullen en in één rit terug. */
    static void bigTrip(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 7600; String me = player(ctx); area(ctx, sp, X, 0, 48); clear(sp, X - 40, -40, X + 40, 40); cmd(sp, "clear " + me); cmd(sp, "gamerule spawn_mobs false");
        int F = X + 240; cmd(sp, "forceload add " + (F - 20) + " -20 " + (F + 20) + " 20"); ctx.waitTicks(40);
        cmd(sp, "fill " + (F - 16) + " -62 -16 " + (F + 16) + " -61 16 clay");
        var opslag = chests(sp, X - 12, -60, -8, List.of("dirt 64")); var leeg = chests(sp, X - 12, -60, 4, List.of("white_shulker_box", "white_shulker_box", "white_shulker_box", "white_shulker_box", "white_shulker_box")); var doel = chests(sp, X + 10, -60, 8, List.of());
        cmd(sp, "setblock " + X + " -60 12 crafting_table");
        for (int k = 0; k < 4; k++) cmd(sp, "give " + me + " diamond_pickaxe[enchantments={efficiency:" + (k + 1) + "}]");
        cmd(sp, "give " + me + " diamond_shovel[enchantments={efficiency:5,unbreaking:3}]"); cmd(sp, "give " + me + " cooked_beef 64"); cmd(sp, "give " + me + " cobblestone 111");
        for (var id : List.of("oak_log", "andesite", "diorite", "flint", "string", "bone")) cmd(sp, "give " + me + " " + id + " 5"); cmd(sp, "give " + me + " cooked_beef 1088");
        sp.runOnServer(s -> { var p = s.getPlayerList().getPlayers().getFirst(); p.getAbilities().mayfly = true; p.onUpdateAbilities(); });
        var all = new ArrayList<>(opslag); all.addAll(leeg); all.addAll(doel); know(ctx, sp, all); label(doel.getFirst(), "ritdoel");
        Memory.current.remember("base1", "minecraft:overworld", X, -60, 0, System.currentTimeMillis()); Memory.current.chooseHome("base1");
        Memory.current.vindplaats("clay", new Memory.Place("minecraft:overworld", F, -60, 0, System.currentTimeMillis()));
        tp(ctx, sp, X + .5, -60, .5); ctx.waitTicks(40);
        var order = new LinkedHashMap<String, Integer>(); order.put("minecraft:clay", 260);
        ClientMods.testMaterials = new ClientMods.Materials("Rit", order, false);
        say(ctx, "@ai haal en craft al deze items van deze schematic met de naam Rit stop alles in shulkerboxes en stop alle shulker boxes in de kist met tag ritdoel"); ctx.waitTicks(60); say(ctx, "@ai ja");
        int ritten = 0, t = 0; boolean weg = false; int meeste = 0;
        for (; t < 20 * 480; t += 10) {
            ctx.waitTicks(10); var r = ctx.computeOnClient(c -> new Object[] { c.player.getX(), Gather.draag(c, "minecraft:clay_ball"), ClientTests.idle(c) });
            boolean nu = (double) r[0] > F - 60; if (nu && !weg) ritten++; if (nu || (double) r[0] < X + 60) weg = nu; meeste = Math.max(meeste, (int) r[1]); if (t > 400 && (boolean) r[2]) break;
        }
        ClientMods.testMaterials = null; var got = inLabelled(sp, doel); ctx.takeScreenshot("groterit");
        check(ritten == 1 && got.getOrDefault("minecraft:clay@shulker", 0) >= 260, "grote rit: " + got + " in " + ritten + " ritten en " + t / 20 + " s, hooguit " + meeste + " clay balls bij me"); log("laatste: " + lastSaid(ctx, 6));
        say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    private static int lijst(ClientGameTestContext ctx, String naam, String id, int n, int sec) {
        var order = new LinkedHashMap<String, Integer>(); order.put(id, n); ClientMods.testMaterials = new ClientMods.Materials(naam, order, false);
        say(ctx, "@ai haal en craft al deze items van deze schematic met de naam " + naam + " stop alles in shulkerboxes en stop alle shulker boxes in de kist met tag lijstdoel"); ctx.waitTicks(60); say(ctx, "@ai ja");
        int t = 0; for (; t < 20 * sec; t += 10) { ctx.waitTicks(10); if (t > 400 && ctx.computeOnClient(ClientTests::idle)) break; }
        ClientMods.testMaterials = null; return t / 20;
    }
    private static List<BlockPos> lijstPlek(ClientGameTestContext ctx, TestServerContext sp, int X, List<String> voorraad) {
        String me = player(ctx); area(ctx, sp, X, 0, 48); clear(sp, X - 40, -40, X + 40, 40); cmd(sp, "clear " + me); cmd(sp, "gamerule spawn_mobs false");
        var all = new ArrayList<>(chests(sp, X - 12, -60, -8, voorraad)); all.addAll(chests(sp, X - 12, -60, 4, List.of("white_shulker_box", "white_shulker_box", "white_shulker_box"))); var doel = chests(sp, X + 10, -60, 8, List.of()); all.addAll(doel);
        cmd(sp, "setblock " + X + " -60 12 crafting_table"); cmd(sp, "give " + me + " cooked_beef 64");
        sp.runOnServer(s -> { var p = s.getPlayerList().getPlayers().getFirst(); p.getAbilities().mayfly = true; p.onUpdateAbilities(); });
        know(ctx, sp, all); label(doel.getFirst(), "lijstdoel"); Memory.current.remember("base1", "minecraft:overworld", X, -60, 0, System.currentTimeMillis()); Memory.current.chooseHome("base1");
        tp(ctx, sp, X + .5, -60, .5); ctx.waitTicks(40); return doel;
    }
    /** Hoeveel gaat er per keer mee: 3.000 stone_bricks uit 47 stapels stone hoort in 2 porties te kunnen, niet in 4 of meer. */
    static void portions(ClientGameTestContext ctx, TestServerContext sp) {
        var doel = lijstPlek(ctx, sp, 8000, java.util.Collections.nCopies(48, "stone 64")); int s = lijst(ctx, "Portie", "minecraft:stone_bricks", 3000, 240); var got = inLabelled(sp, doel);
        check(got.getOrDefault("minecraft:stone_bricks@shulker", 0) >= 3000, "porties: " + got + " in " + s + " s"); log("laatste: " + lastSaid(ctx, 5)); say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** Terwijl de smelter 1.000 cobblestone naar smooth stone smelt (twee keer door de smelter) maakt hij vlakbij vast de stone bricks. */
    static void smeltAside(ClientGameTestContext ctx, TestServerContext sp, boolean stil) {
        int X = 8800; var doel = lijstPlek(ctx, sp, X, java.util.stream.Stream.concat(java.util.Collections.nCopies(20, "cobblestone 64").stream(), java.util.Collections.nCopies(12, "deepslate_bricks 64").stream()).toList());
        var in = chests(sp, X + 14, -60, -10, List.of()).getFirst(); var uit = chests(sp, X + 14, -60, -4, List.of()).getFirst(); cmd(sp, "setblock " + (X + 18) + " -60 -7 furnace"); cmd(sp, "setblock " + (X + 18) + " -60 -6 furnace"); know(ctx, sp, List.of(in, uit)); label(in, "smelter invoer"); label(uit, "smelter uitvoer");
        var order = new LinkedHashMap<String, Integer>(); order.put("minecraft:smooth_stone", 1000); order.put("minecraft:deepslate_tiles", 700); ClientMods.testMaterials = new ClientMods.Materials("Smelt", order, false);
        say(ctx, "@ai haal en craft al deze items van deze schematic met de naam Smelt stop alles in shulkerboxes en stop alle shulker boxes in de kist met tag lijstdoel"); ctx.waitTicks(60); say(ctx, "@ai ja"); int t = 0; int meesteIn = 0, nuIn = 0;
        for (; t < 20 * (stil ? 260 : 330); t += 10) { ctx.waitTicks(10);
            if (stil) { nuIn = sp.computeOnServer(s -> { int n = 0; var a = (net.minecraft.world.Container) s.overworld().getBlockEntity(in); for (int i = 0; i < a.getContainerSize(); i++) n += a.getItem(i).getCount(); return n; }); meesteIn = Math.max(meesteIn, nuIn); if (meesteIn > 0 && nuIn == 0) break; continue; }
            sp.runOnServer(s -> { var l = s.overworld(); var a = (net.minecraft.world.Container) l.getBlockEntity(in); var b = (net.minecraft.world.Container) l.getBlockEntity(uit); int n = 5;
                for (int i = 0; i < a.getContainerSize() && n > 0; i++) { var st = a.getItem(i); boolean cob = st.is(net.minecraft.world.item.Items.COBBLESTONE); if (!cob && !st.is(net.minecraft.world.item.Items.STONE)) continue;
                    int k = Math.min(n, st.getCount()); var w = new net.minecraft.world.item.ItemStack(cob ? net.minecraft.world.item.Items.STONE : net.minecraft.world.item.Items.SMOOTH_STONE, k);
                    for (int j = 0; j < b.getContainerSize() && !w.isEmpty(); j++) { var q = b.getItem(j); if (q.isEmpty()) { b.setItem(j, w.copy()); w.setCount(0); } else if (q.is(w.getItem()) && q.getCount() < 64) { int m = Math.min(64 - q.getCount(), w.getCount()); q.grow(m); w.shrink(m); } }
                    int weg = k - w.getCount(); st.shrink(weg); n -= weg; a.setChanged(); b.setChanged(); } });
            if (t > 400 && ctx.computeOnClient(ClientTests::idle)) break; }
        ClientMods.testMaterials = null; var got = inLabelled(sp, doel);
        if (stil) { check(meesteIn > 900 && meesteIn < 1200 && nuIn == 0, "stille smelter: hooguit " + meesteIn + " erin en alles er weer uit na " + t / 20 + " s"); say(ctx, "@ai stop"); ctx.waitTicks(20); return; }
        check(got.getOrDefault("minecraft:smooth_stone@shulker", 0) >= 1000 && got.getOrDefault("minecraft:deepslate_tiles@shulker", 0) >= 700, "smelter met werk tussendoor: " + got + " in " + t / 20 + " s"); log("laatste: " + lastSaid(ctx, 5)); say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** Packed ice dat gewoon te hakken is, hoeft niet uit 9 keer zoveel ice. */
    static void packedIce(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 8400, F = X + 120; var doel = lijstPlek(ctx, sp, X, List.of("dirt 64")); cmd(sp, "forceload add " + (F - 20) + " -20 " + (F + 20) + " 20"); ctx.waitTicks(40);
        cmd(sp, "fill " + (F - 8) + " -62 -8 " + (F + 8) + " -60 8 packed_ice"); cmd(sp, "give " + player(ctx) + " diamond_pickaxe[enchantments={efficiency:5,unbreaking:3,silk_touch:1}]"); ctx.waitTicks(40);
        Memory.current.vindplaats("packed_ice", new Memory.Place("minecraft:overworld", F, -59, 0, System.currentTimeMillis()));
        Gather.packed = java.util.concurrent.CompletableFuture.completedFuture(new Biomes.Spot(F, -59, 0, "ice_spikes"));
        int s = lijst(ctx, "IJs", "minecraft:packed_ice", 300, 240); var got = inLabelled(sp, doel); ctx.takeScreenshot("heelijs");
        check(got.getOrDefault("minecraft:packed_ice@shulker", 0) >= 300, "packed ice heel gehakt: " + got + " in " + s + " s"); log("laatste: " + lastSaid(ctx, 5)); say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** Gravel op een steile, hobbelige helling (zoals windswept gravelly hills): hoe snel, en waar blijft de tijd? */
    static void digHill(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 6400; String me = player(ctx); area(ctx, sp, X, 0, 64); clear(sp, X - 48, -48, X + 48, 48); cmd(sp, "clear " + me);
        sp.runOnServer(s -> { var l = s.overworld(); var rnd = new Random(11);
            for (int x = -28; x <= 28; x++) for (int z = -28; z <= 28; z++) {
                int top = -60 + (int) Math.max(0, 22 - Math.hypot(x, z) * .85 + 2.2 * Math.sin(x * .55) + 2.2 * Math.cos(z * .45)), skin = 1 + (int) (1.6 + 1.6 * Math.sin(x * .3 + z * .2));
                boolean gras = Math.sin(x * .21 + 1) * Math.cos(z * .24) > .55;
                for (int y = -60; y <= top; y++) l.setBlock(new BlockPos(X + x, y, z), (y <= top - skin ? net.minecraft.world.level.block.Blocks.STONE : gras ? y == top ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK : net.minecraft.world.level.block.Blocks.DIRT : rnd.nextInt(14) == 0 ? net.minecraft.world.level.block.Blocks.STONE : net.minecraft.world.level.block.Blocks.GRAVEL).defaultBlockState(), 2);
            }
        });
        cmd(sp, "give " + me + " iron_shovel"); cmd(sp, "give " + me + " diamond_pickaxe[enchantments={efficiency:5,unbreaking:3}]"); cmd(sp, "give " + me + " cooked_beef 32");
        measure(ctx, sp, X, -30, "helling", new Resources.Dig("minecraft:gravel", "minecraft:gravel", 256, List.of()), "minecraft:gravel", 256, 400);
    }
    /** Clay op de bodem van een meer van 5 diep, met een helm met Respiration. */
    static void digClay(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 6800; String me = player(ctx); area(ctx, sp, X, 0, 64); clear(sp, X - 48, -48, X + 48, 48); cmd(sp, "clear " + me);
        sp.runOnServer(s -> { var l = s.overworld();
            for (int x = -28; x <= 28; x++) for (int z = -28; z <= 28; z++) {
                double d = Math.hypot(x, z) + 2 * Math.sin(x * .5) + 2 * Math.cos(z * .4); int bed = d > 24 ? -50 : -55 - (int) (1.2 + 1.2 * Math.sin(x * .25 + z * .3));
                boolean klei = Math.hypot(x - 6, z + 4) < 5 || Math.hypot(x + 9, z - 7) < 4;
                for (int y = -60; y <= -50; y++) l.setBlock(new BlockPos(X + x, y, z), (y > bed ? net.minecraft.world.level.block.Blocks.WATER : klei && y > bed - 3 ? net.minecraft.world.level.block.Blocks.CLAY : d > 24 && y == -50 ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK : net.minecraft.world.level.block.Blocks.DIRT).defaultBlockState(), 2);
            }
        });
        cmd(sp, "item replace entity " + me + " armor.head with netherite_helmet[enchantments={respiration:3,aqua_affinity:1}]");
        cmd(sp, "give " + me + " iron_shovel"); cmd(sp, "give " + me + " diamond_pickaxe[enchantments={efficiency:5,unbreaking:3}]"); cmd(sp, "give " + me + " cooked_beef 32");
        measure(ctx, sp, X, -44, "klei", new Resources.Dig("minecraft:clay_ball", "minecraft:clay", 64, List.of()), "minecraft:clay_ball", 256, 400);
    }
    /** Laat deze graaftaak lopen en telt per tik waar de tijd blijft. */
    private static void measure(ClientGameTestContext ctx, TestServerContext sp, int X, int y, String naam, Resources.Dig dig, String item, int goal, int seconden) {
        cmd(sp, "gamerule spawn_mobs false");
        sp.runOnServer(s -> { var p = s.getPlayerList().getPlayers().getFirst(); p.getAbilities().mayfly = true; p.onUpdateAbilities(); });
        tp(ctx, sp, X + .5, y, .5); ctx.waitTicks(60); say(ctx, "@ai ga naar " + X + " " + y + " 3"); ctx.waitTicks(3);
        ctx.runOnClient(c -> { try { var f = Brain.class.getDeclaredField("extra"); f.setAccessible(true); @SuppressWarnings("unchecked") var q = (Deque<Skills.Task>) f.get(brain()); q.push(dig); } catch (Exception e) { throw new RuntimeException(e); } });
        var where = new TreeMap<String, Integer>(); int t = 0, first = -1, got = 0; float hp = 20;
        for (; t < 20 * seconden; t++) {
            ctx.waitTicks(1);
            Object[] r = ctx.computeOnClient(c -> {
                boolean hit = c.options.keyAttack.isDown(); boolean on = c.hitResult instanceof net.minecraft.world.phys.BlockHitResult b && b.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK;
                String d = dig.doing().replaceAll("-?\\d+, -?\\d+, -?\\d+", "").replaceAll("\\d+", "#");
                return new Object[] { (hit && on ? "SLAAT " + World.id(c.level.getBlockState(((net.minecraft.world.phys.BlockHitResult) c.hitResult).getBlockPos())).replace("minecraft:", "") + " met " + c.player.getMainHandItem().getItem() : d) + (c.player.onGround() ? "" : " (lucht)"), Skills.count(c, Skills.item(item)), c.player.getHealth() };
            });
            got = (int) r[1]; hp = Math.min(hp, (float) r[2]); if (first < 0 && got > 0) first = t; if (first >= 0) where.merge((String) r[0], 1, Integer::sum);
            if (got >= goal) break;
        }
        int ticks = Math.max(1, t - Math.max(0, first)); ctx.takeScreenshot(naam);
        where.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(16).forEach(e -> log(naam + " tikken " + e.getValue() + " (" + e.getValue() * 100 / ticks + "%) " + e.getKey()));
        check(got >= goal && hp > 15, naam + ": " + got + "/" + goal + " in " + ticks / 20 + " s, " + (long) got * 72000 / ticks + " per uur, laagste hp " + hp);
        say(ctx, "@ai stop"); ctx.waitTicks(40);
    }
    /** Hoe snel gaat het minen van grote hoeveelheden? Een berg met andesite, dirt, een grot en lava erin; telt per tik waar de tijd blijft. */
    static void bulk(ClientGameTestContext ctx, TestServerContext sp, String item, String block, String rock, int goal) {
        int X = rock.equals("stone") ? 4200 : 4600; String me = player(ctx); area(ctx, sp, X, 0, 64); clear(sp, X - 48, -48, X + 48, 48); cmd(sp, "clear " + me);
        for (int x = -32; x < 32; x += 16) for (int z = -32; z < 32; z += 16) cmd(sp, "fill " + (X + x) + " -60 " + z + " " + (X + x + 15) + " " + (-50 + (x + z + 64) / 16) + " " + (z + 15) + " " + rock);
        var rnd = new Random(7); String[] mix = { "andesite", "dirt", "coal_ore", "granite" };
        for (int k = 0; k < 40; k++) { int x = X - 30 + rnd.nextInt(56), y = -59 + rnd.nextInt(9), z = -30 + rnd.nextInt(56), r = 1 + rnd.nextInt(3); cmd(sp, "fill " + x + " " + y + " " + z + " " + (x + r) + " " + (y + Math.min(r, 2)) + " " + (z + r) + " " + mix[k % 4] + " replace " + rock); }
        cmd(sp, "fill " + (X + 6) + " -56 6 " + (X + 12) + " -54 9 air"); cmd(sp, "setblock " + (X + 9) + " -56 7 lava");
        cmd(sp, "give " + me + " diamond_pickaxe[enchantments={efficiency:5,unbreaking:3}]"); cmd(sp, "give " + me + " diamond_shovel[enchantments={efficiency:5}]"); cmd(sp, "give " + me + " cooked_beef 32");
        sp.runOnServer(s -> { var p = s.getPlayerList().getPlayers().getFirst(); p.getAbilities().mayfly = true; p.onUpdateAbilities(); });
        tp(ctx, sp, X + .5, -40, .5); ctx.waitTicks(60);
        say(ctx, "@ai ga naar " + X + " -40 3"); ctx.waitTicks(3);
        var dig = new Resources.Dig(item, block, goal, List.of());
        ctx.runOnClient(c -> { try { var f = Brain.class.getDeclaredField("extra"); f.setAccessible(true); @SuppressWarnings("unchecked") var q = (Deque<Skills.Task>) f.get(brain()); q.push(dig); } catch (Exception e) { throw new RuntimeException(e); } });
        var where = new TreeMap<String, Integer>(); int t = 0, first = -1, got = 0; long t0 = System.currentTimeMillis(); float hp = 20;
        for (; t < 20 * 900; t++) {
            ctx.waitTicks(1);
            Object[] r = ctx.computeOnClient(c -> {
                boolean hit = c.options.keyAttack.isDown(); boolean on = c.hitResult instanceof net.minecraft.world.phys.BlockHitResult b && b.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK;
                String d = dig.doing().replaceAll("-?\\d+, -?\\d+, -?\\d+", "").replaceAll("\\d+", "#");
                return new Object[] { (hit && on ? "SLAAT " + (c.gameMode.isDestroying() ? "breekt" : "wacht") : d) + (c.player.onGround() ? "" : " (lucht)"), Skills.count(c, Skills.item(item)), c.player.getHealth() };
            });
            got = (int) r[1]; hp = Math.min(hp, (float) r[2]); if (first < 0 && got > 0) first = t; if (first >= 0) where.merge((String) r[0], 1, Integer::sum);
            if (got >= goal) break;
        }
        int ticks = Math.max(1, t - Math.max(0, first)); ctx.takeScreenshot("bulk-" + rock);
        where.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(16).forEach(e -> log("bulk " + rock + " tikken " + e.getValue() + " (" + e.getValue() * 100 / ticks + "%) " + e.getKey()));
        log("bulk " + rock + ": aanloop " + first + " tikken, " + ticks + " tikken voor " + got + ", per tik " + (System.currentTimeMillis() - t0) / Math.max(1, t) + " ms");
        check(got >= goal && hp > 15, "bulk " + rock + ": " + got + "/" + goal + ", " + (long) got * 72000 / ticks + " per uur, laagste hp " + hp);
        // En er daarna ook weer uit: naar een punt boven de berg.
        ctx.runOnClient(c -> { try { var f = Brain.class.getDeclaredField("extra"); f.setAccessible(true); ((Deque<?>) f.get(brain())).clear(); } catch (Exception e) { throw new RuntimeException(e); } });
        say(ctx, "@ai stop"); ctx.waitTicks(20); say(ctx, "@ai ga naar " + (X - 20) + " -40 -20"); int uit = 0;
        for (; uit < 20 * 60; uit += 5) { ctx.waitTicks(5); if (ctx.computeOnClient(c -> c.player.position().distanceTo(new net.minecraft.world.phys.Vec3(X - 19.5, -40, -19.5)) < 5)) break; }
        check(uit < 20 * 60, "uit de gang naar boven in " + uit / 20 + " s"); say(ctx, "@ai stop"); ctx.waitTicks(40);
    }
    /** Dood in de lucht: de spullen liggen 30 blokken lager op de grond. */
    static void lostGear(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 3000; String me = player(ctx); area(ctx, sp, X, 0, 60); clear(sp, X - 40, -40, X + 40, 40); cmd(sp, "clear " + me); cmd(sp, "setworldspawn " + X + " -60 30"); cmd(sp, "spawnpoint " + me + " " + X + " -60 30");
        cmd(sp, "gamemode survival " + me); for (String g : List.of("netherite_chestplate", "netherite_boots", "netherite_axe", "bow", "white_shulker_box", "basalt 64", "spruce_log 64")) cmd(sp, "give " + me + " " + g);
        cmd(sp, "setblock " + X + " -29 -20 stone"); tp(ctx, sp, X + .5, -28, -19.5); ctx.waitTicks(40);
        log("dood op " + ctx.computeOnClient(c -> c.player.blockPosition().toShortString())); cmd(sp, "setblock " + X + " -29 -20 air"); cmd(sp, "kill " + me);
        boolean ok = true; try { ctx.waitFor(c -> c.player != null && c.player.isAlive() && inHand(c) >= 7, 20 * 75); } catch (AssertionError e) { ok = false; }
        check(ok, "spullen na doodgaan terug: " + ctx.computeOnClient(Scenarios::inHand) + " van 7 soorten"); say(ctx, "@ai stop"); ctx.waitTicks(40);
    }
    static int inHand(net.minecraft.client.Minecraft c) { var s = new HashSet<String>(); for (int i = 0; i < 41; i++) { var st = c.player.getInventory().getItem(i); if (!st.isEmpty()) s.add(Workbench.id(st)); } return s.size(); }
    /** Eén gevulde shulker is niet te bereiken (30-12: vast bij nr. 372, daarna bleven er 26 staan en telde hij die als kwijt). */
    static void walledIn(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 1800; area(ctx, sp, X, 0, 40); clear(sp, X - 30, -30, X + 30, 30); String me = player(ctx); cmd(sp, "clear " + me);
        var want = new LinkedHashMap<String, Integer>(); want.put("minecraft:dirt", 64 * 27); want.put("minecraft:granite", 64 * 27); want.put("minecraft:diorite", 64 * 10);
        var all = new ArrayList<>(chests(sp, X - 12, -60, -8, stacks(want)));
        all.addAll(chests(sp, X + 8, -60, -8, List.of("white_shulker_box", "white_shulker_box", "white_shulker_box", "white_shulker_box")));
        var target = chests(sp, X + 5, -60, 10, List.of()); all.addAll(target); know(ctx, sp, all); label(target.getFirst(), "muurtje"); tp(ctx, sp, X + .5, -60, .5);
        ClientMods.testMaterials = new ClientMods.Materials("Muurtje", want, false);
        say(ctx, "@ai haal en craft al deze items van deze schematic met de naam Muurtje stop alles in shulkerboxes en stop alle shulker boxes in de kist met tag muurtje");
        ctx.waitTicks(60); say(ctx, "@ai ja");
        BlockPos[] eerste = { null };
        ctx.waitFor(c -> { try {
            var f = Gather.class.getDeclaredField("ours"); f.setAccessible(true); if (Gather.current == null) return false;
            var l = ((Set<?>) f.get(Gather.current)).stream().map(q -> (BlockPos) q).filter(q -> World.id(c.level.getBlockState(q)).endsWith("shulker_box")).toList();
            if (l.size() == 1) eerste[0] = l.getFirst(); return l.size() >= 2 && eerste[0] != null;
        } catch (Exception e) { throw new RuntimeException(e); } }, 20 * 150);
        for (int[] d : new int[][] { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 0, 1 }, { 0, 0, -1 }, { 0, 1, 0 } }) cmd(sp, "setblock " + (eerste[0].getX() + d[0]) + " " + (eerste[0].getY() + d[1]) + " " + (eerste[0].getZ() + d[2]) + " bedrock");
        untilIdle(ctx, 20 * 300); ClientMods.testMaterials = null;
        target.add(target.getFirst().east()); target.add(target.getFirst().west()); var in = inLabelled(sp, target); int boxes = in.getOrDefault("minecraft:white_shulker_box", 0);
        check(boxes == 2, "ingesloten shulker: de andere twee liggen in de kist: " + in);
        check(in.getOrDefault("minecraft:diorite@shulker", 0) == 640, "ingesloten shulker: niets dubbel gehaald");
    }
    /** Water buckets halen met een tas vol grondstoffen voor een later item (30-12: 3 keer "Niets om weg te leggen", 37 keer een bucket
     * willen craften met een volle tas, en toen overgeslagen). */
    static void fullBuckets(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 1400; area(ctx, sp, X, 0, 40); clear(sp, X - 30, -30, X + 30, 30); String me = player(ctx); cmd(sp, "clear " + me);
        cmd(sp, "forceload add " + (X + 80) + " -20 " + (X + 120) + " 20"); cmd(sp, "fill " + (X + 96) + " -61 -6 " + (X + 106) + " -61 6 water");
        var spare = chests(sp, X - 20, -60, 10, List.of("iron_block 6")); var boxes = chests(sp, X + 10, -60, -15, List.of("white_shulker_box", "white_shulker_box", "white_shulker_box")); var target = chests(sp, X + 5, -60, 15, List.of());
        var all = new ArrayList<>(boxes); all.addAll(spare); all.addAll(target);
        cmd(sp, "setblock " + X + " -60 12 crafting_table"); know(ctx, sp, all); label(target.getFirst(), "emmers");
        // Observers kan hij niet meteen maken (geen quartz), dus de buckets komen eerst en alles in de tas is grondstof voor later.
        String[] vol = { "cobblestone 64", "redstone 64" };
        for (int i = 0; i < 34; i++) cmd(sp, "item replace entity " + me + " container." + i + " with " + vol[i % 2]);
        cmd(sp, "item replace entity " + me + " container.34 with iron_pickaxe"); tp(ctx, sp, X + .5, -60, .5);
        var want = new LinkedHashMap<String, Integer>(); want.put("minecraft:water_bucket", 6); want.put("minecraft:observer", 300);
        order(ctx, "Emmers", "emmers", want, 6);
        target.add(target.getFirst().east()); target.add(target.getFirst().west()); var in = inLabelled(sp, target);
        check(in.getOrDefault("minecraft:water_bucket@shulker", 0) >= 6, "buckets met een tas vol grondstoffen: " + in);
    }
    /** Midden in een stap voor de overworld ongemerkt in de nether, met "ik verwacht een wissel" nog aan (30-12: 5 minuten birch zoeken in
     * de nether). Hij moet de stap stoppen, door het portaal terug en de lijst afmaken. */
    static void lost(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 800; String net = "execute in minecraft:the_nether run ";
        area(ctx, sp, X, 0, 48); clear(sp, X - 40, -40, X + 40, 40);
        chestWith(sp, X + 30, -61, 0, "birch_log 64", "white_shulker_box"); chestWith(sp, X - 30, -61, 0, "iron_ingot 64"); chestWith(sp, X, -61, 30);
        for (int[] q : new int[][] { { X + 30, 0 }, { X - 30, 0 }, { X, 30 } }) { tp(ctx, sp, q[0] + .5, -61, q[1] - 1.5); open(ctx, q[0], -61, q[1]); }
        try { memory().label(OW, X, -61, 30, "ver"); } catch (Exception e) { throw new RuntimeException(e); }
        cmd(sp, net + "forceload add 80 -20 120 20"); ctx.waitTicks(100);
        cmd(sp, net + "fill 82 59 -18 118 59 18 netherrack"); cmd(sp, net + "fill 82 60 -18 118 72 18 air");
        cmd(sp, net + "fill 99 59 0 102 63 0 obsidian"); cmd(sp, net + "fill 100 60 0 101 62 0 nether_portal[axis=x]");
        tp(ctx, sp, X + .5, -61, .5); cmd(sp, "give " + player(ctx) + " cooked_beef 32");
        var want = new LinkedHashMap<String, Integer>(); want.put("minecraft:birch_log", 40); want.put("minecraft:iron_ingot", 40);
        ClientMods.testMaterials = new ClientMods.Materials("ver", want, false);
        say(ctx, "@ai haal en craft al deze items van deze schematic met de naam ver stop alles in shulkerboxes en stop alle shulker boxes in de kist met tag ver");
        ctx.waitTicks(40); say(ctx, "@ai ja");
        ctx.waitFor(c -> { try { var f = Gather.class.getDeclaredField("batch"); f.setAccessible(true); return Gather.current != null && f.get(Gather.current) != null && c.player.getX() > 805; } catch (Exception e) { throw new RuntimeException(e); } }, 1200);
        ctx.runOnClient(c -> Resources.Nether.expectT = System.currentTimeMillis());
        cmd(sp, net + "tp " + player(ctx) + " 101 60 0.5"); ctx.waitTicks(15); cmd(sp, net + "tp " + player(ctx) + " 101 60 4.5");
        ctx.waitTicks(20); check(ctx.computeOnClient(c -> c.level.dimension().identifier().toString()).endsWith("the_nether"), "verdwaald: staat in de nether");
        boolean back = true; try { ctx.waitFor(c -> c.level != null && c.level.dimension().identifier().toString().equals(OW), 1200); } catch (AssertionError e) { back = false; ctx.takeScreenshot("verdwaald"); }
        check(back, "verdwaald: zelf terug naar de overworld");
        untilIdle(ctx, 20 * 240);
        var box = contents(sp, X, -61, 30);
        check(box.getOrDefault("minecraft:birch_log@shulker", 0) + box.getOrDefault("minecraft:birch_log", 0) >= 40 && box.getOrDefault("minecraft:iron_ingot@shulker", 0) + box.getOrDefault("minecraft:iron_ingot", 0) >= 40, "verdwaald: lijst daarna af: " + box);
        ClientMods.testMaterials = null;
    }
    /** Eigen netherite pickaxe uit een kist terugpakken; die van een ander (andere enchants) blijft liggen. Daarna niet meer weg te leggen. */
    static void ownBack(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 4200; String me = player(ctx); area(ctx, sp, X, 0, 32); cmd(sp, "clear " + me);
        chestWith(sp, X + 6, -61, 0, "netherite_pickaxe[enchantments={fortune:3,efficiency:5}]", "netherite_pickaxe[enchantments={silk_touch:1,efficiency:5}]");
        tp(ctx, sp, X + 6.5, -61, -1.5); open(ctx, X + 6, -61, 0);
        cmd(sp, "give " + me + " netherite_pickaxe[enchantments={fortune:3,efficiency:5}]"); ctx.waitTicks(20);
        ctx.runOnClient(c -> { try { var m = memory(); m.ownGear(Owned.player(c), Owned.gearAll(c)); } catch (Exception e) { throw new RuntimeException(e); } });
        say(ctx, "@ai leg 1 netherite_pickaxe in de kist bij " + (X + 6) + " -61 0"); ctx.waitTicks(100);
        check(ctx.computeOnClient(c -> Owned.gearAll(c).size()) == 1, "eigen pickaxe blijft bij hem");
        cmd(sp, "clear " + me); ctx.waitTicks(20);
        say(ctx, "@ai pak je eigen gear terug uit " + (X + 6) + " -61 0"); ctx.waitTicks(20 * 12);
        String got = ctx.computeOnClient(c -> Owned.gearAll(c).toString()); check(got.contains("fortune") && !got.contains("silk"), "eigen gear terug: " + got);
        say(ctx, "@ai pak je eigen gear terug uit " + (X + 6) + " -61 0"); ctx.waitTicks(20 * 8);
        got = ctx.computeOnClient(c -> Owned.gearAll(c).toString()); check(!got.contains("silk"), "die van een ander blijft liggen: " + got);
        cmd(sp, "clear " + me); cmd(sp, "give " + me + " netherite_shovel"); cmd(sp, "give " + me + " diamond_pickaxe[enchantments={silk_touch:1,efficiency:5}]"); ctx.waitTicks(20);
        say(ctx, "@ai je gear zijn van jou"); ctx.waitTicks(40);
        String own = ctx.computeOnClient(c -> { try { return memory().ownGear(Owned.player(c)).toString(); } catch (Exception e) { return e.toString(); } }); check(own.contains("silk_touch") && own.contains("fortune"), "eigen gear aangevuld, niet vervangen: " + own);
        cmd(sp, "give " + me + " diamond_shovel[enchantments={silk_touch:1}]"); cmd(sp, "clear " + me + " netherite_shovel"); ctx.waitTicks(10);
        check(ctx.computeOnClient(c -> Skills.bestTool(c, net.minecraft.world.level.block.Blocks.CLAY.defaultBlockState())) < 0, "clay niet met silk touch");
        String tool = ctx.computeOnClient(c -> { int i = Skills.bestTool(c, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()); return i < 0 ? "hand" : Workbench.id(c.player.getInventory().getItem(i)); }); check(tool.equals("minecraft:diamond_pickaxe"), "stone met de silk touch pickaxe: " + tool);
    }
    /** Clay met een water bucket in de hand en geen shovel (2-1): hij maakt er eerst een en hakt daarmee. */
    static void shovel(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 4700; String me = player(ctx); area(ctx, sp, X, 0, 48); cmd(sp, "clear " + me);
        cmd(sp, "fill " + (X + 24) + " -61 -6 " + (X + 35) + " -61 5 clay");
        tp(ctx, sp, X + .5, -60, .5);
        for (var i : List.of("water_bucket", "iron_ingot 4", "stick 16", "crafting_table", "cooked_beef 16")) cmd(sp, "give " + me + " " + i);
        ctx.waitTicks(20); cmd(sp, "give " + me + " diamond_pickaxe"); ctx.waitTicks(20);
        check(ctx.computeOnClient(c -> Skills.bestTool(c, net.minecraft.world.level.block.Blocks.CLAY.defaultBlockState())) < 0 && ctx.computeOnClient(c -> { int i = Skills.handSlot(c); return i >= 0 && c.player.getInventory().getItem(i).isEmpty(); }), "clay zonder shovel: lege hand, geen bucket of pickaxe");
        ctx.waitTicks(20); say(ctx, "@ai verzamel 400 clay_ball"); int t = 0, n = 0, bucket = 0, schep = 0;
        for (; t < 20 * 150 && n < 400; t += 5) {
            ctx.waitTicks(5); n = ctx.computeOnClient(c -> Skills.count(c, Skills.item("minecraft:clay_ball")));
            String hand = ctx.computeOnClient(c -> c.options.keyAttack.isDown() && c.hitResult instanceof net.minecraft.world.phys.BlockHitResult b && World.id(c.level.getBlockState(b.getBlockPos())).equals("minecraft:clay") ? Workbench.id(c.player.getMainHandItem()) : "");
            if (hand.endsWith("bucket")) bucket++; if (hand.endsWith("_shovel")) schep++;
        }
        ctx.takeScreenshot("schep"); check(n >= 400 && bucket == 0 && schep > 0, "clay met een shovel: " + n + "/400 in " + t / 20 + " s, met shovel " + schep + "x, met bucket " + bucket + "x"); say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** Wheat verbouwen terwijl er binnen 40 blokken geen gras is (30-12: midden in de opslag). */
    static void farAway(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 3600; String me = player(ctx); area(ctx, sp, X, 0, 80);
        for (int x = -48; x < 48; x += 32) cmd(sp, "fill " + (X + x) + " -61 -48 " + (X + x + 31) + " -61 47 stone");
        tp(ctx, sp, X + .5, -60, .5); cmd(sp, "clear " + me); cmd(sp, "give " + me + " stone_hoe"); cmd(sp, "give " + me + " wheat_seeds 32"); cmd(sp, "give " + me + " bone_meal 128"); ctx.waitTicks(40);
        say(ctx, "@ai ga naar " + X + " -60 3"); ctx.waitTicks(3);
        ctx.runOnClient(c -> { try { var q0 = Brain.class.getDeclaredField("extra"); q0.setAccessible(true); @SuppressWarnings("unchecked") var q = (Deque<Skills.Task>) q0.get(brain()); q.push(new WheatPlot(25)); } catch (Exception e) { throw new RuntimeException(e); } });
        boolean ok = true; try { ctx.waitFor(c -> Skills.count(c, Skills.item("minecraft:wheat")) >= 25, 20 * 120); } catch (AssertionError e) { ok = false; ctx.takeScreenshot("veldje"); }
        check(ok, "wheat verbouwen op gras verderop: " + ctx.computeOnClient(c -> Skills.count(c, Skills.item("minecraft:wheat")))); say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** Nieuwe lava midden in mijn eigen gang terug naar het portaal in de nether (30-12: dezelfde route geprobeerd en gestopt). */
    static void detour(ClientGameTestContext ctx, TestServerContext sp, boolean direct) {
        String net = "execute in minecraft:the_nether run ", me = player(ctx); area(ctx, sp, 800, 0, 16);
        cmd(sp, net + "forceload add 90 -20 200 20"); ctx.waitTicks(100);
        for (int x = 96; x < 192; x += 24) cmd(sp, net + "fill " + x + " 50 -14 " + (x + 23) + " 76 14 netherrack");
        cmd(sp, net + "fill 98 60 -4 108 66 4 air"); cmd(sp, net + "fill 99 59 0 102 63 0 obsidian"); cmd(sp, net + "fill 100 60 0 101 62 0 nether_portal[axis=x]");
        cmd(sp, net + "fill 108 60 2 180 61 2 air"); cmd(sp, net + "fill 178 60 0 183 63 5 air");
        cmd(sp, "give " + me + " diamond_pickaxe"); cmd(sp, "give " + me + " cooked_beef 32");
        cmd(sp, net + "tp " + me + " 180 60 2.5"); ctx.waitTicks(60);
        cmd(sp, net + "setblock 145 62 2 lava"); ctx.waitTicks(100);
        sp.runOnServer(s -> { var p = s.getPlayerList().getPlayers().getFirst(); p.getAbilities().mayfly = true; p.onUpdateAbilities(); }); ctx.waitTicks(20);
        ctx.runOnClient(c -> { Resources.Nether.cameAt = new BlockPos(100, 60, 0); Resources.Nether.cameDim = "minecraft:the_nether"; });
        say(ctx, "@ai ga naar 180 60 4"); ctx.waitTicks(5);
        ctx.runOnClient(c -> { try { var f = Brain.class.getDeclaredField("extra"); f.setAccessible(true); @SuppressWarnings("unchecked") var q = (Deque<Skills.Task>) f.get(brain()); q.push(direct ? DigOut.naar(new BlockPos(100, 60, 1)) : Resources.Nether.back(c)); } catch (Exception e) { throw new RuntimeException(e); } });
        boolean ok = true; int t = 0; for (; t < 20 * 150; t += 20) { ctx.waitTicks(20); if (direct && ctx.computeOnClient(c -> c.player.blockPosition().distSqr(new BlockPos(100, 60, 1)) < 9) || ctx.computeOnClient(c -> c.level != null && c.level.dimension().identifier().toString().equals(OW))) break; }
        ok = t < 20 * 150; ctx.takeScreenshot("omleiding");
        check(ok, "om nieuwe lava heen terug naar de overworld in " + t / 20 + " s, hp " + ctx.computeOnClient(c -> c.player.getHealth())); say(ctx, "@ai stop"); ctx.waitTicks(20);
    }
    /** Eén reis naar x y z; meet hoe lang hij ergens binnen 1,5 blok bleef hangen. */
    static void trip(ClientGameTestContext ctx, String name, int x, int y, int z, int maxTicks, Skills.Task first) {
        say(ctx, "@ai ga naar " + x + " " + y + " " + z);
        if (first != null) ctx.runOnClient(c -> { try { var f = Brain.class.getDeclaredField("extra"); f.setAccessible(true); @SuppressWarnings("unchecked") var q = (Deque<Skills.Task>) f.get(brain()); q.push(first); } catch (Exception e) { throw new RuntimeException(e); } });
        net.minecraft.world.phys.Vec3 at = null; int still = 0, worst = 0, t = 0; net.minecraft.world.phys.Vec3 where = null;
        for (; t < maxTicks; t += 5) {
            ctx.waitTicks(5);
            var p = ctx.computeOnClient(c -> c.player.position());
            if (p.distanceTo(new net.minecraft.world.phys.Vec3(x + .5, y, z + .5)) < 2.5) break;
            if (at == null || p.distanceTo(at) > 1.5) { at = p; still = 0; } else if ((still += 5) > worst) { worst = still; where = p; }
        }
        check(t < maxTicks && worst <= 140, "muur, " + name + ": " + (t < maxTicks ? "aangekomen na " + t / 20 + " s" : "niet aangekomen") + ", langst stil " + worst / 20.0 + " s bij " + where);
        ctx.takeScreenshot("muur-" + name.replace(' ', '-')); say(ctx, "@ai stop"); ctx.waitTicks(40);
    }
    /** Een nis van 2 breed onder een laag dak, zoals in de xp farm: een open trapdoor in de ene kolom, de uitgang in de andere.
     * Alleen precies in het midden van de goede kolom kan hij eruit (28-12: 4,5 minuut vast, een paar honderdsten te ver opzij). */
    static void niche(ClientGameTestContext ctx, TestServerContext sp) {
        cmd(sp, "gamemode creative " + player(ctx));
        area(ctx, sp, 600, 0, 48); clear(sp, 570, -30, 630, 30);
        // Kolommen x 599 (uitgang) en 600 (de plek), nis op z 0 en 1, uitgang omhoog op z -1.
        cmd(sp, "fill 594 -59 -1 606 -57 3 stone"); cmd(sp, "fill 594 -56 0 606 -55 3 stone");
        cmd(sp, "fill 599 -58 0 600 -57 0 air"); cmd(sp, "fill 599 -58 -1 600 -57 -1 air");
        for (var q : List.of("599 -58 0", "600 -58 0", "599 -58 -1")) cmd(sp, "setblock " + q + " spruce_trapdoor[half=bottom,open=false]");
        cmd(sp, "setblock 600 -58 -1 stone"); cmd(sp, "setblock 600 -57 0 spruce_trapdoor[facing=south,open=true,half=bottom]");
        int[][] pts = { { 599, -47, -4 }, { 600, -56, -4 }, { 599, -56, -1 }, { 599, -57, -1 }, { 599, -58, -1 }, { 599, -58, 0 }, { 600, -58, 0 } };
        try { for (int i = 0; i < pts.length; i++) memory().remember("nis ingang" + (i == 0 ? "" : " " + (i + 1)), OW, pts[i][0], pts[i][1], pts[i][2], System.currentTimeMillis()); } catch (Exception e) { throw new RuntimeException(e); }
        for (double x : new double[] { 600.7, 599.75, 599.5 }) {
            cmd(sp, "tp " + player(ctx) + " " + x + " -57.8125 0.4875 90 0"); ctx.waitTicks(30);
            trip(ctx, "uit de nis vanaf x " + x, 620, -50, -10, 900, null);
        }
        // Een grove vlucht vanaf de rand: botst tegen de trapdoor en moet zelf naar het midden.
        cmd(sp, "tp " + player(ctx) + " 599.76 -57.8125 0.4875 90 0"); ctx.waitTicks(30);
        var grof = ctx.computeOnClient(c -> { var f = Skills.Fly.to(c, 599, -58, -1, "Grof uit de nis"); f.raw = true; f.deel = true; return f; });
        trip(ctx, "grof uit de nis", 620, -50, -10, 900, grof);
        cmd(sp, "gamemode survival " + player(ctx));
    }
    /** Blijft blind tegen de muur in het oosten duwen en springen, zoals op 28-12, tot de bewaking het zoveel keer merkte. */
    static final class Duw implements Skills.Task {
        private final int keer; private int beurt = Muur.beurt(), n; Duw(int keer) { this.keer = keer; }
        public String titel() { return "Blind duwen"; }
        public String doing() { return "poging " + System.currentTimeMillis(); } // verandert steeds: dat mag de bewaking niet foppen
        public Skills.Status tick(net.minecraft.client.Minecraft c, Hands h) {
            if (beurt != Muur.beurt()) { beurt = Muur.beurt(); if (++n >= keer) { Skills.Walk.stop(c, h); return Skills.Status.done(""); } }
            Muur.reis(c.player.getX() + 50, c.player.getY(), c.player.getZ(), System.currentTimeMillis()); Muur.kant(50, 0, 0);
            Skills.turn(c, -90, 0, 5); h.hold(c, Hands.Key.VOORUIT, true); h.hold(c, Hands.Key.SPRING, true); return Skills.Status.BUSY;
        }
    }
    /** Een halve draai (28-12: van oost naar west vloog hij 3 minuten achteruit, de blik bleef binnen één stap van oost). */
    static void turnAround(ClientGameTestContext ctx, TestServerContext sp) {
        cmd(sp, "gamemode creative " + player(ctx));
        area(ctx, sp, 600, 0, 60); clear(sp, 540, -10, 660, 10);
        boolean[] vast = { false };
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.START_CLIENT_TICK.register(c -> { if (vast[0] && c.player != null) c.player.setYRot(-90); });
        for (int k = 0; k < 4; k++) {
            float yaw0 = new float[] { -90, 270, 0, -90 }[k]; boolean lock = k >= 2; vast[0] = false;
            tp(ctx, sp, 640.5, -50, .5); ctx.waitTicks(5);
            ctx.runOnClient(c -> { c.player.setYRot(yaw0); c.player.setXRot(8); c.player.getAbilities().flying = true; c.player.onUpdateAbilities(); });
            vast[0] = lock;
            say(ctx, "@ai ga naar 560 -50 0");
            var log = new StringBuilder(); int back = 0, t = 0;
            double x = 641, yaw = 0;
            for (; t < 80; t += 2) {
                ctx.waitTicks(2);
                x = ctx.computeOnClient(c -> c.player.getX()); yaw = ctx.computeOnClient(c -> (double) c.player.getYRot());
                boolean moving = x < 637 && x > 566; if (moving && Math.abs(Skills.wrap(yaw - 90)) > 90) back += 2;
                if (t < 60) log.append(Math.round(x)).append('/').append(Math.round(yaw)).append(' ');
            }
            check(x < 636 && Math.abs(Skills.wrap(yaw - 90)) < 20 && back == 0, "draai vanaf yaw " + yaw0 + (lock ? " met vergrendelde yaw" : "") + ": " + t / 20.0 + " s, " + back / 20.0 + " s achteruit; " + log);
            say(ctx, "@ai stop"); ctx.waitTicks(20);
        }
        vast[0] = false;
        cmd(sp, "gamemode survival " + player(ctx));
    }
    static void walls(ClientGameTestContext ctx, TestServerContext sp) {
        cmd(sp, "give " + player(ctx) + " diamond_pickaxe"); cmd(sp, "give " + player(ctx) + " bread 32");
        // Lopend: een U van steen, open aan de verkeerde kant.
        area(ctx, sp, 300, 0, 48); clear(sp, 270, -30, 340, 30);
        cmd(sp, "fill 306 -60 -8 306 -56 8 stone"); cmd(sp, "fill 296 -60 -8 306 -56 -8 stone"); cmd(sp, "fill 296 -60 8 306 -56 8 stone");
        tp(ctx, sp, 303.5, -60, .5); trip(ctx, "lopend uit een U", 318, -60, 0, 1200, null);
        // In een gang van 1 breed, 2 hoog, midden in een sprong beginnen; de uitgang ligt 2 hoger achter steen.
        cmd(sp, "fill 300 -60 14 324 -46 26 stone"); cmd(sp, "fill 306 -58 20 312 -57 20 air"); 
        tp(ctx, sp, 306.5, -57.9, 20.5); trip(ctx, "mijngang vanuit een sprong", 314, -45, 20, 2400, new Resources.TunnelTo(new BlockPos(314, -45, 20)));
        // De bewaking zelf: een taak die blind tegen een muur blijft duwen wordt losgehaald, en daarna gaat de reis gewoon door.
        tp(ctx, sp, 304.5, -60, .5); trip(ctx, "bewaking lopend", 318, -60, 0, 1200, new Duw(1));
        // Vliegend (creative): een hoge U, een rij cobblestone walls en een dak.
        cmd(sp, "gamemode creative " + player(ctx));
        area(ctx, sp, 400, 0, 60); clear(sp, 360, -40, 450, 40);
        cmd(sp, "fill 410 -60 -14 410 -36 14 stone"); cmd(sp, "fill 396 -60 -14 410 -36 -14 stone"); cmd(sp, "fill 396 -60 14 410 -36 14 stone"); cmd(sp, "fill 396 -36 -14 410 -36 14 stone");
        tp(ctx, sp, 405.5, -58, .5); ctx.waitTicks(100); trip(ctx, "vliegend uit een U met dak", 440, -55, 0, 900, null);
        tp(ctx, sp, 407.5, -50, .5); trip(ctx, "bewaking 3 keer vliegend", 440, -55, 0, 1200, new Duw(3));
        area(ctx, sp, 500, 0, 48); clear(sp, 470, -30, 540, 30);
        cmd(sp, "fill 505 -60 -20 505 -58 20 cobblestone_wall"); cmd(sp, "fill 505 -56 -20 505 -50 20 stone");
        tp(ctx, sp, 495.5, -60, .5); ctx.waitTicks(60); trip(ctx, "over een rij walls", 515, -60, 0, 900, null);
        cmd(sp, "gamemode survival " + player(ctx));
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

    /** Wat er in neergezette shulkers in dit gebied zit. */
    static Map<String, Integer> inPlacedShulkers(TestServerContext sp, BlockPos a, BlockPos b) {
        return sp.computeOnServer(sv -> {
            var out = new TreeMap<String, Integer>(); var lv = sv.overworld();
            // Neergezette shulkers, en shulkers die (terug) in een kist liggen.
            for (var q : BlockPos.betweenClosed(a, b)) {
                var be = lv.getBlockEntity(q);
                if (be instanceof net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity sh)
                    for (int i = 0; i < sh.getContainerSize(); i++) { var st = sh.getItem(i); if (!st.isEmpty()) out.merge(Workbench.id(st), st.getCount(), Integer::sum); }
                else if (be instanceof net.minecraft.world.Container ct)
                    for (int i = 0; i < ct.getContainerSize(); i++) { var cc = ct.getItem(i).get(net.minecraft.core.component.DataComponents.CONTAINER); if (cc != null) cc.nonEmptyItemCopyStream().forEach(x -> out.merge(Workbench.id(x), x.getCount(), Integer::sum)); }
            }
            return out;
        });
    }
    // 7. Zoals bij jou in de basis (test van 23 december): een muur van dubbele kisten, 2 hoog, de cobblestone verdeeld
    // over twee kisten (65 + 15), een kist schuin achter de rand van een andere, een oven naast twee losse kisten waar de AI
    // een verkeerde "smelter" van leerde (shulker erin, shells eruit), en jouw smelter met labels verderop.
    static void base(ClientGameTestContext ctx, TestServerContext sp) {
        int X = 1800, Y = -60; area(ctx, sp, X + 20, 0, 70); clear(sp, X - 30, -30, X + 60, 40); cmd(sp, "clear " + player(ctx));
        var sm = new BlockPos(X + 25, Y, 10);
        smelter(ctx, sp, sm);
        cmd(sp, "fill " + (sm.getX() + 12) + " " + (Y + 4) + " " + (sm.getZ() - 1) + " " + (sm.getX() + 17) + " " + (Y + 4) + " " + sm.getZ() + " stone");
        for (int s = 0; s < 5; s++) cmd(sp, "fill " + (sm.getX() + 7 + s) + " " + Y + " " + (sm.getZ() - 1) + " " + (sm.getX() + 7 + s) + " " + (Y + s) + " " + (sm.getZ() - 1) + " stone");
        // De kistenmuur: 4 dubbele kisten naast elkaar, 2 hoog, met de voorkant naar het zuiden.
        var wall = new ArrayList<BlockPos>();
        for (int y = Y; y <= Y + 1; y++) for (int k = 0; k < 4; k++) {
            int x = X - 6 + k * 2;
            cmd(sp, "setblock " + x + " " + y + " -3 chest[type=right,facing=south]");
            cmd(sp, "setblock " + (x + 1) + " " + y + " -3 chest[type=left,facing=south]");
            wall.add(new BlockPos(x, y, -3));
        }
        item(sp, X - 2, Y, -3, 0, "cobblestone 64"); item(sp, X - 2, Y, -3, 1, "cobblestone 1");
        item(sp, X - 4, Y, -3, 0, "cobblestone 15");
        item(sp, X - 6, Y + 1, -3, 0, "sand 64"); item(sp, X - 6, Y + 1, -3, 1, "sand 48");
        item(sp, X, Y + 1, -3, 0, "oak_planks 64");
        // Lege shulkers.
        chestWith(sp, X + 4, Y, -3, "white_shulker_box", "white_shulker_box", "white_shulker_box", "white_shulker_box");
        cmd(sp, "setblock " + (X - 3) + " " + Y + " 2 crafting_table");
        // De verkeerde "smelter": twee losse kisten met een oven ertussen.
        chestWith(sp, X + 8, Y, 3, "shulker_shell 2");
        cmd(sp, "setblock " + (X + 9) + " " + Y + " 3 furnace");
        chestWith(sp, X + 10, Y, 3, "dirt 1");
        var known = new ArrayList<BlockPos>(wall); known.add(new BlockPos(X + 4, Y, -3)); known.add(new BlockPos(X + 8, Y, 3)); known.add(new BlockPos(X + 10, Y, 3));
        for (var q : known) { tp(ctx, sp, q.getX() + .5, q.getY() == Y ? Y : Y + 1.5, q.getZ() + 1.5); open(ctx, q.getX(), q.getY(), q.getZ()); }
        for (var q : new BlockPos[] { new BlockPos(sm.getX() + 14, Y + 5, sm.getZ() + 1), new BlockPos(sm.getX() + 14, Y, sm.getZ() + 1) }) {
            tp(ctx, sp, q.getX() + .5, q.getY() + 1.5, q.getZ() - 1.5); cmd(sp, "fill " + q.getX() + " " + (q.getY() + 1) + " " + (q.getZ() - 2) + " " + q.getX() + " " + (q.getY() + 2) + " " + (q.getZ() - 1) + " air"); open(ctx, q.getX(), q.getY(), q.getZ());
        }
        try {
            var m = memory();
            for (int dx : new int[] { 14, 15 }) { m.label(OW, sm.getX() + dx, Y + 5, sm.getZ() + 1, "smelter invoer"); m.label(OW, sm.getX() + dx, Y, sm.getZ() + 1, "smelter uitvoer"); }
            m.machine(new Machines.Link(OW, X + 10, Y, 3, X + 8, Y, 3, "smelter", new TreeMap<>(Map.of("minecraft:shulker_box", "minecraft:shulker_shell")), 2, System.currentTimeMillis()));
        } catch (Exception e) { throw new RuntimeException(e); }
        // 0. "craft 4 chests" met al 4 op zak: er moeten er 4 bij komen. "smelt 16 sand" zonder bestemming: zand ophalen en glas terug.
        cmd(sp, "give " + player(ctx) + " chest 4");
        tp(ctx, sp, X - 0.5, Y, -0.6);
        say(ctx, "@ai craft 4 chests"); untilIdle(ctx, 20 * 60 * 3);
        check(count(ctx, "chest") >= 8, "basis: craft 4 chests met 4 op zak geeft er 4 bij (" + count(ctx, "chest") + ")");
        say(ctx, "@ai smelt 16 sand"); untilIdle(ctx, 20 * 60 * 5);
        check(count(ctx, "glass") >= 16, "basis: smelt 16 sand haalt zand en geeft glas (" + count(ctx, "glass") + ") | " + lastSaid(ctx, 3));
        cmd(sp, "clear " + player(ctx));
        // 1. Craften met cobblestone uit twee kisten; schuin voor de muur, zoals jij stond.
        tp(ctx, sp, X - 0.5, Y, -0.6);
        say(ctx, "@ai craft 10 furnaces en doe ze in een shulker");
        ctx.waitTicks(60); say(ctx, "@ai ja");
        untilIdle(ctx, 20 * 60 * 6);
        var a = new BlockPos(X - 30, Y, -30); var b = new BlockPos(X + 60, Y + 8, 40);
        var got = inPlacedShulkers(sp, a, b);
        log("basis na furnaces: " + got + " | " + lastSaid(ctx, 4));
        check(got.getOrDefault("minecraft:furnace", 0) >= 10, "basis: 10 furnaces gecraft met cobblestone uit twee kisten, in een shulker (" + got.getOrDefault("minecraft:furnace", 0) + ")");
        check(ctx.computeOnClient(c -> c.gui.screen() == null), "basis: menu dicht na furnaces");
        // 2. Smelten met jouw smelter, niet met de verkeerde.
        tp(ctx, sp, X - 0.5, Y, -0.6);
        say(ctx, "@ai smelt 64 sand en doe het in een shulker");
        ctx.waitTicks(60); say(ctx, "@ai ja");
        untilIdle(ctx, 20 * 60 * 12);
        got = inPlacedShulkers(sp, a, b);
        var wrong = contents(sp, X + 10, Y, 3);
        log("basis na glas: " + got + " | verkeerde invoer: " + wrong + " | " + lastSaid(ctx, 4));
        check(got.getOrDefault("minecraft:glass", 0) >= 64, "basis: 64 glas uit jouw smelter in een shulker (" + got.getOrDefault("minecraft:glass", 0) + ")");
        check(wrong.getOrDefault("minecraft:sand", 0) == 0, "basis: geen zand in de kist naast de losse oven (verkeerde smelter)");
        check(ctx.computeOnClient(c -> c.gui.screen() == null), "basis: menu dicht na smelten");
    }
}
