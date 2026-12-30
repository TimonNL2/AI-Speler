package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Kaart op de achtergrond (timon 23-12: "iets waarin elk blokje in de wereld in kaart gebracht kan worden"): per stuk van
 * 16x16x16 blokken onthoudt hij wat dicht is en wat gevaarlijk (lava, vuur, magma). Zo kan hij een vliegroute vooraf
 * plannen, ook door stukken die nu niet geladen zijn. Wordt bewaard naast het geheugen, per server en per dimensie. */
public final class WorldMap {
    private WorldMap() {}

    /** Eén stuk van 16x16x16: drie bitsets van 4096 bits (dicht, gevaarlijk, water). Wordt nooit aangepast, alleen vervangen (veilig voor de planner-thread). */
    record Section(long[] solid, long[] danger, long[] water) {
        static final Section AIR = new Section(new long[64], new long[64], new long[64]);
        Section(long[] solid, long[] danger) { this(solid, danger, new long[64]); }
        boolean water(int i) { return (water[i >> 6] >>> (i & 63) & 1) != 0; }
        boolean solid(int i) { return (solid[i >> 6] >>> (i & 63) & 1) != 0; }
        boolean danger(int i) { return (danger[i >> 6] >>> (i & 63) & 1) != 0; }
    }
    private static final Map<String, Map<Long, Section>> MAPS = new ConcurrentHashMap<>();
    private static final Map<Long, Long> scanned = new HashMap<>();
    private static Path dir; private static String server = ""; private static long lastSave; private static volatile boolean dirty;
    private static final IdentityHashMap<BlockState, Byte> KIND = new IdentityHashMap<>();

    static long key(int cx, int sy, int cz) { return ((long) (cx & 0x3FFFFF) << 42) | ((long) (cz & 0x3FFFFF) << 20) | (sy & 0xFFFFF); }
    static Map<Long, Section> map(String dim) { return MAPS.computeIfAbsent(dim, d -> new ConcurrentHashMap<>()); }

    /** null = onbekend, anders of het blok dicht is. */
    static Boolean solid(String dim, int x, int y, int z) {
        var s = map(dim).get(key(x >> 4, y >> 4, z >> 4));
        return s == null ? null : s.solid(((y & 15) << 8) | ((z & 15) << 4) | (x & 15));
    }
    static boolean danger(String dim, int x, int y, int z) {
        var s = map(dim).get(key(x >> 4, y >> 4, z >> 4));
        return s != null && s.danger(((y & 15) << 8) | ((z & 15) << 4) | (x & 15));
    }
    static boolean water(String dim, int x, int y, int z) {
        var s = map(dim).get(key(x >> 4, y >> 4, z >> 4));
        return s != null && s.water(((y & 15) << 8) | ((z & 15) << 4) | (x & 15));
    }
    static int sections(String dim) { return map(dim).size(); }

