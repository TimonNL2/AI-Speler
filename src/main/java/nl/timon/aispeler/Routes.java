package nl.timon.aispeler;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Jouw routes, geleerd uit je opnames op deze server: elk blok waar je langs kwam en waar je vandaan kwam, met of je
 * daar vloog. Moet de AI ergens heen, dan zoekt hij de weg die jij vanuit die omgeving nam (vaker gelopen = beter) en
 * volgt die, zodat hij obstakels neemt zoals jij: dezelfde trap, dezelfde brug, hetzelfde gat in de muur. */
final class Routes {
    /** Cellen: "dim|x|y|z" → buren met hoe vaak je die stap zette; vlogen: cellen waar je meestal vloog. */
    final Map<String, Map<String, Integer>> edges = new HashMap<>();
    final Set<String> flown = new HashSet<>();
    int minutes;
    static final int MAX_CELLS = 250_000;

    private static volatile Routes current = new Routes();
    static Routes current() { return current; }
    static void use(Routes r) { current = r == null ? new Routes() : r; }

    static String key(String dim, int x, int y, int z) { return dim + "|" + x + "|" + y + "|" + z; }
    static int[] xyz(String key) { var p = key.split("\\|"); return new int[] { Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]) }; }
    static String dim(String key) { return key.substring(0, key.indexOf('|')); }

    /** Een stap die jij zette. Terug kan ook, behalve na een val van meer dan één blok (zonder vliegen). */
    void step(String dim, int[] a, int[] b, boolean fly) {
        if (edges.size() >= MAX_CELLS) return;
        String ka = key(dim, a[0], a[1], a[2]), kb = key(dim, b[0], b[1], b[2]);
        edges.computeIfAbsent(ka, k -> new HashMap<>()).merge(kb, 2, Integer::sum);
        if (fly || b[1] - a[1] >= -1) edges.computeIfAbsent(kb, k -> new HashMap<>()).merge(ka, 1, Integer::sum);
        else edges.computeIfAbsent(kb, k -> new HashMap<>());
        if (fly) { flown.add(ka); flown.add(kb); }
    }

    /** Een weg die je liep terwijl de AI meekeek (blok voor blok, [x, y, z, vloog]). */
    void addTrail(String dim, List<int[]> trail) {
        for (int i = 1; i < trail.size(); i++) { int[] a = trail.get(i - 1), b = trail.get(i); step(dim, a, b, a.length > 3 && a[3] == 1 || b.length > 3 && b[3] == 1); }
    }

    /** Jouw weg van hier naar daar, als je ooit vanuit deze omgeving (8 blokken) in de buurt van het doel (8 blokken) kwam. */
    List<int[]> find(String dim, int[] from, int[] to) {
        String s = nearest(dim, from, 8), g = nearest(dim, to, 8);
        if (s == null) return null;
        boolean toward = g == null; // jouw wegen komen niet bij het doel: volg ze dan zo ver ze in de goede richting gaan
        var dist = new HashMap<String, Double>(); var prev = new HashMap<String, String>();
        var q = new PriorityQueue<Map.Entry<String, Double>>(Map.Entry.comparingByValue());
        double bestD = Double.MAX_VALUE; String g2 = null;
        dist.put(s, 0.0); q.add(Map.entry(s, 0.0));
        int visited = 0;
        while (!q.isEmpty() && visited++ < 400_000) {
            var e = q.poll(); String k = e.getKey();
            if (e.getValue() > dist.getOrDefault(k, Double.MAX_VALUE)) continue;
            if (k.equals(g)) break;
            if (toward) {
                int[] p = xyz(k);
                double d = Math.pow(p[0] - to[0], 2) + Math.pow(p[1] - to[1], 2) + Math.pow(p[2] - to[2], 2);
                if (d < bestD) { bestD = d; g2 = k; }
            }
            int[] a = xyz(k);
            for (var n : edges.getOrDefault(k, Map.of()).entrySet()) {
                int[] b = xyz(n.getKey());
                // Waar jij vaker langs ging, is goedkoper.
                double c = Math.sqrt(Math.pow(a[0] - b[0], 2) + Math.pow(a[1] - b[1], 2) + Math.pow(a[2] - b[2], 2)) / (1 + Math.log(n.getValue()));
                double nd = e.getValue() + c;
                if (nd < dist.getOrDefault(n.getKey(), Double.MAX_VALUE)) { dist.put(n.getKey(), nd); prev.put(n.getKey(), k); q.add(Map.entry(n.getKey(), nd)); }
            }
        }
        if (toward) {
            // Alleen als jouw weg duidelijk dichterbij brengt (minstens 30% en 8 blokken).
            double straight = Math.sqrt(Math.pow(from[0] - to[0], 2) + Math.pow(from[1] - to[1], 2) + Math.pow(from[2] - to[2], 2));
            if (g2 == null || Math.sqrt(bestD) > straight * .7 || straight - Math.sqrt(bestD) < 8) return null;
            g = g2;
        }
        if (!dist.containsKey(g)) return null;
        var path = new ArrayList<int[]>();
        for (String k = g; k != null; k = prev.get(k)) { int[] p = xyz(k); path.add(new int[] { p[0], p[1], p[2], flown.contains(k) ? 1 : 0 }); }
        Collections.reverse(path);
        return path;
    }
    String nearest(String dim, int[] p, int within) {
        String best = null; double bd = (double) within * within;
        String prefix = dim + "|";
        for (String k : edges.keySet()) {
            if (!k.startsWith(prefix)) continue;
            int[] c = xyz(k);
            double d = Math.pow(c[0] - p[0], 2) + Math.pow(c[1] - p[1], 2) * 2 + Math.pow(c[2] - p[2], 2);
            if (d <= bd) { bd = d; best = k; }
        }
        return best;
    }
    /** Waypoints om te volgen: niet elk blok, maar wel elke hoogtewissel en elke wissel tussen lopen en vliegen. */
    static List<int[]> thin(List<int[]> path) {
        var out = new ArrayList<int[]>();
        for (int i = 0; i < path.size(); i++) {
            int[] p = path.get(i);
            boolean last = i == path.size() - 1;
            if (out.isEmpty() || last) { out.add(p); continue; }
            int[] prev = path.get(i - 1), o = out.get(out.size() - 1);
            // Een spoor uit de nether heeft maar x, y, z (gezien 25-12: Index 3 out of bounds, de opdracht stopte in de nether).
            boolean change = p[1] != prev[1] || p.length > 3 && prev.length > 3 && p[3] != prev[3] || i + 1 < path.size() && path.get(i + 1)[1] != p[1];
            double d = Math.hypot(p[0] - o[0], p[2] - o[2]);
            if (change || d >= 3) out.add(p);
        }
        return out;
    }

    // ------------------------------------------------------------------ leren
    static Routes learn(Path... serverRecordings) throws IOException {
        var r = new Routes();
        List<Path> parts = new ArrayList<>();
        for (Path dir : serverRecordings) {
            if (dir == null || !Files.isDirectory(dir)) continue;
            try (var files = Files.walk(dir, 3)) { parts.addAll(files.filter(f -> f.getFileName().toString().endsWith(".ndjson.gz")).toList()); }
        }
        parts.sort(Comparator.comparing(Path::toString)); // sessie en deel op volgorde
        long ticks = 0;
        for (Path f : parts) {
            var l = new Learner(r);
            try (var in = new BufferedReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(f)), StandardCharsets.UTF_8))) {
                for (String line; (line = in.readLine()) != null; ) {
                    if (!line.startsWith("{\"t\":\"tik\"") && !line.startsWith("{\"t\":\"status\"") && !line.startsWith("{\"t\":\"dimensie\"")) continue;
                    try { l.line(JsonParser.parseString(line).getAsJsonObject()); } catch (RuntimeException e) { l.reset(); }
                }
            } catch (EOFException e) { /* deel dat nog geschreven wordt */ }
            ticks += l.ticks;
        }
        r.minutes = (int) (ticks / 1200);
        return r;
    }
    static final class Learner {
        final Routes r; String dim = "minecraft:overworld"; int[] last; long ticks;
        Learner(Routes r) { this.r = r; }
        void reset() { last = null; }
        void line(JsonObject o) {
            switch (o.get("t").getAsString()) {
                case "status" -> { if (o.has("dimensie")) { String d = o.get("dimensie").getAsString(); if (!d.equals(dim)) last = null; dim = d; } }
                case "dimensie" -> { dim = o.get("naar").getAsString(); last = null; }
                case "tik" -> {
                    int f = o.get("f").getAsInt();
                    if ((f & 2048) != 0 || !o.has("pos")) { last = null; return; } // de AI speelde
                    ticks++;
                    var a = o.getAsJsonArray("pos");
                    int[] c = { (int) Math.floor(a.get(0).getAsDouble()), (int) Math.floor(a.get(1).getAsDouble() + .2), (int) Math.floor(a.get(2).getAsDouble()) };
                    if (last != null && !Arrays.equals(last, c)) {
                        int d = Math.abs(c[0] - last[0]) + Math.abs(c[1] - last[1]) + Math.abs(c[2] - last[2]);
                        boolean fly = (f & (4 | 2 | 4096)) != 0 && (f & 1) == 0;
                        if (d <= 3) r.step(dim, last, c, fly); // grotere sprongen zijn teleport of laden
                    }
                    last = c;
                }
                default -> {}
            }
        }
    }

    // ------------------------------------------------------------------ opslaan
    private static final Gson JSON = new Gson();
    void write(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        try (var out = new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(file)), StandardCharsets.UTF_8)) { JSON.toJson(this, out); }
    }
    static Routes read(Path file) {
        if (!Files.isRegularFile(file)) return new Routes();
        try (var in = new InputStreamReader(new GZIPInputStream(Files.newInputStream(file)), StandardCharsets.UTF_8)) {
            var r = JSON.fromJson(in, Routes.class);
            return r == null || r.edges == null ? new Routes() : r;
        } catch (IOException | RuntimeException e) { AiSpeler.LOG.warn("Routes niet ingelezen", e); return new Routes(); }
    }
}
