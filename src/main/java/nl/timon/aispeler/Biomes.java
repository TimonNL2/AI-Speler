package nl.timon.aispeler;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.levelgen.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Waar een materiaal groeit of ligt als ik het hier niet zie: het dichtstbijzijnde stuk van de juiste biome, uitgerekend met
 * de worldgen van Minecraft zelf en de seed die de speler noemde ("seed 123", net als op Chunkbase). Rekent op de achtergrond;
 * zonder seed doet deze klasse niets. */
final class Biomes {
    /** Waar een blok zit. under = in een grot onder de grond. */
    record Where(List<String> biomes, boolean under) {}
    record Spot(int x, int y, int z, String biome) {}
    private static Where at(String... b) { return new Where(List.of(b), false); }
    private static final Map<String, Where> WHERE = Map.ofEntries(
        Map.entry("ice", at("frozen_river", "frozen_ocean", "deep_frozen_ocean", "ice_spikes")), Map.entry("packed_ice", at("frozen_peaks", "ice_spikes")),
        Map.entry("powder_snow", at("grove", "snowy_slopes")), Map.entry("moss_block", new Where(List.of("lush_caves"), true)),
        Map.entry("dripstone_block", new Where(List.of("dripstone_caves"), true)), Map.entry("clay", at("river", "swamp", "mangrove_swamp")),
        Map.entry("sand", at("desert")), Map.entry("red_sand", at("badlands", "eroded_badlands")), Map.entry("terracotta", at("badlands", "eroded_badlands", "wooded_badlands")),
        Map.entry("mud", at("mangrove_swamp")), Map.entry("bamboo", at("bamboo_jungle", "jungle")),
        Map.entry("oak_log", at("forest", "flower_forest")), Map.entry("birch_log", at("birch_forest", "old_growth_birch_forest")), Map.entry("spruce_log", at("taiga", "old_growth_spruce_taiga", "old_growth_pine_taiga", "snowy_taiga")),
        Map.entry("jungle_log", at("jungle", "bamboo_jungle", "sparse_jungle")), Map.entry("acacia_log", at("savanna", "savanna_plateau")), Map.entry("dark_oak_log", at("dark_forest")),
        Map.entry("cherry_log", at("cherry_grove")), Map.entry("mangrove_log", at("mangrove_swamp")), Map.entry("pale_oak_log", at("pale_garden")), Map.entry("poplar_log", at("dappled_forest")),
        Map.entry("short_grass", at("plains", "sunflower_plains", "savanna", "meadow", "forest")),
        Map.entry("warped_stem", at("warped_forest")), Map.entry("crimson_stem", at("crimson_forest")), Map.entry("soul_sand", at("soul_sand_valley")), Map.entry("soul_soil", at("soul_sand_valley")),
        Map.entry("basalt", at("basalt_deltas", "soul_sand_valley")), Map.entry("blackstone", at("basalt_deltas")),
        Map.entry("sugar_cane", at("river", "swamp", "beach", "desert")), Map.entry("cactus", at("desert", "badlands")),
        Map.entry("pumpkin", at("plains", "sunflower_plains", "savanna", "taiga", "meadow")), Map.entry("kelp", at("ocean", "lukewarm_ocean", "cold_ocean", "deep_ocean")),
        Map.entry("sea_pickle", at("warm_ocean")), Map.entry("snow_block", at("snowy_slopes", "grove", "frozen_peaks", "jagged_peaks")),
        // timon 26-12 (geen farms): wilde melons en vines in de jungle, vines ook in swamps, hay bales in villages (vooral plains).
        Map.entry("melon", at("jungle", "sparse_jungle", "bamboo_jungle")), Map.entry("vine", at("jungle", "sparse_jungle", "bamboo_jungle", "swamp")),
        Map.entry("hay_block", at("plains", "sunflower_plains", "savanna", "desert", "taiga", "snowy_plains", "meadow")));
    static final int RADIUS = 3000, STEP = 32;

    private static volatile CompletableFuture<BiomeResolver[]> gen; private static long seed;
    static boolean knows(String block) { return WHERE.containsKey(block.replace("minecraft:", "")); }
    static boolean ready() { return gen != null; }
    static boolean under(String block) { var w = WHERE.get(block.replace("minecraft:", "")); return w != null && w.under(); }

    /** Alvast klaarzetten zodra ik weet in welke wereld ik ben (de registers laden kost een paar seconden). Null = geen seed. */
    static synchronized void use(Long s) {
        if (s == null) { gen = null; return; }
        if (gen != null && seed == s) return;
        seed = s;
        gen = CompletableFuture.supplyAsync(() -> {
            long t = System.nanoTime();
            var l = net.minecraft.data.registries.VanillaRegistries.createWorldLookup(); var out = new BiomeResolver[2];
            for (int k = 0; k < 2; k++) {
                var set = l.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(k == 1 ? NoiseGeneratorSettings.NETHER : NoiseGeneratorSettings.OVERWORLD).value();
                var src = MultiNoiseBiomeSource.createFromPreset(l.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(k == 1 ? MultiNoiseBiomeSourceParameterLists.NETHER : MultiNoiseBiomeSourceParameterLists.OVERWORLD));
                out[k] = src.createCachingResolver(RandomState.create(l.lookupOrThrow(Registries.NOISE), s, set));
            }
            Log.d("BIOME", "worldgen klaar in " + (System.nanoTime() - t) / 1_000_000 + " ms");
            return out;
        }, r -> Thread.ofVirtual().name("AI-speler biomes").start(r));
        gen.exceptionally(e -> { Log.d("BIOME", "worldgen lukte niet: " + e); return null; });
    }
    /** Welke biome hier volgens de seed is, om te controleren of de seed klopt. */
    static CompletableFuture<String> biomeAt(boolean nether, int x, int y, int z) {
        var g = gen; if (g == null) return CompletableFuture.completedFuture("");
        return g.thenApplyAsync(r -> { synchronized (Biomes.class) { return id(r[nether ? 1 : 0], x, y, z); } });
    }
    private static String id(BiomeResolver r, int x, int y, int z) { return r.getNoiseBiome(x >> 2, y >> 2, z >> 2).unwrapKey().map(k -> k.identifier().getPath()).orElse(""); }

