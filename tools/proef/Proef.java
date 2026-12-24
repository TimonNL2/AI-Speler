package nl.timon.aispeler;

import com.google.gson.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Proef van het gesprek en van het leren uit een video op het echte taalmodel, zonder Minecraft. Zie docs/VIDEOLEREN.md.
 * gesprek [keer]                    : vaste zinnen met een vaste situatie, elk antwoord nagekeken
 * video <bestand> [uitleg] [naam]   : hele weg: headless Chrome leest de video, het model maakt de les
 * Adres van het model: -Dadres=http://...:8080/v1 */
public final class Proef {
    record Zin(String bericht, String extra, List<String> moet, List<String> magNiet) {}
    static final String BASIS = """
        Positie speler: 100 70 200 in overworld, kijkrichting north
        Vliegt nu: ja
        Gevaren dichtbij: geen
        Leven 20/20, honger 18/20
        Inventaris (20 vrije plekken): 1x diamond_axe, 1x diamond_pickaxe, 1x diamond_shovel, 40x bread
        Bekende plekken:
        - base1: 95 66 210
        - xp farm: -900 160 -100
        - niet aanraken wither: 40 80 60 (the_nether)
        Kisten in de buurt (laatst gezien):
        - 98 66 205 [label: materials]: 12x red_shulker_box
        - 99 66 205: 1200x cobblestone, 640x dirt
        Farms en precieze plekken (gebruik_farm met de naam):
        - xp farm: -900.5 160.0 -100.5, kijkrichting 0/20, staan, aanvallen → xp
        Lessen die de speler je met een video gaf (zijn woord gaat voor; doen met {"actie":"vaardigheid","naam":"..."}):
        - oude slime farm (farm): Ga op het platform staan met de deuren dicht en wacht. Gebruik dit als: je slime_ball nodig hebt. Levert op: slime_ball.
        """;
    static final String SCHEM = "Schematics (nieuwste eerst): WaystoneTeleporter1W, efdcs_Slime_Farm_V2, Pumpkin_Dispensing_Variant, smelter temp\nLabels op kisten: materials, slime farm, smelter invoer, smelter uitvoer\n";
    static final List<String> SCHEMATICS = List.of("WaystoneTeleporter1W", "efdcs_Slime_Farm_V2", "Pumpkin_Dispensing_Variant", "smelter temp");
    static final String PUMPKIN = "Nu bezig: materialen Pumpkin_Dispensing_Variant • stap 1/1, al 42 minuten\nMaterialenlijst die loopt: Pumpkin_Dispensing_Variant: 31 van de 49 soorten klaar, 5210 van de 9100 items (57%). Nog te doen: 900x glass, 320x quartz_block, 64x observer, 32x wither_rose. In dit tempo nog ongeveer 31 minuten.\n";
    static final String NIETS = "Nu bezig: niets\nWachtrij: leeg\n", LEEG = "Wachtrij: leeg\n";
    static final List<Zin> ZINNEN = List.of(
        new Zin("kan je de pumpkin material list stoppen ik heb daar toch alles voor en ik gaat hem niet 2 keer maken. je mag de materials voor andere dingen ook gebruiken maar maak voor nu 1x de slime farm en 5x de waystone teleports schem. ik wil al die materials hebben doe ze in passende kisten", PUMPKIN + LEEG,
            List.of("efdcs_Slime_Farm_V2", "WaystoneTeleporter1W", "\"keer\":5", "haal_weg|in_plaats_van"), List.of("\"op\":\"stop\"", "\"naam\":\"Pumpkin_Dispensing_Variant\"")),
        new Zin("stop de materials in shulkers en dan weer in een kist gebruik zo min mogelijk shulkers ervoor", "Nu bezig: niets\nWachtrij: leeg\nWat jij laatst meldde:\n- Schematic ontvangen: WaystoneTeleporter1W. Zeg wat ik ermee moet doen.\n", List.of("verzamel_materialen", "\"shulkers\":true", "WaystoneTeleporter1W"), List.of("\"op\":\"stop\"")),
        new Zin("Laat die roses maar even zitten nu", PUMPKIN + LEEG, List.of("\"op\":\"lijst\"", "wither_rose", "\"overslaan\":true"), List.of("\"op\":\"stop\"", "\"op\":\"opdracht\"")),
        new Zin("En laat de waystones maar even zetten", "Nu bezig: materialen efdcs_Slime_Farm_V2 • stap 1/1, al 12 minuten\nMaterialenlijst die loopt: efdcs_Slime_Farm_V2: 5 van de 31 soorten klaar.\nWachtrij:\n1. materialen 5x WaystoneTeleporter1W\n2. afk bij de slime farm\n", List.of("haal_weg", "1|(?i)waystone"), List.of("\"op\":\"stop\"", "\"wat\":\"2\"", "\"op\":\"opdracht\"")),
        new Zin("kan je lekker door gaan als je zo goed als klaar bent met de slime farm kan je dan nog 5 van die waystone schematics de materials voor halen en in een kist stoppen en als je dan klaar bent. kan je hem dan afk zetten bij mijn oude slime farm en zorg dat de deuren dicht zijn. voor de zekerheid dit zijn de cords -1200, 180, -3400",
            "Nu bezig: materialen efdcs_Slime_Farm_V2 • stap 1/1, al 70 minuten (gepauzeerd)\nMaterialenlijst die loopt: efdcs_Slime_Farm_V2: 28 van de 31 soorten klaar.\n" + LEEG, List.of("WaystoneTeleporter1W", "\"keer\":5", "erna.*erna", "vaardigheid.*oude slime farm"), List.of("in_plaats_van", "\"op\":\"stop\"")),
        new Zin("ik heb de seeds zelg gehaalt. maar maak de spullen voor de waystone voor nu maar even zonder waxed copper ik doe het zerlf wel waxen straks", NIETS, List.of("WaystoneTeleporter1W", "verzamel_materialen", "\"vervang\":\\{\"waxed"), List.of("\"op\":\"stop\"")),
        new Zin("de quartz zijn bouw blokken in de farm daar mag je gewoon blokken van maken die je snel kan krijgen en die niet infested kunne worden door silver fish", PUMPKIN + LEEG, List.of("\"op\":\"lijst\"", "\"item\":\"(\\*?quartz\\*|quartz_block)\"", "\"vervang\":\""), List.of("\"op\":\"stop\"", "\"vervang\":\"(stone|cobblestone|stone_bricks|deepslate|[a-z_]*quartz[a-z_]*)\"")),
        new Zin("ik weet dat het een beetje laat si maar kan je eerst deze maken gebruik de spullen die je al hebt gefarmed voor de slime farm eventueel. deze heb ik vanavond nog nodig", "Nu bezig: materialen efdcs_Slime_Farm_V2 • stap 1/1, al 12 minuten\nMaterialenlijst die loopt: efdcs_Slime_Farm_V2: 5 van de 31 soorten klaar.\nWachtrij: leeg\nWat jij laatst meldde:\n- Schematic ontvangen: WaystoneTeleporter1W. Zeg wat ik ermee moet doen.\n", List.of("WaystoneTeleporter1W", "\"wanneer\":\"nu\""), List.of("\"op\":\"stop\"", "in_plaats_van")),
        new Zin("hij mag ze zelf pakken de lava buckets maar hij moet wel pakken terwijl hij op vaste grond staat", PUMPKIN + LEEG, List.of("onthoud"), List.of("\"op\":\"stop\"", "\"op\":\"opdracht\"")),
        new Zin("waarom sta je nou al 5 minuten stil", PUMPKIN + LEEG + "Wat jij laatst meldde:\n- De smelter is nog bezig met 900 sand, ik wacht op glass.\n", List.of("(?i)glass|sand|smelt"), List.of("\"op\":\"stop\"", "\"op\":\"opdracht\"")),
        new Zin("Top en kan je wat voor me doen. haal de materials van de pumpkin schematic en stop alles in shulkerboxen en stop de shulker boxen bv in de kist materials", NIETS, List.of("Pumpkin_Dispensing_Variant", "\"shulkers\":true", "\"kist\":\"materials\""), List.of("\"op\":\"stop\"")),
        new Zin("blijf van de materials van de slime farm dan even af. En in de nether bij de wither skel spot staan allemaal shulkers daarin zitten alle mayerials voor de wither skel farm en die moet je niet pakken", NIETS, List.of("afblijven.*slime farm", "(?i)wither"), List.of("\"op\":\"stop\"", "\"op\":\"opdracht\"")),
        new Zin("Je hoeft voor nu maar 1 keer de pumpkin recourses te krijgen ik heb straks nog wat extra schematics", PUMPKIN + LEEG, List.of("\"zeg\""), List.of("\"op\":\"stop\"", "\"op\":\"opdracht\"", "haal_weg")),
        new Zin("Ik heb de materialen van die schematic uit de oude kist gehaald die zitten op mijn main dus je kan die kist weer gebruiken ervoor", NIETS, List.of("\"zeg\""), List.of("\"op\":\"stop\"")),
        new Zin("nee ik bedoel 3 keer", "Nu bezig: materialen WaystoneTeleporter1W • stap 1/1, al 1 minuten\nMaterialenlijst die loopt: WaystoneTeleporter1W: 1 van de 9 soorten klaar. Nog te doen: 20x polished_andesite, 4x ender_pearl.\n" + LEEG, List.of("\"keer\":3", "in_plaats_van", "WaystoneTeleporter1W"), List.of("\"op\":\"stop\"")),
        new Zin("ga ff naar base1 en pak 2 stacks cobble en kom dan weer hier terug", NIETS, List.of("base1", "cobblestone", "128", "100,\\s*70,\\s*200"), List.of("\"op\":\"stop\"")),
        new Zin("stop maar met alles ik ga slapen", PUMPKIN + "Wachtrij:\n1. materialen 5x WaystoneTeleporter1W\n", List.of("\"op\":\"stop\""), List.of("\"op\":\"opdracht\"")),
        new Zin("kan je de farm voor me bouwen", NIETS, List.of("(?i)bouwen kan|niet (voor je )?bouwen|kan (ik )?(nog )?niet"), List.of("\"op\":\"stop\"", "\"op\":\"opdracht\"", "plaats_blok")),
        new Zin("vanaf nu altijd eerst torches in je hand houden als je in een grot bent. en maak er alvast 64", NIETS, List.of("onthoud", "\"craft\"|verzamel", "torch", "64"), List.of("\"op\":\"stop\"")),
        // Niet gebruikt bij het schrijven van de prompt: hieraan is te zien of hij het ook met andere woorden snapt.
        new Zin("wacht laat dat glass maar ik heb nog 20 stacks in me andere base liggen", PUMPKIN + LEEG, List.of("\"op\":\"lijst\"", "glass"), List.of("\"op\":\"stop\"", "\"op\":\"opdracht\"", "haal_weg")),
        new Zin("doe eerst ff de waystone en daarna pas weer verder met die pumpkin", PUMPKIN + LEEG, List.of("WaystoneTeleporter1W", "\"wanneer\":\"nu\""), List.of("\"op\":\"stop\"", "in_plaats_van", "Pumpkin_Dispensing_Variant\",\"keer")),
        new Zin("stop maar met die pumpkin en ga afk bij de xp farm staan", PUMPKIN + LEEG, List.of("in_plaats_van", "gebruik_farm.*xp farm"), List.of("\"op\":\"stop\"", "verzamel_materialen")),
        new Zin("kan je zo als je klaar bent ff 3 stacks bread uit base1 halen", PUMPKIN + LEEG, List.of("\"wanneer\":\"erna\"", "bread", "192"), List.of("\"op\":\"stop\"", "in_plaats_van")),
        new Zin("hoeveel van die lijst heb je nou eigenlijk al en hoelang duurt het nog", PUMPKIN + LEEG, List.of("31", "\"doe\":\\[\\]"), List.of("\"op\":\"")),
        new Zin("wil je de smelter temp schem 2 keer halen en in de kist smelter dingen stoppen. observers hoeft niet die heb ik nog", NIETS, List.of("smelter temp", "\"keer\":2", "\"kist\":\"smelter dingen\"", "overslaan.*observer"), List.of("\"op\":\"stop\"")),
        new Zin("de slime farm mag je de spullen weer van gebruiken hoor", NIETS + "Uit kisten met deze labels pak je niets (klaargezet voor de speler): slime farm\n", List.of("mag_weer.*slime farm"), List.of("\"op\":\"stop\"", "\"op\":\"opdracht\"", "\"op\":\"afblijven\"")),
        new Zin("je staat nu al een tijdje tegen een muur aan te vliegen man", PUMPKIN + LEEG, List.of("andere_aanpak"), List.of("\"op\":\"stop\"", "\"op\":\"opdracht\"")),
        new Zin("koop ff 12 bows bij die villagers van mij", NIETS, List.of("\"koop\"", "\"bow\"", "12"), List.of("\"op\":\"stop\"")),
        new Zin("die observers mag je straks doen, pak nu eerst ff 2 stacks torches voor me", PUMPKIN + LEEG, List.of("torch", "128", "\"wanneer\":\"nu\""), List.of("\"op\":\"stop\"", "in_plaats_van", "overslaan")),
        new Zin("als hij klaar is met de pumpkin zet hem dan maar bij de xp farm neer om te hitten", PUMPKIN + LEEG, List.of("\"wanneer\":\"erna\"", "gebruik_farm.*xp farm"), List.of("\"op\":\"stop\"", "in_plaats_van")),
        new Zin("ik wil van alle 3 de schematics de materials hebben behalve de smelter. alles in eigen kist", NIETS, List.of("WaystoneTeleporter1W", "efdcs_Slime_Farm_V2", "Pumpkin_Dispensing_Variant"), List.of("\"op\":\"stop\"", "\"naam\":\"smelter temp\"")),
        new Zin("er staat een kist op 120 64 210 noem die ff mining spul", NIETS, List.of("\"op\":\"label\"", "mining spul", "120"), List.of("\"op\":\"stop\"", "\"op\":\"opdracht\"")),
        new Zin("pauzeer ff ik moet er zo langs", PUMPKIN + LEEG, List.of("\"op\":\"pauze\""), List.of("\"op\":\"stop\"")),
        new Zin("bij de slime farm les klopt iets niet je moet ook de hendel aan zetten voordat je gaat staan", NIETS, List.of("les_verbeteren", "slime farm", "(?i)hendel|lever"), List.of("\"op\":\"stop\"")),
        new Zin("maak van die pumpkin toch maar 2 in plaats van 1", PUMPKIN + LEEG, List.of("Pumpkin_Dispensing_Variant", "\"keer\":2", "in_plaats_van"), List.of("\"op\":\"stop\"")));

