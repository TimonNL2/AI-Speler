package nl.timon.aispeler;

import com.google.gson.JsonObject;
import java.util.*;

/** Hoe jij lastige situaties oplost, geleerd uit je eigen opnames (niet de stukken waarin de AI speelde):
 * lava of water dat vrijkomt als je een blok breekt (dichtmaken met een blok, weglopen of niets doen) en vallend
 * grind of zand (doorhakken of een fakkel eronder). De AI doet het daarna net zo, en het taalmodel krijgt het als
 * voorbeeld als het moet meedenken. */
final class Solutions {
    /** Per situatie ("lava", "water", "grind") hoe vaak je wat deed ("dichtmaken", "weglopen", "niets", "doorhakken", "fakkel"). */
    final Map<String, Map<String, Integer>> counts = new TreeMap<>();
    /** Blokken waarmee je dichtmaakt, met aantallen. */
    final Map<String, Integer> fillers = new TreeMap<>();

    /** Wat je het vaakst doet in deze situatie, of de standaard als er (bijna) niets geleerd is. */
    String choice(String situation, String fallback) {
        var m = counts.get(situation);
        if (m == null || m.values().stream().mapToInt(i -> i).sum() < 3) return fallback;
        return m.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey();
    }
    /** Jouw dichtmaakblokken, meest gebruikt eerst. */
    List<String> fillerOrder() {
        var l = new ArrayList<>(fillers.entrySet());
        l.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
        return l.stream().map(Map.Entry::getKey).toList();
    }
    /** Eén regel voor het taalmodel. */
    String describe() {
        if (counts.isEmpty()) return "";
        var parts = new ArrayList<String>();
        for (var e : counts.entrySet()) {
            var l = new ArrayList<>(e.getValue().entrySet());
            l.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
            parts.add("bij " + e.getKey() + ": " + String.join(", ", l.stream().map(x -> x.getKey() + " " + x.getValue() + "x").toList()));
        }
        var f = fillerOrder();
        return String.join("; ", parts) + (f.isEmpty() ? "" : "; dichtmaken met " + String.join(", ", f.stream().limit(3).map(s -> s.replace("minecraft:", "")).toList()));
    }

    // ------------------------------------------------------------------ leren
    /** Leest de gebeurtenissen van één opname in volgorde. */
    static final class Learner {
        final Solutions out = new Solutions();
        private long lastBreak = -1000; private double[] breakPos;
        private int lava = -1, water = -1;
        private Open open;
        private record Open(String what, long n, double[] pos) {}
        private long gravelAt = -1000; private int gx, gz;
        private double[] feet;

        void newFile() { finishOpen(); lava = water = -1; lastBreak = -1000; gravelAt = -1000; feet = null; }
        void line(JsonObject o) {
            String t = o.get("t").getAsString();
            long n = o.has("n") ? o.get("n").getAsLong() : 0;
            boolean ai = o.has("ai") && o.get("ai").getAsBoolean();
            if (open != null && n - open.n > 80) finishOpen();
            switch (t) {
                case "tik" -> {
                    if (o.has("pos")) feet = pos(o, "pos");
                    if ((o.get("f").getAsInt() & 2048) != 0) { open = null; gravelAt = -1000; } // AI speelde
                    if (open != null && feet != null && dist(feet, open.pos) > 2.5) count(open.what, "weglopen");
                }
                case "breek" -> {
                    if (ai) return;
                    String blok = o.get("blok").getAsString();
                    lastBreak = n; breakPos = pos(o, "pos");
                    if (gravity(blok)) {
                        if (n - gravelAt <= 60 && (int) Math.floor(breakPos[0]) == gx && (int) Math.floor(breakPos[2]) == gz) { count("grind", "doorhakken"); gravelAt = -1000; }
                        else { gravelAt = n; gx = (int) Math.floor(breakPos[0]); gz = (int) Math.floor(breakPos[2]); }
                    }
                }
                case "plaats" -> {
                    if (ai) return;
                    String blok = o.get("blok").getAsString(), item = o.has("item") ? o.get("item").getAsString() : blok;
                    if (open != null) { count(open.what, "dichtmaken"); if (!blok.contains("torch")) out.fillers.merge(item, 1, Integer::sum); }
                    else if (blok.contains("torch") && n - gravelAt <= 60) { count("grind", "fakkel"); gravelAt = -1000; }
                }
                case "kubus" -> {
                    int l = o.get("lava").getAsInt(), w = o.get("water").getAsInt();
                    if (open == null && n - lastBreak <= 15 && feet != null) {
                        if (lava >= 0 && l > lava) open = new Open("lava", n, feet.clone());
                        else if (water >= 0 && w > water) open = new Open("water", n, feet.clone());
                    }
                    lava = l; water = w;
                }
                default -> {}
            }
        }
        private void count(String what, String how) {
            out.counts.computeIfAbsent(what, k -> new TreeMap<>()).merge(how, 1, Integer::sum);
            if (open != null && open.what.equals(what)) open = null;
        }
        private void finishOpen() { if (open != null) { var w = open.what; open = null; out.counts.computeIfAbsent(w, k -> new TreeMap<>()).merge("niets", 1, Integer::sum); } }
        Solutions result() { finishOpen(); return out; }
        private static double[] pos(JsonObject o, String k) {
            var a = o.getAsJsonArray(k);
            return new double[] { a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble() };
        }
        private static double dist(double[] a, double[] b) { return Math.sqrt(Math.pow(a[0] - b[0], 2) + Math.pow(a[1] - b[1], 2) + Math.pow(a[2] - b[2], 2)); }
    }
    static boolean gravity(String id) {
        return id.endsWith("gravel") || id.endsWith(":sand") || id.endsWith("red_sand") || id.endsWith("concrete_powder") || id.endsWith("suspicious_sand");
    }
}
