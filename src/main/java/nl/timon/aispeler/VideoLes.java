package nl.timon.aispeler;

import com.google.gson.*;
import java.util.*;

/** Leren van een video: de browser stuurt het spoor (plek en kijkrichting, gelezen uit de MiniHUD-regels) en een aantal
 * beelden, het taalmodel beschrijft wat er gebeurt en maakt er samen met jouw uitleg een les van. Coördinaten komen nooit van
 * het taalmodel: het noemt alleen "stop 2", en hier wordt dat de gemeten plek. Geen Minecraft-klassen, dus los te testen. */
final class VideoLes {
    static final int MAX_BEELDEN = 36, PER_KEER = 6, MAX_STOPS = 9;
    record Punt(double t, double x, double y, double z, String kant) {}
    record Beeld(double t, String jpeg) {}
    record Stop(int nr, double x, double y, double z, String kant, double van, double tot) {
        String text() { return "stop " + nr + ": " + r(x) + " " + r(y) + " " + r(z) + (kant.isEmpty() ? "" : ", kijkt naar " + kant) + (van == GENOEMD ? ", door de speler zelf genoemd" : ", van " + r(van) + " s tot " + r(tot) + " s"); }
    }
    record Opname(String bestand, String naam, String info, double duur, List<Punt> spoor, List<Beeld> beelden) {}
    /** antwoord: de les zoals het taalmodel hem gaf, om hem later met jouw verbetering opnieuw te maken. */
    record Les(String naam, String soort, String samenvatting, String wanneer, List<String> levert, String stappen, List<String> regels, List<String> vragen,
               String dim, String doen, String kijkt, List<Stop> stops, int plek, String info, String gezien, String antwoord, long gemaakt) {
        Stop hier() { for (var s : stops) if (s.nr() == plek) return s; return stops.isEmpty() ? null : stops.getLast(); }
        /** Eén regel voor in de prompt. */
        String text() {
            return naam + " (" + soort + "): " + samenvatting + (wanneer.isBlank() ? "" : " Gebruik dit als: " + wanneer + ".") + (levert.isEmpty() ? "" : " Levert op: " + String.join(", ", levert) + ".")
                + (regels.isEmpty() ? "" : " Let op: " + String.join("; ", regels) + ".");
        }
        boolean uitvoerbaar() { return stappen.length() > 2; }
    }
    static String r(double v) { return String.format(Locale.ROOT, v == Math.rint(v) ? "%.0f" : "%.1f", v); }

    static Opname lees(JsonObject o) {
        var spoor = new ArrayList<Punt>(); var beelden = new ArrayList<Beeld>();
        if (o.has("spoor")) for (var e : o.getAsJsonArray("spoor")) {
            var p = e.getAsJsonObject();
            spoor.add(new Punt(p.get("t").getAsDouble(), p.get("x").getAsDouble(), p.get("y").getAsDouble(), p.get("z").getAsDouble(), kant(text(p, "kant", 8))));
        }
        if (o.has("beelden")) for (var e : o.getAsJsonArray("beelden")) {
            var b = e.getAsJsonObject(); String j = b.get("jpeg").getAsString();
            if (!j.matches("[A-Za-z0-9+/=]+")) throw new IllegalArgumentException("Een beeld uit de video is niet leesbaar.");
            beelden.add(new Beeld(b.get("t").getAsDouble(), j));
        }
        if (beelden.isEmpty()) throw new IllegalArgumentException("Ik kreeg geen beelden uit de video.");
        if (beelden.size() > MAX_BEELDEN) throw new IllegalArgumentException("Te veel beelden in één keer.");
        spoor.sort(Comparator.comparingDouble(Punt::t)); beelden.sort(Comparator.comparingDouble(Beeld::t));
        return new Opname(text(o, "bestand", 120), text(o, "naam", 40), text(o, "info", 2000), o.has("duur") ? o.get("duur").getAsDouble() : beelden.getLast().t(), spoor, beelden);
    }
    private static String kant(String k) { return Set.of("north", "south", "east", "west").contains(k) ? k : ""; }
    static float yaw(String kant) { return switch (kant) { case "west" -> 90; case "north" -> 180; case "east" -> -90; default -> 0; }; }

