package nl.timon.aispeler;

import java.util.*;
import java.util.regex.*;

/** Meekijken bij een klus: "ik ga al het water in die minihud box weghalen, kijk je mee" of "ik ga die schematic bouwen".
 * De AI kijkt hoe jij het aanpakt: waar je begint, of je van boven naar beneden werkt, of je vliegt, welk gereedschap
 * en welke blokken je gebruikt en hoe snel het gaat. Dat bewaart hij per soort klus, zodat hij die klus daarna op jouw
 * manier doet (en het taalmodel weet hoe jij zoiets aanpakt). */
final class Approach {
    record Intent(String soort, String klus, String selectie) {}
    /** Wat de AI leerde over hoe jij een soort klus doet. */
    record Aanpak(String soort, int keer, double minuten, int gebroken, int geplaatst, Map<String, Integer> blokken, Map<String, Integer> neergezet,
                  Map<String, Integer> gereedschap, int vliegen, String richting, String begin, double perMinuut, String laatst, int laag) {
        String text() {
            var sb = new StringBuilder(soort).append(": ");
            if (!begin.isEmpty()) sb.append("je begint ").append(begin).append(", ");
            if (!richting.isEmpty()) sb.append("werkt ").append(richting).append(", ");
            if (laag > 0) sb.append("in lagen van ").append(laag).append(" hoog, ");
            sb.append(vliegen >= 60 ? "meestal vliegend" : vliegen <= 20 ? "meestal op de grond" : "half vliegend, half op de grond");
            if (!gereedschap.isEmpty()) sb.append(", met ").append(top(gereedschap, 2));
            if (!neergezet.isEmpty()) sb.append(", zet neer: ").append(top(neergezet, 3));
            if (!blokken.isEmpty()) sb.append(", breekt: ").append(top(blokken, 3));
            if (perMinuut > 0) sb.append(String.format(Locale.ROOT, ", %.0f blokken per minuut", perMinuut));
            return sb.append(" (").append(keer).append("x gezien)").toString();
        }
    }

    private static final Pattern GO = Pattern.compile("(?i)^(?:ik ga|ik wil|ik moet|ik begin)(?: nu| even| zo| zelf| eerst)*(?: met)? (.+?)"
        + "(?:[,.;!]?\\s*(?:kijk(?:t)?\\s+(?:je|jij|u)?\\s*(?:even\\s+)?mee|let\\s+(?:je\\s+|even\\s+)*op|onthoud\\s+(?:hoe|het|dat).*|leer\\s+(?:ervan|hoe).*))?[?.!\\s]*$");