    /** Bits: 1 = dicht, 2 = gevaarlijk, 4 = water, 8 = anderhalf blok hoog (fence, wall): het vak erboven is dan ook dicht. */
    private static byte kind(BlockState st) { // alleen op de client-thread
        {
            Byte k = KIND.get(st);
            if (k != null) return k;
            boolean solid = !st.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
            String id = World.id(st);
            // Een portaal is voor een route een muur (gezien 24-12: per ongeluk erdoor bij het wegleggen). Er bewust in gaat met Walk.
            if (id.endsWith("nether_portal") || id.endsWith("end_portal")) solid = true;
            boolean danger = st.getFluidState().is(net.minecraft.tags.FluidTags.LAVA) || id.endsWith(":fire") || id.endsWith("soul_fire")
                || id.endsWith("magma_block") || id.endsWith("cactus") || id.endsWith("powder_snow") || id.endsWith("sweet_berry_bush") || id.endsWith("wither_rose");
            byte b = (byte) ((solid ? 1 : 0) | (danger ? 2 : 0) | (st.getFluidState().is(net.minecraft.tags.FluidTags.WATER) ? 4 : 0)
                | (solid && !st.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty() && World.tall(st.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).max(net.minecraft.core.Direction.Axis.Y)) ? 8 : 0));
            KIND.put(st, b);
            return b;
        }
    }

    /** Eén blok veranderde (de server stuurt dat meteen, ook elke stap van stromende lava en water): direct op de kaart. */
    public static void changed(net.minecraft.world.level.Level l, BlockPos p, BlockState old, BlockState now) {
        String dim = l.dimension().identifier().toString(); int x = p.getX(), y = p.getY(), z = p.getZ();
        set(dim, x, y, z, cell(l, p, now));
        if (((kind(old) | kind(now)) & 8) != 0) set(dim, x, y + 1, z, cell(l, p.above(), l.getBlockState(p.above())));
    }
    private static int cell(net.minecraft.world.level.Level l, BlockPos p, BlockState st) { return kind(st) | ((kind(l.getBlockState(p.below())) & 8) != 0 ? 1 : 0); }
    /** Vastgelopen: alles vlak om mij heen blok voor blok vergelijken met het spel en rechtzetten. Geeft hoeveel er niet klopte. */
    static int natrekken(Minecraft c, int r) {
        var l = c.level; var me = c.player.blockPosition(); String dim = l.dimension().identifier().toString(); int fout = 0;
        for (var q : BlockPos.betweenClosed(me.offset(-r, -r, -r), me.offset(r, r, r))) {
            if (!World.has(l, q) || l.isOutsideBuildHeight(q)) continue;
            int k = cell(l, q, l.getBlockState(q)), x = q.getX(), y = q.getY(), z = q.getZ(); var so = solid(dim, x, y, z);
            if (so == null || so == ((k & 1) != 0) && danger(dim, x, y, z) == ((k & 2) != 0)) continue;
            fout++; set(dim, x, y, z, k);
        }
        return fout;
    }
    /** Bits zoals bij kind. Een stuk dat nog niet op de kaart staat blijft onbekend: dat komt bij het scannen. */
    static void set(String dim, int x, int y, int z, int kind) {
        var m = map(dim); long k = key(x >> 4, y >> 4, z >> 4); var old = m.get(k);
        if (old == null) return;
        int i = ((y & 15) << 8) | ((z & 15) << 4) | (x & 15);
        if (old.solid(i) == ((kind & 1) != 0) && old.danger(i) == ((kind & 2) != 0) && old.water(i) == ((kind & 4) != 0)) return;
        m.put(k, new Section(with(old.solid(), i, (kind & 1) != 0), with(old.danger(), i, (kind & 2) != 0), with(old.water(), i, (kind & 4) != 0)));
        dirty = true;
    }
    private static long[] with(long[] bits, int i, boolean on) {
        var out = bits.clone();
        if (on) out[i >> 6] |= 1L << (i & 63); else out[i >> 6] &= ~(1L << (i & 63));
        return out;
    }

    private static final Map<Long, Integer> chunkIds = new HashMap<>();
    private static final Map<Long, Long> seen = new HashMap<>();
    private record Due(LevelChunk chunk, long key, boolean fresh, double order) {}
    private static volatile boolean fresh;
    private static final ArrayDeque<Due> queue = new ArrayDeque<>();
    private static int ticks, loaded, missing, done; private static long slowest, statT;
    private static long chunkKey(String dim, int cx, int cz) { return key(cx, 0, cz) ^ dim.hashCode(); }
    /** Staat dit stuk wereld zoals het nu geladen is op de kaart? Alleen op de client-thread. */
    static boolean current(Minecraft c, int x, int z) {
        var ch = c.level.getChunkSource().getChunk(x >> 4, z >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false);
        return ch != null && Objects.equals(chunkIds.get(chunkKey(c.level.dimension().identifier().toString(), x >> 4, z >> 4)), System.identityHashCode(ch));
    }
    /** Elke geladen chunk binnen de render distance meteen op de kaart (timon 24-12): nieuwe eerst, te beginnen waar ik heen vlieg.
     * Gezien: één chunk per tik, waarvan twee derde opging aan opnieuw scannen vlak om mij heen; op volle vaart liep de kaart
     * achter en ontbrak een lavafall. Veranderingen komen los binnen via changed; opnieuw scannen is alleen een vangnet. */
    static void tick(Minecraft c) {
        if (c.level == null || c.player == null) return;
        String dim = c.level.dimension().identifier().toString(); long now = System.currentTimeMillis();
        if (fresh) { fresh = false; scanned.clear(); chunkIds.clear(); seen.clear(); queue.clear(); } // use() draait op een andere thread
        if (ticks++ % 4 == 0) collect(c, dim, now);
        boolean behind = !queue.isEmpty() && queue.peek().fresh();
        long end = System.nanoTime() + (behind ? 8_000_000L : 1_000_000L);
        while (!queue.isEmpty() && System.nanoTime() < end) {
            var q = queue.poll();
            scan(c, dim, q.chunk());
            if (q.fresh()) { done++; slowest = Math.max(slowest, now - seen.getOrDefault(q.key(), now)); }
            scanned.put(q.key(), now); chunkIds.put(q.key(), System.identityHashCode(q.chunk()));
        }
        if (now - statT > 10_000) {
            statT = now;
            if (done > 0 || missing > 0) Log.d("KAART", loaded + " chunks geladen, " + queue.stream().filter(Due::fresh).count() + " nog niet op de kaart; " + done + " nieuw, traagste na " + slowest + " ms");
            done = 0; slowest = 0;
        }
        maybeSave();
    }
    private static void collect(Minecraft c, String dim, long now) {
        var p = c.player; var v = p.getDeltaMovement(); int far = Math.max(8, Math.min(32, c.options.getEffectiveRenderDistance()) + 1);
        int pcx = p.blockPosition().getX() >> 4, pcz = p.blockPosition().getZ() >> 4;
        double ax = p.getX() + v.x * 30, az = p.getZ() + v.z * 30; // waar ik over anderhalve seconde ben
        var due = new ArrayList<Due>(); loaded = 0; missing = 0;
        for (int dx = -far; dx <= far; dx++) for (int dz = -far; dz <= far; dz++) {
            int cx = pcx + dx, cz = pcz + dz;
            var ch = c.level.getChunkSource().getChunk(cx, cz, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false);
            if (ch == null) continue;
            loaded++;
            long k = chunkKey(dim, cx, cz);
            // Een ander chunk-object: weg geweest en opnieuw geladen, dus er kan van alles veranderd zijn.
            boolean fresh = !Objects.equals(chunkIds.get(k), System.identityHashCode(ch));
            int r = Math.max(Math.abs(dx), Math.abs(dz));
            if (!fresh && now - scanned.getOrDefault(k, 0L) < (r <= 1 ? 10_000 : r <= 3 ? 60_000 : 300_000)) continue;
            if (fresh) { missing++; if (!seen.containsKey(k) || seen.get(k) <= scanned.getOrDefault(k, 0L)) seen.put(k, now); }
            due.add(new Due(ch, k, fresh, Math.min(Math.hypot(cx * 16 + 8 - p.getX(), cz * 16 + 8 - p.getZ()), Math.hypot(cx * 16 + 8 - ax, cz * 16 + 8 - az))));
        }
        due.sort(Comparator.comparing((Due q) -> !q.fresh()).thenComparingDouble(Due::order));
        queue.clear(); queue.addAll(due);
    }
    private static void scan(Minecraft c, String dim, LevelChunk pick) {
        var m = map(dim); var secs = pick.getSections();
        int minSy = c.level.getMinSectionY();
        int from = 0, to = secs.length - 1; // de hele hoogte, ook onder de grond
        if (dim.endsWith("the_nether")) to = Math.min(to, 8); // 128 + het dak
        int cx = pick.getPos().x(), cz = pick.getPos().z();
        Blokken.chunk(dim, pick, minSy);
        var hoog = new BitSet(256); // fences en walls in de bovenste laag van het stuk hieronder
        for (int i = from; i <= to; i++) {
            var sec = secs[i]; int sy = i + minSy;
            if ((sec == null || sec.hasOnlyAir()) && hoog.isEmpty()) { m.put(key(cx, sy, cz), Section.AIR); continue; }
            long[] so = new long[64], da = new long[64], wa = new long[64];
            for (int b = hoog.nextSetBit(0); b >= 0; b = hoog.nextSetBit(b + 1)) so[b >> 6] |= 1L << (b & 63);
            hoog.clear();
            if (sec != null && !sec.hasOnlyAir()) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                byte k = kind(sec.getBlockState(x, y, z));
                if (k == 0) continue;
                int idx = (y << 8) | (z << 4) | x;
                if ((k & 1) != 0) so[idx >> 6] |= 1L << (idx & 63);
                if ((k & 2) != 0) da[idx >> 6] |= 1L << (idx & 63);
                if ((k & 4) != 0) wa[idx >> 6] |= 1L << (idx & 63);
                if ((k & 8) != 0) { if (y == 15) hoog.set(idx & 255); else so[idx + 256 >> 6] |= 1L << (idx & 63); }
            }
            m.put(key(cx, sy, cz), new Section(so, da, wa));
        }
        dirty = true;
    }

    // ------------------------------------------------------------------ bewaren
    static void use(Path geheugenDir, String srv) {
        snel();
        MAPS.clear(); fresh = true; dir = geheugenDir; server = srv == null ? "" : srv;
        Blokken.use(geheugenDir, srv); Muur.vergeet();
        if (dir == null || server.isEmpty()) return;
        try (var files = Files.list(dir)) {
            for (var f : files.filter(p -> p.getFileName().toString().startsWith(server + "-kaart-")).toList()) {
                // Halve bestanden van een afgebroken opslag: weg ermee, niet als wereld inlezen.
                if (leftover(f.getFileName().toString())) { try { Files.deleteIfExists(f); } catch (IOException ignored) {} continue; }
                String dim = dimOf(f.getFileName().toString().substring((server + "-kaart-").length()));
                try (var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(f))))) {
                    int n = in.readInt(); var m = map(dim);
                    boolean wet = n < 0; n = Math.abs(n); // een negatief aantal: het nieuwe formaat, met water
                    for (int i = 0; i < n; i++) {
                        long k = in.readLong(); boolean air = in.readBoolean();
                        if (air) { m.put(k, Section.AIR); continue; }
                        long[] so = new long[64], da = new long[64];
                        for (int j = 0; j < 64; j++) so[j] = in.readLong();
                        for (int j = 0; j < 64; j++) da[j] = in.readLong();
                        long[] wa = new long[64]; if (wet) for (int j = 0; j < 64; j++) wa[j] = in.readLong();
                        m.putIfAbsent(k, new Section(so, da, wa));
                    }
                    Log.d("KAART", dim + ": " + n + " stukken geladen");
                } catch (IOException | RuntimeException e) { Log.d("KAART", "lezen mislukt " + f.getFileName() + ": " + e); }
            }
        } catch (IOException ignored) {}
    }
    /** "minecraft_the_nether.bin.gz" → "minecraft:the_nether": alleen de eerste _ was een dubbele punt (anders laadde de kaart van
     * de nether nooit na een herstart). */
    static boolean leftover(String file) { return file.contains(".tmp"); }
    static String dimOf(String file) { return file.replace(".bin.gz", "").replaceFirst("_", ":"); }
    private static void maybeSave() { if (dirty && System.currentTimeMillis() - lastSave > 300_000) { lastSave = System.currentTimeMillis(); Thread.ofVirtual().start(WorldMap::save); } } // niet op de speltik: dat haperde bij een grote kaart
    /** Snel inpakken: iets grotere bestanden, maar een paar keer zo vlug klaar. */
    static OutputStream inpakken(OutputStream out) throws IOException { return new GZIPOutputStream(out, 1 << 16) { { def.setLevel(java.util.zip.Deflater.BEST_SPEED); } }; }
    static void save() { Blokken.save(); kaart(); }
    /** Bij afsluiten en wisselen van server: het spel wacht hierop. */
    static void snel() { Blokken.snel(); kaart(); }
    private static synchronized void kaart() {
        if (!dirty || dir == null || server.isEmpty()) return;
        dirty = false; lastSave = System.currentTimeMillis();
        for (var e : MAPS.entrySet()) {
            var f = dir.resolve(server + "-kaart-" + e.getKey().replace(':', '_') + ".bin.gz");
            var tmp = f.resolveSibling(f.getFileName() + ".tmp");
            try {
                Files.createDirectories(dir);
                try (var out = new DataOutputStream(new BufferedOutputStream(inpakken(Files.newOutputStream(tmp)), 1 << 16))) {
                    var snap = new ArrayList<>(e.getValue().entrySet());
                    out.writeInt(-snap.size());
                    for (var s : snap) {
                        out.writeLong(s.getKey()); boolean air = s.getValue() == Section.AIR; out.writeBoolean(air);
                        if (air) continue;
                        for (long l : s.getValue().solid()) out.writeLong(l);
                        for (long l : s.getValue().danger()) out.writeLong(l);
                        for (long l : s.getValue().water()) out.writeLong(l);
                    }
                }
                Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException ex) { Log.d("KAART", "bewaren mislukt: " + ex); }
        }
    }

    // ------------------------------------------------------------------ vliegroute plannen
    /** Een vliegroute in stappen van 2 blokken (A* over de kaart), uitgedund tot rechte stukken. Onbekend telt als vrij maar
     * duurder; dicht en gevaarlijk (ook vlak boven lava) niet. null als er geen route is. Puur op de kaart: mag op een eigen thread. */
    static List<BlockPos> plan(String dim, BlockPos from, BlockPos to, int maxNodes, int minY, int maxY) {
        var r = plan(dim, new int[] { from.getX(), from.getY(), from.getZ() }, new int[] { to.getX(), to.getY(), to.getZ() }, maxNodes, minY, maxY);
        if (r == null) return null;
        var out = new ArrayList<BlockPos>(); for (var q : r) out.add(new BlockPos(q[0], q[1], q[2]));
        return out;
    }
    static boolean clear(String dim, BlockPos a, BlockPos b) { return clear(dim, a, b, true); }
    static boolean clear(String dim, BlockPos a, BlockPos b, boolean unknownBlocks) { return clear(dim, new int[] { a.getX(), a.getY(), a.getZ() }, new int[] { b.getX(), b.getY(), b.getZ() }, unknownBlocks); }
    /** Live gezien gevaar meteen op de kaart zetten (zonder te wachten op de volgende ronde langs dat stuk). */
    static void markDanger(String dim, int x, int y, int z) {
        var m = map(dim); long k = key(x >> 4, y >> 4, z >> 4); var old = m.get(k);
        var sol = old == null ? new long[64] : old.solid().clone(); var dan = old == null ? new long[64] : old.danger().clone();
        int i = ((y & 15) << 8) | ((z & 15) << 4) | (x & 15);
        dan[i >> 6] |= 1L << (i & 63);
        m.put(k, new Section(sol, dan, old == null ? new long[64] : old.water())); dirty = true;
    }
    /** Zuiver Java (te testen zonder Minecraft): punten als {x, y, z}. */
    /** Zo lang mag het plannen van een route hooguit duren (timon 24-12: binnen 1 seconde). */
    static final int PLAN_MS = 700, PLAN_LANG_MS = 2000;
    static List<int[]> plan(String dim, int[] from, int[] to, int maxNodes, int minY, int maxY) {
        record N(int x, int y, int z) {}
        record E(N n, double f) {}
        final int S = 2; final long end = System.nanoTime() + (Muur.lastig() ? PLAN_LANG_MS : PLAN_MS) * 1_000_000L;
        // Elke cel maar één keer nakijken: dat kostte de meeste tijd.
        var cost = new HashMap<N, Double>();
        java.util.function.ToDoubleFunction<N> cc = q -> { Double v = cost.get(q); if (v == null) { v = cellCost(dim, q.x * S, q.y * S, q.z * S, S); if (v > 0) v += Muur.extra(dim, q.x * S + .5, q.y * S + .5, q.z * S + .5); cost.put(q, v); } return v; };
        var start = new N(Math.floorDiv(from[0], S), Math.floorDiv(from[1], S), Math.floorDiv(from[2], S));
        var goal = new N(Math.floorDiv(to[0], S), Math.floorDiv(to[1], S), Math.floorDiv(to[2], S));
        var open = new PriorityQueue<E>(Comparator.comparingDouble(E::f));
        var g = new HashMap<N, Double>(); var prev = new HashMap<N, N>();
        g.put(start, 0.0); open.add(new E(start, 0));
        N best = start; double bestH = Double.MAX_VALUE; int expanded = 0;
        while (!open.isEmpty() && expanded < maxNodes) {
            if ((expanded & 255) == 0 && System.nanoTime() > end) break;
            var e = open.poll(); var n = e.n();
            double gn = g.getOrDefault(n, Double.MAX_VALUE);
            double h = Math.sqrt(sq(n.x - goal.x) + sq(n.y - goal.y) + sq(n.z - goal.z));
            if (e.f() > gn + 1.3 * h + 1e-6 && !n.equals(start)) continue; // al via een kortere weg bekeken
            if (h < bestH) { bestH = h; best = n; }
            if (h <= 1.5) { best = n; break; }
            expanded++;
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dy == 0 && dz == 0) continue;
                var m = new N(n.x + dx, n.y + dy, n.z + dz);
                if (m.y * S < minY || m.y * S + 1 > maxY) continue;
                double cell = cc.applyAsDouble(m);
                if (cell < 0 && !m.equals(goal)) continue;
                // Te laag boven lava mag alleen vlak bij het begin of het doel (daar moet hij dan juist weg of naartoe).
                if (cell == LOW && Math.max(Math.abs(m.x - start.x), Math.max(Math.abs(m.y - start.y), Math.abs(m.z - start.z))) > 3
                    && Math.max(Math.abs(m.x - goal.x), Math.max(Math.abs(m.y - goal.y), Math.abs(m.z - goal.z))) > 3) continue;
                // Schuin: geen hoekjes afsnijden (ook de rechte buren moeten vrij zijn).
                if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > 1) {
                    boolean cut = dx != 0 && cc.applyAsDouble(new N(n.x + dx, n.y, n.z)) < 0
                        || dy != 0 && cc.applyAsDouble(new N(n.x, n.y + dy, n.z)) < 0
                        || dz != 0 && cc.applyAsDouble(new N(n.x, n.y, n.z + dz)) < 0;
                    if (cut) continue;
                }
                double step = Math.sqrt(dx * dx + dy * dy + dz * dz) * Math.max(1, cell);
                double ng = gn + step;
                if (ng < g.getOrDefault(m, Double.MAX_VALUE)) {
                    g.put(m, ng); prev.put(m, n);
                    open.add(new E(m, ng + 1.3 * Math.sqrt(sq(m.x - goal.x) + sq(m.y - goal.y) + sq(m.z - goal.z))));
                }
            }
        }
        // Niet (bijna) bij het doel: het stuk dat wel lukte is genoeg om door te vliegen; onderweg plan ik de rest.
        double all = Math.sqrt(sq(start.x - goal.x) + sq(start.y - goal.y) + sq(start.z - goal.z)); boolean partial = bestH > 3;
        if (partial && all - bestH < 8) return null;
        var cells = new ArrayList<N>();
        for (var n = best; n != null; n = prev.get(n)) cells.add(n);
        Collections.reverse(cells);
        var pts = new ArrayList<int[]>(); pts.add(from); // vanaf waar ik echt ben (niet het midden van mijn cel)
        for (var n : cells.subList(1, cells.size())) pts.add(new int[] { n.x * S + 1, n.y * S, n.z * S + 1 });
        if (!partial) pts.add(to);
        // Uitdunnen: zo ver mogelijk rechtdoor zolang de lijn vrij is.
        var out = new ArrayList<int[]>(); int i = 0;
        while (i < pts.size() - 1) {
            int j = pts.size() - 1;
            while (j > i + 1 && (!clear(dim, pts.get(i), pts.get(j)) || Muur.kruist(dim, punt(pts.get(i)), punt(pts.get(j))))) j--;
            out.add(pts.get(j)); i = j;
        }
        return out;
    }
    private static double[] punt(int[] p) { return new double[] { p[0], p[1], p[2] }; }
    private static double sq(double d) { return d * d; }
    /** Zoveel blocks lucht houdt hij minstens boven lava (timon 24-12: minimaal 5, 5 tot 10 is goed, hoger mag altijd). */
    static final int ABOVE_LAVA = 5;
    /** Teken voor: verder vrij, maar te laag boven lava. */
    private static final double LOW = 30;
    /** Hoeveel blocks lucht er tussen deze plek en lava eronder zit, tot max; max als er een vloer tussen zit of geen lava is. */
    static int lavaGap(String dim, int x, int y, int z, int max) {
        for (int dy = 1; dy <= max; dy++) {
            if (danger(dim, x, y - dy, z)) return dy - 1;
            var so = solid(dim, x, y - dy, z);
            if (so != null && so) return max;
        }
        return max;
    }
    /** -1 = dicht of gevaarlijk; anders de kosten (1 = bekend vrij, 2.5 = onbekend, 4 = vlak boven of naast gevaar). */
    private static double cellCost(String dim, int x0, int y0, int z0, int s) {
        boolean unknown = false, wet = false;
        for (int x = x0; x < x0 + s; x++) for (int y = y0; y < y0 + s; y++) for (int z = z0; z < z0 + s; z++) {
            var so = solid(dim, x, y, z);
            if (so == null) { unknown = true; continue; }
            if (so || danger(dim, x, y, z)) return -1;
            if (water(dim, x, y, z)) wet = true;
        }
        // Een blok afstand van lava en vuur, ook van een lavafall naast de route (gezien 23-12: dwars erdoor, dood in het lavameer).
        for (int x = x0 - 1; x <= x0 + s; x++) for (int y = y0 - 1; y <= y0 + s; y++) for (int z = z0 - 1; z <= z0 + s; z++)
            if (danger(dim, x, y, z)) return -1;
        // Muren, plafonds en randen er vlak naast, boven of onder: mag, maar liever met een blok ruimte rondom.
        boolean tight = false;
        for (int x = x0 - 1; x <= x0 + s && !tight; x++) for (int y = y0 - 1; y <= y0 + s && !tight; y++) for (int z = z0 - 1; z <= z0 + s && !tight; z++) { var so = solid(dim, x, y, z); tight = so != null && so; }
        // Lava onder de cel: minder dan 5 blocks erboven niet, daarboven iets liever nog wat hoger.
        int gap = 10;
        for (int[] q : new int[][] { { x0, z0 }, { x0 + 1, z0 + 1 }, { x0 + 1, z0 }, { x0, z0 + 1 } }) gap = Math.min(gap, lavaGap(dim, q[0], y0, q[1], 10));
        if (gap < ABOVE_LAVA) return LOW;
        if (gap < 8) return 3;
        return wet ? 6 : unknown ? 2.5 : tight ? 1.6 : 1; // onder water vliegen is traag en hij kan er blijven hangen
    }
    /** Gevaar op of vlak naast dit punt, of lava eronder zonder vloer ertussen. */
    static boolean hot(String dim, int x, int y, int z) {
        for (int ox = -1; ox <= 1; ox++) for (int oy = -1; oy <= 2; oy++) for (int oz = -1; oz <= 1; oz++) if (danger(dim, x + ox, y + oy, z + oz)) return true;
        return lavaGap(dim, x, y, z, ABOVE_LAVA) < ABOVE_LAVA;
    }
    /** Dichtbij: een route die op elk blok klopt. free = kan ik hier staan of zweven (2 hoog). Null als er geen weg is. Puur Java. */
    static List<int[]> near(int[] from, int[] to, java.util.function.Predicate<int[]> free, java.util.function.Predicate<int[]> wet, int maxNodes) { return near(from, to, free, p -> wet.test(p) ? 4 : 0, maxNodes, true); }
    static List<int[]> near(int[] from, int[] to, java.util.function.Predicate<int[]> free, java.util.function.ToDoubleFunction<int[]> extra, int maxNodes, boolean kosten) {
        record E(long n, double f) {}
        var open = new PriorityQueue<E>(Comparator.comparingDouble(E::f)); var g = new HashMap<Long, Double>(); var prev = new HashMap<Long, Long>(); var ok = new HashMap<Long, Boolean>();
        java.util.function.ToLongFunction<int[]> id = p -> ((long) (p[0] - from[0] + 512) << 40) | ((long) (p[1] - from[1] + 512) << 20) | (p[2] - from[2] + 512);
        java.util.function.LongFunction<int[]> at = k -> new int[] { (int) (k >> 40) - 512 + from[0], (int) (k >> 20 & 0xFFFFF) - 512 + from[1], (int) (k & 0xFFFFF) - 512 + from[2] };
        java.util.function.Predicate<int[]> fr = p -> ok.computeIfAbsent(id.applyAsLong(p), k -> free.test(p));
        java.util.function.ToDoubleFunction<int[]> h = p -> Math.sqrt(sq(p[0] - to[0]) + sq(p[1] - to[1]) + sq(p[2] - to[2]));
        long s = id.applyAsLong(from), until = System.nanoTime() + 150_000_000L, goal = id.applyAsLong(to); g.put(s, 0.0); open.add(new E(s, 0)); int seen = 0;
        while (!open.isEmpty() && seen++ < maxNodes && ((seen & 255) != 0 || System.nanoTime() < until)) {
            long n = open.poll().n(); var p = at.apply(n);
            if (n == goal) {
                var out = new LinkedList<int[]>(); for (Long k = n; k != null && k != s; k = prev.get(k)) out.addFirst(at.apply(k));
                // Alleen de knikken houden.
                var thin = new ArrayList<int[]>(); int[] a = from;
                for (int i = 0; i < out.size(); i++) {
                    var b = out.get(i); var c = i + 1 < out.size() ? out.get(i + 1) : null;
                    if (c == null || b[0] - a[0] != c[0] - b[0] || b[1] - a[1] != c[1] - b[1] || b[2] - a[2] != c[2] - b[2]) thin.add(b);
                    a = b;
                }
                return thin;
            }
            double gn = g.get(n);
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dy == 0 && dz == 0 || dy != 0 && (dx != 0 || dz != 0)) continue; // omhoog of omlaag alleen recht
                var q = new int[] { p[0] + dx, p[1] + dy, p[2] + dz };
                if (Math.abs(q[0] - from[0]) > 40 || Math.abs(q[1] - from[1]) > 40 || Math.abs(q[2] - from[2]) > 40 || !fr.test(q)) continue;
                if (dx != 0 && dz != 0 && !(fr.test(new int[] { p[0] + dx, p[1], p[2] }) && fr.test(new int[] { p[0], p[1], p[2] + dz }))) continue;
                double ng = gn + Math.sqrt(dx * dx + dy * dy + dz * dz) + extra.applyAsDouble(q);
                // Liever niet strak langs een muur of onder een rand door.
                for (int[] o : new int[][] { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 0, 1 }, { 0, 0, -1 }, { 0, 1, 0 } }) if (!fr.test(new int[] { q[0] + o[0], q[1] + o[1], q[2] + o[2] })) { ng += .4; break; }
                long k = id.applyAsLong(q);
                if (ng < g.getOrDefault(k, Double.MAX_VALUE) - 1e-9) { g.put(k, ng); prev.put(k, n); open.add(new E(k, ng + h.applyAsDouble(q))); }
            }
        }
        return null;
    }
    /** Is de rest van de route (van hier langs alle punten) vrij op de kaart? */
    static boolean allClear(String dim, BlockPos from, List<BlockPos> rest) {
        var a = from; for (var b : rest) { if (!clear(dim, a, b, false)) return false; a = b; }
        return true;
    }
    /** De kortste weg naar land, blok voor blok door alles waar mijn lichaam past (ook door lava): 2 = goed land, 1 = land vlak
     * naast lava, 0 = geen land. Land naast lava alleen als er niets beters binnen 8 stappen meer is. Null als er geen land is. */
    static List<int[]> shore(int[] from, java.util.function.Predicate<int[]> free, java.util.function.ToIntFunction<int[]> land, int radius, int maxNodes) {
        record N(int x, int y, int z) {}
        var prev = new HashMap<N, N>(); var dist = new HashMap<N, Integer>(); var q = new ArrayDeque<N>();
        var s = new N(from[0], from[1], from[2]); q.add(s); dist.put(s, 0); N any = null, found = null;
        while (!q.isEmpty() && dist.size() < maxNodes) {
            var n = q.poll(); int d = dist.get(n);
            if (any != null && d > dist.get(any) + 8) break;
            int l = land.applyAsInt(new int[] { n.x, n.y, n.z });
            if (l == 2) { found = n; break; }
            if (l == 1 && any == null) any = n;
            for (int[] o : new int[][] { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 0, 1 }, { 0, 0, -1 }, { 0, 1, 0 }, { 0, -1, 0 } }) {
                var m = new N(n.x + o[0], n.y + o[1], n.z + o[2]);
                if (dist.containsKey(m) || Math.abs(m.x - s.x) > radius || Math.abs(m.y - s.y) > radius || Math.abs(m.z - s.z) > radius || !free.test(new int[] { m.x, m.y, m.z })) continue;
                dist.put(m, d + 1); prev.put(m, n); q.add(m);
            }
        }
        if (found == null) found = any;
        if (found == null) return null;
        var out = new LinkedList<int[]>(); for (var n = found; n != null; n = prev.get(n)) out.addFirst(new int[] { n.x, n.y, n.z });
        return out;
    }
    /** Is de rechte lijn tussen twee punten vrij (op de kaart, met een marge voor het lichaam)? Onbekend telt als vrij. */
    static boolean clear(String dim, int[] a, int[] b) { return clear(dim, a, b, false); }
    /** unknownBlocks: onbekend telt als niet vrij (zo vliegt hij niet blind rechtdoor door een stuk dat hij niet kent). */
    static boolean clear(String dim, int[] a, int[] b, boolean unknownBlocks) {
        double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz); int steps = (int) Math.ceil(len * 2);
        boolean wetEnd = water(dim, a[0], a[1], a[2]) || water(dim, b[0], b[1], b[2]);
        for (int i = 0; i <= steps; i++) {
            double t = steps == 0 ? 0 : (double) i / steps;
            double x = a[0] + .5 + dx * t, y = a[1] + dy * t, z = a[2] + .5 + dz * t;
            // Met de breedte van mijn lichaam, niet alleen de middellijn (gezien: hij schampte een boom en bleef ertegenaan vliegen).
            for (double ow : new double[] { -.45, .45 }) for (double od : new double[] { -.45, .45 }) for (double oy : new double[] { 0, .9, 1.95 }) {
                int bx = (int) Math.floor(x + ow), by = (int) Math.floor(y + oy), bz = (int) Math.floor(z + od);
                var so = solid(dim, bx, by, bz);
                if (so == null && unknownBlocks) return false;
                if (so != null && so || !wetEnd && water(dim, bx, by, bz)) return false;
            }
            // Gevaar met een blok marge rondom.
            int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
            for (int ox = -1; ox <= 1; ox++) for (int oy = -1; oy <= 2; oy++) for (int oz = -1; oz <= 1; oz++)
                if (danger(dim, bx + ox, by + oy, bz + oz)) return false;
            if (lavaGap(dim, bx, by, bz, ABOVE_LAVA) < ABOVE_LAVA) return false;
        }
        return true;
    }
}
