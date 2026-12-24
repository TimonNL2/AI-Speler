package nl.timon.aispeler;

import java.util.*;

/** Verbanden tussen kisten, zelf afgeleid uit wat jij doet: stop je iets in kist A en haal je even later de bewerkte
 * versie uit kist B in de buurt (ruw ijzer erin, ijzer eruit), dan is A de invoer en B de uitvoer van een machine,
 * zoals je auto smelter. Hoe vaker gezien, hoe zekerder. De AI kan de machine daarna zelf gebruiken. */
final class Machines {
    private Machines() {}

    /** Een machine: invoerkist, uitvoerkist, soort ("smelter", "hoogoven", "roker", "machine") en wat erin → eruit. */
    record Link(String dim, int ix, int iy, int iz, int ox, int oy, int oz, String soort, Map<String, String> recepten, int gezien, long laatst) {
        String text() {
            return soort + ": invoer " + ix + " " + iy + " " + iz + ", uitvoer " + ox + " " + oy + " " + oz + " ("
                + String.join(", ", recepten.entrySet().stream().map(e -> e.getKey().replace("minecraft:", "") + " → " + e.getValue().replace("minecraft:", "")).toList())
                + (gezien > 1 ? ", " + gezien + "x gezien" : ", 1x gezien") + ")";
        }
    }
    /** Iets wat je in een kist stopte. */
    record Deposit(String dim, int x, int y, int z, String item, long time) {}

    private static final Map<String, String> FIXED = Map.ofEntries(
        Map.entry("cobblestone", "stone"), Map.entry("stone", "smooth_stone"), Map.entry("sand", "glass"), Map.entry("red_sand", "glass"),
        Map.entry("clay_ball", "brick"), Map.entry("netherrack", "nether_brick"), Map.entry("cactus", "green_dye"), Map.entry("kelp", "dried_kelp"),
        Map.entry("wet_sponge", "sponge"), Map.entry("ancient_debris", "netherite_scrap"), Map.entry("sea_pickle", "lime_dye"),
        Map.entry("chorus_fruit", "popped_chorus_fruit"), Map.entry("potato", "baked_potato"), Map.entry("cobbled_deepslate", "deepslate"),
        Map.entry("quartz_block", "smooth_quartz"), Map.entry("sandstone", "smooth_sandstone"), Map.entry("basalt", "smooth_basalt"),
        Map.entry("clay", "terracotta"), Map.entry("stone_bricks", "cracked_stone_bricks"));
    private static final Set<String> COMMON = Set.of("block", "stone", "minecraft", "deepslate", "nether", "smooth", "cooked", "ingot", "nugget", "raw", "ore");

