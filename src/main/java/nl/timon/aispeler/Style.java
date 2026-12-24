package nl.timon.aispeler;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Jouw stijl, geleerd uit je eigen opnames: hoe snel en hoe precies je met de muis draait, en hoe vaak je sprint.
 * De AI draait en loopt daarna zoals jij. Leren gebeurt in de mod zelf (een paar seconden, geen GPU nodig) en alleen
 * uit ticks waarin jij speelde, niet de AI. Zonder opnames gelden standaardwaarden die op een mens lijken. */
final class Style {
    /** Grenzen (graden fout tot het eindpunt) van de bakjes waarin we de draaisnelheid meten. */
    static final double[] EDGES = { 0, 1, 2, 4, 8, 16, 32, 64, 128, 400 };
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();

    /** Per bakje: welk deel van de resterende draai je in één tick doet (gemiddelde en spreiding). */
    double[] ratio = { .5, .45, .42, .42, .42, .42, .4, .35, .3 };
    double[] spread = new double[9];
    /** Grootste draai per tick (95e percentiel), in graden. */
    double maxStep = 38;
    /** Zijwaartse afwijking tijdens een draai, als deel van de stap. */
    double jitter = 0;
    /** Deel van het rechtuit lopen op de grond waarin je sprint. */
    double sprint = .8;
    /** Sprongen per seconde tijdens sprinten op de grond. */
    double jumps = 0;
    int minutes, turns;
    String learned = "";
    /** Hoe jij lava, water en vallend grind oplost. */
    Solutions oplossingen = new Solutions();
    Solutions solutions() { return oplossingen == null ? new Solutions() : oplossingen; }

    private static volatile Style current = new Style();
    static Style current() { return current; }
    static void use(Style s) { current = s == null ? new Style() : s; }

    // ------------------------------------------------------------------ toepassen
    private static final Random RNG = new Random();
    /** De draai voor deze tick, in graden, gegeven de resterende fout. Geeft {langs, opzij}. */
    double[] step(double err) {
        int b = bin(err);
        double r = ratio[b] * (1 + spread[b] * RNG.nextGaussian() * .5);
        r = Math.max(.08, Math.min(1, r));
        double s = Math.min(maxStep, Math.max(Math.min(err, 1.2), err * r));
        double side = jitter > 0 && err > 3 ? s * jitter * RNG.nextGaussian() * .5 : 0;
        return new double[] { Math.min(s, err), side };
    }
    boolean sprints() { return sprint >= .35; }
    static double wrap(double a) { a %= 360; if (a > 180) a -= 360; if (a < -180) a += 360; return a; }
    static int bin(double err) {
        for (int i = 1; i < EDGES.length; i++) if (err < EDGES[i]) return i - 1;
        return EDGES.length - 2;
    }

