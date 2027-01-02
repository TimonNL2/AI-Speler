package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import java.util.*;

/** Grondstoffen die niet in je kisten liggen en niet te craften of smelten zijn: zelf halen, zoals jij. Hout hakken bij de
 * dichtstbijzijnde echte boom van die soort, steensoorten (andesiet, dioriet, graniet, tuf, ...) en zand of grind
 * afgraven waar het vrij ligt, niet bij je basis en niet uit je gebouwen. */
final class Resources {
    private Resources() {}

    /** Welk blok levert dit item op als je het hakt (zonder zijdezacht). Null = niet zelf te halen. */
    static String blockFor(String item) {
        String id = item.replace("minecraft:", "");
        if (id.endsWith("_log") && !id.startsWith("stripped_") && !id.startsWith("crimson") && !id.startsWith("warped")) return "minecraft:" + id;
        return switch (id) {
            case "cobblestone" -> "minecraft:stone";
            case "stone" -> stoneHeel ? "minecraft:stone" : null; // met een goede silk touch pickaxe meteen als stone, dat scheelt al het smelten
            case "cobbled_deepslate" -> "minecraft:deepslate";
            case "andesite", "diorite", "granite", "tuff", "calcite", "dripstone_block", "sand", "red_sand", "gravel", "dirt",
                 "netherrack", "blackstone", "basalt", "end_stone", "soul_sand", "soul_soil", "mud", "moss_block", "terracotta" -> "minecraft:" + id;
            case "clay_ball" -> "minecraft:clay";
            case "lava_bucket" -> "minecraft:lava"; // scheppen, alleen vanaf vaste grond (timon 24-12)
            case "water_bucket" -> "minecraft:water";
            case "obsidian" -> "minecraft:obsidian"; // water over een lavaplas, vanaf vaste grond
            case "oak_leaves", "birch_leaves", "spruce_leaves", "jungle_leaves", "acacia_leaves", "dark_oak_leaves", "mangrove_leaves", "cherry_leaves", "pale_oak_leaves", "azalea_leaves" -> "minecraft:" + id; // met shears
            case "cobweb" -> "minecraft:cobweb"; // met shears uit een mineshaft
            case "white_wool", "black_wool", "gray_wool", "light_gray_wool", "brown_wool" -> "minecraft:sheep"; // wilde schapen scheren (zie Sheep)
            case "ink_sac" -> "minecraft:squid"; // geen blok: wilde squids slaan (zie Squids)
            case "powder_snow_bucket" -> "minecraft:powder_snow"; // met een lege bucket scheppen
            case "bamboo" -> "minecraft:bamboo";
            case "ice", "packed_ice", "blue_ice" -> "minecraft:" + id; // alleen met silk touch
            case "diamond" -> "minecraft:diamond_ore"; // timon 24-12: "zorg dat hij ook diamonds en lapis kan mijnen"
            case "lapis_lazuli" -> "minecraft:lapis_ore";
            case "raw_iron" -> "minecraft:iron_ore"; // geen iron in de kisten: zelf minen en smelten
            case "coal" -> "minecraft:coal_ore";
            case "raw_copper" -> "minecraft:copper_ore"; // 2-1: 64 cut_copper werd elke ronde overgeslagen ("ik mis 554x copper_ore")
            case "quartz", "nether_quartz_ore" -> "minecraft:nether_quartz_ore"; // het ore-blok zelf: met Silk Touch
            case "ancient_debris" -> "minecraft:ancient_debris"; // timon 23-12: netherite, pas als de gear klaar is
            case "warped_stem", "crimson_stem" -> "minecraft:" + id; // alleen in de nether (warped forest vlak bij je portaal)
            // timon 24-12: "zorg ook dat hij items doet die ik niet in kisten heb"
            case "glowstone_dust" -> "minecraft:glowstone"; // nether, aan het plafond; geeft 2-4 dust (het blok glowstone craft hij daarvan)
            case "sugar_cane", "cactus", "pumpkin", "kelp", "sea_pickle" -> "minecraft:" + id;
            // timon 26-12 (geen farms): wilde melons (jungle, met silk touch heel), vines met shears, hay bales (villages).
            case "melon" -> "minecraft:melon";
            case "vine" -> "minecraft:vine";
            case "short_grass" -> "minecraft:short_grass"; // met shears, net als vines
            case "hay_block" -> "minecraft:hay_block";
            case "snowball" -> "minecraft:snow_block"; // met een shovel: 4 snowballs per blok (het blok zelf craft hij daarvan)
            default -> null;
        };
    }
    /** Zelf een pickaxe maken (gezet door Brain). */
    static java.util.function.Supplier<Skills.Task> pickaxe;
    /** n van dit item erbij maken, met wat in de kisten ligt (gezet door Brain). */
    static java.util.function.BiFunction<String, Integer, Skills.Task> supply;
    /** Naar huis en alles wegleggen wat voor het minen van dit item niet mee hoeft (gezet door Brain). */
    static java.util.function.Function<String, Skills.Task> storeHome;
    /** Genoeg pickaxe voor een mijnreis (gezien 24-12: op y 3 was de enige iron pickaxe op, zonder werkbank kon hij geen nieuwe
     * maken en kwam hij niet meer weg). Vooraf: pickaxes, sticks en een crafting table mee. Onder de grond: zelf een nieuwe craften. */
    /** Ik haal nu juist dit blok zelf (dan mag silk touch het heel laten). */
    static volatile String rawWanted = "";
    static boolean wantRaw(String id) { return rawWanted.equals(id); }
    static final class Kit {
        /** Een gear-opdracht maakt toch een diamond pickaxe: dan meteen na de eerste 3 diamonds, en daar verder mee minen (24-12: 18
         * minuten voor 12 diamonds met iron). spent: diamonds die daarin gingen, zodat ze toch als gehaald tellen. */
        static volatile boolean diamondPick; static volatile int spent;
        static boolean upgrade(boolean wanted, String item, int diamonds, boolean has) { return wanted && item.equals("minecraft:diamond") && diamonds >= 3 && !has; }
        private static boolean upgradeNow(Minecraft c, String item) {
            return upgrade(diamondPick && Owned.active(), item, Skills.count(c, Skills.item("minecraft:diamond")), Skills.count(c, Skills.item("minecraft:diamond_pickaxe")) > 0);
        }
        /** Zoveel keer laat ik over: alleen bij enchanted en netherite tools. De rest mag gewoon op. */
        static int spare(net.minecraft.world.item.ItemStack s) { return s.isEnchanted() || Workbench.id(s).contains("netherite_") ? 50 : 0; } // 25-12: niet tot op de laatste klap, dan kan Mending hem nog redden
        /** Kan deze pickaxe dit blok oogsten? Diamond ore vanaf iron, ancient debris vanaf diamond, lapis ore vanaf stone. */
        static boolean fits(String pick, String block) {
            String p = pick.replace("minecraft:", ""), b = block.replace("minecraft:", "");
            if (!p.endsWith("_pickaxe")) return false;
            boolean top = p.startsWith("diamond") || p.startsWith("netherite"), iron = top || p.startsWith("iron");
            return b.equals("ancient_debris") ? top : b.endsWith("diamond_ore") ? iron : iron || p.startsWith("stone") || p.startsWith("copper");
        }
        static boolean saveForOre(net.minecraft.world.item.ItemStack s) { return Workbench.id(s).equals("minecraft:iron_pickaxe") && s.getMaxDamage() - s.getDamageValue() <= 40; }
        /** Hoe vaak ik nog kan hakken: {met een pickaxe die de ore oogst, met de andere}. Unbreaking telt mee. */
        static int[] uses(Minecraft c, String block) {
            int[] n = new int[2];
            for (int i = 0; i < 36; i++) {
                var s = c.player.getInventory().getItem(i);
                if (s.isEmpty() || !Workbench.id(s).endsWith("_pickaxe") || Skills.mine(s)) continue;
                int left = Math.max(0, s.getMaxDamage() - s.getDamageValue() - spare(s)) * (1 + Stations.level(s, "minecraft:unbreaking"));
                n[fits(Workbench.id(s), block) ? 0 : 1] += left;
            }
            return n;
        }
        /** Zoveel iron pickaxes maak ik erbij voor een mijnreis: samen goed voor zo'n 500 blokken. */
        static int extra(int uses) { return uses >= 450 ? 0 : uses >= 200 ? 1 : 2; }
        /** Welke pickaxes ik nu moet craften (de eerste die kan), leeg = nog genoeg. */
        /** Iron en coal: daar is een stone pickaxe goed genoeg voor (en iron is juist wat ik mis). */
        static boolean simple(String block) { return block.endsWith("iron_ore") || block.endsWith("coal_ore") || block.endsWith("copper_ore"); }
        static List<String> wanted(int ore, int other, boolean simple) {
            if (simple) return ore <= 5 || ore <= 40 && other <= 0 ? List.of("minecraft:stone_pickaxe") : List.of();
            return wanted(ore, other);
        }
        static List<String> wanted(int ore, int other) {
            if (ore <= 5) return List.of("minecraft:iron_pickaxe");
            return ore <= 40 && other <= 0 ? List.of("minecraft:stone_pickaxe", "minecraft:iron_pickaxe") : List.of();
        }
        /** Ruim onder de grond in de overworld. */
        static boolean below(Minecraft c) {
            var p = c.player.blockPosition();
            return c.level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD) && p.getY() < DigOut.ground(c, p.getX(), p.getZ()) - 8;
        }
        /** Vóór een mijnreis: wat ik mis uit de kisten halen of craften, of null als ik genoeg heb. */
        static Skills.Task before(Minecraft c, String block) {
            if (supply == null) return null;
            int had = uses(c, block)[0]; boolean simple = simple(block); final int n = simple ? had >= 250 ? 0 : 2 : extra(had);
            boolean bare = Skills.count(c, Skills.item("crafting_table")) == 0 || Skills.count(c, Skills.item("stick")) < 4;
            if (n == 0 && (!bare || had >= 1500)) return null;
            var seq = new ArrayList<Skills.Task>();
            // Verder na een onderbreking terwijl ik nog in de mijn zit: eerst naar boven, daar liggen de spullen.
            if (below(c)) seq.add(new Skills.Optional(DigOut.toSurface(), "Naar boven voor pickaxes"));
            // De crafting table eerst: zonder werkbank lukt de pickaxe niet (gezien 24-12: 7 iron en 2 sticks, en geen hout).
            seq.add(new Skills.Optional(new Skills.Later("Crafting table maken", () -> Skills.count(Minecraft.getInstance(), Skills.item("crafting_table")) > 0 ? new Skills.Wait(0) : supply.apply("crafting_table", 1)), "Crafting table voor de mijnreis"));
            seq.add(new Skills.Optional(new Skills.Later("Sticks maken", () -> Skills.count(Minecraft.getInstance(), Skills.item("stick")) >= 8 + 2 * n ? new Skills.Wait(0) : supply.apply("stick", 8 + 2 * n)), "Sticks voor de mijnreis"));
            if (n > 0 && simple) {
                seq.add(new Skills.Optional(new Skills.Later("Stone pickaxes maken", () -> supply.apply("stone_pickaxe", n)), "Pickaxes voor de mijnreis"));
                // Geen cobblestone en niets om het mee te halen: met een wooden pickaxe beginnen.
                seq.add(new Skills.Later("Pickaxe nakijken", () -> { var u = uses(Minecraft.getInstance(), block); return u[0] > 0 ? new Skills.Wait(0)
                    : new Skills.Seq(List.of(new Skills.Optional(new Skills.Later("Wooden pickaxe maken", () -> supply.apply("wooden_pickaxe", 1)), "Wooden pickaxe"), new Skills.Optional(new Skills.Later("Stone pickaxes maken", () -> supply.apply("stone_pickaxe", n)), "Pickaxes voor de mijnreis"))); }));
            } else if (n > 0) seq.add(new Skills.Optional(new Skills.Later("Iron pickaxes maken", () -> supply.apply("iron_pickaxe", n)), "Pickaxes voor de mijnreis"));
            seq.add(takeTable());
            Log.d("GEREEDSCHAP", "voor de mijnreis: nog " + had + " blokken met deze pickaxes, " + n + (simple ? " stone" : " iron") + " pickaxes erbij, plus sticks en een crafting table");
            return new Skills.Seq(seq);
        }
        /** Mijn eigen neergezette werkbank hier weer oppakken. */
        static Skills.Task takeTable() {
            return new Skills.Later("Crafting table meenemen", () -> {
                    var mc = Minecraft.getInstance(); var seq = new ArrayList<Skills.Task>();
                    for (var t : new ArrayList<>(Workbench.Craft.OWN)) {
                        if (t.distSqr(mc.player.blockPosition()) > 6 * 6 || !World.id(mc.level.getBlockState(t)).equals("minecraft:crafting_table")) continue;
                        Workbench.Craft.OWN.remove(t);
                        seq.add(new Skills.Optional(new Skills.Mine(List.of(t), st -> World.id(st).equals("minecraft:crafting_table"), "Eigen werkbank opruimen", new AABB(t).inflate(1)), "Crafting table meenemen"));
                    }
                    return seq.isEmpty() ? new Skills.Wait(0) : new Skills.Seq(seq);
                });
        }
        /** Hier een nieuwe pickaxe craften met wat ik bij me heb (daarna de werkbank weer mee), of null als dat niet kan. */
        static Skills.Task here(Minecraft c, List<String> ids) {
            boolean table = Skills.count(c, Skills.item("crafting_table")) > 0 || Workbench.Craft.findTable(c, 5) != null || Skills.missing(c, "minecraft:crafting_table", 1).isEmpty();
            if (!table) return null;
            for (var id : ids) {
                if (!Skills.missing(c, id, 1).isEmpty()) continue;
                Log.d("GEREEDSCHAP", "pickaxe bijna op: ik craft hier een " + id.replace("minecraft:", ""));
                return new Skills.Seq(List.of(Skills.craft(c, id, 1), takeTable()));
            }
            return null;
        }
    }
    /** Heb ik een pickaxe die ik mag gebruiken en die niet bijna op is? */
    static boolean hasPickaxe() {
        var p = net.minecraft.client.Minecraft.getInstance().player; if (p == null) return true;
        for (int i = 0; i < 36; i++) { var s = p.getInventory().getItem(i); if (Workbench.id(s).endsWith("_pickaxe") && !Skills.mine(s) && s.getMaxDamage() - s.getDamageValue() > 40) return true; }
        return false;
    }
    /** Hoort dit blok met een shovel en heb ik er geen die ik mag gebruiken? (2-1: clay en gravel met een water bucket in de hand,
     * want een shovel haalde of maakte hij nooit; 210 gravel duurde zo bijna een half uur.) */
    static boolean noShovel(Minecraft c, String block) {
        var st = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse(block)).defaultBlockState();
        if (!st.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_SHOVEL)) return false;
        int t = Skills.bestTool(c, st);
        return t < 0 || !Workbench.id(c.player.getInventory().getItem(t)).endsWith("_shovel");
    }
    /** Zoveel iron shovels voor zoveel blokken: 250 keer hakken per stuk, hooguit 4. Voor een paar blokken is het de moeite niet. */
    static int shovels(int blocks) { return blocks < 24 ? 0 : Math.min(8, blocks / 240 + 1); }
    /** Shovels maken: van iron, en anders van cobblestone. Null als het niet kan. */
    static Skills.Task makeShovels(int n, boolean stone) {
        if (supply == null) return null;
        var t = stone ? null : supply.apply("iron_shovel", n);
        return t != null ? t : supply.apply("stone_shovel", n);
    }
    /** Heb ik nu een silk touch pickaxe om stone heel te hakken? Bijgewerkt bij elk item van een lijst. */
    static volatile boolean stoneHeel;
    /** Een silk touch pickaxe die ik mag gebruiken en die nog lang niet op is. */
    static boolean silkPick() {
        var p = net.minecraft.client.Minecraft.getInstance().player; if (p == null) return false;
        for (int i = 0; i < 36; i++) if (goodSilk(p.getInventory().getItem(i))) return true;
        return false;
    }
    static boolean goodSilk(net.minecraft.world.item.ItemStack s) { return Workbench.id(s).matches("minecraft:(iron|diamond|netherite)_pickaxe") && Skills.lendSilk(s) && s.getMaxDamage() - s.getDamageValue() > 60; }
    static boolean hasSilk() {
        var p = net.minecraft.client.Minecraft.getInstance().player;
        if (p == null) return false;
        for (int i = 0; i < 36; i++) if (Skills.lendSilk(p.getInventory().getItem(i))) return true;
        return false;
    }
    /** Alleen te halen met Silk Touch: het blok zelf (ice), of een ore als blok. */
    static boolean needsSilk(String item) { var b = blockFor(item); return b != null && (Skills.silkNeeded(b) || oreItem(item, b) || item.matches("(minecraft:)?stone")); }
    static boolean oreItem(String item, String block) { return block.endsWith("_ore") && block.equals(item.startsWith("minecraft:") ? item : "minecraft:" + item); }
    /** Net nog bezig met een ore die heel moet blijven: dan juist wel met Silk Touch (zie Skills.bestTool). */
    static volatile long oreT;
    /** Uit de nether iets meer dan nodig, dat scheelt een tweede reis (gezien 25-12: 64 gehaald, 68 nodig). */
    static int margin(int n) { return n < 16 ? n : n + Math.max(8, n / 8); }
    /** Hoeveel items één blok oplevert. */
    static int per(String item) { return item.endsWith("clay_ball") || item.endsWith("snowball") ? 4 : item.endsWith("lapis_lazuli") ? 6 : item.endsWith("glowstone_dust") ? 2 : item.endsWith("raw_copper") ? 3 : 1; }
    /** Zit diep in de overworld: daarvoor graaf ik een eigen gang, ver van alles wat ik ken. */
    static final Set<String> DEEP = Set.of("minecraft:diamond_ore", "minecraft:lapis_ore", "minecraft:iron_ore", "minecraft:coal_ore", "minecraft:copper_ore");
    static boolean deep(String item) { var b = blockFor(item); return b != null && DEEP.contains(b); }
    /** Mag ook met "zelf graven uit": hiervoor maakt hij een eigen mijnreis, ver van alles wat ik ken. */
    static boolean own(String item) { return deep(item) || "minecraft:ancient_debris".equals(blockFor(item)); }
    static boolean log(String item) { var b = blockFor(item); return b != null && b.endsWith("_log"); }

    /** Een taak die n stuks van dit item haalt, of null als dat niet kan. */
    static Skills.Task obtain(String item, int n, Collection<BlockPos> base) { return obtain(item, n, base, null); }
    /** Met area: alleen daarbinnen (je MiniHUD-box). Graven doe ik dan ook alleen daar. */
    static Skills.Task obtain(String item, int n, Collection<BlockPos> base, ClientMods.Area area) {
        String block = blockFor(item);
        if (block == null || n <= 0) return null;
        rawWanted = item.contains(":") ? item : "minecraft:" + item;
        // Hoeveel er nog moet: op een volgende plek niet weer het hele aantal.
        int[] s0 = { -1 };
        java.util.function.IntSupplier left = () -> { int have = Gather.draag(Minecraft.getInstance(), item); if (s0[0] < 0 || have < s0[0]) s0[0] = have; return Math.max(1, n - (have - s0[0])); };
        left.getAsInt();
        boolean over = Minecraft.getInstance().level.dimension().identifier().toString().equals("minecraft:overworld");
        if (block.equals("minecraft:sheep")) return AiSpeler.digAllowed() ? Sheep.obtain(item, n) : null;
        if (block.equals("minecraft:squid")) return AiSpeler.digAllowed() ? Squids.obtain(item, n) : null;
        if (List.of("minecraft:lava", "minecraft:water", "minecraft:obsidian", "minecraft:cobweb").contains(block)) {
            if (!AiSpeler.digAllowed() || !over && !block.endsWith("lava")) return null;
            return switch (block) { case "minecraft:lava" -> Wide.lava(n); case "minecraft:water" -> Wide.water(n); case "minecraft:obsidian" -> Wide.obsidian(n); default -> Wide.webs(n); };
        }
        // Eerst alles bekijken wat geladen is, dan pas bekende plekken en biomes, en als laatste zelf verkennen.
        boolean wide = area == null && over && AiSpeler.digAllowed() && !Biomes.under(block) && !DEEP.contains(block) && !(Skills.underwater(block) && !Skills.diver(Minecraft.getInstance()));
        java.util.function.UnaryOperator<java.util.function.Supplier<Skills.Task>> seen = mk -> wide ? () -> roam(item, block, 0, mk.get(), mk) : mk;
        if (block.equals("minecraft:powder_snow")) { java.util.function.Supplier<Skills.Task> mk = () -> new Scoop(left.getAsInt()); var f = Find.of(block, seen.apply(mk)); return wide ? roam(item, block, EXPLORE, f, mk) : f; }
        if (needsSilk(item) && !hasSilk()) return null;
        // Eerst hier (of in je box), dan bij een plek die je voor dit materiaal noemde ("onthoud birch op x y z"). Die plek is je
        // toestemming om daar te hakken of te graven, ook buiten de box (wel nooit bij je basis of naast iets gebouwds).
        if (block.endsWith("_log")) {
            java.util.function.Supplier<Skills.Task> mk = () -> new Skills.Chop(left.getAsInt(), 64, block);
            var t = Seek.of(item, block, area != null ? () -> new Skills.Chop(n, 64, block).in(area) : seen.apply(mk), seen.apply(mk));
            return wide ? roam(item, block, EXPLORE, t, mk) : t;
        }
        // Uit de nether (timon 23-12: "voortaan ook in de nether quartz enzo gaan halen"). De MiniHUD-box geldt alleen in de overworld.
        if (NETHER.contains(block)) {
            var c = Minecraft.getInstance(); String here = c.level.dimension().identifier().toString();
            // "zelf graven uit": ook geen reis naar de nether om te graven (gezien: een netherreis voor 4 quartz ore).
            // Ancient debris wel: dat vraag je alleen met een gear-opdracht of bij naam, en het is nergens anders te krijgen.
            if (!AiSpeler.digAllowed() && !own(item)) return null;
            var nb = netherBases();
            if (here.equals("minecraft:the_nether")) return Find.of(block, () -> block.endsWith("_stem") ? new Skills.Chop(n, 96, block) : netherDig(item, block, (margin(n) + per(item) - 1) / per(item), nb));
            if (!here.equals("minecraft:overworld") || portal(c, false) == null) return null;
            var trip = new Nether(item, block, ((block.endsWith("_stem") || block.endsWith("ancient_debris") ? n : margin(n)) + per(item) - 1) / per(item), nb); trip.roof = false; return trip; // op het dak groeit geen erts
        }
        int blocks = (n + per(item) - 1) / per(item);
        if (DEEP.contains(block)) return Minecraft.getInstance().level.dimension().identifier().toString().equals("minecraft:overworld") ? new Deep(item, block, blocks, base) : null;
        if (area != null) return Seek.of(item, block, () -> { var d = new Dig(item, block, blocks, List.of()); d.area = area; return d; }, () -> new Dig(item, block, blocks, base));
        java.util.function.Supplier<Skills.Task> mk = () -> new Dig(item, block, (left.getAsInt() + per(item) - 1) / per(item), base);
        var t = Seek.of(item, block, seen.apply(mk), seen.apply(mk));
        var all = wide ? roam(item, block, EXPLORE, t, mk) : t;
        if (block.equals("minecraft:stone") && needsSilk(item)) return new MetSilk(all);
        return block.endsWith("_leaves") || block.equals("minecraft:short_grass") ? new Skills.Seq(List.of(Wide.needShears(block.replace("minecraft:", "")), all)) : all;
    }
    /** Stone heel hakken kan alleen met een goede silk touch pickaxe. Is die op, dan meteen stoppen en niet langs alle plekken vliegen (31-12). */
    static final class MetSilk implements Skills.Task {
        private final Skills.Task t; MetSilk(Skills.Task t) { this.t = t; }
        public String titel() { return t.titel(); }
        public String doing() { return t.doing(); }
        public void reset() { t.reset(); }
        @Override public boolean unstick(String why) { return t.unstick(why); }
        @Override public int gained(Minecraft c) { return t.gained(c); }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (silkPick()) return t.tick(c, h);
            stoneHeel = false; Skills.Mine.release(c, h); Skills.Walk.stop(c, h);
            return Skills.Status.fail("Mijn silk touch pickaxe is bijna op, dus stone smelt ik weer uit cobblestone.");
        }
    }
    /** Graven in de nether: eerst dichtbij, dan alles wat geladen is (gezien 25-12: korte reis zonder quartz, want rond het portaal was het op). */
    private static Skills.Task netherDig(String item, String block, int blocks, Collection<BlockPos> base) {
        if (block.endsWith("ancient_debris")) return new Dig(item, block, blocks, base);
        int[] s0 = { Dig.haveOf(Minecraft.getInstance(), item, block) };
        java.util.function.Supplier<Skills.Task> mk = () -> { int have = Dig.haveOf(Minecraft.getInstance(), item, block); if (have < s0[0]) s0[0] = have; return new Dig(item, block, Math.max(1, blocks - (have - s0[0]) / per(item)), base); };
        return new Wide.Roam(block.replace("minecraft:", ""), List.of(block), 32, 118, 40, 0, c -> Dig.haveOf(c, item, block),
            (c, q) -> !Dig.avoid(q) && besideAir(c, q) != null && !nearBases(q, 64) && !Dig.built(c.level, q) && !Dig.hotNear(c.level, q, 6), mk.get(),
            q -> { var at = besideAir(Minecraft.getInstance(), q); return new Skills.Seq(List.of(cruise(at == null ? q : at, block.replace("minecraft:", "")), new Skills.Later(block.replace("minecraft:", ""), mk))); });
    }
    /** Een vrije plek van 2 hoog naast (of onder) dit blok. */
    private static BlockPos besideAir(Minecraft c, BlockPos q) {
        for (var d : Direction.values()) { var a = d == Direction.DOWN ? q.below(2) : q.relative(d); if (c.level.getBlockState(a).isAir() && c.level.getBlockState(a.above()).isAir()) return a; }
        return null;
    }
    /** Zoveel keer 256 blokken verder vliegen als het nergens ligt. */
    private static final int EXPLORE = 10;
    /** Loopt een gat in deze grond vol als er water vlakbij is? Dan liever een droge plek. */
    static boolean floods(String block) { return block.matches("minecraft:((red_)?sand|gravel|dirt)"); }
    /** Zoeken naar dit blok in alles wat geladen is, en daar het werk doen (zie Wide). */
    private static Skills.Task roam(String item, String block, int hops, Skills.Task first, java.util.function.Supplier<Skills.Task> make) {
        var ids = block.equals("minecraft:dirt") ? List.of(block, "minecraft:grass_block") : List.of(block); int below = Skills.underwater(block) ? 14 : 0;
        return new Wide.Roam(block.replace("minecraft:", ""), ids, 40, 319, 40, hops, c -> Skills.count(c, Skills.item(item)),
            (c, q) -> Wide.surface(c, q, below) && !nearBases(q, 100) && !(floods(block) && Wide.damp(c.level, q)) && !Dig.built(c.level, q) && !Dig.hotNear(c.level, q, 5), first, q -> {
                var c = Minecraft.getInstance(); int top = c.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, q.getX(), q.getZ());
                return new Skills.Seq(List.of(Skills.travel(c, new BlockPos(q.getX(), Math.max(q.getY(), top) + 2, q.getZ()), block.replace("minecraft:", "")), new Skills.Later(block.replace("minecraft:", ""), make)));
            });
    }

    /** Lukt het hier niet (geen boom, niets vrijliggend), en ken ik een plek voor dit materiaal ("onthoud birch op x y z",
     * bv. een biome van Chunkbase), dan daarheen en daar nog een keer. */
    static final class Seek implements Skills.Task {
        final java.util.function.Supplier<Skills.Task> make; Memory.Place hint; final String what; Skills.Task cur; int phase;
        /** Nog meer bekende plekken, voor als het op de eerste niet lukt. */
        private final Deque<Memory.Place> more = new ArrayDeque<>();
        /** Soorten waarvan de onthouden plek leeg was: de volgende goede plek komt ervoor in de plaats. */
        static final Set<String> LEEG = java.util.concurrent.ConcurrentHashMap.newKeySet();
        private int kanten;
        /** 44 blokken opzij, op een hoogte waar deze steen ligt. */
        static int[] verderop(int x, int y, int z, int kant, String what) {
            int d = 44, ny = what.equals("deepslate") ? Math.max(-48, Math.min(-12, y)) : y;
            return new int[] { x + (kant == 0 ? d : kant == 1 ? -d : 0), ny, z + (kant == 2 ? d : kant == 3 ? -d : 0) };
        }
        private static BlockPos verderop(BlockPos p, int kant, String what) { var r = verderop(p.getX(), p.getY(), p.getZ(), kant, what); return new BlockPos(r[0], r[1], r[2]); }
        /** Heeft deze bodem dit blok? Grasblokken geven dirt (24-12: 1889 dirt overgeslagen, want hij zocht alleen kale dirt). */
        static boolean grows(String ground, String block) { return block.equals(ground) || block.equals("dirt") && "grass_block".equals(ground); }
        /** Hoe duur een stuk is: ver weg, met bomen of met water kost tijd. */
        static double cost(double dist, int trees, int water) { return dist + 6 * trees + 2 * water; }
        private Seek(java.util.function.Supplier<Skills.Task> first, java.util.function.Supplier<Skills.Task> make, Memory.Place hint, String what) { this.make = make; this.hint = hint; this.what = what; cur = first.get(); }
        static Skills.Task of(String item, String block, java.util.function.Supplier<Skills.Task> first, java.util.function.Supplier<Skills.Task> make) {
            var m = Memory.current; var c = Minecraft.getInstance();
            if (m == null || c.level == null) return first.get();
            String here = c.level.dimension().identifier().toString();
            String kind = block.replace("minecraft:", "").replace("_log", "").replace("_stem", "");
            for (var n : List.of(kind, item.replace("minecraft:", ""), kind + " bos", kind + " forest", kind + " biome")) {
                var p = m.vindplaats(n);
                if (p != null && p.dim().equals(here)) return new Seek(first, make, p, kind);
            }
            // Geen genoemde plek: een chunk die ik zag met dit als bodem (sand, dirt, ...) of als erts, de dichtstbijzijnde die
            // niet bij een basis ligt (gezien: "geen vrijliggend sand", terwijl ik 77 sand-chunks kende, 116 blocks verderop).
            String bare = block.replace("minecraft:", "");
            if (!AiSpeler.digAllowed()) return first.get(); // alleen in je box: niet ergens anders heen
            var me = c.player.blockPosition(); record Spot(Memory.Chunk ch, double cost) {} var spots = new ArrayList<Spot>();
            for (var ch : m.chunkList()) {
                if (!ch.dim().equals(here) || !(grows(ch.ground(), bare) || ch.ores() != null && ch.ores().containsKey(bare))) continue;
                var at = new BlockPos((ch.cx() << 4) + 8, ch.top(), (ch.cz() << 4) + 8);
                double d = Math.sqrt(at.distSqr(me));
                if (d < 32 || d >= 2000) continue;
                spots.add(new Spot(ch, cost(d, ch.trees(), ch.water())));
            }
            spots.sort(Comparator.comparingDouble(Spot::cost));
            // Drie plekken, ver genoeg van je kisten (graven mag pas vanaf 80 blokken) en van elkaar.
            var hints = new ArrayList<Memory.Place>();
            for (var sp : spots) {
                if (hints.size() >= 3) break;
                var at = new BlockPos((sp.ch.cx() << 4) + 8, sp.ch.top() + 1, (sp.ch.cz() << 4) + 8);
                if (hints.stream().anyMatch(q -> Math.hypot(q.x() - at.getX(), q.z() - at.getZ()) < 96) || nearBases(at, 100)) continue;
                hints.add(new Memory.Place(here, at.getX(), at.getY(), at.getZ(), System.currentTimeMillis()));
                Log.d("ZELF", bare + ": bekende chunk " + sp.ch.cx() + "," + sp.ch.cz() + " (bodem " + sp.ch.ground() + ")");
            }
            if (!hints.isEmpty()) { var sk = new Seek(first, make, hints.removeFirst(), bare); sk.more.addAll(hints); return sk; }
            return Find.of(block, make);
        }
        public String titel() { return cur.titel(); }
        public String doing() { return cur.doing(); }
        public void reset() { cur.reset(); }
        /** Zonder deze twee kon meekijken hier geen andere plek kiezen en merkte het niet dat er niets bijkwam (24-12: Claude moest
         * dat met de hand doen). Weet de taak zelf niets anders, dan door naar de volgende bekende plek of biome. */
        @Override public boolean unstick(String why) { if (!cur.unstick(why)) forced = why; return true; }
        @Override public int gained(Minecraft c) { return phase == 1 ? -1 : cur.gained(c); }
        private String forced;
        public Skills.Status tick(Minecraft c, Hands h) {
            Skills.Status s;
            if (forced != null) { s = Skills.Status.fail(forced); forced = null; } else s = cur.tick(c, h);
            var to = new BlockPos(hint.x(), hint.y(), hint.z());
            if (phase == 1) {
                if (s.state() == Skills.State.BEZIG) return s;
                Log.d("ZELF", "bij de plek voor " + what + " (" + s.info() + "), ik probeer het daar");
                phase = 2; cur = make.get(); return Skills.Status.BUSY;
            }
            // Op deze plek niets (meer): de volgende bekende plek.
            if (s.state() == Skills.State.MISLUKT && phase == 2 && !more.isEmpty()) { hint = more.poll(); Log.d("ZELF", "ook hier geen " + what + " (" + s.info() + "), ik ga naar de volgende plek " + hint.x() + " " + hint.z()); phase = 1; cur = new Skills.Go(new BlockPos(hint.x(), hint.y(), hint.z()), what); return Skills.Status.BUSY; }
            // Steen ligt overal in de buurt: is de oude plek leeg gehakt, dan 44 blokken verder door de grond (1-1: 5.787 deepslate bricks overgeslagen).
            if (s.state() == Skills.State.MISLUKT && phase == 0 && Galerij.steen("minecraft:" + what) && to.distSqr(c.player.blockPosition()) < 48 * 48) phase = 2; // ik ben er al
            if (s.state() == Skills.State.MISLUKT && phase == 2 && kanten < 4 && Galerij.steen("minecraft:" + what)) {
                BlockPos q = null; while (q == null && kanten < 4) { q = verderop(new BlockPos(hint.x(), hint.y(), hint.z()), kanten++, what); if (nearBases(q, 80)) q = null; }
                if (q != null) {
                    LEEG.add(what); Log.d("ZELF", "hier is geen " + what + " meer (" + s.info() + "): door een gang naar een nieuwe plek " + q.toShortString());
                    phase = 1; cur = new Skills.Seq(new ArrayList<>(List.of(new Skills.Optional(new Skills.Go(to, what), "Naar de oude plek"), new Skills.Optional(new Skills.Land(), "Landen"), new TunnelTo(q)))); return Skills.Status.BUSY;
                }
            }
            // Ook op de bekende plek niets (meer): dan de juiste biome zoeken.
            if (s.state() == Skills.State.MISLUKT && phase == 2 && !(cur instanceof Find) && Biomes.ready() && Biomes.knows(what)) { phase = 3; cur = Find.of(what, make); return Skills.Status.BUSY; }
            if (s.state() != Skills.State.MISLUKT || phase >= 2 || to.distSqr(c.player.blockPosition()) < 48 * 48) return s;
            Log.d("ZELF", "hier geen " + what + " (" + s.info() + "), ik ga naar de plek " + to.toShortString());
            phase = 1; cur = new Skills.Go(to, what); return Skills.Status.BUSY;
        }
    }

    /** Eerst hier zoeken; ligt het hier niet, dan naar het dichtstbijzijnde stuk van de juiste biome (zie Biomes), hooguit vier
     * plekken. Gezien 24-12: ice, moss_block, powder snow en warped_stem mislukten elke keer, omdat hij alleen in de buurt zocht. */
    static final class Find implements Skills.Task {
        private final String block; private final java.util.function.Supplier<Skills.Task> make; private Skills.Task cur; private int phase, trips;
        private java.util.concurrent.CompletableFuture<Biomes.Spot> search; private long asked; private Biomes.Spot spot; private final List<int[]> been = new ArrayList<>(); private Skills.Status last;
        private Find(String block, java.util.function.Supplier<Skills.Task> make) { this.block = block; this.make = make; cur = make.get(); }
        static Skills.Task of(String block, java.util.function.Supplier<Skills.Task> make) { return Biomes.ready() && Biomes.knows(block) ? new Find(block, make) : make.get(); }
        private String name() { return block.replace("minecraft:", ""); }
        public String titel() { return cur != null ? cur.titel() : "Biome zoeken voor " + name(); }
        public String doing() { return cur != null ? cur.doing() : "biome zoeken"; }
        public void reset() { if (cur != null) cur.reset(); }
        @Override public boolean unstick(String why) { if (cur == null) return false; if (!cur.unstick(why)) forced = why; return true; }
        private String forced;
        @Override public int gained(Minecraft c) { return cur != null && phase == 0 ? cur.gained(c) : -1; }
        public Skills.Status tick(Minecraft c, Hands h) {
            boolean nether = c.level.dimension().identifier().toString().endsWith("the_nether"); var me = c.player.blockPosition();
            if (search != null) {
                if (!search.isDone() && System.currentTimeMillis() - asked < 20_000) return Skills.Status.BUSY;
                spot = null; try { spot = search.isDone() ? search.getNow(null) : null; } catch (RuntimeException e) { Log.d("BIOME", "zoeken mislukt: " + e); }
                search = null;
                if (spot == null) return last;
                been.add(new int[] { spot.x(), spot.z() }); trips++; phase = 1;
                Log.d("ZELF", name() + " ligt hier niet, ik ga naar " + spot.biome() + " bij " + spot.x() + " " + spot.z());
                cur = nether ? cruise(new BlockPos(spot.x(), 88, spot.z()), spot.biome()) : Skills.travel(c, new BlockPos(spot.x(), Math.max(150, me.getY()), spot.z()), spot.biome());
                return Skills.Status.BUSY;
            }
            Skills.Status s;
            if (forced != null) { s = Skills.Status.fail(forced); forced = null; } else s = cur.tick(c, h);
            if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
            switch (phase) {
                case 1 -> { // boven de biome
                    if (Math.hypot(me.getX() - spot.x(), me.getZ() - spot.z()) > 64) { last = Skills.Status.fail("Ik kwam niet bij de " + spot.biome() + ": " + s.info()); return next(c, nether); }
                    if (nether) { phase = 0; cur = make.get(); return Skills.Status.BUSY; }
                    int top = c.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, me.getX(), me.getZ());
                    phase = 2; cur = Skills.travel(c, new BlockPos(me.getX(), top + 2, me.getZ()), spot.biome() + " (omlaag)"); return Skills.Status.BUSY;
                }
                case 2 -> {
                    if (!Biomes.under(block)) { phase = 0; cur = make.get(); return Skills.Status.BUSY; }
                    // In een grot: een gang graven naar een plek naast het blok.
                    var to = cave(c, me);
                    if (to == null) { last = Skills.Status.fail("Geen " + name() + " in de grotten hier."); return next(c, nether); }
                    caves.add(to); Log.d("ZELF", name() + " in een grot bij " + to.toShortString() + ": ik graaf erheen");
                    phase = 3; cur = new Skills.Seq(new ArrayList<>(List.of(new Skills.Optional(new Skills.Land(), "Landen"), new TunnelTo(to)))); return Skills.Status.BUSY;
                }
                case 3 -> { phase = 0; cur = make.get(); return Skills.Status.BUSY; }
                default -> {
                    if (s.state() != Skills.State.MISLUKT) return s;
                    last = s;
                    // Al in de goede biome onder de grond: eerst een gang naar een ander stuk hier, niet meteen wegvliegen.
                    if (trips > 0 && Biomes.under(block) && caves.size() < 5) {
                        var to = cave(c, me);
                        if (to != null) { caves.add(to); Log.d("ZELF", "nog meer " + name() + " bij " + to.toShortString() + ": ik graaf erheen"); phase = 3; cur = new Skills.Seq(new ArrayList<>(List.of(new Skills.Optional(new Skills.Land(), "Landen"), new TunnelTo(to)))); return Skills.Status.BUSY; }
                    }
                    return next(c, nether);
                }
            }
        }
        private Skills.Status next(Minecraft c, boolean nether) {
            var me = c.player.blockPosition();
            if (trips >= 4) return last;
            // Niet hier (net gezocht) en niet bij een basis.
            caves.clear(); var skip = new ArrayList<int[]>(been); skip.add(new int[] { me.getX(), me.getZ(), nether ? 64 : 96 });
            var m = Memory.current; String here = c.level.dimension().identifier().toString();
            if (m != null) for (var ch : m.chests()) if (ch.dim().equals(here) && skip.stream().noneMatch(q -> q.length > 2 && q[2] == 80 && Math.hypot(q[0] - ch.x(), q[1] - ch.z()) < 24)) skip.add(new int[] { ch.x(), ch.z(), 80 });
            cur = null; asked = System.currentTimeMillis(); search = Biomes.find(block, nether, me.getX(), me.getZ(), skip); phase = 0;
            return Skills.Status.BUSY;
        }
        /** Plekken in grotten waar ik al een gang naartoe groef. */
        private final List<BlockPos> caves = new ArrayList<>();
        /** Een plek met vloer naast het dichtstbijzijnde blok in een grot onder mij. */
        private BlockPos cave(Minecraft c, BlockPos me) {
            var lvl = c.level; BlockPos best = null; double bd = Double.MAX_VALUE; var mp = new BlockPos.MutableBlockPos();
            for (int x = -72; x <= 72; x++) for (int z = -72; z <= 72; z++) {
                if (!World.has(lvl, (me.getX() + x) >> 4, (me.getZ() + z) >> 4)) continue;
                for (int y = Math.min(me.getY(), 80); y > -56; y--) {
                    mp.set(me.getX() + x, y, me.getZ() + z);
                    double d = x * x + z * z + (me.getY() - y) * (double) (me.getY() - y);
                    if (d >= bd) break;
                    if (!World.id(lvl.getBlockState(mp)).equals("minecraft:" + name()) || nearBases(mp, 48)) continue;
                    var up = mp.above();
                    if (caves.stream().anyMatch(q -> q.distSqr(up) < 8 * 8)) continue;
                    if (!lvl.getBlockState(up).isAir() || !lvl.getBlockState(up.above()).isAir() || Dig.hotNear(lvl, up, 4)) continue;
                    bd = d; best = up.immutable();
                }
            }
            return best;
        }
    }

    /** Powder snow scheppen met lege buckets. Ik blijf erboven of ernaast hangen: erin zakken doet pijn. */
    static final class Scoop implements Skills.Task {
        private final int goal; private int start = -1, t, searches; private BlockPos at; private Skills.Task sub; private Skills.ToHotbar fetch; private final Set<BlockPos> tried = new HashSet<>(); private boolean asked;
        Scoop(int goal) { this.goal = goal; }
        private static int full(Minecraft c) { return Skills.count(c, Skills.item("minecraft:powder_snow_bucket")); }
        public String titel() { return "Powder snow scheppen (" + Math.max(0, start < 0 ? 0 : full(Minecraft.getInstance()) - start) + "/" + goal + ")"; }
        public void reset() { sub = null; fetch = null; t = 0; }
        @Override public int gained(Minecraft c) { return start < 0 ? -1 : full(c); }
        @Override public boolean unstick(String why) { if (at == null) return false; tried.add(at); at = null; sub = null; return true; }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (start < 0) start = full(c);
            if (sub != null) { var s = sub.tick(c, h); if (s.state() == Skills.State.BEZIG) return s; sub = null; if (s.state() == Skills.State.MISLUKT && at != null) { tried.add(at); at = null; } return Skills.Status.BUSY; }
            if (fetch != null) { var s = fetch.tick(c, h); if (s.state() == Skills.State.BEZIG) return s; fetch = null; }
            if (c.gui.screen() != null) { Hands.closeScreen(c); return Skills.Status.BUSY; }
            int got = full(c) - start; if (got >= goal) { Skills.Walk.stop(c, h); return Skills.Status.done(got + "x powder snow geschept."); }
            int slot = -1; var inv = c.player.getInventory();
            for (int i = 0; i < 36; i++) if (Workbench.id(inv.getItem(i)).equals("minecraft:bucket")) { slot = i; if (i < 9) break; }
            if (slot < 0) {
                if (!asked && buckets != null) { asked = true; sub = buckets.apply(goal - got); if (sub != null) return Skills.Status.BUSY; }
                return Skills.Status.fail("Ik heb geen lege bucket om powder snow te scheppen.");
            }
            if (at == null || !World.id(c.level.getBlockState(at)).equals("minecraft:powder_snow")) {
                at = null; t = 0; var me = c.player.blockPosition(); double bd = Double.MAX_VALUE;
                for (var q : BlockPos.betweenClosed(me.offset(-40, -30, -40), me.offset(40, 20, 40))) {
                    double d = q.distSqr(me); if (d >= bd || !World.id(c.level.getBlockState(q)).equals("minecraft:powder_snow") || !c.level.getBlockState(q.above()).isAir() || tried.contains(q) || nearBases(q, 48)) continue;
                    bd = d; at = q.immutable();
                }
                if (at == null) return ++searches < 40 ? Skills.Status.BUSY : Skills.Status.fail("Geen powder snow gevonden hier. " + got + " geschept.");
                searches = 0;
            }
            var aim = World.aimUse(c, at, Skills.REACH);
            if (aim == null) { if (++t > 3) { tried.add(at); at = null; return Skills.Status.BUSY; } sub = Skills.travel(c, at.above(3), "powder snow"); return Skills.Status.BUSY; }
            if (slot >= 9) { fetch = new Skills.ToHotbar(slot); return Skills.Status.BUSY; }
            if (inv.getSelectedSlot() != slot) { h.hotbar(c, slot); return Skills.Status.BUSY; }
            if (++t > 100) { tried.add(at); at = null; return Skills.Status.BUSY; }
            if (Skills.lookAt(c, at, aim, 2) && t % 6 == 0 && c.hitResult instanceof net.minecraft.world.phys.BlockHitResult b && b.getBlockPos().equals(at)) h.tap(c, Hands.Key.GEBRUIK);
            return Skills.Status.BUSY;
        }
    }
    /** Lege buckets halen of craften (gezet door Brain). */
    static java.util.function.IntFunction<Skills.Task> buckets;

    /** Ligt dit bij een van je kisten, labels of een plek die "base..." heet, in deze dimensie? */
    static boolean nearBases(BlockPos at, int r) {
        var m = Memory.current; var l = Minecraft.getInstance().level; if (m == null || l == null) return false;
        String dim = l.dimension().identifier().toString(); double rr = (double) r * r; long now = System.currentTimeMillis();
        // Hooguit eens per seconde verzamelen: dit wordt per zoekbeurt duizenden keren gevraagd.
        if (now - spotsAt > 1000 || !dim.equals(spotsDim) || m != spotsOf) {
            var out = new ArrayList<BlockPos>();
            var own = OwnChests.plekken(dim);
            for (var ch : m.chests()) if (ch.dim().equals(dim) && !OwnChests.eigen(own, ch.x(), ch.y(), ch.z())) out.add(new BlockPos(ch.x(), ch.y(), ch.z()));
            for (var q : m.labelledSpots(dim)) out.add(new BlockPos(q[0], q[1], q[2]));
            for (var p : m.places().entrySet()) if (baseName(p.getKey()) && p.getValue().dim().equals(dim)) out.add(new BlockPos(p.getValue().x(), p.getValue().y(), p.getValue().z()));
            spots = out; spotsAt = now; spotsDim = dim; spotsOf = m;
        }
        for (var q : spots) if (q.distSqr(at) < rr) return true;
        return false;
    }
    private static List<BlockPos> spots = List.of(); private static long spotsAt; private static String spotsDim = ""; private static Memory spotsOf;
    static boolean baseName(String n) { return n.toLowerCase(Locale.ROOT).matches("(mijn )?(base|basis|huis|home|smelter)\\s*\\d*"); }
    /** Ver vliegen in de nether: eerst omhoog naar y 95, op die hoogte erheen en dan omlaag. Laag in een rechte lijn liep hij
     * vast tegen netherrack (gezien op Stonehaven: twee keer op y 67; op y 88-98 kwam hij er wel langs). */
    static Skills.Task cruise(BlockPos to, String title) {
        return new Skills.Later(title, () -> {
            var me = Minecraft.getInstance().player.blockPosition();
            if (Math.max(Math.abs(me.getX() - to.getX()), Math.abs(me.getZ() - to.getZ())) < 64) return new Skills.Go(to, title);
            // Op het netherdak (boven het bedrock) blijf ik op het dak.
            // In de nether onder het dak: y 88, onder de kruinen van de fungus-bomen door (op y 95 bleef hij onder een kruin
            // hangen, en y 118 haalde hij niet door het plafond boven je portaal); in de overworld y 95.
            boolean nether = Minecraft.getInstance().level.dimension().identifier().toString().equals("minecraft:the_nether");
            int y = to.getY() >= 128 || me.getY() >= 128 ? Math.max(132, to.getY() + 2) : nether ? 88 : 95;
            return new Skills.Seq(List.of(new Leg(new BlockPos(me.getX(), y, me.getZ()), title + " (omhoog)"),
                new Leg(new BlockPos(to.getX(), y, to.getZ()), title), new Skills.Go(to, title)));
        });
    }
    /** Een stuk van de reis: lukt het niet helemaal, dan toch door met het volgende stuk. */
    private static final class Leg implements Skills.Task {
        final Skills.Go go; Leg(BlockPos to, String t) { go = new Skills.Go(to, t); }
        public String titel() { return go.titel(); }
        public void reset() { go.reset(); }
        public Skills.Status tick(Minecraft c, Hands h) {
            var s = go.tick(c, h);
            if (s.state() == Skills.State.MISLUKT) { Log.d("NETHER", "stuk van de reis lukte niet (" + s.info() + "), ik ga door"); return Skills.Status.done(""); }
            return s;
        }
    }
    /** Alleen in de nether te vinden. */
    static final Set<String> NETHER = Set.of("minecraft:warped_stem", "minecraft:crimson_stem", "minecraft:nether_quartz_ore", "minecraft:ancient_debris", "minecraft:netherrack", "minecraft:blackstone", "minecraft:basalt", "minecraft:soul_sand", "minecraft:soul_soil", "minecraft:glowstone");
    /** Je kisten in de nether: daar niet graven. */
    static List<BlockPos> netherBases() {
        var m = Memory.current; var out = new ArrayList<BlockPos>();
        if (m != null) for (var ch : m.chests()) if (ch.dim().equals("minecraft:the_nether")) out.add(new BlockPos(ch.x(), ch.y(), ch.z()));
        return out;
    }
    /** Het dichtstbijzijnde portaal hier dat naar de nether gaat (onthouden toen jij of ik erdoor ging). */
    /** Portalen die deze sessie niet werkten (uit, of ze brachten me niet naar de nether). */
    static final Set<BlockPos> DEAD = java.util.Collections.synchronizedSet(new HashSet<>());
    static Memory.Portal portal(Minecraft c) { return portal(c, null); }
    /** roof: true = een portaal dat op het netherdak uitkomt (boven het bedrock, y 128+), false = eronder, null = maakt niet uit.
     * Door het bedrock kan ik niet: kisten op het dak haal ik via een dakportaal, kisten eronder via een gewoon portaal. */
    static Memory.Portal portal(Minecraft c, Boolean roof) {
        var m = Memory.current; if (m == null || c.player == null) return null;
        String here = c.level.dimension().identifier().toString(); var me = c.player.blockPosition();
        Memory.Portal best = null; double bd = Double.MAX_VALUE;
        for (var q : m.portals()) {
            if (!q.fromDim().equals(here) || !q.toDim().equals("minecraft:the_nether")) continue;
            if (roof != null && (q.ty() >= 128) != roof) continue;
            if (DEAD.contains(new BlockPos(q.fx(), q.fy(), q.fz()))) continue;
            double d = me.distSqr(new BlockPos(q.fx(), q.fy(), q.fz())); if (d < bd) { bd = d; best = q; }
        }
        return best != null && bd < 1500.0 * 1500 ? best : null;
    }

    /** Door het portaal naar de nether, daar afgraven, en door hetzelfde portaal terug. */
    /** Eten halen uit een kist die ik ken, of null (gezet door Brain). */
    static volatile java.util.function.Supplier<Skills.Task> food;
    /** Rommel thuis wegleggen voor een reis naar de nether (item en blok waarvoor ik ga), of null als dat niet nodig is (gezet door Brain). */
    static volatile java.util.function.BiFunction<String, String, Skills.Task> netherBag;
    /** Terug uit de nether: te weinig levens, of niets te eten terwijl ik niet meer vanzelf genees. */
    static boolean leaveNether(float hp, int level, boolean hasFood) { return hp < 14 || !hasFood && level < 18; }
    static final class Nether implements Skills.Task {
        private int foodTries; private Skills.Task meal; private boolean tidied;
        final String item, block; final int goal; final List<BlockPos> base; java.util.function.Supplier<Skills.Task> work; String what; Boolean roof;
        private Skills.Task stepOut; private long portalT, stepOutT;
        private int phase; private Skills.Task sub; private long waitT; private BlockPos home, arrival, portalN; private String result = "";
        Nether(String item, String block, int goal, List<BlockPos> base) { this.item = item; this.block = block; this.goal = goal; this.base = base; what = goal + "x " + block.replace("minecraft:", ""); }
        /** Iets anders doen in de nether (bv. uit je kisten daar pakken), dan terug. */
        @Override public boolean unstick(String why) { return sub != null && sub.unstick(why); }
        @Override public int gained(Minecraft c) { return sub == null ? -1 : sub.gained(c); }
        static Nether doing(String item, String what, java.util.function.Supplier<Skills.Task> work) { var n = new Nether(item, "", 0, List.of()); n.work = work; n.what = what; return n; }
        /** Ik sta in de nether terwijl de opdracht in de overworld is: terug door het dichtstbijzijnde portaal. */
        static Nether back(Minecraft c) {
            var m = Memory.current; if (m == null) return null; var me = c.player.blockPosition();
            // Alleen een portaal aan mijn kant van het bedrock (gezien: onder het dak koos hij je dakportaal, zette op
            // y 90 het vliegen uit en viel in de lava). Eerst mijn kant; alleen als daar niets is, de rest.
            boolean onRoof = me.getY() >= 128; var found = new ArrayList<BlockPos>();
            for (int pass = 0; pass < 2 && found.isEmpty(); pass++) for (var q : m.portals()) {
                // Ook een portaal waar ik door de nether in kwam: daar sta ik bij aankomst in.
                boolean from = q.fromDim().equals("minecraft:the_nether"), to = q.toDim().equals("minecraft:the_nether");
                if (!from && !to) continue;
                var p = from ? new BlockPos(q.fx(), q.fy(), q.fz()) : new BlockPos(q.tx(), q.ty(), q.tz());
                // Aan de andere kant van het bedrock kom ik nooit, behalve langs mijn eigen spoor (30-12: portaal op het dak gekozen vanuit een grot).
                if (pass == 0 ? (p.getY() >= 128) == onRoof : trailTo(c, p) != null) found.add(p);
            }
            // Het portaal waar ik net door kwam gaat voor elk onthouden portaal (gezien: hij koos er een op y 23, midden in het gesteente).
            // Maar alleen als daar echt een portaal staat (26-12: na inloggen in de nether gold de inlogplek als portaal).
            boolean realPortal = cameAt != null && (!World.has(c.level, cameAt) || java.util.stream.StreamSupport.stream(BlockPos.betweenClosed(cameAt.offset(-3, -3, -3), cameAt.offset(3, 3, 3)).spliterator(), false).anyMatch(q -> World.id(c.level.getBlockState(q)).equals("minecraft:nether_portal")));
            if (cameAt != null && !realPortal) Log.d("NETHER", "geen portaal bij " + cameAt.toShortString() + " (inlogplek?): ik kies een bekend portaal");
            // Met een heel spoor vanaf dat portaal hoe ver ook (30-12: 2850 blokken weg, hij koos een onbereikbaar portaal dichterbij).
            boolean mine = realPortal && cameDim.equals("minecraft:the_nether") && (cameAt.getY() >= 128) == onRoof, trail = mine && trailTo(c, cameAt) != null;
            var order = portalOrder(xyz(me), mine ? xyz(cameAt) : null, trail, found.stream().map(Nether::xyz).toList());
            if (order.isEmpty()) return null;
            var n = doing("", "terug naar de overworld", null); n.result = "terug"; for (var p : order) n.others.add(new BlockPos(p[0], p[1], p[2])); n.nextPortal(c); return n;
        }
        /** Eerst het portaal waar ik uit kwam (met spoor altijd, anders binnen 1500 blokken), dan de bekende portalen op afstand; hooguit vier. */
        static List<int[]> portalOrder(int[] me, int[] came, boolean trail, List<int[]> known) {
            var all = new ArrayList<>(known); if (came != null) all.add(came);
            all.sort(Comparator.comparingDouble(p -> dist2(p, me)));
            if (came != null && (trail || dist2(me, came) < 1500.0 * 1500)) all.add(0, came);
            var out = new ArrayList<int[]>();
            for (var p : all) if (out.size() < 4 && out.stream().noneMatch(q -> dist2(q, p) <= 8 * 8)) out.add(p);
            return out;
        }
        private static int[] xyz(BlockPos p) { return new int[] { p.getX(), p.getY(), p.getZ() }; }
        private static double dist2(int[] a, int[] b) { double x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2]; return x * x + y * y + z * z; }
        private final java.util.ArrayDeque<BlockPos> others = new java.util.ArrayDeque<>();
        /** Op weg naar het volgende portaal van de lijst; false als er geen meer is. */
        private boolean nextPortal(Minecraft c) {
            var p = others.poll(); if (p == null) return false;
            portalN = arrival = p; phase = 3; farRetries = 0;
            Skills.Task go = new Skills.Go(beside(c, p), "het portaal terug");
            // Ver weg: meteen langs mijn eigen spoor, dat is bewezen open.
            sub = p.distSqr(c.player.blockPosition()) > 300 * 300 && trailTo(c, p) != null ? new Skills.Else(ownWay(p), () -> home(go, p)) : home(go, p);
            Log.d("NETHER", "terug naar het portaal bij " + p.toShortString() + ", nog " + others.size() + " andere bekend"); return true;
        }
        /** Mijn hele spoor terug, als het bij dit portaal begint; anders null. */
        private static List<int[]> trailTo(Minecraft c, BlockPos portal) {
            var way = Crumbs.toPortal(c); if (way == null) return null;
            var end = way.getLast(); return portal.distSqr(new BlockPos(end[0], end[1], end[2])) > 24 * 24 ? null : way;
        }
        private static Skills.Task ownWay(BlockPos portal) {
            return new Skills.Later("Mijn eigen weg terug", () -> {
                var way = trailTo(Minecraft.getInstance(), portal);
                if (way == null) return new Skills.Fail("mijn spoor begint niet bij dit portaal");
                Log.d("NETHER", "langs mijn eigen weg terug naar het portaal: " + way.size() + " vakjes");
                return new Skills.Seq(List.of(new Skills.Follow(Routes.thin(way), "het portaal"), new Skills.Later("het portaal terug", () -> new Skills.Go(portal, "het portaal terug"))));
            });
        }
        /** Over de kaart om nieuwe lava heen, met zo nodig een paar blokken hakken. Alleen als ik kan vliegen en het portaal aan mijn kant van het bedrock zit. */
        private static Skills.Task omweg(BlockPos portal) {
            return new Skills.Later("Een andere weg naar het portaal", () -> {
                var c = Minecraft.getInstance(); var me = c.player.blockPosition();
                if (!Skills.Fly.canFly(c) || me.distSqr(portal) > 500 * 500 || (me.getY() >= 128) != (portal.getY() >= 128)) return new Skills.Fail("te ver of niet te vliegen");
                return new Skills.Seq(List.of(DigOut.naar(portal), new Skills.Go(portal, "het portaal terug")));
            });
        }
        /** Terug naar het portaal: gewoon vliegen, anders langs mijn eigen spoor vanaf het portaal, anders door een gang (gezien 25-12:
         * "geen vrije weg" en daarna bleef hij in de nether, terwijl de weg waarlangs hij kwam gewoon open lag). */
        static Skills.Task home(Skills.Task first, BlockPos portal) {
            return new Skills.Else(first, () -> new Skills.Else(ownWay(portal), () -> new Skills.Else(omweg(portal), () -> new Skills.Else(cruise(portal, "het portaal terug"), () -> new Skills.Seq(new ArrayList<>(List.of(new TunnelTo(portal), cruise(portal, "het portaal terug"))))))));
        }
        public String titel() { return "Nether: " + what + (sub != null ? " · " + sub.titel() : ""); }
        public void reset() { if (sub != null) sub.reset(); }
        private static boolean inPortal(Minecraft c) { var b = c.player.blockPosition(); return World.id(c.level.getBlockState(b)).endsWith("nether_portal") || World.id(c.level.getBlockState(b.above())).endsWith("nether_portal"); }
        private static String dim(Minecraft c) { return c.level.dimension().identifier().toString(); }
        /** Een plek 2-3 blokken naast het portaal waar ik kan staan (niet in het portaal, niet in lava). */
        private static BlockPos outside(Minecraft c) {
            var lvl = c.level; var f = c.player.blockPosition();
            for (int r = 2; r <= 4; r++) for (var d : Direction.Plane.HORIZONTAL) for (int dy = 0; dy >= -1; dy--) {
                var p = f.relative(d, r).above(dy);
                var feet = lvl.getBlockState(p); var head = lvl.getBlockState(p.above()); var below = lvl.getBlockState(p.below());
                if (World.id(feet).endsWith("nether_portal") || World.id(head).endsWith("nether_portal")) continue;
                if (!feet.getCollisionShape(lvl, p).isEmpty() || !head.getCollisionShape(lvl, p.above()).isEmpty() || !feet.getFluidState().isEmpty()) continue;
                if (below.getCollisionShape(lvl, p.below()).isEmpty() || World.lava(below)) continue;
                return p;
            }
            return null;
        }
        /** Een plek naast het portaal op dezelfde hoogte om heen te gaan (als de wereld daar geladen is), anders het portaal zelf. */
        static BlockPos beside(Minecraft c, BlockPos portal) {
            var lvl = c.level; if (!World.has(lvl, portal)) return portal;
            for (int r = 1; r <= 3; r++) for (var d : Direction.Plane.HORIZONTAL) for (int dy = 0; dy >= -1; dy--) {
                var p = portal.relative(d, r).above(dy);
                if (World.id(lvl.getBlockState(p)).endsWith("nether_portal") || !lvl.getBlockState(p).getCollisionShape(lvl, p).isEmpty() || !lvl.getBlockState(p.above()).getCollisionShape(lvl, p.above()).isEmpty()) continue;
                if (lvl.getBlockState(p.below()).getCollisionShape(lvl, p.below()).isEmpty() || World.lava(lvl.getBlockState(p.below()))) continue;
                return p;
            }
            return portal;
        }
        /** Het portaalblok in stappen tot de wereld wisselt (Walk is soms al "klaar" naast het portaal). */
        /** Het echte portaalblok bij de onthouden plek (binnen 8 blokken): de plek uit het geheugen is waar je stond toen je
         * erdoor ging, en dat kan een blok of meer naast het portaal zijn (gezien: een leeg frame naast je echte portaal). */
        static BlockPos realPortal(Minecraft c, BlockPos at) {
            if (!World.has(c.level, at)) return at;
            BlockPos best = null; double bd = 1e9;
            for (var q : BlockPos.betweenClosed(at.offset(-8, -4, -8), at.offset(8, 4, 8))) {
                if (!World.id(c.level.getBlockState(q)).endsWith("nether_portal")) continue;
                double d = q.distSqr(at);
                if (d < bd) { bd = d; best = q.immutable(); }
            }
            return best != null ? best : at;
        }
        /** Een uitgevallen portaal (gezien: waarschijnlijk door een creeper) opnieuw aansteken met flint and steel, alleen het
         * frame zelf: op de obsidian onderin het frame klikken. Geeft een melding terug als het niet kan, anders null. */
        private int lightTries; private long lightT; private Skills.ToHotbar toHotbar;
        private String relight(Minecraft c, Hands h, BlockPos at) {
            var lvl = c.level;
            if (!World.has(lvl, at) || c.player.blockPosition().distSqr(at) > 6 * 6) return null; // eerst erheen
            for (var q : BlockPos.betweenClosed(at.offset(-8, -4, -8), at.offset(8, 4, 8))) if (World.id(lvl.getBlockState(q)).endsWith("nether_portal")) return null;
            // Onderkant van het frame: obsidian onder de plek waar je stond.
            BlockPos floor = null;
            for (int dy = 0; dy >= -3 && floor == null; dy--) if (World.id(lvl.getBlockState(at.above(dy - 1))).endsWith(":obsidian") && lvl.getBlockState(at.above(dy)).isAir()) floor = at.above(dy - 1);
            if (floor == null) return "Het portaal staat uit en ik zie het obsidian frame niet compleet (mist er obsidian?).";
            int slot = -1; var inv = c.player.getInventory();
            for (int i = 0; i < 36; i++) if (inv.getItem(i).is(net.minecraft.world.item.Items.FLINT_AND_STEEL) && (slot < 0 || slot >= 9)) slot = i;
            if (slot < 0) return "Het portaal staat uit en ik heb geen flint and steel om het aan te steken.";
            if (slot >= 9) {
                if (toHotbar == null) toHotbar = new Skills.ToHotbar(slot);
                var th = toHotbar.tick(c, h);
                if (th.state() != Skills.State.BEZIG) toHotbar = null;
                return "";
            }
            if (lightTries >= 3) return "Het portaal staat uit en aansteken lukte 3 keer niet (mist er obsidian in het frame?).";
            if (System.currentTimeMillis() - lightT < 1500) return ""; // even wachten op het resultaat
            if (inv.getSelectedSlot() != slot) { h.hotbar(c, slot); return ""; }
            Skills.look(c, net.minecraft.world.phys.Vec3.atCenterOf(floor).add(0, .5, 0), 3);
            if (c.hitResult instanceof net.minecraft.world.phys.BlockHitResult bh && bh.getBlockPos().equals(floor) && bh.getDirection() == Direction.UP) {
                h.tap(c, Hands.Key.GEBRUIK); lightTries++; lightT = System.currentTimeMillis(); waitT = System.currentTimeMillis();
                Log.d("NETHER", "portaal bij " + at.toShortString() + " stond uit; ik steek het aan (poging " + lightTries + ")");
            }
            return "";
        }
        /** Wanneer ik voor het laatst bewust een portaal in ging, en waar ik aankwam bij de laatste wissel van wereld. */
        static volatile long expectT; static BlockPos cameAt; static String cameDim = "";
        static boolean expecting() { return System.currentTimeMillis() - expectT < 15_000; }
        private boolean oneWay; private Skills.Task leaving; private long leaveT;
        /** Telt elke tik dat een netherreis aan het werk is: zo ziet de lijst of hij met een andere stap in de verkeerde wereld staat. */
        static volatile long ticks;
        /** Ik kwam door een portaal in de nether aan: dat werkt dus (30-12: opgegeven na 20 s en een paar tellen later toch erdoor). */
        static void arrived(BlockPos from) { if (from != null) DEAD.removeIf(p -> p.distSqr(from) <= 12 * 12); }
        public Skills.Status tick(Minecraft c, Hands h) {
            ticks++;
            var s = run(c, h);
            // Na een mislukking verwacht ik geen wissel meer: gaat hij toch nog, dan is dat per ongeluk en moet ik terug.
            if (s.state() == Skills.State.MISLUKT) expectT = 0;
            return s;
        }
        /** Per ongeluk door een portaal: meteen door ditzelfde portaal terug. */
        static Skills.Task undo(Minecraft c) {
            if (cameAt == null || !cameDim.equals(dim(c))) return null;
            var n = doing("", "per ongeluk door het portaal, terug", null);
            if (dim(c).equals("minecraft:the_nether")) { n.portalN = n.arrival = cameAt; n.result = "terug"; n.phase = 4; }
            else if (dim(c).equals("minecraft:overworld")) { n.home = cameAt; n.oneWay = true; n.phase = 1; }
            else return null;
            n.waitT = System.currentTimeMillis(); return n;
        }
        private int farRetries;
        private Skills.Status enter(Minecraft c, Hands h, BlockPos at0, boolean toNether) {
            if (dim(c).equals("minecraft:the_nether") != toNether) expectT = System.currentTimeMillis();
            if (toNether && dim(c).equals("minecraft:overworld")) {
                var why = relight(c, h, at0);
                if (why != null && !why.isEmpty()) { DEAD.add(at0.immutable()); Skills.Walk.stop(c, h); return Skills.Status.fail(why); }
                if (why != null) return Skills.Status.BUSY;
            }
            var at = realPortal(c, at0);
            if (dim(c).equals("minecraft:the_nether") == toNether) { Skills.Walk.stop(c, h); sub = null; leaving = null; return null; }
            // Opgegeven: eerst uit het portaal, anders ga ik er alsnog door als de opdracht al verder is (30-12).
            if (leaving != null) {
                if (inPortal(c) && System.currentTimeMillis() - leaveT < 5000 && leaving.tick(c, h).state() == Skills.State.BEZIG) return Skills.Status.BUSY;
                Skills.Walk.stop(c, h); leaving = null;
                if (toNether && home != null) { DEAD.add(home.immutable()); Log.d("NETHER", "portaal bij " + home.toShortString() + " werkt niet; ik kies het niet meer"); }
                return Skills.Status.fail("Het portaal bracht me niet " + (toNether ? "naar de nether." : "terug."));
            }
            if (System.currentTimeMillis() - waitT > 20_000) {
                // Werkt dit portaal niet (gezien: het portaal in je box stond uit, een leeg frame), dan het deze sessie
                // niet meer kiezen; dan haalt hij het ergens anders (dirt in je box in plaats van op het netherdak).
                // Alleen als ik er echt in stond: weggelokt door een creeper is geen kapot portaal (gezien 25-12: daarna geen nether meer).
                boolean inside = at != null && c.player.blockPosition().distSqr(at) <= 9 || c.player.blockPosition().distSqr(at0) <= 9;
                if (!inside && farRetries++ < 2) { Log.d("NETHER", "niet in het portaal na 20 s (weggelokt?): opnieuw erheen"); waitT = System.currentTimeMillis(); sub = null; return Skills.Status.BUSY; }
                if (!inside) { Skills.Walk.stop(c, h); return Skills.Status.fail("Ik kwam niet bij het portaal."); }
                var out = outside(c); leaving = out == null ? new Skills.Wait(1) : new Skills.Walk(out, 0.3, "uit het portaal"); leaveT = System.currentTimeMillis();
                return Skills.Status.BUSY;
            }
            // Uitstappen en opnieuw in: na 6 s in het portaal zonder dat er iets gebeurt (gezien: ruim 3 minuten stil
            // in het portaal; er even uit en weer in hielp meteen, net als bij jou).
            if (stepOut != null) {
                var so = stepOut.tick(c, h);
                if (so.state() == Skills.State.BEZIG && System.currentTimeMillis() - stepOutT < 4000) return so;
                Skills.Walk.stop(c, h); stepOut = null; sub = null; portalT = 0; return Skills.Status.BUSY;
            }
            if (inPortal(c)) {
                Skills.Walk.stop(c, h);
                if (portalT == 0) portalT = System.currentTimeMillis();
                else if (System.currentTimeMillis() - portalT > 6000) {
                    var out = outside(c);
                    if (out != null) { Log.d("NETHER", "staat 6 s in het portaal zonder iets; even eruit en weer in"); stepOut = new Skills.Walk(out, 0.3, "even uit het portaal"); stepOutT = System.currentTimeMillis(); waitT += 6000; }
                    portalT = 0;
                }
                return Skills.Status.BUSY; // erin: wachten
            }
            portalT = 0;
            if (sub == null || sub.tick(c, h).state() != Skills.State.BEZIG) sub = new Skills.Walk(at, 0.1, "het portaal in");
            return Skills.Status.BUSY;
        }
        private Skills.Status run(Minecraft c, Hands h) {
            // Vlak bij het portaal waar ik heen moet: erin mag, ook als de vlucht ernaast een blok te ver gaat (gezien: 6 s stil ervoor).
            var door = phase <= 1 ? home : phase == 3 || phase == 4 ? portalN : null;
            if (door != null && dim(c).equals("minecraft:the_nether") == (phase >= 3) && door.distSqr(c.player.blockPosition()) < 16 * 16) expectT = System.currentTimeMillis();
            switch (phase) {
                case 0 -> { // naar het portaal
                    // Nooit zonder eten de nether in (30-12: quartz halen met honger 16 en niets te eten, van 15 naar 1 leven).
                    if (meal != null) { var ms = meal.tick(c, h); if (ms.state() == Skills.State.BEZIG) return ms; meal = null; return Skills.Status.BUSY; }
                    // Met een lege tas gaan (30-12: 394 cobblestone en 3 oude diamond armor mee, daardoor te snel vol en terug).
                    if (sub == null && !tidied && dim(c).equals("minecraft:overworld")) {
                        tidied = true;
                        if (netherBag != null) { meal = netherBag.apply(item, block); if (meal != null) { Log.d("NETHER", "eerst rommel wegleggen"); return Skills.Status.BUSY; } }
                    }
                    if (sub == null && !dim(c).equals("minecraft:the_nether") && Skills.count(c, Skills::food) < 8) {
                        if (foodTries++ < 3 && food != null) { meal = food.get(); if (meal != null) { Log.d("NETHER", "eerst eten meenemen"); return Skills.Status.BUSY; } }
                        if (Skills.count(c, Skills::food) == 0) return Skills.Status.fail("Ik heb geen eten en ga zo niet de nether in.");
                    }
                    if (sub == null) {
                        var q = portal(c, roof); if (q == null) return Skills.Status.fail("Ik ken geen portaal naar de nether" + (Boolean.TRUE.equals(roof) ? " dat op het dak uitkomt." : "."));
                        home = new BlockPos(q.fx(), q.fy(), q.fz());
                        Log.d("NETHER", "naar het portaal voor " + what);
                        // Naast het portaal landen, op dezelfde hoogte, niet erbovenop (gezien: bovenop het portaal, geen pad naar beneden).
                        sub = new Skills.Go(beside(c, home), "het netherportaal");
                    }
                    if (dim(c).equals("minecraft:the_nether")) { phase = 2; sub = null; return Skills.Status.BUSY; }
                    var s = sub.tick(c, h);
                    if (s.state() == Skills.State.MISLUKT && home.distSqr(c.player.blockPosition()) > 25) return Skills.Status.fail("Ik kom niet bij het netherportaal: " + s.info());
                    if (s.state() != Skills.State.BEZIG) { phase = 1; waitT = System.currentTimeMillis(); sub = null; }
                    return Skills.Status.BUSY;
                }
                case 1 -> { var s = enter(c, h, home, true); if (s != null) return s; if (oneWay) return Skills.Status.done("Terug in de nether."); phase = 2; return Skills.Status.BUSY; }
                case 2 -> { // aangekomen: eerst uit het portaal stappen, dan het werk
                    if (arrival == null) {
                        if (portalN == null) portalN = c.player.blockPosition();
                        if (inPortal(c)) {
                            if (sub == null) { var out = outside(c); if (out == null) return Skills.Status.fail("Ik kan in de nether niet uit het portaal stappen."); sub = new Skills.Walk(out, 0.4, "uit het portaal"); }
                            var s = sub.tick(c, h);
                            if (s.state() == Skills.State.MISLUKT) sub = null;
                            return Skills.Status.BUSY;
                        }
                        Skills.Walk.stop(c, h);
                        arrival = c.player.blockPosition(); Dig.entry = null; Log.d("NETHER", "aangekomen: " + what);
                        sub = work != null ? work.get() : Find.of(block, () -> block.endsWith("_stem") ? new Skills.Chop(goal, 96, block) : netherDig(item, block, goal, base));
                    }
                    var s = sub.tick(c, h);
                    // Te weinig levens in de nether: meteen terug (geen tweede poging daar).
                    if (leaveNether(c.player.getHealth(), c.player.getFoodData().getFoodLevel(), Skills.count(c, Skills::food) > 0) && s.state() == Skills.State.BEZIG) { Skills.Walk.stop(c, h); s = Skills.Status.fail("weinig levens of geen eten, ik ga terug"); }
                    if (s.state() == Skills.State.OPSLAG_NODIG) s = Skills.Status.done("Mijn inventaris is vol.");
                    if (s.state() == Skills.State.BEZIG) return s;
                    result = s.info() == null ? "" : s.info(); Skills.Mine.release(c, h);
                    Log.d("NETHER", "klaar: " + result + ", terug naar het portaal");
                    sub = cruise(arrival, "het portaal terug");
                    // Diep in een gang (debris)? Eerst via een te lopen gang omhoog naar het portaal, niet vliegend langs lava.
                    // Begon de gang op een andere plek dan het portaal, dan eerst daarheen terug en vandaar vliegen.
                    final var top = block.endsWith("ancient_debris") && Dig.entry != null ? Dig.entry : arrival;
                    if (c.player.getBlockY() < top.getY() - (top == arrival ? 8 : 3)) {
                        java.util.function.Supplier<Skills.Task> tunnel = () -> new Skills.Seq(new ArrayList<>(List.of(new TunnelTo(top), cruise(arrival, "het portaal terug"))));
                        // Na quartz en dergelijke ligt alles open: eerst vliegen (gezien 24-12: 5 keer vast in een gang van 184 stappen,
                        // daarna vliegend in 12 s bij het portaal). Alleen na debris zit ik echt in een gang.
                        sub = block.endsWith("ancient_debris") ? tunnel.get() : home(sub, arrival);
                    } else sub = home(sub, arrival);
                    phase = 3; return Skills.Status.BUSY;
                }
                case 3 -> { // terug naar het portaal in de nether
                    if (!dim(c).equals("minecraft:the_nether")) { phase = 5; sub = null; return Skills.Status.BUSY; }
                    var s = sub.tick(c, h);
                    if (s.state() == Skills.State.MISLUKT && arrival.distSqr(c.player.blockPosition()) > 25 && nextPortal(c)) return Skills.Status.BUSY;
                    if (s.state() == Skills.State.MISLUKT && arrival.distSqr(c.player.blockPosition()) > 25) return Skills.Status.fail("Ik kom niet terug bij het portaal in de nether: " + s.info());
                    if (s.state() != Skills.State.BEZIG) { phase = 4; waitT = System.currentTimeMillis(); sub = null; }
                    return Skills.Status.BUSY;
                }
                case 4 -> { var s = enter(c, h, portalN, false); if (s != null) return s.state() == Skills.State.MISLUKT && nextPortal(c) ? Skills.Status.BUSY : s; phase = 5; return Skills.Status.BUSY; }
                default -> { // terug: uit het portaal stappen (anders ga ik meteen weer terug)
                    if (inPortal(c)) {
                        if (sub == null) { var out = outside(c); if (out == null) return Skills.Status.BUSY; sub = new Skills.Walk(out, 0.4, "uit het portaal"); }
                        if (sub.tick(c, h).state() == Skills.State.MISLUKT) sub = null;
                        return Skills.Status.BUSY;
                    }
                    Skills.Walk.stop(c, h);
                    if (item.isEmpty()) return Skills.Status.done("Terug uit de nether.");
                    int have = Dig.haveOf(c, item, block);
                    return have > 0 ? Skills.Status.done("Uit de nether: " + result) : Skills.Status.fail("In de nether niets gevonden: " + result);
                }
            }
        }
    }

    /** Stapels netherrack, blackstone en basalt weggooien tot er genoeg vakken vrij zijn (één stapel houd ik, om lava dicht te maken). */
    static final class Toss implements Skills.Task {
        final int wantFree; int t, keep = 1; boolean turned; net.minecraft.world.phys.Vec3 back;
        /** Wat weg mag. Standaard netherrack en ander puin; bij de books ook guardian-drops. */
        java.util.function.Predicate<net.minecraft.world.item.ItemStack> junk = Toss::rubble;
        Toss(int wantFree) { this.wantFree = wantFree; }
        Toss(int wantFree, java.util.function.Predicate<net.minecraft.world.item.ItemStack> junk) { this.wantFree = wantFree; this.junk = junk; }
        static int stacks(Minecraft c, java.util.function.Predicate<net.minecraft.world.item.ItemStack> junk) { int n = 0; for (int k = 0; k < 36; k++) { var st = c.player.getInventory().getItem(k); if (!st.isEmpty() && junk.test(st)) n++; } return n; }
        static boolean rubble(net.minecraft.world.item.ItemStack s) { var i = World.id(net.minecraft.world.level.block.Block.byItem(s.getItem()).defaultBlockState()); return i.endsWith(":netherrack") || i.endsWith(":blackstone") || i.endsWith(":basalt") || i.endsWith(":soul_soil") || i.endsWith(":gravel"); }
        static int free(Minecraft c) { int n = 0; for (int k = 0; k < 36; k++) if (c.player.getInventory().getItem(k).isEmpty()) n++; return n; }
        static int rubbleStacks(Minecraft c) { int n = 0; for (int k = 0; k < 36; k++) if (rubble(c.player.getInventory().getItem(k))) n++; return n; }
        public String titel() { return "Netherrack weggooien"; }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (free(c) >= wantFree || stacks(c, junk) <= keep) { if (c.gui.screen() != null) Hands.closeScreen(c); return Skills.Status.done(""); }
            if (++t > 20 * 15) { Hands.closeScreen(c); return Skills.Status.done(""); }
            // Eerst achterom kijken (de gang terug in), zodat de stapels niet voor mijn voeten vallen en ik ze weer oppak.
            if (c.gui.screen() == null && !turned) {
                var p = c.player;
                if (back == null) {
                    // Een richting met ruimte: achterom, anders opzij of vooruit. Zit ik ingesloten (gezien: in een gat van één
                    // block onder de nis in de xp farm), dan niet gooien: alles kaatst terug en ik raap het weer op.
                    var eye = p.getEyePosition(); var lk = p.getLookAngle(); var flat = new net.minecraft.world.phys.Vec3(lk.x, 0, lk.z);
                    if (flat.lengthSqr() < 1e-4) flat = new net.minecraft.world.phys.Vec3(0, 0, 1); flat = flat.normalize();
                    for (var d : new net.minecraft.world.phys.Vec3[]{flat.scale(-1), new net.minecraft.world.phys.Vec3(flat.z, 0, -flat.x), new net.minecraft.world.phys.Vec3(-flat.z, 0, flat.x), flat}) {
                        boolean open = true;
                        for (double k = 1; k <= 2.5 && open; k += .5) { var q = net.minecraft.core.BlockPos.containing(eye.add(d.scale(k))); open = c.level.getBlockState(q).getCollisionShape(c.level, q).isEmpty(); }
                        if (open) { back = eye.add(d.scale(4)).add(0, -.5, 0); break; }
                    }
                    // In een smalle trap (gezien op y 6 bij diamonds): schuin omhoog, de trap weer op.
                    if (back == null) for (var dir : Direction.Plane.HORIZONTAL) {
                        var a = p.blockPosition().relative(dir).above(); var b = p.blockPosition().relative(dir, 2).above(2); boolean open = true;
                        for (var q : List.of(a, a.above(), b, b.above(), p.blockPosition().above(2))) if (!c.level.getBlockState(q).getCollisionShape(c.level, q).isEmpty()) open = false;
                        if (open) { back = net.minecraft.world.phys.Vec3.atCenterOf(b).add(0, .6, 0); break; }
                    }
                    if (back == null) return Skills.Status.fail("Geen ruimte om iets weg te gooien.");
                }
                if (Skills.look(c, back, 8) || t > 30) turned = true; return Skills.Status.BUSY;
            }
            if (!(c.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen inv)) { if (c.gui.screen() != null) Hands.closeScreen(c); else if (t % 10 == 1) h.tap(c, Hands.Key.INVENTARIS); return Skills.Status.BUSY; }
            if (t % 2 != 0) return Skills.Status.BUSY;
            // Gooi-actie direct op het vak (Ctrl+Q): geen cursor, geen klik naast het menu (gezien: het receptenboek stond open
            // en de stapel bleef aan de cursor hangen).
            if (!inv.getMenu().getCarried().isEmpty()) { Hands.clickAt(c, 3, c.getWindow().getGuiScaledHeight() - 3); return Skills.Status.BUSY; }
            int kept = 0;
            for (var sl : inv.getMenu().slots)
                if (sl.container == c.player.getInventory() && sl.getContainerSlot() < 36 && !sl.getItem().isEmpty() && junk.test(sl.getItem())) {
                    if (kept++ < keep) continue; // één stapel houden
                    Hands.throwStack(c, sl); return Skills.Status.BUSY;
                }
            return Skills.Status.BUSY;
        }
    }

    /** Door een te lopen gang (trap, nooit naast lava) naar een plek, bv. terug naar het portaal. Lukt de route niet, dan klaar
     * (en vliegt de volgende stap er gewoon heen). */
    static final class TunnelTo implements Skills.Task {
        final BlockPos to; private Dig.Route route; private Skills.Task steps; private Toss toss; private int tries, tosses;
        int expand = 400_000; private BlockPos failedAt; private Skills.Task landen; private int landingen, lucht;
        TunnelTo(BlockPos to) { this.to = to; }
        public String titel() { return "Door een gang naar " + to.toShortString(); }
        public String doing() { return steps != null ? steps.doing() : "route zoeken"; }
        public void reset() { if (steps != null) steps.reset(); }
        @Override public boolean unstick(String why) { if (steps == null) return false; steps = null; route = null; return true; }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (c.player.blockPosition().distSqr(to) < 3 * 3) return Skills.Status.done("");
            // Ook op de terugweg loopt de inventaris vol met puin: weggooien.
            if (toss != null) { if (toss.tick(c, h).state() == Skills.State.BEZIG) return Skills.Status.BUSY; toss = null; }
            if (Toss.free(c) < 2 && Toss.stacks(c, Dig::stone) > 1 && c.gui.screen() == null && tosses++ < 12) { Skills.Mine.release(c, h); Skills.Walk.stop(c, h); toss = new Toss(8, Dig::stone); return Skills.Status.BUSY; }
            if (steps != null) {
                var st = steps.tick(c, h);
                if (st.state() == Skills.State.BEZIG) return st;
                // Inventaris vol: dat is geen mislukte stap, eerst wegleggen (gezien 26-12: 21 cobweb-plekken overgeslagen met "Inventaris vol").
                if (st.state() == Skills.State.OPSLAG_NODIG) { Skills.Mine.release(c, h); Skills.Walk.stop(c, h); steps = null; return st; }
                steps = null; Skills.Mine.release(c, h); Skills.Walk.stop(c, h);
                if (st.state() == Skills.State.KLAAR) return Skills.Status.done("");
                // Niet opgeven door weg te vliegen (zo stierf hij in het lavameer): stil blijven staan en melden.
                // Verder gekomen sinds de vorige keer: dan telt het opnieuw.
                if (failedAt == null || failedAt.distSqr(c.player.blockPosition()) > 6 * 6) { failedAt = c.player.blockPosition(); tries = 0; }
                Log.d("GRAVEN", "gang: stap lukte niet (" + st.info() + "), opnieuw rekenen, één stap per keer");
                if (++tries > 4) return Skills.Status.fail("Ik stop: ik kom niet door de gang naar " + to.toShortString() + "; ik blijf hier staan.");
                return Skills.Status.BUSY;
            }
            // Pas rekenen als ik stevig sta: zwevend of midden in een sprong klopt het begin van de gang niet (28-12: vier minuten vast).
            if (landen != null) { if (landen.tick(c, h).state() == Skills.State.BEZIG) return Skills.Status.BUSY; landen = null; Skills.Walk.stop(c, h); }
            if (route == null && !c.player.onGround() && !c.player.isInWater()) {
                if (Skills.Fly.flying(c)) { if (landingen++ < 3) { landen = new Skills.Land(); return Skills.Status.BUSY; } }
                else if (lucht++ < 30) { Skills.Walk.stop(c, h); return Skills.Status.BUSY; }
            }
            lucht = 0;
            if (route == null) { route = new Dig.Route(c.player.blockPosition(), to, 2.2); route.maxG = 450; route.maxExpanded = expand; Log.d("GRAVEN", "gang terug naar " + to.toShortString() + " zoeken"); }
            int res = route.step(c, 5000);
            if (res == 0) return Skills.Status.BUSY;
            var r = route; route = null;
            if (res < 0) { Log.d("GRAVEN", "geen veilige gang (" + r.expanded + " stappen bekeken)"); return Skills.Status.fail("Ik stop: geen veilige gang naar " + to.toShortString() + " gevonden; ik blijf hier staan."); }
            Log.d("GRAVEN", "gang terug: " + r.path.size() + " stappen, " + r.tunnel(c).size() + " blocks hakken");
            steps = Dig.stepsFor(c, r, tries > 0 ? 1 : 3, true);
            return steps == null ? Skills.Status.done("") : Skills.Status.BUSY;
        }
    }

    /** Een mijnreis in de overworld (diamonds, lapis): ver van alle kisten en labels een plek met natuurlijke grond zoeken, een
     * trap omlaag graven, de ores halen, en door de gang weer omhoog. Lukt het daar niet, dan de volgende plek (3 keer). */
    static final class Deep implements Skills.Task {
        static final int MAX_SPOTS = 6, AWAY = 150; // de gangen zelf blijven op 110
        final String item, block; final int goal; final Collection<BlockPos> base;
        /** Minder vrije vakken dan dit: eerst de tas legen voor ik omlaag ga. */
        static final int ROOM = 10;
        /** Wat er na een volle tas gebeurt: 0 = verder, 1 = puin weggooien, 2 = thuis wegleggen, 3 = niets helpt. */
        static int clearStep(int free, int waste, boolean tossed, boolean stored) { return free >= ROOM ? 0 : waste > 1 && !tossed ? 1 : !stored ? 2 : free >= 3 ? 0 : 3; }
        private Skills.Task clear; private boolean tossed, stored; private int fullTrips; private boolean again;
        private int phase, start = -1, spots, spent0 = -1, climbs; private Skills.Task sub, kit; private boolean kitted; private BlockPos entry; private final Deque<BlockPos> todo = new ArrayDeque<>(); private String result = "";
        /** De laatste plek waar het lukte: daar ga ik eerst weer kijken. */
        private static BlockPos last;
        /** Waar ik deze sessie al gemined heb: daar niet weer heen (28-12: 10 rondes op dezelfde lege plekken, elke keer 30 diamonds te weinig). */
        private static final Deque<BlockPos> MINED = new ArrayDeque<>();
        static boolean fresh(int x, int z, Collection<int[]> mined) { return mined.stream().allMatch(m -> Math.hypot(m[0] - x, m[1] - z) >= 100); }
        private final int level;
        Deep(String item, String block, int goal, Collection<BlockPos> base) { this.item = item; this.block = block; this.goal = goal; this.base = new ArrayList<>(base); level = new Dig(item, block, goal, base).level() + 4; }
        private String name() { return item.replace("minecraft:", "").replace('_', ' '); }
        public String titel() { return "Minen: " + (goal * per(item)) + "x " + name() + (clear != null ? " · " + clear.titel() : kit != null ? " · " + kit.titel() : sub != null ? " · " + sub.titel() : ""); }
        public String doing() { return clear != null ? clear.doing() : kit != null ? kit.doing() : sub != null ? sub.doing() : "een plek zoeken om te minen"; }
        public void reset() { if (clear != null) clear.reset(); else if (kit != null) kit.reset(); else if (sub != null) sub.reset(); }
        @Override public boolean unstick(String why) { return clear != null ? clear.unstick(why) : kit != null ? kit.unstick(why) : sub != null && sub.unstick(why); }
        @Override public int gained(Minecraft c) { return clear != null ? clear.gained(c) : kit != null ? kit.gained(c) : sub == null ? -1 : sub.gained(c); }
        /** Plekken rondom mij, dichtbij eerst, die ver genoeg van je kisten en labels liggen. */
        static List<int[]> spots(int mx, int mz, Collection<int[]> base) {
            var out = new ArrayList<int[]>();
            for (int d : new int[] { 0, 130, 200, 300, 420, 560, 700, 850 }) for (int a = 0; a < (d == 0 ? 1 : 8); a++) {
                int x = mx + (int) Math.round(d * Math.cos(a * Math.PI / 4)), z = mz + (int) Math.round(d * Math.sin(a * Math.PI / 4));
                if (base.stream().allMatch(b -> Math.hypot(b[0] - x, b[1] - z) >= AWAY)) out.add(new int[] { x, z });
            }
            return out;
        }
        /** Natuurlijke, droge grond vlak bij deze plek, met niets gebouwds in de buurt; null = hier niet. */
        private BlockPos ground(Minecraft c, BlockPos at) {
            var lvl = c.level; var tops = new ArrayList<double[]>(); boolean fly = Skills.Fly.canFly(c);
            for (int dx = -32; dx <= 32; dx += 4) for (int dz = -32; dz <= 32; dz += 4) {
                int x = at.getX() + dx, z = at.getZ() + dz;
                if (!World.has(lvl, new BlockPos(x, 64, z))) continue;
                var top = new BlockPos(x, lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
                if (top.getY() <= 60 || !World.id(lvl.getBlockState(top)).matches("minecraft:(grass_block|dirt|coarse_dirt|podzol|stone|andesite|diorite|granite|mycelium)")) continue;
                int stop = fly ? Shaft.reach(c, top, level) : top.getY();
                tops.add(new double[] { Shaft.cost(top.getY(), stop, level, Math.hypot(dx, dz)), x, top.getY(), z });
            }
            tops.sort(Comparator.comparingDouble(q -> q[0]));
            for (var t : tops) {
                int x = (int) t[1], z = (int) t[3]; boolean ok = true;
                for (int ox = -8; ox <= 8 && ok; ox += 4) for (int oz = -8; oz <= 8 && ok; oz += 4) {
                    var q = new BlockPos(x + ox, lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x + ox, z + oz), z + oz);
                    if (Dig.built(lvl, q) || !lvl.getFluidState(q.below()).isEmpty()) ok = false;
                }
                if (ok) return new BlockPos(x, (int) t[2] + 1, z);
            }
            return null;
        }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (start < 0) { start = Skills.count(c, Skills.item(item)); { var me = c.player.blockPosition(); for (var q : spots(me.getX(), me.getZ(), base.stream().map(b -> new int[] { b.getX(), b.getZ() }).toList())) if (fresh(q[0], q[1], MINED.stream().map(b -> new int[] { b.getX(), b.getZ() }).toList())) todo.add(new BlockPos(q[0], me.getY(), q[1])); } if (last != null && base.stream().allMatch(b -> Math.hypot(b.getX() - last.getX(), b.getZ() - last.getZ()) >= AWAY)) todo.addFirst(last); }
            if (spent0 < 0) spent0 = Kit.spent;
            int got = Skills.count(c, Skills.item(item)) - start + (item.equals("minecraft:diamond") ? Kit.spent - spent0 : 0);
            switch (phase) {
                case 0 -> { // erheen, hoog in de lucht
                    // Eerst plek in de tas (28-12: 0 diamonds per reis met een volle tas): bovengronds puin weg, helpt dat niet dan thuis wegleggen.
                    if (clear != null) { var s = clear.tick(c, h); if (s.state() == Skills.State.BEZIG) return Skills.Status.BUSY; clear = null; Skills.Mine.release(c, h); Skills.Walk.stop(c, h); return Skills.Status.BUSY; }
                    if (kit == null && sub == null && !DigOut.deep(c)) {
                        int todoNow = clearStep(Toss.free(c), Toss.stacks(c, Dig::waste), tossed, stored);
                        if (todoNow == 1) { tossed = true; clear = new Skills.Optional(new Toss(30, Dig::waste), "Puin weggooien"); }
                        if (todoNow == 2) { stored = true; clear = storeHome == null ? null : storeHome.apply(item); }
                        if (clear != null) { Log.d("GRAVEN", Toss.free(c) + " vakken vrij voor het minen: " + (todoNow == 1 ? "eerst puin weggooien" : "eerst thuis wegleggen")); return Skills.Status.BUSY; }
                        if (todoNow == 3) return got > 0 ? Skills.Status.done(got + "x " + name() + " gemined.") : Skills.Status.fail("Mijn tas is te vol om " + name() + " te gaan minen.");
                    }
                    if (!kitted) { kitted = true; kit = Kit.before(c, block); }
                    if (kit != null) { var s = kit.tick(c, h); if (s.state() == Skills.State.BEZIG) return Skills.Status.BUSY; kit = null; Skills.Mine.release(c, h);
                        // Zonder pickaxe die de ore aankan heeft de reis geen zin (gezien 24-12: hij vertrok met een bijna lege).
                        if (Kit.uses(c, block)[0] < 10) return Skills.Status.fail("Ik heb geen goede pickaxe voor " + name() + " en ik kan er geen maken.");
                        return Skills.Status.BUSY; }
                    if (sub != null) { var s = sub.tick(c, h); if (s.state() == Skills.State.BEZIG) return s; sub = null; phase = 1; return Skills.Status.BUSY; }
                    // Nog in een oude gang: eerst naar boven. Anders keurt hij vanaf hier elke plek af (24-12: alle plekken in 0,2 s).
                    if (DigOut.deep(c)) {
                        if (climbs++ >= 2) return Skills.Status.fail("Ik zit nog onder de grond bij " + c.player.blockPosition().toShortString() + " en kom niet boven.");
                        kit = new Skills.Optional(DigOut.toSurface(), "Eerst naar boven"); return Skills.Status.BUSY;
                    }
                    if (todo.isEmpty() || spots >= MAX_SPOTS) return got > 0 ? Skills.Status.done(got + "x " + name() + " gemined.") : Skills.Status.fail("Ik vond geen goede plek om " + name() + " te minen, ver genoeg van je base. " + result);
                    entry = todo.poll();
                    Log.d("GRAVEN", "mijnplek proberen bij " + entry.getX() + " " + entry.getZ());
                    if (Math.hypot(entry.getX() - c.player.getX(), entry.getZ() - c.player.getZ()) > 12) sub = Skills.travel(c, new BlockPos(entry.getX(), Math.max(120, c.player.blockPosition().getY()), entry.getZ()), "een plek om te minen"); else phase = 1;
                    return Skills.Status.BUSY;
                }
                case 1 -> { // landen op natuurlijke grond
                    if (sub != null) {
                        var s = sub.tick(c, h); if (s.state() == Skills.State.BEZIG) return s; sub = null;
                        if (s.state() != Skills.State.KLAAR || c.player.blockPosition().distSqr(entry) > 6 * 6) { phase = 0; return Skills.Status.BUSY; }
                        spots++; phase = 2; entry = c.player.blockPosition();
                        Log.d("GRAVEN", "ik begin een gang naar " + name() + " bij " + entry.toShortString());
                        var dg = new Dig(item, block, goal - got / per(item), base); dg.away = 110;
                        // Bovengronds is er ruimte: eerst al het puin weg.
                        var way = new ArrayList<Skills.Task>();
                        if (Toss.stacks(c, Dig::stone) > 1) way.add(new Skills.Optional(new Toss(30, Dig::stone), "Puin weggooien"));
                        // Kan ik vliegen, dan recht omlaag: één blok per niveau in plaats van drie (24-12: 239 s trap vanaf y 90).
                        if (Skills.Fly.canFly(c)) way.add(new Skills.Optional(new Shaft(level), "Schacht omlaag"));
                        way.add(dg); sub = way.size() == 1 ? dg : new Skills.Seq(way); return Skills.Status.BUSY;
                    }
                    var g = ground(c, entry);
                    if (g == null) { phase = 0; return Skills.Status.BUSY; }
                    entry = g; sub = new Skills.Seq(List.of(Skills.travel(c, g, "de mijnplek"), new Skills.Optional(new Skills.Land(), "Landen"))); return Skills.Status.BUSY;
                }
                case 2 -> { // graven
                    var s = sub.tick(c, h);
                    if (c.player.getHealth() < 12 && s.state() == Skills.State.BEZIG && Skills.attackers(c, 8).isEmpty()) s = Skills.Status.fail("weinig levens, ik ga omhoog");
                    if (s.state() == Skills.State.OPSLAG_NODIG) {
                        // Boven legen en dan terug naar dezelfde plek; na 4 keer vol stoppen.
                        s = Skills.Status.done("mijn inventaris is vol"); tossed = stored = false;
                        if (++fullTrips > 4) spots = MAX_SPOTS; else { again = true; if (spots > 0) spots--; }
                    }
                    if (s.state() == Skills.State.BEZIG) return s;
                    result = s.info() == null ? "" : s.info(); Skills.Mine.release(c, h); Skills.Walk.stop(c, h);
                    // Alleen terug naar een plek waar het hele aantal lag; elke andere plek is leeg of arm.
                    if (got >= goal * per(item)) last = entry; else if (again) { todo.addFirst(entry); again = false; } else { if (entry.equals(last)) last = null; MINED.addLast(entry); if (MINED.size() > 60) MINED.removeFirst(); }
                    Log.d("GRAVEN", "klaar met minen: " + result + "; " + got + "x " + name() + ", terug omhoog");
                    phase = 3; final var top = entry;
                    // Terugvliegen door mijn eigen schacht of gang; lukt dat niet, dan lopend (24-12: 132 s aan de weg terug).
                    var walk = new Skills.Later("Terug omhoog", () -> { var me = Minecraft.getInstance().player.blockPosition(); return me.getY() < top.getY() - 6 && DigOut.deep(Minecraft.getInstance()) ? new TunnelTo(top) : new Skills.Wait(0); });
                    sub = Skills.Fly.canFly(c) && DigOut.deep(c) ? new Skills.Seq(List.of(new Skills.Optional(DigOut.toSurface(), "Terug omhoog vliegen"), walk))
                        : c.player.blockPosition().getY() < entry.getY() - 6 ? new TunnelTo(entry) : new Skills.Wait(0); return Skills.Status.BUSY;
                }
                default -> { // door de gang omhoog
                    var s = sub.tick(c, h);
                    if (s.state() == Skills.State.BEZIG) return s;
                    if (s.state() == Skills.State.MISLUKT) return s;
                    if (got < goal * per(item) && spots < MAX_SPOTS && c.player.getHealth() >= 12) { phase = 0; sub = null; kitted = tossed = false; return Skills.Status.BUSY; }
                    return got > 0 ? Skills.Status.done(got + "x " + name() + " gemined.") : Skills.Status.fail("Geen " + name() + " gevonden. " + result);
                }
            }
        }
    }

    /** Recht omlaag hakken vanaf vaste grond, één blok breed. Vóór elk blok kijkt hij of het blok eronder vast en veilig is; bij een
     * grot, water, gravel of lava in de buurt stopt hij en gaat het graven met een trap verder. Terug omhoog vliegt hij. */
    static final class Shaft implements Skills.Task {
        final int goalY; private int t, airT, lands, steerT, anchors; private boolean begun; private Skills.Task sub; private Skills.ToHotbar fetch; private boolean centered; private BlockPos at; private int from = Integer.MIN_VALUE;
        Shaft(int goalY) { this.goalY = goalY; }
        public String titel() { return "Schacht omlaag naar y " + goalY; }
        public String doing() { return "recht omlaag hakken"; }
        public void reset() { sub = null; fetch = null; t = 0; }
        /** Tot welke y deze kolom dicht en droog is (snel gekeken; tijdens het hakken kijkt hij nauwkeuriger). */
        static int reach(Minecraft c, BlockPos top, int goalY) {
            var l = c.level; var q = new BlockPos.MutableBlockPos();
            for (int y = top.getY(); y > goalY; y--) {
                var st = l.getBlockState(q.set(top.getX(), y, top.getZ()));
                if (st.isAir() || !st.getFluidState().isEmpty() || Dig.falling(st)) return y + 1;
                for (var d : Direction.Plane.HORIZONTAL) if (!l.getFluidState(q.set(top.getX() + d.getStepX(), y, top.getZ() + d.getStepZ())).isEmpty()) return y + 1;
            }
            return goalY;
        }
        /** Hoelang omlaag ongeveer duurt vanaf hier: schacht 1 s per niveau, trap 2,5 s, en het stukje vliegen erheen. */
        static double cost(int top, int stop, int goalY, double away) { return Math.max(0, top - stop) + 2.5 * Math.max(0, stop - goalY) + .3 * away; }
        /** Sta ik voor het hakken naast het gekozen blok? Is de schacht begonnen, dan schuif ik niet meer op. */
        static boolean moved(boolean begun, int ax, int az, int x, int z) { return !begun && (ax != x || az != z); }
        static boolean off(double x, double z) { return Math.max(Math.abs(x), Math.abs(z)) > .17; }
        private Skills.Status end(Minecraft c, Hands h, String why) {
            Skills.Mine.release(c, h); Skills.Walk.stop(c, h); Log.d("GRAVEN", "schacht: van y " + from + " naar y " + c.player.blockPosition().getY() + " (" + why + ")"); return Skills.Status.done("");
        }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (sub != null) { var s = sub.tick(c, h); if (s.state() == Skills.State.BEZIG) return Skills.Status.BUSY; sub = null; Skills.Walk.stop(c, h); }
            if (fetch != null) { var s = fetch.tick(c, h); if (s.state() == Skills.State.BEZIG) return Skills.Status.BUSY; fetch = null; if (s.state() == Skills.State.MISLUKT) return end(c, h, "kreeg de pickaxe niet in mijn hand"); }
            var p = c.player; var me = p.blockPosition();
            if (from == Integer.MIN_VALUE) from = me.getY();
            if (c.gui.screen() != null) { Hands.closeScreen(c); return Skills.Status.BUSY; }
            if (!centered) { centered = true; at = me; sub = new Skills.Seq(List.of(new Skills.Optional(new Skills.Land(), "Landen"), new Skills.Optional(new Skills.Walk(me, .15, null), "Midden op het blok"))); return Skills.Status.BUSY; }
            if (me.getY() <= goalY) return end(c, h, "diep genoeg");
            // Bij het landen schuif ik soms een blok of twee door (24-12: 2 van de 2 keer opgegeven). Nog niets gehakt: dan begint de
            // schacht gewoon waar ik nu sta. Elk blok wordt daarna toch apart gecontroleerd.
            if (moved(begun, at.getX(), at.getZ(), me.getX(), me.getZ()) && p.onGround() && !Skills.Fly.flying(c) && anchors < 4) {
                anchors++; steerT = 0; h.hold(c, Hands.Key.VOORUIT, false); h.hold(c, Hands.Key.SNEAK, false);
                Log.d("GRAVEN", "schacht begint waar ik landde: " + me.toShortString() + " in plaats van " + at.toShortString()); at = me; return Skills.Status.BUSY;
            }
            // Eerst echt staan: met de vliegmodule aan (Vesper) zak ik niet (24-12: "ik zak niet" op de eerste blok).
            if (Skills.Fly.flying(c)) { Skills.Mine.release(c, h); if (++lands > 6) return end(c, h, "vliegen ging niet uit"); sub = new Skills.Optional(new Skills.Land(), "Landen"); return Skills.Status.BUSY; }
            // Midden boven het blok: ik ben 0,6 breed, dus met meer dan 0,2 ernaast blijf ik op de rand hangen. Sneakend schuiven.
            double ox = at.getX() + .5 - p.getX(), oz = at.getZ() + .5 - p.getZ();
            if (off(ox, oz)) {
                h.hold(c, Hands.Key.AANVAL, false); if (++steerT > 100) return end(c, h, "ik kom niet midden op het blok");
                boolean ready = Skills.turn(c, Math.toDegrees(Math.atan2(-ox, oz)), p.getXRot(), 8);
                h.hold(c, Hands.Key.SNEAK, true); h.hold(c, Hands.Key.VOORUIT, ready); return Skills.Status.BUSY;
            }
            if (steerT > 0) { steerT = 0; h.hold(c, Hands.Key.VOORUIT, false); h.hold(c, Hands.Key.SNEAK, false); return Skills.Status.BUSY; }
            if (me.getX() != at.getX() || me.getZ() != at.getZ()) return end(c, h, "niet meer boven de schacht");
            if (me.getY() != at.getY()) { at = me; t = 0; airT = 0; }
            var q = me.below(); var l = c.level; var st = l.getBlockState(q);
            if (st.isAir()) {
                Skills.Mine.release(c, h);
                return ++airT > 60 ? end(c, h, String.format(Locale.ROOT, "ik zak niet: op de grond %b, ernaast %.2f %.2f, y %.2f, snelheid %.2f", p.onGround(), ox, oz, p.getY(), p.getDeltaMovement().y)) : Skills.Status.BUSY;
            }
            // Alleen verder als ik daarna weer op een vast blok sta, zonder lava, water of vallend zand in de buurt.
            if (!p.onGround()) { h.hold(c, Hands.Key.AANVAL, false); return ++airT > 60 ? end(c, h, "ik kom niet op de grond") : Skills.Status.BUSY; }
            airT = 0;
            var under = q.below(); var us = l.getBlockState(under);
            if (us.getCollisionShape(l, under).isEmpty() || !us.getFluidState().isEmpty() || Dig.falling(us)) return end(c, h, "grot, water of gravel eronder");
            if (!Dig.diggable(c, q) || Dig.hotNear(l, under, 3) || Dig.built(l, q)) return end(c, h, "niet veilig bij " + q.toShortString());
            if (++t > 200) return end(c, h, "blok bleef staan");
            int tool = Skills.bestTool(c, st);
            if (tool < 0 && st.requiresCorrectToolForDrops()) return end(c, h, "geen pickaxe");
            if (tool >= 9) { Skills.Mine.release(c, h); fetch = new Skills.ToHotbar(tool); return Skills.Status.BUSY; }
            if (tool >= 0 && p.getInventory().getSelectedSlot() != tool) { h.hotbar(c, tool); return Skills.Status.BUSY; }
            Skills.turn(c, p.getYRot(), 90, 1); begun = true;
            h.hold(c, Hands.Key.AANVAL, c.hitResult instanceof net.minecraft.world.phys.BlockHitResult b && b.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && b.getBlockPos().equals(q));
            return Skills.Status.BUSY;
        }
    }

    /** Vrijliggende blokken van één soort afgraven, telkens de dichtstbijzijnde plek. Nooit binnen 20 blokken van een kist
     * of label die ik ken (je basis, je machines) en niet hoger dan waar het natuurlijk ligt. */
    static final class Dig implements Skills.Task {
        final String item, block; final int goal; final Collection<BlockPos> base; ClientMods.Area area;
        private int start = -1, searches, strips; private long lastSearch; private Skills.Mine mine; private final Set<BlockPos> tried = new HashSet<>();
        /** Plekken waar ik in brand vloog: daar 10 blokken omheen niet meer graven (gezien: 11 keer in hetzelfde vuur bij quartz). */
        /** Ores naast vuur dat niet uitging: ook op een volgende reis en na een herstart overslaan (gezien 25-12: elke reis dezelfde 5 aders,
         * 2 ore in 4 minuten, en na een herstart weer). Staat per dimensie in het geheugen van deze server. */
        private static final Set<BlockPos> FIRED = java.util.Collections.synchronizedSet(new HashSet<>());
        private static int douseFails; private static String fireDim = ""; private static Memory fireOf;
        private static int day() { return (int) (System.currentTimeMillis() / 86_400_000L); }
        /** Andere dimensie of server: de vuurplekken van daar. */
        private static void loadFire(Minecraft c) {
            var m = Memory.current; String dim = c.level.dimension().identifier().toString();
            if (m == null || m == fireOf && dim.equals(fireDim)) return;
            fireOf = m; fireDim = dim; FIRED.clear(); burnt.clear();
            for (var p : m.fire(dim, day())) (p[3] > 0 ? burnt : FIRED).add(new BlockPos(p[0], p[1], p[2]));
            if (!FIRED.isEmpty() || !burnt.isEmpty()) Log.d("GRAVEN", "vuurplekken onthouden: " + FIRED.size() + " ores en " + burnt.size() + " plekken sla ik over");
        }
        /** r 0: alleen dit blok; anders de hele plek. */
        private static void fire(BlockPos p, int r) {
            (r > 0 ? burnt : FIRED).add(p.immutable());
            if (Memory.current != null && Memory.current == fireOf) Memory.current.fire(fireDim, p.getX(), p.getY(), p.getZ(), r, day());
        }
        static boolean avoid(BlockPos p) { synchronized (burnt) { return FIRED.contains(p) || burnt.stream().anyMatch(b -> b.distSqr(p) < 10 * 10); } }
        private static final List<BlockPos> burnt = java.util.Collections.synchronizedList(new ArrayList<>()); // ook voor een volgende graaftaak
        static boolean fireNear(net.minecraft.world.level.Level lvl, BlockPos p, int r) {
            for (var q : BlockPos.betweenClosed(p.offset(-r, -2, -r), p.offset(r, 4, r))) {
                String id = World.id(lvl.getBlockState(q));
                if (id.endsWith(":fire") || id.endsWith("soul_fire") || id.endsWith("magma_block") || lvl.getFluidState(q).is(net.minecraft.tags.FluidTags.LAVA)) return true;
            }
            return false;
        }
        /** Lava of magma vlakbij: daar blijf ik weg. Vuur niet: dat sla ik eerst uit (timon 23-12: "hij moet het gewoon weg hakken"). */
        static boolean hotNear(net.minecraft.world.level.Level lvl, BlockPos p, int r) {
            for (var q : BlockPos.betweenClosed(p.offset(-r, -2, -r), p.offset(r, 4, r))) {
                if (World.id(lvl.getBlockState(q)).endsWith("magma_block") || lvl.getFluidState(q).is(net.minecraft.tags.FluidTags.LAVA)) return true;
            }
            return false;
        }
        static List<BlockPos> fires(net.minecraft.world.level.Level lvl, Collection<BlockPos> around, int r) {
            var out = new LinkedHashSet<BlockPos>();
            for (var p : around) for (var q : BlockPos.betweenClosed(p.offset(-r, -2, -r), p.offset(r, 4, r))) {
                String id = World.id(lvl.getBlockState(q));
                if (id.endsWith(":fire") || id.endsWith("soul_fire")) out.add(q.immutable());
            }
            return new ArrayList<>(out);
        }
        private Skills.Task douse; private long douseT; private boolean noted; private int stucks, rounds, roundGot = -1;
        Dig(String item, String block, int goal, Collection<BlockPos> base) { this.item = item; this.block = block; this.goal = goal; this.base = base; }
        /** Wat ik heb, plus wat er tussendoor in een kist ging: anders begint de teller na het wegleggen weer onderaan (30-12: 0/64 stone, 55 minuten lang). */
        int have(Minecraft c) { return haveOf(c, item, block) + weg; }
        private int weg, vorige = -1;
        /** Zoveel ging er in één keer uit de tas naar een kist; kleine beetjes zijn neergezette blokken. */
        static int weggelegd(int vorige, int nu) { return vorige - nu >= 32 ? vorige - nu : 0; }
        /** Ook het ore-blok zelf telt (Silk Touch): dat smelt hij later (gezien 25-12: 0/24 quartz met 70 ore bij zich). */
        static int haveOf(Minecraft c, String item, String block) {
            int n = Skills.count(c, Skills.item(item));
            return block.endsWith("_ore") && !oreItem(item, block) ? n + Skills.count(c, Skills.item(block)) + Skills.count(c, Skills.item(block.replace("minecraft:", "minecraft:deepslate_"))) : n;
        }
        /** Heeft dit blok een pickaxe nodig en heb ik er geen die het oplevert (Silk Touch op stone telt niet, zie Skills.bestTool)? */
        static boolean noPick(Minecraft c, String block) {
            var b = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse(block));
            var st = b.defaultBlockState();
            if (!st.requiresCorrectToolForDrops() || !st.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE)) return false;
            int t = Skills.bestTool(c, st); if (t < 0) return true;
            // bestTool geeft bij alleen een silk touch pickaxe toch die: goed om te hakken, maar er komt geen cobblestone uit.
            return block.matches("minecraft:(stone|deepslate|blackstone)") && Skills.silk(c.player.getInventory().getItem(t)) && !wantRaw(block);
        }
        private Skills.Task shears; private int shearsTries, pickTries, shovelTries; private static int pickNest;
        /** Dit blok levert het op. Dirt: ook grasblokken (die geven dirt zonder zijdezacht; in je box ligt de dirt onder gras). */
        boolean is(String id) { return id.equals(block) || DEEP.contains(block) && id.equals(block.replace("minecraft:", "minecraft:deepslate_")) || block.equals("minecraft:dirt") && id.equals("minecraft:grass_block"); }
        public String titel() { return "Afgraven: " + block.replace("minecraft:", "") + " (" + Math.max(0, have(Minecraft.getInstance()) - Math.max(0, start)) + "/" + goal * per(item) + ")"; }
        /** Veel steen: een gang van 3 breed in plaats van losse plekken (zie Galerij). Lukt dat hier niet, dan zoals altijd. */
        private int steenT, steenGot; private Galerij gang; private int gangFails, gangGot, gangT; private BlockPos gangBij;
        private void gangWeg(Minecraft c, Hands h, String why) { Log.d("GALERIJ", "gestopt na " + gang.gangen + " gangen: " + why); gang = null; Skills.Mine.release(c, h); Skills.Walk.stop(c, h); }
        private Skills.Task craft; private long craftWait;
        public String doing() { return craft == null && gang != null ? gang.doing() : craft != null ? craft.doing() : steps != null ? steps.doing() : route != null ? "route zoeken" : mine == null ? "plek zoeken" : mine.doing(); }
        public void reset() { if (mine != null) mine.reset(); if (gang != null) gang.reset(); }
        /** In een gang op weg naar de ore komt er nog niets bij: dat telt niet als "het lukt niet" (gezien 24-12: halverwege de trap
         * naar diamond-diepte brak meekijken af en klom hij 44 blokken terug). Echt vastzitten merkt "op dezelfde plek" nog steeds. */
        @Override public int gained(Minecraft c) { return start < 0 || steps != null || route != null || toss != null || craft != null || shears != null || escape != null ? -1 : have(c); }
        /** Vast (gezien: hij kon niet bij het begin van de gang): deze plek overslaan en iets anders kiezen. */
        @Override public boolean unstick(String why) {
            if (craft != null) { craft = null; craftWait = System.currentTimeMillis() + 60_000; return true; }
            if (steps != null) { steps = null; int n = reroutes.merge(stepsGoal, 1, Integer::sum); again(n); Log.d("GRAVEN", "vast in de gang, opnieuw rekenen"); return true; }
            if (gang != null) { if (++gangFails > 2) { gang = null; gangBij = Minecraft.getInstance().player.blockPosition(); Log.d("GALERIJ", "te vaak vast: verder met losse plekken"); } else gang.laat(); return true; }
            if (mine == null) return false;
            // Er komt niets bij: dit hele stuk laten, en de tweede keer deze plek helemaal.
            if (why.contains("niets bij") && !debris()) {
                if (++nothing > 1) return false;
                poor.add(Minecraft.getInstance().player.blockPosition().immutable()); tried.addAll(mine.targets()); mine = null; Log.d("GRAVEN", "er komt niets bij: dit stuk laat ik"); return true;
            }
            // Eerst alleen het blok waar het om ging laten, de rest van de plek niet (gezien: weg met 3 van de 25 moss terwijl er 22 lagen).
            var cur = mine.current();
            if (cur != null && mine.targets().size() > 4 && ++stucks <= 3) {
                int left = mine.drop(q -> q.distSqr(cur) <= 1); mine.reset();
                Log.d("GRAVEN", "vast bij " + cur.toShortString() + ": dat blok laat ik, nog " + left + " hier"); return true;
            }
            tried.addAll(mine.targets()); Log.d("GRAVEN", "vast bij deze plek, ik kies een andere"); mine = null; return true;
        }
        private Skills.Task escape; private BlockPos escapedAt;
        /** Ik kom ergens niet bij: zit ik zelf in een gat, dan eerst daaruit en pas daarna plekken afstrepen. Eén keer per plek waar ik sta.
         * Is er al ruimte om mij heen, dan is DigOut meteen klaar. */
        private boolean escape(Minecraft c, Hands h, String why) {
            var me = c.player.blockPosition();
            if (debris() || DEEP.contains(block) || escapedAt != null && escapedAt.distSqr(me) < 12 * 12 || !Skills.Fly.canFly(c) || DigOut.hopeless(me)) return false;
            escapedAt = me; Log.d("GRAVEN", "ik kom er niet bij (" + why + "): eerst kijken of ik in een gat zit");
            Skills.Mine.release(c, h); Skills.Walk.stop(c, h); mine = null; approach = null; escape = DigOut.best(c); return true;
        }
        public Skills.Status tick(Minecraft c, Hands h) {
            loadFire(c);
            if (escape != null) { if (escape.tick(c, h).state() == Skills.State.BEZIG) return Skills.Status.BUSY; escape = null; Skills.Mine.release(c, h); Skills.Fly.stop(c, h); return Skills.Status.BUSY; }
            if (oreItem(item, block)) oreT = System.currentTimeMillis();
            if (block.endsWith("_leaves") || block.equals("minecraft:vine") || block.equals("minecraft:short_grass") || block.equals("minecraft:tall_grass")) {
                Wide.leavesT = System.currentTimeMillis(); // ook vines en gras: alleen met shears (26-12: tientallen vines met de axe, 0 gekregen)
                // Shears op: nieuwe halen of craften (gezien 25-12: 5 minuten met een sword op leaves geslagen, daar valt niets uit).
                if (shears != null) { var ss = shears.tick(c, h); if (ss.state() == Skills.State.BEZIG) return Skills.Status.BUSY; shears = null; }
                if (!Wide.usableShears(c) && c.gui.screen() == null) {
                    Skills.Mine.release(c, h); Skills.Walk.stop(c, h); mine = null;
                    if (shearsTries++ >= 4) return Skills.Status.fail("Mijn shears zijn op en ik kan geen nieuwe maken.");
                    Log.d("GRAVEN", "shears op: ik haal of craft nieuwe"); shears = Wide.needShears("leaves"); return Skills.Status.BUSY;
                }
            }
            rawWanted = item.contains(":") ? item : "minecraft:" + item; // een lijst zet soms meer taken klaar, de laatste won dan
            if (item.matches("(minecraft:)?stone") && !silkPick()) { stoneHeel = false; Skills.Mine.release(c, h); Skills.Walk.stop(c, h); return Skills.Status.fail("Mijn silk touch pickaxe is bijna op, dus stone smelt ik weer uit cobblestone."); }
            // Geen pickaxe waarmee dit blok iets oplevert (27-12: alleen nog een Silk Touch pickaxe, 3 rondes 0/768 stone): eerst een nieuwe.
            if (craft == null && c.gui.screen() == null && System.currentTimeMillis() > craftWait && !DEEP.contains(block) && noPick(c, block)) {
                if (pickTries++ >= 3) return Skills.Status.fail("Ik heb geen pickaxe die " + block.replace("minecraft:", "") + " oplevert; maken lukte 3 keer niet.");
                Skills.Mine.release(c, h); Skills.Walk.stop(c, h); mine = null;
                // Genoeg voor wat er nog moet, in één keer (27-12: steeds na 131 blokken 5 minuten pickaxe maken, wachten op een oven voor iron).
                // Stone pickaxes: geen oven nodig. Zo'n 120 blokken per stuk, hooguit 6.
                int rest = goal * per(item) - (start < 0 ? 0 : have(c) - start), n = Math.max(1, Math.min(6, rest / 120 + 1));
                // Dit is al de cobblestone voor een nieuwe pickaxe: dan van hout, anders vraagt de ene taak eindeloos om de andere (31-12, in de test).
                if (supply != null) craft = pickNest > 0 ? supply.apply("wooden_pickaxe", 1) : supply.apply("stone_pickaxe", n);
                if (craft == null) craft = Kit.here(c, List.of("minecraft:stone_pickaxe", "minecraft:iron_pickaxe"));
                if (craft == null && supply != null) craft = supply.apply("iron_pickaxe", 1);
                if (craft == null) return Skills.Status.fail("Ik heb geen pickaxe die " + block.replace("minecraft:", "") + " oplevert en ik kan er geen maken.");
                Log.d("GEREEDSCHAP", "geen goede pickaxe voor " + block.replace("minecraft:", "") + ": eerst een nieuwe maken");
            }
            // Shovel op (of nooit gehad) en nog veel te gaan: eerst nieuwe, hooguit 2 keer per klus. Lukt dat niet, dan met de hand verder.
            if (craft == null && shovelTries < 2 && c.gui.screen() == null && System.currentTimeMillis() > craftWait && c.player.onGround()) {
                int rest = goal - (start < 0 ? 0 : have(c) - start) / per(item), n = rest < 48 ? 0 : shovels(rest);
                if (n > 0 && noShovel(c, block)) {
                    // Ter plekke uit wat ik bij me heb. Anders alleen voor een grote rest een stone shovel: voor iron vloog hij in de
                    // test kilometers ver om 1 raw iron te minen, voor de laatste 108 gravel.
                    var ms = Kit.here(c, List.of("minecraft:iron_shovel", "minecraft:stone_shovel", "minecraft:wooden_shovel")); shovelTries++;
                    if (ms == null && rest >= 300) ms = makeShovels(n, true);
                    if (ms != null) { Skills.Mine.release(c, h); Skills.Walk.stop(c, h); mine = null; craft = new Skills.Optional(ms, "Shovel maken"); Log.d("GEREEDSCHAP", "geen shovel voor " + block.replace("minecraft:", "") + ", nog " + rest + " blokken: ik maak er " + n); }
                }
            }
            { int nu = haveOf(c, item, block); weg += weggelegd(vorige, nu); vorige = nu; }
            if (start < 0) { start = have(c); spent0 = Kit.spent; }
            int got = have(c) - start + (deepDiamond() ? Kit.spent - spent0 : 0);
            if (got >= goal * per(item)) { Skills.Mine.release(c, h); Skills.Walk.stop(c, h); return Skills.Status.done(got + "x " + item.replace("minecraft:", "") + " gehaald."); }
            // Goede vindplaats: onthouden, zodat hij er de volgende keer meteen heen gaat (Seek). Een plek die jij noemde blijft staan.
            if (!noted && got >= 32 && area == null && Memory.current != null && c.level.dimension().identifier().toString().equals("minecraft:overworld")) {
                noted = true; String kind = block.replace("minecraft:", "");
                if (Memory.current.vindplaats(kind) == null | Seek.LEEG.remove(kind)) {
                    var at = c.player.blockPosition(); Memory.current.vindplaats(kind, new Memory.Place("minecraft:overworld", at.getX(), at.getY(), at.getZ(), System.currentTimeMillis()));
                    Log.d("GRAVEN", "vindplaats van " + kind + " onthouden");
                }
            }
            // Pickaxe (bijna) op in een diepe gang: hier een nieuwe craften. Kan dat niet en is er niets meer: stoppen, dan gaat hij omhoog.
            if (craft != null) {
                Skills.Status cs; pickNest++; try { cs = craft.tick(c, h); } finally { pickNest--; }
                if (cs.state() == Skills.State.BEZIG) return Skills.Status.BUSY;
                Hands.closeScreen(c); craft = null; Skills.Mine.release(c, h);
                if (upgrading) { upgrading = false; if (Skills.count(c, Skills.item("minecraft:diamond_pickaxe")) > 0) Kit.spent += 3; }
                if (cs.state() == Skills.State.MISLUKT) { craftWait = System.currentTimeMillis() + 60_000; Log.d("GEREEDSCHAP", "craften lukte niet: " + cs.info()); }
                return Skills.Status.BUSY;
            }
            if (DEEP.contains(block) && c.gui.screen() == null && toss == null) {
                if (Kit.upgradeNow(c, item) && System.currentTimeMillis() > craftWait) {
                    craft = Kit.here(c, List.of("minecraft:diamond_pickaxe"));
                    if (craft != null) { upgrading = true; Skills.Mine.release(c, h); Skills.Walk.stop(c, h); return Skills.Status.BUSY; }
                    craftWait = System.currentTimeMillis() + 5_000;
                }
                var left = Kit.uses(c, block); var ids = Kit.wanted(left[0], left[1], Kit.simple(block));
                if (!ids.isEmpty() && System.currentTimeMillis() > craftWait) {
                    craft = Kit.here(c, ids);
                    if (craft != null) { Skills.Mine.release(c, h); Skills.Walk.stop(c, h); return Skills.Status.BUSY; }
                    craftWait = System.currentTimeMillis() + 5_000;
                }
                // Iets overhouden voor de weg terug: die ligt meestal open, maar er kan gravel of een blok in de weg zitten.
                if (left[0] <= 0 || left[0] + left[1] <= 25 && Kit.below(c)) { Skills.Mine.release(c, h); Skills.Walk.stop(c, h); return Skills.Status.fail("Mijn pickaxe is bijna op en ik kan hier geen nieuwe maken. " + got + " gehaald."); }
            }
            // Bijna vol met netherrack (gezien: 6 stapels na 4 minuten): weggooien in plaats van naar huis.
            if (toss != null) {
                var ts = toss.tick(c, h); if (ts.state() == Skills.State.BEZIG) return Skills.Status.BUSY;
                // Lukte het niet (geen ruimte in de gang), dan eerst 30 s doorgraven (gezien: elke tik opnieuw, 284 keer).
                if (Toss.free(c) < 4) { tossWait = System.currentTimeMillis() + 30_000; Log.d("GRAVEN", "puin weggooien lukte nu niet" + (ts.info().isBlank() ? "" : " (" + ts.info() + ")") + ", later nog eens"); }
                toss = null;
            }
            if ((debris() || deep(item)) && System.currentTimeMillis() > tossWait && Toss.free(c) < 4 && Toss.stacks(c, Dig::stone) > 1 && c.gui.screen() == null) { Skills.Mine.release(c, h); Skills.Walk.stop(c, h); toss = new Toss(10, Dig::stone); Log.d("GRAVEN", "inventaris bijna vol: puin weggooien"); return Skills.Status.BUSY; }
            walked(c);
            if (move != null) {
                var ms = move.tick(c, h);
                if (ms.state() == Skills.State.BEZIG) return ms;
                move = null; Skills.Walk.stop(c, h);
                if (ms.state() != Skills.State.KLAAR) { entry = null; Log.d("GRAVEN", "kom niet bij de beginplek (" + ms.info() + "): een andere zoeken"); }
                return Skills.Status.BUSY;
            }
            if (steps != null) {
                if (c.player.isOnFire()) { steps = null; Skills.Mine.release(c, h); return Skills.Status.BUSY; }
                var st = steps.tick(c, h);
                if (st.state() == Skills.State.BEZIG) return st;
                // Inventaris vol: dat is geen mislukte stap, eerst wegleggen (gezien 26-12: 21 cobweb-plekken overgeslagen met "Inventaris vol").
                if (st.state() == Skills.State.OPSLAG_NODIG) { Skills.Mine.release(c, h); Skills.Walk.stop(c, h); steps = null; return deep(item) && makeRoom(c) ? Skills.Status.BUSY : st; }
                steps = null; Skills.Mine.release(c, h); Skills.Walk.stop(c, h);
                // Vol midden in de gang: puin eruit en verder (24-12: 38 nieuwe gangen in 2 s en toen zonder diamonds naar boven).
                if (st.state() == Skills.State.OPSLAG_NODIG) return makeRoom(c) ? Skills.Status.BUSY : st;
                if (st.state() == Skills.State.MISLUKT) {
                    // Niet meteen opgeven: opnieuw rekenen vanaf waar ik nu sta (3 keer per debris).
                    int n = reroutes.merge(stepsGoal, 1, Integer::sum);
                    Log.d("GRAVEN", "gangstap lukte niet (" + st.info() + "), opnieuw rekenen (" + n + ")");
                    again(n);
                    mine = null; return Skills.Status.BUSY;
                }
            }
            if (gang == null && gangFails < 6 && (gangBij == null || gangBij.distSqr(c.player.blockPosition()) > 24 * 24) && area == null && !wet && (mine == null || mine.empty()) && Galerij.loont(block, goal * per(item) - got)) {
                gang = new Galerij(this::is, q -> nearBase(q) || built(c.level, q) || avoid(q)); gangT = 0; gangGot = got;
            }
            // Steen zonder goede gang en anderhalve minuut niets erbij: deze plek is op, dan zoekt Seek een nieuwe (1-1: een half uur naar blokken waar hij niet bij kon).
            if (got > steenGot || got < steenGot - 8) { steenGot = got; steenT = 0; }
            if (gang == null && gangFails > 0 && area == null && Galerij.loont(block, goal * per(item) - got) && ++steenT > 20 * 90) { steenT = 0; Skills.Mine.release(c, h); Skills.Walk.stop(c, h); return Skills.Status.fail("Geen vrijliggend " + block.replace("minecraft:", "") + " gevonden waar ik bij kan. " + got + " gehaald."); }
            if (gang != null) {
                // Alleen tikken dat ik echt hak: na het wegleggen (30-12: 9 minuten weg) leek het anders meteen "te weinig erbij in 60 s".
                if (gang.hakt()) gangT++; if (got < gangGot) gangGot = got;
                if (got >= gangGot + 48) { gangGot = got; gangT = 0; }
                var gs = gangT > 20 * 60 ? Skills.Status.fail("te weinig erbij in 60 s") : gang.tick(c, h);
                if (gs.state() == Skills.State.BEZIG || gs.state() == Skills.State.OPSLAG_NODIG) return gs;
                gangFails++; gangBij = c.player.blockPosition(); gangWeg(c, h, gs.info()); return Skills.Status.BUSY;
            }
            // Tussen twee plekken in de lucht zonder grond onder mij (bv. na een mislukte ader boven lava): eerst naar vaste grond.
            if (steps == null && (mine == null || mine.empty())) {
                // Boven lava hangen (28-12: "4 blokken boven lava: niet lager", tot de taak na 25 s stopte): niet hier landen maar naar een nieuwe beginplek.
                if (ground == null && block.endsWith("ancient_debris") && moves < 8 && Skills.Fly.flying(c) && !c.player.onGround() && lavaBelow(c)) {
                    var to = begin(c);
                    if (to != null) {
                        moves++; badStarts.add(to); entry = to; route = null; probe = null;
                        Log.d("GRAVEN", "ik hang boven lava bij " + c.player.blockPosition().toShortString() + ": naar een nieuwe beginplek " + to.toShortString());
                        Skills.Mine.release(c, h); Skills.Walk.stop(c, h); move = cruise(to, "een beginplek voor de gang"); return Skills.Status.BUSY;
                    }
                }
                if (ground == null && grounds < 3) { ground = Skills.toGround(c); if (ground != null) { grounds++; Skills.Mine.release(c, h); } }
                if (ground != null) {
                    if (ground.tick(c, h).state() == Skills.State.BEZIG) return Skills.Status.BUSY;
                    ground = null; return Skills.Status.BUSY;
                }
            }
            if (mine == null || mine.empty()) {
                grounds = 0;
                var found = debris() ? findDebris(c) : find(c, goal * per(item) - got);
                if (found.isEmpty() && debris() && pending) return Skills.Status.BUSY; // nog aan het rekenen
                // Geen debris te zien: zelf een gang graven op y 15 (timon 23-12, zo doe je dat), en dan opnieuw kijken.
                if (found.isEmpty() && debris() && strips < 40) {
                    var plan = strip(c);
                    int far = plan == null ? 0 : plan.size() - 1;
                    if (block.endsWith("ancient_debris") && elsewhere(c.player.getBlockY(), hi(), far, moves)) {
                        var me = c.player.blockPosition(); var to = begin(c);
                        if (to != null) {
                            moves++; badStarts.add(to); entry = to; searches = 0;
                            Log.d("GRAVEN", "hier kan geen gang beginnen (" + far + " stappen, op " + World.id(c.level.getBlockState(me.below())) + ", bij een kist: " + nearBase(me) + ", bij iets gebouwds: " + built(c.level, me) + "): naar " + to.toShortString());
                            Skills.Mine.release(c, h); move = cruise(to, "een beginplek voor de gang"); return Skills.Status.BUSY;
                        }
                    }
                    if (plan != null) {
                        strips++; searches = 0;
                        Log.d("GRAVEN", "nog geen " + block.replace("minecraft:", "") + " te bereiken: gang " + strips + " van " + (plan.size() - 1) + " stappen vanaf " + c.player.blockPosition().toShortString() + " naar " + plan.getLast().toShortString());
                        // Stap voor stap: hakken en meteen meelopen (gezien: als één lijst blocks bleef hij boven aan de trap staan).
                        var r = new Route(plan.getFirst(), plan.getLast()); r.path = plan;
                        stepsGoal = plan.getLast(); steps = stepsFor(c, r, reroutes.containsKey(stepsGoal) ? 1 : 3);
                        if (steps != null) return Skills.Status.BUSY;
                    }
                    if (plan == null && block.endsWith("ancient_debris") && c.player.getBlockY() <= hi() + 8 && probes < 24) {
                        if (probe == null) { var to = probeGoal(c); if (to != null) { probes++; probed.add(to); probe = debrisRoute(c.player.blockPosition(), to); } }
                        if (probe != null) {
                            int res = probe.step(c, 5000); if (res == 0) return Skills.Status.BUSY;
                            var pr = probe; probe = null;
                            if (res > 0) {
                                strips++; searches = 0; stepsGoal = pr.goal; steps = stepsFor(c, pr, 3);
                                Log.d("GRAVEN", "hier is alles bekeken: met een omweg naar een nieuw stuk bij " + pr.goal.toShortString() + ", " + pr.path.size() + " stappen");
                            }
                            return Skills.Status.BUSY;
                        }
                    }
                }
                if (found.isEmpty() && !poor.isEmpty() && again++ < 1) { poor.clear(); return Skills.Status.BUSY; }
                // Niets nieuws meer, maar er liggen hier nog blokken die ik eerder oversloeg: nog een ronde, zolang er elke ronde iets
                // bijkomt (en hooguit één ronde zonder opbrengst). Pas daarna ergens anders heen.
                if (found.isEmpty() && !debris() && !tried.isEmpty() && rounds < 8 && got >= roundGot + (goal > 32 ? 16 : 1)) {
                    int n = 0; for (var q : tried) if (World.has(c.level, q) && is(World.id(c.level.getBlockState(q))) && !damp(c.level, q) && gone.stream().noneMatch(b -> b.distSqr(q) < 12 * 12)) n++;
                    if (n > 0) { rounds++; roundGot = got; stucks = 0; tried.clear(); Log.d("GRAVEN", "er liggen hier nog " + n + " " + block.replace("minecraft:", "") + ": nog een ronde (" + rounds + ")"); return Skills.Status.BUSY; }
                }
                if (found.isEmpty()) {
                    // Eén zoekbeurt per seconde (gezien: drie keer zoeken in 0,17 s direct na aankomst, toen de chunks er nog
                    // niet waren, en dan "geen moss_block").
                    long nowMs = System.currentTimeMillis();
                    if (nowMs - lastSearch < 1000) return Skills.Status.BUSY;
                    lastSearch = nowMs;
                    if (++searches > 3) return Skills.Status.fail("Geen vrijliggend " + block.replace("minecraft:", "") + " gevonden " + (area != null ? "in je MiniHUD-box" : "(niet bij je basis)") + ". " + got + " gehaald.");
                    return Skills.Status.BUSY;
                }
                searches = 0; tried.addAll(found);
                int x0 = Integer.MAX_VALUE, y0 = x0, z0 = x0, x1 = Integer.MIN_VALUE, y1 = x1, z1 = x1;
                for (var q : found) { x0 = Math.min(x0, q.getX()); y0 = Math.min(y0, q.getY()); z0 = Math.min(z0, q.getZ()); x1 = Math.max(x1, q.getX()); y1 = Math.max(y1, q.getY()); z1 = Math.max(z1, q.getZ()); }
                Log.d("GRAVEN", block + " bij " + found.getFirst().toShortString() + ": " + found.size() + " blokken");
                var all = new ArrayList<BlockPos>(way); all.addAll(found);
                for (var q : way) { x0 = Math.min(x0, q.getX()); y0 = Math.min(y0, q.getY()); z0 = Math.min(z0, q.getZ()); x1 = Math.max(x1, q.getX()); y1 = Math.max(y1, q.getY()); z1 = Math.max(z1, q.getZ()); }
                if (!way.isEmpty()) Log.d("GRAVEN", "ore zit in de muur: eerst een gangetje van " + way.size() + " blokken");
                seam = List.copyOf(found); seamGot = got;
                mine = new Skills.Mine(all, st -> is(World.id(st)), "Afgraven " + block.replace("minecraft:", ""), new AABB(x0 - 1, y0 - 1, z0 - 1, x1 + 2, y1 + 2, z1 + 2));
                mine.tunnel.addAll(way); if (!way.isEmpty() || debris()) mine.noFly = true;
                if (!debris()) mine.through = q -> { var st = c.level.getBlockState(q); float hard = st.getDestroySpeed(c.level, q);
                    return st.getFluidState().isEmpty() && hard >= 0 && hard <= 5 && c.level.getBlockEntity(q) == null && !World.id(st).matches(".*(gravel|sand|concrete_powder)$")
                        && ok(c, q) && !hotNear(c.level, q, 2) && !nearBase(q) && (area == null || inArea(q)) && !built(c.level, q); };
                if (debris()) mine.pickOnly = Skills.item(item);
                approach = null;
                if (!debris() && foot != null) { mine.noFly = true; if (c.player.blockPosition().distSqr(foot) > 2) approach = Skills.travel(c, foot, "vaste grond bij de ore"); }
                // Eerst de gang stap voor stap; de debris pas daarna (gezien: de debris-Mine liep al door steen heen).
                if (steps != null) { Skills.Mine.release(c, h); Skills.Walk.stop(c, h); return Skills.Status.BUSY; }
                var f = fires(c.level, found.size() > 16 ? found.subList(0, 16) : found, 5);
                // Ging het hier al twee keer niet uit, dan niet weer proberen: de ores naast het vuur vallen meteen af.
                if (!f.isEmpty()) { douseT = System.currentTimeMillis(); douse = douseFails >= 2 ? new Skills.Wait(1) : new Skills.Douse(f); Log.d("GRAVEN", f.size() + " vuur bij " + found.getFirst().toShortString() + ": eerst uitslaan"); }
            }
            if (douse != null) {
                var ds = douse.tick(c, h);
                if (ds.state() == Skills.State.BEZIG && System.currentTimeMillis() - douseT < 25_000) return ds; // langer is geen ader waard
                h.hold(c, Hands.Key.AANVAL, false); Skills.Walk.stop(c, h);
                douse = null; Skills.Mine.release(c, h);
                // Nog vuur vlak bij de ore (gezien: hetzelfde vuur bleef terugkomen en hij liep er toch in): deze plek laten.
                if (mine != null && !fires(c.level, mine.targets(), 3).isEmpty()) {
                    // Alleen de ores vlak bij het vuur laten; de rest van de ader gewoon halen (gezien: 16 quartz overgeslagen om één vuur).
                    douseFails++; var hot = fires(c.level, mine.targets(), 3); int all = mine.targets().size();
                    var near = mine.targets().stream().filter(q -> hot.stream().anyMatch(f -> f.distSqr(q) <= 2.5 * 2.5)).toList();
                    for (var q : near) fire(q, 0);
                    if (near.size() < all && mine.drop(near::contains) > 0) { Log.d("GRAVEN", "vuur ging niet uit: " + near.size() + " van de " + all + " ores daar laat ik zitten"); return Skills.Status.BUSY; }
                    var at = mine.targets().iterator().next();
                    fire(at, 10); Log.d("GRAVEN", "vuur bij " + at.toShortString() + " ging niet uit: deze plek sla ik over");
                    mine = null; return Skills.Status.BUSY;
                }
            }
            if (c.player.isOnFire() && burnt.stream().noneMatch(b -> b.distSqr(c.player.blockPosition()) < 4 * 4)) {
                fire(c.player.blockPosition(), 10); Log.d("GRAVEN", "in brand bij " + c.player.blockPosition().toShortString() + ": hier niet meer graven");
                Skills.Mine.release(c, h); mine = null; return Skills.Status.BUSY;
            }
            if (approach != null) {
                var as = approach.tick(c, h);
                if (as.state() == Skills.State.BEZIG) return Skills.Status.BUSY;
                approach = null;
                if (as.state() == Skills.State.MISLUKT && escape(c, h, as.info())) return Skills.Status.BUSY;
                if (as.state() == Skills.State.MISLUKT) { tried.addAll(mine.targets()); Log.d("GRAVEN", "kom niet bij vaste grond voor de ore (" + as.info() + "): die plek sla ik over"); mine = null; return Skills.Status.BUSY; }
            }
            // Opbrengst van het item zelf bijhouden (netherrack telt niet): te weinig, dan naar een ander stuk.
            if (!debris()) {
                if (got > rateGot || rateT == 0) { if (got - rateGot >= 4 || rateT == 0) { rateT = 1; rateGot = got; dry = 0; nothing = 0; } }
                // In het water terwijl dit blok niet onder water ligt: het gat is volgelopen. Niet daar blijven scheppen maar weg
                // (gezien 24-12: "Uit het water" en "Naar de kant" om en om op een afgegraven strandrand).
                if (!wet && c.player.isInWater()) { if (++wetT > 20 * 10) { wetT = 0; rateT = 20 * 60; gone.add(c.player.blockPosition().immutable()); Log.d("GRAVEN", "hier staat water: ik ga naar een droge plek"); } }
                if (++rateT > 20 * 60) {
                    rateT = 0; poor.add(c.player.blockPosition().immutable());
                    Log.d("VOORTGANG", "maar " + (got - rateGot) + "x " + item.replace("minecraft:", "") + " in 60 s: dit stuk (16 blokken) sla ik over");
                    rateGot = got; if (++dry >= 3) { Skills.Mine.release(c, h); Skills.Walk.stop(c, h); return Skills.Status.fail("Geen vrijliggend " + block.replace("minecraft:", "") + " dat hier wat oplevert. " + got + " gehaald."); }
                    tried.addAll(mine.targets()); Skills.Mine.release(c, h); Skills.Walk.stop(c, h); mine = null; return Skills.Status.BUSY;
                }
            }
            var s = mine.tick(c, h);
            if (s.state() == Skills.State.OPSLAG_NODIG) return (debris() || deep(item)) && makeRoom(c) ? Skills.Status.BUSY : s;
            if ((s.state() == Skills.State.MISLUKT || s.state() != Skills.State.BEZIG && mine.blocked) && escape(c, h, s.info())) return Skills.Status.BUSY;
            if (s.state() == Skills.State.MISLUKT) { tried.addAll(mine.targets()); Log.d("GRAVEN", "lukte niet (" + s.info() + "): die plek sla ik over"); }
            if (s.state() != Skills.State.BEZIG && mine.blocked && !debris()) { gone.add(mine.blockedAt); Log.d("GRAVEN", "geen pad naar deze blokken: dit stuk (12 blokken) laat ik voorgoed"); }
            if (s.state() != Skills.State.BEZIG) {
                // Wat werd het echt: gehakt, blijven staan, of iets anders geworden (dan was het nooit ore: nep-ore van de server).
                if (debris() && !seam.isEmpty()) {
                    int air = 0, left = 0; for (var q : seam) { var st = c.level.getBlockState(q); if (is(World.id(st))) left++; else if (st.isAir()) air++; }
                    Log.d("GRAVEN", "ader van " + seam.size() + ": " + air + " weg, " + left + " blijven staan, " + (seam.size() - air - left) + " waren geen ore; " + (got - seamGot) + "x " + item.replace("minecraft:", "") + " opgeraapt tot nu toe");
                }
                mine = null;
            }
            return Skills.Status.BUSY;
        }
        /** Een groepje aan elkaar vast liggende blokken waarvan er minstens één aan de lucht grenst. */
        private final List<BlockPos> poor = new ArrayList<>(); private int rateT, rateGot, dry, nothing, wetT, again; /** Volgelopen of onbereikbaar: niet nog eens. */ private final List<BlockPos> gone = new ArrayList<>();
        /** Zoveel blokken in één keer: van een groot stuk dirt of sand twee keer zoveel, dat scheelt zoeken en oprapen tussendoor. */
        static int patch(boolean ore, boolean wet) { return ore || wet ? 64 : 128; }
        /** Te dicht bij water voor een groot stuk: dat gat loopt vol. Een paar blokken mag wel. */
        private boolean damp(net.minecraft.world.level.Level l, BlockPos p) { return goal > 16 && floods(block) && Wide.damp(l, p); }
        private List<BlockPos> find(Minecraft c, int want) {
            wet = Skills.underwater(block) && Skills.diver(c);
            var lvl = c.level; var feet = c.player.blockPosition(); int r = 48;
            BlockPos best = null; double bd = Double.MAX_VALUE; List<BlockPos> bestWay = List.of(); foot = null;
            var mp = new BlockPos.MutableBlockPos();
            // Met een gebied (je MiniHUD-box): het hele gebied doorzoeken, niet alleen 48 blokken om mij heen (gezien: vanaf
            // base1 lag de box net buiten bereik, en dan "geen vrijliggend dirt in je box").
            int ay0 = area != null ? area.y1() - feet.getY() : -24, ay1 = area != null ? area.y2() - feet.getY() : 16;
            // Ancient debris zit in de nether tussen y 8 en 22 (meest rond 15): die hoogte doorzoeken, waar ik ook ben.
            if (block.equals("minecraft:glowstone") && area == null) ay1 = 56; // hangt aan het plafond
            if (debris() && area == null) { ay0 = lo() - feet.getY(); ay1 = hi() - feet.getY(); r = 64; }
            int ax0 = area != null ? area.x1() - feet.getX() : -r, ax1 = area != null ? area.x2() - feet.getX() : r;
            int az0 = area != null ? area.z1() - feet.getZ() : -r, az1 = area != null ? area.z2() - feet.getZ() : r;
            if ((long) (ax1 - ax0 + 1) * (ay1 - ay0 + 1) * (az1 - az0 + 1) > 2_000_000) { ax0 = -r; ax1 = r; ay0 = -24; ay1 = 16; az0 = -r; az1 = r; }
            for (int y = ay0; y <= ay1; y++) for (int z = az0; z <= az1; z++) for (int x = ax0; x <= ax1; x++) {
                mp.set(feet.getX() + x, feet.getY() + y, feet.getZ() + z);
                if (!World.has(lvl, mp) || tried.contains(mp) || !is(World.id(lvl.getBlockState(mp)))) continue;
                double d = x * x + z * z + y * y * 3;
                if (d >= bd || !gone.isEmpty() && gone.stream().anyMatch(b -> b.distSqr(mp) < 12 * 12) || !poor.isEmpty() && poor.stream().anyMatch(b -> b.distSqr(mp) < 16 * 16) || nearBase(mp) || area != null && !inArea(mp)) continue;
                boolean open = false;
                for (var dir : Direction.values()) { var n = mp.relative(dir); if (lvl.getBlockState(n).isAir() || wet && World.id(lvl.getBlockState(n)).equals("minecraft:water")) { open = true; break; } }
                // Ore in een muur (timon 23-12: "als quartz in een muur zit moet hij er naartoe hakken"): een kort gangetje mag.
                List<BlockPos> way = open ? List.of() : buried() ? tunnel(c, mp, debris() ? 8 : 3) : null;
                if (way == null) continue;
                d += way.size() * 40;
                // Liever een ader dan één los blok: per ontbrekende buur (tot 6) telt het als een stukje verder weg.
                if (buried()) { int nb = 0; for (var n : BlockPos.betweenClosed(mp.offset(-1, -1, -1), mp.offset(1, 1, 1))) if (is(World.id(lvl.getBlockState(n)))) nb++; d += Math.max(0, 7 - nb) * 40; }
                if (d >= bd) continue;
                if (!ok(c, mp) || built(lvl, mp) || hotNear(lvl, mp, 5) || avoid(mp)) continue; // niet naast vuur of lava (gezien: 10x in hetzelfde vuur bij quartz)
                if (damp(lvl, mp)) continue;
                // Vuur erbij: liever een ader zonder, uitslaan kost tijd.
                if (NETHER.contains(block) && !fires(lvl, List.of(mp), 3).isEmpty()) { d += 1600; if (d >= bd) continue; }
                // Een gangetje kan alleen vanaf vaste grond, en boven open lava hak ik niets zonder vaste grond onder mij.
                var entry = way.isEmpty() ? mp.immutable() : way.getFirst(); BlockPos ft = null;
                if (!way.isEmpty() || overLava(c, entry)) { ft = footing(c, entry); if (ft == null) continue; }
                foot = ft;
                bd = d; best = mp.immutable(); bestWay = way;
            }
            if (best == null) return List.of();
            way = bestWay;
            var out = new ArrayList<BlockPos>(); var seen = new HashSet<BlockPos>(); var q = new ArrayDeque<BlockPos>();
            q.add(best); seen.add(best);
            while (!q.isEmpty() && out.size() < Math.min(patch(buried(), wet), Math.max(4, want))) {
                var p = q.poll(); out.add(p);
                for (var dir : Direction.values()) {
                    var n = p.relative(dir);
                    if (seen.add(n) && !tried.contains(n) && is(World.id(lvl.getBlockState(n))) && !nearBase(n) && (area == null || inArea(n)) && ok(c, n) && !built(lvl, n) && !hotNear(lvl, n, 5) && !damp(lvl, n)) q.add(n);
                }
            }
            out.sort(Comparator.comparingInt((BlockPos b) -> -b.getY()).thenComparingDouble(b -> b.distSqr(feet)));
            return out;
        }
        /** Ancient debris: de dichtstbijzijnde (y 8-24, 64 blokken), met een gang van 2 hoog vanaf de lucht (tot 32 lang),
         * nergens binnen 2 blokken van lava. Eerder zocht hij alleen een rechte gang van 8: "geen vrijliggend debris". */
        private int goalGot(Minecraft c) { return start < 0 ? 0 : (have(c) - start) / Math.max(1, per(item)); }
        /** Volgorde om ores te halen: zo min mogelijk stappen per ore. Een ader telt samen, en andere ores binnen 10 blokken half mee
         * (24-12: drie gangen van 50 blokken voor 2 diamonds). Meer dan nodig is niets waard. */
        static List<int[]> rank(List<int[]> ores, int[] feet, int need) {
            var left = new HashMap<Long, int[]>(); for (var o : ores) left.put(cell(o[0], o[1], o[2]), o);
            var veins = new ArrayList<List<int[]>>();
            for (var o : ores) {
                if (left.remove(cell(o[0], o[1], o[2])) == null) continue;
                var vein = new ArrayList<int[]>(); vein.add(o);
                for (int i = 0; i < vein.size(); i++) { var p = vein.get(i); for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) { var n = left.remove(cell(p[0] + x, p[1] + y, p[2] + z)); if (n != null) vein.add(n); } }
                vein.sort(Comparator.comparingDouble(p -> steps(p, feet))); veins.add(vein);
            }
            var score = new IdentityHashMap<List<int[]>, Double>();
            for (var v : veins) {
                var a = v.getFirst(); int near = 0;
                for (var w : veins) if (w != v) { var b = w.getFirst(); if (Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]) <= 10) near += w.size(); }
                score.put(v, (steps(a, feet) + 6) / Math.min(need, v.size() + .5 * near));
            }
            veins.sort(Comparator.comparingDouble(score::get));
            var out = new ArrayList<int[]>(); for (var v : veins) out.addAll(v); return out;
        }
        private static long cell(int x, int y, int z) { return ((long) (x & 0x3ffffff) << 38) | ((long) (z & 0x3ffffff) << 12) | (y & 0xfff); }
        /** Stappen in een gang: rechtdoor, of één trede per stap. */
        private static double steps(int[] p, int[] f) { return Math.max(Math.abs(p[0] - f[0]) + Math.abs(p[2] - f[2]), Math.abs(p[1] - f[1])); }
        private List<BlockPos> debrisCandidates(Minecraft c) {
            var lvl = c.level; var feet = c.player.blockPosition();
            var cands = new ArrayList<BlockPos>(); int raw = 0; int[] why = new int[5];
            var mp = new BlockPos.MutableBlockPos();
            for (int y = Math.max(lo(), lvl.getMinY()); y <= hi(); y++) for (int z = -64; z <= 64; z++) for (int x = -64; x <= 64; x++) {
                mp.set(feet.getX() + x, y, feet.getZ() + z);
                if (!World.has(lvl, mp) || !is(World.id(lvl.getBlockState(mp)))) continue;
                raw++;
                if (tried.contains(mp)) { why[0]++; continue; }
                if (noRoute(mp, feet)) { why[1]++; continue; }
                if (block.endsWith("ancient_debris") ? base.stream().anyMatch(b -> b.distSqr(mp) < 32 * 32) || built(lvl, mp) : nearBase(mp)) { why[2]++; continue; } // diep onder je spullen mag, vlak erbij niet
                if (hotNear(lvl, mp, 3)) { why[3]++; continue; }
                if (burnt.stream().anyMatch(b -> b.distSqr(mp) < 5 * 5)) { why[4]++; continue; }
                cands.add(mp.immutable());
            }
            var order = rank(cands.stream().map(b -> new int[] { b.getX(), b.getY(), b.getZ() }).toList(), new int[] { feet.getX(), feet.getY(), feet.getZ() }, Math.max(1, goal - goalGot(c)));
            cands.clear(); for (var o : order) cands.add(new BlockPos(o[0], o[1], o[2]));
            if (raw == 0 || ++debrisLog % 5 == 1) Log.d("GRAVEN", block.replace("minecraft:", "") + " in de buurt: " + raw + " gezien, " + cands.size() + " veilig (al geprobeerd " + why[0] + ", geen route vanaf hier " + why[1] + ", bij je spullen " + why[2] + ", lava of magma " + why[3] + ", vuur " + why[4] + ")");
            aim = cands.isEmpty() ? null : cands.getFirst();
            return cands;
        }
        /** Volgende debris met een te lopen gang erheen, uitgerekend over meerdere tikken (A* vanaf mijn voeten). Leeg en
         * pending: nog aan het rekenen. Leeg en niet pending: niets (meer). */
        private List<BlockPos> findDebris(Minecraft c) {
            var lvl = c.level;
            pending = false;
            if (route == null && c.player.blockPosition().getY() > hi() + 16) { aim = null; return List.of(); } // eerst omlaag
            if (route == null) {
                var cands = debrisCandidates(c);
                if (cands.isEmpty()) return List.of();
                route = block.endsWith("ancient_debris") ? debrisRoute(c.player.blockPosition(), cands.getFirst()) : new Route(c.player.blockPosition(), cands.getFirst());
                Log.d("GRAVEN", "route zoeken naar debris bij " + cands.getFirst().toShortString() + " (" + cands.size() + " kandidaten)");
            }
            var r = route;
            int res = r.step(c, 5000);
            if (res == 0) { pending = true; return List.of(); }
            route = null;
            // Vanaf hier kan geen enkele gang beginnen: dan heeft de volgende ore proberen geen zin (24-12: 11 keer in 1,5 s). Eerst een stukje verder.
            if (res < 0 && r.expanded <= 2 && ++noStart >= 2) { noStart = 0; Log.d("GRAVEN", "vanaf " + r.start.toShortString() + " kan geen gang beginnen: eerst een stukje verder"); return List.of(); }
            if (res > 0) noStart = 0;
            if (res < 0) { if (r.expanded > 2 && !block.endsWith("ancient_debris")) tried.add(r.goal); if (r.expanded > (block.endsWith("ancient_debris") ? 2 : 2000)) NO_ROUTE.put(r.goal, r.start); /* pas echt onthouden na veel zoeken (gezien: naast gravel streepte hij alle 31 debris af) */ Log.d("GRAVEN", "geen veilige route naar " + r.goal.toShortString() + " (" + r.expanded + " stappen bekeken)"); pending = true; return List.of(); }
            way = List.of();
            Log.d("GRAVEN", "route naar debris bij " + r.goal.toShortString() + ": " + r.path.size() + " stappen, " + r.tunnel(c).size() + " blocks hakken");
            // Stap voor stap: de blocks van stap i hakken, dan precies op stap i gaan staan (gezien: bij één grote lijst sprong
            // hij door naar diepere blocks die hij niet kon zien).
            stepsGoal = r.goal; steps = stepsFor(c, r, reroutes.containsKey(stepsGoal) ? 1 : 3); // lukte het niet, dan per stap
            var out = new ArrayList<BlockPos>(); out.add(r.goal);
            // De rest van de ader, voor zover ik er vanaf hier bij kan; wat verder ligt komt als volgende aan de beurt.
            for (int i = 0; i < out.size() && out.size() < 8; i++) for (var dir : Direction.values()) { var q = out.get(i).relative(dir).immutable(); if (!out.contains(q) && q.distSqr(r.goal) <= 5 && is(World.id(lvl.getBlockState(q))) && !hotNear(lvl, q, 2)) out.add(q); }
            return out;
        }
        /** Debris waar geen veilige route heen was: ook bij een volgende graaftaak niet opnieuw uitrekenen. */
        static final Map<BlockPos, BlockPos> NO_ROUTE = new java.util.concurrent.ConcurrentHashMap<>();
        /** Van hieruit al geprobeerd? Ancient debris mag 20 blokken verderop opnieuw: vanaf de andere kant kan het vaak wel. */
        private boolean noRoute(BlockPos q, BlockPos feet) { var from = NO_ROUTE.get(q); return from != null && (!block.endsWith("ancient_debris") || from.distSqr(feet) < 20 * 20); }
        /** Recht op het doel af rekenen (weight 2,2) en verder mogen: met gewicht 1 waren de 40.000 stappen op voordat er een route was. */
        private static Route debrisRoute(BlockPos from, BlockPos to) { var r = new Route(from, to, 2.2); r.maxG = 170; r.maxExpanded = 60_000; return r; }
        static Skills.Task stepsFor(Minecraft c, Route r) { return stepsFor(c, r, 3); }
        /** Zoveel stappen tegelijk hakken en dan in één keer doorlopen: anders kost elk blok een keer draaien, stoppen en
         * weer draaien (gemeten: zo'n 2 s per stap). Alleen stappen in dezelfde richting, want daar zie ik alle blokken. */
        static Skills.Task stepsFor(Minecraft c, Route r, int max) { return stepsFor(c, r, max, false); }
        /** strict: eerst midden op het beginblok, en geen looppad betekent meteen opnieuw rekenen in plaats van een sprongetje vliegen
         * (gezien 25-12: 5 keer "geen pad" naar een blok 2 verder, toen gebotst en weer helemaal omhoog). */
        static Skills.Task stepsFor(Minecraft c, Route r, int max, boolean strict) {
            var seq = new ArrayList<Skills.Task>();
            if (strict && !r.path.isEmpty()) { var w = new Skills.Walk(r.path.getFirst(), .05, "het begin van de gang"); w.quick = true; seq.add(new Skills.Optional(w, "Gang")); }
            var pts = r.path.stream().map(q -> new int[] { q.getX(), q.getY(), q.getZ() }).toList();
            for (int i = 1; i < r.path.size(); ) {
                final int last = batchEnd(pts, i, max);
                var all = new java.util.LinkedHashSet<BlockPos>();
                for (int k = i; k <= last; k++) all.addAll(r.stepCells(c, k));
                final var cells = new ArrayList<BlockPos>(all); final var at = r.path.get(last); final int si = last;
                if (!cells.isEmpty()) seq.add(new Skills.Later("Gang stap " + si, () -> { var m = new Skills.Mine(cells, st -> false, "Gang hakken (stap " + si + ")", new AABB(at).inflate(4)); m.tunnel.addAll(cells); m.noFly = true; m.noPickup = true; m.hand = true; return m; }));
                seq.add(new Skills.Later("Gang stap " + si, () -> { var w = new Skills.Walk(at, .45, "Gang in (stap " + si + ")"); w.quick = strict; return w; }));
                i = last + 1;
            }
            return seq.isEmpty() ? null : new Skills.Seq(seq);
        }
        /** Laatste stap die samen met stap i kan: zelfde richting en zelfde hoogteverschil, hooguit max (op een trap 2). */
        static int batchEnd(List<int[]> path, int i, int max) {
            int dy = path.get(i)[1] - path.get(i - 1)[1], most = dy == 0 ? max : Math.min(max, 2), last = i;
            while (last + 1 < path.size() && last + 1 - i < most && same(path, i, last + 1)) last++;
            return last;
        }
        private static boolean same(List<int[]> p, int i, int j) {
            for (int k = 0; k < 3; k++) if (p.get(i)[k] - p.get(i - 1)[k] != p.get(j)[k] - p.get(j - 1)[k]) return false;
            return true;
        }
        /** Bij een mijnreis: zo ver blijf ik horizontaal van alles wat ik ken, ook tijdens het graven. */
        int away;
        private Skills.Task ground, approach; private int grounds; private BlockPos foot;
        /** Een plek met vaste grond van waar ik bij dit blok kan: vrij, veilig, niets van lava binnen 3 blokken. Null als die er niet is. */
        static BlockPos footing(Minecraft c, BlockPos at) {
            BlockPos best = null; double bd = 1e9;
            for (var q : BlockPos.betweenClosed(at.offset(-3, -4, -3), at.offset(3, 1, 3))) {
                double dy = at.getY() + .5 - (q.getY() + 1.62), d = Math.sqrt((q.getX() - at.getX()) * (q.getX() - at.getX()) + dy * dy + (q.getZ() - at.getZ()) * (q.getZ() - at.getZ()));
                if (d > 4 || d >= bd || !Skills.Unstuck.free(c, q) || Skills.landGrade(c, q) != 2) continue;
                bd = d; best = q.immutable();
            }
            return best;
        }
        /** Hangt dit blok boven open lava (geen vloer ertussen)? */
        static boolean overLava(Minecraft c, BlockPos at) {
            var l = c.level;
            for (var o : Direction.Plane.HORIZONTAL) for (int dy = 0; dy <= 40; dy++) {
                var b = at.relative(o).below(dy);
                if (World.lava(l.getBlockState(b))) return true;
                if (!l.getBlockState(b).getCollisionShape(l, b).isEmpty()) break;
            }
            return false;
        }
        private Toss toss; private long tossWait; private int noStart, seamGot; private List<BlockPos> seam = List.of();
        /** Puin dat weg mag tijdens het graven: ook gewone steen en dirt. */
        static boolean stone(net.minecraft.world.item.ItemStack s) { return Toss.rubble(s) || STONE.contains(World.id(net.minecraft.world.level.block.Block.byItem(s.getItem()).defaultBlockState())); }
        static final Set<String> STONE = Set.of("minecraft:cobblestone", "minecraft:cobbled_deepslate", "minecraft:stone", "minecraft:deepslate", "minecraft:dirt", "minecraft:granite", "minecraft:diorite", "minecraft:andesite", "minecraft:tuff");
        boolean pending; private Route route; private Skills.Task steps; private BlockPos stepsGoal; private final Map<BlockPos, Integer> reroutes = new HashMap<>();
        /** A* door steen: alleen te lopen stappen (rechtdoor of één trede op/af met ruimte voor je hoofd), vaste vloer,
         * elk blok minstens 2 van lava. Bestaande gang (lucht) is goedkoop. */
        static final class Route {
            final BlockPos start, goal; final PriorityQueue<double[]> open = new PriorityQueue<>(Comparator.comparingDouble(a -> a[0]));
            final Map<Long, Long> prev = new HashMap<>(); final Map<Long, Double> g = new HashMap<>(); final Map<Long, Boolean> dig = new HashMap<>();
            int expanded; List<BlockPos> path = List.of(); double maxG = 90; int maxExpanded = 40_000;
            /** Hakken kost per stap 2,2: met dat gewicht gaat het zoeken recht op het doel af. Met 1 bekeek hij eerst de hele oppervlakte
             * (gezien 25-12: 14 keer 400.000 stappen en dan "geen veilige gang"). */
            private final double weight;
            Route(BlockPos start, BlockPos goal) { this(start, goal, 1); }
            Route(BlockPos start, BlockPos goal, double weight) { this.start = start; this.goal = goal; this.weight = weight; g.put(start.asLong(), 0.0); open.add(new double[] { h(start), start.asLong() }); }
            double h(BlockPos p) { return weight * Math.max(Math.abs(p.getX() - goal.getX()) + Math.abs(p.getZ() - goal.getZ()) - 1, Math.abs(p.getY() - goal.getY())); }
            boolean pass(Minecraft c, BlockPos q) {
                return dig.computeIfAbsent(q.asLong(), k -> { var st = c.level.getBlockState(q); return st.isAir() ? !hotNear(c.level, q, 2) && !falling(c.level.getBlockState(q.above())) : diggable(c, q); });
            }
            /** Een vloer om op te lopen: geen rail, torch of cobweb (daar val ik doorheen) en geen fence of wall (anderhalf blok hoog; gezien
             * 25-12: vast op een paal in een mineshaft). */
            boolean floor(Minecraft c, BlockPos q) {
                var st = c.level.getBlockState(q.below()); if (st.isAir() || !st.getFluidState().isEmpty()) return false;
                var shape = st.getCollisionShape(c.level, q.below()); return !shape.isEmpty() && walkable(shape.max(Direction.Axis.Y));
            }
            static boolean walkable(double top) { return top >= .5 && top <= 1; }
            boolean done(BlockPos n) { return Math.abs(n.getX() - goal.getX()) + Math.abs(n.getZ() - goal.getZ()) == 1 && Math.abs(n.getY() - goal.getY()) <= 1; }
            /** 1: gevonden, 0: nog bezig, -1: geen route. */
            int step(Minecraft c, int budget) {
                for (int k = 0; k < budget; k++) {
                    var top = open.poll();
                    if (top == null || expanded > maxExpanded) return -1;
                    var cur = BlockPos.of((long) top[1]); double gc = g.getOrDefault(cur.asLong(), 1e9);
                    if (top[0] > gc + h(cur) + 1e-6) continue; // verouderd
                    expanded++;
                    if (done(cur) && !cur.equals(start) || done(cur)) {
                        var out = new ArrayList<BlockPos>(); for (Long at = cur.asLong(); at != null; at = prev.get(at)) out.add(BlockPos.of(at));
                        java.util.Collections.reverse(out); path = out; return 1;
                    }
                    if (gc > maxG) continue;
                    for (var hd : new Direction[] { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST }) for (int dy = -1; dy <= 1; dy++) {
                        var n = cur.relative(hd).above(dy);
                        if (!pass(c, n) || !pass(c, n.above()) || !floor(c, n)) continue;
                        if (dy > 0 && !pass(c, cur.above(2))) continue;
                        if (dy < 0 && !pass(c, n.above(2))) continue;
                        int solid = (c.level.getBlockState(n).isAir() ? 0 : 1) + (c.level.getBlockState(n.above()).isAir() ? 0 : 1);
                        double ng = gc + 1 + .6 * solid;
                        if (ng < g.getOrDefault(n.asLong(), 1e9)) { g.put(n.asLong(), ng); prev.put(n.asLong(), cur.asLong()); open.add(new double[] { ng + h(n), n.asLong() }); }
                    }
                }
                return 0;
            }
            List<BlockPos> stepCells(Minecraft c, int i) {
                var a = path.get(i - 1); var n = path.get(i);
                var cells = new ArrayList<BlockPos>();
                if (n.getY() > a.getY()) cells.add(a.above(2));
                if (n.getY() < a.getY()) cells.add(n.above(2));
                cells.add(n.above()); cells.add(n);
                cells.removeIf(q -> c.level.getBlockState(q).isAir());
                return cells;
            }
            /** De blokken om te hakken, op volgorde, per stap van boven naar beneden. */
            List<BlockPos> tunnel(Minecraft c) {
                var out = new ArrayList<BlockPos>();
                for (int i = 1; i < path.size(); i++) {
                    var a = path.get(i - 1); var n = path.get(i);
                    var cells = new ArrayList<BlockPos>();
                    if (n.getY() > a.getY()) cells.add(a.above(2));
                    if (n.getY() < a.getY()) cells.add(n.above(2));
                    cells.add(n.above()); cells.add(n);
                    for (var q : cells) if (!c.level.getBlockState(q).isAir() && !out.contains(q)) out.add(q.immutable());
                }
                return out;
            }
        }
        private int debrisLog;
        /** Kortste gang van 2 hoog door breekbaar steen van de lucht naar p (p zelf niet), of null. */
        /** Lucht die vanaf mijn voeten bereikbaar is (vliegend, 48 blocks om mij heen, hooguit 80.000 vakjes). */
        /** Lucht vlak bij mij (hooguit 6 stappen, nergens binnen 3 van lava of vuur): alleen daar mag een gang beginnen.
         * Gezien: een begin 20 blocks verderop aan de lavakant, en lopend erheen stapte hij de lava in. */
        static Set<Long> reachableAir(Minecraft c) {
            var lvl = c.level; var feet = c.player.blockPosition();
            var seen = new HashSet<Long>(); var dist = new HashMap<Long, Integer>(); var q = new ArrayDeque<BlockPos>();
            q.add(feet); seen.add(feet.asLong()); seen.add(feet.above().asLong()); dist.put(feet.asLong(), 0);
            while (!q.isEmpty() && seen.size() < 4000) {
                var cur = q.poll(); int d = dist.get(cur.asLong());
                if (d >= 6) continue;
                for (var dir : Direction.values()) {
                    var n = cur.relative(dir);
                    if (seen.contains(n.asLong())) continue;
                    var st = lvl.getBlockState(n);
                    if (!st.isAir() || hotNear(lvl, n, 3) || fireNear(lvl, n, 1)) continue;
                    seen.add(n.asLong()); dist.put(n.asLong(), d + 1); q.add(n);
                }
            }
            return seen;
        }
        BlockPos aim;
        static List<BlockPos> bfsTunnel(Minecraft c, BlockPos p, int max, Set<Long> reach) {
            var lvl = c.level;
            var prev = new HashMap<BlockPos, BlockPos>(); var dist = new HashMap<BlockPos, Integer>();
            var q = new ArrayDeque<BlockPos>(); q.add(p); dist.put(p, 0);
            BlockPos end = null;
            while (!q.isEmpty() && end == null && dist.size() < 3000) { // begrensd: eerder 17 s stilstand in het spel
                var cur = q.poll(); int d = dist.get(cur);
                // Alleen te lopen stappen: rechtdoor, of één schuin omhoog of omlaag (een trap), nooit een schacht.
                for (var hd : new Direction[] { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST }) for (int dyv = -1; dyv <= 1; dyv++) {
                    var n = cur.relative(hd).above(dyv);
                    if (dist.containsKey(n)) continue;
                    if (dyv != 0 && !diggable(c, (dyv > 0 ? n : cur).above(2))) continue; // ruimte voor je hoofd op de trap
                    var st = lvl.getBlockState(n);
                    if (st.isAir() && reach.contains(n.asLong()) && lvl.getBlockState(n.above()).isAir() && !World.lava(lvl.getBlockState(n.below()))) { if (cur != p) { prev.put(n, cur); end = n; } break; }
                    if (st.isAir() && !reach.contains(n.asLong())) { /* dichte holte: gewoon doorgraven */ }
                    if (d + 1 > max || !diggable(c, n) || !diggable(c, n.above())) continue;
                    dist.put(n, d + 1); prev.put(n, cur); q.add(n);
                }
            }
            if (end == null) return null;
            var path = new ArrayList<BlockPos>();
            for (var at = prev.get(end); at != null && !at.equals(p); at = prev.get(at)) path.add(at);
            var out = new ArrayList<BlockPos>();
            for (var at : path) { if (!lvl.getBlockState(at.above(2)).isAir() && diggable(c, at.above(2))) out.add(at.above(2)); if (!lvl.getBlockState(at.above()).isAir()) out.add(at.above()); if (!lvl.getBlockState(at).isAir()) out.add(at); }
            return out; // van de lucht naar de debris
        }
        /** Mag ik dit blok weghakken in een gang? Lucht mag ook (een gat in de gang). Geen lava of water binnen 2. */
        static boolean falling(net.minecraft.world.level.block.state.BlockState st) { return st.getBlock() instanceof net.minecraft.world.level.block.FallingBlock; }
        static boolean diggable(Minecraft c, BlockPos q) { return diggable(c, q, false, false); }
        static boolean diggable(Minecraft c, BlockPos q, boolean waterBelow, boolean waterBeside) {
            var lvl = c.level; var st = lvl.getBlockState(q);
            // Geen gravel of zand boven de gang: dat valt op je hoofd en je stikt (gezien in een debris-gang).
            if (falling(lvl.getBlockState(q.above()))) return false;
            if (!st.getFluidState().isEmpty()) return false;
            // Geen water ernaast: dan loopt de gang vol.
            for (var d : Direction.values()) if (!lvl.getFluidState(q.relative(d)).isEmpty() && !(d == Direction.DOWN && waterBelow) && !(d.getAxis().isHorizontal() && waterBeside)) return false;
            if (!st.isAir() && (st.getDestroySpeed(lvl, q) < 0 || st.getDestroySpeed(lvl, q) > 5 || World.id(st).matches(".*(gravel|sand|concrete_powder|magma_block)$"))) return false;
            return !hotNear(lvl, q, 2);
        }
        /** Een gang naar y 15 (trap omlaag) of op y 15 rechtdoor, 24 blokken, in de veiligste richting. Null: kan nergens. */
        private List<BlockPos> strip(Minecraft c) { return strip(c, c.player.blockPosition()); }
        private List<BlockPos> strip(Minecraft c, BlockPos feet) {
            var lvl = c.level;
            // Vliegend: begin op de grond onder mij.
            for (int k = 0; k < 24 && lvl.getBlockState(feet.below()).isAir(); k++) feet = feet.below();
            List<BlockPos> best = null; int bestFresh = 0;
            var dirs = new ArrayList<>(List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST));
            // Richting de dichtstbijzijnde veilige debris (die ik wel zie maar niet kan bereiken).
            if (aim != null) { int dx = aim.getX() - feet.getX(), dz = aim.getZ() - feet.getZ(); dirs.sort(Comparator.comparingInt(d -> -(d.getStepX() * dx + d.getStepZ() * dz))); }
            else if (lastStrip != null) { dirs.remove(lastStrip); dirs.addFirst(lastStrip); }
            for (var dir : dirs) {
                var out = new ArrayList<BlockPos>(); var at = feet; int steps = 0; out.add(feet.immutable());
                // Nog ver boven de laag: één lange trap, dat scheelt opnieuw zoeken.
                int len = feet.getY() > hi() + 16 ? 64 : 24;
                for (int k = 0; k < len; k++) {
                    BlockPos nx = null;
                    // Liefst een trede omlaag (tot y 15); kan dat niet, dan rechtdoor.
                    for (var opt : at.getY() > level() ? List.of(at.relative(dir).below(), at.relative(dir)) : List.of(at.relative(dir))) {
                        boolean ok = true;
                        for (int up = 0; up <= (opt.getY() < at.getY() ? 2 : 1); up++) if (!diggable(c, opt.above(up))) ok = false;
                        // Niet boven een gat (grot, lavameer) uitkomen.
                        if (lvl.getBlockState(opt.below()).isAir() || World.lava(lvl.getBlockState(opt.below()))) ok = false;
                        if (ok && !nearBase(opt) && !built(lvl, opt)) { nx = opt; break; }
                    }
                    if (nx == null) break;
                    out.add(nx.immutable());
                    at = nx; steps++;
                }
                if (block.endsWith("ancient_debris")) {
                    int nieuw = fresh(out, WALKED);
                    if (nieuw < 5 || reroutes.getOrDefault(out.getLast(), 0) > 2) continue;
                    if (best == null || nieuw > bestFresh) { best = out; bestFresh = nieuw; lastDir = dir; }
                    if (aim != null || dir == lastStrip && nieuw >= 16) break;
                    continue;
                }
                if (steps >= 2 && aim != null && best == null) { best = out; lastDir = dir; break; } // de eerste goede richting naar de debris
                if (steps >= 2 && (best == null || out.size() > best.size())) { best = out; lastDir = dir; if (dir == lastStrip && steps >= 20) break; }
            }
            if (best != null && best.size() > 1) { lastStrip = lastDir; return best; }
            return null;
        }
        private Direction lastStrip, lastDir;
        /** Een gang naar deze debris mislukte voor de n-de keer. Eerst nog eens proberen, pas na 3 keer overslaan (28-12: na één
         * mislukte stap vielen de debris en de rest van de ader meteen af, en van 81 stuks bleef er geen over). */
        private void again(int n) { if (n >= tries(block)) tried.add(stepsGoal); else if (block.endsWith("ancient_debris") && seam.contains(stepsGoal)) tried.removeAll(seam); }
        /** Zo vaak mag een gang naar hetzelfde stuk mislukken. Ancient debris 2 keer: er liggen er genoeg (28-12: drie keer dezelfde, de andere 6 niet geprobeerd). */
        static int tries(String block) { return block.endsWith("ancient_debris") ? 2 : 4; }
        /** Ligt er lava onder mij, voordat er vaste grond komt? */
        private static boolean lavaBelow(Minecraft c) {
            var q = c.player.blockPosition();
            for (int k = 0; k < 24; k++, q = q.below()) { var st = c.level.getBlockState(q); if (World.lava(st)) return true; if (!st.getCollisionShape(c.level, q).isEmpty()) return false; }
            return false;
        }
        /** Waar ik in deze sessie onder de grond al liep voor ancient debris: daar nog eens langs lopen laat niets nieuws zien
         * (28-12: drie kwartier heen en weer door dezelfde twee gangen). */
        static final List<BlockPos> WALKED = new ArrayList<>();
        private void walked(Minecraft c) {
            if (!block.endsWith("ancient_debris") || c.player.getBlockY() > hi() + 8) return;
            var me = c.player.blockPosition();
            for (int i = WALKED.size() - 1; i >= 0; i--) if (WALKED.get(i).distSqr(me) < 3 * 3) return;
            WALKED.add(me);
        }
        /** Hoeveel stappen van deze gang op een plek komen waar ik nog niet was (verder dan 6 blokken van waar ik al liep). */
        static int freshAt(List<int[]> way, List<int[]> walked) {
            int n = 0;
            for (var q : way) if (walked.stream().noneMatch(w -> (w[0] - q[0]) * (w[0] - q[0]) + (w[1] - q[1]) * (w[1] - q[1]) + (w[2] - q[2]) * (w[2] - q[2]) <= 6 * 6)) n++;
            return n;
        }
        private static int fresh(List<BlockPos> way, List<BlockPos> walked) { return freshAt(ints(way), ints(walked)); }
        private static List<int[]> ints(List<BlockPos> l) { return l.stream().map(q -> new int[] { q.getX(), q.getY(), q.getZ() }).toList(); }
        /** Loopt elke rechte gang dood of terug, dan met een berekende route om de lava heen naar een nieuw stuk. */
        private Route probe; private int probes; private final Set<BlockPos> probed = new HashSet<>();
        private BlockPos probeGoal(Minecraft c) {
            var me = c.player.blockPosition();
            for (int far : new int[] { 32, 48, 64 }) for (int k = 0; k < 12; k++) {
                var q = new BlockPos(me.getX() + (int) Math.round(far * Math.cos(k * Math.PI / 6)), level(), me.getZ() + (int) Math.round(far * Math.sin(k * Math.PI / 6)));
                if (!World.has(c.level, q) || probed.contains(q) || nearBase(q) || !diggable(c, q) || fresh(List.of(q), WALKED) == 0 || WALKED.stream().anyMatch(w -> w.distSqr(q) < 20 * 20)) continue;
                return q;
            }
            return null;
        }
        /** Waar mijn gang naar de debris begint als dat niet bij het portaal kon: daar kom ik straks ook weer boven. */
        static BlockPos entry;
        private Skills.Task move; private int moves; private final Set<BlockPos> badStarts = new HashSet<>();
        /** Een gang van zo weinig stappen is hoog boven de debris geen begin: liever een andere plek. */
        static final int SHORT_START = 8;
        /** Moet ik een andere beginplek zoeken? Alleen in de open lucht ver boven de laag, nooit vanuit een gang. */
        static boolean elsewhere(int y, int hi, int steps, int moves) { return y > hi + 8 && steps < SHORT_START && moves < 5; }
        /** Hoe lager en dichterbij, hoe beter: dichtbij scheelt vliegen, laag scheelt graven (en graven duurt langer). */
        static double startCost(double dist, int y) { return dist + 3 * Math.max(0, y - 15); }
        /** De beste plek in de geladen chunks waar een trap naar beneden kan beginnen. Gezien 28-12: bij het portaal kon het in geen
         * enkele richting, en toen ging hij na 8 s met lege handen terug. */
        private BlockPos begin(Minecraft c) {
            var lvl = c.level; var me = c.player.blockPosition(); var spots = new ArrayList<BlockPos>(); var mp = new BlockPos.MutableBlockPos();
            for (int dx = -132; dx <= 132; dx += 6) for (int dz = -132; dz <= 132; dz += 6) {
                if (!World.has(lvl, mp.set(me.getX() + dx, 64, me.getZ() + dz))) continue;
                for (int y = 100; y > hi(); y--) {
                    mp.set(me.getX() + dx, y, me.getZ() + dz);
                    if (!lvl.getBlockState(mp).isAir() || lvl.getBlockState(mp.below()).isAir() || !Terrain.standable(c, mp)) continue;
                    if (!nearBase(mp) && badStarts.stream().noneMatch(b -> b.distSqr(mp) < 12 * 12)) spots.add(mp.immutable());
                }
            }
            spots.sort(Comparator.comparingDouble(q -> startCost(Math.sqrt(q.distSqr(me)), q.getY())));
            int tested = 0;
            for (var q : spots) {
                if (tested++ >= 80) break;
                if (hotNear(lvl, q, 4) || built(lvl, q)) continue;
                var keep = lastStrip; var way = strip(c, q); lastStrip = keep;
                if (way != null && way.size() > 2 * SHORT_START) return q;
            }
            Log.d("GRAVEN", "nergens een beginplek voor een gang: " + spots.size() + " plekken gezien, " + Math.min(tested, 80) + " geprobeerd");
            return null;
        }
        /** Het gangetje voor de laatst gevonden ore (van de lucht naar de ore toe, de ore zelf niet). */
        List<BlockPos> way = List.of();
        /** Ores mogen in de muur zitten; dirt en dergelijke niet (daar is genoeg van aan de oppervlakte). */
        boolean buried() { return block.endsWith("_ore") || block.endsWith("ancient_debris"); }
        /** Diep in de grond: niet afwachten tot er iets vrij ligt, maar er een gang naartoe graven. */
        boolean debris() { return block.endsWith("ancient_debris") || DEEP.contains(block); }
        /** Tussen welke hoogtes ik zoek, en op welke hoogte de gang rechtdoor gaat. Diamonds: gang op y -52, net boven de
         * lava die onder y -54 ligt. */
        int lo() { return block.endsWith("diamond_ore") ? -63 : block.endsWith("lapis_ore") ? -40 : block.endsWith("coal_ore") ? 30 : 8; }
        int hi() { return block.endsWith("diamond_ore") ? -20 : block.endsWith("lapis_ore") ? 40 : block.endsWith("iron_ore") ? 56 : block.endsWith("coal_ore") ? 90 : block.endsWith("copper_ore") ? 80 : 24; }
        int level() { return block.endsWith("diamond_ore") ? -52 : block.endsWith("lapis_ore") ? 0 : block.endsWith("iron_ore") ? 16 : block.endsWith("coal_ore") || block.endsWith("copper_ore") ? 48 : 15; }
        /** Kortste rechte gang (max 3 blokken) van lucht naar p, door blokken die je gewoon kunt breken. Null: geen. */
        static List<BlockPos> tunnel(Minecraft c, BlockPos p, int max) {
            var lvl = c.level; List<BlockPos> best = null;
            for (var dir : Direction.values()) {
                if (dir == Direction.DOWN) continue; // niet van bovenaf naar beneden graven: dan val je erin
                var way = new ArrayList<BlockPos>(); var q = p;
                for (int i = 0; i <= max; i++) {
                    q = q.relative(dir);
                    var st = lvl.getBlockState(q);
                    if (st.isAir()) { if (best == null || way.size() < best.size()) best = way; break; }
                    if (!st.getFluidState().isEmpty() || st.getDestroySpeed(lvl, q) < 0 || st.getDestroySpeed(lvl, q) > 5 || !safe(c, q)
                        || World.id(st).matches(".*(gravel|sand|concrete_powder)$") || hotNear(lvl, q, 2)) break;
                    way.add(q.immutable());
                }
            }
            if (best == null) return null;
            var out = new ArrayList<>(best); java.util.Collections.reverse(out); return out;
        }
        private boolean inArea(BlockPos p) { return p.getX() >= area.x1() && p.getX() <= area.x2() && p.getY() >= area.y1() && p.getY() <= area.y2() && p.getZ() >= area.z1() && p.getZ() <= area.z2(); }
        private int spent0; private boolean upgrading; private int rooms; private long roomAt;
        /** Inventaris vol in een eigen gang: alles van puin weg. Onwaar als er niets weg kan of het steeds niets oplevert. */
        private boolean makeRoom(Minecraft c) {
            if (System.currentTimeMillis() - roomAt > 120_000) rooms = 0;
            if (Toss.stacks(c, Dig::waste) <= 1 || rooms >= 3 || System.currentTimeMillis() < tossWait) return false; // lukte het net niet, dan niet meteen weer
            rooms++; roomAt = System.currentTimeMillis(); toss = new Toss(14, Dig::waste); Log.d("GRAVEN", "inventaris vol in de gang: puin weggooien (" + rooms + ")"); return true;
        }
        /** Wat in een mijngang weg mag: steen, en ook aarde, gravel, flint en raw copper. */
        static boolean waste(net.minecraft.world.item.ItemStack s) { return stone(s) || wasteId(Workbench.id(s)); }
        static boolean wasteId(String id) { return id.matches("minecraft:(dirt|coarse_dirt|gravel|flint|raw_copper|cobblestone|cobbled_deepslate|deepslate|tuff|granite|diorite|andesite|calcite)"); }
        private boolean deepDiamond() { return item.equals("minecraft:diamond"); }
        private boolean nearBase(BlockPos p) {
            // 48 blokken van je basis, kisten en labels (was 20; gezien op Stonehaven: hij wilde dirt halen op 40 blokken).
            for (var b : base) if (b.distSqr(p) < 80 * 80 || Math.hypot(b.getX() - p.getX(), b.getZ() - p.getZ()) < away) return true;
            return false;
        }
        /** Staat er iets gebouwds vlakbij (planken, glas, steen­bewerkingen, rails, redstone, wol...)? Dan niet: dat is van jou. */
        private static final Map<String, Boolean> BUILT = new java.util.concurrent.ConcurrentHashMap<>();
        /** Blokken die op "_block" eindigen (of op "bed" lijken) maar gewoon in de wereld groeien. Gezien: moss_block telde als gebouwd,
         * dus moss halen gaf altijd "geen vrijliggend moss_block", en in een crimson forest mocht er niets weg. */
        private static final Set<String> NATURAL = Set.of("minecraft:moss_block", "minecraft:pale_moss_block", "minecraft:moss_carpet", "minecraft:pale_moss_carpet", "minecraft:nether_wart_block", "minecraft:warped_wart_block", "minecraft:grass_block",
            "minecraft:snow_block", "minecraft:dripstone_block", "minecraft:magma_block", "minecraft:bedrock", "minecraft:brown_mushroom_block", "minecraft:red_mushroom_block");
        static boolean builtId(String id) {
            return !NATURAL.contains(id) && id.matches(".*(planks|glass|brick|wool|concrete|terracotta|_slab|_stairs|_wall|fence|door|rail|redstone|hopper|piston|chest|barrel|furnace|torch|lantern|carpet|bed|sign|trapdoor|smooth_|polished_|chiseled_|cut_|shulker|crafting|observer|dispenser|dropper|lamp|campfire|ladder|scaffold|bars|chain|_block)$|.*(planks|glass|brick|wool|concrete|terracotta|slab|stairs|wall|fence|door|rail|redstone|hopper|piston|chest|barrel|furnace|torch|lantern|carpet|bed|sign|trapdoor|smooth_|polished_|chiseled_|cut_|shulker|crafting|observer|dispenser|dropper|lamp|campfire|ladder|scaffold|bars|chain).*");
        }
        static boolean builtAt(net.minecraft.world.level.Level lvl, BlockPos q) { return BUILT.computeIfAbsent(World.id(lvl.getBlockState(q)), Dig::builtId); }
        static boolean built(net.minecraft.world.level.Level lvl, BlockPos p) {
            for (var q : BlockPos.betweenClosed(p.offset(-2, -2, -2), p.offset(2, 2, 2))) {
                String id = World.id(lvl.getBlockState(q));
                if (BUILT.computeIfAbsent(id, Dig::builtId)) return true;
            }
            return false;
        }
        /** Clay met een helm met Respiration op: water ernaast mag dan (lava nooit). */
        private boolean wet;
        private boolean ok(Minecraft c, BlockPos p) {
            if (!wet) return safe(c, p);
            for (var dir : Direction.values()) if (World.lava(c.level.getBlockState(p.relative(dir)))) return false;
            return true;
        }
        /** Geen lava of water ernaast. */
        private static boolean safe(Minecraft c, BlockPos p) {
            for (var dir : Direction.values()) { var s = c.level.getBlockState(p.relative(dir)); if (World.lava(s) || !s.getFluidState().isEmpty()) return false; }
            return true;
        }
    }
}
