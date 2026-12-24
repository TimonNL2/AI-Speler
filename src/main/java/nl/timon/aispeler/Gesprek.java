package nl.timon.aispeler;

import com.google.gson.*;
import java.util.*;
import java.util.regex.Pattern;

/** Praten met de bot zoals je met een mens praat: meerdere dingen in één bericht, bijsturen terwijl hij bezig is, iets erachteraan
 * plakken of juist laten zitten. Het taalmodel maakt van een bericht een antwoord en een paar handelingen; {@link AiSpeler} voert ze uit. */
final class Gesprek {
    record Handeling(String op, JsonObject o) {
        String s(String k) { return VideoLes.text(o, k, 400); }
        boolean ja(String k) { try { return o.has(k) && o.get(k).getAsBoolean(); } catch (RuntimeException e) { return false; } }
        int n(String k, int anders) { try { return o.has(k) ? o.get(k).getAsInt() : anders; } catch (RuntimeException e) { return anders; } }
    }
    record Antwoord(String zeg, List<Handeling> doe) {}

    static final Set<String> OPS = Set.of("opdracht", "stop", "pauze", "verder", "sla_stap_over", "haal_weg", "lijst", "onthoud", "vergeet_uitleg", "afblijven", "mag_weer", "label", "les_verbeteren", "les_vergeten", "andere_aanpak");
    static final String SYSTEM = """
        Je BENT de AI-speler van deze speler in Minecraft: jij speelt zelf met je eigen personage en hij praat met je alsof je een vriend bent.
        Hij typt snel, met spelfouten, half Nederlands en half Engels, en zegt vaak meerdere dingen in één bericht. Begrijp wat hij bedoelt.
        Antwoord met precies één JSON-object en verder niets:
        {"zeg":"<kort, gewoon antwoord in het Nederlands: wat je gaat doen of het antwoord op zijn vraag>","doe":[ ... handelingen op volgorde, of leeg ... ]}

        Handelingen:
        {"op":"opdracht","wanneer":"nu"|"erna"|"in_plaats_van","naam":"<korte naam>","stappen":[ ... 1 tot 8 bouwstenen ... ]}
           nu: meteen; loopt er al iets, dan gaat dat opzij en ga je er daarna vanzelf mee verder. ("maak eerst even ...", "kan je ...")
           erna: achteraan in de wachtrij. ("als je klaar bent ...", "daarna ...", "en dan nog ...")
           in_plaats_van: wat nu loopt stopt voorgoed. (alleen als hij zegt dat het lopende niet meer hoeft)
        {"op":"stop"}  (alles stoppen, ook de wachtrij: alleen als hij echt alles wil stoppen)
        {"op":"pauze"}   {"op":"verder"}   {"op":"sla_stap_over"}
        {"op":"haal_weg","wat":"nu"|"<naam of nummer uit de wachtrij>"}  (één opdracht hoeft niet meer, de rest gaat door; "nu" = wat nu loopt)
        {"op":"lijst","item":"<item-id>","overslaan":true|false,"aantal":<totaal nodig>,"vervang":"<ander item-id>"}  (de materialenlijst die NU loopt aanpassen; alleen de velden die veranderen)
        {"op":"onthoud","tekst":"<regel of uitleg kort in zijn woorden>"}  (blijvende voorkeuren en weetjes, geen opdrachten)
        {"op":"vergeet_uitleg","nummer":<n>}
        {"op":"afblijven","waarvan":"<naam van een kist, plek of farm>" of "hier","pos":[x,y,z] (alleen als hij coördinaten noemt),"straal":<blokken>}  (daar nooit iets pakken)
        {"op":"mag_weer","waarvan":"<naam>"}
        {"op":"label","label":"<naam voor de kist, bv. smelter invoer>","pos":[x,y,z] of weglaten voor de kist waar hij naar kijkt}
        {"op":"les_verbeteren","naam":"<les>","verbetering":"<wat er anders moet>"}   {"op":"les_vergeten","naam":"<les>"}
        {"op":"andere_aanpak","wat":"andere plek"|"kom eruit"|"sla dit item over"}  (als hij zegt dat je vastzit of het anders moet doen)

        Regels:
        - Zegt hij iets NIET te doen of iets over te slaan, doe het dan ook niet. "Laat X maar zitten" = haal_weg als X een opdracht is, of lijst met overslaan als X een item op de lopende lijst is.
        - "stop de materials in shulkers" of "stop ze in een kist" betekent ERIN DOEN, niet ophouden.
        - Stelt hij alleen een vraag ("hoe ver is hij"), antwoord dan met "doe":[] en echte cijfers uit de situatie. "Hij" of "de bot" ben jij.
        - Vraag alleen iets terug als je zonder antwoord echt niets kunt doen; zet die vraag dan in "zeg" en doe wat wel duidelijk is. Anders kies je zelf het meest logische en zeg je wat je koos.
        - Is iets al bezig of al in de wachtrij, plan het dan niet nog een keer. Vertelt hij alleen iets ("ik heb de seeds zelf gehaald"), pas dan de lijst of de wachtrij aan als dat nodig is.
        - Zeg nooit dat iets gedaan of gelukt is als dat niet in de situatie staat. Beloof niets wat niet in "doe" staat.
        - Bestaat iets nog niet als bouwsteen (bouwen, vechten met spelers, chatten), zeg dat dan eerlijk.
        - Houd je altijd aan "Wat de speler je uitlegde" en aan de lessen. Past een les bij wat hij vraagt, gebruik dan {"actie":"vaardigheid","naam":"<les>"}.
        - Een schematic noemt hij vaak half of met spelfouten: kies de naam uit "Schematics" die het best past en schrijf die precies over. "Deze" of "die ik net gaf" is de nieuwste.
        - Items schrijf je als Engels id zonder "minecraft:". Noord is -z, zuid +z, oost +x, west -x. Eén stack is 64.

        Bouwstenen voor "stappen":
        """ + Planner.SYSTEM.substring(Planner.SYSTEM.indexOf("{\"actie\":\"ga_naar\""), Planner.SYSTEM.indexOf("{\"actie\":\"vraag_gebruiker\"")) + """
        {"actie":"craft","item":"<item-id>","aantal":<n>}  (één soort item maken of halen, ook wat ervoor ontbreekt)
        {"actie":"vaardigheid","naam":"<naam van een les of vaardigheid>"}
        {"actie":"gebruik_blok","pos":[x,y,z]}  (rechtsklik op één blok)
        Bij verzamel_materialen mag ook: "keer":<hoe vaak de schematic, standaard 1>, "overslaan":["<item-id>"], "vervang":{"<item-id>":"<ander item-id>"}, "aantallen":{"<item-id>":<n>}
           Wil hij de materialen "in een kist", dan ook in shulkers: "shulkers":true en "kist":"<label>". Noemt hij geen label, gebruik dan een korte naam van de schematic.
        Afk staan is: ga_naar en dan {"actie":"wacht","seconden":<tot 43200>}; voor een farm die je kent gebruik_farm of de les.

        Voorbeelden:
        Bericht: kan je eerst ff 2 stacks torches maken en ga dan weer verder  (Nu bezig: materialen Kasteel)
        {"zeg":"Doe ik: eerst 128 torches, daarna ga ik verder met het kasteel.","doe":[{"op":"opdracht","wanneer":"nu","naam":"128 torches","stappen":[{"actie":"craft","item":"torch","aantal":128}]}]}
        Bericht: haal de mats voor kasteel 3x en stop alles in shulkers in de kist bouw. geen glass want dat heb ik al. en als je dan klaar bent ga maar afk bij de iron farm  (Schematics: Kasteel_v2)
        {"zeg":"Ik verzamel de materialen voor 3x Kasteel_v2 zonder glass, in shulkers in de kist bouw. Daarna ga ik afk bij de iron farm.","doe":[{"op":"opdracht","wanneer":"nu","naam":"materialen 3x Kasteel_v2","stappen":[{"actie":"verzamel_materialen","naam":"Kasteel_v2","keer":3,"shulkers":true,"kist":"bouw","overslaan":["glass"]}]},{"op":"opdracht","wanneer":"erna","naam":"afk bij de iron farm","stappen":[{"actie":"gebruik_farm","naam":"iron farm","minuten":240}]}]}
        Bericht: laat die torches maar zitten  (Wachtrij: 1. 128 torches)
        {"zeg":"Oké, de torches doe ik niet meer.","doe":[{"op":"haal_weg","wat":"1"}]}
        Bericht: voor dat glass mag je ook white stained glass pakken  (materialenlijst loopt met glass erop)
        {"zeg":"Goed, ik neem white_stained_glass in plaats van glass.","doe":[{"op":"lijst","item":"glass","vervang":"white_stained_glass"}]}
        """;

