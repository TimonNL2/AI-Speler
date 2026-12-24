package nl.timon.aispeler;

import java.util.*;
import java.util.regex.*;

/** Meekijken: je zegt "ik ga nu naar de xp farm voor mijn tools, kijk je mee?" en de AI volgt je. Hij onthoudt de weg
 * die je neemt, herkent dat je er bent (je blijft even op één plek staan) en kijkt dan wat je daar doet en wat het
 * oplevert. Daarna kent hij de plek onder die naam, met jouw houding, kijkrichting, weg en waarvoor hij dient. */
final class Escort {
    record Intent(String name, String doel, String effect) {}
    record Result(String name, String doel, String dim, double x, double y, double z, float yaw, float pitch, String pose,
                  String actie, String effect, Map<String, List<int[]>> trail) {}

    private static final Pattern GO = Pattern.compile(
        "(?i)^(?:ik ga|ik vlieg|ik loop|ik ben op weg)(?: nu| even| zo)* naar (?:de |het |mijn |die |dat |m'n )?(.+?)"
        + "(?:\\s+(?:voor|om|want)\\s+(.+?))?"
        + "(?:[,.;!]?\\s*(?:kijk(?:t)?\\s+(?:je|jij|u)?\\s*(?:even\\s+)?mee|let\\s+(?:je\\s+|even\\s+)*op|onthoud\\s+(?:het|dat|de weg)|volg\\s+(?:me|mij)).*)?[?.!\\s]*$");

    /** "ik ga nu naar de xp farm voor mijn tools kijk je mee" → naam "xp farm", doel "mijn tools", effect "xp". */
    static Intent parse(String text) {
        var m = GO.matcher(text.strip());
        if (!m.matches()) return null;
        String name = m.group(1).replaceAll("(?i)\\s+(kijk|let|onthoud|volg)\\b.*$", "").replaceAll("[,.;!?]+$", "").strip().toLowerCase(Locale.ROOT);
        if (name.matches("(?:(?:mijn|m'n|me|het|de)\\s+)?(?:bed|slapen|werk|school|huis|buiten|binnen|wc|toilet|douche|boven|beneden|winkel|stad|sport\\w*|training)(?:\\s+(?:toe|nu|zo|straks|even|ff))?")) return null; // buiten het spel
        String doel = m.group(2) == null ? "" : m.group(2).replaceAll("(?i)[,.;]?\\s*(kijk|let op|onthoud|volg)\\b.*$", "").strip().toLowerCase(Locale.ROOT);
        if (name.isEmpty() || name.length() > 28 || !name.matches("[\\p{L}0-9 _.-]+")) return null;
        String all = (name + " " + doel);
        String effect = all.matches(".*\\b(tools?|gereedschap\\w*|repar\\w*|mending|xp|exp|ervaring|levels?|pickaxe|zwaard|sword|bijl|axe|armor|harnas)\\b.*") ? "xp" : "";
        return new Intent(name, doel, effect);
    }
    /** "om ijzer te halen" → "ijzer"; "voor hout" → "hout". */
    static String goods(String doel) {
        var m = Pattern.compile("(?i)^(?:om\\s+)?(?:wat\\s+|een\\s+|een paar\\s+|nog\\s+)?(.+?)(?:\\s+te\\s+(?:halen|farmen|pakken|krijgen|maken))?$").matcher(doel.strip());
        return m.matches() ? m.group(1).replaceAll("^(mijn|m'n)\\s+", "") : doel;
    }

    enum Phase { ONDERWEG, ER, KLAAR }
    final Intent intent;
    final String dim0;
    private final double sx, sz;
    private final long started;
    private Phase phase = Phase.ONDERWEG;
    private final Deque<Effects.Sample> recent = new ArrayDeque<>();
    private final List<Effects.Sample> there = new ArrayList<>();
    private final Map<String, List<int[]>> trail = new LinkedHashMap<>();
    private int[] lastCell; private String lastDim; private int cells, segment;
    private double cx, cy, cz;
    private boolean moved;

    Escort(Intent intent, String dim, double x, double z, long now) { this.intent = intent; this.dim0 = dim; sx = x; sz = z; started = now; }
    Phase phase() { return phase; }
    Map<String, List<int[]>> trail() { return trail; }

