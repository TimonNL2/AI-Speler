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
        {"op":"haal_weg","wat":"nu"|"<naam of nummer uit de wachtrij>"}  (één opdracht of lijst hoeft niet meer, de rest gaat door; "nu" = wat nu loopt)
        {"op":"lijst","item":"<item-id>","overslaan":true|false,"aantal":<totaal nodig>,"vervang":"<ander item-id>"}  (de materialenlijst die NU loopt aanpassen; alleen de velden die veranderen)
           Een * past op alles: {"op":"lijst","item":"*quartz*","vervang":"smooth_stone"} = elke soort quartz.
        {"op":"onthoud","tekst":"<regel of uitleg kort in zijn woorden>"}  (blijvende voorkeuren en weetjes, geen opdrachten)
        {"op":"vergeet_uitleg","nummer":<n>}
        {"op":"afblijven","waarvan":"<naam van een kist, plek of farm>" of "hier","pos":[x,y,z] (alleen als hij coördinaten noemt),"straal":<blokken>}  (daar nooit iets pakken; één handeling per ding dat hij noemt, met de naam van precies dat ding)
        {"op":"mag_weer","waarvan":"<naam>"}
        {"op":"label","label":"<naam voor de kist, bv. smelter invoer>","pos":[x,y,z] of weglaten voor de kist waar hij naar kijkt}
        {"op":"les_verbeteren","naam":"<les>","verbetering":"<wat er anders moet>"}   {"op":"les_vergeten","naam":"<les>"}
        {"op":"andere_aanpak","wat":"andere plek"|"kom eruit"|"sla dit item over"}  (als hij zegt dat je vastzit of het anders moet doen)

        Regels:
        - Zegt hij iets NIET te doen of iets over te slaan, doe het dan ook niet. "Laat X maar zitten" = haal_weg als X een opdracht is (ook in de wachtrij), of lijst met overslaan als X een item op de lopende lijst is.
        - "stop de materials in shulkers" of "stop ze in een kist" betekent ERIN DOEN, niet ophouden. Loopt er geen lijst, dan bedoelt hij: verzamel_materialen van de schematic waar het net over ging (de laatst ontvangen), met "shulkers":true en een "kist". Zelf lege shulkers uit een kist halen hoort daar nooit bij.
        - {"op":"stop"} nooit samen met een opdracht. "Stop de X lijst en doe Y" = opdracht Y met "in_plaats_van" als X nu loopt.
        - "Als je klaar bent met X, doe dan Y en daarna Z": X loopt al en gaat door, Y en Z zijn allebei "erna", op volgorde. Staat X op pauze, begin dan met {"op":"verder"}.
        - Verbetert hij een aantal of naam van wat nu loopt ("nee ik bedoel ..."), dan is het dezelfde opdracht opnieuw met "in_plaats_van".
        - Mag je voor een blok iets anders nemen, kies dan een ander materiaal dat makkelijk te krijgen is, niet een andere soort van hetzelfde blok. Silverfish zitten in: stone, cobblestone, stone_bricks, deepslate; smooth_stone en polished_andesite zijn wel goed.
        - Iets "zonder waxed copper" omdat hij zelf gaat waxen: dezelfde blokken zonder wax halen, dus "vervang":{"waxed_*":"*"}, niet overslaan.
        - Moet er bij het afk staan eerst iets gebeuren (deuren dicht), gebruik dan de les van die farm; daar zit dat al in.
        - Elke schematic krijgt een eigen kist, tenzij hij er zelf een noemt. Neem nooit de kist van een andere schematic.
        - Onthoud alleen wat hij zei. Verzin er geen getallen of regels bij.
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
        Bij verzamel_materialen mag ook: "keer":<hoe vaak de schematic, standaard 1>, "overslaan":["<item-id>"], "vervang":{"<item-id>":"<ander item-id>"} (* mag, zoals bij lijst), "aantallen":{"<item-id>":<n>}
           Wil hij de materialen "in een kist", dan ook in shulkers: "shulkers":true en "kist":"<label>". Noemt hij geen label, gebruik dan een korte naam van de schematic.
        Afk staan is: ga_naar en dan {"actie":"wacht","seconden":<tot 43200>}; voor een farm die je kent gebruik_farm of de les.

        Voorbeelden:
        Bericht: kan je eerst ff 2 stacks torches maken en ga dan weer verder  (Nu bezig: materialen Kasteel)
        {"zeg":"Doe ik: eerst 128 torches, daarna ga ik verder met het kasteel.","doe":[{"op":"opdracht","wanneer":"nu","naam":"128 torches","stappen":[{"actie":"craft","item":"torch","aantal":128}]}]}
        Bericht: haal de mats voor kasteel 3x en stop alles in shulkers in de kist bouw. geen glass want dat heb ik al. en als je dan klaar bent ga maar afk bij de iron farm  (Schematics: Kasteel_v2)
        {"zeg":"Ik verzamel de materialen voor 3x Kasteel_v2 zonder glass, in shulkers in de kist bouw. Daarna ga ik afk bij de iron farm.","doe":[{"op":"opdracht","wanneer":"nu","naam":"materialen 3x Kasteel_v2","stappen":[{"actie":"verzamel_materialen","naam":"Kasteel_v2","keer":3,"shulkers":true,"kist":"bouw","overslaan":["glass"]}]},{"op":"opdracht","wanneer":"erna","naam":"afk bij de iron farm","stappen":[{"actie":"gebruik_farm","naam":"iron farm","minuten":240}]}]}
        Bericht: laat die torches maar zitten  (Wachtrij: 1. 128 torches)
        {"zeg":"Oké, de torches doe ik niet meer.","doe":[{"op":"haal_weg","wat":"1"}]}
        Bericht: stop maar met het kasteel dat heb ik al. doe maar 2x de brug schem, en als dat klaar is ff 64 ladders  (Nu bezig: materialen Kasteel_v2. Schematics: Brug_3)
        {"zeg":"Het kasteel stopt. Ik haal nu de materialen voor 2x Brug_3 en maak daarna 64 ladders.","doe":[{"op":"opdracht","wanneer":"in_plaats_van","naam":"materialen 2x Brug_3","stappen":[{"actie":"verzamel_materialen","naam":"Brug_3","keer":2,"shulkers":true,"kist":"brug"}]},{"op":"opdracht","wanneer":"erna","naam":"64 ladders","stappen":[{"actie":"craft","item":"ladder","aantal":64}]}]}
        Bericht: ga lekker door en als je klaar bent met het kasteel doe dan de brug, en dan afk bij de iron farm  (Nu bezig: materialen Kasteel_v2 (gepauzeerd). Lessen: iron farm)
        {"zeg":"Ik ga verder met het kasteel. Daarna de materialen voor Brug_3, en dan ga ik afk bij de iron farm.","doe":[{"op":"verder"},{"op":"opdracht","wanneer":"erna","naam":"materialen Brug_3","stappen":[{"actie":"verzamel_materialen","naam":"Brug_3","shulkers":true,"kist":"brug"}]},{"op":"opdracht","wanneer":"erna","naam":"afk bij de iron farm","stappen":[{"actie":"vaardigheid","naam":"iron farm"}]}]}
        Bericht: blijf ff van de spullen voor de brug af en van de shulkers bij de blaze spot  (Labels op kisten: bouw, brug)
        {"zeg":"Ik pak niets uit de kist brug en niets bij de blaze spot.","doe":[{"op":"afblijven","waarvan":"brug"},{"op":"afblijven","waarvan":"blaze spot"}]}
        Bericht: kan je het kasteel voor me bouwen
        {"zeg":"Bouwen kan ik nog niet. Ik kan wel alle materialen ervoor halen, zal ik dat doen?","doe":[]}
        Bericht: voor dat glass mag je ook white stained glass pakken  (materialenlijst loopt met glass erop)
        {"zeg":"Goed, ik neem white_stained_glass in plaats van glass.","doe":[{"op":"lijst","item":"glass","vervang":"white_stained_glass"}]}
        """;

    /** Een typefout die de betekenis omdraait: "laat de waystones maar even zetten" is zitten (24-12 begon hij er juist aan). */
    static String typ(String bericht) { return bericht.replaceAll("(?i)(\\blaat\\b[^.!?\\n]{1,60}\\b(?:maar|even|ff|nu|eerst)\\s+)zetten\\b", "$1zitten"); }
    /** Wat het model net verkeerd kiest maar duidelijk bedoelt: "stop" met een nieuwe opdracht erbij is niet alles stoppen, en
     * "haal weg wat nu loopt" plus een opdracht voor nu is in plaats van. Coördinaten bij afblijven alleen als jij ze noemde. */
    static List<Handeling> recht(List<Handeling> doe, String bericht) {
        boolean opdracht = doe.stream().anyMatch(h -> h.op().equals("opdracht")), weg = false, vervangen = false; var out = new ArrayList<Handeling>();
        for (var h : doe) if (opdracht && h.op().equals("stop") || h.op().equals("haal_weg") && h.s("wat").equalsIgnoreCase("nu")) weg = true;
        boolean nu = doe.stream().anyMatch(h -> h.op().equals("opdracht") && !h.s("wanneer").equals("erna"));
        for (var h : doe) {
            var o = h.o().deepCopy();
            if (opdracht && h.op().equals("stop") || h.op().equals("haal_weg") && h.s("wat").equalsIgnoreCase("nu")) {
                if (nu) continue;
                if (h.op().equals("stop")) { o = new JsonObject(); o.addProperty("op", "haal_weg"); o.addProperty("wat", "nu"); out.add(new Handeling("haal_weg", o)); continue; }
            }
            if (weg && nu && !vervangen && h.op().equals("opdracht") && !h.s("wanneer").equals("erna")) { o.addProperty("wanneer", "in_plaats_van"); vervangen = true; }
            if (h.op().equals("afblijven") && o.has("pos") && o.get("pos").isJsonArray()) for (var e : o.getAsJsonArray("pos"))
                if (!e.isJsonPrimitive() || !bericht.contains(e.getAsString().replaceAll("\\.0$", ""))) { o.remove("pos"); break; }
            out.add(new Handeling(h.op(), o));
        }
        return List.copyOf(out);
    }
    static Antwoord lees(String antwoord, String bericht) { var a = lees(antwoord); return new Antwoord(a.zeg(), recht(a.doe(), bericht)); }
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