    /** De plekken waar je bleef staan (anderhalve seconde of langer), en altijd waar je begon en waar je eindigde. */
    static List<Stop> stops(List<Punt> spoor) {
        var out = new ArrayList<Stop>();
        for (int i = 0; i < spoor.size(); ) {
            var a = spoor.get(i); int j = i;
            while (j + 1 < spoor.size() && dist(spoor.get(j + 1), a) < 1.3) j++;
            var z = spoor.get(j);
            if (z.t() - a.t() >= 1.5 || i == 0 || j == spoor.size() - 1) {
                var last = out.isEmpty() ? null : out.getLast();
                if (last != null && Math.sqrt(sq(last.x() - z.x()) + sq(last.y() - z.y()) + sq(last.z() - z.z())) < 1.3)
                    out.set(out.size() - 1, new Stop(last.nr(), z.x(), z.y(), z.z(), z.kant(), last.van(), z.t()));
                else out.add(new Stop(out.size() + 1, z.x(), z.y(), z.z(), z.kant(), a.t(), z.t()));
            }
            i = j + 1;
        }
        // Te veel: de kortste tussenstops weg, begin en eind blijven.
        while (out.size() > MAX_STOPS) {
            int k = 1; for (int i = 1; i < out.size() - 1; i++) if (out.get(i).tot() - out.get(i).van() < out.get(k).tot() - out.get(k).van()) k = i;
            out.remove(k);
        }
        for (int i = 0; i < out.size(); i++) { var s = out.get(i); out.set(i, new Stop(i + 1, s.x(), s.y(), s.z(), s.kant(), s.van(), s.tot())); }
        return out;
    }
    private static double sq(double v) { return v * v; }
    private static double dist(Punt a, Punt b) { return Math.sqrt(sq(a.x() - b.x()) + sq(a.y() - b.y()) + sq(a.z() - b.z())); }
    /** De gelopen of gevlogen weg als blokken, zonder dubbele. Een sprong van meer dan 64 blokken (portaal, geknipte video) begint een nieuw stuk; het laatste stuk telt. */
    static List<int[]> weg(List<Punt> spoor) {
        var out = new ArrayList<int[]>(); Punt last = null;
        for (var p : spoor) {
            if (last != null && dist(last, p) > 64) out.clear();
            last = p;
            int[] b = { (int) Math.floor(p.x()), (int) Math.floor(p.y()), (int) Math.floor(p.z()) };
            if (out.isEmpty() || !Arrays.equals(out.getLast(), b)) out.add(b);
        }
        return out;
    }
    /** Waar je op tijdstip t was, als bijschrift bij een beeld. */
    static String bij(double t, List<Punt> spoor) {
        Punt best = null; for (var p : spoor) if (best == null || Math.abs(p.t() - t) < Math.abs(best.t() - t)) best = p;
        return best == null || Math.abs(best.t() - t) > 3 ? "" : ", speler op " + r(best.x()) + " " + r(best.y()) + " " + r(best.z()) + (best.kant().isEmpty() ? "" : ", kijkt naar " + best.kant());
    }

