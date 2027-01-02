package nl.timon.aispeler;

import com.google.gson.*;
import java.util.*;

/** Een plan uit vaste bouwstenen. Het taalmodel mag alleen deze stappen kiezen; alles wordt hier gecontroleerd
 * voordat de mod iets uitvoert. Zuiver Java, zodat het zonder Minecraft te testen is. */
record Plan(List<Step> steps, String uitleg, String vraag) {
    static final int MAX_STEPS = 8;
    static final Set<String> LATER = Set.of("bouw_schematic");

    sealed interface Step permits MendingOp, Bij, Aanpassen, EigenGear, GaNaar, Graaf, Hak, Pak, Leg, Eet, Onthoud, Vraag, Wacht, Beweeg, Toets, Repareer, Opruimen, Verwerk, GebruikFarm, Materialen, Breek, Plaats, Maak, GebruikBlok, Wegleggen, Uitrusting, Netherite, Gang, Boeken, Verkoop, Koop, GearSet, Mijn, Lijst, EigenOpslag, BaseOpruimen, TestOpruimen, KistenOpruimen, Terughalen, Aantrekken, Farm, Verplaats {
        String titel();
        default boolean risico() { return false; }
    }
    record Pos(int x, int y, int z) {
        @Override public String toString() { return x + " " + y + " " + z; }
    }
    /** Iets doen met het blok of de kist vlak bij een plek uit een video. doe: klik, pak of leg; kant: waar je toen naar keek. */
    record Bij(String doe, String wat, int aantal, Pos pos, String kant, String stand) implements Step {
        public String titel() { return switch (doe) {
            case "pak" -> "Haal " + aantal + "x " + wat + " uit de kist bij " + pos;
            case "koop" -> "Koop " + Math.max(1, aantal) + "x " + wat + " bij de villagers bij " + pos;
            case "leg" -> "Leg " + (aantal > 0 ? aantal + "x " : "") + (wat.equals("alles") ? "alles behalve gereedschap en eten" : wat) + " in de kist bij " + pos;
            default -> wat + (stand.isEmpty() ? " gebruiken" : " op " + stand) + " bij " + pos; }; }
    }
    /** Wat er anders moet aan de materialenlijst die hierna begint: items overslaan, vervangen of een ander aantal. */
    record Aanpassen(Set<String> overslaan, Map<String, String> vervang, Map<String, Integer> aantallen, boolean oven) implements Step {
        public String titel() {
            var d = new ArrayList<String>();
            if (!overslaan.isEmpty()) d.add("zonder " + String.join(", ", overslaan));
            vervang.forEach((a, b) -> d.add(b + " in plaats van " + a)); aantallen.forEach((a, n) -> d.add(n + "x " + a));
            if (oven) d.add("smelten in een gewone furnace");
            return (oven && d.size() == 1 ? "" : "Lijst: ") + String.join("; ", d);
        }
    }
    /** getypt: de coördinaten kwamen letterlijk van jou, dus gelden ze in de wereld waar ik nu ben. */
    record GaNaar(String plek, Pos doel, boolean getypt) implements Step {
        GaNaar(String plek, Pos doel) { this(plek, doel, false); }
        public String titel() { return "Ga naar " + (plek != null ? plek + " (" + doel + ")" : doel); }
    }
    record Graaf(Pos van, Pos tot, String blok) implements Step {
        public String titel() { return "Graaf " + blok + " van " + van + " tot " + tot + " (" + volume() + " blokken)"; }
        long volume() { return (1L + Math.abs(van.x - tot.x)) * (1L + Math.abs(van.y - tot.y)) * (1L + Math.abs(van.z - tot.z)); }
        @Override public boolean risico() { return true; }
    }
    record Hak(int aantal, int straal) implements Step {
        public String titel() { return "Hak bomen tot " + aantal + " stammen (binnen " + straal + " blokken)"; }
    }
    record Pak(String item, int aantal, String plek) implements Step {
        Pak(String item, int aantal) { this(item, aantal, null); }
        public String titel() { return "Haal " + aantal + "x " + item + " uit " + (plek == null ? "een kist" : plek); }
        @Override public boolean risico() { return aantal > 256; }
    }
    /** item null betekent alles behalve gereedschap en eten. */
    /** aantal 0 = alles wat ik ervan heb. */
    record Leg(String item, String plek, int aantal) implements Step {
        Leg(String item, String plek) { this(item, plek, 0); }
        public String titel() { return "Leg " + (aantal > 0 ? aantal + "x " : "") + (item == null ? "alles behalve gereedschap en eten" : item) + " in een kist" + (plek != null ? " bij " + plek : ""); }
    }
    record Eet() implements Step {
        public String titel() { return "Eten"; }
    }
    /** Mending op de tools die de bot zelf gebruikt, alleen met wat hij zelf mined en koopt, en daarna alles repareren. */
    record MendingOp() implements Step { public String titel() { return "Mending op mijn eigen tools en daarna repareren"; } }
    /** "zet mending op je tools", "repareer je tools", of null. */
    static Step mendOrder(String text) {
        String t = text.toLowerCase(Locale.ROOT).strip().replaceAll("[.!?]+$", "").replaceAll("\\s+", " ");
        if (t.matches("(?:kan je |kun je |wil je )?(?:zet|doe|maak) (?:nu |eerst )?mending op (?:je|jouw|al je|alle) (?:eigen )?(?:tools|gereedschap|spullen)(?:,? (?:zetten )?en (?:daarna )?(?:repareer|repareren)(?: ze| alles)?)?")) return new MendingOp();
        if (t.matches("repareer (?:je|jouw) silk touch pickaxe(?: met diamonds)?")) return new Repareer(true);
        if (t.matches("(?:kan je |kun je |wil je |ga )?(?:nu |eerst )?(?:repareer|repareren)(?: (?:al |alle )?(?:je|jouw)?(?: eigen)? ?(?:tools|gereedschap|spullen|gear))?(?: (?:bij|in) de xp[ -]?farm)?")) return new Repareer();
        return null;
    }
    record Repareer(boolean diamonds) implements Step {
        Repareer() { this(false); }
        public String titel() { return "Gereedschap repareren in de xp-farm"; }
    }
    record Verwerk(String item, int aantal) implements Step {
        public String titel() { return aantal + "x " + item + " verwerken in een machine (bijvoorbeeld je smelter)"; }
    }
    record GebruikFarm(String naam, int minuten) implements Step {
        public String titel() { return naam + " gebruiken (" + minuten + " min)"; }
    }
    /** Alle items van de Litematica-schematic verzamelen en craften, elk in een eigen nieuwe kist. */
    /** Een eigen lijst losse items in één opdracht, in shulkers in de kist met dit label. vers: niets uit je voorraad, alles zelf halen. */
    record Lijst(java.util.LinkedHashMap<String, Integer> items, String kist, boolean vers, boolean los) implements Step {
        Lijst(java.util.LinkedHashMap<String, Integer> items, String kist, boolean vers) { this(items, kist, vers, false); }
        public String titel() { return "Verzamel " + items.size() + " soorten" + (vers ? " (vers)" : "") + (los ? " (los)" : "") + " in kist " + kist; }
    }
    /** Heel veel van één blok farmen (timon 26-12: "200k cobbled deepslate"), in rondes van een dubbele kist, los in kisten met dit label. */
    record Farm(String item, int total, String kist) implements Step {
        public String titel() { return "Farm " + total + " " + item + " in kisten " + kist; }
    }
    /** Een vast aantal van één item uit één bepaalde kist naar kisten met een label (timon 26-12: de verkeerd weggelegde deepslate terug). */
    record Verplaats(String item, int aantal, Pos van, String kist) implements Step {
        public String titel() { return "Verplaats " + aantal + " " + item + " uit de kist op " + van.x() + " " + van.y() + " " + van.z() + " naar kist " + kist; }
    }
    /** "haal 274 cobbled_deepslate uit kist op -1766 64 -2989 en leg in kist deepslate" */
    static Verplaats quickMove(String text) {
        var m = java.util.regex.Pattern.compile("^haal (\\d{1,6}) ([a-z_ ]+?) uit (?:de )?kist (?:op |bij )?(-?\\d+) (-?\\d+) (-?\\d+) en leg (?:ze |het )?in (?:de )?kist(?:en)? \"?([a-z0-9 _-]+?)\"?$").matcher(text.toLowerCase(Locale.ROOT).strip().replaceAll("[.!?]$", ""));
        if (!m.matches()) return null;
        return new Verplaats(m.group(2).strip().replace(' ', '_'), Integer.parseInt(m.group(1)), new Pos(Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4)), Integer.parseInt(m.group(5))), m.group(6).strip());
    }
    /** "farm 200000 cobbled_deepslate in kist deepslate" of "farm cobbled deepslate" (dan 200000 in kist "<item>"). */
    static Farm quickFarm(String text) {
        var m = java.util.regex.Pattern.compile("^(?:ga |kun je |kan je )?farm(?:en)? (?:(\\d{1,7})k? )?([a-z_ ]+?)(?: in (?:de )?kist(?:en)? \"?([a-z0-9 _-]+?)\"?)?$").matcher(text.toLowerCase(Locale.ROOT).strip().replaceAll("[.!?]$", ""));
        if (!m.matches()) return null;
        String item = m.group(2).strip().replace(' ', '_');
        int n = m.group(1) == null ? 200_000 : Integer.parseInt(m.group(1)) * (text.toLowerCase(Locale.ROOT).matches(".*\\d+k .*") ? 1000 : 1);
        return new Farm(item, Math.max(1, n), m.group(3) == null ? item.replace("_", " ") : m.group(3).strip());
    }
    /** keer: hoe vaak de schematic ("5x de waystone"); 1 = gewoon. */
    record Materialen(String naam, boolean shulkers, String shulkerLabel, String kist, int keer) implements Step {
        Materialen(String naam, boolean shulkers, String shulkerLabel, String kist) { this(naam, shulkers, shulkerLabel, kist, 1); }
        Materialen() { this("", false, "", ""); }
        Materialen(String naam, boolean shulkers) { this(naam, shulkers, "", ""); }
        Materialen(String naam, boolean shulkers, String shulkerLabel) { this(naam, shulkers, shulkerLabel, ""); }
        public String titel() { return "Materialen van " + (keer > 1 ? keer + "x " : "") + (naam.isEmpty() ? "de schematic" : "schematic " + naam) + " verzamelen en craften"
            + (!shulkerLabel.isEmpty() ? ", in de " + (shulkers ? "shulkers" : "kisten") + " met label \"" + shulkerLabel + "\"" : shulkers ? ", in shulkerboxen" : "")
            + (!kist.isEmpty() ? ", daarna de gevulde shulkers in de kist \"" + kist + "\"" : ""); }
        /** Met een naam begint hij meteen (timon 24-12: gewoon zeggen en hij doet het, zonder "ja"). Zonder naam eerst vragen. */
        @Override public boolean risico() { return naam.isBlank(); }
    }
    /** "craft alle items van deze schematic" */
    static boolean quickMaterials(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        return t.matches(".*\\b(craft\\w*|maak|maken|verzamel\\w*|haal|halen|regel)\\b.*") && t.matches(".*\\b(sch[ae]m[ae]?t?i[ck]\\w*|litemati[ck]\\w*|bouwwerk|materialenlijst|materiaallijst)\\b.*");
    }
    /** "... in de shulkers met label pumpkin" / "in de shulkers genaamd pumpkin" / "in de pumpkin shulkers" → "pumpkin". */
    static String shulkerLabel(String t) {
        var m = java.util.regex.Pattern.compile("(?i)(?:shulker\\w*|kist(?:en)?|vat(?:en)?|barrels?|containers?)\\s+(?:met\\s+(?:het\\s+|de\\s+)?(?:label|naam|tag)|genaamd|die\\s+(?:heten|heet)|met\\s+als\\s+naam|label)\\s+[\"']?([\\w\\-/, ]+?)[\"']?\\s*(?:$|[.!]|\\s+(?:en\\s+(?![a-z]{0,6}\\s*\\d)|voor\\b|doen\\b|stoppen\\b|zetten\\b|leggen\\b))").matcher(t);
        if (m.find()) return m.group(1).strip();
        // "in de shulkers sh1 tot sh5" / "in shulkers pumpkin": de naam staat direct na het woord shulkers.
        m = java.util.regex.Pattern.compile("(?i)\\b(?:in|naar)\\s+(?:de\\s+|mijn\\s+)?(?:shulker\\w*|kist(?:en)?|vat(?:en)?|barrels?)\\s+(?!(?:met|die|genaamd|en|voor|hier|daar|van|bij|in|op|neer|zetten|doen|stoppen|leggen)\\b)[\"']?([\\w\\-/, ]+?)[\"']?\\s*(?:$|[.!]|\\s+(?:en\\s+(?![a-z]{0,6}\\s*\\d)|voor\\b|doen\\b|stoppen\\b|zetten\\b|leggen\\b|hier\\b|daar\\b|neer\\b))").matcher(t);
        if (m.find()) return m.group(1).strip();
        m = java.util.regex.Pattern.compile("(?i)\\b(?:in|naar)\\s+(?:de|mijn)\\s+[\"']?([\\w\\-]+)[\"']?\\s+shulker").matcher(t);
        if (m.find() && !m.group(1).matches("(?i)lege|nieuwe|eigen|alle|de")) return m.group(1);
        return "";
    }
    /** "shulker boxes", "shulker-boxen" → "shulkerboxes", zodat "boxes" geen label wordt. */
    static String norm(String text) {
        return text.replaceAll("(?i)\\bshulker[\\s\\-]+(box(?:es|en)?|doos|dozen)\\b", "shulker$1");
    }
    /** "... en stop alle shulkers in de kist met tag opslag" → {"opslag", tekst zonder dat stuk}. Alleen als het over shulkers
     * gaat en die kist na het eerste "shulker" komt. Anders {"", tekst}. */
    static String[] storeChest(String text) {
        String t = norm(text);
        int sh = t.toLowerCase(Locale.ROOT).indexOf("shulker");
        var m = java.util.regex.Pattern.compile("(?i)\\s*(?:,\\s*|\\s+en\\s+)?(?:(?:stop|doe|leg|zet|breng)\\s+(?:alle\\s+|de\\s+|die\\s+|ze\\s+)*(?:shulker\\w*\\s+|ze\\s+|die\\s+)?(?:daarna\\s+|dan\\s+|allemaal\\s+)?)?\\b(?:in|naar)\\s+(?:de\\s+|een\\s+|mijn\\s+|het\\s+)?(?:kist(?:en)?|vat(?:en)?|barrels?|chests?)\\s+(?:met\\s+(?:het\\s+|de\\s+|als\\s+)?(?:label|naam|tag)\\s+|genaamd\\s+|die\\s+heet\\s+|label\\s+|tag\\s+)?(?:[\"']([^\"']+)[\"']|([\\w\\-]+(?:\\s+(?!(?:en|daarna|dan|voor|hier|daar)\\b)[\\w\\-]+){0,4}))(?=\\s*(?:$|[.!,]|en\\b|daarna\\b|dan\\b))\\s*[.!]?").matcher(t);
        // Een label van meer woorden ("ai test", met of zonder aanhalingstekens) blijft heel; gezien: "kist met tag ai test" werd kist "ai" + shulkers "test".
        while (m.find()) {
            if (sh < 0 || m.start() < sh) continue;
            String name = (m.group(1) != null ? m.group(1) : m.group(2)).strip();
            if (name.matches("(?i)met|die|genaamd|en|in|hier|daar|ernaast|van|bij|leggen|stoppen|zetten|doen")) continue;
            return new String[] { name, (t.substring(0, m.start()) + " " + t.substring(m.end())).strip() };
        }
        m = java.util.regex.Pattern.compile("(?i)\\s*(?:,\\s*|\\s+en\\s+)?(?:(?:stop|doe|leg|zet|breng)\\s+(?:alle\\s+|de\\s+|die\\s+|ze\\s+)*(?:shulker\\w*\\s+|ze\\s+|die\\s+)?(?:daarna\\s+|dan\\s+|allemaal\\s+)?)?\\b(?:in|naar)\\s+(?:de\\s+|een\\s+|mijn\\s+|het\\s+)?(?:kist(?:en)?|vat(?:en)?|barrels?|chests?)\\s+(?:met\\s+(?:het\\s+|de\\s+|als\\s+)?(?:label|naam|tag)\\s+|genaamd\\s+|die\\s+heet\\s+|label\\s+|tag\\s+)?[\"']?([\\w\\-]+(?:\\s+tot\\s+[\\w\\-]+)?)[\"']?\\s*[.!]?").matcher(t);
        while (m.find()) {
            if (sh < 0 || m.start() < sh) continue;
            String name = m.group(1);
            if (name.matches("(?i)met|die|genaamd|en|in|hier|daar|ernaast|van|bij|leggen|stoppen|zetten|doen")) continue;
            return new String[] { name, (t.substring(0, m.start()) + " " + t.substring(m.end())).strip() };
        }
        return new String[] { "", t };
    }
    /** "verzamel alle materials voor de pumpkin-dispenser schematic en doe ze in shulkerboxen" → naam en shulkers. */
    /** "5x de waystone schematic", "de schematic 3 keer", "vijf keer": hoe vaak. Standaard 1, hoogstens 64. */
    static int times(String t) {
        String l = t.toLowerCase(Locale.ROOT);
        var m = java.util.regex.Pattern.compile("(?<![\\w.])(\\d{1,2})\\s*(?:x|keer|maal)(?!\\w)").matcher(l);
        if (m.find()) return Math.max(1, Math.min(64, Integer.parseInt(m.group(1))));
        String[] w = { "twee", "drie", "vier", "vijf", "zes", "zeven", "acht", "negen", "tien" };
        for (int i = 0; i < w.length; i++) if (l.matches("(?s).*\\b" + w[i] + "\\s*(?:x|keer|maal)\\b.*")) return i + 2;
        return 1;
    }
    static Materialen materials(String text) {
        var sc = storeChest(text); String kist = sc[0];
        String t = sc[1].trim();
        String naam = "";
        t = t.replaceAll("(?i)\\bsch[ae]m[ae]?t?i[ck]\\w*", "schematic").replaceAll("(?i)\\blitemati[ck]\\b", "litematic");
        // "met de naam X": X mag spaties, punten en plussen hebben ("2025.11.23 cobblestone farm 128.2k"); het loopt tot
        // het volgende stukje opdracht (stop/doe/leg alles in ..., en daarna ...) of het einde. Tussen aanhalingstekens kan ook.
        var m = java.util.regex.Pattern.compile("(?i)\\b(?:schematic|litematic|bouwwerk)\\s+(?:met\\s+(?:de\\s+|als\\s+)?naam|genaamd|die\\s+heet|named|called)\\s+(?:[\"'“]([^\"'”]+)[\"'”]|(.+?)(?=\\s+(?:en\\s+)?(?:stop|doe|leg|zet|stopt|daarna|dan|in\\s+(?:de\\s+|een\\s+|mijn\\s+)?shulker\\w*|in\\s+(?:de\\s+)?kist)\\b|\\s*[,;!?]|\\s*$))").matcher(t);
        if (m.find()) naam = (m.group(1) != null ? m.group(1) : m.group(2)).strip();
        else {
            // "voor de X schematic", anders "schematic X". Gezien: "van de schematic Pumpkin..." gaf als naam "de" en dan
            // nam hij de geselecteerde schematic.
            String stop = "(?i)de|het|deze|die|mijn|in|en|voor|van|me|mij|ook|alle|al";
            if ((m = java.util.regex.Pattern.compile("(?i)\\b(?:voor|van)\\s+(?:de|het|die|deze|mijn)?\\s*([\\w.\\-]+)\\s+(?:schematic|litematic|bouwwerk)").matcher(t)).find() && !m.group(1).matches(stop)) naam = m.group(1);
            // "schematic Pumpkin 2x2-from-abfielder en stop ...": de naam loopt door tot het volgende stukje opdracht
            // (gezien 24-12: alleen "Pumpkin", en "efdc's" brak af bij de apostrof).
            if (naam.isEmpty()) { m = java.util.regex.Pattern.compile("(?i)\\b(?:schematic|litematic)\\s+([\\w.\\-'’][\\w.\\-'’ ]*?)(?=\\s+(?:en\\s+)?(?:stop|doe|leg|zet|stopt|daarna|dan|verzamel|haal|in\\s+(?:de\\s+|een\\s+|mijn\\s+)?shulker\\w*|in\\s+(?:de\\s+|een\\s+)?kist\\w*|voor|van)\\b|\\s*[,;!?]|\\s*$)").matcher(t); while (m.find()) if (!m.group(1).strip().matches(stop)) { naam = m.group(1).strip(); break; } }
        }
        if (naam.matches("(?i)de|het|deze|die|mijn|in|en|voor|van|me|mij|ook")) naam = "";
        String sl = shulkerLabel(t);
        if (sl.matches("(?i)(?:shulker)?(?:box|boxes|boxen|doos|dozen)?")) sl = "";
        return new Materialen(naam.replaceAll("(?i)\\.litematic$", "").replaceAll("(?i)^\\d+\\s*(?:x|keer)\\s+", ""), t.toLowerCase(Locale.ROOT).contains("shulker") || !kist.isEmpty(), sl, kist, times(t));
    }
    /** Na de opdracht: de items in de shulkers (of kisten) die jij noemde leggen. Lege map = niets bekend om weg te leggen. */
    record Wegleggen(Map<String, Integer> items, boolean shulkers, String label, String kist) implements Step {
        public String titel() {
            String wat = items.isEmpty() ? "alles wat ik net haalde" : String.join(", ", items.entrySet().stream().map(e -> e.getValue() + "x " + e.getKey()).toList());
            return "Leg " + wat + " in " + (label.isEmpty() ? (shulkers ? "shulkerboxen hier" : "een kist") : (shulkers ? "shulker " : "kist ") + label)
                + (kist.isEmpty() ? "" : ", daarna de shulkers in de kist \"" + kist + "\"");
        }
    }
    /** De bestemming in een opdracht: "doe ze in shulker sh1", "in shulker 5 tot 11", "in een shulker", "in kist ijzer". Of null. */
    static Wegleggen destination(String text) {
        if (quickMaterials(text)) return null;
        var sc = storeChest(text); String kist = sc[0];
        String t = sc[1].toLowerCase(Locale.ROOT);
        String label = shulkerLabel(t);
        if (label.matches("(?i)(?:shulker)?(?:box|boxes|boxen|doos|dozen)")) label = "";
        boolean sh = t.matches("(?s).*\\b(?:in|naar)\\s+(?:een\\s+|de\\s+|mijn\\s+|het\\s+)?(?:lege\\s+|nieuwe\\s+)?shulker\\w*\\b.*");
        boolean chest = !sh && t.matches("(?s).*\\b(?:in|naar)\\s+(?:een\\s+|de\\s+|mijn\\s+|het\\s+)?(?:kist(?:en)?|vat(?:en)?|barrels?)\\b.*");
        if (!sh && !(chest && !label.isEmpty())) return null;
        if (!kist.isEmpty()) sh = true;
        return new Wegleggen(Map.of(), sh, label, kist);
    }
    /** Hangt de bestemming uit de opdracht achter het plan, met de items die het plan maakt of haalt. */
    /** Wat het taalmodel er zelf bij verzon, eruit: toetsen die je niet noemde (2-1: "Druk op G" opende een menu en alles stond stil), en
     *  een kist die je met coördinaten noemde en die hij anders overschreef. */
    static Plan zoalsGezegd(Plan p, String text) {
        if (p.vraag() != null) return p;
        String t = " " + text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9-]+", " ") + " ";
        var steps = new ArrayList<Step>(); long legs = p.steps().stream().filter(x -> x instanceof Leg).count();
        var m = java.util.regex.Pattern.compile("(?<= )(-?\\d+) (-?\\d+) (-?\\d+)(?= )").matcher(t); String pos = m.find() ? m.group() : null; if (pos != null && m.find()) pos = null;
        boolean naarKist = t.matches(".* (kist|chest|barrel|ton) (op|bij|at)? ?-?\\d+ -?\\d+ -?\\d+ .*") && !t.matches(".* (uit|van|from) (de |het |een |the )?(kist|chest|barrel|ton) .*");
        for (var x : p.steps()) {
            if (x instanceof Toets k && !t.contains(" " + k.toets().toLowerCase(Locale.ROOT) + " ") && !t.matches(".* (flight|vlieg|vliegen) .*")) continue;
            steps.add(x instanceof Leg l && legs == 1 && pos != null && naarKist && !pos.equals(l.plek()) ? new Leg(l.item(), pos, l.aantal()) : x);
        }
        return steps.equals(p.steps()) ? p : new Plan(steps, p.uitleg(), null);
    }
    static Plan withDestination(Plan p, String text) {
        var d = destination(text);
        if (d == null || p.vraag() != null || p.steps().stream().anyMatch(x -> x instanceof Wegleggen || x instanceof Materialen || x instanceof Leg)) return p;
        var items = new LinkedHashMap<String, Integer>();
        for (var x : p.steps()) {
            if (x instanceof Maak m) items.merge(m.item(), m.aantal(), Integer::sum);
            else if (x instanceof Pak m) items.merge(m.item(), m.aantal(), Integer::sum);
            else if (x instanceof Verwerk m) items.merge(SMELT.getOrDefault(m.item().replace("minecraft:", ""), m.item()), m.aantal(), Integer::sum);
        }
        if (items.isEmpty()) return p;
        var steps = new ArrayList<>(p.steps()); steps.add(new Wegleggen(items, d.shulkers(), d.label(), d.kist()));
        return new Plan(steps, p.uitleg(), null);
    }
    // Kleine bouwstenen waarmee het taalmodel zelf speelt (stap voor stap, met terugkoppeling).
    record Breek(Pos pos) implements Step {
        public String titel() { return "Breek het blok op " + pos; }
        @Override public boolean risico() { return true; }
    }
    record Plaats(String item, Pos pos) implements Step {
        public String titel() { return "Zet " + item + " op " + pos; }
    }
    record Maak(String item, int aantal) implements Step {
        public String titel() { return "Craft " + aantal + "x " + item; }
    }
    /** Complete set gear maken, enchanten, Mending erop en aantrekken (timon 23-12). */
    record Uitrusting() implements Step {
        public String titel() { return "Gear maken: diamond set enchanten, Mending erop en aantrekken"; }
    }
    /** Gear naar netherite (ingots maken, zo nodig ancient debris halen) en weer aantrekken (timon 23-12). */
    /** Door een te lopen gang (trap, nooit naast lava) naar een punt; niet vliegen (in de nether, terug naar het portaal). */
    record Gang(int x, int y, int z) implements Step {
        public String titel() { return "Door een gang naar " + x + " " + y + " " + z; }
    }
    /** Hele sets gear van niets tot netherite, van begin tot eind zelf (timon 24-12: "ik wil het aan mijn bot vragen").
     * extra: niet om aan te trekken maar voor in een kist; verder: een onderbroken opdracht afmaken. */
    record GearSet(int aantal, boolean armor, boolean tools, boolean extra, boolean verder, boolean diamond, String stuk, Map<String, Integer> wens, String plek) implements Step {
        GearSet(int aantal, boolean armor, boolean tools, boolean extra, boolean verder, boolean diamond) { this(aantal, armor, tools, extra, verder, diamond, null, null, null); }
        GearSet(int aantal, boolean armor, boolean tools, boolean extra, boolean verder) { this(aantal, armor, tools, extra, verder, false); }
        /** Alleen de twee pickaxes voor de bot zelf: Fortune 3 en Silk Touch, met books op wat hij al heeft. */
        boolean pickaxes() { return stuk != null && wens == null; }
        public String titel() {
            if (pickaxes()) return (verder ? "Verder met: " : "Maken: ") + "een Fortune 3 en een Silk Touch pickaxe voor mezelf";
            if (stuk != null) return (verder ? "Verder met: " : "Maken: ") + stuk.replace("minecraft:", "").replace('_', ' ') + " met " + wishText(wens) + (plek == null ? "" : ", in de kist bij " + plek);
            String w = (diamond ? "diamond " : "netherite ") + (armor && tools ? "gear set" : armor ? "armor set" : "tool set");
            return (verder ? "Verder met: " : "Maken: ") + aantal + "x " + (extra ? "extra " : "") + w + " (enchanted)";
        }
    }
    private static final Map<String, Integer> AANTAL = Map.ofEntries(Map.entry("een", 1), Map.entry("één", 1), Map.entry("wat", 2), Map.entry("paar", 2), Map.entry("twee", 2),
        Map.entry("drie", 3), Map.entry("vier", 4), Map.entry("vijf", 5), Map.entry("zes", 6));
    private static final Set<String> GEAR_WORDS = Set.of("kan", "kun", "wil", "je", "jij", "ik", "even", "graag", "alsjeblieft", "aub", "maak", "maken", "craft", "regel", "voor", "mij", "me", "mijn", "de", "het",
        "nog", "extra", "ectra", "nieuwe", "nieuw", "opnieuw", "volledige", "volle", "complete", "full", "hele", "netherite", "diamond", "eigen", "daarna", "jezelf", "armor", "armour", "gear", "set", "sets", "tools", "tool", "en", "met",
        "ook", "ben", "dood", "alles", "alle", "enchanted", "enchants", "erbij", "dan", "nu", "a", "stuks", "gewoon", "weer", "helemaal", "begin");
    /** Herkent een gear-opdracht in gewone taal ("maak 2 extra armor sets", "ik ben dood, maak mijn gear opnieuw"), of null.
     * Alleen als elk woord erbij past, zodat "maak een kist voor mijn gear" gewoon naar het taalmodel gaat. */
    /** Eén of meer gear-opdrachten in één zin: "maak diamond tools en een extra diamond armor set" wordt twee stappen. Leeg = geen. */
    static List<Step> gearOrders(String text) {
        var parts = text.split("(?i)\\s*(,|\\ben)?\\s*\\bdaarna\\b\\s*|\\s*(,|\\ben\\b)\\s*(?=(een |nog een |\\d+ )?extra\\b)");
        if (parts.length > 1) {
            var out = new ArrayList<Step>(); boolean diamond = text.toLowerCase(Locale.ROOT).contains("diamond") && !text.toLowerCase(Locale.ROOT).contains("netherite");
            for (var p : parts) {
                var g = gearOrder(p.toLowerCase(Locale.ROOT).contains("maak") ? p : "maak " + p);
                if (g == null) { out.clear(); break; }
                out.add(diamond ? new GearSet(g.aantal(), g.armor(), g.tools(), g.extra(), g.verder(), true) : g);
            }
            if (!out.isEmpty()) return out;
        }
        var one = gearOrder(text); return one == null ? List.of() : List.of(one);
    }
    /** Maakt deze stap uit een noodplan de opdracht groter? Hele klussen en gear maken mag alleen als jij er zelf om vroeg. */
    static boolean enlarges(Step s, List<Step> asked) {
        if (asked.contains(s)) return false;
        return switch (s) {
            case GearSet g -> true; case Uitrusting u -> true; case Netherite n -> true; case Boeken b -> true; case EigenOpslag o -> true;
            case Materialen m -> true; case Lijst l -> true; case Verkoop v -> true; case Koop k -> true; case Wegleggen w -> true; case Graaf g -> true;
            case Maak m -> m.aantal() > 64 || m.item() != null && m.item().matches("(minecraft:)?(diamond|netherite)_.*");
            case Mijn m -> m.aantal() > 16;
            default -> false;
        };
    }
    /** De eigen opslag van de bot bij de base. kijk: alleen zeggen waar hij komt. */
    record EigenOpslag(int aantal, boolean kijk, Pos plek) implements Step { public String titel() { return kijk ? "Plek zoeken voor mijn eigen opslag" : "Eigen opslag bouwen: " + aantal + " dubbele kisten"; } }
    /** Jij zegt dat de diamond gear die de bot bij zich heeft van hem is: dan mag hij die verder enchanten en telt hij die mee. */
    record EigenGear(Pos uit) implements Step { EigenGear() { this(null); } public String titel() { return uit == null ? "Onthouden dat deze gear van mij is" : "Mijn eigen gear terugpakken"; } }
    private static final java.util.regex.Pattern GEAR_TERUG = java.util.regex.Pattern.compile("pak (?:je|jouw) (?:eigen )?gear terug uit (?:de kist (?:bij|op) )?(-?\\d+)[ ,]+(-?\\d+)[ ,]+(-?\\d+)");
    static EigenGear ownGearOrder(String text) {
        var gt = GEAR_TERUG.matcher(text.toLowerCase(Locale.ROOT).strip().replaceAll("[.!?]+$", "").replaceAll("^@ai ", ""));
        if (gt.matches()) return new EigenGear(coords(gt.group(1) + " " + gt.group(2) + " " + gt.group(3)));
        return text.toLowerCase(Locale.ROOT).strip().replaceAll("[.!?]+$", "").matches("(deze|die|je|jouw) (diamond )?(tools|gear|spullen)( die je bij je hebt)? zijn van (jou|jezelf)") ? new EigenGear() : null;
    }
    /** "bouw eigen opslag", "bouw eigen opslag van 14 dubbele kisten op x y z", "waar komt je eigen opslag", of null. */
    static EigenOpslag ownStoreOrder(String text) {
        String t = text.toLowerCase(Locale.ROOT).strip().replaceAll("[.!?]+$", "");
        if (t.matches("waar komt (je|jouw) eigen (opslag|storage)")) return new EigenOpslag(OwnStore.WANT, true, null);
        var m = java.util.regex.Pattern.compile("(?:bouw|maak) (?:je |jouw |een )?eigen (?:opslag|storage)(?: van (\\d{1,2}) (?:dubbele kisten|dubbelkisten|double chests))?(?: op (-?\\d+) (-?\\d+) (-?\\d+))?").matcher(t);
        if (!m.matches()) return null;
        return new EigenOpslag(m.group(1) == null ? OwnStore.WANT : Math.clamp(Integer.parseInt(m.group(1)), 1, OwnStore.WANT), false, m.group(2) == null ? null : new Pos(Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4))));
    }
    static String wishText(Map<String, Integer> wens) {
        var out = new ArrayList<String>();
        wens.forEach((k, v) -> out.add(k.replace("minecraft:", "").replace('_', ' ') + (MAX_ENCHANT.getOrDefault(k, 1) > 1 ? " " + v : "")));
        return String.join(", ", out);
    }
    static final Map<String, Integer> MAX_ENCHANT = Map.ofEntries(Map.entry("minecraft:protection", 4), Map.entry("minecraft:fire_protection", 4), Map.entry("minecraft:blast_protection", 4), Map.entry("minecraft:projectile_protection", 4),
        Map.entry("minecraft:thorns", 3), Map.entry("minecraft:unbreaking", 3), Map.entry("minecraft:mending", 1), Map.entry("minecraft:respiration", 3), Map.entry("minecraft:aqua_affinity", 1), Map.entry("minecraft:feather_falling", 4),
        Map.entry("minecraft:depth_strider", 3), Map.entry("minecraft:sharpness", 5), Map.entry("minecraft:smite", 5), Map.entry("minecraft:bane_of_arthropods", 5), Map.entry("minecraft:knockback", 2), Map.entry("minecraft:fire_aspect", 2),
        Map.entry("minecraft:looting", 3), Map.entry("minecraft:sweeping_edge", 3), Map.entry("minecraft:efficiency", 5), Map.entry("minecraft:silk_touch", 1), Map.entry("minecraft:fortune", 3));
    /** "maak een fortune 3 pickaxe en een silk touch pickaxe voor jezelf". */
    private static final java.util.regex.Pattern PICKS = java.util.regex.Pattern.compile("(?:maak|craft) (?:een )?(?:fortune(?: 3)? (?:diamond )?pickaxe en (?:een )?silk touch (?:diamond )?pickaxe|silk touch (?:diamond )?pickaxe en (?:een )?fortune(?: 3)? (?:diamond )?pickaxe) voor (?:jezelf|mezelf|jou|de bot)");
    private static final java.util.regex.Pattern PIECE = java.util.regex.Pattern.compile("^(?:kan je |kun je |wil je )?(?:maak|craft) (?:een |1 )?(?:extra |nieuwe )?diamond (helmet|chestplate|leggings|boots|sword|pickaxe|axe|shovel) met (.+?)(?: (?:voor )?in (?:de |het |mijn )?(.+))?$");
    /** "maak een diamond shovel met silk touch, efficiency 5, unbreaking 3 en mending voor in de shulker op x y z": één stuk met
     * precies deze enchants (Mending komt er altijd bij). Null = geen zo'n opdracht; een fout in de enchants geeft een melding. */
    static GearSet pieceOrder(String text) {
        if (PICKS.matcher(text.toLowerCase(Locale.ROOT).strip().replaceAll("[.!?]+$", "").replaceAll("\\s+", " ")).matches()) return new GearSet(1, false, true, false, false, true, "minecraft:diamond_pickaxe", null, null);
        String t = text.toLowerCase(Locale.ROOT).strip().replaceAll("[.!?]+$", "").replaceAll("\\s+", " "); boolean zelf = t.endsWith(" voor jezelf");
        var m = PIECE.matcher(t.replaceAll(" voor jezelf$", ""));
        if (!m.matches()) return null;
        String kind = m.group(1), plek = m.group(3);
        if (plek != null) { var at = java.util.regex.Pattern.compile("(-?\\d+)[ ,]+(-?\\d+)[ ,]+(-?\\d+)$").matcher(plek); if (at.find()) plek = at.group(1) + " " + at.group(2) + " " + at.group(3); }
        var wens = wishes(kind, m.group(2));
        boolean armor = Set.of("helmet", "chestplate", "leggings", "boots").contains(kind);
        return new GearSet(1, armor, !armor, !zelf, false, true, "minecraft:diamond_" + kind, wens, plek);
    }
    private static int distance(String a, String b) { int s = ClientMods.score(a, b); return s == 0 ? 0 : s == 1 ? Math.abs(a.length() - b.length()) : s - 2; }
    /** Enchants uit gewone taal, ook zonder komma's en met een typefout ("efficency 5 unbresking 3"). */
    static Map<String, Integer> wishes(String kind, String text) {
        boolean zonder = text.matches("(?s).*\\bzonder mending\\b.*"); text = text.replaceAll("(en |, ?)?\\bzonder mending\\b", " ");
        var words = text.replaceAll("[^a-z0-9 ]", " ").strip().split(" +"); var out = new LinkedHashMap<String, Integer>();
        for (int i = 0; i < words.length; ) {
            if (words[i].equals("en") || words[i].equals("met")) { i++; continue; }
            String hit = null; int len = 0, best = 3;
            for (int n = Math.min(3, words.length - i); n >= 1; n--) {
                String w = String.join("_", Arrays.copyOfRange(words, i, i + n));
                for (var k : MAX_ENCHANT.keySet()) { String name = k.substring(10); int d = distance(w, name); if (d < best && d <= name.length() / 5) { best = d; hit = k; len = n; } }
            }
            if (hit == null) throw new IllegalArgumentException("De enchant \"" + words[i] + "\" ken ik niet.");
            i += len; int max = MAX_ENCHANT.get(hit), lv = max;
            if (i < words.length) { int r = List.of("i", "ii", "iii", "iv", "v").indexOf(words[i]) + 1; if (r > 0) { lv = r; i++; } else if (words[i].matches("\\d{1,3}")) { lv = Integer.parseInt(words[i]); i++; } }
            String nice = hit.substring(10).replace('_', ' ');
            if (lv < 1 || lv > max) throw new IllegalArgumentException("Het hoogste level van " + nice + " is " + max + ".");
            if (!Gear.Books.applies(kind, hit)) throw new IllegalArgumentException("De enchant " + nice + " kan niet op een " + kind + ".");
            if (Gear.Books.conflicts(out, hit)) throw new IllegalArgumentException("De enchant " + nice + " gaat niet samen met de andere enchants die je noemt.");
            out.put(hit, lv);
        }
        out.remove("minecraft:mending"); if (!zonder) out.put("minecraft:mending", 1); // als laatste, en altijd tenzij je "zonder mending" zegt
        return out;
    }
    static GearSet gearOrder(String text) {
        boolean diamond = false; int n = 0; boolean set = false, plural = false, armor = false, gear = false, tools = false, extra = false, mine = false, make = false;
        for (String w : text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}0-9]+", " ").strip().split(" ")) {
            if (w.matches("\\d{1,2}")) { n = Integer.parseInt(w); continue; }
            if (AANTAL.containsKey(w)) { n = Math.max(n, AANTAL.get(w)); continue; }
            if (!GEAR_WORDS.contains(w)) return null;
            switch (w) {
                case "set" -> set = true;
                case "diamond" -> diamond = true;
                case "sets" -> { set = true; plural = true; }
                case "armor", "armour" -> armor = true;
                case "gear" -> gear = true;
                case "tools", "tool" -> tools = true;
                case "extra", "ectra", "nog", "erbij" -> extra = true;
                case "mijn", "opnieuw", "dood" -> mine = true;
                case "maak", "maken", "craft", "regel", "wil" -> make = true;
                default -> { }
            }
        }
        if (!(set || gear || armor || tools) || !(make || set || mine || text.strip().equalsIgnoreCase("gear"))) return null;
        if (diamond && !make) return null;
        if (n == 0) n = plural ? 2 : 1;
        n = Math.max(1, Math.min(10, n));
        boolean all = gear || !armor && !tools;
        return new GearSet(n, all || armor, all || tools, (extra || n > 1) && !(mine && n == 1), false, diamond);
    }
    /** Books enchanten op de table en nuttige enchants met het anvil op de netherite gear zetten. */
    record Boeken(boolean alleenOpZetten) implements Step {
        public String titel() { return alleenOpZetten ? "Books op de gear zetten" : "Books enchanten en op de gear zetten"; }
    }
    /** Iets verkopen voor emeralds bij de villagers (geen librarians). */
    record Mijn(String item, int aantal) implements Step {
        public String titel() { return "Minen: " + aantal + "x " + item.replace('_', ' '); }
    }
    /** "mine 20 diamonds", "haal 64 lapis uit de grond": direct minen, of null. */
    static Mijn mineOrder(String text) {
        var m = java.util.regex.Pattern.compile("(?:kan je |kun je |ga )?(?:mine|min|mijn|graaf|delf|ga)(?:en)? (?:even |nog )?(?:(\\d{1,3}) )?(diamonds?|diamanten|lapis(?: lazuli)?|iron(?: ore)?|raw iron|coal(?: ore)?)(?: minen| mijnen)?[.!?]?").matcher(text.toLowerCase(Locale.ROOT).strip());
        if (!m.matches()) return null;
        if (m.group(2).contains("iron") || m.group(2).startsWith("coal")) return new Mijn(m.group(2).contains("iron") ? "raw_iron" : "coal", Math.max(1, m.group(1) == null ? 32 : Integer.parseInt(m.group(1))));
        return new Mijn(m.group(2).startsWith("lapis") ? "lapis_lazuli" : "diamond", Math.max(1, m.group(1) == null ? m.group(2).startsWith("lapis") ? 64 : 24 : Integer.parseInt(m.group(1))));
    }
    record Verkoop(int emeralds, String item) implements Step {
        public String titel() { return "Verkopen: " + item + " voor " + emeralds + " emeralds"; }
    }
    /** Een enchanted book kopen bij een librarian. */
    record Koop(int aantal, String enchant, int level) implements Step {
        public String titel() { return "Kopen: " + aantal + "x " + enchant + (level > 0 ? " " + level : ""); }
    }
    record Netherite() implements Step {
        public String titel() { return "Gear naar netherite: ingots maken (zo nodig ancient debris halen) en upgraden"; }
    }
    record GebruikBlok(Pos pos) implements Step {
        public String titel() { return "Rechtsklik op het blok op " + pos; }
    }
    record Opruimen() implements Step {
        public String titel() { return "Inventaris gesorteerd in kisten leggen"; }
    }
    /** "ruim de base op": mijn eigen neergezette shulkers bij base1 oppakken en in kisten leggen (timon 25-12). */
    /** "ruim de testkisten op": losse spullen uit mijn testkisten in shulkers in kist "test spullen", lege testkisten weg (timon 26-12). */
    /** Na doodgaan: mijn spullen ophalen waar ik stierf. */
    record Terughalen(Pos plek) implements Step { public String titel() { return "Mijn spullen ophalen bij " + plek; } }
    record Aantrekken() implements Step { public String titel() { return "Armor aantrekken"; } }
    record TestOpruimen() implements Step { public String titel() { return "Testkisten opruimen in kist test spullen"; } }
    /** "ruim je kisten op": alleen de chests die ik zelf neerzette (timon 31-12). */
    record KistenOpruimen() implements Step { public String titel() { return "Mijn zelf geplaatste chests opruimen"; } }
    static boolean chestsOrder(String text) { return text.toLowerCase(Locale.ROOT).strip().replaceAll("[.!?]+$", "").matches("(ruim|haal) (al )?(je|jouw) (eigen |zelf geplaatste |geplaatste )?(kisten|chests)( die je (zelf )?(hebt )?geplaatst( hebt)?)? (op|weg)"); }
    record BaseOpruimen(List<String> ids) implements Step {
        public String titel() { return "Mijn shulkers bij de base opruimen"; }
    }
    record Onthoud(String naam) implements Step {
        public String titel() { return "Onthoud deze plek als " + naam; }
    }
    record Vraag(String vraag) implements Step {
        public String titel() { return "Vraag: " + vraag; }
    }
    /** Verplaatsen ten opzichte van waar de speler op dat moment is. oost = +x, zuid = +z (noord is -z). */
    record Beweeg(int oost, int omhoog, int zuid, boolean vliegen) implements Step {
        public String titel() {
            var parts = new ArrayList<String>();
            if (zuid != 0) parts.add(Math.abs(zuid) + (zuid < 0 ? " noord" : " zuid"));
            if (oost != 0) parts.add(Math.abs(oost) + (oost > 0 ? " oost" : " west"));
            if (omhoog != 0) parts.add(Math.abs(omhoog) + (omhoog > 0 ? " omhoog" : " omlaag"));
            return (vliegen ? "Vlieg " : "Loop ") + (parts.isEmpty() ? "nergens heen" : String.join(", ", parts));
        }
    }
    /** Eén toets indrukken en loslaten, zoals jij een sneltoets van een mod gebruikt (bijvoorbeeld V voor Meteor Flight). */
    record Toets(String toets) implements Step {
        public String titel() { return "Druk op " + toets.toUpperCase(Locale.ROOT); }
    }
    record Wacht(int seconden) implements Step {
        public String titel() { return "Wacht " + seconden + " s"; }
    }

    /** Wat de controle over de wereld moet weten. */
    interface Context {
        Pos place(String name);
        /** Twee hoeken (inclusief) van een gebied: "markering" (met "@ai hoek" aangewezen), "minihud" (een box-vorm van MiniHUD)
         * of "litematica" (de huidige selectie). Gooit een uitleg als het gebied er niet is. */
        Pos[] area(String source);
        boolean block(String id);
        boolean item(String id);
        int minY();
        int maxY();
        /** De stappen (JSON-array) van een eigen vaardigheid die eerder lukte, of null. */
        default String skill(String name) { return null; }
    }

    /** Herkent "graaf/mine het gebied in de minihud box (of litematica-selectie, markering) uit" zonder taalmodel. */
    static String quickArea(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        if (!t.matches(".*\\b(mine|minen|graaf|graven|uitgraven|leeg|dig|uithakken|weghalen)\\b.*")) return null;
        if (t.contains("minihud") || t.contains("mini hud") || t.contains("box") && !t.contains("litematica")) return "minihud";
        if (t.contains("litematica") || t.contains("selectie")) return "litematica";
        if (t.contains("markering") || t.contains("hoeken")) return "markering";
        return null;
    }
    /** "ga naar de xp farm", "vlieg naar de nether portal", "ga naar 100 64 -20": de plek (naam of "x y z"), of null. */
    static String quickGo(String text) {
        var m = java.util.regex.Pattern.compile("(?i)^(?:@?ai\\s+)?(?:kan je |wil je |kun je )?(?:(?:ga|vlieg|loop|reis|breng me)\\s+)?(?:eens |even |nu |terug )*naar\\s+(.+?)(?:\\s+(?:gaan|vliegen|lopen|toe|reizen))?\\s*[.!?]*$").matcher(text.strip());
        if (!m.matches()) return null;
        String p = m.group(1).toLowerCase(Locale.ROOT).replaceAll("^(de|het|mijn|een)\\s+", "").strip();
        return p.isEmpty() || p.split("\\s+").length > 5 ? null : p;
    }
    /** "ga naar 100 64 -20": een positie, of null. */
    static Pos coords(String p) {
        var m = java.util.regex.Pattern.compile("^(-?\\d+)[ ,]+(-?\\d+)[ ,]+(-?\\d+)$").matcher(p.strip());
        return m.matches() ? new Pos(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))) : null;
    }
    /** "verzamel 4 warped_stem, 8 moss_block en 16 clay in kist test vers": een lijst van minstens twee items, of null. */
    static Lijst quickList(String text) {
        String t = text.toLowerCase(Locale.ROOT).strip().replaceAll("[.!?]$", "");
        var m = java.util.regex.Pattern.compile("^(?:kan je |kun je |wil je )?(?:verzamel|haal)(?:en)? (.+?)(?: in (?:de )?kist (?:met (?:het )?label )?\"?([a-z0-9 _-]+?)\"?)?( vers| zelf)?$").matcher(t.replaceAll(" (los|zonder shulkers)\\b", ""));
        if (!m.matches()) return null;
        var items = new java.util.LinkedHashMap<String, Integer>();
        for (var part : m.group(1).split("\\s*(?:,|\\ben\\b)\\s*")) {
            var pm = java.util.regex.Pattern.compile("^(\\d{1,4})x? ([a-z_ ]+)$").matcher(part.strip());
            if (!pm.matches()) return null;
            String w = pm.group(2).strip().replace(' ', '_'); w = SMELT_NL.getOrDefault(w, w);
            if (w.matches(".*(stem|log|bucket|ball|block)s")) w = w.substring(0, w.length() - 1); // nether_bricks, oak_planks blijven zo
            if (w.equals("clay")) w = "clay_ball"; if (w.equals("moss")) w = "moss_block"; if (w.equals("powder_snow")) w = "powder_snow_bucket";
            items.merge(w, Math.max(1, Math.min(Integer.parseInt(pm.group(1)), 64 * 27)), Integer::sum);
        }
        // Eén soort mag ook, als er een kist bij staat (gezien 24-12: "verzamel 64 sand in kist t1 vers" ging naar het taalmodel
        // en dat zocht een plek "t1 vers").
        if (items.size() < 2 && m.group(2) == null) return null;
        // "los" of "zonder shulkers": alles los in de kist, geen shulkerboxes nodig (gezien 26-12: shells op, en lijsten konden niet).
        boolean los = t.matches(".* (los|zonder shulkers)\\b.*");
        return new Lijst(items, m.group(2) == null ? "test" : m.group(2).strip(), m.group(3) != null, los);
    }
    /** "verzamel 20 clay_ball", "haal 64 sand", "hak 32 oak logs": iets uit de wereld (of je kisten) halen, of null. Gezien: het
     * taalmodel maakte hier alleen "ga naar clay" van en zei toen "Klaar". */
    static Maak quickCollect(String text) {
        var m = java.util.regex.Pattern.compile("(?:kan je |kun je |wil je |ga )?(?:verzamel|haal|pak|zoek|mine|mijn|graaf|hak|farm)(?:en)? (?:even |nog |mij |me )?(\\d{1,4})x? (?:stuks? |blokken )?([a-z_ ]+?)(?: (?:halen|minen|hakken|verzamelen))?[.!?]?")
            .matcher(text.toLowerCase(Locale.ROOT).strip());
        if (!m.matches()) return null;
        String w = m.group(2).strip().replace(' ', '_'); w = SMELT_NL.getOrDefault(w, w);
        for (var id : new String[] { w, w.replaceAll("s$", ""), w.equals("clay") ? "clay_ball" : w, w.equals("moss") ? "moss_block" : w, w.equals("iron") || w.equals("iron_ore") ? "raw_iron" : w })
            if (Resources.blockFor(id) != null) return new Maak(id, Math.max(1, Math.min(Integer.parseInt(m.group(1)), 64 * 36)));
        if (w.matches("iron_ingots?")) return new Maak("iron_ingot", Math.max(1, Math.min(Integer.parseInt(m.group(1)), 64 * 36)));
        return null;
    }
    /** "maak een iron pickaxe", "craft 16 torches", "kan je een stone axe maken": direct craften, of null. */
    static Maak quickCraft(String text, Context ctx) {
        String t = text.toLowerCase(Locale.ROOT);
        if (!t.matches(".*\\b(craft\\w*|maak|maken|maakt)\\b.*") || quickMaterials(text)) return null;
        String[] w = t.replaceAll("[^a-z0-9_ ]", " ").strip().split("\\s+");
        int n = 1;
        for (var x : w) if (x.matches("\\d{1,4}x?")) { n = Integer.parseInt(x.replace("x", "")); break; }
        for (int len = 4; len >= 1; len--)
            for (int i = 0; i + len <= w.length; i++) {
                String id = String.join("_", java.util.Arrays.copyOfRange(w, i, i + len));
                if (id.matches(".*\\d.*")) continue;
                for (var cand : new String[] { id, id.replaceAll("es$", ""), id.replaceAll("s$", "") })
                    if (cand.length() > 2 && ctx.item(cand)) return new Maak(cand, Math.max(1, Math.min(n, 64 * 36)));
            }
        return null;
    }
    /** Wat er uit de oven komt (de gewone dingen). */
    static final Map<String, String> SMELT = Map.ofEntries(Map.entry("sand", "glass"), Map.entry("red_sand", "glass"), Map.entry("cobblestone", "stone"),
        Map.entry("stone", "smooth_stone"), Map.entry("raw_iron", "iron_ingot"), Map.entry("raw_gold", "gold_ingot"), Map.entry("raw_copper", "copper_ingot"),
        Map.entry("clay_ball", "brick"), Map.entry("netherrack", "nether_brick"), Map.entry("cactus", "green_dye"), Map.entry("kelp", "dried_kelp"),
        Map.entry("wet_sponge", "sponge"), Map.entry("sandstone", "smooth_sandstone"), Map.entry("quartz_block", "smooth_quartz"), Map.entry("oak_log", "charcoal"),
        Map.entry("cobbled_deepslate", "deepslate"), Map.entry("clay", "terracotta"), Map.entry("stone_bricks", "cracked_stone_bricks"), Map.entry("basalt", "smooth_basalt"));
    static final Map<String, String> SMELT_NL = Map.ofEntries(Map.entry("zand", "sand"), Map.entry("rood_zand", "red_sand"), Map.entry("rode_zand", "red_sand"),
        Map.entry("keien", "cobblestone"), Map.entry("kei", "cobblestone"), Map.entry("steen", "stone"), Map.entry("ruw_ijzer", "raw_iron"), Map.entry("ijzer", "raw_iron"),
        Map.entry("ijzererts", "raw_iron"), Map.entry("ruw_goud", "raw_gold"), Map.entry("goud", "raw_gold"), Map.entry("gouderts", "raw_gold"), Map.entry("ruw_koper", "raw_copper"),
        Map.entry("koper", "raw_copper"), Map.entry("kopererts", "raw_copper"), Map.entry("klei", "clay_ball"), Map.entry("kleiballen", "clay_ball"), Map.entry("cactussen", "cactus"),
        Map.entry("kelp", "kelp"), Map.entry("zandsteen", "sandstone"), Map.entry("eikenhout", "oak_log"), Map.entry("stenen_bakstenen", "stone_bricks"));
    /** "smelt 192 sand (en doe het in shulker 6)": met bestemming haalt Gather het zand, smelt het in jouw smelter en legt
     * het glas weg; zonder bestemming alleen smelten. Of null. */
    static Plan quickSmelt(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        var m = java.util.regex.Pattern.compile("\\b(?:smelt\\w*|bak|bakken)\\s+(?:(\\d{1,5})x?\\s+)?(?:stuks?\\s+)?([a-z_ ]+?)(?=$|[.,!]|\\s+(?:en|in|naar|tot|om|doe|leg|zet|stop)\\b)").matcher(t);
        if (!m.find()) return null;
        int n = m.group(1) == null ? 64 : Integer.parseInt(m.group(1));
        String in = m.group(2).strip().replace(' ', '_');
        in = SMELT_NL.getOrDefault(in, in); // "smelt 32 zand" (gezien: dat ging naar het taalmodel, dat het zand niet vond)
        if (!SMELT.containsKey(in) && in.endsWith("s") && SMELT.containsKey(in.substring(0, in.length() - 1))) in = in.substring(0, in.length() - 1);
        String out = SMELT.get(in);
        if (out == null) return null;
        var d = destination(text);
        if (d == null) return new Plan(List.of(new Verwerk(in, n)), "", null);
        // Eerst echt smelten, dan het resultaat wegleggen (anders pakt hij glas dat al in je kisten lag).
        return new Plan(List.of(new Verwerk(in, n), new Wegleggen(Map.of(out, n), d.shulkers(), d.label(), d.kist())), "", null);
    }
    /** "leg shulker 19 (terug) in de kist (bij -1776 64 -2987)": één shulker op ID wegleggen. Of null. */
    static Leg quickShulkerBack(String text) {
        var m = java.util.regex.Pattern.compile("(?i)\\b(?:leg|doe|stop|zet)\\s+shulker\\s+([a-z]*\\d+)\\s+(?:weer\\s+)?(?:terug\\s+)?in\\s+(?:de\\s+|een\\s+|zijn\\s+)?(?:kist|vat)(?:\\s+(?:bij|op)\\s+(-?\\d+)[ ,]+(-?\\d+)[ ,]+(-?\\d+))?").matcher(text);
        if (!m.find()) return null;
        return new Leg("shulker#" + m.group(1).toLowerCase(Locale.ROOT), m.group(2) == null ? null : m.group(2) + " " + m.group(3) + " " + m.group(4));
    }
    /** "haal het water weg in de minihud box": "water", "lava" of null. */
    static String fluidIn(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        if (!t.matches(".*\\b(water|lava)\\b.*") || !t.matches(".*\\b(weg\\w*|leeg\\w*|droog\\w*|dicht\\w*|eruit)\\b.*")) return null;
        return t.matches(".*\\blava\\b.*") && !t.matches(".*\\bwater\\b.*") ? "lava" : "water";
    }
    static Plan area(String source, Context ctx) { return area(source, "alles", ctx); }
    static Plan area(String source, String blok, Context ctx) {
        var o = new JsonObject();
        String where = source.equals("minihud") ? "de MiniHUD-box" : source.equals("litematica") ? "de Litematica-selectie" : "de markering";
        o.addProperty("uitleg", blok.equals("alles") ? "Het gebied uit " + where + " uitgraven." : "Het " + blok + " uit " + where + " weghalen.");
        var st = new JsonArray(); var g = new JsonObject();
        g.addProperty("actie", "graaf_gebied"); g.addProperty("selectie", source); g.addProperty("blok", blok); st.add(g);
        o.add("stappen", st);
        return parse(o.toString(), ctx);
    }

    boolean risico() { return steps.stream().anyMatch(Step::risico); }

    /** Haalt het eerste JSON-object uit een antwoord, ook als het model er tekst of codeblokken omheen zet. */
    static JsonObject extract(String text) {
        if (text == null) throw new IllegalArgumentException("Leeg antwoord van het taalmodel.");
        int start = text.indexOf('{');
        if (start < 0) throw new IllegalArgumentException("Het taalmodel gaf geen plan terug.");
        int depth = 0; boolean str = false, esc = false;
        for (int i = start; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (str) {
                if (esc) esc = false;
                else if (ch == '\\') esc = true;
                else if (ch == '"') str = false;
            } else if (ch == '"') str = true;
            else if (ch == '{') depth++;
            else if (ch == '}' && --depth == 0) {
                try { return JsonParser.parseString(text.substring(start, i + 1)).getAsJsonObject(); }
                catch (RuntimeException e) { throw new IllegalArgumentException("Het plan is geen geldige JSON."); }
            }
        }
        throw new IllegalArgumentException("Het plan is onvolledig.");
    }

    static Plan parse(String text, Context ctx) {
        JsonObject o = extract(text);
        String uitleg = string(o, "uitleg", 200, true);
        if (o.has("vraag") && !o.has("stappen")) return new Plan(List.of(), uitleg, string(o, "vraag", 200, false));
        if (!o.has("stappen") || !o.get("stappen").isJsonArray()) throw new IllegalArgumentException("Het plan mist stappen.");
        JsonArray arr = o.getAsJsonArray("stappen");
        if (arr.isEmpty()) throw new IllegalArgumentException("Het plan is leeg.");
        if (arr.size() > MAX_STEPS) throw new IllegalArgumentException("Maximaal " + MAX_STEPS + " stappen per plan.");
        List<Step> steps = new ArrayList<>();
        for (JsonElement e : arr) {
            if (!e.isJsonObject()) throw new IllegalArgumentException("Ongeldige stap.");
            var so = e.getAsJsonObject();
            // Een eigen vaardigheid: de stappen die eerder lukten, hier ingevoegd.
            if (so.has("actie") && so.get("actie").isJsonPrimitive() && so.get("actie").getAsString().equals("vaardigheid")) {
                String naam = string(so, "naam", 60, false);
                String json = ctx.skill(naam);
                if (json == null) throw new IllegalArgumentException("Ik ken geen vaardigheid \"" + naam + "\".");
                for (var se : JsonParser.parseString(json).getAsJsonArray())
                    if (se.isJsonObject() && !"vaardigheid".equals(se.getAsJsonObject().has("actie") ? se.getAsJsonObject().get("actie").getAsString() : "")) steps.add(step(se.getAsJsonObject(), ctx));
                continue;
            }
            var adj = aanpassen(so, ctx); if (adj != null) steps.add(adj);
            steps.add(step(so, ctx));
        }
        if (steps.size() > 40) throw new IllegalArgumentException("Te veel stappen.");
        return new Plan(List.copyOf(steps), uitleg, null);
    }

    /** "overslaan", "vervang" en "aantallen" bij verzamel_materialen, of null. */
    private static Aanpassen aanpassen(JsonObject s, Context ctx) {
        boolean oven = s.has("oven") && s.get("oven").isJsonPrimitive() && s.get("oven").getAsBoolean();
        if (!string(s, "actie", 32, true).endsWith("materialen")) return oven ? new Aanpassen(Set.of(), Map.of(), Map.of(), true) : null;
        var skip = new LinkedHashSet<String>(); var to = new LinkedHashMap<String, String>(); var n = new LinkedHashMap<String, Integer>();
        if (s.has("overslaan") && s.get("overslaan").isJsonArray()) for (var e : s.getAsJsonArray("overslaan")) skip.add(itemOfSter(e, ctx));
        if (s.has("vervang") && s.get("vervang").isJsonObject()) for (var e : s.getAsJsonObject("vervang").entrySet()) to.put(itemOfSter(new JsonPrimitive(e.getKey()), ctx), itemOfSter(e.getValue(), ctx));
        if (s.has("aantallen") && s.get("aantallen").isJsonObject()) for (var e : s.getAsJsonObject("aantallen").entrySet()) n.put(itemId(new JsonPrimitive(e.getKey()), ctx), Math.max(0, e.getValue().getAsInt()));
        return skip.isEmpty() && to.isEmpty() && n.isEmpty() && !oven ? null : new Aanpassen(skip, to, n, oven);
    }
    /** "waxed_*" en "*" blijven staan; pas bij de echte lijst is te zien welke items erop passen (zie passend). */
    private static String itemOfSter(JsonElement e, Context ctx) {
        String id = e.getAsString().toLowerCase(Locale.ROOT).strip().replace("minecraft:", "").replace(' ', '_');
        return id.matches("[a-z0-9_]*\\*[a-z0-9_]*\\*?") ? id : itemId(e, ctx);
    }
    /** De items die op een patroon met * passen, met wat ervoor in de plaats komt: ("waxed_*", "*") maakt van waxed_cut_copper cut_copper. */
    static Map<String, String> passend(String patroon, String naar, Collection<String> items) {
        var out = new LinkedHashMap<String, String>(); patroon = patroon.replace("minecraft:", ""); if (naar != null) naar = naar.replace("minecraft:", "");
        var p = java.util.regex.Pattern.compile(patroon.replace("*", "(.*)"));
        for (var i : items) {
            var m = p.matcher(i.replace("minecraft:", "")); if (!m.matches()) continue;
            out.put(i, naar == null ? "" : naar.contains("*") ? "minecraft:" + naar.replaceFirst("\\*", m.groupCount() > 0 ? m.group(1) : "").replace("*", "") : "minecraft:" + naar);
        }
        return out;
    }
    private static String itemId(JsonElement e, Context ctx) {
        String id = e.getAsString().toLowerCase(Locale.ROOT).strip().replace("minecraft:", "").replace(' ', '_');
        if (!ctx.item(id) && id.endsWith("s") && ctx.item(id.substring(0, id.length() - 1))) id = id.substring(0, id.length() - 1);
        if (!ctx.item(id)) throw new IllegalArgumentException("Onbekend item: " + id + ".");
        return id;
    }
    private static Step step(JsonObject s, Plan.Context ctx) {
        String actie = string(s, "actie", 32, false);
        if (LATER.contains(actie)) throw new IllegalArgumentException(actie + " komt in een volgende versie. Dit kan nu nog niet.");
        return switch (actie) {
            case "ga_naar" -> {
                if (s.has("plek")) {
                    String naam = name(string(s, "plek", 28, false));
                    if (Set.of("hier", "here", "huidige positie").contains(naam)) throw new IllegalArgumentException("Je bent al hier. Bedoel je een richting, zeg dan bijvoorbeeld \"20 blokken naar het noorden\".");
                    Pos p = ctx.place(naam);
                    if (p == null) throw new IllegalArgumentException("Ik ken geen plek met de naam " + naam + ".");
                    yield new GaNaar(naam, p);
                }
                yield new GaNaar(null, pos(s, "doel", ctx));
            }
            case "graaf_gebied" -> {
                Pos a, b;
                if (s.has("selectie")) {
                    String bron = string(s, "selectie", 20, false).toLowerCase(Locale.ROOT);
                    if (!Set.of("markering", "minihud", "litematica").contains(bron)) bron = "markering";
                    Pos[] m = ctx.area(bron);
                    a = m[0]; b = m[1];
                } else { a = pos(s, "van", ctx); b = pos(s, "tot", ctx); }
                String blok = s.has("blok") ? string(s, "blok", 40, false).replace("minecraft:", "") : "alles";
                if (blok.equals("terrain") || blok.equals("terrein")) blok = "alles";
                if (!blok.equals("alles") && !ctx.block(blok)) throw new IllegalArgumentException("Onbekend blok: " + blok + ".");
                long w = 1L + Math.abs(a.x - b.x), h = 1L + Math.abs(a.y - b.y), d = 1L + Math.abs(a.z - b.z);
                // Grote gebieden deelt de AI zelf op in stukken (Skills.sections).
                if (Math.max(w, d) > 1024 || h > 400 || w * h * d > 50_000_000L) throw new IllegalArgumentException("Maximaal 1024 blokken breed en 400 hoog.");
                yield new Graaf(a, b, blok);
            }
            case "hak_bomen" -> new Hak(integer(s, "aantal", 1, 2304), s.has("straal") ? integer(s, "straal", 4, 48) : 24);
            case "haal_uit_kist" -> {
                String item = string(s, "item", 48, false).replace("minecraft:", "");
                if (!ctx.item(item)) throw new IllegalArgumentException("Onbekend item: " + item + ".");
                String plek = s.has("plek") ? name(string(s, "plek", 28, false)) : null;
                if (plek != null && coords(plek) == null && ctx.place(plek) == null) throw new IllegalArgumentException("Ik ken geen plek met de naam " + plek + ".");
                yield new Pak(item, integer(s, "aantal", 1, 2304), plek);
            }
            case "leg_in_kist" -> {
                String item = s.has("item") ? string(s, "item", 48, false).replace("minecraft:", "") : "alles";
                if (!item.equals("alles") && !ctx.item(item)) throw new IllegalArgumentException("Onbekend item: " + item + ".");
                String plek = s.has("plek") ? name(string(s, "plek", 28, false)) : null;
                if (plek != null && coords(plek) == null && ctx.place(plek) == null) throw new IllegalArgumentException("Ik ken geen plek met de naam " + plek + ".");
                yield new Leg(item.equals("alles") ? null : item, plek, item.equals("alles") || !s.has("aantal") ? 0 : integer(s, "aantal", 1, 2304));
            }
            case "eet" -> new Eet();
            case "repareer", "repareren" -> new Repareer();
            case "mending_op_tools" -> new MendingOp();
            case "mine_erts" -> { String it = string(s, "item", 40, true);
                // Alleen diamond en lapis hebben een eigen mijnopdracht; de rest (quartz!) via verzamelen, anders werd
                // "verzamel 900 quartz" ineens "Minen: 640x diamond".
                if (!it.contains("lapis") && !it.contains("diamond") && !it.contains("diamant")) {
                    String id = it.toLowerCase(Locale.ROOT).replace("minecraft:", "").replace("nether_quartz_ore", "quartz").replace("_ore", "").strip();
                    if (id.equals("nether_quartz")) id = "quartz";
                    if (!ctx.item(id)) throw new IllegalArgumentException("Onbekend item: " + id + ".");
                    yield new Maak(id, integer(s, "aantal", 1, 2304));
                }
                yield new Mijn(it.contains("lapis") ? "lapis_lazuli" : "diamond", integer(s, "aantal", 1, 640)); }
            case "gear_set", "armor_set" -> {
                String soort = s.has("soort") ? string(s, "soort", 20, true) : "alles";
                yield new GearSet(s.has("aantal") ? integer(s, "aantal", 1, 10) : 1, !soort.equals("tools"), !soort.equals("armor"), s.has("extra") && s.get("extra").getAsBoolean(), false, s.has("materiaal") && string(s, "materiaal", 20, true).contains("diamond"));
            }
            case "verzamel_materialen", "materialen" -> new Materialen(s.has("naam") ? string(s, "naam", 80, true) : "", s.has("shulkers") && s.get("shulkers").getAsBoolean(), s.has("shulker_label") ? string(s, "shulker_label", 40, true) : "", s.has("kist") ? string(s, "kist", 40, true) : "", s.has("keer") ? Math.max(1, Math.min(64, s.get("keer").getAsInt())) : 1);
            case "breek_blok", "breek" -> new Breek(pos(s, "pos", ctx));
            case "plaats_blok", "plaats" -> {
                String item = string(s, "item", 48, false).replace("minecraft:", "");
                if (!ctx.item(item)) throw new IllegalArgumentException("Onbekend item: " + item + ".");
                yield new Plaats(item, pos(s, "pos", ctx));
            }
            case "craft", "maak" -> {
                String item = string(s, "item", 48, false).replace("minecraft:", "");
                if (!ctx.item(item)) throw new IllegalArgumentException("Onbekend item: " + item + ".");
                yield new Maak(item, s.has("aantal") ? integer(s, "aantal", 1, 2304) : 1);
            }
            case "gebruik_blok", "rechtsklik" -> new GebruikBlok(pos(s, "pos", ctx));
            case "koop" -> {
                String item = itemId(s.get("item") == null ? new JsonPrimitive("") : s.get("item"), ctx);
                yield new Koop(s.has("aantal") ? integer(s, "aantal", 1, 640) : 1, item, 0);
            }
            case "bij" -> {
                String doe = string(s, "doe", 8, false), wat = string(s, "wat", 48, false).replace("minecraft:", "");
                if (!Set.of("klik", "pak", "leg", "koop").contains(doe)) throw new IllegalArgumentException("Onbekende stap: bij " + doe + ".");
                if (!doe.equals("klik") && !(doe.equals("leg") && wat.equals("alles")) && !ctx.item(wat)) throw new IllegalArgumentException("Onbekend item: " + wat + ".");
                yield new Bij(doe, wat, s.has("aantal") ? integer(s, "aantal", 0, 2304) : doe.equals("pak") ? 64 : 0, pos(s, "pos", ctx), string(s, "kant", 8, true), string(s, "stand", 8, true));
            }
            case "gebruik_farm", "farm" -> {
                String naam = name(string(s, "naam", 28, false));
                if (ctx.place(naam) == null) throw new IllegalArgumentException("Ik ken geen farm met de naam " + naam + ".");
                int m = s.has("minuten") ? s.get("minuten").getAsInt() : 5;
                if (m < 1 || m > 720) throw new IllegalArgumentException("Minuten moet tussen 1 en 720 liggen.");
                yield new GebruikFarm(naam, m);
            }
            case "verwerk", "smelt", "smelten" -> {
                String item = string(s, "item", 48, false).replace("minecraft:", "");
                if (!ctx.item(item)) throw new IllegalArgumentException("Onbekend item: " + item + ".");
                int n = s.has("aantal") ? s.get("aantal").getAsInt() : 64;
                if (n < 1 || n > 2304) throw new IllegalArgumentException("Aantal moet tussen 1 en 2304 liggen.");
                yield new Verwerk(item, n);
            }
            case "opruimen", "sorteer", "inventaris_opruimen" -> new Opruimen();
            case "onthoud_plek" -> new Onthoud(name(string(s, "naam", 28, false)));
            case "vraag_gebruiker" -> new Vraag(string(s, "vraag", 200, false));
            case "beweeg", "vlieg" -> {
                int noord = opt(s, "noord"), zuid = opt(s, "zuid"), oost = opt(s, "oost"), west = opt(s, "west"), op = opt(s, "omhoog"), neer = opt(s, "omlaag");
                int dz = zuid - noord, dx = oost - west, dy = op - neer;
                if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) == 0) throw new IllegalArgumentException("Zeg hoeveel blokken en welke kant op.");
                boolean fly = actie.equals("vlieg") || s.has("vliegen") && s.get("vliegen").isJsonPrimitive() && s.get("vliegen").getAsBoolean();
                yield new Beweeg(dx, dy, dz, fly);
            }
            case "druk_toets", "toets" -> {
                String t = string(s, "toets", 12, false).toLowerCase(Locale.ROOT).replace("key.keyboard.", "");
                if (!t.matches("[a-z0-9]|f([1-9]|1[0-2])")) throw new IllegalArgumentException("Ik druk alleen letters, cijfers en F1 tot F12 in.");
                yield new Toets(t);
            }
            case "wacht" -> {
                int sec = integer(s, "seconden", 1, 43200);
                yield new Wacht(sec);
            }
            default -> throw new IllegalArgumentException("Onbekende stap: " + actie + ".");
        };
    }

    /** "dit is mijn nieuwe base": naam (of null), plek (null: waar je staat), en of je een bekende plek kiest of het alleen vraagt. */
    record BaseOrder(String naam, Pos plek, boolean bekend, boolean vraag) {}
    static BaseOrder baseOrder(String text) {
        String t = text.toLowerCase(Locale.ROOT).strip().replaceAll("[.!?]+$", "").replaceAll("\\s+", " ").replaceFirst("^(?:vanaf nu|voortaan) is (dit|hier) ", "$1 is ").replaceFirst("^(?:onthoud(?: dat)?|vanaf nu|voortaan)[:,]? ", "");
        String b = "(?:base|basis|thuisbasis|thuis|home)(?: ?(?:spot|plek))?", xyz = "-?\\d+[ ,]+-?\\d+[ ,]+-?\\d+";
        if (t.matches("(?:waar|wat) is (?:mijn|je|jouw|de|onze) " + b)) return new BaseOrder(null, null, false, true);
        // "dit is (nu) mijn nieuwe base", "x y z wordt mijn base2", "dit als mijn nieuwe base", met eventueel "genaamd eiland".
        var m = java.util.regex.Pattern.compile("(?:op |bij )?(dit|hier|deze plek|" + xyz + ") (?:is|wordt|als)(?: nu| voortaan)?(?: mijn| onze| de)?( nieuwe)? (" + b + "|(?:base|basis) ?\\d+)(?: nu| voortaan)?(?:,? (?:genaamd|met de naam|en (?:die |hij )?heet) (.+))?").matcher(t);
        if (m.matches()) {
            String n = m.group(4) != null ? m.group(4) : m.group(3).matches(".*\\d") ? m.group(3).replace(" ", "") : null;
            return new BaseOrder(n == null ? null : name(n), coords(m.group(1)), false, false);
        }
        // "mijn nieuwe base is hier", "mijn base is op x y z".
        m = java.util.regex.Pattern.compile("(?:mijn|onze|de)(?: nieuwe)? " + b + " (?:is|wordt)(?: nu| voortaan)? (?:op |bij )?(hier|" + xyz + ")").matcher(t);
        if (m.matches()) return new BaseOrder(null, coords(m.group(1)), false, false);
        // Terug naar een bekende: "mijn base is weer base1", "gebruik base1 als base".
        m = java.util.regex.Pattern.compile("(?:mijn|onze|de) " + b + " is (?:nu )?weer (.+)|gebruik (.+?) (?:weer )?als(?: mijn| onze| de)?(?: nieuwe)? " + b).matcher(t);
        if (m.matches()) {
            String n = m.group(1) != null ? m.group(1) : m.group(2);
            return n.matches("dit|hier|deze plek|" + xyz) ? new BaseOrder(null, coords(n), false, false) : new BaseOrder(name(n), null, true, false);
        }
        return null;
    }
    static String name(String raw) {
        String n = raw.trim().toLowerCase(Locale.ROOT);
        if (!n.matches("[\\p{L}0-9 _.-]{1,28}")) throw new IllegalArgumentException("Gebruik een korte naam zonder speciale tekens.");
        return n;
    }
    private static String string(JsonObject o, String k, int max, boolean optional) {
        if (!o.has(k) || o.get(k).isJsonNull()) {
            if (optional) return "";
            throw new IllegalArgumentException("Stap mist " + k + ".");
        }
        if (!o.get(k).isJsonPrimitive()) throw new IllegalArgumentException("Ongeldige waarde voor " + k + ".");
        String v = o.get(k).getAsString().strip();
        if (v.isEmpty() && !optional) throw new IllegalArgumentException("Stap mist " + k + ".");
        return v.length() > max ? v.substring(0, max) : v;
    }
    private static int integer(JsonObject o, String k, int lo, int hi) {
        if (!o.has(k) || !o.get(k).isJsonPrimitive()) throw new IllegalArgumentException("Stap mist " + k + ".");
        double d;
        try { d = o.get(k).getAsDouble(); } catch (RuntimeException e) { throw new IllegalArgumentException("Ongeldig getal voor " + k + "."); }
        if (d != Math.rint(d) || d < lo || d > hi) throw new IllegalArgumentException(k + " moet een geheel getal tussen " + lo + " en " + hi + " zijn.");
        return (int) d;
    }
    private static int opt(JsonObject s, String k) { return s.has(k) ? integer(s, k, 0, 256) : 0; }
    private static Pos pos(JsonObject s, String k, Context ctx) {
        if (!s.has(k) || !s.get(k).isJsonArray() || s.getAsJsonArray(k).size() != 3) throw new IllegalArgumentException("Stap mist " + k + " als [x, y, z].");
        var tmp = new JsonObject();
        var a = s.getAsJsonArray(k);
        tmp.add("x", a.get(0)); tmp.add("y", a.get(1)); tmp.add("z", a.get(2));
        return new Pos(integer(tmp, "x", -29999984, 29999984), integer(tmp, "y", ctx.minY(), ctx.maxY()), integer(tmp, "z", -29999984, 29999984));
    }
}