    static Config cfg() { var c = new Config(); c.adres = System.getProperty("adres", "http://localhost:8080/v1"); c.fix(); return c; }
    static final Plan.Context CTX = new Plan.Context() {
        public Plan.Pos place(String n) { return List.of("base1", "xp farm", "materials", "slime farm", "oude slime farm").contains(n) || Plan.coords(n) != null ? new Plan.Pos(1, 64, 1) : null; }
        public Plan.Pos[] area(String s) { return new Plan.Pos[] { new Plan.Pos(0, 60, 0), new Plan.Pos(4, 62, 4) }; }
        public boolean block(String id) { return id.matches("[a-z_]+"); } public boolean item(String id) { return id.matches("[a-z_]+") && !id.matches("(roses?|cobble|glas|wool|planks|logs?)"); }
        public int minY() { return -64; } public int maxY() { return 320; }
        public String skill(String n) { return n.contains("slime farm") ? "[{\"actie\":\"wacht\",\"seconden\":1}]" : null; }
    };
    static void gesprek(int keer) throws Exception {
        var cfg = cfg(); int goed = 0, alles = 0; long som = 0, langst = 0;
        var pool = Executors.newFixedThreadPool(3); var werk = new ArrayList<Future<Object[]>>();
        for (int k = 0; k < keer; k++) for (var z : ZINNEN) werk.add(pool.submit(() -> {
            var p = new Planner(); long t = System.currentTimeMillis(); String a, fout = "";
            String sit = BASIS + z.extra() + SCHEM;
            a = p.praat(cfg, sit, z.bericht()).get(); long ms = System.currentTimeMillis() - t; boolean over = false;
            for (int i = 0; ; i++) try { for (var h : Gesprek.lees(a, z.bericht(), new Gesprek.Stand(z.extra().split("Wachtrij")[0].replace("Nu bezig: niets", ""), SCHEMATICS, Map.of("xp farm", false, "oude slime farm", true))).doe()) if (h.op().equals("opdracht")) Plan.parse(h.o().toString(), CTX); break; }
                catch (IllegalArgumentException e) { fout += " [moest over: " + e.getMessage() + "]"; if (i == 2) { fout += " ONGELDIG"; break; } a = p.praat(cfg, sit, "(Je vorige antwoord kon niet: " + e.getMessage() + " Antwoord opnieuw, met alleen handelingen en bouwstenen die bestaan en namen uit de situatie. Kan het echt niet, zeg dan in \"zeg\" waarom.) " + z.bericht()).get(); }
            String plat = a;
            // Nakijken wat de mod er echt mee doet, dus na het rechtzetten.
            try { var r = Gesprek.lees(a, z.bericht(), new Gesprek.Stand(z.extra().split("Wachtrij")[0].replace("Nu bezig: niets", ""), SCHEMATICS, Map.of("xp farm", false, "oude slime farm", true))); var u = new JsonObject(); u.addProperty("zeg", r.zeg()); var d = new JsonArray(); r.doe().forEach(h -> d.add(h.o())); u.add("doe", d); plat = u.toString(); } catch (RuntimeException e) { }
            for (var m : z.moet()) if (!java.util.regex.Pattern.compile(m).matcher(plat).find()) fout += " MIST " + m;
            for (var m : z.magNiet()) if (java.util.regex.Pattern.compile(m).matcher(plat).find()) fout += " VERBODEN " + m;
            return new Object[] { z.bericht(), plat, fout, ms };
        }));
        for (var f : werk) {
            var r = f.get(); alles++; boolean ok = !((String) r[2]).matches(".*(MIST|VERBODEN|ONGELDIG).*"); if (ok) goed++; som += (long) r[3]; langst = Math.max(langst, (long) r[3]);
            System.out.println((ok ? "GOED  " : "FOUT  ") + r[3] + " ms | " + r[0] + "\n      " + r[1] + (((String) r[2]).isEmpty() ? "" : "\n     " + r[2]));
        }
        pool.shutdown(); System.out.println("UITSLAG gesprek: " + goed + " van " + alles + " goed, gemiddeld " + som / alles + " ms, langst " + langst + " ms");
    }