    /** Elke tick: de weg die je neemt (blok voor blok, met of je vloog), per stuk in één dimensie ("dim#n"; door een portal begint een nieuw stuk). */
    void step(String dim, int x, int y, int z, boolean fly) {
        if (phase != Phase.ONDERWEG || cells >= 6000) return;
        if (dim.equals(lastDim) && lastCell[0] == x && lastCell[1] == y && lastCell[2] == z) return;
        if (!dim.equals(lastDim)) segment++;
        lastCell = new int[] { x, y, z, fly ? 1 : 0 }; lastDim = dim;
        trail.computeIfAbsent(dim + "#" + segment, k -> new ArrayList<>()).add(lastCell); cells++;
    }
    /** "ik ben er" / "hier": vanaf nu ben je op de plek. */
    void arrive() { if (phase == Phase.ONDERWEG) { phase = Phase.ER; there.addAll(recent.isEmpty() ? List.of() : List.of(recent.peekLast())); center(); } }

    /** Eén meting per seconde. Geeft het resultaat zodra je klaar bent (je loopt weg of het duurt lang genoeg), anders null. */
    Result add(Effects.Sample s, long now) {
        if (phase == Phase.KLAAR) return null;
        if (Math.hypot(s.x() - sx, s.z() - sz) > 6) moved = true;
        if (phase == Phase.ONDERWEG) {
            recent.addLast(s);
            while (recent.size() > 8) recent.removeFirst();
            if (recent.size() == 8 && (moved || now - started > 20_000) && still(recent, 2.0)) {
                phase = Phase.ER; there.addAll(recent); center();
            }
            return null;
        }
        there.add(s);
        boolean left = !s.dim().equals(dim(there)) || Math.hypot(Math.hypot(s.x() - cx, s.y() - cy), s.z() - cz) > 5;
        if (left) there.removeLast();
        else if (!s.screen() && Math.hypot(Math.hypot(s.x() - cx, s.y() - cy), s.z() - cz) < 2.5) center();
        if (left || there.size() >= 120) return finish();
        return null;
    }
    /** "klaar": nu afronden met wat er gezien is. */
    Result finish() {
        if (phase == Phase.KLAAR || there.isEmpty()) { phase = Phase.KLAAR; return null; }
        phase = Phase.KLAAR;
        var first = there.getFirst(); var last = there.getLast();
        String effect = intent.effect();
        if (last.xp() - first.xp() >= 10) effect = "xp";
        else {
            String best = null; int bg = 7;
            for (var e : last.items().entrySet()) { int g = e.getValue() - first.items().getOrDefault(e.getKey(), 0); if (g > bg) { bg = g; best = e.getKey(); } }
            if (best != null) effect = "item:" + best;
        }
        int attacks = last.attacks() - first.attacks(), uses = last.uses() - first.uses();
        String actie = attacks >= 3 ? "aanvallen" : uses >= 3 ? "gebruiken" : "staan";
        var poses = new HashMap<String, Integer>();
        double cs = 0, sn = 0, pitch = 0; int n = 0;
        for (var w : there) {
            if (w.screen() || Math.hypot(Math.hypot(w.x() - cx, w.y() - cy), w.z() - cz) > 2.5) continue;
            poses.merge(w.pose(), 1, Integer::sum);
            cs += Math.cos(Math.toRadians(w.yaw())); sn += Math.sin(Math.toRadians(w.yaw())); pitch += w.pitch(); n++;
        }
        if (n == 0) { n = 1; cs = Math.cos(Math.toRadians(last.yaw())); sn = Math.sin(Math.toRadians(last.yaw())); pitch = last.pitch(); poses.put(last.pose(), 1); }
        String pose = poses.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey();
        return new Result(intent.name(), intent.doel(), dim(there), cx, cy, cz, (float) Math.toDegrees(Math.atan2(sn, cs)), (float) (pitch / n), pose, actie, effect, trail);
    }
    boolean expired(long now) { return phase == Phase.ONDERWEG && now - started > 20 * 60_000L; }

    private static String dim(List<Effects.Sample> l) { return l.getFirst().dim(); }
    private void center() {
        // Waar je het meest stond: het gemiddelde van de laatste metingen zonder scherm.
        double x = 0, y = 0, z = 0; int n = 0;
        var src = there.size() > 10 ? there.subList(there.size() - 10, there.size()) : there;
        for (var w : src) if (!w.screen()) { x += w.x(); y += w.y(); z += w.z(); n++; }
        if (n == 0) { var w = src.getLast(); x = w.x(); y = w.y(); z = w.z(); n = 1; }
        cx = x / n; cy = y / n; cz = z / n;
    }
    static boolean still(Collection<Effects.Sample> l, double within) {
        Effects.Sample f = null;
        for (var w : l) {
            if (f == null) { f = w; continue; }
            if (!w.dim().equals(f.dim()) || Math.hypot(Math.hypot(w.x() - f.x(), w.y() - f.y()), w.z() - f.z()) > within) return false;
        }
        return true;
    }
}