    // ------------------------------------------------------------------ leren
    /** Leert uit de nieuwste opnames onder deze map (hooguit 240 minuten). */
    static Style learn(Path recordings) throws IOException {
        if (!Files.isDirectory(recordings)) return new Style();
        List<Path> parts;
        try (var files = Files.walk(recordings, 4)) {
            parts = new ArrayList<>(files.filter(f -> f.getFileName().toString().endsWith(".ndjson.gz")).toList());
        }
        parts.sort(Comparator.comparingLong((Path f) -> { try { return Files.getLastModifiedTime(f).toMillis(); } catch (IOException e) { return 0L; } }).reversed());
        if (parts.size() > 240) parts = parts.subList(0, 240);
        var acc = new Acc();
        var sol = new Solutions.Learner();
        // Oudste eerst, zodat gebeurtenissen in volgorde binnenkomen.
        parts = new ArrayList<>(parts); Collections.reverse(parts);
        for (Path f : parts) {
            try (var in = new BufferedReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(f)), StandardCharsets.UTF_8))) {
                acc.newFile(); sol.newFile();
                for (String line; (line = in.readLine()) != null; ) {
                    boolean tik = line.startsWith("{\"t\":\"tik\"");
                    if (!tik && !line.startsWith("{\"t\":\"breek\"") && !line.startsWith("{\"t\":\"plaats\"") && !line.startsWith("{\"t\":\"kubus\"")) continue;
                    JsonObject o;
                    try { o = JsonParser.parseString(line).getAsJsonObject(); } catch (RuntimeException e) { acc.newFile(); continue; }
                    try { if (tik) acc.tick(o); } catch (RuntimeException e) { acc.newFile(); }
                    try { sol.line(o); } catch (RuntimeException e) { sol.newFile(); }
                }
            } catch (EOFException e) { /* deel dat nog geschreven wordt */ }
        }
        var s = acc.result();
        s.oplossingen = sol.result();
        return s;
    }

    private static final class Acc {
        final List<List<Double>> ratios = new ArrayList<>();
        final List<Double> steps = new ArrayList<>(), sides = new ArrayList<>();
        long walk, sprintTicks, sprintGround, jumpCount, ticks;
        int turns;
        long lastN = -10; double lastYaw, lastPitch; boolean lastOnGround;
        final List<double[]> episode = new ArrayList<>(); // {yaw, pitch} na elke tick, eerste = begin
        int calm;
        Acc() { for (int i = 0; i < 9; i++) ratios.add(new ArrayList<>()); }

        void newFile() { finish(); lastN = -10; }
        void tick(JsonObject o) {
            long n = o.get("n").getAsLong();
            int f = o.get("f").getAsInt(), k = o.get("k").getAsInt();
            double yaw = o.get("yaw").getAsDouble(), pitch = o.get("pitch").getAsDouble();
            boolean mine = (f & 2048) == 0 && (f & 512) == 0 && (f & 1024) != 0;
            boolean continuous = n == lastN + 1;
            if (!mine || !continuous) { finish(); }
            else {
                ticks++;
                double dy = wrap(yaw - lastYaw), dp = pitch - lastPitch, speed = Math.hypot(dy, dp);
                if (episode.isEmpty()) { if (speed > 1.0) { episode.add(new double[] { lastYaw, lastPitch }); episode.add(new double[] { yaw, pitch }); calm = 0; } }
                else {
                    episode.add(new double[] { yaw, pitch });
                    if (speed < .3) { if (++calm >= 2) finish(); } else calm = 0;
                }
                boolean ground = (f & 1) != 0, forward = (k & 1) != 0 && (k & 2) == 0;
                if (ground && forward) { walk++; if ((k & 64) != 0 || (f & 8) != 0) sprintTicks++; }
                if ((f & 8) != 0) { if (ground) sprintGround++; if (lastOnGround && !ground && (k & 16) != 0) jumpCount++; }
                lastOnGround = ground;
            }
            lastN = n; lastYaw = yaw; lastPitch = pitch;
        }
        void finish() {
            // Laatste twee rustige ticks horen niet bij de draai.
            int end = episode.size() - Math.min(calm, 2);
            if (end >= 4) {
                double[] target = episode.get(end - 1);
                turns++;
                for (int i = 1; i < end; i++) {
                    double[] a = episode.get(i - 1), b = episode.get(i);
                    double ey = wrap(target[0] - a[0]), ep = target[1] - a[1], err = Math.hypot(ey, ep);
                    if (err < .2) continue;
                    double my = wrap(b[0] - a[0]), mp = b[1] - a[1];
                    double along = (my * ey + mp * ep) / err, side = (my * ep - mp * ey) / err;
                    ratios.get(bin(err)).add(along / err);
                    steps.add(Math.hypot(my, mp));
                    if (Math.abs(along) > .5) sides.add(side / Math.abs(along));
                }
            }
            episode.clear(); calm = 0;
        }
        Style result() {
            finish();
            var s = new Style();
            s.minutes = (int) (ticks / 1200); s.turns = turns;
            for (int i = 0; i < 9; i++) {
                var r = ratios.get(i);
                if (r.size() < 30) continue;
                Collections.sort(r);
                var mid = r.subList(r.size() / 10, r.size() - r.size() / 10); // uitschieters weg
                double mean = mid.stream().mapToDouble(d -> d).average().orElse(s.ratio[i]);
                double sd = Math.sqrt(mid.stream().mapToDouble(d -> (d - mean) * (d - mean)).average().orElse(0));
                s.ratio[i] = Math.max(.08, Math.min(1, mean));
                s.spread[i] = Math.min(1, sd / Math.max(.05, mean));
            }
            if (steps.size() >= 100) {
                Collections.sort(steps);
                s.maxStep = Math.max(5, Math.min(90, steps.get((int) (steps.size() * .95))));
            }
            if (sides.size() >= 100) s.jitter = Math.min(.5, Math.sqrt(sides.stream().mapToDouble(d -> d * d).average().orElse(0)));
            if (walk >= 200) s.sprint = (double) sprintTicks / walk;
            if (sprintGround >= 200) s.jumps = jumpCount * 20.0 / sprintGround;
            s.learned = java.time.Instant.now().toString();
            return s;
        }
    }

    // ------------------------------------------------------------------ opslaan
    static Style read(Path file) {
        try {
            if (Files.isRegularFile(file)) {
                var s = JSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Style.class);
                if (s != null && s.ratio != null && s.ratio.length == 9 && s.spread != null && s.spread.length == 9) return s;
            }
        } catch (IOException | RuntimeException e) { AiSpeler.LOG.warn("Stijl niet ingelezen", e); }
        return null;
    }
    void write(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, JSON.toJson(this), StandardCharsets.UTF_8);
    }
    /** Korte samenvatting voor de chat en de webinterface. */
    Map<String, Object> summary() {
        var m = new LinkedHashMap<String, Object>();
        m.put("geleerd", learned); m.put("minuten", minutes); m.put("draaien", turns);
        m.put("snelheid", Math.round(ratio[5] * 100)); m.put("maxDraai", Math.round(maxStep));
        m.put("sprint", Math.round(sprint * 100)); m.put("springen", Math.round(jumps * 600) / 10.0);
        m.put("oplossingen", solutions().describe());
        return m;
    }
}