    /** Hoort Y bij X als bewerkte versie? (ruw → staaf, erts → mineraal, rauw → gebakken, vaste recepten, gedeeld woord) */
    static boolean related(String x, String y) {
        x = x.replace("minecraft:", ""); y = y.replace("minecraft:", "");
        if (x.equals(y)) return false;
        if (y.equals(FIXED.get(x))) return true;
        if (y.equals("charcoal") && (x.endsWith("_log") || x.endsWith("_wood") || x.endsWith("_stem"))) return true;
        if (y.startsWith("cooked_") && y.substring(7).equals(x)) return true;
        if (x.startsWith("raw_") && y.startsWith(x.substring(4).replace("_block", ""))) return true;
        if (x.endsWith("_ore")) {
            String m = x.replace("deepslate_", "").replace("nether_", "").replace("_ore", "");
            if (y.startsWith(m) || y.equals(m)) return true;
        }
        for (String a : x.split("_")) if (a.length() >= 4 && !COMMON.contains(a)) for (String b : y.split("_")) if (a.equals(b)) return true;
        return false;
    }
    /** Kan dit in een oven? Ruwe ertsen, zand, steen, eten, hout, klei… Geen shulkers, kisten of gereedschap zonder metaal.
     * Zo wordt "shulker in de ene kist, shells uit de andere" naast een oven geen smelter (gezien op Timons server). */
    static boolean smeltInput(String item) {
        String x = item.replace("minecraft:", "");
        if (x.contains("shulker") || x.endsWith("chest") || x.endsWith("barrel") || x.endsWith("_box")) return false;
        if (x.startsWith("raw_") || x.endsWith("_ore") || x.equals("ancient_debris")) return true;
        if (x.endsWith("sand") || x.endsWith("cobblestone") || x.equals("stone") || x.endsWith("cobbled_deepslate") || x.equals("netherrack") || x.equals("clay") || x.equals("clay_ball")
            || x.endsWith("_log") || x.endsWith("_wood") || x.endsWith("_stem") || x.endsWith("_hyphae") || x.equals("cactus") || x.equals("kelp") || x.equals("sea_pickle")
            || x.equals("wet_sponge") || x.equals("chorus_fruit") || x.endsWith("terracotta") || x.endsWith("sandstone") || x.endsWith("stone_bricks") || x.equals("basalt")
            || x.endsWith("quartz_block") || x.equals("potato") || x.equals("beef") || x.equals("porkchop") || x.equals("chicken") || x.equals("mutton") || x.equals("rabbit")
            || x.equals("cod") || x.equals("salmon") || x.endsWith("deepslate_bricks") || x.endsWith("deepslate_tiles") || x.endsWith("nether_bricks") || x.equals("polished_blackstone_bricks")) return true;
        return (x.startsWith("iron_") || x.startsWith("golden_") || x.startsWith("chainmail_")) && (x.endsWith("_sword") || x.endsWith("_pickaxe") || x.endsWith("_axe") || x.endsWith("_shovel") || x.endsWith("_hoe")
            || x.endsWith("_helmet") || x.endsWith("_chestplate") || x.endsWith("_leggings") || x.endsWith("_boots"));
    }
    /** Soort machine aan de hand van de blokken in de buurt. */
    static String kind(Collection<String> nearbyBlocks) {
        if (nearbyBlocks.stream().anyMatch(b -> b.endsWith("blast_furnace"))) return "hoogoven";
        if (nearbyBlocks.stream().anyMatch(b -> b.endsWith("smoker"))) return "roker";
        if (nearbyBlocks.stream().anyMatch(b -> b.endsWith(":furnace"))) return "smelter";
        return "machine";
    }
    /** Je haalde Y uit kist (dim,x,y,z): klopt dat met iets wat je kort ervoor (30 min) in een kist in de buurt (16 blokken) stopte? */
    static Link match(List<Deposit> recent, String dim, int x, int y, int z, String taken, long now, Collection<String> nearbyBlocks) {
        Deposit best = null;
        for (var d : recent) {
            if (!d.dim().equals(dim) || now - d.time() > 30 * 60_000L || d.x() == x && d.y() == y && d.z() == z) continue;
            if (Math.abs(d.x() - x) > 16 || Math.abs(d.y() - y) > 16 || Math.abs(d.z() - z) > 16) continue;
            boolean furnace = !kind(nearbyBlocks).equals("machine") && smeltInput(d.item());
            if (!related(d.item(), taken) && !furnace) continue;
            if (!related(d.item(), taken) && d.item().equals(taken)) continue;
            if (best == null || d.time() > best.time()) best = d;
        }
        if (best == null) return null;
        return new Link(dim, best.x(), best.y(), best.z(), x, y, z, kind(nearbyBlocks), new TreeMap<>(Map.of(best.item(), taken)), 1, now);
    }
    /** Nieuw verband toevoegen of een bestaand versterken. */
    static void merge(List<Link> links, Link n) {
        for (int i = 0; i < links.size(); i++) {
            var o = links.get(i);
            if (o.dim().equals(n.dim()) && o.ix() == n.ix() && o.iy() == n.iy() && o.iz() == n.iz() && o.ox() == n.ox() && o.oy() == n.oy() && o.oz() == n.oz()) {
                var r = new TreeMap<>(o.recepten()); r.putAll(n.recepten());
                links.set(i, new Link(o.dim(), o.ix(), o.iy(), o.iz(), o.ox(), o.oy(), o.oz(), n.soort().equals("machine") ? o.soort() : n.soort(), r, o.gezien() + 1, n.laatst()));
                return;
            }
        }
        links.add(n);
        while (links.size() > 64) links.removeFirst();
    }
    /** Machine voor dit item: eerst een die dit recept kent, dan een smelter als het waarschijnlijk smelt. */
    static Link forItem(List<Link> links, String dim, String item) {
        String id = item.contains(":") ? item : "minecraft:" + item;
        Link best = null;
        for (var l : links) if (l.dim().equals(dim) && l.recepten().containsKey(id) && (best == null || l.gezien() > best.gezien())) best = l;
        if (best != null) return best;
        for (var l : links) if (l.dim().equals(dim) && !l.soort().equals("machine") && l.recepten().keySet().stream().anyMatch(Machines::smeltInput) && (best == null || l.gezien() > best.gezien())) best = l;
        return best;
    }
}