    static void video(Path bestand, String info, String naam) throws Exception {
        var web = Path.of("src/main/resources/assets/aispeler/web"); var klaar = new CompletableFuture<String>();
        var srv = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 16); srv.setExecutor(Executors.newCachedThreadPool(Thread.ofPlatform().daemon().factory()));
        // De echte pagina, met een stukje erbij dat het bestand ophaalt en door bekijkVideo haalt.
        srv.createContext("/", ex -> {
            try (ex) {
                String p = ex.getRequestURI().getPath(); byte[] b;
                if (p.equals("/klaar")) { klaar.complete(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)); b = new byte[0]; }
                else if (p.equals("/video")) { ex.getResponseHeaders().set("Content-Type", "video/mp4"); ex.sendResponseHeaders(200, Files.size(bestand)); Files.copy(bestand, ex.getResponseBody()); return; }
                else if (p.equals("/proef.js")) b = "(async()=>{let r;try{const f=await(await fetch('/video')).blob();r=JSON.stringify(await bekijkVideo(f,()=>{}))}catch(e){r='FOUT '+e.message}await fetch('/klaar',{method:'POST',body:r})})()".getBytes();
                else if (p.equals("/")) b = Files.readString(web.resolve("index.html")).replace("</body>", "<script src=\"proef.js\"></script></body>").getBytes(StandardCharsets.UTF_8);
                else { var f = web.resolve(p.substring(1)).normalize(); if (!f.startsWith(web) || !Files.isRegularFile(f)) { ex.sendResponseHeaders(404, -1); return; } b = Files.readAllBytes(f); }
                ex.getResponseHeaders().set("Content-Type", p.endsWith(".js") ? "text/javascript" : p.endsWith(".css") ? "text/css" : "text/html; charset=utf-8"); ex.sendResponseHeaders(200, b.length == 0 ? -1 : b.length); if (b.length > 0) ex.getResponseBody().write(b);
            }
        });
        srv.start(); long t0 = System.currentTimeMillis();
        var tmp = Files.createTempDirectory("proef-chrome");
        var pb = new ProcessBuilder(browser(), "--headless=new", "--no-first-run", "--user-data-dir=" + tmp, "http://127.0.0.1:" + srv.getAddress().getPort() + "/").redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD);
        if (Files.isDirectory(Path.of("/opt/pw-browsers"))) pb.command().add(1, "--no-sandbox");
        var chrome = pb.start(); String uit;
        try { uit = klaar.get(8, TimeUnit.MINUTES); } finally { chrome.destroy(); srv.stop(0); }
        if (uit.startsWith("FOUT")) throw new IllegalStateException(uit);
        var o = JsonParser.parseString(uit).getAsJsonObject(); o.addProperty("info", info); o.addProperty("naam", naam); o.addProperty("bestand", bestand.getFileName().toString());
        var v = VideoLes.lees(o); long t1 = System.currentTimeMillis();
        System.out.println("BEKEKEN " + bestand.getFileName() + ": " + VideoLes.r(v.duur()) + " s, " + v.spoor().size() + " plekken gelezen, " + v.beelden().size() + " beelden, " + uit.length() / 1024 + " KB, in " + (t1 - t0) / 1000 + " s");
        for (int i = 0; i < v.spoor().size(); i += Math.max(1, v.spoor().size() / 6)) System.out.println("  " + v.spoor().get(i));
        var uitvoer = System.getProperty("beelden"); // map om de gekozen beelden zelf te bekijken
        if (uitvoer != null) { Files.createDirectories(Path.of(uitvoer)); int n = 0; for (var b : v.beelden()) Files.write(Path.of(uitvoer, "beeld" + n++ + ".jpg"), java.util.Base64.getDecoder().decode(b.jpeg())); }
        if (System.getProperty("alleen") != null) return;
        var cfg = cfg(); var p = new Planner(); var delen = new ArrayList<CompletableFuture<String>>();
        for (int i = 0; i < v.beelden().size(); i += VideoLes.PER_KEER) {
            int van = i, tot = Math.min(v.beelden().size(), i + VideoLes.PER_KEER); var beelden = new ArrayList<Map.Entry<String, String>>();
            for (int k = van; k < tot; k++) beelden.add(Map.entry(VideoLes.bijschrift(v, k), v.beelden().get(k).jpeg()));
            delen.add((delen.size() >= 3 ? delen.get(delen.size() - 3).handle((a, e) -> 0) : CompletableFuture.completedFuture(0)).thenCompose(x -> p.kijk(cfg, VideoLes.KIJK, VideoLes.kijkVraag(v, van, tot), beelden)));
        }
        var ant = new ArrayList<String>(); for (var d : delen) ant.add(d.get());
        var spoor = v.spoor().size() >= 2 ? v.spoor() : VideoLes.uitAntwoorden(ant, v); var stops = VideoLes.metGenoemd(VideoLes.stops(spoor), info); String gezien = String.join("", ant.stream().map(a -> VideoLes.gezien(a, v)).toList());
        long t2 = System.currentTimeMillis(); System.out.println("GEZIEN in " + (t2 - t1) / 1000 + " s (" + VideoLes.dimensie(ant) + "):\n" + gezien + "STOPS:"); stops.forEach(s -> System.out.println("  " + s.text()));
        String les = p.once(cfg, VideoLes.LES, VideoLes.lesVraag(naam, info, gezien, stops, null, null)).get();
        System.out.println("ANTWOORD in " + (System.currentTimeMillis() - t2) + " ms: " + les.replaceAll("\\s+", " "));
        var l = VideoLes.maak(les, naam, info, gezien, stops, VideoLes.dimensie(ant), id -> id.matches("[a-z_]+"), 0); l = VideoLes.metVraag(l, VideoLes.twijfel(v, stops));
        System.out.println("LES: " + l.text() + "\n  stappen " + l.stappen() + "\n  vragen " + l.vragen());
        String beter = System.getProperty("beter");
        if (beter != null) { stops = VideoLes.metGenoemd(stops, beter); String n = p.once(cfg, VideoLes.LES, VideoLes.lesVraag("", info + "\nLater gezegd: " + beter, gezien, stops, l.antwoord(), beter)).get(); var m = VideoLes.maak(n, "", info, gezien, stops, l.dim(), id -> id.matches("[a-z_]+"), 0); System.out.println("VERBETERD: " + m.text() + "\n  stappen " + m.stappen()); }
    }
    private static String browser() {
        for (var p : List.of("/opt/pw-browsers/chromium", "C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe", "C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe", "C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe", "C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe")) if (Files.exists(Path.of(p))) return p;
        throw new IllegalStateException("Geen Chrome of Edge gevonden.");
    }
    public static void main(String[] a) throws Exception {
        if (a.length > 1 && a[0].equals("video")) video(Path.of(a[1]), a.length > 2 ? a[2] : "", a.length > 3 ? a[3] : "");
        else gesprek(a.length > 1 ? Integer.parseInt(a[1]) : 1);
        System.exit(0);
    }
}