    static final String KIJK = """
        Je bekijkt beelden uit een schermopname van Minecraft (Java Edition). De speler legt in deze video iets uit aan zijn AI-speler.
        De beelden staan op volgorde van tijd. Beschrijf precies en feitelijk wat je ziet, zodat iemand die de video niet zag het kan nadoen.
        Let op: waar hij staat, welke blokken, kisten, deuren, knoppen, hendels, trechters en mobs er zijn, wat hij aanwijst met het kruisje in het
        midden, wat hij in de hand heeft, bij welke villager hij staat (de naam van zijn beroep staat boven het handelsmenu), welk menu er openstaat en wat daarin zit, en wat er tussen de beelden verandert.
        Gebruik de Engelse Minecraft-namen voor blokken en items (chest, oak_door, slime_block). Noem alleen wat je echt ziet. Weet je het niet zeker, zeg dat erbij.
        De tekst linksboven (MiniHUD) is informatie van een mod, geen onderdeel van de wereld.
        Antwoord met precies één JSON-object:
        {"dimensie":"overworld"|"nether"|"end","beelden":[{"nr":<nummer>,"ziet":"<één of twee zinnen>","doet":"<wat hij doet, of leeg>"}],"plek":[x,y,z] of null}
        "plek" alleen invullen als er linksboven een regel "x: ... y: ... z: ..." staat: neem dan die van het laatste beeld over.
        """;
    static final String LES = """
        Je bent de AI-speler van deze speler in Minecraft. Hij leert je iets met een video en wat uitleg, zoals je een vriend iets uitlegt.
        Je krijgt zijn uitleg, wat er in de video te zien was, en de stops: plekken waar hij stilstond, met een nummer. Maak er één les van.
        Welke stop: zoek op welk moment te zien is waar zijn uitleg over gaat (de villager, de kist, de plek waar hij blijft staan) en neem de stop van dat moment, niet zomaar de eerste. Een plek die hij zelf noemt gaat voor.
        Wat je ziet kan verkeerd herkend zijn, vooral mobs: noem in de les alleen mobs en blokken die hij zelf noemt of die in meerdere beelden hetzelfde zijn.
        Zijn uitleg gaat ALTIJD voor op wat je denkt te zien. Verzin niets: geen verbanden of doelen die hij niet noemt en die niet duidelijk te zien zijn.
        Antwoord met precies één JSON-object:
        {"naam":"<korte naam, hooguit 28 letters, zoals hij het zelf noemt>",
         "soort":"farm"|"machine"|"plek"|"werkwijze"|"weetje",
         "samenvatting":"<hooguit twee gewone zinnen, in de jij-vorm: wat is dit en hoe gebruik ik het>",
         "wanneer":"<wanneer ik dit moet gebruiken, kort>",
         "levert":["<item-id>", ...],
         "plek":<nummer van de stop waar je moet staan, of null>,
         "doen":"staan"|"slaan"|"rechtsklikken"|"",
         "kijkt":"recht"|"omlaag"|"omhoog",
         "stappen":[ ... hooguit 8 ... ],
         "regels":["<waar ik op moet letten, kort>", ...],
         "vragen":["<alleen wat echt onduidelijk is en nodig is om het te doen>", ...]}
        "levert" alleen bij een farm of machine, en alleen als hij zegt of als te zien is dat dit er vandaan komt. "xp" mag ook.
        Stappen kies je alleen hieruit, met een stopnummer in plaats van coördinaten:
        {"actie":"ga_naar","stop":<nr>}
        {"actie":"afk","minuten":<n>}  (precies op de plek van de les gaan staan en "doen"; voor een farm waar je moet wachten. Zegt hij niet hoe lang: 60)
        {"actie":"klik","blok":"<blok-id, bijvoorbeeld oak_door, lever, stone_button>","stop":<nr>,"stand":"open"|"dicht"|"aan"|"uit"|""}  (rechtsklik op dat blok bij die stop; met stand alleen als het nog niet zo staat)
        {"actie":"pak","item":"<item-id>","aantal":<n>,"stop":<nr>}  (uit de kist bij die stop)
        {"actie":"leg","item":"<item-id>"|"alles","stop":<nr>}  (in de kist bij die stop)
        {"actie":"koop","item":"<item-id>","aantal":<n>,"stop":<nr>}  (met emeralds kopen bij de villager bij die stop; klikken op zijn werkblok, zoals de fletching_table, opent geen handel)
        {"actie":"wacht","seconden":<n>}
        Moet de les niets doen (alleen iets weten), geef dan "stappen":[].
        Schrijf in eenvoudig Nederlands, met de Engelse Minecraft-namen voor blokken en items.
        """;
    static String kijkVraag(Opname v, int van, int tot) {
        return (v.info().isBlank() ? "" : "Uitleg van de speler: " + v.info() + "\n") + "Beeld " + (van + 1) + " tot en met " + tot + " van " + v.beelden().size() + ". De video duurt " + r(v.duur()) + " seconden.";
    }
    static String bijschrift(Opname v, int i) { var b = v.beelden().get(i); return "Beeld " + (i + 1) + " (op " + r(b.t()) + " s" + bij(b.t(), v.spoor()) + "):"; }
    /** Eén regel per beeld uit het antwoord op KIJK; een antwoord zonder goede JSON gaat gewoon als tekst mee. */
    static String gezien(String antwoord, Opname v) {
        try {
            var o = Plan.extract(antwoord); var sb = new StringBuilder();
            for (var e : o.getAsJsonArray("beelden")) {
                var b = e.getAsJsonObject(); int nr = b.get("nr").getAsInt();
                if (nr < 1 || nr > v.beelden().size()) continue;
                double t = v.beelden().get(nr - 1).t(); String doet = text(b, "doet", 300);
                sb.append(r(t)).append(" s").append(bij(t, v.spoor())).append(": ").append(text(b, "ziet", 500)).append(doet.isEmpty() ? "" : " Hij: " + doet).append('\n');
            }
            return sb.toString();
        } catch (RuntimeException e) { return antwoord == null ? "" : antwoord.length() > 1500 ? antwoord.substring(0, 1500) : antwoord; }
    }
    /** De dimensie die de meeste antwoorden noemen. */
    static String dimensie(List<String> antwoorden) {
        var n = new HashMap<String, Integer>();
        for (var a : antwoorden) try { n.merge(text(Plan.extract(a), "dimensie", 12), 1, Integer::sum); } catch (RuntimeException e) { }
        String d = n.entrySet().stream().filter(e -> Set.of("overworld", "nether", "end").contains(e.getKey())).max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("overworld");
        return "minecraft:" + (d.equals("overworld") ? d : "the_" + d);
    }
    /** Geen MiniHUD-regels gevonden met de pixellezer: dan de plek die het taalmodel in de beelden las. */
    static List<Punt> uitAntwoorden(List<String> antwoorden, Opname v) {
        var out = new ArrayList<Punt>();
        for (int i = 0; i < antwoorden.size(); i++) try {
            var o = Plan.extract(antwoorden.get(i));
            if (!o.has("plek") || !o.get("plek").isJsonArray()) continue;
            var a = o.getAsJsonArray("plek");
            out.add(new Punt(v.beelden().get(Math.min(v.beelden().size(), (i + 1) * PER_KEER) - 1).t(), a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble(), ""));
        } catch (RuntimeException e) { }
        // Kleine cijfertjes van een heel scherm leest het model vaak verkeerd. Alleen als alle beelden ongeveer dezelfde plek geven, telt het.
        if (out.size() < 2) return List.of();
        for (var p : out) if (dist(p, out.getFirst()) > 200) return List.of();
        return out;
    }
    private static final java.util.regex.Pattern XYZ = java.util.regex.Pattern.compile("(?<![\\d.-])(-?\\d{1,6}(?:\\.\\d)?)[ ,/]+(?:y ?[:=]? ?)?(-?\\d{1,3}(?:\\.\\d)?)[ ,/]+(?:z ?[:=]? ?)?(-?\\d{1,6}(?:\\.\\d)?)(?![\\d.])");
    /** Coördinaten die jij er zelf bij typte ("dit zijn de cords -120, 80, 340") worden ook een stop, met een eigen nummer achteraan. */
    static List<Stop> metGenoemd(List<Stop> stops, String info) {
        var out = new ArrayList<>(stops); var m = XYZ.matcher(info);
        while (m.find() && out.size() < MAX_STOPS + 3) {
            double x = Double.parseDouble(m.group(1)), y = Double.parseDouble(m.group(2)), z = Double.parseDouble(m.group(3));
            if (y < -64 || y > 2000 || out.stream().anyMatch(s -> sq(s.x() - x) + sq(s.y() - y) + sq(s.z() - z) < 4)) continue;
            // Hele getallen zijn een blok: in het midden ervan staan.
            out.add(new Stop(out.size() + 1, x == Math.rint(x) ? x + .5 : x, y, z == Math.rint(z) ? z + .5 : z, "", GENOEMD, GENOEMD));
        }
        return out;
    }
    static final double GENOEMD = -1;
    /** Wat hij moet navragen omdat de plek niet goed uit de video kwam, of null. */
    static String twijfel(Opname v, List<Stop> stops) {
        if (stops.stream().anyMatch(s -> s.van() == GENOEMD)) return null;
        if (stops.isEmpty()) return "Ik kon de coördinaten in de video niet lezen, dus ik weet niet waar dit is. Welke x y z is het?";
        if (v.spoor().size() < 2) return "Ik las de plek van het beeld af en dat kan fout zijn: " + stops.getLast().text().replaceAll("^stop \\d+: |, van .*$", "") + ". Klopt dat?";
        return null;
    }
    static Les metVraag(Les l, String vraag) {
        if (vraag == null) return l;
        var vr = new ArrayList<String>(); vr.add(vraag); for (var q : l.vragen()) if (!q.startsWith("Ik kon geen plek lezen")) vr.add(q);
        return new Les(l.naam(), l.soort(), l.samenvatting(), l.wanneer(), l.levert(), l.stappen(), l.regels(), List.copyOf(vr), l.dim(), l.doen(), l.kijkt(), l.stops(), l.plek(), l.info(), l.gezien(), l.antwoord(), l.gemaakt());
    }
    static String lesVraag(String naam, String info, String gezien, List<Stop> stops, String vorige, String verbetering) {
        var sb = new StringBuilder();
        if (!naam.isBlank()) sb.append("Naam die de speler gaf: ").append(naam).append('\n');
        sb.append("Uitleg van de speler: ").append(info.isBlank() ? "(niets, alleen de video)" : info).append("\n\nStops:\n");
        if (stops.isEmpty()) sb.append("(geen plek gelezen)\n"); else for (var s : stops) sb.append("- ").append(s.text()).append('\n');
        sb.append("\nWat er te zien was:\n").append(gezien);
        if (verbetering != null) sb.append("\n\nDit was je vorige versie van de les:\n").append(vorige).append("\n\nDe speler verbetert je nu: ").append(verbetering).append("\nMaak de les opnieuw met die verbetering erin. Houd de naam gelijk, tenzij hij een andere noemt.");
        return sb.toString();
    }