    /** "ik ga al het water weghalen in die minihud box" → soort "water weghalen", selectie "minihud". Geen "naar" (dat is meekijken naar een plek). */
    /** "kijk je mee hoe ik deze minihud box uitmijn", "let op hoe ik ...": eerst het meekijken, dan de klus. */
    private static final Pattern LEAD = Pattern.compile("(?i)^(?:kan je |wil je |kun je )?(?:kijk(?:t)?\\s+(?:je\\s+|jij\\s+|u\\s+)?(?:even\\s+|nu\\s+)*mee|let\\s+(?:je\\s+|even\\s+)*op|leer|onthoud)[,:]?\\s+(?:hoe|terwijl|als|wanneer|want|dan|wat)?\\s*ik\\s+(?:nu\\s+|even\\s+|zo\\s+)*(.+?)[?.!\\s]*$");
    /** Vraag je in wat voor woorden dan ook om mee te kijken? ("kijk je mee", "meekijken", "let op hoe ik", "volg me") */
    static boolean watching(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        return t.matches(".*\\b(kijk\\w*(\\s+\\S+){0,3}\\s+mee|mee\\s*kijk\\w*|let(\\s+\\S+){0,2}\\s+op\\s+(hoe|wat)|kijk\\s+(eens\\s+|even\\s+)*(hoe|wat)\\s+ik|volg\\s+(me|mij)|leer\\s+(van|hoe)\\s+(mij|me|ik))\\b.*");
    }
    /** Wat je gaat doen, zonder de meekijk-woorden: "kijk mee, ik ga hier wat bouwen" → "hier wat bouwen". */
    static String watchTopic(String text) {
        String t = text.toLowerCase(Locale.ROOT).replaceAll("(?i)\\b(kan|wil|kun)\\s+je\\b|\\bkijk\\w*(\\s+(je|jij|u|even|nu|eens))*\\s+mee\\b|\\bmee\\s*kijk\\w*|\\blet(\\s+(je|even))*\\s+op\\b|\\bvolg\\s+(me|mij)\\b|\\bleer\\s+van\\s+(mij|me)\\b", " ");
        t = t.replaceAll("^[\\s,.:;!?]*(hoe|wat|terwijl|als|want|dan)?\\s*(ik\\s+(ga|wil|moet|nu|even|zo)?\\s*)?", "").replaceAll("[\\s,.;:!?]+$", "").strip();
        return t.length() > 80 ? t.substring(0, 80) : t;
    }
    static Intent parse(String text) {
        var lead = LEAD.matcher(text.strip());
        var m = lead.matches() ? lead : GO.matcher(text.strip());
        if (!m.matches()) return null;
        String klus = m.group(1).strip().toLowerCase(Locale.ROOT).replaceAll("[,.;!?]+$", "");
        if (klus.startsWith("naar ") || klus.isEmpty() || klus.length() > 120) return null;
        if (klus.matches(".*\\b(je|jij|u|jou)\\b.*")) return null; // "ik wil dat je ..." is een opdracht aan de AI, geen klus van jou
        String soort = soort(klus);
        if (soort == null) return null;
        String sel = klus.matches(".*\\b(minihud|mini hud|box)\\b.*") ? "minihud" : klus.matches(".*\\b(litematica|schematic|schema|selectie)\\b.*") ? "litematica"
            : klus.matches(".*\\b(markering|hoeken)\\b.*") ? "markering" : "";
        return new Intent(soort, klus, sel);
    }
    static String soort(String klus) {
        String k = klus.toLowerCase(Locale.ROOT);
        if (k.matches(".*\\b(water|lava)\\b.*") && k.matches(".*\\b(weg\\w*|leeg\\w*|droog\\w*|dicht\\w*|eruit|uit)\\b.*")) return k.contains("lava") ? "lava weghalen" : "water weghalen";
        if (k.matches(".*\\b(bouw\\w*|build\\w*|schematic|neerzetten|maken)\\b.*")) return "bouwen";
        if (k.matches(".*\\b(mine\\w*|mijn\\w*|graaf|graven|uitgraven|afgraven|uithakken|hakken|leeghalen|uitmijnen|dig\\w*)\\b.*")) return k.matches(".*\\b(boom|bomen|hout|stammen)\\b.*") ? "hout hakken" : "minen";
        if (k.matches(".*\\b(farm\\w*|oogst\\w*|plant\\w*|zaai\\w*)\\b.*")) return "farmen";
        if (k.matches(".*\\b(sorteer\\w*|opruim\\w*|kisten)\\b.*")) return "opruimen";
        if (k.matches(".*\\b(terraform\\w*|egaliseer\\w*|vlak\\w*|ophogen|opvullen|vullen)\\b.*")) return "terrein vlakmaken";
        return null;
    }

    // ------------------------------------------------------------------ meekijken
    final Intent intent;
    final int[] box; // x1 y1 z1 x2 y2 z2 of null
    final long started;
    private long lastAction;
    private final List<int[]> breaks = new ArrayList<>(), places = new ArrayList<>(); // x y z
    private final Map<String, Integer> broken = new HashMap<>(), placed = new HashMap<>(), tools = new HashMap<>();
    private int samples, flying, fills;
    /** Alles wat je deed, op volgorde: {soort, x, y, z, blok} met soort b(reken), p(laatsen), g(ebruiken). */
    private final List<Object[]> events = new ArrayList<>();