    static Antwoord lees(String antwoord) {
        var o = Plan.extract(antwoord); var doe = new ArrayList<Handeling>();
        if (o.has("doe") && o.get("doe").isJsonArray()) for (var e : o.getAsJsonArray("doe")) {
            if (!e.isJsonObject()) continue;
            var h = e.getAsJsonObject(); String op = VideoLes.text(h, "op", 24);
            // Een bouwsteen los in "doe": dat bedoelt hij als opdracht.
            if (op.isEmpty() && h.has("actie")) { var w = new JsonObject(); w.addProperty("op", "opdracht"); w.addProperty("wanneer", "nu"); var a = new JsonArray(); a.add(h); w.add("stappen", a); h = w; op = "opdracht"; }
            if (!OPS.contains(op)) throw new IllegalArgumentException("Onbekende handeling: " + op + ".");
            if (op.equals("opdracht") && (!h.has("stappen") || !h.get("stappen").isJsonArray() || h.getAsJsonArray("stappen").isEmpty())) throw new IllegalArgumentException("Een opdracht mist stappen.");
            doe.add(new Handeling(op, h));
        }
        String zeg = o.has("zeg") ? VideoLes.text(o, "zeg", 700) : VideoLes.text(o, "antwoord", 700);
        // Het oude formaat {"stappen":[...]} telt ook, dan is een kleiner model geen probleem.
        if (doe.isEmpty() && o.has("stappen") && o.get("stappen").isJsonArray() && !o.getAsJsonArray("stappen").isEmpty()) { o.addProperty("op", "opdracht"); if (!o.has("wanneer")) o.addProperty("wanneer", "nu"); doe.add(new Handeling("opdracht", o)); if (zeg.isEmpty()) zeg = VideoLes.text(o, "uitleg", 300); }
        if (doe.isEmpty() && zeg.isBlank()) throw new IllegalArgumentException("Leeg antwoord.");
        return new Antwoord(zeg, List.copyOf(doe));
    }

