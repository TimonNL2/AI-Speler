package nl.timon.aispeler;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Blijvend geheugen per server of singleplayerwereld. Alles is een aanwijzing: wat hier staat wordt ter plekke
 * opnieuw gecontroleerd, omdat andere spelers dingen kunnen veranderen. Zuiver Java, zodat het zonder Minecraft te testen is. */
final class Memory {
    static final int MAX_PLACES = 64, MAX_CHESTS = 20000, MAX_CHUNKS = 40000, MAX_CELLS = 40000, MAX_PORTALS = 64;
    /** Na zoveel ticks (30 minuten) in één cel stelt de AI voor om de plek een naam te geven. */
    static final int FREQUENT = 36000;
    private static final Gson JSON = new GsonBuilder().disableHtmlEscaping().create();

    record Place(String dim, int x, int y, int z, long saved) {}
    record Chest(String dim, int x, int y, int z, String type, Map<String, Integer> items, long seen) {}
    record Chunk(String dim, int cx, int cz, String ground, int water, int lava, int trees, Map<String, Integer> ores, int top, long seen) {}
    record Portal(String fromDim, int fx, int fy, int fz, String toDim, int tx, int ty, int tz, long seen) {}

    static final class Data {
        int versie = 1;
        Map<String, Place> plekken = new TreeMap<>();
        /** Vindplaatsen die de bot zelf onthield (stone, deepslate, ...): los van jouw plekken, zodat die lijst niet volloopt (1-1: 46 ritten afgebroken). */
        Map<String, Place> vindplaatsen = new TreeMap<>();
        Map<String, Chest> kisten = new LinkedHashMap<>();
        /** Per kist wat er met enchants in ligt: "diamond_shovel [unbreaking 3]", met @ ervoor als het in een shulker zit. */
        Map<String, List<String>> enchants = new TreeMap<>();
        /** Per dimensie de hoek en vorm van de eigen opslag van de bot (x, y, z, kisten per rij, rijen). */
        Map<String, int[]> eigenOpslag = new TreeMap<>();
        /** Per dimensie de naam van de plek die nu je base is ("dit is mijn nieuwe base"). Leeg: afgeleid uit de plekken. */
        Map<String, String> thuis = new TreeMap<>();
        /** Mijn weg omlaag onder de grond, per speler (zie Crumbs). */
        Map<String, List<int[]>> spoor = new TreeMap<>();
        /** Vuur dat niet uitging of waar ik in brand vloog, per dimensie: x, y, z, straal, dag (zie Resources.Dig). */
        Map<String, List<int[]>> vuur = new TreeMap<>();
        /** Gear die de bot voor zichzelf maakte, per speler (soort + enchants → aantal): telt mee in een volgende opdracht. */
        Map<String, Map<String, Integer>> eigenGear = new TreeMap<>();
        Map<String, Chunk> chunks = new LinkedHashMap<>();
        /** Ticks per cel van 16 bij 16 blokken: laat zien waar je vaak bent en welke routes je loopt. */
        Map<String, Integer> cellen = new LinkedHashMap<>();
        List<Portal> portalen = new ArrayList<>();
        Set<String> voorgesteld = new TreeSet<>();
        /** Machines (invoer- en uitvoerkist) die de AI zelf afleidde uit wat jij erin stopte en eruit haalde. */
        List<Machines.Link> machines = new ArrayList<>();
        /** Precieze plekken (farms): positie, houding, kijkrichting, wat je daar doet en wat het oplevert. */
        Map<String, Spot> spots = new TreeMap<>();
        /** Wegen die je liep terwijl de AI meekeek ("ik ga naar de xp farm, kijk je mee"), per bestemming de laatste. */
        Map<String, Trail> paden = new TreeMap<>();
        /** Waarvoor een plek dient, in jouw woorden ("mijn tools repareren", "ijzer halen"). */
        Map<String, String> doelen = new TreeMap<>();
        /** Hoe jij een soort klus aanpakt (minen, water weghalen, bouwen...), geleerd door mee te kijken. */
        Map<String, Approach.Aanpak> aanpak = new TreeMap<>();
        /** Eigen vaardigheden: wat de AI zelf uitvond en wat lukte (doel → stappen), om later opnieuw te gebruiken. */
        Map<String, Skill> vaardigheden = new TreeMap<>();
        /** Wat je hem in gewone taal uitlegde ("in die kist zitten mijn bouwblokken", "nooit silk touch op netherrack"). */
        List<String> uitleg = new ArrayList<>();
        /** Wat de speler met een video leerde. */
        Map<String, VideoLes.Les> lessen = new TreeMap<>();
        /** Hoe ver rond een plek "niet aanraken ..." hij overal van afblijft (blokken), als dat niet 48 is. */
        Map<String, Integer> stralen = new TreeMap<>();
        /** De seed van deze wereld, als de speler die noemde. Blijft op de pc. */
        Long seed;
        /** Waarvoor een kist is, ingesteld met de knop in het kistmenu. Niet ingesteld = opslag. */
        Map<String, String> labels = new TreeMap<>();
        /** Labels van shulkers die je in het shulkermenu gaf, op kleur + inhoud, zodat het label meegaat als je hem oppakt. */
        Map<String, String> shulkerLabels = new LinkedHashMap<>();
        /** Elke shulker met een eigen ID en waar hij nu is (zie Shulkers). */
        Map<String, Shulkers.Rec> shulkers = new LinkedHashMap<>();
        /** Shulkers (ID) waar de AI niet aan mag komen. */
        Set<String> shulkerNiet = new TreeSet<>();
        /** Shulkers (ID) die de AI als pakket voor een opdracht vulde: geen voorraad voor een volgende opdracht. */
        Set<String> pakketten = new TreeSet<>();
        /** Pakket-shulker (ID) → naam van de schematic waarvoor hij gevuld is (om een onafgemaakte opdracht te hervatten). */
        Map<String, String> pakketVan = new TreeMap<>();
        /** Kisten met lava of vuur ernaast: ook van ver weg en na een herstart niet heen. */
        Set<String> heet = new TreeSet<>();
        /** Labels van kisten waar ik resultaten in leg ("ai test"): daar haal ik voor een volgende opdracht niets uit. */
        Set<String> doelLabels = new TreeSet<>();
        /** Kistlabels waarvan de speler zei dat ik eraf moet blijven. Iets anders dan doelLabels: dat zijn kisten die ik zelf vulde. */
        Set<String> blijfAf = new TreeSet<>();
        /** Hoogste shulkernummer dat ooit gegeven is (nummers komen niet terug). */
        int shulkerTeller;
        int shulkerVersie;
    }
    /** Herkenning van een shulker: kleur + wat erin zit. Twee lege shulkers van dezelfde kleur zijn niet uit elkaar te houden. */
    static String shulkerPrint(String color, Map<String, Integer> contents) {
        var sb = new StringBuilder(color.replace("minecraft:", ""));
        new TreeMap<>(contents).forEach((k, v) -> { if (!k.contains("@") && !k.contains("#")) sb.append('|').append(k.replace("minecraft:", "")).append('=').append(v); });
        return sb.toString();
    }
    String shulkerLabel(String print) { return data.shulkerLabels == null ? null : data.shulkerLabels.get(print); }
    void shulkerLabel(String print, String label, String oldPrint) {
        if (data.shulkerLabels == null) data.shulkerLabels = new LinkedHashMap<>();
        if (oldPrint != null && label != null && label.equals(data.shulkerLabels.get(oldPrint))) data.shulkerLabels.remove(oldPrint);
        if (label == null || preset(label)) data.shulkerLabels.remove(print); else data.shulkerLabels.put(print, label);
        trim(data.shulkerLabels, 512);
        dirty = true;
    }
    /** De labels die je met de knop in het kistmenu kiest, in deze volgorde. */
    static final List<String> LABELS = List.of("opslag", "invoer", "uitvoer", "niet aanraken");
    static boolean preset(String l) { return LABELS.contains(l); }
    /** Wat een label betekent, ook bij een eigen naam: "smelter invoer" is de invoer van een machine en "smelter uitvoer"
     * de uitvoer, net als de standaardlabels. Anders "opslag", "niet aanraken" of "eigen". */
    static String role(String l) {
        if (l == null || l.isBlank() || l.equals("opslag")) return "opslag";
        String t = " " + l.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").strip() + " ";
        if (l.equals("niet aanraken") || t.contains(" niet aanraken ") || t.contains(" do not touch ")) return "niet aanraken";
        if (t.matches(".* (invoer|input|in) .*")) return "invoer";
        if (t.matches(".* (uitvoer|output|uit|out) .*")) return "uitvoer";
        return "eigen";
    }
    /** De naam van de machine bij een invoer- of uitvoerlabel: "smelter invoer" → "smelter", "invoer" → "". */
    static String machineName(String l) {
        return l.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").replaceAll("\\b(invoer|input|in|uitvoer|output|uit|out)\\b", " ").replaceAll("\\s+", " ").strip();
    }
    /** Machines die je zelf labelde: een invoer- en een uitvoerkist met dezelfde naam ("smelter invoer" en "smelter uitvoer"),
     * of zonder naam de dichtstbijzijnde uitvoer bij een invoer (hooguit 24 blokken). Elk paar: {ix,iy,iz,ox,oy,oz}. */
    List<int[]> labelledMachines(String dim) {
        var ins = new ArrayList<int[]>(); var outs = new ArrayList<int[]>();
        for (var xyz : labelledSpots(dim)) {
            String r = role(label(dim, xyz[0], xyz[1], xyz[2]));
            if (r.equals("invoer")) ins.add(xyz); else if (r.equals("uitvoer")) outs.add(xyz);
        }
        var res = new ArrayList<int[]>();
        for (var i : ins) {
            String n = machineName(label(dim, i[0], i[1], i[2]));
            int[] best = null; long bd = 24L * 24 * 3;
            for (var o : outs) {
                long d = (long) (o[0] - i[0]) * (o[0] - i[0]) + (long) (o[1] - i[1]) * (o[1] - i[1]) + (long) (o[2] - i[2]) * (o[2] - i[2]);
                boolean same = machineName(label(dim, o[0], o[1], o[2])).equals(n);
                if (!same && !n.isEmpty()) continue;
                if (d < bd) { bd = d; best = o; }
            }
            if (best != null) res.add(new int[] { i[0], i[1], i[2], best[0], best[1], best[2] });
        }
        return res;
    }
    private static final Set<String> STOP = Set.of("storage", "opslag", "kist", "kisten", "chest", "chests", "box", "boxes", "barrel", "vat", "vaten",
        "de", "het", "en", "voor", "van", "spullen", "items", "stuff", "dingen", "alles", "all", "my", "mijn", "and", "of", "voorraad");
    private static final Map<String, List<String>> NL = Map.ofEntries(
        Map.entry("ijzer", List.of("iron")), Map.entry("goud", List.of("gold")), Map.entry("koper", List.of("copper")),
        Map.entry("diamant", List.of("diamond")), Map.entry("diamanten", List.of("diamond")), Map.entry("kolen", List.of("coal")),
        Map.entry("steenkool", List.of("coal")), Map.entry("steen", List.of("stone")), Map.entry("hout", List.of("log", "planks", "wood")),
        Map.entry("erts", List.of("ore")), Map.entry("ertsen", List.of("ore")), Map.entry("zand", List.of("sand")), Map.entry("grind", List.of("gravel")),
        Map.entry("glas", List.of("glass")), Map.entry("wol", List.of("wool")), Map.entry("smaragd", List.of("emerald")), Map.entry("kwarts", List.of("quartz")),
        Map.entry("aarde", List.of("dirt")), Map.entry("pompoen", List.of("pumpkin")), Map.entry("pompoenen", List.of("pumpkin")),
        Map.entry("botten", List.of("bone")), Map.entry("bot", List.of("bone")), Map.entry("touw", List.of("string")), Map.entry("buskruit", List.of("gunpowder")),
        Map.entry("bamboe", List.of("bamboo")), Map.entry("suikerriet", List.of("sugar_cane")), Map.entry("tarwe", List.of("wheat")), Map.entry("klei", List.of("clay")));
    /** Het label in zoekwoorden voor item-ids: "iron storage" → [iron], "ijzer" → [iron], "hout" → [log, planks, wood]. */
    static List<String> labelWords(String label) {
        var out = new ArrayList<String>();
        for (var w : label.toLowerCase(Locale.ROOT).split("[^a-z0-9_]+")) {
            if (w.length() < 3 || STOP.contains(w)) continue;
            if (NL.containsKey(w)) out.addAll(NL.get(w));
            else { out.add(w); if (w.endsWith("s") && w.length() > 4) out.add(w.substring(0, w.length() - 1)); }
        }
        return out;
    }
    /** Hoort dit item in een kist met dit label? opslag: alles; invoer/uitvoer/niet aanraken: niets bij opruimen;
     * eigen label: items waarvan de naam bij het label past, of die er al in liggen. */
    static boolean accepts(String label, String itemId, Map<String, Integer> contents) {
        if (label.equals("opslag")) return true;
        if (preset(label) || !role(label).equals("eigen")) return false; // ook "smelter invoer": daar ruimt hij niets in op
        String path = itemId.substring(itemId.indexOf(':') + 1);
        for (var w : labelWords(label)) if (path.contains(w)) return true;
        return contents != null && contents.getOrDefault(itemId, 0) > 0;
    }
    static boolean sameLabel(String a, String b) {
        // "shulker 5", "nr 5" en "5" zijn hetzelfde (shulkers hebben een nummer als ID).
        String x = a.toLowerCase(Locale.ROOT).replaceAll("^\\s*(shulkers?|nr\\.?|nummer)\\s*(?=\\d)", "").replaceAll("[^a-z0-9]", ""),
               y = b.toLowerCase(Locale.ROOT).replaceAll("^\\s*(shulkers?|nr\\.?|nummer)\\s*(?=\\d)", "").replaceAll("[^a-z0-9]", "");
        return !x.isEmpty() && (x.equals(y) || x.equals(y + "shulker") || x.equals(y + "shulkers") || y.equals(x + "shulker") || y.equals(x + "shulkers"));
    }
    /** Eén of meer labels uit wat je zei: "sh 1 tot sh 5", "sh1 t/m sh5", "sh1-sh5", "sh1, sh2 en sh3" of gewoon "pumpkin". */
    static List<String> labelRange(String spec) {
        var out = new ArrayList<String>();
        if (spec == null || spec.isBlank()) return out;
        String t = spec.strip().replaceAll("(?i)\\s*(?:\\btot en met\\b|\\bt/m\\b|\\btm\\b|\\btot\\b|\\bto\\b|\\bthrough\\b|-|\u2013)\\s*", " tot ");
        for (var part : t.split("\\s*(?:,|;|\\s(?:en|of|and|&)\\s)\\s*")) {
            var m = java.util.regex.Pattern.compile("^(.*?)\\s*(\\d+)\\s+tot\\s+(.*?)\\s*(\\d+)$").matcher(part.strip());
            if (m.find()) {
                String p1 = m.group(1), p2 = m.group(3);
                int a = Integer.parseInt(m.group(2)), b = Integer.parseInt(m.group(4));
                if ((p2.isBlank() || sameLabel(p1.isBlank() ? "x" : p1, p2.isBlank() ? (p1.isBlank() ? "x" : p1) : p2)) && b >= a && b - a < 64) {
                    for (int i = a; i <= b; i++) out.add(p1.isBlank() ? String.valueOf(i) : p1 + " " + i);
                    continue;
                }
            }
            if (!part.isBlank()) out.add(part.replace(" tot ", " tot ").strip());
        }
        return out;
    }
    /** Past dit label bij wat je zei (ook bij een reeks zoals "sh 1 tot sh 5")? Spaties en hoofdletters maken niet uit. */
    static boolean labelIn(String label, String spec) {
        if (label == null || label.isBlank()) return false;
        if (sameLabel(label, spec)) return true;
        for (var l : labelRange(spec)) if (sameLabel(label, l)) return true;
        return false;
    }
    /** Kisten (en neergezette shulkers) waarvan het label in de reeks valt. */
    List<Chest> labelledAny(String dim, String spec) {
        var out = new ArrayList<Chest>();
        if (data.labels == null) return out;
        for (var e : data.labels.entrySet()) {
            if (!labelIn(e.getValue(), spec)) continue;
            var ch = data.kisten.get(e.getKey());
            if (ch != null && ch.dim().equals(dim)) out.add(ch);
            else if (ch == null && e.getKey().startsWith(dim + "|")) {
                var xyz = e.getKey().substring(dim.length() + 1).split(",");
                out.add(new Chest(dim, Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]), "", Map.of(), 0));
            }
        }
        return out;
    }
    /** Kisten met dit label (hoofdletters en spaties maken niet uit). */
    List<Chest> labelled(String dim, String label) {
        String n = label.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        var out = new ArrayList<Chest>();
        if (data.labels == null || n.isEmpty()) return out;
        for (var e : data.labels.entrySet()) {
            if (!e.getValue().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "").equals(n)) continue;
            var ch = data.kisten.get(e.getKey());
            if (ch != null && ch.dim().equals(dim)) out.add(ch);
            else if (ch == null && e.getKey().startsWith(dim + "|")) {
                var xyz = e.getKey().substring(dim.length() + 1).split(",");
                out.add(new Chest(dim, Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]), "", Map.of(), 0));
            }
        }
        return out;
    }
    /** Wat elk label voor de AI betekent (ook voor de knop-uitleg). */
    static String labelUitleg(String l) {
        return switch (l) {
            case "invoer" -> "invoer van een machine: hij legt hier niets in tijdens opruimen en haalt er niets uit";
            case "uitvoer" -> "uitvoer van een machine: hij mag eruit halen, maar ruimt hier niets in op";
            case "niet aanraken" -> "hij komt niet aan deze kist";
            case "opslag" -> "opslag: hij mag hier spullen in leggen en uit halen";
            default -> role(l).equals("invoer") ? "invoer van machine \"" + machineName(l) + "\": hier doet hij spullen in om ze te laten bewerken, nooit bij opruimen"
                : role(l).equals("uitvoer") ? "uitvoer van machine \"" + machineName(l) + "\": hier haalt hij het resultaat uit, opruimen doet hij hier niet"
                : role(l).equals("niet aanraken") ? "hij komt niet aan deze kist"
                : "eigen label \"" + l + "\": hij legt hier alleen spullen in die daarbij horen" + (labelWords(l).isEmpty() ? "" : " (" + String.join(", ", labelWords(l)) + ")") + " en mag er uit halen";
        };
    }
    record Skill(String doel, String stappen, int gelukt, int mislukt, long laatst) {}
    record Trail(String dim, List<int[]> stappen) {}
    record Spot(String dim, double x, double y, double z, float yaw, float pitch, String houding, String actie, String effect, int gezien, long laatst) {
        String text() {
            return String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f, kijkrichting %.0f/%.0f, %s%s%s", x, y, z, yaw, pitch, houding,
                actie.isEmpty() ? "" : ", " + actie, effect.isEmpty() ? "" : " → " + effect.replace("item:", "").replace("minecraft:", ""));
        }
    }

    private Data data = new Data();
    private boolean dirty;

    Data data() { return data; }
    boolean dirty() { return dirty; }

    // --- plekken ---
    void remember(String name, String dim, int x, int y, int z, long now) {
        if (name.endsWith(" vindplaats")) { vindplaats(name, new Place(dim, x, y, z, now)); return; } // telt niet mee voor de 64
        if (!data.plekken.containsKey(name) && data.plekken.size() >= MAX_PLACES) throw new IllegalArgumentException("Maximaal " + MAX_PLACES + " plekken. Vergeet er eerst een.");
        data.plekken.put(name, new Place(dim, x, y, z, now));
        dirty = true;
    }
    boolean forget(String name) {
        dirty = true;
        data.thuis.values().removeIf(name::equals);
        boolean any = data.spots.remove(name) != null | data.paden.remove(name) != null | data.doelen.remove(name) != null | data.vindplaatsen.remove(name) != null;
        return data.plekken.remove(name) != null || any;
    }
    Place place(String name) { return data.plekken.get(name); }
    /** Waar dit te vinden is: een plek die jij noemde, anders wat ik zelf vond. */
    Place vindplaats(String name) { var p = data.plekken.get(name); var z = data.vindplaatsen.get(name); return p == null || z != null && z.saved() > p.saved() ? z : p; } // de nieuwste: de oude kan op zijn
    /** Zelf gevonden. Gooit nooit een fout: is de lijst vol, dan gaat de oudste eruit. */
    void vindplaats(String name, Place p) {
        data.vindplaatsen.put(name, p); dirty = true;
        while (data.vindplaatsen.size() > MAX_PLACES) data.vindplaatsen.remove(data.vindplaatsen.entrySet().stream().min(java.util.Comparator.comparingLong(e -> e.getValue().saved())).get().getKey());
    }


    // --- base ---
    private static final List<String> BASES = List.of("base1", "base", "basis", "thuis", "home");
    static final int BASE_BEREIK = 200, RIJ_BEREIK = 128;
    /** Koos de speler zelf een base in deze dimensie ("dit is mijn nieuwe base")? */
    boolean homeSet(String dim) { var p = data.plekken.get(data.thuis.getOrDefault(dim, "")); return p != null && p.dim().equals(dim); }
    /** De naam van de base in deze dimensie: de gekozen base, anders een plek die zo heet, anders een naam waar het in zit; null als ik er geen ken. */
    String homeName(String dim) {
        if (homeSet(dim)) return data.thuis.get(dim);
        for (var n : BASES) { var p = data.plekken.get(n); if (p != null && p.dim().equals(dim)) return n; }
        for (var w : List.of("base1", "base", "basis", "thuis")) for (var e : data.plekken.entrySet()) {
            String n = e.getKey().toLowerCase(java.util.Locale.ROOT);
            if (n.contains(w) && !n.startsWith("niet aanraken") && e.getValue().dim().equals(dim)) return e.getKey();
        }
        return null;
    }
    Place home(String dim) { var n = homeName(dim); return n == null ? null : data.plekken.get(n); }
    /** Vanaf nu is deze bekende plek de base in zijn dimensie. */
    void chooseHome(String name) { var p = data.plekken.get(name); if (p != null) { data.thuis.put(p.dim(), name); dirty = true; } }
    /** Naam voor een base op deze plek: die van een base die hier al ligt (binnen 32 blokken), anders de eerste vrije. */
    String baseName(String dim, int x, int y, int z) {
        boolean any = false;
        for (var e : data.plekken.entrySet()) {
            if (!e.getKey().matches("(?:base|basis|thuis|home) ?\\d*")) continue;
            any = true;
            if (near(e.getValue(), dim, x, z, 32)) return e.getKey();
        }
        for (int i = any ? 2 : 1; ; i++) if (!data.plekken.containsKey("base" + i)) return "base" + i;
    }
    private static boolean near(Place p, String dim, int x, int z, int within) { return p.dim().equals(dim) && Math.hypot(p.x() - x, p.z() - z) <= within; }
    /** De kistenrij: bij een zelf gekozen base alleen een rij in de buurt daarvan, zodat de rij van een oude base niet meer meedoet. */
    Place row(String dim) {
        var h = homeSet(dim) ? home(dim) : null;
        for (var n : List.of("kistenrij", "kisten rij", "werkplek", "materials rij")) for (var e : data.plekken.entrySet()) {
            var p = e.getValue();
            if (h == null ? e.getKey().equals(n) && p.dim().equals(dim) : e.getKey().matches(n + "(?: \\d+)?") && near(p, dim, h.x(), h.z(), RIJ_BEREIK)) return p;
        }
        return null;
    }
    /** Vrije naam voor een nieuwe kistenrij; de rij van een andere base blijft staan. */
    String rowName() { if (!data.plekken.containsKey("kistenrij")) return "kistenrij"; for (int i = 2; ; i++) if (!data.plekken.containsKey("kistenrij " + i)) return "kistenrij " + i; }
    Map<String, Place> places() { return Collections.unmodifiableMap(data.plekken); }
    String nearestPlace(String dim, int x, int z, int within) {
        String best = null; long bd = (long) within * within;
        for (var e : data.plekken.entrySet()) {
            var p = e.getValue();
            if (!p.dim().equals(dim)) continue;
            long d = (long) (p.x() - x) * (p.x() - x) + (long) (p.z() - z) * (p.z() - z);
            if (d <= bd) { bd = d; best = e.getKey(); }
        }
        return best;
    }

    // --- kisten ---
    static String key(String dim, int x, int y, int z) { return dim + "|" + x + "," + y + "," + z; }
    void chest(String dim, int x, int y, int z, String type, Map<String, Integer> items, long now) {
        String k = key(dim, x, y, z);
        data.kisten.remove(k);
        data.kisten.put(k, new Chest(dim, x, y, z, type, new TreeMap<>(items), now));
        trim(data.kisten, MAX_CHESTS);
        dirty = true;
    }
    /** Wat er met enchants in deze kist ligt. Verandert het, dan komt het ook in het log (daar blijft de oude stand staan). */
    void enchanted(String dim, int x, int y, int z, List<String> list) {
        if (data.enchants == null) data.enchants = new TreeMap<>();
        String k = key(dim, x, y, z); var now = new ArrayList<>(list); Collections.sort(now);
        var old = data.enchants.getOrDefault(k, List.of());
        if (old.equals(now)) return;
        if (now.isEmpty()) data.enchants.remove(k); else data.enchants.put(k, now);
        Log.d("KISTGEAR", x + " " + y + " " + z + ": " + old + " → " + now);
        dirty = true;
    }
    Map<String, Integer> ownGear(String player) { return data.eigenGear == null ? Map.of() : data.eigenGear.getOrDefault(player, Map.of()); }
    void ownGear(String player, Map<String, Integer> made) { if (data.eigenGear == null) data.eigenGear = new TreeMap<>(); if (!made.equals(data.eigenGear.put(player, new TreeMap<>(made)))) dirty = true; }
    List<int[]> trail(String player) { return data.spoor == null ? List.of() : data.spoor.getOrDefault(player, List.of()); }
    void trail(String player, List<int[]> way) { if (data.spoor == null) data.spoor = new TreeMap<>(); data.spoor.put(player, new ArrayList<>(way)); dirty = true; }
    static final int FIRE_DAYS = 30, FIRE_MAX = 600;
    /** Plekken met vuur die nog niet te oud zijn. */
    List<int[]> fire(String dim, int today) { return data.vuur == null ? List.of() : data.vuur.getOrDefault(dim, List.of()).stream().filter(p -> p.length == 5 && today - p[4] <= FIRE_DAYS).toList(); }
    void fire(String dim, int x, int y, int z, int r, int today) {
        if (data.vuur == null) data.vuur = new TreeMap<>();
        var l = data.vuur.computeIfAbsent(dim, k -> new ArrayList<>());
        l.removeIf(p -> p.length != 5 || today - p[4] > FIRE_DAYS || p[0] == x && p[1] == y && p[2] == z && p[3] <= r);
        l.add(new int[] { x, y, z, r, today }); while (l.size() > FIRE_MAX) l.removeFirst();
        dirty = true;
    }
    int[] ownStore(String dim) { return data.eigenOpslag == null ? null : data.eigenOpslag.get(dim); }
    void ownStore(String dim, int[] g) { if (data.eigenOpslag == null) data.eigenOpslag = new TreeMap<>(); data.eigenOpslag.put(dim, g); dirty = true; }
    int enchantedIn(Chest ch, String id, boolean shulker) { return data.enchants == null ? 0 : Owned.enchantedIn(data.enchants.get(key(ch.dim(), ch.x(), ch.y(), ch.z())), id, shulker); }
    String label(String dim, int x, int y, int z) {
        var l = data.labels == null ? null : data.labels.get(key(dim, x, y, z));
        return l == null ? "opslag" : l;
    }
    void label(String dim, int x, int y, int z, String label) {
        if (data.labels == null) data.labels = new TreeMap<>();
        if (label == null || label.equals("opslag")) data.labels.remove(key(dim, x, y, z)); else data.labels.put(key(dim, x, y, z), label);
        dirty = true;
    }
    /** Mag de AI hieruit halen? Niet uit invoer van een machine en niet uit "niet aanraken". */
    /** Onthoudt dat in kisten met dit label resultaten komen. */
    boolean hot(Chest ch) { return data.heet.contains(key(ch.dim(), ch.x(), ch.y(), ch.z())) && !LavaOk.mag(ch.dim(), ch.x(), ch.y(), ch.z()); }
    void hotAt(String dim, int x, int y, int z) { if (data.heet.add(key(dim, x, y, z))) dirty = true; }
    void hot(Chest ch, boolean on) { String k = key(ch.dim(), ch.x(), ch.y(), ch.z()); if (on ? data.heet.add(k) : data.heet.remove(k)) dirty = true; }
    void target(String label) { if (label != null && !label.isBlank() && data.doelLabels.add(label.strip().toLowerCase(Locale.ROOT))) dirty = true; }
    void blijfAf(String label) { if (label != null && !label.isBlank() && data.blijfAf.add(label.strip().toLowerCase(Locale.ROOT))) dirty = true; }
    boolean untarget(String label) { String l = label.strip().toLowerCase(Locale.ROOT); boolean weg = data.doelLabels.remove(l) | data.blijfAf.remove(l); dirty |= weg; return weg; }
    /** Alles waar de speler mij van af liet blijven, met naam: kistlabels, plekken en shulkers. */
    List<String> afblijven() {
        var out = new ArrayList<String>(); for (var l : data.blijfAf) out.add("kist " + l);
        for (var n : places().keySet()) if (n.startsWith("niet aanraken")) out.add("plek " + n.substring(13).strip());
        for (var id : data.shulkerNiet) out.add("shulker " + id);
        return out;
    }
    Set<String> targets() { return Collections.unmodifiableSet(data.doelLabels); }
    Set<String> blijfAf() { return Collections.unmodifiableSet(data.blijfAf); }
    /** Rond deze plek nooit iets pakken. */
    String verboden(String naam, String dim, int x, int y, int z, int straal, long now) {
        String n = VideoLes.naam("niet aanraken " + naam);
        remember(n, dim, x, y, z, now); data.stralen.put(n, Math.max(2, Math.min(256, straal))); return n;
    }
    /** Alle verschillende labels die op kisten staan. */
    /** Plekken met dit label (ook een kist die ik net neerzette en nog nooit opende). */
    List<int[]> labelledAt(String dim, String label) {
        var out = new ArrayList<int[]>(); if (data.labels == null) return out;
        for (var e : data.labels.entrySet()) {
            if (!labelIn(e.getValue(), label) || !e.getKey().startsWith(dim + "|")) continue;
            var xyz = e.getKey().substring(dim.length() + 1).split(",");
            try { out.add(new int[]{Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2])}); } catch (Exception ignored) {}
        }
        return out;
    }
    Set<String> labels() { return data.labels == null ? Set.of() : new TreeSet<>(data.labels.values()); }
    Map<String, VideoLes.Les> lessen() { return Collections.unmodifiableMap(data.lessen); }
    /** De les die hij bedoelt: precies die naam, anders de naam die er het meest op lijkt. */
    VideoLes.Les les(String naam) {
        var l = data.lessen.get(VideoLes.naam(naam)); if (l != null) return l;
        var n = List.copyOf(data.lessen.keySet()); int i = Wachtrij.zoek(naam.matches("\\d+") ? "" : naam, n); return i < 0 ? null : data.lessen.get(n.get(i));
    }
    /** Een les is meteen bruikbaar: de plek, de precieze stand, de weg erheen en de stappen als vaardigheid. */
    void les(VideoLes.Les l, List<int[]> weg, long now) {
        if (!data.lessen.containsKey(l.naam()) && data.lessen.size() >= 100) throw new IllegalArgumentException("Ik heb al 100 lessen. Vergeet er eerst een.");
        var s = l.hier();
        if (s != null) {
            remember(l.naam(), l.dim(), (int) Math.floor(s.x()), (int) Math.floor(s.y()), (int) Math.floor(s.z()), now);
            String effect = l.levert().isEmpty() ? "" : l.levert().getFirst().equals("xp") ? "xp" : "item:minecraft:" + l.levert().getFirst();
            if (l.soort().equals("farm") || !l.doen().equals("staan")) spot(l.naam(), new Spot(l.dim(), s.x(), s.y(), s.z(), VideoLes.yaw(s.kant()), VideoLes.pitch(l.kijkt()), "staan", l.doen().equals("staan") ? "" : l.doen(), effect, 1, now));
            purpose(l.naam(), l.wanneer().isBlank() ? l.samenvatting() : l.wanneer());
        }
        if (weg != null && weg.size() > 1) trail(l.naam() + "|" + l.dim() + "#les", new Trail(l.dim(), weg));
        if (l.uitvoerbaar()) skill(l.naam(), new Skill(l.samenvatting(), l.stappen(), 1, 0, now)); else data.vaardigheden.remove(l.naam());
        data.lessen.put(l.naam(), l); dirty = true;
    }
    boolean lesWeg(String naam) {
        var l = data.lessen.remove(naam); if (l == null) return false;
        data.vaardigheden.remove(naam); data.paden.remove(naam + "|" + l.dim() + "#les"); forget(naam); return true;
    }
    boolean forbidden(String dim, int x, int y, int z) {
        for (var e : places().entrySet()) {
            var p = e.getValue(); String n = e.getKey().toLowerCase(Locale.ROOT);
            if (!p.dim().equals(dim) || !(n.startsWith("niet aanraken") || n.startsWith("verboden") || n.contains("niet pakken"))) continue;
            long dx = p.x() - x, dy = p.y() - y, dz = p.z() - z;
            long r = data.stralen.getOrDefault(e.getKey(), 48);
            if (dx * dx + dy * dy + dz * dz <= r * r) return true;
        }
        return false;
    }
    boolean mayTake(Chest ch) {
        String lb = label(ch.dim(), ch.x(), ch.y(), ch.z());
        // Een kist waar ik resultaten in leg is geen voorraad (gezien: de 32 acacia planks in "ai test" werden chests).
        if (lb != null && !lb.isBlank() && (data.doelLabels.contains(lb.strip().toLowerCase(Locale.ROOT)) || data.blijfAf.contains(lb.strip().toLowerCase(Locale.ROOT)))) return false;
        // Een plek die "niet aanraken ..." heet (timon 24-12: de shulkers bij de wither skeleton plek in de nether): niets binnen 48 blokken.
        if (forbidden(ch.dim(), ch.x(), ch.y(), ch.z())) return false;
        var r = role(lb);
        var sh = shulkerAt(ch.dim(), ch.x(), ch.y(), ch.z());
        return !r.equals("invoer") && !r.equals("niet aanraken") && (sh == null || !shulkerOff(sh.id()) && !packet(sh.id())); // ook een neergezet pakket blijft heel
    }
    void chestGone(String dim, int x, int y, int z) { if (data.enchants != null) data.enchants.remove(key(dim, x, y, z)); if (data.kisten.remove(key(dim, x, y, z)) != null) dirty = true; }
    /** De kist of shulker is weg (kapot of opgepakt): inhoud en plaatslabel vergeten. Het label van een opgepakte
     * shulker zit in shulkerLabels en gaat dus mee. */
    void forgetAt(String dim, int x, int y, int z) {
        String k = key(dim, x, y, z);
        if (data.enchants != null) data.enchants.remove(k);
        boolean a = data.kisten.remove(k) != null, b = data.labels != null && data.labels.remove(k) != null;
        // Shulkers die daar lagen of stonden: waar ze nu zijn weet ik niet (tot ik ze weer zie).
        for (var r : new ArrayList<>(data.shulkers.values()))
            if (!r.plek().equals("inventaris") && !r.plek().equals("onbekend") && r.dim().equals(dim) && r.x() == x && r.y() == y && r.z() == z) { data.shulkers.put(r.id(), r.at("onbekend", dim, x, y, z, false, r.gezien())); a = true; }
        if (a || b) dirty = true;
    }
    /** Ik keek in deze kist en dit lag er niet (meer): uit het geheugen halen, anders blijf ik het daar zoeken. */
    void forget(String dim, int x, int y, int z, java.util.function.Predicate<String> id) {
        var ch = data.kisten.get(key(dim, x, y, z)); if (ch == null) return;
        var items = new java.util.TreeMap<>(ch.items());
        if (items.keySet().removeIf(k -> !k.contains("@") && !k.contains("#") && !k.contains(":leeg") && id.test(k))) { data.kisten.put(key(dim, x, y, z), new Chest(ch.dim(), ch.x(), ch.y(), ch.z(), ch.type(), items, ch.seen())); dirty = true; }
    }
    Chest chestAt(String dim, int x, int y, int z) { return data.kisten.get(key(dim, x, y, z)); }
    /** Alle plekken met een label in deze dimensie (ook zonder bekende inhoud). */
    List<int[]> labelledSpots(String dim) {
        var out = new ArrayList<int[]>();
        if (data.labels == null) return out;
        for (var k : data.labels.keySet()) if (k.startsWith(dim + "|")) { var xyz = k.substring(dim.length() + 1).split(","); out.add(new int[] { Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]) }); }
        return out;
    }
    Collection<Chest> chests() { return Collections.unmodifiableCollection(data.kisten.values()); }
    /** Kisten waarin een item ligt, het meeste eerst. */
    List<Chest> find(String item) {
        return data.kisten.values().stream().filter(c -> c.items().getOrDefault(item, 0) > 0)
            .sorted(Comparator.comparingInt((Chest c) -> -c.items().get(item))).toList();
    }

    // --- terrein ---
    void chunk(Chunk c) {
        String k = c.dim() + "|" + c.cx() + "," + c.cz();
        data.chunks.remove(k);
        data.chunks.put(k, c);
        trim(data.chunks, MAX_CHUNKS);
        dirty = true;
    }
    Chunk chunk(String dim, int cx, int cz) { return data.chunks.get(dim + "|" + cx + "," + cz); }
    int chunkCount() { return data.chunks.size(); }
    java.util.Collection<Chunk> chunkList() { return data.chunks.values(); }

    /** Telt een tick in de cel van 16x16 en geeft true als die cel net vaak genoeg bezocht is voor een voorstel. */
    boolean visit(String dim, int x, int z) {
        String k = dim + "|" + Math.floorDiv(x, 16) + "," + Math.floorDiv(z, 16);
        int n = data.cellen.merge(k, 1, Integer::sum);
        if (data.cellen.size() > MAX_CELLS) {
            // Vergeet de minst bezochte helft.
            var sorted = data.cellen.values().stream().sorted().toList();
            int cut = sorted.get(sorted.size() / 2);
            data.cellen.values().removeIf(v -> v <= cut);
        }
        if (n % 1200 == 0) dirty = true;
        return n >= FREQUENT && !data.voorgesteld.contains(k) && nearestPlace(dim, x, z, 48) == null;
    }
    void suggested(String dim, int x, int z) {
        data.voorgesteld.add(dim + "|" + Math.floorDiv(x, 16) + "," + Math.floorDiv(z, 16));
        dirty = true;
    }

    void portal(Portal p) {
        data.portalen.removeIf(o -> o.fromDim().equals(p.fromDim()) && Math.abs(o.fx() - p.fx()) < 8 && Math.abs(o.fz() - p.fz()) < 8 && Math.abs(o.fy() - p.fy()) < 8);
        data.portalen.add(p);
        while (data.portalen.size() > MAX_PORTALS) data.portalen.removeFirst();
        dirty = true;
    }
    List<Portal> portals() { return Collections.unmodifiableList(data.portalen); }
    void spot(String name, Spot s) { data.spots.put(name, s); while (data.spots.size() > 64) data.spots.remove(data.spots.keySet().iterator().next()); dirty = true; }
    Spot spot(String name) { return data.spots.get(name); }
    Map<String, Spot> spots() { return Collections.unmodifiableMap(data.spots); }
    void skill(String name, Skill s) { data.vaardigheden.put(name, s); while (data.vaardigheden.size() > 200) data.vaardigheden.remove(data.vaardigheden.keySet().iterator().next()); dirty = true; }
    Skill skill(String name) { return data.vaardigheden.get(name); }
    Map<String, Skill> skills() { return Collections.unmodifiableMap(data.vaardigheden); }
    /** Uitleg onthouden (dezelfde zin niet twee keer; hooguit 60, de oudste gaat eruit). */
    void note(String s) {
        String t = s.strip();
        if (t.isEmpty()) return;
        data.uitleg.removeIf(o -> o.equalsIgnoreCase(t));
        data.uitleg.add(t.length() > 300 ? t.substring(0, 300) : t);
        while (data.uitleg.size() > 60) data.uitleg.removeFirst();
        dirty = true;
    }
    List<String> notes() { return Collections.unmodifiableList(data.uitleg); }
    boolean forgetNote(int i) { if (i < 0 || i >= data.uitleg.size()) return false; data.uitleg.remove(i); dirty = true; return true; }
    Long seed() { return data.seed; }
    void seed(Long s) { data.seed = s; dirty = true; }
    void forgetNotes() { data.uitleg.clear(); dirty = true; }
    void approach(String soort, Approach.Aanpak a) { if (a == null) return; data.aanpak.put(soort, a); while (data.aanpak.size() > 32) data.aanpak.remove(data.aanpak.keySet().iterator().next()); dirty = true; }
    Approach.Aanpak approach(String soort) { return data.aanpak.get(soort); }
    Map<String, Approach.Aanpak> approaches() { return Collections.unmodifiableMap(data.aanpak); }
    void trail(String name, Trail t) { data.paden.put(name, t); while (data.paden.size() > 32) data.paden.remove(data.paden.keySet().iterator().next()); dirty = true; }
    Map<String, Trail> trails() { return Collections.unmodifiableMap(data.paden); }
    void purpose(String name, String doel) { if (doel == null || doel.isBlank()) return; data.doelen.put(name, doel); while (data.doelen.size() > 64) data.doelen.remove(data.doelen.keySet().iterator().next()); dirty = true; }
    String purpose(String name) { return data.doelen.get(name); }
    /** Een farm die dit oplevert ("xp" of "item:minecraft:iron_ingot") in deze dimensie. */
    String spotFor(String effect, String dim) {
        for (var e : data.spots.entrySet()) if (e.getValue().dim().equals(dim) && e.getValue().effect().equals(effect)) return e.getKey();
        return null;
    }
    // --- shulkers met ID ---
    Map<String, Shulkers.Rec> shulkers() { return data.shulkers; }
    List<Shulkers.Rec> observeShulkers(String plek, String dim, int x, int y, int z, List<String> prints) {
        var before = new HashMap<>(data.shulkers);
        Shulkers.counter = data.shulkerTeller;
        var r = new ArrayList<>(Shulkers.observe(data.shulkers, plek, dim, x, y, z, prints, System.currentTimeMillis()));
        if (Shulkers.counter != data.shulkerTeller) { data.shulkerTeller = Shulkers.counter; dirty = true; }
        for (int i = 0; i < r.size(); i++) {
            var rec = r.get(i);
            // Een nieuwe shulker met een label dat je hem eerder gaf (sh1, pumpkin): dat label wordt zijn ID, uniek gemaakt.
            // Alleen met inhoud: een leeg label hoort bij elke lege shulker van die kleur.
            if (Shulkers.auto(rec.id()) && !Shulkers.empty(rec.print()) && isNew(before, rec)) {
                String l = shulkerLabel(rec.print());
                if ((l == null || l.isBlank() || Shulkers.auto(l)) && rec.plek().equals("neergezet")) { String pl = label(dim, x, y, z); if (!preset(pl) && !Shulkers.auto(pl)) l = pl; }
                if (l != null && !l.isBlank() && !Shulkers.auto(l) && !preset(l)) rec = Shulkers.rename(data.shulkers, rec.id(), Shulkers.unique(data.shulkers, l));
            }
            r.set(i, rec);
            syncShulker(rec);
        }
        if (!before.keySet().equals(data.shulkers.keySet()) || before.values().stream().anyMatch(o -> { var n = data.shulkers.get(o.id()); return n == null || !n.plek().equals(o.plek()) || n.x() != o.x() || n.y() != o.y() || n.z() != o.z() || !n.print().equals(o.print()); })) dirty = true;
        return r;
    }
    private static boolean isNew(Map<String, Shulkers.Rec> before, Shulkers.Rec rec) { return !before.containsKey(rec.id()); }
    /** Het ID is het label van de shulker: in de shulker (gaat mee als je hem oppakt) en op de plek waar hij staat.
     * Niet voor een lege: die ziet er hetzelfde uit als elke lege van die kleur. */
    private void syncShulker(Shulkers.Rec rec) {
        if (data.shulkerLabels == null) data.shulkerLabels = new LinkedHashMap<>();
        data.shulkerLabels.entrySet().removeIf(e -> e.getValue().equals(rec.id()) && !e.getKey().equals(rec.print()) || Shulkers.empty(e.getKey()));
        if (!Shulkers.empty(rec.print()) && !rec.id().equals(data.shulkerLabels.get(rec.print()))) { data.shulkerLabels.put(rec.print(), rec.id()); dirty = true; }
        if (rec.plek().equals("neergezet") && !rec.id().equals(label(rec.dim(), rec.x(), rec.y(), rec.z()))) label(rec.dim(), rec.x(), rec.y(), rec.z(), rec.id());
    }
    /** De shulker die hier neergezet staat (of null). */
    Shulkers.Rec shulkerAt(String dim, int x, int y, int z) {
        for (var r : data.shulkers.values()) if (r.here("neergezet", dim, x, y, z)) return r;
        return null;
    }
    /** Ander ID voor een shulker (uniek). Het ID werkt ook als label: "doe het in de shulkers sh1 tot sh5". */
    void renameShulker(String id, String naam) {
        if (preset(naam.strip().toLowerCase(Locale.ROOT)) || !role(naam).equals("eigen") && !role(naam).equals("opslag")) throw new IllegalArgumentException("\"" + naam.strip() + "\" kan geen ID zijn (dat is een instelling).");
        boolean off = data.shulkerNiet.remove(id);
        var u = Shulkers.rename(data.shulkers, id, naam);
        if (off) data.shulkerNiet.add(u.id());
        syncShulker(u);
        dirty = true;
    }
    /** Jij gaf een neergezette shulker zonder ID (een lege) een naam in het shulkermenu: alleen deze krijgt hem. */
    Shulkers.Rec nameShulkerAt(String dim, int x, int y, int z, String print, String naam) {
        var r = shulkerAt(dim, x, y, z);
        if (r != null) { renameShulker(r.id(), naam); return data.shulkers.get(naam.strip()); }
        if (preset(naam.strip().toLowerCase(Locale.ROOT)) || !role(naam).equals("eigen") && !role(naam).equals("opslag")) throw new IllegalArgumentException("\"" + naam.strip() + "\" kan geen ID zijn (dat is een instelling).");
        String n = naam.strip();
        if (n.isEmpty() || n.length() > 40) throw new IllegalArgumentException("Een naam van 1 tot 40 tekens.");
        if (data.shulkers.containsKey(n)) throw new IllegalArgumentException("Er is al een shulker met de naam " + n + ".");
        var rec = new Shulkers.Rec(n, Shulkers.color(print), print, "neergezet", dim, x, y, z, true, System.currentTimeMillis());
        data.shulkers.put(n, rec); syncShulker(rec); dirty = true;
        return rec;
    }
    /** "Niet aanraken" voor één shulker: een instelling, geen naam. */
    boolean shulkerOff(String id) { return data.shulkerNiet.contains(id); }
    /** De geheugen-instantie die nu in gebruik is (voor plekken zonder eigen verwijzing, zoals shulkers ophalen). */
    static volatile Memory current;
    boolean packet(String id) { return id != null && !id.isBlank() && data.pakketten.contains(id); }
    void packet(String id, boolean on) { if (on ? data.pakketten.add(id) : data.pakketten.remove(id)) dirty = true; }
    void packetOf(String id, String naam) { if (id == null || naam == null || naam.isBlank()) return; data.pakketten.add(id); if (!naam.equals(data.pakketVan.put(id, naam))) dirty = true; }
    /** Shulkers die ik vulde en die nog ergens neergezet staan (in deze dimensie). */
    List<Shulkers.Rec> placedPackets(String dim) {
        var out = new ArrayList<Shulkers.Rec>();
        for (var r : data.shulkers.values()) if (r.plek().equals("neergezet") && r.dim().equals(dim) && data.pakketten.contains(r.id())) out.add(r);
        return out;
    }
    /** Pakketten die voor deze schematic gevuld zijn. */
    List<Shulkers.Rec> packetsFor(String naam) {
        var out = new ArrayList<Shulkers.Rec>();
        for (var e : data.pakketVan.entrySet()) if (e.getValue().equalsIgnoreCase(naam) && data.pakketten.contains(e.getKey()) && data.shulkers.containsKey(e.getKey())) out.add(data.shulkers.get(e.getKey()));
        return out;
    }
    /** Inhoud uit een print: "minecraft:x" → aantal. */
    static Map<String, Integer> contents(String print) {
        var m = new HashMap<String, Integer>();
        var parts = print.split("\\|");
        for (int i = 1; i < parts.length; i++) { int e = parts[i].lastIndexOf('='); if (e > 0) try { m.merge("minecraft:" + parts[i].substring(0, e), Integer.parseInt(parts[i].substring(e + 1)), Integer::sum); } catch (NumberFormatException ignored) {} }
        return m;
    }
    /** Wat in pakket-shulkers in deze kist (of de andere helft) ligt, volgens wat ik van die shulkers weet: "minecraft:x" → aantal. */
    Map<String, Integer> packetsIn(String dim, int x, int y, int z) {
        var m = new HashMap<String, Integer>();
        for (var r : data.shulkers.values()) {
            if (!r.plek().equals("kist") || !r.dim().equals(dim) || r.y() != y || Math.abs(r.x() - x) + Math.abs(r.z() - z) > 1 || !packet(r.id())) continue;
            var parts = r.print().split("\\|");
            for (int i = 1; i < parts.length; i++) { int e = parts[i].lastIndexOf('='); if (e > 0) try { m.merge("minecraft:" + parts[i].substring(0, e), Integer.parseInt(parts[i].substring(e + 1)), Integer::sum); } catch (NumberFormatException ignored) {} }
        }
        return m;
    }
    /** Hoeveel van dit item in shulkers in deze kist ligt die geen pakket zijn (pakketten blijven heel). */
    int shulkerStock(Chest ch, String id) {
        int n = ch.items().getOrDefault(id + "@shulker", 0);
        if (n <= 0 || data.pakketten.isEmpty()) return Math.max(0, n);
        return Math.max(0, n - packetsIn(ch.dim(), ch.x(), ch.y(), ch.z()).getOrDefault(id, 0));
    }
    /** Is deze shulker (item) een pakket van een eerdere opdracht? */
    static boolean packetItem(net.minecraft.world.item.ItemStack s) { var m = current; return m != null && Skills.shulker(s) && m.packet(Skills.shulkerLabel(s, m)); }
    void shulkerOff(String id, boolean off) { if (off ? data.shulkerNiet.add(id) : data.shulkerNiet.remove(id)) dirty = true; }
    void machine(Machines.Link l) { Machines.merge(data.machines, l); dirty = true; }
    List<Machines.Link> machines() { return Collections.unmodifiableList(data.machines); }

    private static <V> void trim(Map<String, V> map, int max) {
        var it = map.keySet().iterator();
        while (map.size() > max && it.hasNext()) { it.next(); it.remove(); }
    }

    // --- opslag ---
    String toJson() { dirty = false; return JSON.toJson(data); }
    static Memory fromJson(String json) {
        var m = new Memory();
        try {
            Data d = JSON.fromJson(json, Data.class);
            if (d != null && d.versie == 1) {
                if (d.plekken != null) m.data.plekken.putAll(d.plekken);
                if (d.vindplaatsen != null) m.data.vindplaatsen.putAll(d.vindplaatsen);
                m.data.plekken.entrySet().removeIf(e -> { if (!e.getKey().endsWith(" vindplaats")) return false; m.data.vindplaatsen.putIfAbsent(e.getKey(), e.getValue()); return true; });
                if (d.kisten != null) m.data.kisten.putAll(d.kisten);
                if (d.labels != null) m.data.labels.putAll(d.labels);
                if (d.shulkerLabels != null) m.data.shulkerLabels.putAll(d.shulkerLabels);
                if (d.shulkers != null) m.data.shulkers.putAll(d.shulkers);
                if (d.shulkerNiet != null) m.data.shulkerNiet.addAll(d.shulkerNiet);
                if (d.pakketten != null) m.data.pakketten.addAll(d.pakketten);
                if (d.pakketVan != null) m.data.pakketVan.putAll(d.pakketVan);
                if (d.doelLabels != null) m.data.doelLabels.addAll(d.doelLabels);
                if (d.blijfAf != null) m.data.blijfAf.addAll(d.blijfAf);
                m.data.shulkerTeller = d.shulkerTeller;
                // 0.9.5: lege shulkers kregen ten onrechte een ID (sh1 op elke lege van die kleur). Eén keer opruimen.
                if (d.shulkerVersie < 2) {
                    m.data.shulkers.values().removeIf(r -> Shulkers.empty(r.print()));
                    if (m.data.shulkerLabels != null) m.data.shulkerLabels.keySet().removeIf(Shulkers::empty);
                    if (m.data.labels != null) for (var e : new ArrayList<>(m.data.labels.entrySet()))
                        if (m.data.kisten.get(e.getKey()) instanceof Chest ch && ch.type().endsWith("shulker_box") && ch.items().keySet().stream().allMatch(k -> k.contains("@") || k.contains("#") || k.contains(":leeg")))
                            m.data.labels.remove(e.getKey()); // label op een lege neergezette shulker
                }
                m.data.shulkerVersie = 2;
                if (d.chunks != null) m.data.chunks.putAll(d.chunks);
                if (d.cellen != null) m.data.cellen.putAll(d.cellen);
                if (d.portalen != null) m.data.portalen.addAll(d.portalen);
                if (d.voorgesteld != null) m.data.voorgesteld.addAll(d.voorgesteld);
                if (d.machines != null) m.data.machines.addAll(d.machines);
                if (d.spots != null) m.data.spots.putAll(d.spots);
                if (d.paden != null) m.data.paden.putAll(d.paden);
                if (d.doelen != null) m.data.doelen.putAll(d.doelen);
                if (d.aanpak != null) m.data.aanpak.putAll(d.aanpak);
                if (d.vaardigheden != null) m.data.vaardigheden.putAll(d.vaardigheden);
                if (d.uitleg != null) m.data.uitleg.addAll(d.uitleg);
                if (d.lessen != null) m.data.lessen.putAll(d.lessen);
                if (d.stralen != null) m.data.stralen.putAll(d.stralen);
                m.data.seed = d.seed;
                // Gezien 25-12: deze werden wel opgeslagen maar nooit ingelezen, dus na een herstart was hij zijn eigen opslag, eigen
                // gear en weg naar buiten kwijt. Een nieuw veld in Data hoort hier ook bij (Tests controleert dat).
                if (d.enchants != null) m.data.enchants.putAll(d.enchants);
                if (d.thuis != null) m.data.thuis.putAll(d.thuis);
                if (d.eigenOpslag != null) m.data.eigenOpslag.putAll(d.eigenOpslag);
                if (d.spoor != null) m.data.spoor.putAll(d.spoor);
                if (d.vuur != null) m.data.vuur.putAll(d.vuur);
                if (d.eigenGear != null) m.data.eigenGear.putAll(d.eigenGear);
                if (d.heet != null) m.data.heet = d.heet;
            }
        } catch (RuntimeException e) { AiSpeler.LOG.warn("Geheugen niet ingelezen, begin leeg", e); }
        return m;
    }
    static Memory read(Path file) {
        try { return Files.isRegularFile(file) ? fromJson(Files.readString(file, StandardCharsets.UTF_8)) : new Memory(); }
        catch (Exception e) { AiSpeler.LOG.warn("Geheugen niet ingelezen", e); return new Memory(); }
    }
    static void write(Path file, String json) {
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, json, StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception e) { AiSpeler.LOG.warn("Geheugen niet opgeslagen", e); }
    }

    /** Korte samenvatting voor het taalmodel. */
    String summary(String dim, int x, int y, int z) {
        var sb = new StringBuilder();
        sb.append("Bekende plekken:");
        if (data.plekken.isEmpty()) sb.append(" geen");
        for (var e : data.plekken.entrySet()) {
            var p = e.getValue();
            sb.append("\n- ").append(e.getKey()).append(": ").append(p.x()).append(' ').append(p.y()).append(' ').append(p.z());
            if (!p.dim().equals(dim)) sb.append(" (").append(p.dim().replace("minecraft:", "")).append(')');
        }
        var near = data.kisten.values().stream().filter(c -> c.dim().equals(dim))
            .sorted(Comparator.comparingLong(c -> (long) (c.x() - x) * (c.x() - x) + (long) (c.z() - z) * (c.z() - z))).limit(8).toList();
        if (!near.isEmpty()) {
            sb.append("\nKisten in de buurt (laatst gezien):");
            for (var c : near) {
                sb.append("\n- ").append(c.x()).append(' ').append(c.y()).append(' ').append(c.z());
                String lb = label(c.dim(), c.x(), c.y(), c.z());
                sb.append(lb.equals("opslag") ? "" : " [label: " + lb + "]").append(": ");
                var top = c.items().entrySet().stream().filter(e -> !e.getKey().endsWith("@leeg")).sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(6)
                    .map(e -> e.getValue() + "x " + e.getKey().replace("minecraft:", "").replace("@shulker", " (in shulker)")).toList();
                sb.append(top.isEmpty() ? "leeg" : String.join(", ", top));
            }
        }
        var portals = data.portalen.stream().filter(q -> q.fromDim().equals(dim))
            .sorted(Comparator.comparingLong(q -> (long) (q.fx() - x) * (q.fx() - x) + (long) (q.fz() - z) * (q.fz() - z))).limit(5).toList();
        if (!portals.isEmpty()) {
            sb.append("\nPortalen (ga erheen met ga_naar plek \"nether portal\" of doel [x,y,z]):");
            for (var q : portals) sb.append("\n- ").append(q.fx()).append(' ').append(q.fy()).append(' ').append(q.fz()).append(" (gaat naar de ").append(q.toDim().replace("minecraft:", "")).append(')');
        }
        var sp = data.spots.entrySet().stream().filter(e -> e.getValue().dim().equals(dim)).toList();
        if (!sp.isEmpty()) {
            sb.append("\nFarms en precieze plekken (gebruik_farm met de naam):");
            for (var e : sp) {
                sb.append("\n- ").append(e.getKey()).append(": ").append(e.getValue().text());
                String doel = data.doelen.get(e.getKey());
                if (doel != null) sb.append(" (jij gaat hierheen voor: ").append(doel).append(')');
            }
        }
        if (!data.lessen.isEmpty()) {
            sb.append("\nLessen die de speler je met een video gaf (zijn woord gaat voor; doen met {\"actie\":\"vaardigheid\",\"naam\":\"...\"}):");
            data.lessen.values().stream().sorted(Comparator.comparingLong(VideoLes.Les::gemaakt).reversed()).limit(25)
                .forEach(l -> sb.append("\n- ").append(l.text()).append(l.uitvoerbaar() ? "" : " (alleen om te weten)"));
        }
        if (!data.aanpak.isEmpty()) {
            sb.append("\nHoe jij klussen aanpakt (geleerd door mee te kijken; doe het net zo):");
            for (var a : data.aanpak.values()) sb.append("\n- ").append(a.text());
        }
        var ms = data.machines.stream().filter(l -> l.dim().equals(dim)).toList();
        if (!ms.isEmpty()) {
            sb.append("\nMachines (zelf afgeleid uit wat jij in kisten stopte en eruit haalde):");
            for (var l : ms) sb.append("\n- ").append(l.text());
        }
        return sb.toString();
    }
}