    /** De dichtstbijzijnde plek voor dit blok, of null. skip: plekken {x, z} waar ik al was of die bij een basis liggen (256 blokken eromheen). */
    static CompletableFuture<Spot> find(String block, boolean nether, int px, int pz, List<int[]> skip) {
        var g = gen; var w = WHERE.get(block.replace("minecraft:", ""));
        if (g == null || w == null) return CompletableFuture.completedFuture(null);
        return g.thenApplyAsync(r -> {
            synchronized (Biomes.class) {
                var res = r[nether ? 1 : 0]; long t = System.nanoTime();
                // Hay bales staan in villages, niet in een biome (26-12: hij vloog naar savannas zonder village): de village-plekken
                // uit de seed (random spread: spacing 34, separation 8, salt 10387312), in een biome waar villages kunnen staan.
                var s = block.replace("minecraft:", "").equals("hay_block") && !nether ? village((x, y, z) -> id(res, x, y, z), seed, px, pz, skip)
                      : search((x, y, z) -> id(res, x, y, z), w, px, pz, skip);
                Log.d("BIOME", block + ": " + (s == null ? "niets binnen " + RADIUS + " blokken" : s.biome() + " op " + (int) Math.hypot(s.x() - px, s.z() - pz) + " blokken") + " (" + (System.nanoTime() - t) / 1_000_000 + " ms)");
                return s;
            }
        });
    }
    interface Gen { String at(int x, int y, int z); }
    private static final Set<String> VILLAGE = Set.of("plains", "meadow", "desert", "savanna", "snowy_plains", "taiga");
    static Spot village(Gen g, long worldSeed, int px, int pz, List<int[]> skip) {
        Spot best = null; double bd = Double.MAX_VALUE; int rx0 = Math.floorDiv(px >> 4, 34), rz0 = Math.floorDiv(pz >> 4, 34);
        for (int r = 0; r <= 6; r++) for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) {
            if (Math.max(Math.abs(i), Math.abs(j)) != r) continue;
            int rx = rx0 + i, rz = rz0 + j;
            var rnd = new java.util.Random(rx * 341873128712L + rz * 132897987541L + worldSeed + 10387312L);
            int cx = rx * 34 + rnd.nextInt(26), cz = rz * 34 + rnd.nextInt(26), x = cx * 16 + 8, z = cz * 16 + 8;
            double d = Math.hypot(x - px, z - pz);
            if (d >= bd || skip.stream().anyMatch(q -> Math.hypot(q[0] - x, q[1] - z) < (q.length > 2 ? q[2] : 256))) continue;
            String b = g.at(x, 64, z);
            if (VILLAGE.contains(b)) { bd = d; best = new Spot(x, 70, z, b + " (village)"); }
        }
        return best;
    }
    /** In vierkante ringen naar buiten. Een stuk met dezelfde biome eromheen telt als dichterbij, zodat ik niet op een randje uitkom. */
    static Spot search(Gen g, Where w, int px, int pz, List<int[]> skip) {
        Spot best = null; double bs = Double.MAX_VALUE;
        for (int ring = 0; ring * STEP <= RADIUS; ring++) {
            if (ring * STEP - 200 > bs) break;
            for (int i = -ring; i <= ring; i++) for (int j = -ring; j <= ring; j += Math.abs(i) == ring || ring == 0 ? 1 : 2 * ring) {
                int x = px + i * STEP, z = pz + j * STEP; double d = Math.hypot(i, j) * STEP;
                if (d - 200 >= bs || skip.stream().anyMatch(q -> Math.hypot(q[0] - x, q[1] - z) < (q.length > 2 ? q[2] : 256))) continue;
                for (int y : w.under() ? new int[] { 40, 20, 0, -20, -40 } : new int[] { 64 }) {
                    String b = g.at(x, y, z);
                    if (!w.biomes().contains(b)) continue;
                    // Niet onder water beginnen te graven: dan loopt de gang vol.
                    if (w.under() && g.at(x, 100, z).matches(".*(ocean|river|swamp|beach).*")) break;
                    int n = 0; for (int[] o : new int[][] { { STEP, 0 }, { -STEP, 0 }, { 0, STEP }, { 0, -STEP } }) if (g.at(x + o[0], y, z + o[1]).equals(b)) n++;
                    double score = d - n * 50;
                    if (score < bs) { bs = score; best = new Spot(x, y, z, b); }
                    break;
                }
            }
        }
        return best;
    }
}