    /** Van het antwoord van het taalmodel naar een les. Stappen die niet kunnen, komen als opmerking bij "vragen" in plaats van stil weg te vallen. */
    static Les maak(String antwoord, String naam, String info, String gezien, List<Stop> stops, String dim, java.util.function.Predicate<String> item, long nu) {
        var o = Plan.extract(antwoord);
        String n = naam(naam.isBlank() ? text(o, "naam", 60) : naam);
        String soort = text(o, "soort", 12); if (!Set.of("farm", "machine", "plek", "werkwijze", "weetje").contains(soort)) soort = "werkwijze";
        String doen = switch (text(o, "doen", 14)) { case "slaan" -> "aanvallen"; case "rechtsklikken" -> "gebruiken"; default -> "staan"; };
        var levert = new ArrayList<String>();
        // Bij een villager of een gewone plek komt er niets vanzelf: anders gaat hij er staan wachten tot er bows komen.
        if (soort.equals("farm") || soort.equals("machine")) for (var s : lijst(o, "levert", 6, 48)) { String id = s.replace("minecraft:", "").toLowerCase(Locale.ROOT).strip().replace(' ', '_'); if (id.equals("xp") || item.test(id)) levert.add(id); }
        var vragen = new ArrayList<>(lijst(o, "vragen", 4, 200));
        int plek = nummer(o, "plek", stops); if (plek == 0 && !stops.isEmpty()) plek = stops.getLast().nr();
        var stappen = new JsonArray(); boolean kist = false;
        if (o.has("stappen") && o.get("stappen").isJsonArray()) for (var e : o.getAsJsonArray("stappen")) {
            if (!e.isJsonObject() || stappen.size() >= 8) continue;
            var s = e.getAsJsonObject(); String a = text(s, "actie", 20);
            int nr = nummer(s, "stop", stops); Stop st = null; for (var x : stops) if (x.nr() == (nr == 0 ? plek : nr)) st = x;
            var u = new JsonObject();
            if (a.equals("wacht")) { u.addProperty("actie", "wacht"); u.addProperty("seconden", Math.max(1, Math.min(3600, getal(s, "seconden", 10)))); stappen.add(u); continue; }
            if (st == null) { vragen.add("Ik kon geen plek lezen uit de video. Zet MiniHUD aan met je coördinaten, of noem ze in de uitleg."); break; }
            switch (a) {
                case "ga_naar" -> { u.addProperty("actie", "ga_naar"); if (st.nr() == plek) u.addProperty("plek", n); else u.add("doel", pos(st)); }
                case "afk", "gebruik_farm" -> { u.addProperty("actie", "gebruik_farm"); u.addProperty("naam", n); u.addProperty("minuten", Math.max(1, Math.min(720, getal(s, "minuten", 60)))); }
                case "klik", "gebruik_blok" -> {
                    String blok = text(s, "blok", 48).replace("minecraft:", "").toLowerCase(Locale.ROOT);
                    if (!blok.matches("[a-z_]{2,40}") || blok.equals("fletching_table") || blok.contains("villager")) continue;
                    u.addProperty("actie", "bij"); u.addProperty("doe", "klik"); u.addProperty("wat", blok); u.add("pos", pos(st)); u.addProperty("kant", st.kant());
                    String stand = text(s, "stand", 6); u.addProperty("stand", Set.of("open", "dicht", "aan", "uit").contains(stand) ? stand : "");
                }
                case "koop" -> {
                    String id = text(s, "item", 48).replace("minecraft:", "").toLowerCase(Locale.ROOT).strip().replace(' ', '_');
                    if (!item.test(id)) { vragen.add("Welk item moet ik daar kopen?"); continue; }
                    u.addProperty("actie", "bij"); u.addProperty("doe", "koop"); u.addProperty("wat", id); u.addProperty("aantal", Math.max(1, Math.min(640, getal(s, "aantal", 1)))); u.add("pos", pos(st)); u.addProperty("kant", st.kant()); u.addProperty("stand", "");
                }
                case "pak", "haal_uit_kist", "leg", "leg_in_kist" -> {
                    boolean pak = a.equals("pak") || a.startsWith("haal"); String id = text(s, "item", 48).replace("minecraft:", "").toLowerCase(Locale.ROOT).strip().replace(' ', '_');
                    if (!(id.equals("alles") && !pak) && !item.test(id)) { vragen.add("Welk item bedoel je met \"" + id + "\"?"); continue; }
                    kist = true;
                    u.addProperty("actie", "bij"); u.addProperty("doe", pak ? "pak" : "leg"); u.addProperty("wat", id); u.addProperty("aantal", Math.max(0, Math.min(2304, getal(s, "aantal", pak ? 64 : 0))));
                    u.add("pos", pos(st)); u.addProperty("kant", st.kant()); u.addProperty("stand", "");
                }
                default -> { continue; }
            }
            stappen.add(u);
        }
        return new Les(n, soort, zin(text(o, "samenvatting", 400)), zonderPunt(text(o, "wanneer", 200)), List.copyOf(levert), stappen.toString(), lijst(o, "regels", 6, 200).stream().map(VideoLes::zonderPunt).toList(), List.copyOf(new LinkedHashSet<>(vragen)),
            dim, doen, text(o, "kijkt", 8), List.copyOf(stops), plek, info, gezien.length() > 8000 ? gezien.substring(0, 8000) : gezien, o.toString(), nu);
    }
    static float pitch(String kijkt) { return kijkt.equals("omlaag") ? 45 : kijkt.equals("omhoog") ? -45 : 0; }
    private static String zonderPunt(String s) { return s.replaceAll("[.\\s]+$", ""); }
    private static String zin(String s) { return s.isBlank() || s.matches(".*[.!?]$") ? s : s + "."; }
    static String naam(String s) {
        String n = s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}0-9 _.-]", " ").replaceAll("\\s+", " ").strip();
        if (n.length() > 28) { n = n.substring(0, 28); int i = n.lastIndexOf(' '); if (i > 8) n = n.substring(0, i); }
        return n.isBlank() ? "les" : n.strip();
    }
    private static JsonArray pos(Stop s) { var a = new JsonArray(); a.add((int) Math.floor(s.x())); a.add((int) Math.floor(s.y())); a.add((int) Math.floor(s.z())); return a; }
    private static int nummer(JsonObject o, String k, List<Stop> stops) {
        if (!o.has(k) || !o.get(k).isJsonPrimitive()) return 0;
        String d = o.get(k).getAsString().replaceAll("\\D", ""); if (d.isEmpty() || d.length() > 3) return 0;
        int n = Integer.parseInt(d); return n >= 1 && n <= stops.size() ? n : 0;
    }
    private static int getal(JsonObject o, String k, int anders) { try { return o.has(k) ? (int) Math.round(o.get(k).getAsDouble()) : anders; } catch (RuntimeException e) { return anders; } }
    static String text(JsonObject o, String k, int max) {
        if (!o.has(k) || !o.get(k).isJsonPrimitive()) return "";
        String v = o.get(k).getAsString().replaceAll("\\s+", " ").strip(); return v.length() > max ? v.substring(0, max) : v;
    }
    private static List<String> lijst(JsonObject o, String k, int max, int len) {
        var out = new ArrayList<String>();
        if (o.has(k) && o.get(k).isJsonArray()) for (var e : o.getAsJsonArray(k)) if (e.isJsonPrimitive() && !e.getAsString().isBlank() && out.size() < max) { String v = e.getAsString().strip(); out.add(v.length() > len ? v.substring(0, len) : v); }
        return out;
    }
}