    /** intent null = altijd meekijken zonder aankondiging; de soort klus volgt dan uit wat je deed. */
    Approach(Intent intent, int[] box, long now) { this.intent = intent; this.box = box; started = lastAction = now; }

    boolean inBox(int x, int y, int z) {
        return box == null || x >= box[0] - 2 && x <= box[3] + 2 && y >= box[1] - 2 && y <= box[4] + 2 && z >= box[2] - 2 && z <= box[5] + 2;
    }
    void broke(int x, int y, int z, String block, String tool, long now) {
        if (!inBox(x, y, z) || breaks.size() > 20_000) return;
        breaks.add(new int[] { x, y, z }); broken.merge(block, 1, Integer::sum);
        if (events.size() < 5000) events.add(new Object[] { 'b', x, y, z, block });
        if (!tool.isEmpty()) tools.merge(tool, 1, Integer::sum);
        lastAction = now;
    }
    void placed(int x, int y, int z, String block, boolean intoFluid, long now) {
        if (!inBox(x, y, z) || places.size() > 20_000) return;
        places.add(new int[] { x, y, z }); placed.merge(block, 1, Integer::sum);
        if (events.size() < 5000) events.add(new Object[] { 'p', x, y, z, block });
        if (intoFluid) fills++;
        lastAction = now;
    }
    /** Zonder aankondiging: wat voor klus was dit? (null = te weinig of niet herkenbaar) */
    String classify() {
        if (intent != null && !intent.soort().isEmpty()) return intent.soort();
        if (actions() < (intent != null ? 6 : 30)) return null;
        int logs = 0;
        for (var e : broken.entrySet()) if (Labeler.isLog(e.getKey())) logs += e.getValue();
        if (fills >= 10 && fills * 2 >= places.size()) return "water weghalen";
        if (breaks.size() >= 16 && logs * 10 >= breaks.size() * 6) return "hout hakken";
        if (places.size() >= 30 && places.size() > breaks.size() * 2) return "bouwen";
        if (breaks.size() >= 30) return "minen";
        return null;
    }
    /** Rechtsklik op een blok zonder iets neer te zetten (deur, knop, oven, kist...). */
    void used(int x, int y, int z, String block, long now) {
        if (!inBox(x, y, z) || events.size() >= 5000) return;
        events.add(new Object[] { 'g', x, y, z, block }); lastAction = now;
    }
    /** Wat je voordeed als stappen die de AI zelf kan uitvoeren: een reeks breken wordt één keer graven over dat
     * gebied (met dat blok als het steeds hetzelfde was), neerzetten en rechtsklikken blijven losse stappen, en tussen
     * plekken ver uit elkaar gaat hij erheen. Hooguit 40 stappen. */
    com.google.gson.JsonArray demo() {
        var out = new com.google.gson.JsonArray();
        int i = 0; int[] last = null;
        while (i < events.size() && out.size() < 40) {
            var e = events.get(i);
            int x = (int) e[1], y = (int) e[2], z = (int) e[3];
            if (last != null && Math.abs(x - last[0]) + Math.abs(z - last[2]) > 12) out.add(step("ga_naar", "doel", x, y, z));
            if ((char) e[0] == 'b') {
                int j = i; int x1 = x, y1 = y, z1 = z, x2 = x, y2 = y, z2 = z; var types = new HashSet<String>();
                while (j < events.size() && (char) events.get(j)[0] == 'b') {
                    var f = events.get(j); int fx = (int) f[1], fy = (int) f[2], fz = (int) f[3];
                    if (Math.max(Math.max(Math.abs(fx - x), Math.abs(fz - z)), Math.abs(fy - y)) > 32) break;
                    x1 = Math.min(x1, fx); y1 = Math.min(y1, fy); z1 = Math.min(z1, fz); x2 = Math.max(x2, fx); y2 = Math.max(y2, fy); z2 = Math.max(z2, fz);
                    types.add((String) f[4]); j++;
                }
                if (j - i >= 4) {
                    var o = new com.google.gson.JsonObject(); o.addProperty("actie", "graaf_gebied");
                    o.add("van", arr(x1, y1, z1)); o.add("tot", arr(x2, y2, z2));
                    o.addProperty("blok", types.size() == 1 ? types.iterator().next().replace("minecraft:", "") : "alles");
                    out.add(o);
                } else for (int k = i; k < j; k++) { var f = events.get(k); out.add(step("breek_blok", "pos", (int) f[1], (int) f[2], (int) f[3])); }
                var f = events.get(j - 1); last = new int[] { (int) f[1], (int) f[2], (int) f[3] }; i = j;
                continue;
            }
            var o = step((char) e[0] == 'p' ? "plaats_blok" : "gebruik_blok", "pos", x, y, z);
            if ((char) e[0] == 'p') o.addProperty("item", ((String) e[4]).replace("minecraft:", ""));
            out.add(o); last = new int[] { x, y, z }; i++;
        }
        return out;
    }
    private static com.google.gson.JsonObject step(String actie, String key, int x, int y, int z) {
        var o = new com.google.gson.JsonObject(); o.addProperty("actie", actie); o.add(key, arr(x, y, z)); return o;
    }
    private static com.google.gson.JsonArray arr(int x, int y, int z) { var a = new com.google.gson.JsonArray(); a.add(x); a.add(y); a.add(z); return a; }
    void sample(boolean fly) { samples++; if (fly) flying++; }
    /** Drie minuten niets gedaan na het begin, of twee uur bezig: dan is de klus voorbij. */
    boolean idle(long now) { return now - lastAction > 3 * 60_000L && !(breaks.isEmpty() && places.isEmpty() && now - started < 10 * 60_000L) || now - started > 2 * 3600_000L; }
    int actions() { return breaks.size() + places.size(); }