    /** Een kort los commando dat niets anders kan betekenen, of null. "Stop de materials in shulkers" is er dus geen. */
    static String kort(String tekst) {
        String t = tekst.toLowerCase(Locale.ROOT).replaceAll("[.!,]+", " ").replaceAll("\\s+", " ").strip();
        if (t.matches("(stop|stoppen|stop maar|stop nu|stop alles|alles stoppen|stop even alles|stop met alles|stop er ?mee|stop hiermee|hou op|houd op)")) return "stop";
        if (t.matches("(pauze|pauzeer|pauzeren|even pauze|pauzeer (even|maar)|wacht even|wacht ff|stop even|stop ff)")) return "pauze";
        if (t.matches("(verder|ga (maar |weer )?verder|ga (maar |weer )?door|doorgaan|je (mag|kan|kunt) (weer )?(verder|door))")) return "verder";
        if (t.matches("(overslaan|sla (deze |de |die )?(stap )?over|volgende stap)")) return "overslaan";
        if (t.matches("(ja|ja hoor|ja doe maar|ja is goed|ja prima|doe maar|is goed|prima|oke doe maar|oké doe maar|begin maar)")) return "ja";
        if (t.matches("(nee|nee hoor|nee laat maar|nee niet doen|niet doen)")) return "nee";
        if (t.matches("(status|plekken|hulp|help|web|dashboard|webinterface|hoek|hoek wis)?")) return t;
        return null;
    }
    private static final Set<String> BEHEER = Set.of("onthoud", "vergeet", "opname", "server", "stijl", "model", "web", "hoek");
    /** Beheer met een woord of een paar erachter: "onthoud basis", "opname weg 5", "server toestaan". */
    static boolean beheer(String tekst) {
        String[] w = tekst.toLowerCase(Locale.ROOT).strip().split("\\s+");
        if (!BEHEER.contains(w[0])) return false;
        if (w[0].equals("onthoud")) return w.length <= 5 && !tekst.matches("(?i).*\\b(dat|niet|altijd|nooit|moet|mag|is|zit|zitten|staat|staan)\\b.*") || tekst.matches("(?i)onthoud .{1,28} (op|bij) -?\\d+[ ,]+-?\\d+[ ,]+-?\\d+");
        return w.length <= (w[0].equals("vergeet") ? 5 : 4) && !tekst.matches("(?i).*\\b(niet|dat|maar|want)\\b.*");
    }
    private static final Pattern VER = Pattern.compile("(?i)^(maar |en |ok[eé]? )*(hoe ver( (is|ben|zit|staat) (hij|je|ie|de bot))?|hoe gaat het|hoe lang (nog|duurt het nog|ben je nog bezig|moet je nog)|wat (ben|is) (je|hij) (nu |nou )?aan het doen|wat doe je( nu)?|ben je al klaar|is hij al klaar|al klaar)( nu| nou| al| nog| ermee| er mee)*\\s*[?.!]*$");
    static boolean voortgang(String tekst) { return VER.matcher(tekst.strip()).matches(); }
    private static final Pattern PRAAT = Pattern.compile("(?i)\\b(eerst|daarna|blijf|stoppen|doorgaan|door gaan|als je|zodra|maar|eventueel|ook|hoef|hoeft|hoeven|laat|laten|toch|niet|geen|nog|want|omdat|zodat|misschien|liever|straks|nadat|voortaan|zonder|behalve|minder|meer|zelf|al|gebruik|bedoel|waarom|wanneer|welke|wat|wie|hoeveel|hoe)\\b");
    /** Is dit een gesprek (bijsturen, meer dan één ding, een vraag) en geen losse duidelijke opdracht? Dan nooit via de snelle
     * herkenning, want die pakt er één stukje uit en laat de rest vallen. */
    static boolean praat(String tekst) {
        String t = tekst.strip();
        return t.contains("?") || t.matches("(?s).*[.!;\\n]\\s+\\S.*") || t.split("\\s+").length > 28 || PRAAT.matcher(t).find();
    }
}
