package nl.timon.aispeler;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;

/** Onthoudt van elke chunk die ooit geladen was welke soorten blokken erin zitten, hoeveel, en waar de hoogste zit (timon 28-12:
 * "hij moet echt te allen tijde precies weten welke blokken er zijn, storage is geen probleem"). Binnen de render distance kent
 * het spel zelf elk blok; dit is voor alles daarbuiten, ook na een herstart. Bewaard per server en dimensie. */
final class Blokken {
    private Blokken() {}
    record Vondst(String soort, int aantal, int x, int y, int z) {}
    /** Per chunk drie getallen per soort: naam, aantal, plek (y << 8 | z << 4 | x). */
    private static final Map<String, Map<Long, int[]>> MAPS = new ConcurrentHashMap<>();
    private static final Map<String, Integer> IDS = new ConcurrentHashMap<>(); private static final List<String> NAMES = new CopyOnWriteArrayList<>();
    private static final ExecutorService WERK = Executors.newSingleThreadExecutor(r -> { var t = new Thread(r, "aispeler-blokken"); t.setDaemon(true); t.setPriority(Thread.MIN_PRIORITY); return t; });
    private static volatile Path dir; private static volatile String server = ""; private static volatile boolean dirty;

    private static long key(int cx, int cz) { return (long) cx << 32 | cz & 0xFFFFFFFFL; }
    private static Map<Long, int[]> map(String dim) { return MAPS.computeIfAbsent(dim, d -> new ConcurrentHashMap<>()); }
    private static synchronized int id(String name) {
        Integer i = IDS.get(name); if (i != null) return i;
        NAMES.add(name); IDS.put(name, NAMES.size() - 1); return NAMES.size() - 1;
    }

    /** Alleen op de client-thread: kopieert de blokken en telt ze op een eigen thread, zodat het spel niet hapert. */
    static void chunk(String dim, LevelChunk ch, int minSectionY) {
        var secs = ch.getSections(); var copies = new ArrayList<net.minecraft.world.level.chunk.PalettedContainer<BlockState>>(); var ys = new ArrayList<Integer>();
        for (int i = 0; i < secs.length; i++) if (secs[i] != null && !secs[i].hasOnlyAir()) { copies.add(secs[i].getStates().copy()); ys.add((i + minSectionY) << 4); }
        int cx = ch.getPos().x(), cz = ch.getPos().z(); String srv = server;
        WERK.execute(() -> {
            var found = new IdentityHashMap<net.minecraft.world.level.block.Block, int[]>();
            for (int s = 0; s < copies.size(); s++) {
                var st = copies.get(s); int by = ys.get(s);
                for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    var b = st.get(x, y, z); if (b.isAir()) continue;
                    var f = found.computeIfAbsent(b.getBlock(), k -> new int[] { 0, 0 });
                    f[0]++; f[1] = by + y << 8 | z << 4 | x; // van onder naar boven: de laatste is de hoogste
                }
            }
            var out = new HashMap<String, int[]>();
            found.forEach((b, f) -> out.put(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).toString(), f));
            if (srv.equals(server)) put(dim, cx, cz, out);
        });
    }
    /** soort → {aantal, y << 8 | z << 4 | x}. */
    static void put(String dim, int cx, int cz, Map<String, int[]> kinds) {
        var a = new int[kinds.size() * 3]; int i = 0;
        for (var e : kinds.entrySet()) { a[i++] = id(e.getKey()); a[i++] = e.getValue()[0]; a[i++] = e.getValue()[1]; }
        map(dim).put(key(cx, cz), a); dirty = true;
    }
    static int chunks(String dim) { return map(dim).size(); }

    /** De dichtstbijzijnde bekende chunk met een van deze blokken, tussen minY en maxY, waar skip niet voor geldt. */
    static Vondst zoek(String dim, Collection<String> soorten, int px, int pz, int minY, int maxY, double ver, java.util.function.Predicate<Vondst> skip) {
        var want = new HashSet<Integer>(); for (var s : soorten) { Integer i = IDS.get(s); if (i != null) want.add(i); }
        if (want.isEmpty()) return null;
        Vondst best = null; double bd = ver;
        for (var e : map(dim).entrySet()) {
            int cx = (int) (e.getKey() >> 32), cz = (int) (long) e.getKey(); double d = Math.hypot(cx * 16 + 8 - px, cz * 16 + 8 - pz);
            if (d >= bd) continue;
            int[] a = e.getValue();
            for (int i = 0; i < a.length; i += 3) {
                int y = a[i + 2] >> 8; if (!want.contains(a[i]) || y < minY || y > maxY) continue;
                var v = new Vondst(NAMES.get(a[i]), a[i + 1], cx * 16 + (a[i + 2] & 15), y, cz * 16 + (a[i + 2] >> 4 & 15));
                if (!skip.test(v)) { best = v; bd = d; break; }
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ bewaren
    private static Path file(String dim) { return dir.resolve(server + "-blokken-" + dim.replace(':', '_') + ".bin.gz"); }
    static synchronized void use(Path d, String srv) {
        save(); MAPS.clear(); dir = d; server = srv == null ? "" : srv; dirty = false;
        if (dir == null || server.isEmpty()) return;
        try (var files = Files.list(dir)) {
            for (var f : files.filter(p -> p.getFileName().toString().startsWith(server + "-blokken-") && p.getFileName().toString().endsWith(".bin.gz")).toList()) {
                String dim = WorldMap.dimOf(f.getFileName().toString().substring((server + "-blokken-").length()));
                try (var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(f))))) {
                    int[] ids = new int[in.readInt()]; for (int i = 0; i < ids.length; i++) ids[i] = id(in.readUTF());
                    int n = in.readInt(); var m = map(dim);
                    for (int i = 0; i < n; i++) {
                        long k = in.readLong(); int[] a = new int[in.readInt()];
                        for (int j = 0; j < a.length; j++) { a[j] = in.readInt(); if (j % 3 == 0) a[j] = ids[a[j]]; }
                        m.putIfAbsent(k, a);
                    }
                    Log.d("KAART", dim + ": blokken van " + n + " chunks geladen");
                } catch (IOException | RuntimeException e) { Log.d("KAART", "lezen mislukt " + f.getFileName() + ": " + e); }
            }
        } catch (IOException ignored) {}
    }
    static synchronized void save() {
        if (!dirty || dir == null || server.isEmpty()) return;
        dirty = false;
        for (var e : MAPS.entrySet()) {
            var f = file(e.getKey()); var tmp = f.resolveSibling(f.getFileName() + ".tmp");
            try {
                Files.createDirectories(dir);
                try (var out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp))))) {
                    var snap = new ArrayList<>(e.getValue().entrySet()); var names = List.copyOf(NAMES); // eerst de chunks: hun namen staan dan zeker in de lijst
                    out.writeInt(names.size()); for (var s : names) out.writeUTF(s);
                    out.writeInt(snap.size());
                    for (var s : snap) { out.writeLong(s.getKey()); out.writeInt(s.getValue().length); for (int v : s.getValue()) out.writeInt(v); }
                }
                Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException ex) { dirty = true; Log.d("KAART", "blokken bewaren mislukt: " + ex); }
        }
    }
}