    /** Wat er gezien is, samengevoegd met wat al bekend was over deze soort klus. */
    Aanpak finish(Aanpak old, long now) {
        String soort = classify();
        if (soort == null) return old;
        var all = new ArrayList<int[]>(); all.addAll(breaks); all.addAll(places);
        double min = Math.max(.1, (Math.min(now, lastAction + 5000) - started) / 60000.0);
        String richting = direction(breaks.isEmpty() ? places : breaks, soort.equals("bouwen"));
        String begin = start(all, box);
        int fly = samples == 0 ? 0 : 100 * flying / samples;
        var a = new Aanpak(soort, 1, min, breaks.size(), places.size(), broken, placed, tools, fly, richting, begin, actions() / min, intent == null ? "(zelf gezien, zonder aankondiging)" : intent.klus(), layer(breaks));
        if (old == null) return a;
        int k = old.keer();
        return new Aanpak(a.soort(), k + 1, old.minuten() + a.minuten(), old.gebroken() + a.gebroken(), old.geplaatst() + a.geplaatst(),
            merge(old.blokken(), a.blokken()), merge(old.neergezet(), a.neergezet()), merge(old.gereedschap(), a.gereedschap()),
            (old.vliegen() * k + a.vliegen()) / (k + 1), a.richting().isEmpty() ? old.richting() : a.richting(), a.begin().isEmpty() ? old.begin() : a.begin(),
            (old.perMinuut() * k + a.perMinuut()) / (k + 1), a.laatst(), a.laag() == 0 ? old.laag() : old.laag() == 0 ? a.laag() : Math.round((old.laag() * k + a.laag()) / (float) (k + 1)));
    }

    /** Hoe dik de lagen zijn waarin je mijnt: per 16 blokken na elkaar het hoogteverschil, daarvan de mediaan (1 tot 6), of 0 als er te weinig is. */
    static int layer(List<int[]> l) {
        if (l.size() < 16) return 0;
        var h = new ArrayList<Integer>();
        for (int i = 0; i + 16 <= l.size(); i += 16) {
            int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
            for (int j = i; j < i + 16; j++) { lo = Math.min(lo, l.get(j)[1]); hi = Math.max(hi, l.get(j)[1]); }
            h.add(hi - lo + 1);
        }
        java.util.Collections.sort(h);
        return Math.max(1, Math.min(6, h.get(h.size() / 2)));
    }
    /** Werk je van boven naar beneden, van onder naar boven of in één laag? (helling van de hoogte over de tijd) */
    static String direction(List<int[]> l, boolean building) {
        if (l.size() < 6) return "";
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (var p : l) { lo = Math.min(lo, p[1]); hi = Math.max(hi, p[1]); }
        if (hi - lo < 2) return "in één laag";
        double n = l.size(), mx = (n - 1) / 2, my = 0;
        for (var p : l) my += p[1];
        my /= n;
        double cov = 0, vx = 0;
        for (int i = 0; i < n; i++) { cov += (i - mx) * (l.get(i)[1] - my); vx += (i - mx) * (i - mx); }
        double slope = cov / vx * n / (hi - lo); // genormaliseerd: -1 = netjes van boven naar beneden
        if (slope < -.4) return "van boven naar beneden";
        if (slope > .4) return "van onder naar boven";
        return building ? "kriskras door het bouwwerk" : "kriskras, niet laag voor laag";
    }
    /** Waar je begon, ten opzichte van het gebied: "bovenaan aan de noordkant". */
    static String start(List<int[]> l, int[] box) {
        if (l.size() < 4) return "";
        int n = Math.min(10, l.size());
        double x = 0, y = 0, z = 0;
        for (int i = 0; i < n; i++) { x += l.get(i)[0]; y += l.get(i)[1]; z += l.get(i)[2]; }
        x /= n; y /= n; z /= n;
        double x1, y1, z1, x2, y2, z2;
        if (box != null) { x1 = box[0]; y1 = box[1]; z1 = box[2]; x2 = box[3]; y2 = box[4]; z2 = box[5]; }
        else {
            x1 = y1 = z1 = Double.MAX_VALUE; x2 = y2 = z2 = -Double.MAX_VALUE;
            for (var p : l) { x1 = Math.min(x1, p[0]); y1 = Math.min(y1, p[1]); z1 = Math.min(z1, p[2]); x2 = Math.max(x2, p[0]); y2 = Math.max(y2, p[1]); z2 = Math.max(z2, p[2]); }
        }
        double fy = y2 > y1 ? (y - y1) / (y2 - y1) : .5, fx = x2 > x1 ? (x - x1) / (x2 - x1) - .5 : 0, fz = z2 > z1 ? (z - z1) / (z2 - z1) - .5 : 0;
        String h = fy > .66 ? "bovenaan" : fy < .33 ? "onderaan" : "halverwege de hoogte";
        String side = "";
        if (Math.abs(fx) > .2 || Math.abs(fz) > .2) {
            String ns = fz < -.2 ? "noord" : fz > .2 ? "zuid" : "", ew = fx > .2 ? "oost" : fx < -.2 ? "west" : "";
            side = " aan de " + (ns.isEmpty() ? ew : ew.isEmpty() ? ns : ns + ew) + "kant";
        } else side = " in het midden";
        return h + side;
    }
    /** Het blok dat je het meest neerzette (bijvoorbeeld om water mee dicht te maken), of null. */
    static String mostPlaced(Aanpak a) {
        if (a == null) return null;
        return a.neergezet().entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }
    private static Map<String, Integer> merge(Map<String, Integer> a, Map<String, Integer> b) {
        var m = new HashMap<>(a); b.forEach((k, v) -> m.merge(k, v, Integer::sum));
        if (m.size() > 24) { var keep = m.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(24).toList(); m.clear(); keep.forEach(e -> m.put(e.getKey(), e.getValue())); }
        return m;
    }
    static String top(Map<String, Integer> m, int n) {
        return String.join(", ", m.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(n)
            .map(e -> e.getKey().replace("minecraft:", "").replace('_', ' ')).toList());
    }
}
