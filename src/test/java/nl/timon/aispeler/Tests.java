package nl.timon.aispeler;

import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Controles zonder Minecraft: labels, kubus, plannen, geheugen, padzoeken, instellingen en opnamebestanden. */
public class Tests {
    static int checks;
    static void ok(boolean b, String what) {
        checks++;
        if (!b) throw new AssertionError("Controle " + checks + ": " + what);
    }
    static void rejects(String json, Plan.Context ctx, String what) {
        try { Plan.parse(json, ctx); throw new AssertionError("Onverwacht geaccepteerd (" + what + "): " + json); }
        catch (IllegalArgumentException expected) { checks++; }
    }

    public static void main(String[] args) throws Exception {
        labels(); cube(); plans(); memory(); paths(); config(); sink(); bridge(); planner(); mods(); style(); mining(); watching(); crafting(); agent(); demo(); quick(); xaero(); layers(); leads(); schematicName(); notes(); labels2(); store(); route(); recipes(); adopt(); video(); gesprek();
        System.out.println(checks + " controles geslaagd.");
    }

    /** Zo praat timon echt (coördinaten verzonnen): dit moet allemaal naar het gesprek, niet naar een snel commando dat er één stukje uit pakt. */
    static final List<String> ZINNEN = List.of(
        "kan je de pumpkin material list stoppen ik heb daar toch alles voor en ik gaat hem niet 2 keer maken. maak voor nu 1x de slime farm en 5x de waystone teleports schem",
        "stop de materials in shulkers en dan weer in een kist gebruik zo min mogelijk shulkers ervoor", "Laat die roses maar even zitten nu", "En laat de waystones maar even zetten",
        "kan je lekker door gaan als je zo goed als klaar bent met de slime farm kan je dan nog 5 van die waystone schematics de materials voor halen en in een kist stoppen",
        "ik heb de seeds zelg gehaalt. maar maak de spullen voor de waystone voor nu maar even zonder waxed copper", "verder wil ik dat je ook glass haalt", "ja maar eerst de slime farm",
        "stop maar met de waystones en ga door met de slime farm", "vergeet niet dat ik geen silk touch wil op netherrack", "ik weet dat het een beetje laat si maar kan je eerst deze maken",
        "waarom sta je stil", "blijf van de materials van de slime farm af", "nee doe eerst hout", "wat heb je nog nodig");
    static void gesprek() throws Exception {
        for (var z : ZINNEN) {
            ok(Gesprek.kort(z) == null && !Gesprek.beheer(z) && !Gesprek.voortgang(z), "geen los commando: " + z);
            ok(Gesprek.praat(z), "hoort in het gesprek: " + z);
            ok(Escort.parse(z) == null && Approach.parse(z) == null && !Approach.watching(z) && Coach.command(z.toLowerCase(Locale.ROOT)) == null, "geen meekijken of ingrijpen: " + z);
        }
        ok("stop".equals(Gesprek.kort("Stop!")) && "stop".equals(Gesprek.kort("stop maar")) && "verder".equals(Gesprek.kort("ga maar weer verder") == null ? Gesprek.kort("ga verder") : "verder") && "pauze".equals(Gesprek.kort("wacht even")) && "ja".equals(Gesprek.kort("ja doe maar"))
            && "overslaan".equals(Gesprek.kort("sla deze stap over")) && Gesprek.kort("stop de materials in shulkers") == null, "korte commando's");
        ok(Gesprek.beheer("onthoud basis") && Gesprek.beheer("server toestaan") && Gesprek.beheer("opname weg 5") && Gesprek.beheer("vergeet xp farm") && !Gesprek.beheer("onthoud dat ik geen glass wil") && Gesprek.beheer("onthoud birch bos op 10 70 -20"), "beheer");
        for (var z : List.of("maar hoe ver is hij nu al", "hoe ver ben je?", "Hoe lang nog", "ben je al klaar?", "wat ben je nu aan het doen")) ok(Gesprek.voortgang(z), "voortgang: " + z);
        ok(!Gesprek.voortgang("hoe ver is het naar de nether portal"), "geen voortgang");
        for (var z : List.of("haal de materials van de schematic en stop alles in shulkerboxen en stop de shulker boxen in de kist materials", "ga naar basis", "verzamel 4 oak_log, 8 quartz in kist test vers"))
            ok(!Gesprek.praat(z) && Gesprek.kort(z) == null, "losse opdracht blijft snel: " + z);
        var a = Gesprek.lees("Oké! {\"zeg\":\"Doe ik.\",\"doe\":[{\"op\":\"opdracht\",\"wanneer\":\"erna\",\"naam\":\"hout\",\"stappen\":[{\"actie\":\"hak_bomen\",\"aantal\":16}]},{\"op\":\"haal_weg\",\"wat\":\"nu\"}]}");
        ok(a.zeg().equals("Doe ik.") && a.doe().size() == 2 && a.doe().get(0).s("wanneer").equals("erna") && Plan.parse(a.doe().get(0).o().toString(), ctx(false)).steps().size() == 1, "antwoord met twee handelingen");
        ok(Gesprek.lees("{\"uitleg\":\"Hakken.\",\"stappen\":[{\"actie\":\"hak_bomen\",\"aantal\":16}]}").doe().getFirst().op().equals("opdracht"), "oud formaat telt ook");
        for (var fout : List.of("{\"zeg\":\"\",\"doe\":[]}", "{\"zeg\":\"x\",\"doe\":[{\"op\":\"ontplof\"}]}", "{\"zeg\":\"x\",\"doe\":[{\"op\":\"opdracht\",\"stappen\":[]}]}"))
            try { Gesprek.lees(fout); throw new AssertionError("geaccepteerd: " + fout); } catch (IllegalArgumentException e) { checks++; }
        // De voorbeelden in de prompt moeten zelf kloppen, anders leert het model het fout.
        var alles = new Plan.Context() {
            public Plan.Pos place(String n) { return new Plan.Pos(1, 64, 1); } public Plan.Pos[] area(String s) { return ctx(true).area(s); }
            public boolean block(String id) { return true; } public boolean item(String id) { return !id.startsWith("rose"); } public int minY() { return -64; } public int maxY() { return 320; }
            public String skill(String n) { return "[{\"actie\":\"wacht\",\"seconden\":1}]"; }
        };
        int n = 0;
        for (var r : Gesprek.SYSTEM.split("\n")) if (r.startsWith("{\"zeg\":\"") && !r.contains("<kort")) { for (var h : Gesprek.lees(r).doe()) if (h.op().equals("opdracht")) Plan.parse(h.o().toString(), alles); n++; }
        ok(n == 8, "voorbeelden in de prompt: " + n);
        var p = Plan.parse("{\"stappen\":[{\"actie\":\"verzamel_materialen\",\"naam\":\"x\",\"keer\":5,\"shulkers\":true,\"kist\":\"k\",\"overslaan\":[\"minecraft:Glass\"],\"vervang\":{\"quartz_block\":\"smooth stone\"},\"aantallen\":{\"torch\":3}}]}", alles);
        ok(p.steps().size() == 2 && p.steps().get(0) instanceof Plan.Aanpassen q && q.overslaan().contains("glass") && q.vervang().get("quartz_block").equals("smooth_stone") && q.aantallen().get("torch") == 3 && p.steps().get(1) instanceof Plan.Materialen m && m.keer() == 5, "lijst met aanpassingen");
        rejects("{\"stappen\":[{\"actie\":\"verzamel_materialen\",\"overslaan\":[\"roses\"]}]}", alles, "onbekend item overslaan");
        // Rechtzetten wat het model net verkeerd kiest (gemeten op het echte model, 24-12).
        var stand = new Gesprek.Stand("materialen Kasteel_v2 • 3 van 9", List.of("Brug_3", "Kasteel_v2"), Map.of("slime farm", false, "oude slime farm", true));
        java.util.function.BiFunction<String, String, String> recht = (doe, b) -> Gesprek.lees("{\"zeg\":\"x\",\"doe\":[" + doe + "]}", b, stand).doe().stream().map(h -> h.op() + ":" + h.s("wanneer") + h.s("wat") + (h.o().has("pos") ? "pos" : "")).toList().toString();
        String op = "{\"op\":\"opdracht\",\"wanneer\":\"%s\",\"stappen\":[{\"actie\":\"wacht\",\"seconden\":1}]}";
        ok(recht.apply("{\"op\":\"stop\"}," + op.formatted("nu") + "," + op.formatted("nu"), "").equals("[opdracht:in_plaats_van, opdracht:nu]"), "stop met opdracht = in plaats van");
        ok(recht.apply("{\"op\":\"haal_weg\",\"wat\":\"nu\"}," + op.formatted("nu"), "").equals("[opdracht:in_plaats_van]"), "weg + nu = in plaats van");
        ok(recht.apply("{\"op\":\"stop\"}," + op.formatted("erna"), "").equals("[haal_weg:nu, opdracht:erna]") && recht.apply("{\"op\":\"stop\"}", "").equals("[stop:]") && recht.apply("{\"op\":\"haal_weg\",\"wat\":\"2\"}," + op.formatted("nu"), "").equals("[haal_weg:2, opdracht:nu]"), "stop en wachtrij blijven wat ze zijn");
        String af = "{\"op\":\"afblijven\",\"waarvan\":\"slime farm\",\"pos\":[98,66,205]}";
        ok(recht.apply(af, "blijf van de slime farm af").equals("[afblijven:]") && recht.apply(af, "blijf af van 98 66 205").equals("[afblijven:pos]"), "geen verzonnen coördinaten");
        ok(Gesprek.typ("En laat de waystones maar even zetten").endsWith("even zitten") && Gesprek.typ("laat de bot een torch zetten").endsWith("zetten") && Gesprek.typ("kan je hem afk zetten").endsWith("zetten"), "zetten als typefout voor zitten");
        var ps = Plan.passend("waxed_*", "*", List.of("minecraft:waxed_cut_copper", "minecraft:glass"));
        ok(ps.equals(Map.of("minecraft:waxed_cut_copper", "minecraft:cut_copper")) && Plan.passend("*quartz*", "smooth_stone", List.of("minecraft:quartz_block", "minecraft:smooth_quartz", "minecraft:tuff")).equals(Map.of("minecraft:quartz_block", "minecraft:smooth_stone", "minecraft:smooth_quartz", "minecraft:smooth_stone")) && Plan.passend("tuff", null, List.of("minecraft:tuff")).size() == 1, "patroon met *: " + ps);
        ok(Plan.parse("{\"stappen\":[{\"actie\":\"verzamel_materialen\",\"naam\":\"x\",\"vervang\":{\"waxed_*\":\"*\"}}]}", alles).steps().getFirst() instanceof Plan.Aanpassen q2 && q2.vervang().get("waxed_*").equals("*"), "patroon in een plan");
        java.util.function.BiFunction<String, String, String> vol = (doe, b) -> Gesprek.lees("{\"zeg\":\"x\",\"doe\":[" + doe + "]}", b, stand).doe().stream().map(h -> h.o().toString()).toList().toString();
        String mats = "{\"op\":\"opdracht\",\"wanneer\":\"%s\",\"stappen\":[{\"actie\":\"verzamel_materialen\",\"naam\":\"%s\",\"kist\":\"brug\"}]}";
        String eerst = mats.formatted("in_plaats_van", "Brug_3") + "," + mats.formatted("erna", "Kasteel_v2");
        ok(recht.apply(eerst, "doe eerst ff de brug en daarna pas weer verder").equals("[opdracht:nu]") && recht.apply(eerst, "stop het kasteel, doe eerst de brug").equals("[opdracht:in_plaats_van, opdracht:erna]"), "eerst X: wat loopt komt vanzelf terug");
        ok(vol.apply(mats.formatted("nu", "Brug_3"), "haal ze en in de kist brug dingen stoppen").contains("\"kist\":\"brug dingen\"") && vol.apply(mats.formatted("nu", "Brug_3"), "stop ze in de kist brug en ga dan weg").contains("\"kist\":\"brug\""), "hele naam van de kist");
        ok(recht.apply(mats.formatted("nu", "Brug_3") + "," + mats.formatted("erna", "Kasteel_v2"), "eerst de brug en dan weer het kasteel").equals("[opdracht:nu]"), "niet dubbel in de wachtrij");
        String over = "{\"op\":\"lijst\",\"item\":\"observer\",\"overslaan\":true}";
        ok(recht.apply(over, "die observers mag je straks doen").equals("[]") && recht.apply(over, "observers hoeft niet, doe ik straks zelf").equals("[lijst:]"), "uitstellen is geen overslaan");
        ok(vol.apply("{\"op\":\"opdracht\",\"stappen\":[{\"actie\":\"ga_naar\",\"doel\":[1,2,3]}]}", "zet hem bij de slime farm neer om te hitten").contains("gebruik_farm") && !vol.apply("{\"op\":\"opdracht\",\"stappen\":[{\"actie\":\"ga_naar\",\"doel\":[1,2,3]}]}", "ga naar de slime farm").contains("gebruik_farm"), "slaan bij een farm");
        ok(vol.apply("{\"op\":\"opdracht\",\"stappen\":[{\"actie\":\"ga_naar\",\"doel\":[1,2,3]},{\"actie\":\"leg_in_kist\",\"item\":\"alles\",\"plek\":\"slime farm\"}]}", "als hij klaar is zet hem dan bij de slime farm neer om te hitten").contains("gebruik_farm"), "hem is de bot");
        String glas = vol.apply("{\"op\":\"opdracht\",\"stappen\":[{\"actie\":\"craft\",\"item\":\"glass\",\"aantal\":104}]}", "maak 104 glass met een gewone furnace en niet met mijn smelter want die staat stil");
        ok(glas.contains("\"oven\":true") && Gesprek.praat("maak 104 glass met een gewone furnace") && Plan.parse(com.google.gson.JsonParser.parseString(glas).getAsJsonArray().get(0).toString(), alles).steps().getFirst() instanceof Plan.Aanpassen ov && ov.oven(), "gewone furnace komt bij de stap aan");
        ok(recht.apply(op.formatted("nu"), "stop maar met die kasteel en ga afk").equals("[opdracht:in_plaats_van]") && recht.apply(op.formatted("nu"), "stop met stilstaan en ga door").equals("[opdracht:nu]"), "stop met wat loopt");
        ok(recht.apply(mats.formatted("erna", "Kasteel_v2"), "je zit vast man").equals("[]") && recht.apply(mats.formatted("erna", "Kasteel_v2"), "doe hem daarna nog een keer").equals("[opdracht:erna]") && recht.apply("{\"op\":\"lijst\",\"item\":\"*\",\"overslaan\":false}", "").equals("[]"), "lopende lijst niet dubbel en niet omgezet");
        ok(vol.apply("{\"op\":\"afblijven\",\"waarvan\":\"materials\"}", "blijf van de materials van de slime farm dan even af. en in de nether").contains("\"slime farm\"") && vol.apply("{\"op\":\"afblijven\",\"waarvan\":\"materials\"}", "blijf van de kist materials af").contains("\"materials\""), "afblijven van het goede ding");
        ok(vol.apply("{\"op\":\"opdracht\",\"stappen\":[{\"actie\":\"vaardigheid\",\"naam\":\"Brug_3\"}]}", "maak deze").contains("verzamel_materialen"), "schematic is geen vaardigheid");
        String afk = "{\"op\":\"opdracht\",\"stappen\":[{\"actie\":\"ga_naar\",\"doel\":[1,2,3]},{\"actie\":\"wacht\",\"seconden\":43200}]}";
        String af1 = vol.apply(afk, "zet hem afk bij mijn oude slime farm"), af2 = vol.apply(afk, "ga afk bij de slime farm");
        ok(af1.contains("vaardigheid") && af1.contains("\"minuten\":720") && !af2.contains("vaardigheid") && af2.contains("gebruik_farm") && vol.apply(afk, "wacht bij het portaal").contains("ga_naar"), "afk bij een farm gebruikt de farm");
        try { vol.apply("{\"op\":\"opdracht\",\"stappen\":[{\"actie\":\"haal_uit_kist\",\"item\":\"red_shulker_box\",\"aantal\":12}]}", "stop de materials in shulkers"); throw new AssertionError("lege shulkers"); } catch (IllegalArgumentException e) { ok(e.getMessage().contains("Brug_3"), "uitleg over shulkers vullen"); }
        ok(Plan.parse("{\"stappen\":[{\"actie\":\"koop\",\"item\":\"bow\",\"aantal\":10}]}", alles).steps().getFirst() instanceof Plan.Koop kp && kp.aantal() == 10 && kp.level() == 0, "kopen bij een villager");
        // Wachtrij.
        var w = new Wachtrij(); w.achteraan(new Wachtrij.Taak("materialen 5x waystone", "", "{}", null)); w.achteraan(new Wachtrij.Taak("afk bij de slime farm", "", "{}", null)); w.vooraan(new Wachtrij.Taak("half werk", "tekst", "", null));
        w.opPlek(1, new Wachtrij.Taak("tussendoor", "", "{}", null));
        ok(w.alles().stream().map(Wachtrij.Taak::naam).toList().equals(List.of("half werk", "tussendoor", "materialen 5x waystone", "afk bij de slime farm")), "volgorde");
        ok("materialen 5x waystone".equals(w.weg("de waystones")) && w.weg("iets anders") == null && "half werk".equals(w.weg("1")), "uit de wachtrij op naam of nummer");
        var terug = Wachtrij.fromJson(w.toJson(new Wachtrij.Taak("loopt nu", "", "{}", null)));
        ok(terug.volgende() == null && terug.alles().size() == 3, "na opstarten niets vanzelf"); terug.achteraan(new Wachtrij.Taak("nieuw", "", "{}", null)); ok(terug.volgende().naam().equals("nieuw"), "nieuw werk mag wel"); terug.vrij();
        ok(terug.volgende().naam().equals("loopt nu") && terug.alles().size() == 2 && Wachtrij.fromJson("kapot").leeg(), "wachtrij na opnieuw opstarten, met wat liep vooraan");
        // Afblijven.
        var mem = new Memory(); String o = "minecraft:overworld";
        mem.verboden("wither skeleton", "minecraft:the_nether", 100, 64, 100, 20, 1); mem.chest("minecraft:the_nether", 110, 64, 100, "minecraft:red_shulker_box", Map.of("minecraft:obsidian", 64), 1); mem.chest(o, 5, 64, 5, "minecraft:chest", Map.of("minecraft:stone", 64), 1); mem.label(o, 5, 64, 5, "slime farm");
        ok(mem.forbidden("minecraft:the_nether", 110, 64, 100) && !mem.forbidden("minecraft:the_nether", 130, 64, 100) && !mem.forbidden(o, 100, 64, 100), "afblijven met eigen straal");
        ok(mem.chests().stream().noneMatch(ch -> ch.dim().endsWith("nether") && mem.mayTake(ch)), "shulkers daar niet pakken");
        mem.target("klaar"); mem.blijfAf("Slime Farm"); var terugAf = Memory.fromJson(mem.toJson());
        ok(terugAf.afblijven().equals(List.of("kist slime farm", "plek wither")) && terugAf.chests().stream().noneMatch(terugAf::mayTake) && terugAf.untarget("slime farm") && terugAf.afblijven().size() == 1, "afblijven noemt alleen wat de speler zei: " + terugAf.afblijven()); mem.untarget("slime farm");
        mem.target("slime farm"); ok(mem.chests().stream().noneMatch(mem::mayTake) && mem.untarget("Slime Farm") && mem.chests().stream().anyMatch(mem::mayTake), "kist met label afblijven en weer vrijgeven");
        ok(Memory.fromJson(mem.toJson()).forbidden("minecraft:the_nether", 81, 64, 100) && !Memory.fromJson(mem.toJson()).forbidden("minecraft:the_nether", 79, 64, 100), "straal onthouden");
    }
    static void video() throws Exception {
        var o = new com.google.gson.JsonObject(); var spoor = new com.google.gson.JsonArray(); var beelden = new com.google.gson.JsonArray();
        for (int i = 0; i <= 40; i++) { // 5 s stilstaan, vliegen, 5 s stilstaan
            var q = new com.google.gson.JsonObject(); double x = i <= 10 ? 0.5 : i >= 30 ? 60.5 : (i - 10) * 3 + .5;
            q.addProperty("t", i / 2.0); q.addProperty("x", x); q.addProperty("y", 64); q.addProperty("z", -10.5); q.addProperty("kant", i < 30 ? "east" : "north"); spoor.add(q);
        }
        for (int i = 0; i < 8; i++) { var b = new com.google.gson.JsonObject(); b.addProperty("t", i * 2.5); b.addProperty("jpeg", "AAAA"); beelden.add(b); }
        o.add("spoor", spoor); o.add("beelden", beelden); o.addProperty("info", "dit is mijn slime farm"); o.addProperty("duur", 20);
        var v = VideoLes.lees(o); var stops = VideoLes.stops(v.spoor());
        ok(stops.size() == 2 && stops.get(0).x() == .5 && stops.get(1).x() == 60.5 && stops.get(1).kant().equals("north") && stops.get(1).nr() == 2, "twee stops: " + stops);
        ok(VideoLes.weg(v.spoor()).size() == 21 && VideoLes.weg(v.spoor()).getLast()[2] == -11, "weg in blokken");
        ok(VideoLes.bijschrift(v, 0).contains("0.5 64 -10.5") && VideoLes.bijschrift(v, 7).contains("north"), "bijschrift met plek");
        String kijk = "{\"dimensie\":\"nether\",\"beelden\":[{\"nr\":1,\"ziet\":\"Een farm.\",\"doet\":\"staat stil\"},{\"nr\":99,\"ziet\":\"x\"}],\"plek\":[1,2,3]}";
        ok(VideoLes.gezien(kijk, v).strip().split("\n").length == 1 && VideoLes.dimensie(List.of(kijk, "stuk", kijk)).equals("minecraft:the_nether") && VideoLes.dimensie(List.of("x")).equals("minecraft:overworld"), "beschrijving en dimensie");
        ok(VideoLes.uitAntwoorden(List.of(kijk, kijk), v).size() == 2, "plek uit het taalmodel als de lezer niets vond");
        ok(VideoLes.uitAntwoorden(List.of(kijk), v).isEmpty() && VideoLes.uitAntwoorden(List.of(kijk, kijk.replace("[1,2,3]", "[1,2,-3993]")), v).isEmpty(), "gelezen plekken die elkaar tegenspreken tellen niet");
        var gen = VideoLes.metGenoemd(stops, "dit is hem, voor de zekerheid dit zijn de cords -1200, 180, -3400 en 2 uur");
        ok(gen.size() == 3 && gen.get(2).nr() == 3 && gen.get(2).x() == -1199.5 && gen.get(2).z() == -3399.5 && VideoLes.metGenoemd(stops, "wacht 2 uur, 12 minuten").size() == 2 && VideoLes.metGenoemd(gen, "-1200 180 -3400").size() == 3, "genoemde coördinaten: " + gen);
        ok(VideoLes.twijfel(v, stops) == null && VideoLes.twijfel(v, List.of()) != null && VideoLes.twijfel(new VideoLes.Opname("", "", "", 1, List.of(), v.beelden()), stops).contains("Klopt dat") , "navragen bij twijfel over de plek");
        String les = "{\"naam\":\"Slime Farm!\",\"soort\":\"farm\",\"samenvatting\":\"Sta hier afk\",\"wanneer\":\"je slime_ball nodig hebt.\",\"levert\":[\"minecraft:quartz\",\"zomaar\"],\"plek\":2,\"doen\":\"staan\",\"kijkt\":\"omlaag\","
            + "\"stappen\":[{\"actie\":\"ga_naar\",\"stop\":2},{\"actie\":\"klik\",\"blok\":\"oak_door\",\"stop\":1,\"stand\":\"dicht\"},{\"actie\":\"afk\",\"minuten\":9999},{\"actie\":\"pak\",\"item\":\"quartz\",\"aantal\":64,\"stop\":1},{\"actie\":\"vlieg_weg\"}],\"regels\":[\"deuren dicht.\"],\"vragen\":[]}";
        var l = VideoLes.maak(les, "", "info", "gezien", stops, "minecraft:overworld", ctx(false)::item, 5);
        ok(l.naam().equals("slime farm") && l.levert().equals(List.of("quartz")) && l.hier().nr() == 2 && l.regels().equals(List.of("deuren dicht")), "les gelezen: " + l);
        var mem = new Memory(); mem.les(l, VideoLes.weg(v.spoor()), 5); mem = Memory.fromJson(mem.toJson());
        ok(mem.les("slime farms") != null && mem.place("slime farm").x() == 60 && mem.place("slime farm").z() == -11 && mem.spot("slime farm").yaw() == 180 && mem.spot("slime farm").pitch() == 45 && mem.spotFor("item:minecraft:quartz", "minecraft:overworld").equals("slime farm") && mem.trails().size() == 1, "les is meteen plek, stand en weg");
        var m2 = mem; var base = ctx(false);
        var c = new Plan.Context() {
            public Plan.Pos place(String n) { var q = m2.place(n); return q == null ? null : new Plan.Pos(q.x(), q.y(), q.z()); } public Plan.Pos[] area(String s) { return base.area(s); } public boolean block(String id) { return base.block(id); }
            public boolean item(String id) { return base.item(id); } public int minY() { return -64; } public int maxY() { return 320; } public String skill(String n) { return m2.skill(Agent.skillName(n)).stappen(); }
        };
        var p = Plan.parse("{\"stappen\":[{\"actie\":\"vaardigheid\",\"naam\":\"slime farm\"}]}", c);
        ok(p.steps().size() == 4 && p.steps().get(1) instanceof Plan.Bij b && b.wat().equals("oak_door") && b.stand().equals("dicht") && b.pos().x() == 0 && p.steps().get(2) instanceof Plan.GebruikFarm g && g.minuten() == 720 && p.steps().get(3) instanceof Plan.Bij k && k.doe().equals("pak"), "les uitvoeren: " + p.steps());
        ok(mem.summary("minecraft:overworld", 0, 64, 0).contains("slime farm (farm): Sta hier afk."), "les staat in de situatie");
        ok(mem.lesWeg("slime farm") && mem.place("slime farm") == null && mem.trails().isEmpty() && mem.skill("slime farm") == null && mem.spot("slime farm") == null, "les vergeten ruimt alles op");
        var zonder = VideoLes.maak(les, "naam van mij", "", "", List.of(), "minecraft:overworld", base::item, 5);
        ok(zonder.naam().equals("naam van mij") && !zonder.uitvoerbaar() && zonder.vragen().size() == 1, "zonder plek geen stappen, wel een vraag");
        ok(Dichtbij.score(-3, 0, 0, "west") < Dichtbij.score(3, 0, 0, "west") && Dichtbij.past("minecraft:spruce_door", "oak_door", false) && !Dichtbij.past("minecraft:oak_trapdoor", "oak_door", false) && !Dichtbij.past("minecraft:spruce_door", "oak_door", true), "blok dichtbij kiezen");
    }

    static void adopt() throws Exception {
        var d = java.nio.file.Files.createTempDirectory("geheugen");
        java.nio.file.Files.writeString(d.resolve("server-oud.json"), "{}");
        java.nio.file.Files.writeString(d.resolve("server-oud-routes.json.gz"), "x");
        AiSpeler.adoptMemory(d, "server-nieuw", "server-andersaccount", "voorbeeld.net:1");
        ok(java.nio.file.Files.exists(d.resolve("server-nieuw.json")), "geheugen van het enige servergeheugen overgenomen");
        ok(java.nio.file.Files.exists(d.resolve("server-nieuw-routes.json.gz")), "routes ook overgenomen");
        ok(java.nio.file.Files.exists(d.resolve("server-oud.json")), "oud geheugen blijft staan");
        AiSpeler.adoptMemory(d, "server-ander", "server-x", "ander.net:2");
        ok(!java.nio.file.Files.exists(d.resolve("server-ander.json")), "ander serveradres neemt niets over");
    }

    static void labels() {
        var l = new Labeler();
        var walk = new Labeler.Tick(false, false, false, false, .2);
        for (int i = 0; i < 30; i++) l.update(walk);
        ok(l.current() == Labeler.Act.LOPEN, "lopen");
        for (int i = 0; i < 30; i++) { if (i % 8 == 0) l.broke(true); l.update(walk); }
        ok(l.current() == Labeler.Act.HAKKEN, "hakken");
        var fly = new Labeler.Tick(true, false, false, false, 1.5);
        for (int i = 0; i < 9; i++) l.update(fly);
        ok(l.current() == Labeler.Act.HAKKEN, "label houdt even vast (geen losse stukjes)");
        for (int i = 0; i < 70; i++) l.update(fly);
        ok(l.current() == Labeler.Act.VLIEGEN, "vliegen");
        var hover = new Labeler.Tick(false, true, false, false, .02);
        for (int i = 0; i < 40; i++) { if (i % 6 == 0) l.broke(true); l.update(hover); }
        ok(l.current() == Labeler.Act.HAKKEN && l.flyingShare() == 1.0, "hakken tijdens vliegen blijft hakken, met vliegend erbij");
        var still = new Labeler.Tick(false, false, false, false, 0);
        for (int i = 0; i < 80; i++) { if (i % 10 == 0) l.broke(false); l.update(still); }
        ok(l.current() == Labeler.Act.GRAVEN, "graven");
        for (int i = 0; i < 80; i++) { if (i % 10 == 0) l.placed(); l.update(still); }
        ok(l.current() == Labeler.Act.BOUWEN, "bouwen");
        var box = new Labeler.Tick(false, false, true, false, 0);
        for (int i = 0; i < 80; i++) l.update(box);
        ok(l.current() == Labeler.Act.SORTEREN, "sorteren");
        for (int i = 0; i < 80; i++) l.update(still);
        ok(l.current() == Labeler.Act.STIL, "stil");
        ok(ClientMods.flying(Set.of("Flight")) && ClientMods.flying(Set.of("elytra-fly")) && !ClientMods.flying(Set.of("auto-eat")), "vliegmodule herkennen");
        ok(ClientMods.clientCommand(".toggle flight") && ClientMods.clientCommand("#goto 0 0") && !ClientMods.clientCommand("hoi") && !ClientMods.clientCommand("/msg"), "client-commando");
        ok(Labeler.isLog("minecraft:oak_log") && Labeler.isLog("minecraft:crimson_stem") && !Labeler.isLog("minecraft:oak_planks"), "stammen herkennen");
    }

    static void cube() {
        int r = 2, side = 5;
        String[] ids = new String[side * side * side];
        for (int i = 0; i < ids.length; i++) ids[i] = i % 7 == 0 ? "minecraft:stone" : i % 3 == 0 ? "minecraft:dirt" : "minecraft:air";
        var c = Cube.encode(ids);
        ok(c.palette().size() == 3, "palet");
        ok(Arrays.equals(c.decode(), ids), "kubus terug te lezen");
        ok(Cube.index(-r, -r, -r, r) == 0 && Cube.index(r, r, r, r) == ids.length - 1 && Cube.index(1, -r, -r, r) == 3, "indexvolgorde x, z, y");
        String[] many = new String[400];
        for (int i = 0; i < many.length; i++) many[i] = "b" + i;
        var m = Cube.encode(many);
        ok(m.palette().size() == 255 && m.decode()[399].equals("overig") && m.decode()[254].equals("b254"), "groot palet wordt overig");
        ok(Base64.getDecoder().decode(c.base64()).length == ids.length, "base64");
    }

    static Plan.Context ctx(boolean marked) {
        return new Plan.Context() {
            public Plan.Pos place(String n) { return n.equals("basis") ? new Plan.Pos(10, 64, -20) : null; }
            public Plan.Pos[] area(String source) {
                if (!marked) throw new IllegalArgumentException("Geen " + source + ".");
                return source.equals("minihud") ? new Plan.Pos[]{new Plan.Pos(10, 60, 10), new Plan.Pos(12, 61, 12)} : new Plan.Pos[]{new Plan.Pos(0, 60, 0), new Plan.Pos(4, 62, 4)};
            }
            public boolean block(String id) { return Set.of("stone", "cobblestone", "oak_log", "dirt").contains(id); }
            public boolean item(String id) { return Set.of("oak_log", "quartz", "cobblestone", "diamond_pickaxe", "bread").contains(id); }
            public int minY() { return -64; }
            public int maxY() { return 320; }
        };
    }

    static void plans() {
        var c = ctx(false);
        var p = Plan.parse("Natuurlijk! Hier is het plan:\n```json\n{\"uitleg\":\"naar de basis en hakken\",\"stappen\":[{\"actie\":\"ga_naar\",\"plek\":\"Basis\"},{\"actie\":\"hak_bomen\",\"aantal\":192}]}\n```", c);
        ok(p.steps().size() == 2 && p.steps().get(0) instanceof Plan.GaNaar g && g.doel().equals(new Plan.Pos(10, 64, -20)), "plek opzoeken");
        ok(p.steps().get(1) instanceof Plan.Hak h && h.aantal() == 192 && h.straal() == 24, "hakken met standaardstraal");
        ok(!p.risico(), "hakken en lopen vragen geen bevestiging");
        var lj = Plan.quickList("verzamel 4 warped_stem, 8 moss, 16 clay en 2 powder_snow_bucket in kist test vers");
        ok(lj != null && lj.items().size() == 4 && lj.items().get("clay_ball") == 16 && lj.items().get("moss_block") == 8 && lj.kist().equals("test") && lj.vers(), "lijst-opdracht met kist en vers");
        ok(Plan.quickList("verzamel 20 clay_ball") == null, "één item is geen lijst");
        ok(!Quarry.playerBlock("minecraft:redstone_ore") && !Quarry.playerBlock("minecraft:deepslate_redstone_ore") && !Quarry.playerBlock("minecraft:rail") && !Quarry.playerBlock("minecraft:smooth_basalt") && Quarry.playerBlock("minecraft:chest") && Quarry.playerBlock("minecraft:white_wool"), "mijn: ores en mineshafts zijn niet gebouwd");
        { String w = "minecraft:white_shulker_box", pl = "minecraft:shulker_box"; var oud = Map.of("shulker:leeg", 24, w, 27); var nieuw = Map.of("shulker:leeg", 18, pl + "@leeg", 10, w + "@leeg", 8, w, 21, pl, 17);
            ok(Gather.sureEmpty(oud, w) == 24 && Gather.sureEmpty(Map.of("shulker:leeg", 18, w, 21, pl, 17, "minecraft:gray_shulker_box", 1), w) == 0 && Gather.sureEmpty(nieuw, w) == 8 && Gather.sureEmpty(nieuw, pl) == 10 && Gather.sureEmpty(Map.of(w, 3), w) == 0, "lege shulkers per kleur: alleen wat zeker is");
            ok(Gather.spareEmpty(oud, Map.of(w, 0)) == 0 && Gather.spareEmpty(oud, Map.of(w, 5)) == 5 && Gather.spareEmpty(oud, Map.of(w, 90)) == 24 && Gather.spareEmpty(nieuw, Map.of(w, 0)) == 10 && Gather.spareEmpty(nieuw, Map.of()) == 18, "lege shulkers in de doelkist: vullen wat de lijst zelf niet nodig heeft"); }
        ok(!Brain.inside("gray_shulker_box|dispenser=1").contains("shulker_box") && Brain.inside("white|wither_rose=3").contains("wither_rose"), "leegmaken: alleen de inhoud telt, niet de kleur van de shulker");
        ok(Brain.botTest("test9") && Brain.botTest("t12") && Brain.botTest("ai test") && !Brain.botTest("materials") && !Brain.botTest("slime farm") && !Brain.botTest("pumpkin 2x2"), "leegmaken: alleen eigen testkisten");
        var fm = Plan.quickFarm("farm 200000 cobbled_deepslate in kist deepslate");
        ok(fm != null && fm.total() == 200000 && fm.item().equals("cobbled_deepslate") && fm.kist().equals("deepslate"), "farm-opdracht");
        var fm2 = Plan.quickFarm("farm cobbled deepslate");
        var mv = Plan.quickMove("haal 274 cobbled_deepslate uit kist op -1766 64 -2989 en leg in kist deepslate");
        ok(mv != null && mv.aantal() == 274 && mv.item().equals("cobbled_deepslate") && mv.van().x() == -1766 && mv.van().z() == -2989 && mv.kist().equals("deepslate"), "verplaats: vast aantal uit een bepaalde kist");
        ok(fm2 != null && fm2.total() == 200000 && fm2.item().equals("cobbled_deepslate"), "farm zonder aantal");
        var los = Plan.quickList("verzamel 6 white_bed, 8 torch in kist test17 vers los");
        ok(los != null && los.los() && los.vers() && los.kist().equals("test17") && los.items().size() == 2 && !lj.los(), "lijst los in de kist");
        var qz = Plan.parse("{\"stappen\":[{\"actie\":\"mine_erts\",\"item\":\"quartz\",\"aantal\":900}]}", c);
        ok(qz.steps().get(0) instanceof Plan.Maak m && m.item().equals("quartz") && m.aantal() == 900, "mine_erts quartz wordt verzamelen, geen diamond");
        var dig = Plan.parse("{\"stappen\":[{\"actie\":\"graaf_gebied\",\"van\":[0,60,0],\"tot\":[9,55,9],\"blok\":\"minecraft:stone\"}]}", c);
        ok(dig.risico() && dig.steps().get(0) instanceof Plan.Graaf g && g.blok().equals("stone") && g.volume() == 600, "graven vraagt bevestiging");
        var terrain = Plan.parse("{\"stappen\":[{\"actie\":\"graaf_gebied\",\"van\":[0,60,0],\"tot\":[1,60,1],\"blok\":\"terrain\"}]}", c);
        ok(((Plan.Graaf) terrain.steps().get(0)).blok().equals("alles"), "terrein is alles");
        var marked = Plan.parse("{\"stappen\":[{\"actie\":\"graaf_gebied\",\"selectie\":\"markering\"}]}", ctx(true));
        ok(((Plan.Graaf) marked.steps().get(0)).tot().equals(new Plan.Pos(4, 62, 4)), "markering gebruiken");
        rejects("{\"stappen\":[{\"actie\":\"graaf_gebied\",\"selectie\":\"markering\"}]}", c, "zonder markering");
        var q = Plan.parse("{\"vraag\":\"Welke basis bedoel je?\"}", c);
        ok(q.vraag() != null && q.steps().isEmpty(), "vraag terug");
        var chest = Plan.parse("{\"stappen\":[{\"actie\":\"haal_uit_kist\",\"item\":\"bread\",\"aantal\":16},{\"actie\":\"leg_in_kist\",\"item\":\"alles\",\"plek\":\"basis\"},{\"actie\":\"eet\"},{\"actie\":\"onthoud_plek\",\"naam\":\"Mijn Mijn\"},{\"actie\":\"wacht\",\"seconden\":5},{\"actie\":\"vraag_gebruiker\",\"vraag\":\"Klaar?\"}]}", c);
        ok(chest.steps().size() == 6 && chest.steps().get(1) instanceof Plan.Leg l && l.item() == null && "basis".equals(l.plek()), "kist en overige stappen");
        ok(chest.steps().get(3) instanceof Plan.Onthoud o && o.naam().equals("mijn mijn"), "namen in kleine letters");
        rejects("{\"stappen\":[{\"actie\":\"ga_naar\",\"plek\":\"nergens\"}]}", c, "onbekende plek");
        rejects("{\"stappen\":[{\"actie\":\"graaf_gebied\",\"van\":[0,60,0],\"tot\":[1100,60,0]}]}", c, "te groot gebied");
        rejects("{\"stappen\":[{\"actie\":\"graaf_gebied\",\"van\":[0,60,0],\"tot\":[1,60,1],\"blok\":\"lava_fake\"}]}", c, "onbekend blok");
        rejects("{\"stappen\":[{\"actie\":\"ga_naar\",\"doel\":[0,999,0]}]}", c, "hoogte buiten de wereld");
        rejects("{\"stappen\":[{\"actie\":\"ga_naar\",\"doel\":[0.5,60,0]}]}", c, "geen geheel getal");
        rejects("{\"stappen\":[{\"actie\":\"rm_rf\"}]}", c, "onbekende actie");
        rejects("{\"stappen\":[{\"actie\":\"bouw_schematic\"}]}", c, "schematic komt later");
        rejects("{\"stappen\":[]}", c, "leeg plan");
        rejects("geen json", c, "geen JSON");
        rejects("{\"stappen\":[{\"actie\":\"wacht\",\"seconden\":1}" + ",{\"actie\":\"wacht\",\"seconden\":1}".repeat(8) + "]}", c, "te veel stappen");
        rejects("{\"stappen\":[{\"actie\":\"haal_uit_kist\",\"item\":\"nep_item\",\"aantal\":1}]}", c, "onbekend item");
        rejects("{\"stappen\":[{\"actie\":\"onthoud_plek\",\"naam\":\"<script>\"}]}", c, "rare naam");
        var tricky = Plan.extract("tekst {\"uitleg\":\"een } in tekst\",\"stappen\":[]} meer {");
        ok(tricky.get("uitleg").getAsString().equals("een } in tekst"), "accolade in tekst");
    }

    static void memory() {
        ok(Routes.thin(List.of(new int[] { 0, 64, 0 }, new int[] { 1, 64, 0 }, new int[] { 2, 65, 0 }, new int[] { 9, 65, 0 })).size() >= 2, "spoor met alleen x y z (nether terug) geeft geen fout");
        var fm = new Memory();
        fm.remember("niet aanraken wither", "minecraft:the_nether", 0, 70, 0, 1);
        fm.chest("minecraft:the_nether", 10, 70, 10, "minecraft:chest", Map.of("minecraft:coal", 5), 1);
        fm.chest("minecraft:the_nether", 100, 70, 10, "minecraft:chest", Map.of("minecraft:coal", 5), 1);
        ok(!fm.mayTake(fm.chestAt("minecraft:the_nether", 10, 70, 10)) && fm.mayTake(fm.chestAt("minecraft:the_nether", 100, 70, 10)), "plek \"niet aanraken\": kisten in de buurt blijven dicht");
        var m = new Memory();
        m.remember("basis", "minecraft:overworld", 100, 64, 100, 1);
        m.chest("minecraft:overworld", 101, 64, 100, "minecraft:chest", Map.of("minecraft:oak_log", 64, "minecraft:bread", 5), 2);
        m.chest("minecraft:overworld", 140, 64, 100, "minecraft:chest", Map.of("minecraft:oak_log", 200), 3);
        m.chunk(new Memory.Chunk("minecraft:overworld", 6, 6, "grass_block", 3, 0, 4, Map.of("coal_ore", 12), 70, 4));
        m.portal(new Memory.Portal("minecraft:overworld", 1, 64, 1, "minecraft:the_nether", 0, 64, 0, 5));
        var copy = Memory.fromJson(m.toJson());
        ok(copy.place("basis").x() == 100 && copy.chests().size() == 2 && copy.chunkCount() == 1 && copy.portals().size() == 1, "geheugen blijft na herstart");
        ok(copy.find("minecraft:oak_log").get(0).x() == 140, "meeste stammen eerst");
        ok("basis".equals(copy.nearestPlace("minecraft:overworld", 110, 90, 48)) && copy.nearestPlace("minecraft:the_nether", 100, 100, 48) == null, "plek in de buurt per dimensie");
        ok(copy.summary("minecraft:overworld", 100, 64, 100).contains("basis: 100 64 100") && copy.summary("minecraft:overworld", 100, 64, 100).contains("64x oak_log"), "samenvatting");
        m.chest("minecraft:overworld", 101, 64, 100, "minecraft:chest", Map.of(), 6);
        ok(m.find("minecraft:bread").isEmpty(), "kist bijgewerkt");
        boolean suggest = false;
        for (int i = 0; i < Memory.FREQUENT; i++) suggest |= m.visit("minecraft:overworld", 500, 500);
        ok(suggest, "vaak bezochte plek");
        m.suggested("minecraft:overworld", 500, 500);
        ok(!m.visit("minecraft:overworld", 500, 500), "maar één keer voorstellen");
        boolean nearBase = false;
        for (int i = 0; i < Memory.FREQUENT + 5; i++) nearBase |= m.visit("minecraft:overworld", 100, 100);
        ok(!nearBase, "geen voorstel bij een bekende plek");
        ok(Memory.fromJson("{kapot").places().isEmpty(), "kapot bestand geeft leeg geheugen");
        {
            var pm = new Memory();
            var recs = pm.observeShulkers("kist", "minecraft:overworld", 10, 64, 10, List.of(Memory.shulkerPrint("red_shulker_box", Map.of("minecraft:comparator", 3)), Memory.shulkerPrint("blue_shulker_box", Map.of("minecraft:comparator", 5))));
            pm.chest("minecraft:overworld", 10, 64, 10, "minecraft:chest", Map.of("minecraft:comparator@shulker", 8), 1);
            var ch = pm.chestAt("minecraft:overworld", 10, 64, 10);
            ok(pm.shulkerStock(ch, "minecraft:comparator") == 8, "shulkervoorraad zonder pakketten");
            pm.packet(recs.get(0).id(), true);
            ok(Plan.quickSmelt("smelt 32 zand en doe het glas in de kist met tag ai test") != null, "smelt zand (Nederlands)");
            var tagged = Plan.materials("haal en craft al deze items van de schematic met de naam tilable auto crafter stop alles in shulkerboxes en doe ze in de kist met tag ai test");
            ok("ai test".equals(tagged.kist()) && tagged.shulkerLabel().isEmpty() && tagged.shulkers(), "label van twee woorden: " + tagged);
            var quoted = Plan.storeChest("craft de schematic pumpkin in shulkers en leg de shulkers daarna in de kist met label \"ai test\"");
            ok("ai test".equals(quoted[0]), "label tussen aanhalingstekens: " + quoted[0]);
            ok("sh1 tot sh5".equals(Plan.storeChest("doe het in shulkers en dan in de kist sh1 tot sh5")[0]), "reeks blijft een reeks");
            ok(pm.shulkerStock(ch, "minecraft:comparator") == 5, "pakket telt niet als voorraad");
            ok(Memory.fromJson(pm.toJson()).packet(recs.get(0).id()), "pakket blijft na herstart");
            pm.packetOf(recs.get(1).id(), "Hoglin farm");
            var again = Memory.fromJson(pm.toJson());
            ok(again.packetsFor("hoglin farm").size() == 1 && Memory.contents(again.packetsFor("hoglin farm").get(0).print()).getOrDefault("minecraft:comparator", 0) == 5, "pakket hoort bij een schematic (hervatten)");
            var placed = pm.observeShulkers("neergezet", "minecraft:overworld", 20, 64, 20, List.of(Memory.shulkerPrint("red_shulker_box", Map.of("minecraft:comparator", 3))));
            ok(!placed.getFirst().id().equals(recs.get(0).id()), "nieuwe shulker met dezelfde inhoud krijgt een eigen nummer");
        }
        try { for (int i = 0; i < Memory.MAX_PLACES + 1; i++) m.remember("p" + i, "d", 0, 0, 0, 0); ok(false, "maximum plekken"); }
        catch (IllegalArgumentException e) { ok(true, "maximum plekken"); }
    }

    /** Een kleine testwereld: een vloer op y=0 met een muur, een trap, een gat en lava. */
    static final class Grid implements Pathfinder.Grid {
        final Set<String> solid = new HashSet<>(), lava = new HashSet<>(), water = new HashSet<>();
        static String k(int x, int y, int z) { return x + "," + y + "," + z; }
        public boolean loaded(int x, int y, int z) { return Math.abs(x) < 40 && Math.abs(z) < 40 && y > -10 && y < 30; }
        public boolean passable(int x, int y, int z) { return !solid.contains(k(x, y, z)) && !lava.contains(k(x, y, z)); }
        public boolean solid(int x, int y, int z) { return solid.contains(k(x, y, z)); }
        public boolean danger(int x, int y, int z) { return lava.contains(k(x, y, z)); }
        public boolean water(int x, int y, int z) { return water.contains(k(x, y, z)); }
    }
    private static boolean nieuwKlopt() {
        java.util.function.Function<String, Blokken.Vondst> z = b -> Blokken.zoek("minecraft:overworld", List.of(b), 0, 0, -64, 320, 3000, q -> false);
        var p = z.apply("minecraft:pumpkin"); return Blokken.chunks("minecraft:overworld") == 3 && z.apply("minecraft:melon") != null && z.apply("minecraft:clay") != null && z.apply("minecraft:stone") == null && p != null && p.x() == 642;
    }
    static void muur() {
        // Blik: iets zet de yaw elke tik terug naar -90. Eén losse sprong (server) blijft staan, vanaf de derde tik wint de AI.
        {
            var b = new Blik.Wacht(); double yaw = -90; b.tik(yaw); int achter = 0;
            for (int i = 0; i < 30; i++) { long t = 1_000_000 + i * 50L; yaw = -90; double y = b.terug(yaw, t); if (!Double.isNaN(y)) yaw = y; double d = Skills.wrap(90 - yaw); if (Math.abs(d) > 90) achter++; yaw += Math.signum(d) * Math.min(38, Math.abs(d) * .4); b.tik(yaw); }
            ok(achter <= 8 && Math.abs(Skills.wrap(yaw - 90)) < 3, "Blik: draait om terwijl iets de yaw terugzet (" + achter + " tikken achterstevoren, eind " + yaw + ")");
            var c = new Blik.Wacht(); c.tik(0); boolean los = Double.isNaN(c.terug(120, 1000)) && Double.isNaN(c.terug(120, 1000)); c.tik(120);
            ok(los && Double.isNaN(c.terug(120, 1050)), "Blik: één verplaatsing door de server blijft staan");
            var e = new Blik.Wacht(); ok(Double.isNaN(e.terug(50, 1)), "Blik: zonder AI niets doen");
        }
        // Springen tegen een muur, het doel 2 blokken verder: binnen 5 seconden vast.
        java.util.function.IntFunction<Integer> spring = soort -> {
            var w = new Muur.Wacht();
            for (int i = 0; i < 400; i++) {
                long now = 1_000_000 + i * 50L; double y = 1 + 1.2 * Math.abs(Math.sin(i / 4.0));
                double x = soort == 1 ? i * .2 : soort == 5 ? 4 * Math.sin(i / 12.0) : 0; boolean toets = soort != 2 && soort != 4, bots = soort == 0 || soort == 3;
                var r = soort == 3 || soort == 4 ? null : new Muur.Reis(soort == 0 ? 2.2 : 200, 1, 0, now);
                if (!w.kijk(now, x, soort == 0 ? y : 1, 0, 5, toets, bots && i % 2 == 0, soort == 6 && i % 10 == 0, r).isEmpty()) return i * 50;
            }
            return -1;
        };
        ok(spring.apply(0) > 0 && spring.apply(0) <= 3500, "springen tegen een muur: vast na " + spring.apply(0) + " ms");
        ok(spring.apply(1) == -1, "gewoon doorlopen is niet vast");
        ok(spring.apply(2) > 0 && spring.apply(2) <= 3500, "onderweg stil zonder toetsen: vast na " + spring.apply(2) + " ms");
        ok(spring.apply(3) > 0 && spring.apply(3) <= 5000, "duwen tegen een muur bij ander werk: vast na " + spring.apply(3) + " ms");
        ok(spring.apply(4) == -1, "stil staan zonder reis of toetsen is niet vast");
        ok(spring.apply(5) > 0 && spring.apply(5) <= 6000, "heen en weer: vast na " + spring.apply(5) + " ms");
        ok(spring.apply(6) == -1, "blokken breken is niet vast");
        {   // Eerst 5 s stil bij een villager, dan op reis: pas na 3 s onderweg telt het.
            var w = new Muur.Wacht(); int na = -1;
            for (int i = 0; i < 300 && na < 0; i++) { long t = 1_000_000 + i * 50L; if (!w.kijk(t, 0, 1, 0, 5, false, false, false, i < 100 ? null : new Muur.Reis(20, 1, 0, t)).isEmpty()) na = i * 50 - 5000; }
            ok(na >= 3000 && na <= 3500, "stilstaan vóór de reis telt niet mee: vast na " + na + " ms onderweg");
        }
        // Vastgelopen op de kortste weg: de volgende route gaat om die plek heen.
        Muur.vergeet(); int b0 = Muur.beurt(); int[] a = { 0, 5, 0 }, b = { 12, 5, 0 };
        for (int sx = -2; sx <= 2; sx++) for (int sz = -2; sz <= 2; sz++) for (int sy = -1; sy <= 2; sy++) WorldMap.map("test:vast").put(WorldMap.key(sx, sy, sz), WorldMap.Section.AIR);
        long now = System.currentTimeMillis();
        ok(Muur.vast("test:vast", 3.5, 5, .5, new double[] { 1, 0, 0 }, now) == 1 && Muur.vast("test:vast", 3.5, 5, .5, new double[] { 1, 0, 0 }, now + 5000) == 2 && Muur.beurt() == b0 + 2 && Muur.lastig(), "tweede keer op dezelfde plek herkend");
        ok(Muur.kruist("test:vast", new double[] { 0, 5, 0 }, new double[] { 12, 5, 0 }) && !Muur.kruist("test:anders", new double[] { 0, 5, 0 }, new double[] { 12, 5, 0 }), "de rechte lijn gaat langs de plek waar ik vastliep");
        var r = WorldMap.plan("test:vast", a, b, 50_000, -10, 40); boolean om = r != null; var prev = a;
        if (r != null) for (var q : r) { om &= !Muur.kruist("test:vast", new double[] { prev[0], prev[1], prev[2] }, new double[] { q[0], q[1], q[2] }); prev = q; }
        ok(om, "nieuwe route om de plek waar ik vastliep: " + (r == null ? null : r.stream().map(java.util.Arrays::toString).toList()));
        Muur.vergeet(); ok(!Muur.kruist("test:vast", new double[] { 0, 5, 0 }, new double[] { 12, 5, 0 }), "vergeten bij een andere wereld");
        // Welke blokken liggen waar, ook na opslaan en opnieuw laden.
        try {
            var d = java.nio.file.Files.createTempDirectory("blokken"); Blokken.use(d, "srv");
            Blokken.put("minecraft:overworld", -3, 2, Map.of("minecraft:pumpkin", new int[] { 4, 70 << 8 | 5 << 4 | 7 }, "minecraft:stone", new int[] { 900, 60 << 8 }));
            Blokken.put("minecraft:overworld", 40, 0, Map.of("minecraft:pumpkin", new int[] { 1, -20 << 8 | 1 << 4 | 2 }));
            Blokken.save(); Blokken.use(null, ""); boolean leeg = Blokken.chunks("minecraft:overworld") == 0; Blokken.use(d, "srv");
            var v = Blokken.zoek("minecraft:overworld", List.of("minecraft:pumpkin"), 0, 0, -64, 320, 3000, q -> false);
            var diep = Blokken.zoek("minecraft:overworld", List.of("minecraft:pumpkin"), 0, 0, -64, 0, 3000, q -> false);
            ok(leeg && v != null && v.aantal() == 4 && v.x() == -41 && v.y() == 70 && v.z() == 37 && diep != null && diep.y() == -20 && diep.x() == 642 && diep.z() == 1
                && Blokken.zoek("minecraft:overworld", List.of("minecraft:clay"), 0, 0, -64, 320, 3000, q -> false) == null, "blokken per chunk onthouden, bewaard en teruggevonden: " + v + " " + diep);
            // Bij afsluiten alleen het nieuwe, in een klein bestand; daarna weer samen in één bestand.
            var alles = d.resolve("srv-blokken-minecraft_overworld.bin.gz"); var bij = d.resolve("srv-blokkenbij-minecraft_overworld.bin.gz");
            long groot = java.nio.file.Files.getLastModifiedTime(alles).toMillis();
            Blokken.put("minecraft:overworld", -3, 2, Map.of("minecraft:melon", new int[] { 2, 71 << 8 })); Blokken.put("minecraft:overworld", 7, 7, Map.of("minecraft:clay", new int[] { 5, 40 << 8 }));
            Blokken.snel(); boolean los = java.nio.file.Files.exists(bij) && java.nio.file.Files.getLastModifiedTime(alles).toMillis() == groot;
            Blokken.use(null, ""); Blokken.use(d, "srv"); boolean samen = nieuwKlopt();
            Blokken.save(); boolean weg = !java.nio.file.Files.exists(bij); Blokken.use(null, ""); Blokken.use(d, "srv");
            ok(los && samen && weg && nieuwKlopt(), "kaart bij afsluiten: alleen het nieuwe, en niets kwijt: " + los + samen + weg);
            Blokken.use(null, "");
        } catch (java.io.IOException e) { ok(false, "blokken bewaren: " + e); }
    }
    static void paths() {
        var g = new Grid();
        for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) g.solid.add(Grid.k(x, 0, z));
        // Muur over z = 5 met een opening bij x = 8.
        for (int x = -20; x <= 20; x++) if (x != 8) { g.solid.add(Grid.k(x, 1, 5)); g.solid.add(Grid.k(x, 2, 5)); }
        var start = new Pathfinder.Node(0, 1, 0); var goal = new Pathfinder.Node(0, 1, 10);
        var r = Pathfinder.find(g, start, n -> n.equals(goal), goal, 20000);
        ok(r.complete() && r.path().getLast().equals(goal), "pad om de muur");
        ok(r.path().stream().anyMatch(n -> n.x() == 8 && n.z() == 5), "door de opening");
        // Midden in een sprong: het pad begint op de grond, niet in de lucht (28-12: vier minuten tegen een muur gesprongen).
        ok(Pathfinder.grond(g, new Pathfinder.Node(0, 2, 0)).y() == 1 && Pathfinder.grond(g, new Pathfinder.Node(0, 1, 0)).y() == 1 && Pathfinder.grond(g, new Pathfinder.Node(0, 9, 0)).y() == 9, "voeten op de grond onder een sprong");
        muur();
        // Lava naast de kortste weg: hij loopt er met een blok ertussen omheen.
        var gl = new Grid();
        for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) gl.solid.add(Grid.k(x, 0, z));
        for (int z = 3; z <= 7; z++) gl.lava.add(Grid.k(1, 1, z));
        var rl = Pathfinder.find(gl, start, n -> n.equals(goal), goal, 20000);
        ok(rl.complete() && rl.path().stream().noneMatch(n -> Pathfinder.besideDanger(gl, n.x(), n.y(), n.z())), "lopen met afstand tot lava");
        // Trap: één blok omhoog is te doen, twee niet.
        var g2 = new Grid();
        for (int x = -5; x <= 5; x++) { g2.solid.add(Grid.k(x, 0, 0)); }
        for (int x = 3; x <= 5; x++) g2.solid.add(Grid.k(x, 1, 0));
        var up = Pathfinder.find(g2, new Pathfinder.Node(0, 1, 0), n -> n.x() == 5, new Pathfinder.Node(5, 2, 0), 5000);
        ok(up.complete() && up.path().getLast().y() == 2, "een blok opstappen");
        var g3 = new Grid();
        for (int x = -5; x <= 5; x++) g3.solid.add(Grid.k(x, 0, 0));
        for (int x = 3; x <= 5; x++) { g3.solid.add(Grid.k(x, 1, 0)); g3.solid.add(Grid.k(x, 2, 0)); }
        var high = Pathfinder.find(g3, new Pathfinder.Node(0, 1, 0), n -> n.x() == 5, new Pathfinder.Node(5, 3, 0), 5000);
        ok(!high.complete(), "twee blokken hoog gaat niet");
        // Water op de route: liever een stukje om over het droge; is er geen andere weg, dan wel erdoor.
        var gw = new Grid();
        for (int x = -6; x <= 6; x++) for (int z = -4; z <= 4; z++) gw.solid.add(Grid.k(x, z == 4 || Math.abs(x) > 1 ? 0 : -1, z));
        for (int x = -1; x <= 1; x++) for (int z = -4; z <= 3; z++) gw.water.add(Grid.k(x, 0, z));
        var dry = Pathfinder.find(gw, new Pathfinder.Node(-4, 1, 0), n -> n.x() == 4 && n.z() == 0, new Pathfinder.Node(4, 1, 0), 5000);
        ok(dry.complete() && dry.path().stream().noneMatch(n -> gw.water(n.x(), n.y(), n.z())), "om water heen als dat kan");
        for (int x = -1; x <= 1; x++) { gw.solid.remove(Grid.k(x, 0, 4)); gw.solid.add(Grid.k(x, -1, 4)); gw.water.add(Grid.k(x, 0, 4)); }
        ok(Pathfinder.find(gw, new Pathfinder.Node(-4, 1, 0), n -> n.x() == 4 && n.z() == 0, new Pathfinder.Node(4, 1, 0), 5000).complete(), "door water als het moet");
        // Lava op de route: eromheen.
        var g4 = new Grid();
        for (int x = -6; x <= 6; x++) for (int z = -2; z <= 2; z++) g4.solid.add(Grid.k(x, 0, z));
        for (int z = -2; z <= 1; z++) { g4.solid.remove(Grid.k(0, 0, z)); g4.lava.add(Grid.k(0, 0, z)); }
        var lava = Pathfinder.find(g4, new Pathfinder.Node(-4, 1, 0), n -> n.x() == 4 && n.z() == 0, new Pathfinder.Node(4, 1, 0), 5000);
        ok(lava.complete() && lava.path().stream().noneMatch(n -> n.x() == 0 && n.z() != 2) && lava.path().stream().noneMatch(n -> Math.abs(n.x()) <= 1 && n.y() < 1), "om lava heen");
        // Diepe val: niet meer dan drie blokken naar beneden.
        var g5 = new Grid();
        g5.solid.add(Grid.k(0, 10, 0)); g5.solid.add(Grid.k(1, 5, 0)); g5.solid.add(Grid.k(1, 8, 0));
        var fall = Pathfinder.find(g5, new Pathfinder.Node(0, 11, 0), n -> n.y() == 6, new Pathfinder.Node(1, 6, 0), 5000);
        ok(!fall.complete(), "geen diepe val");
        var drop = Pathfinder.find(g5, new Pathfinder.Node(0, 11, 0), n -> n.y() == 9, new Pathfinder.Node(1, 9, 0), 5000);
        ok(drop.complete(), "kleine stap omlaag mag");
        // Onbereikbaar: beste stuk pad richting doel.
        var part = Pathfinder.find(g, start, n -> false, new Pathfinder.Node(0, 1, 100), 20000);
        ok(!part.complete() && !part.path().isEmpty() && part.path().getLast().z() > 10, "deelpad richting doel");
        // Diagonaal niet langs een hoek snijden.
        var g6 = new Grid();
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) g6.solid.add(Grid.k(x, 0, z));
        g6.solid.add(Grid.k(1, 1, 0)); g6.solid.add(Grid.k(1, 2, 0));
        var diag = Pathfinder.find(g6, new Pathfinder.Node(0, 1, 0), n -> n.x() == 1 && n.z() == 1, new Pathfinder.Node(1, 1, 1), 5000);
        ok(diag.complete() && diag.path().size() == 2, "geen hoek afsnijden");
    }

    static void config() throws Exception {
        var c = new Config();
        ok(new Config().adres.equals("http://localhost:11434/v1"), "standaard Ollama op deze pc");
        ok("qwen4:35b-a3b".equals(Planner.pick(List.of("nomic-embed-text:latest", "llama3.2:3b", "qwen4:35b-a3b"))), "beste model kiezen");
        ok("llama3.2:3b".equals(Planner.pick(List.of("nomic-embed-text:latest", "llama3.2:3b"))), "geen embedding-model kiezen");
        ok(Planner.pick(List.of()) == null, "geen modellen");
        ok("Qwen3-Coder-30B-A3B-Instruct-Q5_K_M.gguf".equals(Planner.pick(List.of("Qwen3-Coder-30B-A3B-Instruct-Q5_K_M.gguf"))) && Planner.good(List.of("models/Qwen3-Coder-30B-A3B-Instruct-Q5_K_M.gguf")), "llama.cpp-modelnaam herkennen");
        try (var leeg = new java.net.ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1"))) {
            var llm = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 4);
            llm.createContext("/v1/models", ex -> { byte[] b = "{\"object\":\"list\",\"data\":[{\"id\":\"Qwen3-Coder-30B-A3B-Instruct-Q5_K_M.gguf\"}]}".getBytes(); ex.sendResponseHeaders(200, b.length); ex.getResponseBody().write(b); ex.close(); });
            llm.start();
            try {
                int port = llm.getAddress().getPort();
                String found = Planner.scan(List.of(java.net.InetAddress.getByName("127.0.0.2"), java.net.InetAddress.getByName("127.0.0.1")), leeg.getLocalPort(), port);
                ok(("http://127.0.0.1:" + port + "/v1").equals(found), "taalmodel-server in het netwerk vinden, andere poorten overslaan");
            } finally { llm.stop(0); }
        }
        c.adres = "ms-s1:11434/"; c.fix();
        ok(c.adres.equals("http://ms-s1:11434/v1"), "adres aanvullen");
        c.adres = "http://192.168.1.20:1234/v1"; c.fix();
        ok(c.adres.equals("http://192.168.1.20:1234/v1"), "adres laten staan");
        ok(c.recordings(Path.of("/standaard")).equals(Path.of("/standaard")), "standaard opnamemap");
        c.opnameMap = " D:/opnames "; c.fix();
        ok(c.recordings(Path.of("/standaard")).toString().endsWith("opnames") && !c.recordings(Path.of("/standaard")).toString().startsWith("/standaard"), "eigen opnamemap");
        c.opnameMap = "~/mc-opnames"; c.fix();
        ok(c.recordings(Path.of("/x")).startsWith(Path.of(System.getProperty("user.home"))), "thuismap");
        c.voorvoegsel = " "; c.wachttijdSeconden = 0; c.fix();
        ok(c.voorvoegsel.equals("@ai") && c.wachttijdSeconden == 120, "standaardwaarden");
    }

    /** Een nep-taalmodel met de OpenAI-API, zoals Ollama en LM Studio die aanbieden. */
    static void planner() throws Exception {
        var seen = new java.util.concurrent.atomic.AtomicReference<String>();
        var srv = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 4);
        srv.createContext("/v1/models", ex -> { byte[] b = "{\"data\":[{\"id\":\"qwen-test\"}]}".getBytes(); ex.sendResponseHeaders(200, b.length); ex.getResponseBody().write(b); ex.close(); });
        srv.createContext("/v1/chat/completions", ex -> {
            seen.set(new String(ex.getRequestBody().readAllBytes()));
            String content = "<think>eerst {nadenken}</think>Hier is het plan: {\"uitleg\":\"hout\",\"stappen\":[{\"actie\":\"hak_bomen\",\"aantal\":64}]}";
            var o = new com.google.gson.JsonObject(); var ch = new com.google.gson.JsonArray(); var c = new com.google.gson.JsonObject(); var m = new com.google.gson.JsonObject();
            m.addProperty("role", "assistant"); m.addProperty("content", content); c.add("message", m); ch.add(c); o.add("choices", ch);
            byte[] b = o.toString().getBytes(); ex.sendResponseHeaders(200, b.length); ex.getResponseBody().write(b); ex.close();
        });
        srv.createContext("/api/pull", ex -> {
            seen.set(new String(ex.getRequestBody().readAllBytes()));
            byte[] b = "{\"status\":\"pulling manifest\"}\n{\"status\":\"pulling\",\"total\":4294967296,\"completed\":2147483648}\n{\"status\":\"success\"}\n".getBytes();
            ex.sendResponseHeaders(200, b.length); ex.getResponseBody().write(b); ex.close();
        });
        srv.start();
        try {
            var cfg = new Config(); cfg.adres = "127.0.0.1:" + srv.getAddress().getPort(); cfg.fix();
            var answer = new Planner().ask(cfg, "Positie speler: 0 64 0", "hak een stack hout").get(10, java.util.concurrent.TimeUnit.SECONDS);
            var plan = Plan.parse(answer, ctx(false));
            ok(plan.steps().get(0) instanceof Plan.Hak h && h.aantal() == 64, "plan van het taalmodel");
            ok(seen.get().contains("\"model\":\"qwen-test\"") && seen.get().contains("hak een stack hout"), "eerste model gekozen en opdracht meegestuurd");
            var status = new java.util.concurrent.CopyOnWriteArrayList<String>();
            new Planner().install(cfg, Planner.RECOMMENDED, status::add).get(10, java.util.concurrent.TimeUnit.SECONDS);
            ok(seen.get().contains(Planner.RECOMMENDED) && status.contains("downloaden 50% van 4 GB") && status.contains("success"), "model installeren via Ollama");
        } finally { srv.stop(0); }
    }

    /** Schematic en video-les via de webinterface, en de pagina in het thuisnetwerk (alleen als dat aanstaat). */
    static void webBestanden(Bridge b, java.net.http.HttpClient http, String adres, String sleutel) throws Exception {
        var map = Files.createTempDirectory("aispeler-schematics"); b.schematics = () -> map;
        var paden = Collections.synchronizedList(new ArrayList<String>());
        var spel = Thread.ofVirtual().start(() -> { while (paden.size() < 4) { var r = b.poll(); if (r != null) { paden.add(r.path() + (r.body().has("bestand") ? " " + r.body().get("bestand").getAsString() : "")); r.result().complete(""); } else try { Thread.sleep(5); } catch (InterruptedException e) { return; } } });
        var uit = new java.io.ByteArrayOutputStream(); try (var z = new java.util.zip.GZIPOutputStream(uit)) { z.write(new byte[] { 10, 0, 0, 0 }); }
        interface Stuur { int naar(String pad, byte[] data, String type, String naam, String van) throws Exception; }
        Stuur s = (pad, data, type, naam, van) -> http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(van + pad)).header("Authorization", "Bearer " + sleutel).header("Origin", van).header("Content-Type", type).header("X-Bestandsnaam", naam)
            .POST(java.net.http.HttpRequest.BodyPublishers.ofByteArray(data)).build(), java.net.http.HttpResponse.BodyHandlers.ofString()).statusCode();
        ok(s.naar("/api/schematic", uit.toByteArray(), "application/octet-stream", "Mijn%20farm.litematic", adres) == 200 && Files.exists(map.resolve("Mijn farm.litematic")), "schematic komt in de map");
        ok(s.naar("/api/schematic", uit.toByteArray(), "application/octet-stream", "..%2F..%2Fweg.litematic", adres) == 400 || Files.list(map).count() == 2, "schematic blijft in de map");
        ok(s.naar("/api/schematic", "geen gzip".getBytes(), "application/octet-stream", "x.litematic", adres) == 400 && s.naar("/api/schematic", uit.toByteArray(), "application/octet-stream", "x.exe", adres) == 400, "geen andere bestanden");
        byte[] groot = ("{\"beelden\":[],\"vulling\":\"" + "a".repeat(3_000_000) + "\"}").getBytes();
        ok(s.naar("/api/video", groot, "application/json", "-", adres) == 200 && s.naar("/api/actie", groot, "application/json", "-", adres) == 413, "alleen een video-les mag groot zijn");
        ok(b.links().isEmpty(), "thuisnetwerk staat standaard uit");
        b.thuisnetwerk(true, sleutel);
        for (var l : b.links()) {
            String van = l.substring(0, l.indexOf("/#"));
            ok(s.naar("/api/actie", "{}".getBytes(), "application/json", "-", van) == 200, "webinterface op een andere pc thuis");
            ok(http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(van + "/toestand")).header("Authorization", "Bearer " + sleutel).build(), java.net.http.HttpResponse.BodyHandlers.ofString()).statusCode() == 403, "koppeling voor programma's blijft lokaal");
            break;
        }
        b.thuisnetwerk(false, ""); ok(b.links().isEmpty(), "thuisnetwerk weer uit");
        spel.interrupt(); spel.join();
    }
    static void bridge() throws Exception {
        Path dir = Files.createTempDirectory("aispeler-koppeling");
        var b = new Bridge(dir);
        try {
            var k = com.google.gson.JsonParser.parseString(Files.readString(dir.resolve("koppeling.json"))).getAsJsonObject();
            String adres = k.get("adres").getAsString(), sleutel = k.get("sleutel").getAsString();
            ok(adres.startsWith("http://127.0.0.1:879"), "alleen lokaal adres");
            var http = java.net.http.HttpClient.newBuilder().proxy(java.net.http.HttpClient.Builder.NO_PROXY).build();
            var zonder = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(adres + "/toestand")).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
            ok(zonder.statusCode() == 401, "sleutel verplicht");
            b.publish(Map.of("leven", 20));
            var met = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(adres + "/toestand")).header("Authorization", "Bearer " + sleutel).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
            ok(met.statusCode() == 200 && met.body().contains("\"leven\":20"), "toestand lezen");
            var browser = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(adres + "/toestand")).header("Authorization", "Bearer " + sleutel).header("Origin", "http://evil.example").build(), java.net.http.HttpResponse.BodyHandlers.ofString());
            ok(browser.statusCode() == 403, "geen verzoeken vanuit een browser");
            var spel = Thread.ofVirtual().start(() -> {
                for (int i = 0; i < 200; i++) {
                    var r = b.poll();
                    if (r != null) { r.result().complete(r.path().equals("/invoer") && r.body().has("muis") ? "" : "fout"); return; }
                    try { Thread.sleep(10); } catch (InterruptedException e) { return; }
                }
            });
            var post = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(adres + "/invoer")).header("Authorization", "Bearer " + sleutel)
                .header("Content-Type", "application/json").POST(java.net.http.HttpRequest.BodyPublishers.ofString("{\"muis\":[5,0]}")).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
            spel.join();
            ok(post.statusCode() == 200, "invoer komt aan op de spelthread");
            // Webinterface
            var pagina = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(adres + "/")).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
            ok(pagina.statusCode() == 200 && pagina.body().contains("<html") && pagina.headers().firstValue("Content-Security-Policy").isPresent(), "webpagina zonder sleutel, met CSP");
            var script = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(adres + "/app.js")).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
            ok(script.statusCode() == 200 && script.headers().firstValue("Content-Type").orElse("").startsWith("text/javascript"), "script van de webinterface");
            var vreemd = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(adres + "/")).header("Origin", "http://evil.example").build(), java.net.http.HttpResponse.BodyHandlers.ofString());
            ok(vreemd.statusCode() != 200 || !vreemd.body().contains("<html"), "pagina niet vanaf een andere website");
            var eigen = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(adres + "/api/toestand")).header("Authorization", "Bearer " + sleutel).header("Origin", adres).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
            ok(eigen.statusCode() == 200 && eigen.body().contains("\"leven\":20"), "webinterface leest toestand");
            var apiZonder = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(adres + "/api/toestand")).header("Origin", adres).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
            ok(apiZonder.statusCode() == 401, "webinterface heeft de sleutel nodig");
            webBestanden(b, http, adres, sleutel);
            var actieVreemd = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(adres + "/api/actie")).header("Authorization", "Bearer " + sleutel).header("Origin", "http://evil.example")
                .header("Content-Type", "application/json").POST(java.net.http.HttpRequest.BodyPublishers.ofString("{\"soort\":\"stop\"}")).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
            ok(actieVreemd.statusCode() == 403, "actie vanaf andere website geweigerd");
            var actieZonderOrigin = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(adres + "/api/actie")).header("Authorization", "Bearer " + sleutel)
                .header("Content-Type", "application/json").POST(java.net.http.HttpRequest.BodyPublishers.ofString("{\"soort\":\"stop\"}")).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
            ok(actieZonderOrigin.statusCode() == 403, "webactie alleen vanaf de eigen pagina");
            var spel2 = Thread.ofVirtual().start(() -> {
                for (int i = 0; i < 200; i++) {
                    var r = b.poll();
                    if (r != null) { r.result().complete(r.path().equals("/api/actie") ? "" : "fout"); return; }
                    try { Thread.sleep(10); } catch (InterruptedException e) { return; }
                }
            });
            var actie = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(adres + "/api/actie")).header("Authorization", "Bearer " + sleutel).header("Origin", adres)
                .header("Content-Type", "application/json").POST(java.net.http.HttpRequest.BodyPublishers.ofString("{\"soort\":\"pauze\"}")).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
            spel2.join();
            ok(actie.statusCode() == 200, "webactie komt aan op de spelthread");
            ok(b.link().toString().startsWith(adres + "/#") && b.link().toString().endsWith(sleutel), "link met sleutel achter #");
        } finally { b.close(); Sink.deleteTree(dir); }
    }

    static void mods() throws Exception {
        var vlieg = Plan.parse("{\"uitleg\":\"vliegen\",\"stappen\":[{\"actie\":\"druk_toets\",\"toets\":\"V\"},{\"actie\":\"beweeg\",\"noord\":20,\"omhoog\":3,\"vliegen\":true}]}", ctx(false));
        ok(vlieg.steps().get(0) instanceof Plan.Toets t && t.toets().equals("v"), "toets V indrukken");
        ok(vlieg.steps().get(1) instanceof Plan.Beweeg m && m.zuid() == -20 && m.omhoog() == 3 && m.oost() == 0 && m.vliegen(), "20 noord en 3 omhoog vliegen");
        ok(vlieg.steps().get(1).titel().equals("Vlieg 20 noord, 3 omhoog"), "titel van de vlucht");
        rejects("{\"stappen\":[{\"actie\":\"druk_toets\",\"toets\":\"escape\"}]}", ctx(false), "geen escape");
        rejects("{\"stappen\":[{\"actie\":\"beweeg\",\"noord\":5000}]}", ctx(false), "te ver");
        rejects("{\"stappen\":[{\"actie\":\"ga_naar\",\"plek\":\"hier\"}]}", ctx(false), "hier is geen plek");
        ok("minihud".equals(Plan.quickArea("mine het gebied in de minihud box uit")), "minihud-opdracht herkennen");
        ok("minihud".equals(Plan.quickArea("graaf de box uit")), "box-opdracht herkennen");
        ok("litematica".equals(Plan.quickArea("graaf de litematica selectie uit")), "litematica-opdracht herkennen");
        ok(Plan.quickArea("hak 20 eiken") == null && Plan.quickArea("wat zit er in de box?") == null, "andere opdrachten naar het taalmodel");
        var mp = Plan.area("minihud", ctx(true));
        ok(mp.risico() && mp.steps().get(0) instanceof Plan.Graaf g && g.van().x() == 10 && g.tot().y() == 61, "plan uit de MiniHUD-box");
        try { Plan.area("minihud", ctx(false)); ok(false, "zonder box geen plan"); } catch (IllegalArgumentException e) { ok(true, ""); }
        var box = ClientMods.blocks("Box", 10, 60, 10, 13, 62, 13);
        ok(box.x1() == 10 && box.x2() == 12 && box.y2() == 61, "randen van de box naar blokken");
        var plat = ClientMods.blocks("Box", 5, 64, 5, 5, 64, 5);
        ok(plat.x1() == 5 && plat.x2() == 5, "box van nul dik is één blok");
        ok(ClientMods.keyOwner("key.meteor-client.open-gui", null).equals("meteor-client"), "toets van Meteor");
        ok(ClientMods.keyOwner("key.forward", "minecraft").equals("minecraft"), "toets van Minecraft");
        ok(ClientMods.keyOwner("iets", "litematica").equals("litematica"), "toets via categorie");
        ok(ClientMods.configOwner("litematica.json").equals("litematica"), "config-bestand naar mod");
        ok(ClientMods.configOwner("meteor-client/modules.nbt").equals("meteor-client"), "config-map naar mod");
        Path dir = Files.createTempDirectory("aispeler-config");
        try {
            Files.writeString(dir.resolve("minihud.json"), "{}");
            Files.createDirectories(dir.resolve("timon-aispeler"));
            Files.writeString(dir.resolve("timon-aispeler/koppeling.json"), "{}");
            var scan = Recorder.scanConfig(dir);
            ok(scan != null && scan.containsKey("minihud.json") && scan.size() == 1, "configmap scannen zonder eigen bestanden");
        } finally { Sink.deleteTree(dir); }
    }

    static void style() throws Exception {
        Path dir = Files.createTempDirectory("aispeler-stijl");
        try {
            // Nagebootste speler: draait steeds 30% van de resterende hoek, sprint de helft van de tijd.
            var sb = new StringBuilder("{\"t\":\"kop\"}\n");
            var rnd = new Random(1);
            double yaw = 0, pitch = 0; long n = 0;
            for (int turn = 0; turn < 200; turn++) {
                double ty = yaw + (rnd.nextDouble() * 160 - 80), tp = Math.max(-80, Math.min(80, pitch + rnd.nextDouble() * 40 - 20));
                for (int i = 0; i < 25; i++) {
                    yaw += (ty - yaw) * .3; pitch += (tp - pitch) * .3;
                    int k = 1 | (n % 2 == 0 ? 64 : 0);
                    sb.append("{\"t\":\"tik\",\"n\":").append(n++).append(",\"k\":").append(k).append(",\"yaw\":").append(Style.wrap(yaw))
                        .append(",\"pitch\":").append(pitch).append(",\"f\":").append(1 | 1024 | (k >= 64 ? 8 : 0)).append("}\n");
                }
                for (int i = 0; i < 5; i++) sb.append("{\"t\":\"tik\",\"n\":").append(n++).append(",\"k\":1,\"yaw\":").append(Style.wrap(yaw)).append(",\"pitch\":").append(pitch).append(",\"f\":1025}\n");
            }
            Path f = dir.resolve("server-x/20261221-1200/deel-0001.ndjson.gz");
            Files.createDirectories(f.getParent());
            try (var out = new java.io.OutputStreamWriter(new java.util.zip.GZIPOutputStream(Files.newOutputStream(f)), java.nio.charset.StandardCharsets.UTF_8)) { out.write(sb.toString()); }
            var s = Style.learn(dir);
            ok(s.turns >= 150, "draaien gevonden: " + s.turns);
            ok(Math.abs(s.ratio[Style.bin(20)] - .3) < .08 && Math.abs(s.ratio[Style.bin(5)] - .3) < .1, "draaisnelheid geleerd: " + Arrays.toString(s.ratio));
            ok(Math.abs(s.sprint - .5) < .1, "sprinten geleerd: " + s.sprint);
            ok(s.jitter < .05, "geen zijwaartse afwijking bij rechte draaien");
            s.write(dir.resolve("stijl.json"));
            var back = Style.read(dir.resolve("stijl.json"));
            ok(back != null && back.turns == s.turns, "stijl opslaan en inlezen");
            double[] st = back.step(50);
            ok(st[0] > 5 && st[0] <= back.maxStep, "stap volgens stijl");
            ok(new Style().step(.5)[0] <= .5, "nooit verder draaien dan nodig");
        } finally { Sink.deleteTree(dir); }
    }

    static void sink() throws Exception {
        Path dir = Files.createTempDirectory("aispeler-test");
        try {
            var s = new Sink(dir.resolve("server-x"), "{\"t\":\"kop\"}", 1 << 30);
            for (int i = 0; i < 1000; i++) s.add("{\"t\":\"tik\",\"n\":" + i + "}");
            s.close();
            List<Path> parts;
            try (var w = Files.walk(dir)) { parts = w.filter(p -> p.toString().endsWith(".gz")).toList(); }
            ok(parts.size() == 1, "één deel");
            List<String> lines;
            try (var in = new GZIPInputStream(Files.newInputStream(parts.get(0)))) { lines = new String(in.readAllBytes()).lines().toList(); }
            ok(lines.size() == 1001 && lines.get(0).contains("kop") && lines.get(1000).contains("999"), "regels met kop terug te lezen");
            var s2 = new Sink(dir.resolve("server-x"), "{\"t\":\"kop\"}", 1 << 30);
            s2.add("{\"t\":\"tik\"}");
            int removed = s2.discard(5).get();
            s2.close();
            ok(removed == 1 && !Files.exists(s2.dir()), "laatste minuten weggooien");
            // Schijfgrens: de oudste sessie verdwijnt.
            Sink.prune(dir.resolve("server-x"), 10);
            try (var w = Files.list(dir.resolve("server-x"))) { ok(w.findAny().isEmpty(), "schijfgrens"); }
        } finally { Sink.deleteTree(dir); }
    }

    static void agent() {
        var a = new Agent("Maak een stenen pikhouweel!");
        ok(Agent.skillName(a.goal).equals("maak een stenen pikhouweel"), "zelf spelen: naam van een vaardigheid");
        a.running = true; a.pendingDenk = "hout halen"; a.pendingSteps = "[{\"actie\":\"hak_bomen\",\"aantal\":4}]";
        a.note("4 stammen gehakt.");
        a.outcome(true, "");
        a.running = true; a.pendingDenk = "craften"; a.pendingSteps = "[{\"actie\":\"craft\",\"item\":\"diamond_pickaxe\"}]";
        a.outcome(false, "mis diamanten");
        ok(a.turns.size() == 2 && a.turns.get(0).uitkomst().contains("4 stammen gehakt") && a.turns.get(1).uitkomst().startsWith("MISLUKT"), "zelf spelen: uitkomst per beurt");
        ok(a.skillSteps().equals("[{\"actie\":\"hak_bomen\",\"aantal\":4}]"), "zelf spelen: alleen gelukte stappen worden de vaardigheid");
        var skills = Map.of("maak een stenen pikhouweel", new Memory.Skill("x", "[]", 2, 0, 0), "hak bomen", new Memory.Skill("y", "[]", 1, 0, 0), "maak een bed", new Memory.Skill("z", "[]", 0, 3, 0));
        var rel = Agent.relevant("maak nog een stenen pikhouweel", skills, 5);
        ok(rel.size() == 1 && rel.get(0).getKey().equals("maak een stenen pikhouweel"), "zelf spelen: lijkende vaardigheid vinden, mislukte niet");
        String pr = a.prompt("Positie 0 64 0", skills);
        ok(pr.contains("Doel van de speler") && pr.contains("MISLUKT") && pr.contains("Beurt 3"), "zelf spelen: prompt met geschiedenis");
        var src = Map.of("iron farm gebruiken", new Memory.Skill("naar iron farm en blijven staan zoals jij — levert op: iron ingot", "[]", 1, 0, 0));
        ok(new Agent("maak een emmer").prompt("p", src).contains("iron ingot ← vaardigheid \"iron farm gebruiken\""), "zelf spelen: weet waar iets vandaan komt");
        ok(AiSpeler.yields(Map.of("minecraft:iron_ingot", 3), Map.of("minecraft:iron_ingot", 35, "minecraft:poppy", 2), 0).equals("32x iron_ingot, 2x poppy"), "voordoen: wat het opleverde");
        var base = ctx(false);
        var withSkill = new Plan.Context() {
            public Plan.Pos place(String n) { return base.place(n); }
            public Plan.Pos[] area(String s) { return base.area(s); }
            public boolean block(String id) { return true; }
            public boolean item(String id) { return true; }
            public int minY() { return -64; }
            public int maxY() { return 320; }
            public String skill(String n) { return n.equals("hout halen") ? "[{\"actie\":\"hak_bomen\",\"aantal\":8},{\"actie\":\"craft\",\"item\":\"oak_planks\",\"aantal\":4}]" : null; }
        };
        var pv = Plan.parse("{\"stappen\":[{\"actie\":\"vaardigheid\",\"naam\":\"hout halen\"},{\"actie\":\"breek_blok\",\"pos\":[1,64,2]},{\"actie\":\"plaats_blok\",\"item\":\"torch\",\"pos\":[1,65,2]},{\"actie\":\"gebruik_blok\",\"pos\":[0,64,0]}]}", withSkill);
        ok(pv.steps().size() == 5 && pv.steps().get(1) instanceof Plan.Maak mk && mk.aantal() == 4 && pv.steps().get(2) instanceof Plan.Breek && pv.risico(), "zelf spelen: vaardigheid en kleine bouwstenen");
        rejects("{\"stappen\":[{\"actie\":\"vaardigheid\",\"naam\":\"vliegen\"}]}", withSkill, "onbekende vaardigheid");
    }

    static void demo() {
        var j = new Approach(Approach.parse("ik ga een deur maken kijk je mee"), null, 0);
        for (int k = 0; k < 6; k++) j.broke(k, 64, 0, "minecraft:stone", "minecraft:iron_pickaxe", k);
        j.placed(2, 64, 0, "minecraft:cobblestone", false, 10);
        j.used(2, 64, 0, "minecraft:oak_door", 11);
        j.broke(40, 64, 0, "minecraft:dirt", "", 12);
        var d = j.demo().toString();
        ok(d.startsWith("[{\"actie\":\"graaf_gebied\",\"van\":[0,64,0],\"tot\":[5,64,0],\"blok\":\"stone\"}") && d.contains("\"actie\":\"plaats_blok\",\"pos\":[2,64,0],\"item\":\"cobblestone\"")
            && d.contains("gebruik_blok") && d.contains("\"actie\":\"ga_naar\",\"doel\":[40,64,0]") && d.endsWith("{\"actie\":\"breek_blok\",\"pos\":[40,64,0]}]"), "voordoen: jouw acties worden stappen");
        ok(Plan.parse("{\"stappen\":" + d + "}", ctx(false)).steps().size() == 5, "voordoen: stappen zijn uitvoerbaar");
    }

    static void crafting() {
        var planks = new Crafting.Recipe("minecraft:oak_planks", 4, 0, 0, List.of(List.of("minecraft:oak_log")));
        var stairs = new Crafting.Recipe("minecraft:oak_stairs", 4, 3, 3, List.of(
            List.of("minecraft:oak_planks"), List.of(), List.of(), List.of("minecraft:oak_planks"), List.of("minecraft:oak_planks"), List.of(),
            List.of("minecraft:oak_planks"), List.of("minecraft:oak_planks"), List.of("minecraft:oak_planks")));
        var chest = new Crafting.Recipe("minecraft:chest", 1, 3, 3, Collections.nCopies(9, List.of("minecraft:oak_planks", "minecraft:spruce_planks")).stream()
            .map(l -> l).collect(java.util.stream.Collectors.toCollection(ArrayList::new)));
        chest.cells().set(4, List.of());
        var rec = Map.of("minecraft:oak_planks", List.of(planks), "minecraft:oak_stairs", List.of(stairs), "minecraft:chest", List.of(chest));
        var p = Crafting.plan(Map.of("minecraft:oak_stairs", 8), Map.of("minecraft:oak_log", 10), rec);
        ok(p.missing().isEmpty() && p.steps().size() == 2 && p.steps().get(0).recipe() == planks && p.steps().get(1).crafts() == 2, "craften: eerst planken, dan trappen");
        ok(p.raw().get("minecraft:oak_log") == 3 && p.steps().get(0).crafts() == 3, "craften: precies genoeg stammen (12 planken)");
        var p2 = Crafting.plan(Map.of("minecraft:oak_stairs", 8), Map.of("minecraft:oak_planks", 20), rec);
        ok(p2.steps().size() == 1 && p2.raw().get("minecraft:oak_planks") == 12, "craften: planken die er al zijn eerst gebruiken");
        var p3 = Crafting.plan(Map.of("minecraft:oak_stairs", 8), Map.of(), rec);
        ok(p3.missing().containsKey("minecraft:oak_log"), "craften: ontbrekende grondstof melden");
        var p4 = Crafting.plan(Map.of("minecraft:chest", 1), Map.of("minecraft:spruce_planks", 8), rec);
        ok(p4.missing().isEmpty() && p4.steps().get(0).chosen().contains("minecraft:spruce_planks"), "craften: het alternatief kiezen dat er is");
        var p5 = Crafting.plan(Map.of("minecraft:stone", 64), Map.of("minecraft:stone", 100), rec);
        ok(p5.steps().isEmpty() && p5.raw().get("minecraft:stone") == 64, "craften: wat er is gewoon ophalen");
        ok(Crafting.slots(Map.of("a", 130, "b", 1), id -> id.equals("b") ? 1 : 64) == 4, "craften: inventarisvakken tellen");
        ok(planks.small() && !stairs.small(), "craften: 2x2 in de inventaris, 3x3 op de werkbank");
        ok(Plan.quickMaterials("craft alle items van deze schematic") && Plan.quickMaterials("verzamel de materialen van de litematica") && !Plan.quickMaterials("mine de box uit"), "craften: opdracht herkennen");
    }

    static void watching() {
        var secs = Skills.sections(0, 0, 0, 99, 39, 63, 32, 16);
        ok(secs.size() == 3 * 4 * 2 && secs.get(0)[4] == 39 && secs.get(0)[1] == 24 && secs.get(secs.size() - 1)[1] == 0, "groot gebied: plakken van boven naar beneden");
        ok(secs.get(3)[3] == 99 && secs.get(4)[0] == 96 && secs.get(4)[2] == 32, "groot gebied: stukken in een slangenpatroon");
        long vol = 0; for (var q : secs) vol += (long) (q[3] - q[0] + 1) * (q[4] - q[1] + 1) * (q[5] - q[2] + 1);
        ok(vol == 100L * 40 * 64, "groot gebied: elk blok precies één keer");
        // Meekijken naar een plek.
        var e = Escort.parse("ik ga nu naar de xp farm voor mijn tools kijk je mee");
        ok(e != null && e.name().equals("xp farm") && e.doel().equals("mijn tools") && e.effect().equals("xp"), "meekijken: xp farm voor tools");
        var e2 = Escort.parse("Ik ga naar die iron farm om ijzer te halen, kijk je mee?");
        ok(e2 != null && e2.name().equals("iron farm") && e2.doel().equals("ijzer te halen") && e2.effect().isEmpty(), "meekijken: iron farm om ijzer");
        ok(Escort.goods("om ijzer te halen").equals("ijzer"), "meekijken: wat je gaat halen");
        for (var z : List.of("ik ga naar bed", "ik ga zo naar bed", "ik ga naar mijn werk")) ok(Escort.parse(z) == null, "meekijken: buiten het spel: " + z);
        ok(Escort.parse("hak 64 stammen") == null && Escort.parse("ik ga al het water weghalen") == null, "meekijken: geen plek");
        var es = new Escort(e, "minecraft:overworld", 0, 0, 0);
        Escort.Result res = null;
        for (int k = 0; k < 20; k++) { es.step("minecraft:overworld", k, 64, 0, k > 10); es.add(new Effects.Sample("minecraft:overworld", k, 64, 0, 0, 0, "staan", 0, Map.of(), 0, 0, false), 1000L * k); }
        ok(es.phase() == Escort.Phase.ONDERWEG, "meekijken: onderweg");
        for (int k = 20; k < 40; k++) { var r = es.add(new Effects.Sample("minecraft:overworld", 20.2, 64, 0.1, 90, 10, "sneaken", (k - 20) * 3, Map.of(), k - 20, 0, false), 1000L * k); if (r != null) res = r; }
        ok(es.phase() == Escort.Phase.ER, "meekijken: aangekomen na stilstaan");
        res = es.add(new Effects.Sample("minecraft:overworld", 40, 64, 0, 0, 0, "staan", 60, Map.of(), 25, 0, false), 41_000L);
        ok(res != null && res.effect().equals("xp") && res.actie().equals("aanvallen") && res.pose().equals("sneaken") && Math.abs(res.x() - 20.2) < .5, "meekijken: plek, houding, actie en xp");
        ok(res.trail().size() == 1 && res.trail().values().iterator().next().size() == 20, "meekijken: de weg erheen");
        var r2 = new Routes(); r2.addTrail("minecraft:overworld", res.trail().values().iterator().next());
        ok(r2.find("minecraft:overworld", new int[] { 0, 64, 0 }, new int[] { 19, 64, 0 }) != null, "meekijken: weg wordt route");
        var part = r2.find("minecraft:overworld", new int[] { 0, 64, 0 }, new int[] { 40, 64, 0 });
        ok(part != null && part.get(part.size() - 1)[0] == 19, "routes: jouw weg volgen zo ver hij de goede kant op gaat");
        ok(r2.find("minecraft:overworld", new int[] { 0, 64, 0 }, new int[] { -40, 64, 0 }) == null, "routes: niet je weg volgen als die de verkeerde kant op gaat");
        // Meekijken bij een klus.
        var a = Approach.parse("ik ga al het water weghalen in die minihud box");
        ok(a != null && a.soort().equals("water weghalen") && a.selectie().equals("minihud"), "klus: water weghalen in minihud box");
        var b = Approach.parse("ik ga die schematic bouwen kijk je mee");
        ok(b != null && b.soort().equals("bouwen") && b.selectie().equals("litematica"), "klus: schematic bouwen");
        ok(Approach.parse("ik ga dat minen").soort().equals("minen"), "klus: dat minen");
        ok(Approach.parse("ik wil dat je 64 stammen hakt") == null && Approach.parse("ik ga naar de xp farm") == null, "klus: geen opdracht aan de AI of plek");
        ok(Plan.fluidIn("haal het water weg in de minihud box").equals("water") && Plan.fluidIn("mine de box uit") == null, "klus: water weghalen als opdracht");
        var down = new ArrayList<int[]>(); for (int y = 70; y >= 60; y--) for (int x = 0; x < 3; x++) down.add(new int[] { x, y, 0 });
        ok(Approach.direction(down, false).equals("van boven naar beneden"), "klus: van boven naar beneden");
        var up = new ArrayList<>(down); Collections.reverse(up);
        ok(Approach.direction(up, true).equals("van onder naar boven"), "klus: van onder naar boven");
        ok(Approach.start(down, new int[] { 0, 60, 0, 10, 70, 10 }).equals("bovenaan aan de noordwestkant"), "klus: waar je begint");
        var job = new Approach(a, new int[] { 0, 60, 0, 10, 70, 10 }, 0);
        for (int k = 0; k < 40; k++) { job.placed(k % 10, 70 - k / 10, 0, "minecraft:sand", true, 1000L * k); job.sample(true); }
        for (int k = 0; k < 40; k++) job.broke(k % 10, 70 - k / 10, 0, "minecraft:sand", "minecraft:diamond_shovel", 50_000L + 1000L * k);
        job.placed(50, 64, 50, "minecraft:dirt", false, 1); // buiten het gebied
        var aa = job.finish(null, 100_000L);
        ok(aa.soort().equals("water weghalen") && Approach.mostPlaced(aa).equals("minecraft:sand") && aa.vliegen() == 100 && aa.richting().equals("van boven naar beneden"), "klus: aanpak geleerd");
        var aa2 = job.finish(aa, 100_000L);
        ok(aa2.keer() == 2 && aa2.geplaatst() == 80, "klus: aanpak samengevoegd");
        var auto = new Approach(null, null, 0);
        for (int k = 0; k < 40; k++) auto.placed(k, 64, 0, "minecraft:cobblestone", true, 1000L * k);
        ok("water weghalen".equals(auto.classify()), "altijd meekijken: water weghalen herkend");
        var auto2 = new Approach(null, null, 0);
        for (int k = 0; k < 40; k++) auto2.broke(k, 64, 0, "minecraft:stone", "minecraft:diamond_pickaxe", 1000L * k);
        ok("minen".equals(auto2.classify()) && !auto2.idle(60_000L) && auto2.idle(300_000L), "altijd meekijken: minen herkend, klaar na stilte");
        ok(new Approach(null, null, 0).classify() == null, "altijd meekijken: niets gedaan is geen klus");
    }

    static void mining() {
        List<int[]> todo = List.of(new int[] { 5, 68, 0 }, new int[] { 1, 66, 0 }, new int[] { 1, 68, 0 }, new int[] { 9, 68, 9 });
        java.util.function.ToDoubleFunction<int[]> d2 = b -> Math.pow(b[0] - .5, 2) + Math.pow(b[1] + .5 - 69.62, 2) + Math.pow(b[2], 2);
        int i = Skills.Mine.choose(todo, b -> b[1], d2, b -> d2.applyAsDouble(b) < 30, b -> b[0] * 10.0);
        ok(i == 2, "graven: bereikbaar blok uit de hoogste laag eerst");
        i = Skills.Mine.choose(todo, b -> b[1], d2, b -> false, b -> 0);
        ok(i == 2, "graven: niets bereikbaar, dan dichtstbijzijnde van de hoogste laag");
        i = Skills.Mine.choose(todo, b -> b[1], d2, b -> b[1] == 66, b -> 0);
        ok(i == 1, "graven: lager blok als dat het enige bereikbare is (niet eerst lopen)");
        List<String[]> keys = List.of(new String[] { "key.debug.reloadChunks", "Reload Chunks", "debug" }, new String[] { "key.left", "Links", "minecraft" });
        var r = ClientMods.reacting(keys, false, false);
        ok(r.size() == 1 && r.get(0)[0].equals("key.left"), "sneltoets: A zonder F3 is lopen, geen debug");
        r = ClientMods.reacting(keys, false, true);
        ok(r.size() == 1 && r.get(0)[0].equals("key.debug.reloadChunks"), "sneltoets: F3 + A is de debugfunctie");
        List<String[]> shift = List.of(new String[] { "key.sneak", "Sluipen", "minecraft" }, new String[] { "key.ie.transfer", "Transfer on Hover", "inventoryessentials" });
        ok(ClientMods.reacting(shift, false, false).size() == 1 && ClientMods.reacting(shift, false, false).get(0)[2].equals("minecraft"), "sneltoets: Shift in het spel is sluipen");
        ok(ClientMods.reacting(shift, true, false).size() == 1 && ClientMods.reacting(shift, true, false).get(0)[2].equals("inventoryessentials"), "sneltoets: Shift in een menu is de mod");
        List<String[]> v = List.<String[]>of(new String[] { "key.meteor.flight", "Flight", "meteor-client" });
        ok(ClientMods.reacting(v, false, false).size() == 1, "sneltoets: eigen modtoets blijft");
        double bw = Skills.Fly.brakeDistance(.7, .91);
        ok(bw > 5 && bw < 9 && Skills.Fly.brakeDistance(.7, .5) < 1 && Skills.Fly.brakeDistance(0, .91) == 0, "remweg bij 0,7 blok/tik en 0,91 per tik: 5-9 blokken (test 20:08: 5-7 blokken uitglijden): " + bw);
        List<String[]> two = List.of(new String[] { "key.a.x", "Zoeken", "mod-a" }, new String[] { "key.b.y", "Sorteren", "mod-b" });
        ok(ClientMods.inMenu(two, "mod-b").size() == 1 && ClientMods.inMenu(two, "mod-b").get(0)[2].equals("mod-b"), "sneltoets: in het menu van een mod hoort de toets bij die mod");
        ok(ClientMods.inMenu(two, "minecraft").size() == 2 && ClientMods.inMenu(two, "mod-c").size() == 2, "sneltoets: in een gewoon menu blijven alle functies");
        ok(Skills.worn(1561, 1561 - 200) && !Skills.worn(1561, 100) && Skills.worn(250, 215) && !Skills.worn(0, 0), "versleten: 15% of 40 keer over");
        ok(Skills.repaired(1561, 50) && !Skills.repaired(1561, 200), "gerepareerd: 95% heel");
        ok(Skills.xpFarm("xp farm") && Skills.xpFarm("XPfarm") && Skills.xpFarm("ervaring") && !Skills.xpFarm("opslag"), "xp-farm herkennen aan de naam");
        var sp = Brain.sortPlan(List.of("minecraft:cobblestone", "minecraft:dirt", "minecraft:diamond"), id -> id.equals("minecraft:dirt") ? "kist-a" : id.equals("minecraft:diamond") ? "kist-b" : null, "opslag");
        ok(sp.get("kist-a").equals(Set.of("minecraft:dirt")) && sp.get("kist-b").equals(Set.of("minecraft:diamond")) && sp.get("opslag").equals(Set.of("minecraft:cobblestone")), "opruimen: elk item naar zijn kist, rest naar opslag");
        ok(Brain.sortPlan(List.of("minecraft:dirt"), id -> null, null).isEmpty(), "opruimen: zonder kist niets");
        ok(!Hands.takeover(List.of(0.0, 80.0, 0.0, 0.0)), "overnemen: één muissprong telt niet");
        ok(Hands.takeover(List.of(40.0, 45.0, 38.0, 42.0, 40.0, 44.0)) && !Hands.takeover(List.of(3.0, 3.0, 3.0)), "overnemen: echt bewegen telt, trillen niet");
        ok(!Hands.takeover(List.of(16.0, 19.0, 22.0, 18.0)), "overnemen: een hand op de muis (60 pixels) telt niet");
        var sl = new Solutions.Learner();
        for (String line : List.of(
            "{\"t\":\"kubus\",\"n\":1,\"lava\":0,\"water\":0}",
            "{\"t\":\"tik\",\"n\":2,\"f\":1,\"pos\":[0.5,12,0.5]}",
            "{\"t\":\"breek\",\"n\":3,\"pos\":[1,12,0],\"blok\":\"minecraft:stone\",\"ai\":false}",
            "{\"t\":\"kubus\",\"n\":6,\"lava\":3,\"water\":0}",
            "{\"t\":\"plaats\",\"n\":20,\"pos\":[1,12,0],\"blok\":\"minecraft:cobblestone\",\"item\":\"minecraft:cobblestone\",\"ai\":false}",
            "{\"t\":\"breek\",\"n\":100,\"pos\":[2,13,0],\"blok\":\"minecraft:gravel\",\"ai\":false}",
            "{\"t\":\"breek\",\"n\":110,\"pos\":[2,13,0],\"blok\":\"minecraft:gravel\",\"ai\":false}"))
            sl.line(com.google.gson.JsonParser.parseString(line).getAsJsonObject());
        var so = sl.result();
        ok(so.counts.get("lava").get("dichtmaken") == 1 && so.fillerOrder().get(0).equals("minecraft:cobblestone"), "oplossingen: lava dichtgemaakt met cobblestone geleerd");
        ok(so.counts.get("grind").get("doorhakken") == 1, "oplossingen: vallend grind doorhakken geleerd");
        ok(so.choice("lava", "dichtmaken").equals("dichtmaken") && so.choice("water", "x").equals("x"), "oplossingen: te weinig gezien, dan de standaard");
        ok(so.describe().contains("lava") && so.describe().contains("cobblestone"), "oplossingen: beschrijving voor het taalmodel");
        ok(Solutions.gravity("minecraft:gravel") && Solutions.gravity("minecraft:sand") && !Solutions.gravity("minecraft:sandstone"), "vallende blokken herkennen");
        ok(Terrain.preferFly(20, 0, true, false) && Terrain.preferFly(4, 6, true, false) && !Terrain.preferFly(5, 1, true, false) && !Terrain.preferFly(50, 20, false, false)
            && Terrain.preferFly(4, 0, true, true), "vliegen of lopen: ver of hoog vliegen, dichtbij lopen, zonder vliegen altijd lopen");
        var st = Terrain.bestStand(List.of(new int[] { 0, 70, 0, 0 }, new int[] { 3, 66, 0, 0 }, new int[] { 1, 66, 1, 1 }), 3, 66, 5, 65);
        ok(st != null && st[0] == 3 && st[1] == 66, "beginplek: naast het gebied op de hoogte van de bovenste laag, dichtbij");
        var ro = new Routes();
        // Jouw weg: van (0,64,0) oostwaarts, trap op bij x=5, verder tot x=12. Een rechte lijn kan niet (muur).
        int[][] walk = { {0,64,0},{1,64,0},{2,64,0},{3,64,0},{4,64,0},{5,65,0},{6,66,0},{7,66,0},{8,66,0},{9,66,0},{10,66,0},{11,66,0},{12,66,0} };
        for (int k = 1; k < walk.length; k++) ro.step("minecraft:overworld", walk[k - 1], walk[k], false);
        var path = ro.find("minecraft:overworld", new int[] { 0, 64, 1 }, new int[] { 12, 66, 1 });
        ok(path != null && path.get(0)[0] == 0 && path.get(path.size() - 1)[0] == 12 && path.stream().anyMatch(q -> q[0] == 5 && q[1] == 65), "routes: jouw weg met de trap terugvinden");
        ok(ro.find("minecraft:the_nether", new int[] { 0, 64, 0 }, new int[] { 12, 66, 0 }) == null, "routes: andere dimensie heeft geen route");
        var back = ro.find("minecraft:overworld", new int[] { 12, 66, 0 }, new int[] { 0, 64, 0 });
        ok(back != null && back.get(back.size() - 1)[0] == 0, "routes: terug langs dezelfde weg");
        ro.step("minecraft:overworld", new int[] { 20, 80, 0 }, new int[] { 20, 70, 0 }, false);
        ok(ro.edges.get(Routes.key("minecraft:overworld", 20, 70, 0)).isEmpty(), "routes: na een val niet terug omhoog");
        var th = Routes.thin(path);
        ok(th.size() < path.size() && th.stream().anyMatch(q -> q[1] == 65), "routes: waypoints houden de trap");
        ok(Machines.related("minecraft:raw_iron", "minecraft:iron_ingot") && Machines.related("minecraft:deepslate_gold_ore", "minecraft:gold_ingot")
            && Machines.related("minecraft:beef", "minecraft:cooked_beef") && Machines.related("minecraft:sand", "minecraft:glass") && Machines.related("minecraft:oak_log", "minecraft:charcoal")
            && !Machines.related("minecraft:dirt", "minecraft:diamond") && !Machines.related("minecraft:raw_iron", "minecraft:raw_iron"), "machines: wat bij elkaar hoort (ruw → staaf, rauw → gebakken)");
        var dep = List.of(new Machines.Deposit("minecraft:overworld", 10, 64, 10, "minecraft:raw_iron", 1000));
        var lk = Machines.match(dep, "minecraft:overworld", 10, 62, 14, "minecraft:iron_ingot", 61_000, List.of("minecraft:furnace"));
        ok(lk != null && lk.ix() == 10 && lk.oz() == 14 && lk.soort().equals("smelter") && lk.recepten().get("minecraft:raw_iron").equals("minecraft:iron_ingot"), "machines: invoer- en uitvoerkist van een smelter herkennen");
        ok(Machines.match(dep, "minecraft:overworld", 10, 62, 14, "minecraft:dirt", 61_000, List.of()) == null, "machines: geen verband zonder samenhang");
        ok(Machines.match(dep, "minecraft:overworld", 10, 62, 14, "minecraft:iron_ingot", 3_000_000, List.of()) == null, "machines: te lang geleden telt niet");
        var links = new ArrayList<Machines.Link>(); Machines.merge(links, lk); Machines.merge(links, lk);
        ok(links.size() == 1 && links.get(0).gezien() == 2 && Machines.forItem(links, "minecraft:overworld", "raw_iron") != null, "machines: vaker gezien wordt zekerder en is te gebruiken");
        var ef = new Effects(); Effects.Found fo = null;
        for (int k = 0; k < 30; k++) {
            var rr = ef.add(new Effects.Sample("minecraft:overworld", 10.3, 64, 5.7, 90, 20, "sneaken", 100 + k * 2, Map.of(), k, 0, false), 1000L * k);
            if (rr != null) fo = rr;
        }
        ok(fo != null && fo.effect().equals("xp") && fo.actie().equals("aanvallen") && fo.pose().equals("sneaken") && Math.abs(fo.yaw() - 90) < 1, "farms: veel xp op één plek met slaan wordt een xp-farm");
        var ef2 = new Effects(); Effects.Found fo2 = null;
        for (int k = 0; k < 30; k++) { var rr = ef2.add(new Effects.Sample("minecraft:overworld", k * .3, 64, 0, 0, 0, "staan", 100 + k * 2, Map.of(), 0, 0, false), 1000L * k); if (rr != null) fo2 = rr; }
        ok(fo2 == null, "farms: rondlopen telt niet");
        var ef3 = new Effects(); Effects.Found fo3 = null;
        for (int k = 0; k < 30; k++) { var rr = ef3.add(new Effects.Sample("minecraft:overworld", 0, 64, 0, 0, 0, "staan", 0, Map.of("minecraft:iron_ingot", k), 0, 0, false), 1000L * k); if (rr != null) fo3 = rr; }
        ok(fo3 != null && fo3.effect().equals("item:minecraft:iron_ingot") && fo3.actie().equals("staan") && fo3.name().equals("iron ingot farm"), "farms: afk-plek die ijzer oplevert");
        var f = World.faces(.5, 67.62, -1.5, 0, 66, 0);
        ok(f.size() == 3 && Math.abs(f.get(0)[2] - .02) < 1e-9 && Math.abs(f.get(2)[0] - .5) < 1e-9, "mikpunten: zijkanten naar je toe, dichtstbij eerst, dan midden");
        ok(Math.abs(Skills.Mine.turnCost(.5, 69.62, .5, 0, 0, .5, 69.62, 5)) < 1e-6
            && Math.abs(Skills.Mine.turnCost(.5, 69.62, .5, 0, 0, 5.5, 69.62, .5) - 90) < 1e-6, "draaikosten in graden");
    }

    static void quick() {
        var c = ctx(false);
        ok("xp farm".equals(Plan.quickGo("ga naar de xp farm")) && "nether portal".equals(Plan.quickGo("vlieg naar de nether portal")), "ga naar herkennen");
        ok("basis".equals(Plan.quickGo("kan je naar mijn basis gaan?")) && Plan.quickGo("mine het gebied uit") == null, "ga naar met kan je, en niet bij minen");
        ok(new Plan.Pos(100, 64, -20).equals(Plan.coords(Plan.quickGo("ga naar 100 64 -20"))) && Plan.coords("basis") == null, "ga naar coordinaten");
        var sm = Plan.quickSmelt("smelt 192 sand en doe het glas in shulker 6");
        ok(sm != null && sm.steps().size() == 2 && sm.steps().get(0) instanceof Plan.Verwerk v0 && v0.item().equals("sand") && v0.aantal() == 192
            && sm.steps().get(1) instanceof Plan.Wegleggen w && w.items().equals(Map.of("glass", 192)) && w.label().equals("6") && w.shulkers(), "smelt zand naar shulker 6: " + (sm == null ? null : sm.steps()));
        var sm2 = Plan.quickSmelt("smelt 64 raw iron");
        ok(sm2 != null && sm2.steps().getFirst() instanceof Plan.Verwerk v && v.item().equals("raw_iron") && v.aantal() == 64, "smelt raw iron zonder bestemming");
        ok(Plan.quickSmelt("smelt de shulker") == null && Plan.quickSmelt("ga naar de smelter") == null, "geen smeltopdracht");
        ok(Machines.smeltInput("minecraft:sand") && !Machines.smeltInput("minecraft:shulker_box") && !Machines.smeltInput("minecraft:chest"), "shulker is geen smeltinvoer");
        var lb = Plan.quickShulkerBack("leg shulker 19 terug in de kist bij -1776 64 -2987");
        ok(lb != null && lb.item().equals("shulker#19") && "-1776 64 -2987".equals(lb.plek()), "shulker 19 terug in kist met coordinaten");
        var lb2 = Plan.quickShulkerBack("leg shulker sh3 terug in de kist");
        ok(lb2 != null && lb2.item().equals("shulker#sh3") && lb2.plek() == null, "shulker sh3 terug zonder plek");
        var mk = Plan.quickCraft("kan je een diamond pickaxe maken", c);
        ok(mk != null && mk.item().equals("diamond_pickaxe") && mk.aantal() == 1, "craft-opdracht herkennen");
        var mk2 = Plan.quickCraft("craft 16 breads", c);
        ok(mk2 != null && mk2.item().equals("bread") && mk2.aantal() == 16, "craft met aantal en meervoud");
        ok(Plan.quickCraft("maak alle items van de schematic", c) == null && Plan.quickCraft("ga naar de basis", c) == null, "geen craft-opdracht");
    }

    static void xaero() throws Exception {
        var w = Xaero.parse("waypoint:XP farm:X:120:64:-300:6:false:0:gui.xaero_default:false:0:0:false", "minecraft:overworld");
        ok(w != null && w.name().equals("XP farm") && w.x() == 120 && w.y() == 64 && w.z() == -300, "xaero-waypoint lezen");
        ok(Xaero.parse("waypoint:gui.xaero_deathpoint:D:1:2:3:0:false:1:gui.xaero_default:false:0:0:false", "x") == null, "sterfplek overslaan");
        var h = Xaero.parse("waypoint:Basis§§1:B:5:~:6:0:false:0:gui.xaero_default:false:0:0:false", "minecraft:overworld");
        ok(h != null && h.name().equals("Basis:1") && h.y() == null, "dubbele punt en onbekende hoogte");
        ok("minecraft:the_nether".equals(Xaero.dim("dim%-1")) && Xaero.dim("cache") == null, "xaero-dimensie");
        Path dir = Files.createTempDirectory("aispeler-xaero");
        Path d = dir.resolve("xaero/minimap/Multiplayer_play.voorbeeld.nl/dim%0");
        Files.createDirectories(d);
        Files.writeString(d.resolve("mw$default_1.txt"), "#\nsets:gui.xaero_default\nwaypoint:Iron farm:I:10:70:20:1:false:0:gui.xaero_default:false:0:0:false\n");
        Files.createDirectories(dir.resolve("xaero/minimap/Multiplayer_ander.nl/dim%0"));
        var all = Xaero.read(dir, "play.voorbeeld.nl:25565");
        ok(all.size() == 1 && Xaero.find(all, "de iron farm", "minecraft:overworld") != null && Xaero.find(all, "iron farm", "minecraft:the_nether") == null, "xaero-waypoints per server en dimensie");
    }

    static void layers() {
        var l = new ArrayList<int[]>();
        for (int y = 70; y > 58; y -= 2) for (int k = 0; k < 20; k++) { l.add(new int[]{k, y, 0}); l.add(new int[]{k, y - 1, 0}); }
        int h = Approach.layer(l);
        ok(h >= 2 && h <= 3, "laagdikte uit jouw breken (" + h + ")");
        ok(Approach.layer(l.subList(0, 5)) == 0, "te weinig om laagdikte te leren");
        ok(Skills.stripWidth(0, 19, 0, 11) == 1 && Skills.stripWidth(0, 5, 0, 30) == 1 && Skills.MAX_LAYER == 2, "rijen van 1 breed, lagen hooguit 2 hoog");
        var all = new ArrayList<int[]>();
        for (int y = 60; y <= 69; y++) for (int x = 0; x <= 19; x++) for (int z = 0; z <= 11; z++) all.add(new int[]{x, y, z});
        var s1 = Skills.Mine.slice(all, b -> b[1], b -> b[0], b -> b[2], 3, 5, 0, 0, 20, 12, 69);
        ok(!s1.isEmpty() && s1.stream().allMatch(b -> b[1] >= 67 && b[2] < 5), "eerst de bovenste laag, eerste strook");
        all.removeIf(b -> b[1] >= 67);
        var s2 = Skills.Mine.slice(all, b -> b[1], b -> b[0], b -> b[2], 3, 5, 0, 0, 20, 12, 69);
        ok(s2.stream().allMatch(b -> b[1] >= 64 && b[1] <= 66 && b[2] >= 10), "volgende laag begint aan de andere kant (heen en terug)");
        var all3 = new ArrayList<int[]>();
        for (int y = 60; y <= 69; y++) for (int x = 0; x <= 19; x++) for (int z = 0; z <= 11; z++) all3.add(new int[]{x, y, z});
        var r1 = Skills.Mine.slice(all3, b -> b[1], b -> b[0], b -> b[2], 2, 1, 0, 0, 20, 12, 69);
        ok(r1.size() == 40 && r1.stream().allMatch(b -> b[1] >= 68 && b[2] == 0), "rij van 1 breed en 2 hoog over de lange kant");
    }

    static void schematicName() {
        var m = Plan.materials("kan je alle materials voor de pumpkin-deispensing_variant schematic verzamelen voor me en ze in shulkerboxen doen");
        ok(m.naam().equals("pumpkin-deispensing_variant") && m.shulkers(), "schematic bij naam en in shulkers (" + m.naam() + ")");
        // timon 24-12: zo wil hij het morgen zeggen, zonder Claude.
        for (var zin : List.of("haal de materials van de schematic Pumpkin 2x2-from-abfielder en stop alles in shulkerboxen en stop de shulker boxen in de kist materials",
                "haal de materials van de schematic efdc's Slime Farm V2 en stop alles in shulkerboxen en stop de shulker boxen bv in de kist materials")) {
            var t = Plan.materials(zin);
            ok(t != null && t.shulkers() && "materials".equals(t.kist()) && (t.naam().startsWith("pumpkin 2x2") || t.naam().startsWith("Pumpkin 2x2") || t.naam().toLowerCase().startsWith("efdc")), "timons zin: " + t);
        }
        var vijf = Plan.materials("haal de materials voor 5x de schematic WaystoneTeleporter1W en stop alles in shulkerboxen in de kist waystone");
        ok(vijf.keer() == 5 && vijf.naam().equals("WaystoneTeleporter1W") && "waystone".equals(vijf.kist()), "5x een schematic: " + vijf);
        ok(Plan.materials("verzamel de slime farm schematic drie keer").keer() == 3 && Plan.materials("haal de materials van de schematic Pumpkin 2x2-from-abfielder").keer() == 1, "keer in woorden, 2x2 is geen aantal");
        var een = Plan.quickList("verzamel 64 sand in kist t1 vers");
        ok(een != null && een.kist().equals("t1") && een.vers() && een.items().get("sand") == 64, "lijst met één soort en een kist: " + een);
        var m2 = Plan.materials("verzamel de materialen van de schematic");
        ok(m2.naam().isEmpty() && !m2.shulkers(), "zonder naam: de geselecteerde schematic");
        ok(Plan.materials("craft alles van schematic kasteel2.litematic").naam().equals("kasteel2"), "naam na het woord schematic");
        ok(ClientMods.score(ClientMods.norm("pumpkin-deispensing_variant"), ClientMods.norm("pumpkin_dispensing_variant.litematic")) <= 3, "kleine tikfout in de naam mag");
        ok(ClientMods.score("kasteel", "boerderij") > 4, "andere naam past niet");
        ok(Plan.shulkerLabel("verzamel de materialen voor de pumpkin schematic in de shulkers met label pumpkin").equals("pumpkin"), "shulkers met label X");
        ok(Plan.shulkerLabel("doe het in de shulkers genaamd farm spullen en zet ze hier").equals("farm spullen"), "shulkers genaamd X");
        ok(Plan.shulkerLabel("stop het in de pumpkin shulkers").equals("pumpkin"), "in de X shulkers");
        ok(Plan.shulkerLabel("doe ze in shulkerboxen").isEmpty() && Plan.shulkerLabel("in de lege shulkers").isEmpty(), "zonder label");
        var ml = Plan.materials("verzamel alles voor de kasteel schematic in de shulkers met label kasteel");
        ok(ml.shulkers() && ml.shulkerLabel().equals("kasteel"), "materialen met shulkerlabel");
        ok(Memory.labelRange("sh 1 tot sh 5").size() == 5 && Memory.labelIn("sh1", "sh 1 tot sh 5") && Memory.labelIn("SH 5", "sh 1 tot sh 5") && !Memory.labelIn("sh6", "sh 1 tot sh 5"), "labelreeks sh 1 tot sh 5");
        ok(Memory.labelIn("sh3", "sh1 t/m sh5") && Memory.labelIn("sh2", "sh1-sh3") && Memory.labelIn("sh2", "sh1, sh2 en sh3") && Memory.labelIn("iron-storage", "iron storage"), "labelreeks varianten");
        var mz = Plan.materials("verzamel alle materialen voor de Pumpkin_Dispensing_Variant schematic en doe ze in de shulkers sh1 tot sh5");
        ok(mz.shulkers() && mz.shulkerLabel().equals("sh1 tot sh5") && mz.naam().equals("Pumpkin_Dispensing_Variant"), "zin van timon 19:30: " + mz);
        ok(Plan.shulkerLabel("doe ze in shulkers pumpkin en zet ze hier").equals("pumpkin") && Plan.shulkerLabel("doe ze in de shulkers en zet ze hier").isEmpty() && Plan.shulkerLabel("in de shulkers hier neerzetten").isEmpty(), "naam direct na shulkers");
        var lm = new Memory();
        for (int i = 1; i <= 5; i++) lm.label("minecraft:overworld", i * 2, 64, 0, "sh" + i);
        lm.label("minecraft:overworld", 20, 64, 0, "sh6");
        ok(lm.labelledAny("minecraft:overworld", mz.shulkerLabel()).size() == 5, "neergezette sh1..sh5 gevonden: " + lm.labelledAny("minecraft:overworld", mz.shulkerLabel()).size());
        ok(Plan.shulkerLabel("in de shulkers met label sh1, sh2 en sh3 en zet ze hier").equals("sh1, sh2 en sh3"), "lijst van labels");
        ok(Plan.shulkerLabel("Alle materialen verzamelen en in de shulkers met tag sh 1 tot sh 5 stoppen.").equals("sh 1 tot sh 5"), "tag met reeks: " + Plan.shulkerLabel("Alle materialen verzamelen en in de shulkers met tag sh 1 tot sh 5 stoppen."));
        var sm = new Memory();
        String p1 = Memory.shulkerPrint("minecraft:red_shulker_box", Map.of("minecraft:dirt", 5, "minecraft:dirt@shulker", 3));
        sm.shulkerLabel(p1, "pumpkin", null);
        String p2 = Memory.shulkerPrint("minecraft:red_shulker_box", Map.of("minecraft:dirt", 10));
        sm.shulkerLabel(p2, "pumpkin", p1);
        ok("pumpkin".equals(sm.shulkerLabel(p2)) && sm.shulkerLabel(p1) == null, "shulkerlabel volgt de inhoud");
        ok(!Memory.shulkerPrint("minecraft:red_shulker_box", Map.of()).equals(Memory.shulkerPrint("minecraft:blue_shulker_box", Map.of())), "kleur telt mee");
        ok(Memory.sameLabel("Pumpkin", "pumpkin") && Memory.sameLabel("pumpkin shulker", "pumpkin") && !Memory.sameLabel("iron", "pumpkin"), "shulkernaam = label");
    }

    static void leads() {
        var a = Approach.parse("kijk je mee hoe ik deze minihud box uit mijn");
        ok(a != null && a.soort().equals("minen") && a.selectie().equals("minihud"), "kijk je mee hoe ik ... is meekijken");
        var b = Approach.parse("let even op hoe ik het water weghaal in de box");
        ok(b != null && b.soort().equals("water weghalen"), "let op hoe ik ...");
        ok(Approach.parse("kijk je mee") == null && Approach.parse("mine de minihud box uit") == null, "geen klus zonder 'ik'");
        ok(Approach.watching("kijk je mee") && Approach.watching("kan je even meekijken?") && Approach.watching("let even op hoe ik dit doe")
            && Approach.watching("volg me") && Approach.watching("kijk jij even goed mee"), "meekijken in allerlei woorden");
        ok(!Approach.watching("mine de minihud box uit") && !Approach.watching("kijk in die kist"), "geen meekijken");
        ok(Approach.watchTopic("kijk mee, ik ga hier wat bouwen").equals("hier wat bouwen") && Approach.watchTopic("kijk je mee").isEmpty(), "onderwerp van meekijken");
    }

    static void labels2() {
        var m = new Memory();
        ok(m.label("o", 1, 2, 3).equals("opslag"), "kist zonder label is opslag");
        m.label("o", 1, 2, 3, "invoer");
        var ch = new Memory.Chest("o", 1, 2, 3, "minecraft:chest", Map.of(), 0);
        ok(m.label("o", 1, 2, 3).equals("invoer") && !m.mayTake(ch), "invoer: niet uit halen");
        m.label("o", 1, 2, 3, "uitvoer");
        ok(m.mayTake(ch), "uitvoer: wel uit halen");
        m.label("o", 1, 2, 3, "opslag");
        ok(m.data().labels.isEmpty(), "terug naar opslag wist het label");
        ok(Memory.LABELS.get(0).equals("opslag"), "opslag is de standaard");
        ok(Memory.accepts("iron storage", "minecraft:iron_ingot", null) && Memory.accepts("iron storage", "minecraft:raw_iron", null)
            && !Memory.accepts("iron storage", "minecraft:cobblestone", null), "eigen label iron storage: alleen ijzer");
        ok(Memory.accepts("ijzer", "minecraft:iron_block", null) && Memory.accepts("hout", "minecraft:oak_planks", null), "Nederlandse labels");
        ok(Memory.accepts("bouwblokken", "minecraft:bricks", Map.of("minecraft:bricks", 3)) && !Memory.accepts("bouwblokken", "minecraft:dirt", Map.of()), "onbekend label: wat er al in ligt");
        ok(!Memory.accepts("invoer", "minecraft:iron_ingot", null) && Memory.accepts("opslag", "minecraft:dirt", null), "vaste labels");
        m.label("o", 5, 6, 7, "iron storage");
        ok(m.labelled("o", "Iron Storage").size() == 1 && m.labelled("o", "gold storage").isEmpty(), "kisten vinden op label");
    }

    static void notes() throws Exception {
        var m = new Memory();
        m.note("in de kist bij de deur zitten mijn bouwblokken");
        m.note("In de kist bij de deur zitten mijn bouwblokken");
        m.note("gebruik nooit silk touch op netherrack");
        ok(m.notes().size() == 2, "uitleg onthouden zonder dubbele");
        ok(m.forgetNote(0) && m.notes().get(0).startsWith("gebruik nooit") && !m.forgetNote(5), "uitleg wissen per nummer");
        Path dir = Files.createTempDirectory("aispeler-uitleg");
        var f = dir.resolve("g.json");
        var w = Memory.read(f); w.note("de iron farm staat achter de berg"); Memory.write(f, w.toJson());
        ok(Memory.read(f).notes().contains("de iron farm staat achter de berg"), "uitleg blijft bewaard");
        ok(Planner.SYSTEM.contains("\"onthoud\"") && Planner.SYSTEM.contains("\"antwoord\""), "taalmodel kan uitleg onthouden en antwoorden");
    }

    static void store() {
        var ours = Set.of("minecraft:netherrack");
        double has = Skills.Store.score(150, Map.of("minecraft:netherrack", 64), ours, 1);
        double empty = Skills.Store.score(20, Map.of(), ours, 1);
        double unknown = Skills.Store.score(5, null, ours, 1);
        double other = Skills.Store.score(3, Map.of("minecraft:nether_bricks", 3000), ours, 1);
        ok(has < empty && empty < unknown, "kist met het item eerst, dan leeg, dan onbekend");
        ok(Double.isNaN(other) && Skills.Store.score(3, Map.of("minecraft:nether_bricks", 3000), ours, 2) > unknown, "kist met andere spullen alleen als het niet anders kan");
    }

    static void route() {
        ok(!Skills.useRoute(45, 160, true) && Skills.useRoute(200, 260, true), "vliegend: kort doel of grote omweg rechtstreeks");
        ok(Skills.useRoute(45, 160, false), "lopend: jouw route ook met omweg");
        var pts = new ArrayList<int[]>();
        for (int k = 0; k < 40; k++) pts.add(new int[]{k, 64, 0, 1});
        int i = Skills.pursue(pts, 0, 8.4, 64, 0.5, 3.5);
        ok(i > 8 && i <= 12, "route: vooruit naar het punt na het dichtstbijzijnde, niet terug naar het begin (" + i + ")");
        ok(Skills.pursue(pts, 20, 3.5, 64, 0.5, 3.5) >= 20, "route: nooit terug");
    }

    /** Alle vanilla-recepten uit het spel zelf, en plannen zoals bij Timons test (kist A en B, 19:43). */
    static void recipes() throws Exception {
        var rec = new HashMap<String, String>(); var tags = new HashMap<String, String>();
        try (var z = new java.util.zip.ZipFile(".cache/minecraft.jar")) {
            for (var e : Collections.list(z.entries())) {
                String n = e.getName();
                if (n.startsWith("data/minecraft/recipe/") && n.endsWith(".json")) rec.put(n, new String(z.getInputStream(e).readAllBytes()));
                else if (n.startsWith("data/minecraft/tags/item/") && n.endsWith(".json")) tags.put("minecraft:" + n.substring(25, n.length() - 5), new String(z.getInputStream(e).readAllBytes()));
            }
        }
        var all = Recipes.parse(rec, tags);
        ok(all.size() > 1000, "meer dan 1000 items te maken: " + all.size());
        ok(all.get("minecraft:barrel").getFirst().cells().get(0).contains("minecraft:oak_planks"), "tag #planks opgelost");
        ok(all.get("minecraft:iron_ingot").stream().anyMatch(r -> r.kind().equals(Recipes.SMELT)) && all.get("minecraft:iron_ingot").getFirst().kind().equals(Recipes.CRAFT), "ijzer: werkbank eerst, ook smelten");
        ok(all.get("minecraft:stone_bricks").stream().anyMatch(r -> r.kind().equals(Recipes.CUT)), "steenzaag");
        ok(all.get("minecraft:stone").stream().anyMatch(r -> r.kind().equals(Recipes.SMELT) && r.cells().get(0).contains("minecraft:cobblestone")), "steen uit keien smelten");
        ok(all.containsKey("minecraft:redstone_torch") && all.containsKey("minecraft:observer") && all.containsKey("minecraft:sticky_piston"), "redstone-onderdelen");
        var stp = Crafting.plan(Map.of("minecraft:stripped_dark_oak_wood", 3), new HashMap<>(Map.of("minecraft:dark_oak_log", 8)), all);
        ok(stp.missing().isEmpty() && stp.steps().stream().anyMatch(st -> st.recipe().kind().equals(Recipes.STRIP)), "stripped wood met een axe: " + stp);
        var strp = Crafting.plan(Map.of("minecraft:dispenser", 1), new HashMap<>(Map.of("minecraft:cobblestone", 7, "minecraft:redstone", 1, "minecraft:stick", 3, "minecraft:cobweb", 3)), all);
        ok(strp.missing().isEmpty(), "dispenser met string uit cobwebs: " + strp);
        var gc = Crafting.plan(Map.of("minecraft:gray_concrete", 8), new HashMap<>(Map.of("minecraft:sand", 4, "minecraft:gravel", 4, "minecraft:gray_dye", 1)), all);
        ok(gc.missing().isEmpty() && gc.steps().stream().anyMatch(st -> st.recipe().kind().equals(Recipes.WET)), "gray concrete uit powder en water: " + gc);
        var gd = Crafting.plan(Map.of("minecraft:gray_dye", 2), new HashMap<>(Map.of("minecraft:bone_meal", 4)), all);
        ok(gd.missing().keySet().stream().noneMatch(k -> k.contains("eyeblossom")), "gray dye niet via eyeblossom: " + gd);
        var bd = Crafting.plan(Map.of("minecraft:black_dye", 4), new HashMap<>(Map.of("minecraft:ink_sac", 10)), all);
        ok(bd.missing().isEmpty(), "black dye uit ink sac: " + bd);
        // Kist A + B uit de test van 19:43.
        var have = new HashMap<String, Integer>(Map.of("minecraft:oak_planks", 6, "minecraft:oak_slab", 6, "minecraft:iron_ingot", 213, "minecraft:stick", 5,
            "minecraft:redstone", 202, "minecraft:activator_rail", 5, "minecraft:cobblestone", 0, "minecraft:stone", 70, "minecraft:acacia_log", 3));
        var p = Crafting.plan(Map.of("minecraft:barrel", 1), have, all);
        ok(p.missing().isEmpty() && p.raw().getOrDefault("minecraft:oak_planks", 0) == 6 && p.raw().getOrDefault("minecraft:oak_slab", 0) == 2, "barrel uit planken en halve platen: " + p);
        p = Crafting.plan(Map.of("minecraft:activator_rail", 10), have, all);
        ok(p.missing().isEmpty() && p.raw().getOrDefault("minecraft:activator_rail", 0) == 5, "activator rail: 5 uit de kist, rest craften: " + p);
        p = Crafting.plan(Map.of("minecraft:stone_bricks", 8), Map.of("minecraft:cobblestone", 10), all);
        ok(p.missing().isEmpty() && p.steps().stream().anyMatch(s -> s.recipe().kind().equals(Recipes.SMELT)), "steenbakstenen via smelten: " + p.steps().stream().map(s -> s.recipe().kind() + ":" + s.recipe().result()).toList());
        p = Crafting.plan(Map.of("minecraft:cut_copper", 16), Map.of("minecraft:copper_ore", 22, "minecraft:coal", 64), all);
        ok(p.missing().getOrDefault("minecraft:raw_copper", 0) == 144 && p.missing().size() == 1, "te weinig copper ore: raw copper minen: " + p.missing());
        p = Crafting.plan(Map.of("minecraft:cut_copper", 16), Map.of("minecraft:copper_ore", 200, "minecraft:coal", 64), all);
        ok(p.missing().isEmpty(), "genoeg copper ore: gewoon smelten: " + p.missing());
        p = Crafting.plan(Map.of("minecraft:iron_ingot", 9), Map.of("minecraft:iron_block", 1, "minecraft:raw_iron", 20), all);
        ok(p.missing().isEmpty() && p.raw().containsKey("minecraft:iron_block") && p.steps().getFirst().recipe().kind().equals(Recipes.CRAFT), "ijzerblok openbreken in plaats van smelten: " + p.raw());
        // Alle maakbare items met een ruime basisvoorraad: geen fouten, en het meeste moet lukken.
        var base = new HashMap<String, Integer>();
        for (var id : List.of("oak_log", "cobblestone", "iron_block", "gold_block", "redstone_block", "diamond_block", "coal_block", "sand", "string", "leather", "slime_ball", "quartz_block",
                "glowstone", "obsidian", "white_wool", "clay_ball", "netherrack", "stone", "blackstone", "copper_block", "emerald_block", "lapis_block", "ender_pearl", "blaze_rod", "gunpowder", "feather", "flint"))
            base.put("minecraft:" + id, 100000);
        long t0 = System.nanoTime(); int okCount = 0;
        var fails = new TreeMap<String, Integer>();
        for (var item : all.keySet()) { var q = Crafting.plan(Map.of(item, 64), base, all); if (q.missing().isEmpty()) okCount++; else q.missing().keySet().forEach(k -> fails.merge(k, 1, Integer::sum)); }
        if (okCount <= 700) System.out.println("Ontbreekt het vaakst: " + fails.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(25).toList());
        long ms = (System.nanoTime() - t0) / 1_000_000;
        ok(okCount > 250 && ms < 20000, "alle recepten plannen: " + okCount + " van " + all.size() + " lukt, " + ms + " ms");
        var f = Stations.fuelFor(20, Map.of("minecraft:coal", 5, "minecraft:oak_planks", 64));
        ok(f != null && f.getKey().equals("minecraft:coal") && f.getValue() == 3, "brandstof: kolen voor 20 keer smelten");
        f = Stations.fuelFor(20, Map.of("minecraft:oak_planks", 64));
        ok(f != null && f.getKey().equals("minecraft:oak_planks") && f.getValue() == 14, "brandstof: planken als er geen kolen zijn");
        ok(Stations.fuelFor(5, Map.of("minecraft:dirt", 64)) == null, "geen brandstof");
        // Hele keten zonder werkbank/oven in de buurt: eerst werkbank, dan oven (uit keien), brandstof, dan het item.
        var pw = Gather.planWith("minecraft:stone_bricks", 16, false, Map.of("minecraft:oak_log", 10, "minecraft:cobblestone", 40, "minecraft:coal", 10), all, false, false, false);
        var kinds = pw.steps().stream().map(st -> st.recipe().result().replace("minecraft:", "")).toList();
        ok(pw.missing().isEmpty() && kinds.indexOf("crafting_table") >= 0 && kinds.indexOf("furnace") > kinds.indexOf("crafting_table") && kinds.indexOf("stone") > kinds.indexOf("furnace") && kinds.getLast().equals("stone_bricks")
            && pw.raw().getOrDefault("minecraft:coal", 0) >= 2, "werkbank → oven → steen → steenbakstenen, met kolen: " + kinds + " " + pw.raw());
        pw = Gather.planWith("minecraft:barrel", 3, false, Map.of("minecraft:oak_planks", 6, "minecraft:oak_slab", 6, "minecraft:spruce_log", 8), all, true, true, true);
        ok(pw.missing().isEmpty(), "3 barrels met planken uit een stam erbij: " + pw.missing());
        // Labels: algemeen, niet alleen sh1..sh5.
        var g1 = Plan.materials("verzamel de materialen van de kasteel schematic en doe ze in de kisten met label bouw");
        ok(!g1.shulkers() && g1.shulkerLabel().equals("bouw"), "kisten met label bouw: " + g1);
        ok(Plan.shulkerLabel("doe het in de grote kist").isEmpty() || !Plan.shulkerLabel("doe het in de grote kist").equals("grote kist"), "geen label uit 'de grote kist'");
        ok(Plan.shulkerLabel("verzamel alles en stop het in de shulkers genaamd redstone spul").equals("redstone spul"), "label met spatie");
        ok(Plan.shulkerLabel("doe ze in de vaten met label farm").equals("farm"), "vaten");
        ok(Memory.labelIn("bouw 2", "bouw 1 tot bouw 3") && !Memory.labelIn("bouw 4", "bouw 1 tot bouw 3"), "reeks met woord");
        ok(Memory.labelIn("gold", "iron, gold en redstone") && Memory.labelIn("redstone", "iron, gold en redstone") && !Memory.labelIn("copper", "iron, gold en redstone"), "lijst zonder nummers");
        ok(Memory.labelIn("A3", "a1 t/m a5") && Memory.labelIn("kist 10", "kist 8 tot 12"), "hoofdletters en reeks tot 12");
        p = Crafting.plan(Map.of("minecraft:hopper", 2), Map.of("minecraft:iron_block", 2, "minecraft:oak_log", 4), all);
        ok(p.missing().isEmpty(), "hopper: ijzerblok → staven, stam → planken → kist: " + p.missing());
        // 0.9.2: jouw smelter (labels), marge, zelf hout hakken en steen afgraven.
        ok(Memory.role("smelter invoer").equals("invoer") && Memory.role("smelter uitvoer").equals("uitvoer") && Memory.role("Iron Storage").equals("eigen")
            && Memory.role("invoer").equals("invoer") && Memory.role("opslag").equals("opslag") && Memory.role("input furnace").equals("invoer"), "eigen labels met invoer/uitvoer zijn machinekisten");
        ok(Memory.machineName("smelter invoer").equals("smelter") && Memory.machineName("Smelter Uitvoer").equals("smelter") && Memory.machineName("invoer").isEmpty(), "machinenaam uit het label");
        ok(!Memory.accepts("smelter invoer", "minecraft:raw_iron", Map.of("minecraft:raw_iron", 5)) && !Memory.accepts("smelter uitvoer", "minecraft:iron_ingot", Map.of("minecraft:iron_ingot", 5)), "opruimen niet in de smelterkisten");
        var mm = new Memory(); String ow = "minecraft:overworld";
        mm.label(ow, 0, 70, 0, "smelter invoer"); mm.label(ow, 0, 60, 0, "smelter uitvoer"); mm.label(ow, 100, 64, 0, "kelp invoer"); mm.label(ow, 3, 60, 0, "kelp uitvoer");
        var pairs = mm.labelledMachines(ow);
        ok(pairs.size() == 1 && pairs.getFirst()[4] == 60 && pairs.getFirst()[3] == 0, "smelter invoer hoort bij smelter uitvoer, niet bij kelp: " + pairs.size());
        ok(!mm.mayTake(new Memory.Chest(ow, 0, 70, 0, "", Map.of(), 0)) && mm.mayTake(new Memory.Chest(ow, 0, 60, 0, "", Map.of(), 0)), "uit de smelterinvoer pakt hij niets, uit de uitvoer wel");
        ok(Stations.margin(64) == 7 && Stations.margin(5) == 2 && Stations.margin(0) == 0, "marge voor de smelter");
        var sm1 = new Stations.Machine(null, null, "smelter", "smelter");
        ok(sm1.smelts("minecraft:cobblestone") && new Stations.Machine(null, null, "hoogoven", "").smelts("minecraft:raw_iron") && !new Stations.Machine(null, null, "hoogoven", "").smelts("minecraft:cobblestone"), "wat de machine kan smelten");
        ok(sm1.smelts("minecraft:quartz_block") && !sm1.smelts("minecraft:powered_rail") && !sm1.smelts("minecraft:diamond_pickaxe"), "geen niet-smeltbare items in de smelter");
        pw = Gather.planWith("minecraft:stone", 64, false, Map.of("minecraft:cobblestone", 64), all, true, true, true, true);
        ok(pw.missing().isEmpty() && !pw.raw().containsKey("minecraft:coal") && pw.raw().size() == 1, "met jouw smelter geen brandstof nodig: " + pw.raw());
        ok("minecraft:birch_log".equals(Resources.blockFor("minecraft:birch_log")) && "minecraft:stone".equals(Resources.blockFor("minecraft:cobblestone"))
            && "minecraft:andesite".equals(Resources.blockFor("minecraft:andesite")) && Resources.blockFor("minecraft:iron_ingot") == null && Resources.blockFor("minecraft:stripped_oak_log") == null
            && Resources.per("minecraft:clay_ball") == 4, "wat hij zelf kan halen");
        ok("minecraft:sheep".equals(Resources.blockFor("minecraft:white_wool")) && "white".equals(Sheep.color("minecraft:white_wool")) && Sheep.color("minecraft:string") == null, "wool: wilde schapen scheren");
        ok("minecraft:nether_quartz_ore".equals(Resources.blockFor("minecraft:quartz")) && Resources.NETHER.contains(Resources.blockFor("minecraft:quartz"))
            && !Resources.NETHER.contains(Resources.blockFor("minecraft:andesite")), "quartz haalt hij uit de nether");
        {   // Kaart: een muur in de weg, de vliegroute gaat eromheen.
            long[] so = new long[64];
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) { int i = (y << 8) | (z << 4) | 8; so[i >> 6] |= 1L << (i & 63); }
            WorldMap.map("test:muur").put(WorldMap.key(0, 0, 0), new WorldMap.Section(so, new long[64]));
            int[] a = { 2, 4, 8 }, b = { 14, 4, 8 };
            var r = WorldMap.plan("test:muur", a, b, 50_000, -64, 200);
            boolean ok = r != null && !WorldMap.clear("test:muur", a, b);
            var prev = a; if (r != null) for (var q : r) { ok &= WorldMap.clear("test:muur", prev, q); prev = q; }
            ok(ok, "vliegroute om een muur heen op de kaart: " + (r == null ? null : r.stream().map(java.util.Arrays::toString).toList()));
        }
        {   // Kaart: een lavafall naast de lijn (één blok ernaast) telt als niet vrij; de route houdt afstand.
            long[] dan = new long[64];
            for (int y = 0; y < 16; y++) { int i = (y << 8) | (7 << 4) | 8; dan[i >> 6] |= 1L << (i & 63); }
            WorldMap.map("test:lava").put(WorldMap.key(0, 0, 0), new WorldMap.Section(new long[64], dan));
            for (int sx = -1; sx <= 1; sx++) for (int sy = -1; sy <= 1; sy++) for (int sz = -1; sz <= 1; sz++)
                if (sx != 0 || sy != 0 || sz != 0) WorldMap.map("test:lava").put(WorldMap.key(sx, sy, sz), WorldMap.Section.AIR);
            int[] a = { 2, 4, 8 }, b = { 14, 4, 8 };
            // Stromende lava: elk blok dat erbij komt of verdwijnt staat meteen op de kaart; een onbekend stuk blijft onbekend.
            WorldMap.map("test:stroom").put(WorldMap.key(0, 0, 0), WorldMap.Section.AIR);
            boolean before = WorldMap.clear("test:stroom", new int[] { 2, 4, 4 }, new int[] { 13, 4, 4 });
            WorldMap.set("test:stroom", 8, 4, 4, 2); WorldMap.set("test:stroom", 3, 9, 3, 5); WorldMap.set("test:stroom", 40, 4, 4, 2);
            ok(before && WorldMap.danger("test:stroom", 8, 4, 4) && !WorldMap.clear("test:stroom", new int[] { 2, 4, 4 }, new int[] { 13, 4, 4 })
                && WorldMap.solid("test:stroom", 3, 9, 3) && WorldMap.water("test:stroom", 3, 9, 3) && WorldMap.solid("test:stroom", 40, 4, 4) == null && !WorldMap.Section.AIR.danger(4 << 8 | 4 << 4 | 8), "nieuwe stroming staat meteen op de kaart");
            WorldMap.set("test:stroom", 8, 4, 4, 0);
            ok(WorldMap.clear("test:stroom", new int[] { 2, 4, 4 }, new int[] { 13, 4, 4 }), "weggestroomde lava gaat van de kaart");
            {   // Lavameer: 5 blocks erboven is vrij in één stuk, 4 niet; van laag bij de lava plant hij omhoog.
                long[] vol = new long[64]; java.util.Arrays.fill(vol, 0, 4, -1L); // alleen y 0
                for (int sx = -1; sx <= 8; sx++) for (int sz = -2; sz <= 2; sz++) for (int sy = 0; sy <= 2; sy++) WorldMap.map("test:meer").put(WorldMap.key(sx, sy, sz), sy == 0 ? new WorldMap.Section(new long[64], vol) : WorldMap.Section.AIR);
                int[] l = { 0, 6, 0 }, k = { 100, 6, 0 };
                ok(WorldMap.clear("test:meer", l, k) && !WorldMap.clear("test:meer", new int[] { 0, 5, 0 }, new int[] { 100, 5, 0 }) && !WorldMap.hot("test:meer", 0, 6, 0) && WorldMap.hot("test:meer", 0, 5, 0), "5 blocks boven lava mag");
                var pl = WorldMap.plan("test:meer", new int[] { 0, 20, 0 }, new int[] { 100, 20, 0 }, 50_000, 0, 46);
                ok(pl != null && pl.size() == 1, "één vlucht over een lavameer: " + (pl == null ? null : pl.size()));
                var lo = WorldMap.plan("test:meer", new int[] { 0, 3, 0 }, new int[] { 100, 20, 0 }, 50_000, 0, 46);
                ok(lo != null && lo.getLast()[0] == 100 && lo.stream().allMatch(q -> q[0] < 8 || q[1] >= 6), "van laag boven lava eerst omhoog: " + (lo == null ? null : lo.stream().map(java.util.Arrays::toString).toList()));
            }
            ok(!Skills.Whereabouts.jumped(1.5, .6) && !Skills.Whereabouts.jumped(3, 1.2) && Skills.Whereabouts.jumped(8, 1.2) && Skills.Whereabouts.jumped(2.5, 0), "teruggezet door de server herkennen");
            {   // Uit de lava: het dichtste land waar ik echt kan komen, om een muur heen, liever niet vlak naast lava.
                java.util.function.Predicate<int[]> vrij = q -> q[1] >= 0 && q[1] < 20 && !(q[0] == 2 && q[2] < 3);
                var sh = WorldMap.shore(new int[] { 0, 1, 0 }, vrij, q -> q[0] == 4 && q[1] == 2 ? 1 : q[0] == 6 && q[1] == 2 ? 2 : 0, 40, 40_000);
                ok(sh != null && sh.getLast()[0] == 6 && sh.stream().allMatch(vrij) && sh.stream().anyMatch(q -> q[0] == 2 && q[2] >= 3), "uit de lava naar het dichtstbijzijnde veilige land");
                var rand = WorldMap.shore(new int[] { 0, 1, 0 }, vrij, q -> q[0] == -3 ? 1 : 0, 10, 40_000);
                ok(rand != null && rand.getLast()[0] == -3 && WorldMap.shore(new int[] { 0, 1, 0 }, vrij, q -> 0, 10, 40_000) == null, "alleen land naast lava: dan dat; geen land: null");
            }
            ok(WorldMap.dimOf("minecraft_the_nether.bin.gz").equals("minecraft:the_nether") && WorldMap.dimOf("minecraft_overworld.bin.gz").equals("minecraft:overworld"), "de kaart van de nether wordt teruggevonden na een herstart");
            {   // De lijn volgen: hoogte hoort bij hoe ver ik vooruit ben; het stuurpunt ligt iets verder en nooit voorbij het eind.
                double[] la = { 0, 10, 0 }, lb = { 10, 20, 0 };
                var g = Skills.Fly.onLine(la, lb, new double[] { 5, 10, 1 }, 2);
                var e = Skills.Fly.onLine(la, lb, new double[] { 9.9, 20, 0 }, 5);
                var up = Skills.Fly.onLine(new double[] { 0, 0, 0 }, new double[] { 0, 8, 0 }, new double[] { 0, 4, 0 }, 2);
                ok(Math.abs(g[1] - 15) < 1e-6 && Math.abs(g[2]) < 1e-6 && g[3] > 6 && g[4] > 16 && e[3] == 10 && e[4] == 20 && Math.abs(up[1] - 4) < 1e-6 && Math.abs(up[4] - 6) < 1e-6, "vliegen langs de lijn");
                // Onder een plafond met een rand: de route houdt mijn hele lengte vrij.
                long[] dak = new long[64]; for (int y = 6; y < 10; y++) for (int z = 0; z < 16; z++) for (int x = 6; x < 10; x++) { int i = y << 8 | z << 4 | x; dak[i >> 6] |= 1L << (i & 63); }
                WorldMap.map("test:dak").put(WorldMap.key(0, 0, 0), new WorldMap.Section(dak, new long[64]));
                ok(!WorldMap.clear("test:dak", new int[] { 2, 5, 8 }, new int[] { 14, 5, 8 }) && WorldMap.clear("test:dak", new int[] { 2, 4, 8 }, new int[] { 14, 4, 8 }) && WorldMap.clear("test:dak", new int[] { 2, 10, 8 }, new int[] { 14, 10, 8 }), "onder en over een dakrand met mijn hele lengte");
            }
            ok(Skills.FlyRoute.acrossRoof("minecraft:the_nether", 100, 129) && !Skills.FlyRoute.acrossRoof("minecraft:the_nether", 130, 129) && !Skills.FlyRoute.acrossRoof("minecraft:overworld", 100, 129), "niet door het dak van de nether");
            {   // Gangstappen samen: recht 3, trap 2, bocht niet.
                var pt = List.of(new int[][] { { 0, 0, 0 }, { 1, 0, 0 }, { 2, 0, 0 }, { 3, 0, 0 }, { 4, 0, 0 }, { 4, 0, 1 }, { 4, -1, 2 }, { 4, -2, 3 }, { 4, -3, 4 } });
                ok(Resources.Dig.batchEnd(pt, 1, 3) == 3 && Resources.Dig.batchEnd(pt, 4, 3) == 4 && Resources.Dig.batchEnd(pt, 5, 3) == 5 && Resources.Dig.batchEnd(pt, 6, 3) == 7 && Resources.Dig.batchEnd(pt, 8, 3) == 8 && Resources.Dig.batchEnd(pt, 1, 1) == 1, "gangstappen samen hakken");
            }
            // Een bos van 400 blocks lang: een route binnen een seconde, en nergens door een stam.
            for (int sx = -3; sx < 28; sx++) for (int sz = -6; sz <= 6; sz++) for (int sy = 0; sy < 3; sy++) {
                long[] w = new long[64]; var pr = new Random(sx * 31L + sz * 977L);
                for (int k = 0; k < 5; k++) { int px = pr.nextInt(16), pz = pr.nextInt(16); for (int y = 0; y < 16; y++) { int idx = (y << 8) | (pz << 4) | px; w[idx >> 6] |= 1L << (idx & 63); } }
                WorldMap.map("test:bos").put(WorldMap.key(sx, sy, sz), new WorldMap.Section(w, new long[64]));
            }
            long bt = System.nanoTime(); int[] fa = { 0, 20, 0 }, fb = { 400, 20, 10 }; var fr = WorldMap.plan("test:bos", fa, fb, 150_000, 0, 46); long bms = (System.nanoTime() - bt) / 1_000_000;
            boolean fok = fr != null && bms < 1000; var fp = fa; if (fr != null) for (var q : fr) { if (fp != fa) fok &= WorldMap.clear("test:bos", fp, q); fp = q; }
            System.out.println("route door het bos: " + (fr == null ? "geen" : fr.size() + " stukken tot x " + fr.getLast()[0]) + " in " + bms + " ms");
            ok(fok, "route door een bos binnen 1 seconde");
            // Dichtbij, blok voor blok: om een muur heen, en geen route als alles dicht is.
            var nr = WorldMap.near(new int[] { 0, 5, 0 }, new int[] { 6, 5, 0 }, q -> q[0] != 3 || q[2] == 4, q -> false, 15_000);
            ok(nr != null && nr.getLast()[0] == 6 && nr.stream().anyMatch(q -> q[2] == 4) && WorldMap.near(new int[] { 0, 5, 0 }, new int[] { 6, 5, 0 }, q -> q[0] != 3, q -> false, 5_000) == null, "korte vliegroute om een muur");
            var r = WorldMap.plan("test:lava", a, b, 50_000, -64, 200);
            boolean ok = !WorldMap.clear("test:lava", a, b) && r != null;
            var prev = a; if (r != null) for (var q : r) { ok &= WorldMap.clear("test:lava", prev, q); prev = q; }
            ok(ok, "vliegroute houdt een blok afstand van een lavafall: " + (r == null ? null : r.stream().map(java.util.Arrays::toString).toList()));
        }
        p = Crafting.plan(Map.of("minecraft:netherite_ingot", 1), Map.of("minecraft:gold_ingot", 4), all);
        ok(p.missing().containsKey("minecraft:ancient_debris") && "minecraft:ancient_debris".equals(Resources.blockFor("minecraft:ancient_debris")), "netherite ingot: mist ancient debris (die gaat hij halen): " + p.missing() + " " + p.steps());
        boolean noFire = Gear.WANT.values().stream().flatMap(List::stream).noneMatch(w -> "minecraft:fire_aspect".equals(w[0]));
        ok(noFire && Gear.WANT.get("minecraft:diamond_shovel").size() == 2 && Gear.WANT.containsKey("minecraft:diamond_sword"), "extra enchants: shovel krijgt efficiency en unbreaking, nooit fire aspect");
        for (var g : new Object[][] {
                { "maak 2 extra armor sets", 2, true, false, true }, { "Maak wat extra armor sets", 2, true, false, true }, { "maak een extra armor set", 1, true, false, true },
                { "ik ben dood, maak mijn gear opnieuw", 1, true, true, false }, { "gear", 1, true, true, false }, { "kan je 3 netherite sets maken?", 3, true, true, true },
                { "maak nog een full netherite set", 1, true, true, true }, { "maak nieuwe netherite tools", 1, false, true, false } }) {
            var o = Plan.gearOrder((String) g[0]);
            ok(o != null && o.aantal() == (Integer) g[1] && o.armor() == (Boolean) g[2] && o.tools() == (Boolean) g[3] && o.extra() == (Boolean) g[4], "gear-opdracht herkend: " + g[0] + " -> " + o);
        }
        for (var no : List.of("craft alle items van deze schematic", "maak een kist voor mijn gear", "netherite", "diamond set", "haal mijn gear uit de kist", "maak 64 chests", "ja", "2"))
            ok(Plan.gearOrder(no) == null, "geen gear-opdracht: " + no);
        ok(new Plan.Mijn("diamond", 20).equals(Plan.mineOrder("mine 20 diamonds")) && new Plan.Mijn("lapis_lazuli", 64).equals(Plan.mineOrder("ga lapis minen")) && Plan.mineOrder("mine dit gebied") == null
            && Plan.mineOrder("maak 2 diamond blocks") == null, "mijnopdracht voor diamonds en lapis: " + Plan.mineOrder("mine 20 diamonds") + " " + Plan.mineOrder("ga lapis minen"));
        ok(!Resources.Deep.fresh(50, 50, List.of(new int[] { 0, 0 })) && Resources.Deep.fresh(130, 0, List.of(new int[] { 0, 0 })), "een lege mijnplek sla ik over, 130 blokken verder niet");
        ok(Brain.fullInfo("Mijn inventaris is te vol om te craften.") && Brain.fullInfo("Geen diamond gevonden. mijn inventaris is vol") && Brain.fullInfo("Te weinig plek in mijn inventaris om kist") && !Brain.fullInfo("De kist is vol") && !Brain.fullInfo(null), "mislukt door een volle tas herkennen");
        ok(Brain.cheap("minecraft:cobblestone") && Brain.cheap("minecraft:oak_leaves") && !Brain.cheap("minecraft:diamond") && !Brain.cheap("minecraft:iron_ingot") && !Brain.cheap("minecraft:sandstone") && !Brain.cheap("minecraft:enchanted_book"), "in uiterste nood alleen goedkoop spul weg");
        ok(Brain.reserve("minecraft:chest", 2) && !Brain.reserve("minecraft:chest", 64) && !Brain.reserve("minecraft:barrel", 2), "twee chests blijven als reserve in de tas");
        ok(Brain.blocksFit(2) == 0 && Brain.blocksFit(12) == 64 && Brain.blocksFit(6) == 21, "iron blocks: alleen wat als ingots in de tas past");
        ok(GearSet.bulk("minecraft:iron_ingot") && !GearSet.bulk("minecraft:diamond") && !GearSet.bulk("minecraft:netherite_upgrade_smithing_template"), "iron mag terug in de kist, diamonds en templates blijven bij me");
        ok(Resources.Deep.clearStep(12, 8, false, false) == 0 && Resources.Deep.clearStep(0, 8, false, false) == 1 && Resources.Deep.clearStep(5, 1, true, false) == 2 && Resources.Deep.clearStep(0, 0, false, false) == 2
            && Resources.Deep.clearStep(4, 1, true, true) == 0 && Resources.Deep.clearStep(1, 1, true, true) == 3, "volle tas voor het minen: puin weg, dan thuis wegleggen, dan pas opgeven");
        ok(GearSet.partial(1, false, 8) && !GearSet.partial(0, false, 8) && !GearSet.partial(3, true, 8) && !GearSet.partial(2, false, 0), "eigen gear: na een ronde zonder winst alvast naar netherite wat klaar is, een set voor timon nooit half");
        ok(Brain.waitFull(0) == 10 && Brain.waitFull(3) == 80 && Brain.waitFull(50) == 300, "volle tas: steeds langer wachten, hooguit 5 minuten");
        { var kisten = List.of(new int[] { 0, 0 }, new int[] { 150, 0 }); var sp = Resources.Deep.spots(0, 0, kisten);
          ok(!sp.isEmpty() && sp.stream().allMatch(q -> kisten.stream().allMatch(k -> Math.hypot(k[0] - q[0], k[1] - q[1]) >= Resources.Deep.AWAY)), "mijnplekken ver van de base: " + sp.size()); }
        ok(Resources.Dig.elsewhere(66, 24, 0, 0) && Resources.Dig.elsewhere(66, 24, 3, 4) && !Resources.Dig.elsewhere(66, 24, 24, 0) && !Resources.Dig.elsewhere(15, 24, 0, 0) && !Resources.Dig.elsewhere(66, 24, 0, 5),
            "ancient debris: kan er bij het portaal geen gang beginnen, dan een andere beginplek; vanuit een gang nooit");
        { var gang = new java.util.ArrayList<int[]>(); for (int i = 0; i <= 24; i++) gang.add(new int[] { 0, 15, i });
          var opzij = new java.util.ArrayList<int[]>(); for (int i = 0; i <= 24; i++) opzij.add(new int[] { i, 15, 24 });
          ok(Resources.Dig.freshAt(gang, List.of()) == 25 && Resources.Dig.freshAt(gang, gang) == 0 && Resources.Dig.freshAt(opzij, gang) == 18, "een gang waar ik al liep telt niet als nieuw, een zijgang wel"); }
        ok(Skills.Repair.work(true, 20) && !Skills.Repair.work(true, 9) && !Skills.Repair.work(false, 20), "tijdens repareren in de xp farm niet verdedigen, behalve met weinig levens");
        ok(!Skills.Repair.stale(100_000, 0) && Skills.Repair.stale(200_000, 0), "na 3 minuten zonder minder slijtage stopt het repareren");
        ok(Resources.Dig.tries("minecraft:ancient_debris") == 2 && Resources.Dig.tries("minecraft:diamond_ore") == 4, "ancient debris: na 2 mislukte gangen het volgende stuk");
        ok(Stations.fuelValue("minecraft:warped_stem") == 0 && Stations.fuelValue("minecraft:crimson_planks") == 0 && Stations.fuelValue("minecraft:oak_log") == 1.5, "hout uit de nether is geen brandstof");
        ok(!Stations.Smelt.stalled(20_000, 0) && Stations.Smelt.stalled(31_000, 0) && !Stations.Smelt.stalled(45_000, 1) && Stations.Smelt.stalled(61_000, 1), "stille oven: na 30 s opnieuw openen, na 60 s leeghalen");
        ok(Resources.Dig.startCost(60, 35) < Resources.Dig.startCost(20, 66), "een lagere beginplek is meer waard dan een dichtbije");
        ok(Resources.own("minecraft:ancient_debris") && Resources.own("minecraft:diamond") && !Resources.own("minecraft:quartz"), "mijnreis voor gear mag ook met zelf graven uit, quartz niet");
        ok(Resources.deep("minecraft:diamond") && Resources.deep("minecraft:lapis_lazuli") && !Resources.deep("minecraft:quartz"), "diamonds en lapis zitten diep");
        p = Crafting.plan(Map.of("minecraft:diamond_helmet", 1), Map.of(), all);
        ok(p.missing().equals(Map.of("minecraft:diamond", 5)), "diamond helmet zonder diamonds mist 5 diamonds: " + p.missing());
        p = Crafting.plan(Map.of("minecraft:diamond_helmet", 1), Map.of("minecraft:diamond_block", 1), all);
        ok(p.missing().isEmpty(), "diamond helmet uit een diamond block: " + p.missing());
        ok(GearSet.pieces(true, false).size() == 4 && GearSet.pieces(true, true).size() == 9 && GearSet.pieces(true, false).stream().mapToInt(GearSet::diamonds).sum() == 24, "armor set: 4 stukken, 24 diamonds");
        ok(Gear.base("minecraft:netherite_helmet").equals("minecraft:diamond_helmet") && GearSet.minutes(95 * 60_000L).equals("1 uur 35 min"), "netherite telt als hetzelfde stuk, tijd in uren en minuten");
        { var r = GearSet.DupTemplate.recipe(all.get(GearSet.TEMPLATE)); var ch = r == null ? List.<String>of() : GearSet.DupTemplate.chosen(r);
          ok(r != null && r.count() == 2 && Collections.frequency(ch, GearSet.DIAMOND) == 7 && Collections.frequency(ch, GearSet.TEMPLATE) == 1 && Collections.frequency(ch, "minecraft:netherrack") == 1, "template verdubbelen: 7 diamonds, 1 netherrack, 1 template geeft er 2: " + ch); }
        ok(!Gear.Books.OK.get("sword").contains("minecraft:fire_aspect") && !Gear.Books.OK.get("sword").contains("minecraft:knockback") && Gear.Books.OK.get("boots").contains("minecraft:feather_falling")
            && Gear.Books.gain("chestplate", Map.of("minecraft:fire_protection", 4), Map.of("minecraft:protection", 4)) == 0, "books: nooit fire aspect of knockback op het sword, protection levert niets op bij fire protection");
        ok(Gear.donorGain("boots", Map.of("minecraft:protection", 4), Map.of("minecraft:feather_falling", 4, "minecraft:unbreaking", 3), Map.of("minecraft:feather_falling", 4, "minecraft:unbreaking", 3, "minecraft:depth_strider", 3)) == 7
            && Gear.donorGain("pickaxe", Map.of("minecraft:efficiency", 4), Map.of("minecraft:efficiency", 4), Map.of("minecraft:efficiency", 5)) == 1
            && Gear.donorGain("sword", Map.of("minecraft:sharpness", 4), Map.of("minecraft:looting", 3, "minecraft:fire_aspect", 2), Map.of("minecraft:looting", 3)) == -1
            && Gear.donorGain("leggings", Map.of("minecraft:protection", 4), Map.of("minecraft:fire_protection", 4), Map.of("minecraft:unbreaking", 3)) == 0
            && Gear.donorGain("leggings", Map.of("minecraft:unbreaking", 3), Map.of("minecraft:fire_protection", 4), Map.of("minecraft:protection", 4)) == -1, "reservestuk: alleen combineren als het een gewenste enchant oplevert en niets ongewensts");
        ok(Gear.bad(Map.of("minecraft:sharpness", 4, "minecraft:knockback", 2)) && Gear.bad(Map.of("minecraft:fire_aspect", 1)) && !Gear.bad(Map.of("minecraft:sharpness", 5, "minecraft:looting", 3))
            && Gear.donorGain("sword", Map.of("minecraft:sharpness", 4), Map.of("minecraft:looting", 3, "minecraft:knockback", 1), Map.of("minecraft:looting", 3)) == -1, "nooit knockback of fire aspect op het sword, ook niet via een reservestuk");
        ok(Gear.lacks("boots", Map.of("minecraft:protection", 4, "minecraft:unbreaking", 3, "minecraft:feather_falling", 4)).equals(List.of("depth strider 3"))
            && Gear.lacks("chestplate", Map.of("minecraft:fire_protection", 4, "minecraft:unbreaking", 3)).equals(List.of("protection 4"))
            && Gear.lacks("chestplate", Map.of("minecraft:protection", 4, "minecraft:unbreaking", 3)).isEmpty() && Gear.bad(Map.of("minecraft:thorns", 2))
            && Gear.completes(Map.of("minecraft:protection", 3), Map.of("minecraft:protection", 3), Map.of("minecraft:protection", 4)) && !Gear.completes(Map.of(), Map.of("minecraft:depth_strider", 2), Map.of("minecraft:depth_strider", 3)),
            "een stuk is pas klaar met alle gevraagde enchants");
        ok(Gear.blocked("chestplate", Map.of("minecraft:fire_protection", 4)) && !Gear.blocked("chestplate", Map.of("minecraft:unbreaking", 3)) && Gear.value("boots", Map.of("minecraft:protection", 4)) == 40, "fire protection blokkeert protection: opnieuw enchanten");
        ok(Gear.Books.KEEP.contains("minecraft:sharpness") && Gear.Books.KEEP.contains("minecraft:feather_falling") && !Gear.Books.KEEP.contains("minecraft:fire_aspect"),
            "books: sharpness en feather falling bewaren om samen te voegen, fire aspect niet");
        ok(Gather.notMaterial("minecraft:wither_skeleton_spawn_egg") && Gather.notMaterial("minecraft:soul_fire") && !Gather.notMaterial("minecraft:fire_charge") && !Gather.notMaterial("minecraft:nether_bricks"),
            "schematic: spawn eggs en vuur zijn geen materiaal");
        ok(Plan.materials("verzamel de materialen van de schematic Pumpkin_Dispensing_Variant en doe ze in shulkerboxen in de kist materials").naam().equals("Pumpkin_Dispensing_Variant"),
            "schematic: 'van de schematic NAAM' geeft de naam, niet 'de'");
        ok(Gear.Books.applies("axe", "minecraft:sharpness") && !Gear.Books.applies("pickaxe", "minecraft:sharpness") && Gear.Books.applies("sword", "minecraft:fire_aspect")
            && Gear.Books.conflicts(java.util.Map.of("minecraft:fire_protection", 4), "minecraft:protection") && !Gear.Books.conflicts(java.util.Map.of("minecraft:unbreaking", 3), "minecraft:protection"),
            "books: sharpness past op de axe, niet op de pickaxe; protection botst met fire protection");
        p = Crafting.plan(Map.of("minecraft:flint_and_steel", 1), Map.of("minecraft:iron_ingot", 1, "minecraft:flint", 1), all);
        ok(p.missing().isEmpty() && !p.steps().isEmpty(), "flint and steel van iron ingot en flint: " + p.missing());
        ok(Skills.silkNeeded("minecraft:packed_ice") && Skills.silkNeeded("ice") && !Skills.silkNeeded("minecraft:nether_quartz_ore")
            && "minecraft:packed_ice".equals(Resources.blockFor("minecraft:packed_ice")), "ice alleen met silk touch, quartz ore juist zonder");
        p = Crafting.plan(Map.of("minecraft:birch_slab", 12), Map.of(), all);
        ok(p.missing().containsKey("minecraft:birch_log") && Resources.log("minecraft:birch_log"), "berken spullen zonder berkenhout: hij mist berkenstammen (die gaat hij hakken): " + p.missing());
        p = Crafting.plan(Map.of("minecraft:polished_andesite", 8), Map.of(), all);
        // 0.9.3: shulkers met een eigen nummer.
        var all2 = new LinkedHashMap<String, Shulkers.Rec>(); Shulkers.counter = 0;
        String red = "red_shulker_box|stone=64", redDirt = "red_shulker_box|dirt=5", blue = "blue_shulker_box|sand=3", redEmpty = "red_shulker_box";
        var k1 = Shulkers.observe(all2, "kist", ow, 1, 2, 3, List.of(red, red, blue, redEmpty), 1);
        ok(k1.size() == 3 && all2.keySet().equals(Set.of("1", "2", "3")), "gebruikte shulkers in een kist krijgen nummers 1, 2, 3; de lege niet: " + all2.keySet());
        Shulkers.observe(all2, "kist", ow, 1, 2, 3, List.of(red, blue), 2);
        var inv = Shulkers.observe(all2, "inventaris", ow, 0, 0, 0, List.of(red), 3);
        ok(inv.size() == 1 && all2.values().stream().filter(r -> r.plek().equals("inventaris")).count() == 1 && all2.size() == 3, "uit de kist gepakt: dezelfde shulker in je inventaris, geen nieuwe");
        var placed = Shulkers.observe(all2, "neergezet", ow, 5, 64, 5, List.of(red), 4);
        Shulkers.observe(all2, "inventaris", ow, 0, 0, 0, List.of(), 5);
        var filled = Shulkers.observe(all2, "neergezet", ow, 5, 64, 5, List.of(redDirt), 6);
        ok(placed.getFirst().id().equals(inv.getFirst().id()) && filled.getFirst().id().equals(placed.getFirst().id()) && all2.size() == 3, "neergezet en gevuld: nog steeds hetzelfde nummer");
        var emptied = Shulkers.observe(all2, "neergezet", ow, 5, 64, 5, List.of(redEmpty), 7);
        ok(emptied.size() == 1 && emptied.getFirst().id().equals(placed.getFirst().id()), "leeggehaald op dezelfde plek: houdt zijn nummer");
        ok(!inv.getFirst().zeker() || all2.values().stream().anyMatch(r -> !r.zeker()), "twee gelijke: onzeker");
        Shulkers.rename(all2, "3", "pumpkin");
        var newEmpty = Shulkers.observe(all2, "neergezet", ow, 8, 64, 8, List.of(redEmpty), 8);
        ok(newEmpty.isEmpty(), "een nieuwe lege shulker krijgt geen ID (ook al is er een lege rode met een nummer)");
        var newFilled = Shulkers.observe(all2, "neergezet", ow, 8, 64, 8, List.of("red_shulker_box|oak_log=12"), 9);
        ok(newFilled.size() == 1 && newFilled.getFirst().id().equals("4"), "pas als er iets in gaat: een nieuw nummer (4, want 3 komt niet terug): " + newFilled);
        boolean dup = false; try { Shulkers.rename(all2, "4", "pumpkin"); } catch (IllegalArgumentException e) { dup = true; }
        ok(dup, "een ID kan niet dubbel");
        var sm3 = new Memory(); sm3.shulkerLabel(redEmpty, "sh1", null);
        ok(sm3.observeShulkers("neergezet", ow, 1, 1, 1, List.of(redEmpty)).isEmpty() && sm3.shulkers().isEmpty(), "oud label sh1 op een lege rode geeft een nieuwe lege geen ID");
        var gotx = sm3.observeShulkers("neergezet", ow, 1, 1, 1, List.of(redDirt));
        ok(gotx.size() == 1 && Shulkers.auto(gotx.getFirst().id()), "en met items erin een nummer, niet sh1: " + gotx);
        var mig = Memory.fromJson("{\"versie\":1,\"shulkers\":{\"sh1\":{\"id\":\"sh1\",\"kleur\":\"red\",\"print\":\"red_shulker_box\",\"plek\":\"inventaris\",\"dim\":\"\",\"x\":0,\"y\":0,\"z\":0,\"zeker\":true,\"gezien\":1},\"7\":{\"id\":\"7\",\"kleur\":\"red\",\"print\":\"red_shulker_box|dirt\u003d5\",\"plek\":\"inventaris\",\"dim\":\"\",\"x\":0,\"y\":0,\"z\":0,\"zeker\":true,\"gezien\":1}},\"shulkerLabels\":{\"red_shulker_box\":\"sh1\"},\"shulkerTeller\":7}");
        ok(mig.shulkers().keySet().equals(Set.of("7")) && mig.shulkerLabel(redEmpty) == null, "opruimen: lege sh1 weg, shulker 7 met inhoud blijft: " + mig.shulkers().keySet());
        var dst = Plan.destination("craft 64 chests en doe ze in shulker sh1");
        ok(dst != null && dst.shulkers() && dst.label().equals("sh1"), "bestemming: in shulker sh1 " + dst);
        var dst2 = Plan.destination("haal 32 iron ingots en stop ze in een shulker");
        ok(dst2 != null && dst2.shulkers() && dst2.label().isEmpty(), "bestemming: in een shulker " + dst2);
        ok(Plan.destination("craft 64 chests") == null && Plan.destination("verzamel alles voor de pumpkin schematic en doe ze in shulker sh1") == null, "geen bestemming zonder 'in shulker', en schematic doet het zelf");
        var wd = Plan.withDestination(new Plan(List.of(new Plan.Maak("chest", 64)), "", null), "craft 64 chests en doe ze in shulker sh1");
        ok(wd.steps().size() == 2 && wd.steps().get(1) instanceof Plan.Wegleggen w && w.items().equals(Map.of("chest", 64)) && w.label().equals("sh1"), "craft + wegleggen in sh1: " + wd.steps());
        var wd2 = Plan.withDestination(new Plan(List.of(new Plan.Pak("oak_log", 10), new Plan.Maak("stick", 8)), "", null), "haal hout, maak sticks en doe ze in shulker 5 tot 7");
        ok(wd2.steps().getLast() instanceof Plan.Wegleggen w2 && w2.label().equals("5 tot 7") && w2.items().size() == 2, "ook na halen: " + wd2.steps());
        String[][] zinnen = {
            {"haal en craft al deze items van deze schematic met de naam pumpkin stop alles in shulkerboxes en stop alle shulker boxes in de kist met tag opslag2", "pumpkin", "", "opslag2"},
            {"verzamel alle materialen voor de Pumpkin_Dispensing_Variant schematic, doe ze in shulker boxes en leg de shulkers in de kist met label bouw", "Pumpkin_Dispensing_Variant", "", "bouw"},
            {"craft alle items van schematic farm in shulkers en zet ze daarna in kist schematics", "farm", "", "schematics"},
            {"verzamel de materialen van de pumpkin schematic in shulker 5 tot 11", "pumpkin", "5 tot 11", ""},
            {"verzamel de materialen van de pumpkin schematic in shulker 7 en stop de shulkers in de kist genaamd bouw", "pumpkin", "7", "bouw"},
            {"verzamel de materialen van de pumpkin schematic en doe ze in shulkerboxen", "pumpkin", "", ""},
            {"haal en craft al deze items van deze schemetic met de naam Pumpkin_Dispensing_Variant stop alles in shulkerboxes en stop alle shulker boxes in de kist met tag schematics", "Pumpkin_Dispensing_Variant", "", "schematics"},
            {"verzamel de materialen van de pumpkin schematic in shulker 3, 8 en 12", "pumpkin", "3, 8 en 12", ""},
            // Rare bestandsnamen (spaties, punten, plus, cijfers), zoals timons schematics.
            {"haal en craft al deze items van deze schematic met de naam 2025.11.23 cobblestone farm 128.2k stop alles in shulkerboxes en stop alle shulker boxes in de kist met tag farm", "2025.11.23 cobblestone farm 128.2k", "", "farm"},
            {"haal en craft al deze items van deze schematic met de naam Encryptd Dirt Farm 1.20.5+ stop alles in shulkerboxes en stop alle shulker boxes in de kist met tag dirt", "Encryptd Dirt Farm 1.20.5+", "", "dirt"},
            {"craft alles van de schematic met de naam MWWE 272 en doe het in shulkers", "MWWE 272", "", ""},
            {"craft alles van de schematic genaamd \"simple world eater\", doe het in shulkerboxen en leg ze in de kist met tag eater", "simple world eater", "", "eater"},
            {"verzamel alles van de schematic met de naam MH004_Sorting_precision_hybrid_box_loader.litematic in shulkers", "MH004_Sorting_precision_hybrid_box_loader", "", ""},
        };
        for (var z : zinnen) {
            var mz = Plan.materials(z[0]);
            ok(mz.naam().equals(z[1]) && mz.shulkers() && mz.shulkerLabel().equals(z[2]) && mz.kist().equals(z[3]), "zin \"" + z[0] + "\" → " + mz);
        }
        var wk = Plan.destination("craft 64 chests, doe ze in een shulker en leg die in de kist met tag opslag");
        ok(wk != null && wk.shulkers() && wk.label().isEmpty() && wk.kist().equals("opslag"), "craft in een shulker en die in kist opslag: " + wk);
        var w7 = Plan.destination("craft 64 chests en doe ze in shulker 7");
        ok(w7 != null && w7.label().equals("7") && w7.kist().isEmpty(), "gewoon nummer 7 als bestemming: " + w7);
        ok(Memory.labelIn("7", "shulker 5 tot 11") && Memory.labelIn("11", "shulker 5 tot 11") && !Memory.labelIn("12", "shulker 5 tot 11") && Memory.labelIn("5", "5 tot 11"), "shulker 5 tot 11 (met 11)");
        ok(Plan.shulkerLabel("je moet het in shulker 5 tot 11 doen").equals("5 tot 11") && Plan.materials("verzamel de materialen van de pumpkin schematic en doe ze in shulker 5 tot 11").shulkers(), "zin: in shulker 5 tot 11: " + Plan.shulkerLabel("je moet het in shulker 5 tot 11 doen"));
        var sm2 = new Memory(); sm2.shulkerLabel(red + "|stone=3", "sh1", null);
        var got = sm2.observeShulkers("kist", ow, 1, 1, 1, List.of(red + "|stone=3"));
        ok(got.getFirst().id().equals("sh1") && "sh1".equals(sm2.shulkerLabel(red + "|stone=3")), "oud label sh1 wordt het ID");
        ok(Gather.toObtain(p).equals(Map.of("minecraft:andesite", 8)), "gepolijst andesiet zonder andesiet en kwarts: andesiet afgraven, niet keien+kwarts: " + Gather.toObtain(p));
        ok(Gather.order(false, true, true) < Gather.order(false, true, false) && Gather.order(false, true, false) < Gather.order(false, false, true) && Gather.order(false, false, true) < Gather.order(true, true, true), "volgorde: smelten, craften, zelf halen, eerder mislukt");
        ok("fletcher".equals(Stations.Trade.seller("minecraft:bow")) && Stations.Trade.seller("minecraft:diamond") == null, "bows alleen bij de fletcher");
        ok(!Resources.Dig.builtId("minecraft:moss_block") && !Resources.Dig.builtId("minecraft:nether_wart_block") && !Resources.Dig.builtId("minecraft:bedrock") && Resources.Dig.builtId("minecraft:iron_block") && Resources.Dig.builtId("minecraft:red_bed") && Resources.Dig.builtId("minecraft:oak_planks"), "moss en nether wart blocks zijn niet gebouwd");
        ok(!Resources.Dig.builtId("minecraft:moss_carpet") && Resources.Dig.builtId("minecraft:red_carpet"), "moss carpet groeit in lush caves en is niet gebouwd");
        {
            // Uit een gat: een holte van 3x3x3 in steen (y < 20), open lucht erboven; lava of een gebouw aan één kant.
            DigOut.Grid pit = (x, y, z) -> y >= 20 ? 0 : Math.abs(x) <= 1 && Math.abs(z) <= 1 && y >= 10 && y <= 12 ? 0 : 1;
            var s1 = new DigOut.Search(0, 10, 0, pit); int r1; do r1 = s1.step(1000); while (r1 == 0);
            ok(r1 == 1 && s1.path.getLast()[1] >= 20, "uit een holte: omhoog naar buiten (" + s1.path.size() + " stappen)");
            var s2 = new DigOut.Search(0, 10, 0, (x, y, z) -> y >= 14 && y < 20 && x < 6 ? -1 : pit.at(x, y, z)); int r2; do r2 = s2.step(1000); while (r2 == 0);
            ok(r2 == 1 && s2.path.stream().noneMatch(pa -> pa[0] < 6 && pa[1] >= 13 && pa[1] < 20), "lava boven de holte: eromheen graven");
            var s3 = new DigOut.Search(0, 10, 0, (x, y, z) -> pit.at(x, y, z) == 1 ? -1 : pit.at(x, y, z)); int r3; do r3 = s3.step(1000); while (r3 == 0);
            ok(r3 == -1, "nergens veilig te hakken: niets doen");
            var s4 = new DigOut.Search(0, 30, 0, pit); ok(s4.step(1000) == 1 && s4.path.size() == 1, "al buiten: niets te doen");
            // Naar een vaste plek: een gang van 120 lang waar halverwege lava staat (met één vak eromheen verboden): erlangs hakken en de gang weer in.
            DigOut.Grid gang = (x, y, z) -> Math.abs(x - 60) <= 2 && Math.abs(y - 10) <= 3 && Math.abs(z) <= 2 ? -1 : z == 0 && (y == 10 || y == 11) && x >= 0 && x <= 120 ? 0 : 1;
            var s9 = new DigOut.Search(0, 10, 0, gang, new int[] { 120, 10, 0 }, 600_000); int r9; do r9 = s9.step(1000); while (r9 == 0);
            ok(r9 == 1 && s9.path.stream().noneMatch(q -> gang.at(q[0], q[1], q[2]) < 0) && s9.path.stream().filter(q -> gang.at(q[0], q[1], q[2]) == 1).count() < 20 && s9.path.size() < 140, "om nieuwe lava heen terug naar het portaal: " + s9.path.size() + " stappen");
            // Diep in een grote grot: naar boven tot de grond op y 64, om lava recht boven mij heen.
            DigOut.Grid cave = (x, y, z) -> y >= 64 ? 0 : y >= 8 && y <= 12 && Math.abs(x) < 30 && Math.abs(z) < 30 ? 0 : y >= 30 && y <= 33 && Math.abs(x) < 4 && Math.abs(z) < 4 ? -1 : 1;
            var s5 = new DigOut.Search(0, 8, 0, cave, (x, y, z) -> y >= 64 ? 1 : 0, 64); int r5; do r5 = s5.step(400); while (r5 == 0);
            ok(r5 == 1 && s5.path.getLast()[1] == 64 && s5.path.size() < 75 && s5.path.stream().noneMatch(pa -> cave.at(pa[0], pa[1], pa[2]) < 0), "uit een grot helemaal naar boven (" + s5.path.size() + " stappen)");
        }
        { var up = Skills.steep(.5, 1.62, .5, .5, 5.1, .5, 0, 0, 37); var side = Skills.steep(.9, 1.62, .5, 1.1, 5.1, .5, 1, 0, 37); ok(up[0] == 37 && up[1] == -90 && Math.abs(side[0] + 90) < .01 && side[1] < -85 && side[1] > -90, "mikken op een ore bijna recht boven mij: " + side[0] + " " + side[1]); }
        ok(new Plan.Maak("clay_ball", 20).equals(Plan.quickCollect("verzamel 20 clay_ball")) && new Plan.Maak("clay_ball", 20).equals(Plan.quickCollect("haal 20 clay")) && new Plan.Maak("oak_log", 32).equals(Plan.quickCollect("hak 32 oak logs")) && Plan.quickCollect("haal 3 chests") == null && Plan.quickCollect("verzamel de materialen") == null, "verzamel 20 clay_ball: zelf halen, niet alleen erheen");
        ok("gray concrete".equals(Gather.unskipText("zet gray concrete weer aan")) && "stone".equals(Gather.unskipText("sla stone niet meer over.")) && Gather.unskipText("sla stone over") == null, "Item weer aanzetten zonder taalmodel");
        ok(Gear.armorTier("minecraft:netherite_boots") > Gear.armorTier("minecraft:diamond_boots") && Gear.armorTier("minecraft:elytra") < 0 && Gear.armorTier("minecraft:netherite_sword") < 0, "Armor op waarde");
        ok(Gear.betterArmor(6, 4, 5, 4) && !Gear.betterArmor(5, 4, 5, 4) && !Gear.betterArmor(6, 0, 5, 4) && !Gear.betterArmor(6, 4, -1, 0), "Alleen beter armor wisselen, elytra blijft aan");
        ok(Reconnect.lost("Connection Lost Internal Exception: java.net.SocketException: Connection reset") && Reconnect.lost("x [disconnect.timeout]") && !Reconnect.lost("Connection Lost You are banned: timed out")
            && !Reconnect.lost("[multiplayer.disconnect.duplicate_login]") && !Reconnect.lost("Connection Lost Kicked by an operator") && Reconnect.pause(0) == 20 && Reconnect.pause(9) == 300, "Alleen opnieuw verbinden als de verbinding wegviel");
        ok(Brain.netherJunk("minecraft:cobblestone", true, 2, 2) && !Brain.netherJunk("minecraft:cobblestone", true, 1, 1) && Brain.netherJunk("minecraft:cobblestone", false, 1, 1) && !Brain.netherJunk("minecraft:cobblestone", false, 0, 0)
            && !Brain.netherJunk("minecraft:redstone_torch", true, 5, 1) && Brain.netherJunk("minecraft:redstone_torch", false, 0, 0) && !Brain.netherJunk("minecraft:water_bucket", false, 3, 3), "Rommel blijft thuis voor de nether, bouwblokken en lijstspullen gaan mee");
        {
            int[] me = { 0, 80, 0 }, came = { 2850, 80, 0 }, near = { 500, 23, 0 }, mid = { 900, 80, 0 };
            ok(Resources.Nether.portalOrder(me, came, true, List.of(mid, near, new int[] { 2852, 80, 0 })).equals(List.of(came, near, mid)), "Met eigen spoor eerst het portaal waar ik uit kwam, hoe ver ook, daarna de andere");
            ok(Resources.Nether.portalOrder(me, came, false, List.of(mid, near)).equals(List.of(near, mid, came)) && Resources.Nether.portalOrder(me, null, false, List.of()).isEmpty(), "Zonder spoor eerst het dichtstbijzijnde portaal");
            int n = 0; for (int i = 0; i < 41; i++) n = Gather.astray(n, true, false);
            ok(n == 41 && Gather.astray(n, true, true) == 0 && Gather.astray(n, false, false) == 0, "Verkeerde wereld tijdens een stap telt, een netherreis niet");
        }
        ok(AiSpeler.alleenReis(new Plan(List.of(new Plan.GaNaar(null, new Plan.Pos(1, 2, 3), true)), "", null)) && !AiSpeler.alleenReis(null) && !AiSpeler.alleenReis(new Plan(List.of(new Plan.GaNaar("x", new Plan.Pos(1, 2, 3)), new Plan.Maak("stick", 1)), "", null)), "Alleen een losse reis wordt vervangen door een nieuwe reis");
        ok(Gather.keepFor("minecraft:water_bucket", new Crafting.Result(List.of(), Map.of("minecraft:iron_ingot", 3), Map.of("minecraft:water_bucket", 1))).equals(Set.of("minecraft:water_bucket", "minecraft:bucket", "minecraft:iron_ingot"))
            && Gather.keepFor("minecraft:stick", null).size() == 2, "Bij ruimte maken blijft alleen bij me wat dit item nodig heeft");
        {
            String ing = "minecraft:iron_ingot", nug = "minecraft:iron_nugget", raw = "minecraft:raw_iron", sh = "minecraft:iron_shovel", bu = "minecraft:bucket";
            var gear = new Crafting.Recipe(nug, 1, 0, 0, List.of(List.of(sh)), Recipes.SMELT);
            var ijzer = Map.of(bu, List.of(new Crafting.Recipe(bu, 1, 3, 2, List.of(List.of(ing), List.of(), List.of(ing), List.of(), List.of(ing), List.of()), Recipes.CRAFT)),
                ing, List.of(new Crafting.Recipe(ing, 1, 3, 3, java.util.Collections.nCopies(9, List.of(nug)), Recipes.CRAFT), new Crafting.Recipe(ing, 1, 0, 0, List.of(List.of(raw)), Recipes.SMELT)));
            ok(Recipes.meltsGear(gear) && !Recipes.meltsGear(ijzer.get(ing).getLast()) && Crafting.plan(Map.of(bu, 17), Map.of(nug, 157), ijzer).missing().equals(Map.of(raw, 51)), "Geen gereedschap omsmelten: 17 buckets vragen 51 raw iron");
        }
        ok(Resources.leaveNether(13, 20, true) && Resources.leaveNether(20, 16, false) && !Resources.leaveNether(20, 16, true) && !Resources.leaveNether(18, 19, false), "Op tijd terug uit de nether");
        try {
            var gf = java.nio.file.Files.createTempFile("gevaar", ".txt"); long tot = System.currentTimeMillis() + 60_000;
            java.nio.file.Files.writeString(gf, tot + " test:nether 100 70 100\nonzin\n1 test:nether 0 0 0\n"); Gevaar.bestand(gf);
            ok(Muur.extra("test:nether", 105, 70, 100) > 0 && Muur.extra("test:nether", 140, 70, 100) == 0 && Muur.extra("test:nether", 0, 0, 0) == 0 && Muur.extra("minecraft:overworld", 100, 70, 100) == 0, "Route om gevaarlijke mobs heen");
            ok(Muur.kruist("test:nether", new double[] { 60, 70, 100 }, new double[] { 140, 70, 100 }) && !Muur.kruist("test:nether", new double[] { 60, 110, 100 }, new double[] { 140, 110, 100 }), "Rechte vlucht door gevaar telt, erboven niet"); java.nio.file.Files.writeString(gf, ""); Gevaar.bestand(gf);
        } catch (java.io.IOException e) { ok(false, "gevaar.txt: " + e); }
        ok(Brain.falseAlarm(5) && !Brain.falseAlarm(2) && !Brain.falseAlarm(0), "Vol gemeld met plek in de tas is vals alarm");
        {
            // 29-12: na een volle tas bleef OnFail voor altijd "vol" melden.
            var vol = new Skills.Status(Skills.State.OPSLAG_NODIG, "Inventaris vol.");
            java.util.function.Function<Skills.Status, Skills.Task> vast = st -> new Skills.Task() { public String titel() { return "t"; } public void reset() {} public Skills.Status tick(net.minecraft.client.Minecraft c, Hands h) { return st; } };
            var niets = new Skills.OnFail(vast.apply(vol), () -> new Skills.Wait(0));
            ok(niets.tick(null, null).state() == Skills.State.OPSLAG_NODIG && niets.tick(null, null).state() == Skills.State.OPSLAG_NODIG, "Vol voor het pakken: na het legen verder met dezelfde stap");
        }
        ok(Squids.airNeeded(0, true) == 150 && Squids.airNeeded(0, false) == 100 && Squids.airNeeded(12, true) == 198 && Squids.airNeeded(30, true) == 260, "Dieper onder water eerder omhoog voor lucht");
        ok(!Brain.needAir(200, 300, 20, false, true) && Brain.needAir(119, 300, 20, false, true) && Brain.needAir(200, 300, 9, false, true) && Brain.needAir(200, 300, 20, false, false) && Brain.needAir(200, 300, 20, true, true), "onder water: met Respiration tot 40% lucht, daarna tot vol");
        {
            // Voortgang per taak: slaan zonder dat er iets bijkomt, gewoon werk, en een lange vlucht.
            var y1 = new Brain.Yield(); var y2 = new Brain.Yield(); var y3 = new Brain.Yield(); var y4 = new Brain.Yield(); long hit = -1, work = -1, fly = -1, drops = -1;
            for (int t = 0; t < 20 * 120; t++) {
                long now = 1000 + t * 50L;
                if (hit < 0 && !y1.check(now, 0, 64, 0, 5, "clay (0 gebroken)", false, true).isEmpty()) hit = t / 20;
                if (work < 0 && !y2.check(now, 0, 64, 0, 5 + t / 100, "clay (" + t / 100 + " gebroken)", true, true).isEmpty()) work = t / 20;
                if (fly < 0 && !y3.check(now, t * .5, 64, 0, 5, "vliegen", true, false).isEmpty()) fly = t / 20;
                if (drops < 0 && !y4.check(now, 0, 64, 0, 5, "clay (" + t / 100 + " gebroken)", true, true).isEmpty()) drops = t / 20;
            }
            ok(hit >= 38 && hit <= 42 && work < 0 && fly < 0 && drops >= 88 && drops <= 92, "voortgang: slaan zonder resultaat na 40 s, niets oprapen na 90 s, gewoon werk en vliegen nooit: " + hit + " " + work + " " + fly + " " + drops);
        }
        p = Crafting.plan(Map.of("minecraft:birch_slab", 12), Map.of(), all);
        ok(Gather.toObtain(p).equals(Map.of("minecraft:birch_log", 2)), "berken platen: 2 berkenstammen hakken: " + Gather.toObtain(p) + " " + p.steps().stream().map(st -> st.crafts() + "x" + st.recipe().result() + st.chosen()).toList());
        {
            // Geen iron in de kisten: raw iron minen en smelten; ligt er een iron block of iron ingot, dan dat.
            var ip = Crafting.plan(Map.of("minecraft:iron_pickaxe", 2), Map.of("minecraft:stick", 8, "minecraft:crafting_table", 1), all);
            ok(ip.missing().equals(Map.of("minecraft:raw_iron", 6)) && Gather.toObtain(ip).equals(Map.of("minecraft:raw_iron", 6)), "iron pickaxe zonder iron: raw iron minen: " + ip.missing() + " " + Gather.toObtain(ip));
            var ib = Crafting.plan(Map.of("minecraft:iron_pickaxe", 1), Map.of("minecraft:stick", 8, "minecraft:iron_block", 1), all);
            ok(ib.missing().isEmpty(), "iron pickaxe uit een iron block: " + ib.missing());
            var tp = Crafting.plan(Map.of("minecraft:torch", 8), Map.of("minecraft:stick", 8), all);
            ok(tp.missing().equals(Map.of("minecraft:coal", 2)) || tp.missing().keySet().stream().allMatch(k -> Resources.blockFor(k) != null), "torches zonder coal: zelf te halen: " + tp.missing());
            ok(new Plan.Mijn("raw_iron", 32).equals(Plan.mineOrder("mine 32 iron")) && new Plan.Mijn("coal", 32).equals(Plan.mineOrder("mine coal")) && new Plan.Mijn("diamond", 20).equals(Plan.mineOrder("mine 20 diamonds"))
                && new Plan.Maak("iron_ingot", 10).equals(Plan.quickCollect("haal 10 iron ingots")) && Resources.Kit.wanted(0, 0, true).equals(List.of("minecraft:stone_pickaxe")) && Resources.Kit.fits("minecraft:stone_pickaxe", "minecraft:iron_ore")
                && !Resources.Kit.fits("minecraft:wooden_pickaxe", "minecraft:iron_ore"), "iron en coal minen op commando");
        }
        coach();
    }
    /** 24-12: de bot haalde timons diamond shovel uit een kist en grindde de enchants eraf. Elke regel daartegen apart. */
    private static void owned() {
        String shovel = "minecraft:diamond_shovel", unb = "minecraft:unbreaking", van = "minecraft:vanishing_curse";
        String plain = Owned.sig(shovel, Map.of(), ""), good = Owned.sig(shovel, Map.of(unb, 3), "");
        // 1. Alleen wat hij in deze opdracht zelf maakte.
        Owned.start(null);
        ok(!Owned.mine(good, 1) && !Owned.mayGrind(good, 1, Map.of(unb, 3)), "gear van timon: niet van mij, nooit de grindstone in");
        Owned.replace(good, plain); ok(Owned.made(plain) == 0, "een bewerking maakt timons stuk niet van mij");
        Owned.add(plain, 1); Owned.replace(plain, good);
        ok(Owned.mine(good, 1) && Owned.made(plain) == 0 && Owned.mayGrind(good, 1, Map.of(unb, 3)), "zelf gemaakt en geënchant: mag de grindstone in");
        ok(!Owned.mine(good, 2) && !Owned.mayGrind(good, 2, Map.of(unb, 3)), "een gelijk stuk van timon erbij: dan geen van beide");
        ok(!Owned.mine(Owned.sig(shovel, Map.of(unb, 3), "Schep"), 1), "een stuk met een eigen naam is een ander stuk");
        var saved = Owned.all(); Owned.start(saved); ok(Owned.mine(good, 1), "na opnieuw opstarten weet hij het nog");
        Owned.used(good); ok(!Owned.mine(good, 1), "opgebruikt op het anvil: niet meer van mij");
        Owned.start(saved); Owned.start(null); ok(!Owned.mine(good, 1), "een nieuwe opdracht begint leeg");
        // 2. Niets met enchants uit een kist, tenzij gevraagd.
        ok(!Owned.fromChest(true, false) && Owned.fromChest(true, true) && Owned.fromChest(false, false), "enchanted items blijven in de kist, gewone niet");
        var list = List.of("@diamond_shovel [unbreaking 3]", "diamond_pickaxe [efficiency 5]", "enchanted_book [mending 1]");
        ok(Owned.enchantedIn(list, "minecraft:diamond_pickaxe", false) == 1 && Owned.enchantedIn(list, shovel, false) == 0 && Owned.enchantedIn(list, shovel, true) == 1 && Owned.enchantedIn(null, shovel, true) == 0, "enchanted items in kisten tellen niet als voorraad");
        // 3. Geen tweede keer grinden zonder resultaat.
        String cursed = Owned.sig(shovel, Map.of(van, 1), ""), both = Owned.sig(shovel, Map.of(unb, 3, van, 1), "");
        Owned.start(null); Owned.add(cursed, 1); Owned.add(both, 1);
        ok(!Owned.mayGrind(cursed, 1, Map.of(van, 1)) && Owned.mayGrind(both, 1, Map.of(unb, 3, van, 1)), "alleen een curse: de grindstone kan er niets mee");
        ok(Owned.ground(both, cursed) && Owned.mayGrind(both, 1, Map.of(unb, 3, van, 1)) && !Owned.ground(both, both) && !Owned.mayGrind(both, 1, Map.of(unb, 3, van, 1)), "grinden zonder resultaat: nooit nog eens");
        Owned.start(null);
        // Eén stuk met enchants naar keuze, ook met timons typefouten en zonder komma's.
        var want = Map.of("minecraft:silk_touch", 1, "minecraft:efficiency", 5, unb, 3, "minecraft:mending", 1);
        var po = Plan.pieceOrder("maak een diamond shovel met silk touch, efficiency 5, unbreaking 3 en mending voor in de shulker op -10 64 -20");
        ok(po != null && po.stuk().equals(shovel) && po.wens().equals(want) && "-10 64 -20".equals(po.plek()) && po.diamond() && po.extra(), "één stuk met enchants, voor in een vaste shulker");
        for (var t : List.of("maak een fortune 3 pickaxe en een silk touch pickaxe voor jezelf", "Maak een silk touch pickaxe en fortune pickaxe voor jezelf.")) { var pk = Plan.pieceOrder(t); ok(pk != null && pk.pickaxes() && !pk.extra() && !pk.armor(), "twee pickaxes voor de bot zelf: " + t); }
        Gear.wish("minecraft:diamond_pickaxe", null); ok(Gear.wish == null, "pickaxe-opdracht heeft geen lijst met enchants nodig");
        ok(!po.pickaxes() && Plan.pieceOrder("maak een fortune 3 pickaxe") == null, "één stuk voor timon is geen pickaxe-opdracht voor de bot");
        ok(Plan.wishes("shovel", "silk touch efficency 5 unbresking 3 en mending").equals(want), "enchants met typefouten en zonder komma's");
        ok(Plan.pieceOrder("maak een diamond armor set") == null && Plan.pieceOrder("maak een diamond shovel") == null, "andere opdrachten blijven zoals ze waren");
        for (var wrong : List.of("silk touch en fortune 3", "sharpness 5", "efficiency 9", "banaan")) {
            boolean refused = false; try { Plan.wishes("shovel", wrong); } catch (IllegalArgumentException e) { refused = true; }
            ok(refused, "onmogelijke enchants op een shovel: " + wrong);
        }
        Owned.busy(); Gear.wish(shovel, want);
        ok(Gear.lacks("shovel", Map.of("minecraft:efficiency", 5, unb, 3)).equals(List.of("silk touch 1")) && Gear.lacks("shovel", Map.of("minecraft:silk_touch", 1, "minecraft:efficiency", 5, unb, 3)).isEmpty()
            && Gear.blocked("shovel", Map.of("minecraft:fortune", 3)) && Gear.lacks("pickaxe", Map.of("minecraft:efficiency", 5, unb, 3)).isEmpty(), "silk touch gevraagd: fortune moet eraf, andere stukken blijven gewoon");
        ok(Gear.donorGain("shovel", Map.of("minecraft:efficiency", 4), Map.of("minecraft:silk_touch", 1, "minecraft:efficiency", 4), Map.of("minecraft:silk_touch", 1, "minecraft:efficiency", 5)) == 2, "reserve-shovel met silk touch levert iets op");
        ok(Gear.keepBook(Map.of("minecraft:mending", 1)) && Gear.keepBook(Map.of("minecraft:efficiency", 4)) && !Gear.keepBook(Map.of("minecraft:efficiency", 1)) && !Gear.keepBook(Map.of("minecraft:knockback", 2, "minecraft:sharpness", 5))
            && Gear.surplus(Map.of("minecraft:smite", 4)) && !Gear.surplus(Map.of("minecraft:mending", 1)) && !Gear.surplus(Map.of(van, 1)) && !Gear.surplus(Map.of()), "overbodige books door de grindstone, goede books en curses niet");
        ok(OwnStore.more(Map.of("a", 1), Map.of("a", 3, "b", 1)).equals(Map.of("a", 2, "b", 1)), "books uit een kist: alleen wat erbij kwam is van deze opdracht");
        for (var sh : OwnStore.SHAPES) {
            var all = OwnStore.cells(new int[] { 10, 64, 20, sh[0], sh[1] }); var halves = new ArrayList<int[]>(); boolean apart = true;
            for (var p : all) { halves.add(p); halves.add(new int[] { p[0] + 1, p[1], p[2] }); }
            for (int i = 0; i < halves.size(); i++) for (int j = 0; j < i; j++) if (i / 2 != j / 2 && Math.abs(halves.get(i)[0] - halves.get(j)[0]) + Math.abs(halves.get(i)[2] - halves.get(j)[2]) < 2) apart = false;
            ok(all.size() >= 10 && all.size() <= 15 && apart && OwnStore.doubles(halves) == all.size(), "eigen opslag: 10 tot 15 losse dubbele kisten, " + sh[1] + " rijen");
        }
        ok(OwnStore.ground("minecraft:grass_block") && !OwnStore.ground("minecraft:oak_planks") && !OwnStore.ground("minecraft:water"), "eigen opslag alleen op natuurlijke grond");
        var eo = Plan.ownStoreOrder("bouw eigen opslag"); var eq = Plan.ownStoreOrder("maak een eigen opslag van 10 dubbele kisten op 5 64 -7");
        ok(eo != null && eo.aantal() == 12 && !eo.kijk() && eo.plek() == null && eq != null && eq.aantal() == 10 && eq.plek().z() == -7 && Plan.ownStoreOrder("waar komt je eigen opslag?").kijk() && Plan.ownStoreOrder("maak een kist") == null, "opdracht voor de eigen opslag");
        ok(Resources.Kit.upgrade(true, "minecraft:diamond", 3, false) && !Resources.Kit.upgrade(true, "minecraft:diamond", 2, false) && !Resources.Kit.upgrade(true, "minecraft:diamond", 9, true) && !Resources.Kit.upgrade(false, "minecraft:diamond", 9, false), "na 3 diamonds een diamond pickaxe, alleen als de opdracht er toch een maakt");
        ok(Resources.Dig.wasteId("minecraft:gravel") && !Resources.Dig.wasteId("minecraft:diamond") && !Resources.Dig.wasteId("minecraft:raw_iron") && !Resources.Dig.wasteId("minecraft:lapis_lazuli"), "volle inventaris in de gang: alleen puin weg");
        ok(GearSet.needed("minecraft:diamond") && GearSet.needed("minecraft:stick") && GearSet.needed("minecraft:oak_log") && !GearSet.needed("minecraft:prismarine_shard") && !GearSet.needed("minecraft:glass"), "vóór het minen: alleen meenemen wat de opdracht gebruikt");
        ok(OwnStore.redoHalf(true, true, true, false, false) == 0 && OwnStore.redoHalf(true, true, false, true, true) == 2 && OwnStore.redoHalf(true, true, false, true, false) == 2
            && OwnStore.redoHalf(true, true, false, false, true) == 1 && OwnStore.redoHalf(true, false, false, true, false) == 0 && OwnStore.redoHalf(false, true, false, false, false) == 2 && OwnStore.redoHalf(false, false, false, false, false) == 0, "eigen opslag: losse chests naast elkaar herstellen, goede dubbele kisten laten staan");
        var ores = new ArrayList<int[]>(List.of(new int[] { 9, 0, 0 }, new int[] { 14, 0, 0 }, new int[] { 15, 0, 0 }, new int[] { 15, 1, 0 }, new int[] { 16, 1, 0 }, new int[] { 60, 0, 0 }));
        ok(Resources.Dig.rank(ores, new int[] { 0, 0, 0 }, 1).getFirst()[0] == 9 && Resources.Dig.rank(new ArrayList<>(List.of(new int[] { 12, 0, 0 }, new int[] { 0, 0, 16 }, new int[] { 0, 0, 17 }, new int[] { 0, 1, 17 })), new int[] { 0, 0, 0 }, 9).getFirst()[2] == 16
            && Resources.Dig.rank(ores, new int[] { 0, 0, 0 }, 9).size() == 6, "minen: één ore nodig = de dichtste, meer nodig = de ader met de minste stappen per ore");
        ok(Resources.Shaft.cost(64, -48, -48, 30) < Resources.Shaft.cost(90, -48, -48, 0) && Resources.Shaft.cost(70, -48, -48, 0) < Resources.Shaft.cost(64, 30, -48, 0), "schacht: liever laag beginnen, en liever een dichte kolom");
        ok(!Resources.Shaft.off(.1, -.15) && Resources.Shaft.off(0, .25) && Resources.Shaft.off(-.3, 0), "schacht: ver uit het midden eerst schuiven");
        ok(Owned.carried(Map.of("a", 1, "b", 2, "c", 1), Map.of("a", 1, "b", 1, "c", 2, "d", 1)).equals(Map.of("a", 1, "b", 1, "c", 1)) && Owned.merge(Map.of("a", 1), Map.of("a", 2, "b", 1)).equals(Map.of("a", 2, "b", 1)), "eigen gear telt mee tot het aantal dat ik maakte, een gelijk stuk extra niet");
        for (var z : List.of("ruim je kisten op", "ruim je eigen chests op", "haal je geplaatste kisten weg", "Ruim je chests op.")) ok(Plan.chestsOrder(z), "eigen chests opruimen: " + z);
        for (var z : List.of("ruim de kisten op", "ruim mijn kisten op", "ruim de testkisten op", "ruim de base op")) ok(!Plan.chestsOrder(z), "geen eigen chests: " + z);
        var nu = java.time.LocalDateTime.of(2026, 12, 31, 23, 0); var ownC = new ArrayList<OwnChests.Own>();
        for (int i = 0; i < OwnChests.DAG; i++) { ok(OwnChests.mayAdd(ownC, nu), "nog een chest mag: " + i); ownC.add(new OwnChests.Own(i, 64, 0, nu.minusHours(1), "minecraft:overworld", i % 2 == 0 ? OwnChests.VOL : OwnChests.VOL2)); }
        ok(!OwnChests.mayAdd(ownC, nu) && OwnChests.mayAdd(ownC, nu.plusHours(24)), "hooguit " + OwnChests.DAG + " chests per etmaal");
        var doel = new ArrayList<OwnChests.Own>(); for (int i = 0; i < 7; i++) doel.add(new OwnChests.Own(i, 64, 0, nu.minusHours(1), "minecraft:overworld", i % 2 == 0 ? "kist \"materials\"" : "tweede helft van \"materials\""));
        ok(OwnChests.mayAdd(doel, nu, 1) && !OwnChests.mayAdd(doel, nu, 2), "doelkisten tellen ook mee, en een dubbele telt als twee");
        ok(DigOut.boven(60, 64) == 68 && DigOut.boven(80, 64) == 80 && DigOut.boven(40, 90) == 64, "na een grot eerst boven het land uit");
        ok(Plan.quickList("verzamel 64 glass, 64 orange_concrete, 64 cut_copper, 16 packed_ice, 64 poplar_stairs, 8 hopper, 4 target en 32 short_grass in kist test9 vers") instanceof Plan.Lijst l9 && l9.items().size() == 8 && l9.kist().equals("test9") && l9.vers(), "lange lijst zonder taalmodel");
        ok("minecraft:copper_ore".equals(Resources.blockFor("minecraft:raw_copper")) && Resources.deep("minecraft:raw_copper") && "minecraft:short_grass".equals(Resources.blockFor("short_grass")) && Biomes.knows("minecraft:poplar_log"), "copper, short grass en poplar zelf halen");
        Wide.Roam.leeg("t poplar", 1000, 0, 5_000_000); ok(Wide.Roam.alLeeg("t poplar", 1050, 20, 5_100_000) && !Wide.Roam.alLeeg("t poplar", 1256, 0, 5_100_000) && !Wide.Roam.alLeeg("t poplar", 1000, 0, 9_000_000) && !Wide.Roam.alLeeg("t oak", 1000, 0, 5_100_000), "niet steeds hetzelfde rondje zoeken");
        ok(WheatPlot.meer(34) == 108 && WheatPlot.meer(1) == 16 && WheatPlot.meer(500) == 192, "genoeg bone meal voor wheat");
        ok(AiSpeler.zonderVoorvoegsel("@ai verzamel 64 glass", "@ai").equals("verzamel 64 glass") && AiSpeler.zonderVoorvoegsel("stop", "@ai").equals("stop") && AiSpeler.zonderVoorvoegsel("@aistop", "@ai").equals("@aistop"), "opdracht van buiten met voorvoegsel");
        ok(Gather.kistSchuld("Kist ging niet open.") && Gather.kistSchuld("Geen weg naar de kist bij 1, 2, 3: x") && !Gather.kistSchuld("Ik heb geen hout.") && !Gather.kistSchuld(null), "fout van één kist herkennen");
        ok(OwnChests.counts("kist voor stone") && OwnChests.counts("kist \"materials\"") && !OwnChests.counts("chest") && !OwnChests.counts("kist \"test1\" verplaatst") && !OwnChests.counts("kist \"test1\" terug"), "welke chests meetellen");
        ok(ownC.getFirst().equals(OwnChests.parse(ownC.getFirst().line())) && ownC.get(1).equals(OwnChests.parse(ownC.get(1).line())) && OwnChests.parse("kapot") == null, "lijst met eigen chests lezen en schrijven");
        ok(Plan.ownGearOrder("pak je eigen gear terug uit -10 64 20") instanceof Plan.EigenGear g0 && g0.uit() != null && g0.uit().x() == -10 && Plan.ownGearOrder("pak de gear uit -10 64 20") == null && Owned.mist(2, 1) && !Owned.mist(1, 1), "eigen gear terugpakken uit een kist");
        ok(Plan.ownGearOrder("deze tools zijn van jou") != null && Plan.ownGearOrder("deze tools zijn van mij") == null, "deze tools zijn van jou");
        var way = new ArrayList<int[]>(); for (int k = 0; k < 10; k++) Crumbs.add(way, new int[] { k, 60 - k, 0 }); // trap omlaag
        for (int k = 1; k < 6; k++) Crumbs.add(way, new int[] { 9, 51, k }); for (int k = 5; k >= 0; k--) Crumbs.add(way, new int[] { 9, 51, k }); // zijgang heen en terug
        var home = Crumbs.back(way, way.size() - 1); boolean steps = true; for (int k = 1; k < home.size(); k++) if (Crumbs.dist(home.get(k), home.get(k - 1)) != 1) steps = false;
        ok(way.size() <= 11 && steps && home.getLast()[0] == 0 && home.getLast()[1] == 60 && home.size() < 25, "spoor omlaag: zijgang valt eruit en terug is aaneengesloten");
        Crumbs.add(way, new int[] { 500, 64, 500 }); ok(way.size() == 1, "spoor: na een sprong opnieuw");
        ok(DigOut.ground(-48, 64, 65, 63, 66) == 63 && DigOut.ground(70, 64, 65, 63, 66) == 70 && DigOut.ground(40, 64, 65, 40, 41) == 40, "onderin mijn schacht is de grond de rand erboven");
        ok(OwnStore.lost(0, 11) && !OwnStore.lost(2, 11) && !OwnStore.lost(0, 3), "eigen opslag: labels alleen herstellen als ze allemaal weg zijn en de rijen er staan");
        ok(Resources.Shaft.moved(false, 5, 5, 6, 7) && !Resources.Shaft.moved(false, 5, 5, 5, 5) && !Resources.Shaft.moved(true, 5, 5, 6, 5), "schacht: begint waar hij landt, maar schuift niet op als hij al hakt");
        ok(Resources.Seek.grows("grass_block", "dirt") && Resources.Seek.grows("sand", "sand") && !Resources.Seek.grows("grass_block", "sand"), "dirt halen: grasland telt ook als plek voor dirt");
        ok(Resources.Dig.weggelegd(-1, 0) == 0 && Resources.Dig.weggelegd(1117, 0) == 1117 && Resources.Dig.weggelegd(100, 97) == 0 && Resources.Dig.weggelegd(10, 64) == 0, "wat in een kist ging blijft meetellen bij het hakken, neergezette blokken niet");
        ok(Gather.plekIn("geen vrije weg naar -28, 163, -30.") != null && Gather.bijPlek(Gather.plekIn("geen vrije weg naar -28, 163, -30."), -28, 161, -30) && !Gather.bijPlek(new int[] { -28, 163, -30 }, 40, 163, -30) && Gather.plekIn("vol") == null, "de fout hoort bij de kist die genoemd wordt");
        Resources.stoneHeel = true; ok("minecraft:stone".equals(Resources.blockFor("minecraft:stone")) && Resources.needsSilk("minecraft:stone") && !Resources.needsSilk("minecraft:cobblestone"), "stone met silk touch meteen heel hakken");
        Resources.stoneHeel = false; ok(Resources.blockFor("minecraft:stone") == null, "zonder silk touch stone uit de smelter");
        ok(Opknappen.diamonds(1561, 1471) == 4 && Opknappen.diamonds(1561, 300) == 1 && Opknappen.diamonds(1561, 0) == 0 && Opknappen.levels(7, 4) == 11, "diamonds en levels om een pickaxe heel te maken");
        ok(Plan.mendOrder("repareer je silk touch pickaxe met diamonds") instanceof Plan.Repareer rp && rp.diamonds() && Plan.mendOrder("repareer je tools") instanceof Plan.Repareer rq && !rq.diamonds(), "silk touch pickaxe repareren met diamonds");
        ok(Plan.pieceOrder("maak een diamond pickaxe met silk touch, efficiency 5 en unbreaking 3 zonder mending").wens().equals(Map.of("minecraft:silk_touch", 1, "minecraft:efficiency", 5, "minecraft:unbreaking", 3)), "een pickaxe zonder mending");
        ok(!Gesprek.praat("maak een diamond pickaxe met silk touch, efficiency 5 en unbreaking 3 zonder mending") && !Gesprek.praat(NieuwePick.OPDRACHT) && Gesprek.praat("maak een kist zonder label"), "zonder mending is een vaste opdracht");
        ok(!Plan.pieceOrder(NieuwePick.OPDRACHT).extra() && Plan.pieceOrder(NieuwePick.OPDRACHT).wens().size() == 3 && Plan.pieceOrder("maak een diamond pickaxe met efficiency 5").extra(), "een stuk voor de bot zelf");
        ok(Gather.voorShulker(true, "minecraft:shulker_shell") && !Gather.voorShulker(false, "minecraft:shulker_shell") && !Gather.voorShulker(true, "minecraft:stone"), "shells voor een shulker box blijven in de tas");
        { var vm = new Memory(); for (int i = 0; i < Memory.MAX_PLACES; i++) vm.remember("plek" + i, "minecraft:overworld", i, 0, 0, i);
          for (int i = 0; i < 70; i++) vm.vindplaats("soort" + i, new Memory.Place("minecraft:overworld", i, 0, 0, i)); vm = Memory.fromJson(vm.toJson());
          ok(vm.places().size() == Memory.MAX_PLACES && vm.vindplaats("soort69") != null && vm.vindplaats("soort0") == null, "een volle plekkenlijst houdt geen vindplaats tegen");
          vm.remember("spruce_log vindplaats", "minecraft:overworld", 1, 2, 3, 99); ok(vm.places().size() == Memory.MAX_PLACES && vm.vindplaats("spruce_log vindplaats").y() == 2, "onthoud een vindplaats met een volle lijst");
          ok(Memory.fromJson("{}").vindplaats("stone") == null, "oud geheugen zonder vindplaatsen"); }
        ok(OwnChests.eigen(List.of(new int[] { 5, -27, 5 }), 6, -27, 5) && OwnChests.eigen(List.of(new int[] { 5, -27, 5 }), 5, -27, 5) && !OwnChests.eigen(List.of(new int[] { 5, -27, 5 }), 7, -27, 5) && !OwnChests.eigen(List.of(), 5, -27, 5), "eigen chest in het veld beschermt de mijn niet");
        ok(Skills.binnenWeg(9.5f, 1, true) && Skills.binnenWeg(12, 3, true) && Skills.binnenWeg(12, 1, false) && !Skills.binnenWeg(12, 2, true) && !Skills.binnenWeg(13, 5, false), "in een grot op tijd weg van de mobs");
        { var q = LavaOk.lees("de kisten op 10 61 -5 t/m 10 61 5 mogen ondanks lava"); var v = q == null ? null : LavaOk.Vak.of("o", q.a(), q.b()); var een = LavaOk.lees("kist 1 2 3 mag niet meer ondanks lava");
        ok(v != null && q.aan() && v.in("o", 11, 61, 0) && !v.in("o", 10, 62, 0) && !v.in("n", 10, 61, 0) && !v.in("o", 13, 61, 0) && v.equals(LavaOk.Vak.lees(v.regel())) && een != null && !een.aan() && LavaOk.lees("blijf weg bij lava") == null, "kisten bij lava goedkeuren"); }
        ok(":bow".equals(Gather.toolKind("minecraft:bow")) && Gather.spareIndex(List.of(":bow", ":bow", ":bow"), List.of(new int[] { 11, 0 }, new int[] { 19, 0 }, new int[] { 12, 0 })).equals(List.of(0, 2)), "hooguit een bow op zak: de beste");
        ok(Brain.foodCost(5, 1) > Brain.foodCost(370, 64) && Brain.eerstHerstel(6.9f, 1000, false) && !Brain.eerstHerstel(6.9f, 1000, true) && !Brain.eerstHerstel(13, 1000, false) && !Brain.eerstHerstel(6, 300_000, false), "na het vluchten eerst herstellen, en eten van thuis");
        ok(Gather.goedeReis(704) && !Gather.goedeReis(12), "goede ritten tellen niet voor de grens");
        // Concrete in serie: een mikpunt op de bodem van het kuiltje dat ook de bovenkant van het blok raakt, recht voor mij en schuin.
        for (int[] k : new int[][] { { 1, 0 }, { 1, 1 }, { 0, -1 } }) { var m = Concrete.mikpunt(.5, 64 + 1.62, .5, k[0], 63, k[1]);
            double f = 1.62 / 2.62; ok(m != null && Math.floor(.5 + (m[0] - .5) * f) == k[0] && Math.floor(.5 + (m[2] - .5) * f) == k[1] && Math.floor(m[0]) == k[0] && Math.floor(m[2]) == k[1], "mikpunt kuiltje"); }
        ok(Concrete.mikpunt(.5, 65.62, .5, 3, 63, 0) == null, "kuiltje te ver om van boven te raken");
        ok(Arrays.equals(Resources.Seek.verderop(10, -1, 20, 0, "deepslate"), new int[] { 54, -12, 20 }) && Arrays.equals(Resources.Seek.verderop(10, 50, 20, 3, "andesite"), new int[] { 10, 50, -24 }), "lege vindplaats: 44 blokken verder");
        var verzin = new Plan(List.of(new Plan.Toets("g"), new Plan.Leg("cobblestone", "-1746 64 -2949", 0)), "", null);
        ok(Plan.zoalsGezegd(verzin, "Leg cobblestone in de kist op -10 69 -20").steps().equals(List.of(new Plan.Leg("cobblestone", "-10 69 -20", 0))), "verzonnen toets eruit, genoemde kist blijft");
        ok(Plan.zoalsGezegd(new Plan(List.of(new Plan.Toets("v")), "", null), "druk op v").steps().size() == 1 && Plan.zoalsGezegd(new Plan(List.of(new Plan.Toets("v")), "", null), "zet flight aan").steps().size() == 1, "een toets die je noemt mag");
        var hout = new HashMap<String, List<Crafting.Recipe>>(); var soorten = List.of("minecraft:birch_planks", "minecraft:oak_planks");
        for (var q : soorten) hout.put(q, List.of(new Crafting.Recipe(q, 4, 1, 1, List.of(List.of(q.replace("planks", "log"))))));
        hout.put("minecraft:note_block", List.of(new Crafting.Recipe("minecraft:note_block", 1, 3, 3, java.util.Collections.nCopies(8, soorten))));
        var noot = Crafting.plan(Map.of("minecraft:note_block", 527), new HashMap<>(Map.of("minecraft:oak_log", 1000, "minecraft:birch_log", 200, "minecraft:birch_planks", 30)), hout);
        ok(noot.missing().equals(Map.of("minecraft:oak_log", 54)), "houtsoort met het minste tekort: " + noot.missing());
        var steen = new Crafting.Recipe("minecraft:stone", 1, 1, 1, List.of(List.of("minecraft:cobblestone")), Recipes.SMELT); var glad = new Crafting.Recipe("minecraft:smooth_stone", 1, 1, 1, List.of(List.of("minecraft:stone")), Recipes.SMELT);
        var smelten = new Crafting.Result(List.of(new Crafting.Step(steen, 1700, List.of("minecraft:cobblestone")), new Crafting.Step(glad, 1700, List.of("minecraft:stone"))), Map.of("minecraft:cobblestone", 1700), Map.of());
        ok(Gather.piek(smelten, x -> 64) == 29, "portie: cobblestone en smooth stone liggen niet samen in de tas: " + Gather.piek(smelten, x -> 64));
        var blok = new Crafting.Recipe("minecraft:slime_block", 1, 3, 3, java.util.Collections.nCopies(9, List.of("minecraft:slime_ball")), Recipes.CRAFT);
        ok(Gather.piek(new Crafting.Result(List.of(new Crafting.Step(blok, 200, java.util.Collections.nCopies(9, "minecraft:slime_ball"))), Map.of("minecraft:slime_ball", 1800), Map.of()), x -> 64) == 29, "portie: 200 slime blocks past in 29 vakken");
        ok(Gather.volMetZelf(1117, 2) && !Gather.volMetZelf(1117, 20) && !Gather.volMetZelf(100, 2), "tas vol met het item zelf: eerst inpakken");
        ok(Galerij.loont("minecraft:stone", 96) && !Galerij.loont("minecraft:stone", 40) && !Galerij.loont("minecraft:sand", 500), "een gang van 3 breed alleen voor veel steen");
        var vk = Galerij.vakken(1, 0); ok(vk.length == 9 && java.util.Arrays.stream(vk).allMatch(v -> v[0] == 0 && Math.abs(v[2]) <= 1 && v[1] >= 0 && v[1] <= 2) && vk[0][2] == 0 && vk[1][2] == 0, "eerst het midden van de plak, dan de zijkanten");
        ok(Galerij.toetsen(0, 1, 0)[0] && !Galerij.toetsen(0, 1, 0)[2] && Galerij.toetsen(0, 1, 180)[1] && Galerij.toetsen(1, 0, 0)[2] && Galerij.toetsen(-1, 0, 0)[3], "naar het midden schuiven zonder om te draaien");
        var nat = List.of(new int[] { 10, 30, 10 }); ok(Galerij.dichtbij(nat, 14, 30, 14, 6) && !Galerij.dichtbij(nat, 17, 30, 10, 6), "geen nieuwe gang vlak bij water dat ik al tegenkwam");
        var pt = Galerij.dichtst(new double[] { .5, 1.62, .5 }, new double[] { 0, 0, 1 }, new int[] { 0, 1, 2 }); ok(Math.abs(pt[2] - 2.02) < 1e-9 && Math.abs(pt[0] - .5) < 1e-9 && Math.abs(pt[1] - 1.62) < 1e-9, "mikken waar ik al kijk");
        ok(Resources.Seek.cost(200, 0, 0) < Resources.Seek.cost(100, 30, 0) && Resources.Dig.patch(false, false) > Resources.Dig.patch(true, false), "liever open grasland dan een bos dichterbij, en grotere stukken dirt in één keer");
        var hops = new HashSet<String>(); boolean steps1 = true; for (int k = 0; k < 25; k++) { var a = Wide.hop(k); var b = Wide.hop(k + 1); hops.add(a[0] + "," + a[1]); steps1 &= Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) == 1; }
        ok(hops.size() == 25 && steps1 && hops.stream().allMatch(q -> q.matches("-?[0-2],-?[0-2]")), "verkennen: in vierkanten om het beginpunt, nooit twee keer hetzelfde stuk");
        ok("minecraft:lava".equals(Resources.blockFor("minecraft:lava_bucket")) && "minecraft:cobweb".equals(Resources.blockFor("minecraft:cobweb")) && Resources.floods("minecraft:sand") && !Resources.floods("minecraft:clay"), "lava buckets en cobweb haalt hij zelf, sand liever droog");
        var round = new Coach.Watch(); long circ = -1; for (long t = 1000; t < 200_000 && circ < 0; t += 50) if (!round.check(t, 8 * Math.cos(t / 1000.0), 70, 8 * Math.sin(t / 1000.0), 5, -1, false).isEmpty()) circ = t;
        ok(circ > 100_000 && circ < 130_000, "meekijken: rondjes door hetzelfde stuk vallen op, ook als er niets te tellen is");
        ok("minecraft:obsidian".equals(Resources.blockFor("minecraft:obsidian")) && "minecraft:water".equals(Resources.blockFor("minecraft:water_bucket")), "obsidian en water buckets haalt hij zelf");
        ok(Brain.tooFar(63_951, -109_654) && !Brain.tooFar(1700, 900), "een verre reis begint nooit vanzelf");
        ok(Skills.inside(20, 2, true, false) && !Skills.inside(20, 20, true, false) && !Skills.inside(20, 2, true, true) && Skills.inside(20, 20, false, true), "ingang: boven de handelshal is niet binnen, een open farm wel");
        ok(Resources.baseName("base1") && Resources.baseName("Smelter") && !Resources.baseName("birch bos") && !Resources.baseName("lava vindplaats") && Skills.Chop.BASE >= 48, "bomen bij de basis laat hij staan");
        ok(Skills.mustFlee(9, 1, false) && Skills.mustFlee(12, 1, false) && Skills.mustFlee(16, 4, false) && !Skills.mustFlee(13, 1, false) && Skills.mustFlee(20, 1, true) && Skills.mustFlee(5, 0, false) && !Skills.mustFlee(9, 0, false), "weinig levens of een creeper: weg in plaats van vechten");
        ok("minecraft:oak_leaves".equals(Resources.blockFor("minecraft:oak_leaves")) && Resources.blockFor("minecraft:oak_sapling") == null, "leaves haalt hij zelf, met shears");
        ok("minecraft:nether_quartz_ore".equals(Resources.blockFor("nether_quartz_ore")) && Resources.needsSilk("minecraft:nether_quartz_ore") && !Resources.needsSilk("minecraft:quartz") && Resources.needsSilk("ice"), "het quartz ore-blok zelf: met Silk Touch");
        ok(Resources.margin(68) == 76 && Resources.margin(4) == 4 && Resources.margin(400) == 450, "nether: iets meer meenemen dan nodig");
        var flown = new ArrayList<int[]>(); for (int k = 0; k < 9; k++) Crumbs.add(flown, new int[] { k * 2, 70, 0, k < 5 ? 1 : 0 }, 99);
        var flownBack = Crumbs.back(flown, flown.size() - 1); ok(flownBack.getLast()[3] == 1 && flownBack.getFirst()[3] == 0 && flownBack.size() == 17, "spoor uit de nether onthoudt waar ik vloog");
        var fm = new Memory(); fm.fire("n", 1, 2, 3, 0, 100); fm.fire("n", 1, 2, 3, 10, 100); fm.fire("n", 4, 5, 6, 0, 60);
        boolean fmDirty = fm.dirty(); var fm2 = Memory.fromJson(fm.toJson()); ok(fmDirty && fm2.fire("n", 101).size() == 1 && fm2.fire("n", 101).getFirst()[3] == 10 && fm2.fire("o", 101).isEmpty() && fm2.fire("n", 200).isEmpty(), "vuurplekken blijven bewaard na een herstart, 30 dagen");
        var own1 = new Memory(); own1.ownStore("o", new int[] { 1, 2, 3, 4, 5 }); own1.ownGear("p", Map.of("x", 2)); own1.trail("p", List.of(new int[] { 1, 2, 3 }, new int[] { 1, 3, 3 }));
        var own2 = Memory.fromJson(own1.toJson()); ok(own2.ownStore("o") != null && own2.ownStore("o")[4] == 5 && own2.ownGear("p").equals(Map.of("x", 2)) && own2.trail("p").size() == 2, "eigen opslag, eigen gear en mijn spoor blijven na een herstart");
        String fromJson = ""; try { var src = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/nl/timon/aispeler/Memory.java")); fromJson = src.substring(src.indexOf("static Memory fromJson(")); } catch (java.io.IOException e) { throw new RuntimeException(e); }
        for (var fd : Memory.Data.class.getDeclaredFields()) if (!fd.isSynthetic()) ok(fromJson.contains("d." + fd.getName()), "geheugen leest ook " + fd.getName() + " weer in");
        ok(Resources.Dig.Route.walkable(1) && Resources.Dig.Route.walkable(.5) && !Resources.Dig.Route.walkable(1.5) && !Resources.Dig.Route.walkable(.0625), "gang: niet over een fence of een carpet zonder vloer");
        ok(Creepers.go(4, 1, 1) && Creepers.go(11, 0, 2) && !Creepers.go(11, 0, 1) && !Creepers.go(9, .8, 3) && !Creepers.go(13, 0, 9), "creeper: weg als hij dichtbij is of als ik stil hang, niet bij voorbijvliegen");
        ok(Creepers.score(28, 0, 8, 0) > Creepers.score(-28, 0, 8, 0) && Creepers.score(28, 0, 8, 0) > Creepers.score(46, 0, 8, 0), "creeper: weglokken naar zijn eigen kant");
        ok(World.tall(1.5) && !World.tall(1) && !World.tall(.5) && !World.tall(.9375), "een fence of wall telt als muur, niet als vloer");
        ok(Plan.mendOrder("zet mending op je tools") instanceof Plan.MendingOp && Plan.mendOrder("Zet mending op je eigen tools en repareer ze.") instanceof Plan.MendingOp && Plan.mendOrder("repareer") instanceof Plan.Repareer
            && Plan.mendOrder("repareer je tools bij de xp farm") instanceof Plan.Repareer && Plan.mendOrder("repareer de brug") == null && Plan.mendOrder("zet mending op mijn helmet") == null, "zet mending op je tools, repareer je tools");
        var mt = List.of(new MendTools.Tool("minecraft:diamond_pickaxe", Map.of("minecraft:fortune", 3), 900, 1), new MendTools.Tool("minecraft:diamond_pickaxe", Map.of("minecraft:silk_touch", 1), 900, 1), new MendTools.Tool("minecraft:diamond_pickaxe", Map.of(), 1500, 0),
            new MendTools.Tool("minecraft:diamond_sword", Map.of("minecraft:mending", 1), 10, 1), new MendTools.Tool("minecraft:diamond_sword", Map.of(), 1500, 0), new MendTools.Tool("minecraft:netherite_axe", Map.of(), 2000, 0),
            new MendTools.Tool("minecraft:bow", Map.of(), 300, 0), new MendTools.Tool("minecraft:diamond_shovel", Map.of(), 300, 63), new MendTools.Tool("minecraft:diamond_axe", Map.of(), 300, 0), new MendTools.Tool("minecraft:diamond_axe", Map.of(), 700, 0));
        ok(MendTools.pick(mt).equals(List.of(0, 1, 9, 6)), "Mending: van elke soort de beste, niet op netherite, te dure of al goede tools");
        ok(MendTools.cost(5, 0, 18) == 108 && MendTools.cost(2, 5, 18) == 36 && MendTools.afford(5, 0, 18, 60) == 2 && MendTools.afford(5, 0, 18, 20) == 0, "Mending: emeralds voor books en bookshelves");
        long gn = 1_000_000;
        ok(Brain.charge(gn, 0, gn - 100, 0, 0, 20, false) && Brain.charge(gn, 0, gn - 90_000, gn - 95_000, 0, 20, false) && Brain.charge(gn, gn - 40_000, 0, 0, 0, 20, false), "op mezelf passen: na een opdracht of besturing van buiten, en als niemand speelt");
        ok(!Brain.charge(gn, 0, gn - 100, gn - 50, 0, 3, true) && !Brain.charge(gn, 0, gn - 90_000, gn - 30_000, 0, 3, true) && !Brain.charge(gn, 0, gn - 9000, 0, gn - 1000, 3, true) && !Brain.charge(gn, 0, 0, gn - 90_000, 0, 20, true)
            && Brain.charge(gn, 0, 0, gn - 90_000, 0, 10, true), "op mezelf passen: niet als jij speelt, wel als je weg bent en bijna doodgaat");
        ok(Skills.farWalk(193, 900) && !Skills.farWalk(60, 8) && !Skills.farWalk(20, 18), "lang lopen wordt vliegen, een omweg door de deur niet");
        ok(Skills.FlyRoute.lostCount(2, 1, 5000) == 3 && Skills.FlyRoute.lostCount(2, 20, 5000) == 1 && Skills.FlyRoute.lostCount(2, 1, 300_000) == 1, "drie keer geen vrije weg op dezelfde plek telt door");
        ok(!Skills.Flee.healed(16, true, 100) && Skills.Flee.healed(19, true, 100) && !Skills.Flee.healed(10, false, 100) && Skills.Flee.healed(10, false, 700), "vluchten duurt tot ik bijna heel ben");
        ok(Brain.lavaDanger(true, false, false) && !Brain.lavaDanger(false, true, false) && Brain.lavaDanger(false, true, true), "brandend zonder lava in de overworld is geen ontsnapping uit lava");
        // --- base wisselen ---
        for (var z : List.of("dit is mijn nieuwe base", "Dit is nu mijn base.", "hier is mijn nieuwe base", "mijn nieuwe base is hier", "onthoud dit als mijn nieuwe base", "dit wordt onze basis", "vanaf nu is dit mijn base"))
            ok(Plan.baseOrder(z) instanceof Plan.BaseOrder o && o.naam() == null && o.plek() == null && !o.bekend() && !o.vraag(), "nieuwe base: " + z);
        ok(Plan.baseOrder("dit is mijn nieuwe base genaamd eiland").naam().equals("eiland") && Plan.baseOrder("dit is base2").naam().equals("base2"), "nieuwe base met naam");
        ok(Plan.baseOrder("mijn nieuwe base is op 10 64 -20").plek().equals(new Plan.Pos(10, 64, -20)), "nieuwe base op afstand");
        ok(Plan.baseOrder("mijn base is weer base1").bekend() && Plan.baseOrder("gebruik eiland als mijn base").naam().equals("eiland"), "terug naar een bekende base");
        ok(Plan.baseOrder("waar is mijn base?").vraag(), "waar is mijn base");
        for (var z : List.of("dit is mijn xp farm", "ruim de base op", "ga naar base1", "base1", "bouw een base", "dit als base1 kist")) ok(Plan.baseOrder(z) == null, "geen base-opdracht: " + z);
        var bm = new Memory(); String ow = "minecraft:overworld";
        ok(bm.home(ow) == null && bm.baseName(ow, 0, 64, 0).equals("base1"), "zonder base: de eerste heet base1");
        bm.remember("base1", ow, 0, 64, 0, 1); bm.remember("kistenrij", ow, 20, 64, 0, 1);
        ok(bm.homeName(ow).equals("base1") && !bm.homeSet(ow) && bm.row(ow).x() == 20, "base1 blijft de base zolang je niets kiest");
        ok(bm.baseName(ow, 10, 64, 10).equals("base1") && bm.baseName(ow, 5000, 64, 0).equals("base2"), "naam van een nieuwe base");
        bm.remember("base2", ow, 5000, 64, 0, 1); ok(bm.homeName(ow).equals("base1"), "een plek onthouden wisselt niet van base");
        bm.chooseHome("base2"); bm = Memory.fromJson(bm.toJson());
        ok(bm.homeName(ow).equals("base2") && bm.homeSet(ow), "gekozen base ook na een herstart");
        ok(bm.row(ow) == null && bm.rowName().equals("kistenrij 2"), "de kistenrij van de oude base doet niet mee");
        bm.remember("kistenrij 2", ow, 5020, 64, 0, 1); ok(bm.row(ow).x() == 5020, "kistenrij bij de nieuwe base");
        bm.chooseHome("base1"); ok(bm.home(ow).x() == 0 && bm.row(ow).x() == 20, "terug naar base1 met zijn eigen kistenrij");
        ok(bm.home("minecraft:the_nether") == null, "base geldt per dimensie");
        bm.chooseHome("base2"); bm.forget("base2"); ok(bm.homeName(ow).equals("base1"), "vergeten base: terug naar base1");
        var shovelOrder = new Plan.GearSet(1, false, false, true, false, true, "minecraft:diamond_shovel", Map.of("minecraft:mending", 1), "1 2 3"); var askedFor = List.<Plan.Step>of(shovelOrder);
        ok(Plan.enlarges(new Plan.GearSet(1, true, true, false, false, true), askedFor) && !Plan.enlarges(shovelOrder, askedFor) && Plan.enlarges(new Plan.Maak("diamond_pickaxe", 1), askedFor)
            && !Plan.enlarges(new Plan.Maak("crafting_table", 1), askedFor) && Plan.enlarges(new Plan.Mijn("diamond", 70), askedFor), "noodplan: maakt de opdracht nooit groter");
        ok(DigOut.first(36, 5, 64) && DigOut.first(5, 200, 60) && !DigOut.first(3, 10, 30) && !DigOut.first(2, 100, 20), "reis van onder de grond: eerst naar boven, behalve naar een plek hier beneden");
        Gear.wish(null, null); ok(Gear.lacks("shovel", Map.of("minecraft:efficiency", 5, unb, 3)).isEmpty(), "na de opdracht geldt de gewone lijst weer");
    }
    static void coach() {
        var all = java.util.EnumSet.allOf(Coach.Act.class);
        var y1 = new Coach.Watch(); var y2 = new Coach.Watch(); var y3 = new Coach.Watch(); var y4 = new Coach.Watch(); long hole = -1, junk = -1, work = -1, fly = -1;
        for (int t = 0; t < 20 * 300; t++) {
            long now = 1000 + t * 50L;
            if (hole < 0 && !y1.check(now, t / 20 % 4, 64, 0, 5, -1, false).isEmpty()) hole = t / 20;
            // Wel bijvangst en heen en weer, maar het gevraagde item komt er niet bij.
            if (junk < 0 && !y2.check(now, t / 100 % 2 * 20, 64, 0, t / 40, 7, false).isEmpty()) junk = t / 20;
            if (work < 0 && !y3.check(now, 0, 64, 0, t / 600, t / 600, false).isEmpty()) work = t / 20;
            if (fly < 0 && !y4.check(now, t * .5, 64, 0, 5, -1, false).isEmpty()) fly = t / 20;
        }
        ok(hole >= 58 && hole <= 63 && junk >= 88 && junk <= 92 && work < 0 && fly < 0, "meekijken: gat na 60 s, alleen bijvangst na 90 s, gewoon werk en vliegen nooit: " + hole + " " + junk + " " + work + " " + fly);
        String k = Coach.key("minecraft:the_nether", "Afgraven: nether_quartz_ore (12/900)", "er komt niets bij");
        ok(k.equals(Coach.key("minecraft:the_nether", "Afgraven: nether_quartz_ore (640/900)", "er komt niets bij")) && !k.matches(".*\\d.*"), "meekijken: zelfde probleem zonder aantallen of plekken: " + k);
        var a = new Coach();
        ok(a.next(k, all, false) == Coach.Act.ANDERE_PLEK && a.next(k, all, false) == Coach.Act.OPEN_RUIMTE, "meekijken: eerst de vaste oplossingen");
        a.advice = Coach.parse("Hier: {\"actie\": \"opnieuw\", \"waarom\": \"x\"}", all);
        ok(a.next(k, all, false) == Coach.Act.OPNIEUW && a.solved() == Coach.Act.OPNIEUW, "meekijken: daarna de keuze van het taalmodel");
        var b = new Coach(); b.fromJson(a.toJson());
        ok(b.next(k, all, false) == Coach.Act.OPNIEUW, "meekijken: wat hielp komt de volgende keer meteen, ook na opnieuw starten");
        int n = 1; while (b.next(k, all, false) != null) n++;
        ok(n == Coach.MAX, "meekijken: stopt na " + Coach.MAX + " pogingen: " + n);
        ok(Coach.parse("{\"actie\":\"spring_in_lava\"}", all) == null && Coach.parse("geen idee", all) == null && Coach.parse("{\"actie\":\"overslaan\"}", java.util.EnumSet.of(Coach.Act.TERUG)) == null, "meekijken: alleen acties uit de lijst");
        var t1 = new Coach(); t1.taught(k, Coach.Act.OVERSLAAN); t1.solved();
        ok(t1.next(k, all, false) == Coach.Act.OVERSLAAN, "meekijken: wat de speler leerde komt de volgende keer eerst");
        t1.unsolved(k); ok(t1.problems().size() == 1, "hulplijst: niet opgelost staat erop"); t1.solved(); ok(t1.problems().isEmpty(), "hulplijst: opgelost gaat eraf");
        ok(Coach.command("andere plek") == Coach.Act.ANDERE_PLEK && Coach.command("kom eruit") == Coach.Act.OPEN_RUIMTE && Coach.command("sla dit item over") == Coach.Act.OVERSLAAN
            && Coach.command("ga naar base1") == null && Coach.command("mine 20 diamonds") == null && Coach.command("ga terug") == null, "ingrijpen in de chat: alleen de korte zinnen");
        ok(Kennis.pick("Smelten: glass in de smelter", 3).getFirst().contains("cobblestone") && Kennis.pick("xyz", 3).isEmpty() && Kennis.pick("nether lava quartz kist enchant smelter gat", 4).size() == 4, "kennis: alleen wat erbij past");
        ok(GearSet.belongs(List.of("x [a]"), "x [a]", 1, 0) && !GearSet.belongs(List.of("x [a]"), "x [b]", 1, 0) && !GearSet.belongs(List.of("x [a]"), "x [a]", 0, 0) && !GearSet.belongs(List.of("x [a]"), "x [a]", 1, 1) && !GearSet.belongs(List.of(), "y", 1, 0), "set hervatten: alleen stukken van de set uit de kist");
        Stations.Trade.PRICES.put("minecraft:depth_strider#3", 37);
        ok(Gear.price("minecraft:depth_strider", 3) == 37 && Gear.price("minecraft:mending", 1) == Gear.BOOK_PRICE, "books: de echte prijs onthouden"); Stations.Trade.PRICES.clear();
        ok(Gather.gaps(Map.of("a", 64, "b", 10, "c", 5), Map.of("a", 70, "b", 10), Map.of("a", 60, "b", 12)).equals(Map.of("a", 4)), "natellen: alleen wat ik dacht te hebben en er niet ligt");
        ok(Gather.spareIndex(List.of("_pickaxe", "_pickaxe", "_pickaxe", "_axe", "_shovel", "_shovel"), List.of(new int[] { 70, 0 }, new int[] { 75, 1 }, new int[] { 50, 0 }, new int[] { 60, 0 }, new int[] { 60, 0 }, new int[] { 60, 0 })).equals(List.of(2, 5)),
            "tools opbergen: beste en Silk Touch blijven, van twee gelijke blijft er een");
        // Rivier dichtbij (smal), groter stuk ijs verderop; onder een oceaan geen grot.
        Biomes.Gen gen = (x, y, z) -> x > 990 && x < 1300 ? "frozen_river" : y < 60 && x < -300 ? "lush_caves" : x < -300 && x > -700 ? "ocean" : "plains";
        var iceW = new Biomes.Where(List.of("frozen_river"), false); var mossW = new Biomes.Where(List.of("lush_caves"), true);
        var s1 = Biomes.search(gen, iceW, 0, 0, List.of()); var s2 = Biomes.search(gen, mossW, 0, 0, List.of()); var s3 = Biomes.search(gen, iceW, 0, 0, List.of(new int[] { s1.x(), s1.z() }));
        ok(s1.x() > 990 && s1.x() < 1100 && s2.x() <= -700 && s2.x() > -800 && s3 != null && Math.hypot(s3.x() - s1.x(), s3.z() - s1.z()) >= 256, "biomes: dichtstbijzijnde stuk, niet onder water, daarna een andere plek: " + s1 + " " + s2 + " " + s3);
        ok(Biomes.search((x, y, z) -> "plains", iceW, 0, 0, List.of()) == null && Biomes.under("minecraft:moss_block") && Biomes.knows("minecraft:warped_stem") && Resources.blockFor("minecraft:powder_snow_bucket").equals("minecraft:powder_snow"), "biomes: niets gevonden is null");
        ok(Brain.notHere("Geen vrijliggend moss_block gevonden (niet bij je basis). 0 gehaald.") && Brain.notHere("Geen warped boom binnen 96 blokken.") && !Brain.notHere("Ik kom niet verder; er zit iets in de weg."), "meekijken: niet in de buurt is iets anders dan vastzitten");
        ok(WorldMap.leftover("server-x-kaart-minecraft_overworld.tmp.bin.gz") && WorldMap.leftover("server-x-kaart-minecraft_overworld.bin.gz.tmp") && !WorldMap.leftover("server-x-kaart-minecraft_overworld.bin.gz"), "halve kaartbestanden herkennen");
        ok(Skills.mineId("netherite_pickaxe") && Skills.mineId("minecraft:netherite_sword") && !Skills.mineId("netherite_ingot") && !Skills.mineId("netherite_scrap") && !Skills.mineId("netherite_upgrade_smithing_template") && !Skills.mineId("diamond_pickaxe"), "netherite tools en wapens blijven van timon");
        var go = Plan.gearOrders("maak diamond tools en een extra diamond armor set");
        ok(go.equals(List.of(new Plan.GearSet(1, false, true, false, false, true), new Plan.GearSet(1, true, false, true, false, true))), "tools en een extra armor set in één opdracht: " + go);
        ok(Plan.gearOrders("maak een extra armor set").equals(List.of(new Plan.GearSet(1, true, false, true, false))) && Plan.gearOrders("diamond set").isEmpty() && Plan.gearOrders("maak een kist en een extra deur").isEmpty(), "gewone gear-opdracht blijft één stap");
        ok(Resources.blockFor("minecraft:glowstone") == null && "minecraft:glowstone".equals(Resources.blockFor("minecraft:glowstone_dust")) && Resources.blockFor("minecraft:snow_block") == null
            && !Resources.Dig.builtId("minecraft:snow_block") && Resources.Dig.builtId("minecraft:iron_block") && Skills.underwater("minecraft:kelp") && !Skills.underwater("minecraft:sand"), "glowstone en snow via dust en snowballs, kelp onder water");
        ok(Brain.enoughNear(16, 64) && !Brain.enoughNear(15, 64) && !Brain.enoughNear(0, 0), "lapis: niet ver weg als er dichtbij genoeg ligt");
        {
            // Een lange gang graven met een volle inventaris: verplaatsing telt. En een gang (-1) breekt meekijken niet af, daarna telt hij gewoon weer.
            var y = new Brain.Yield(); var w = new Coach.Watch(); boolean dig = false, walk = false; long after = -1;
            for (int t = 0; t < 20 * 300; t++) if (!y.check(1000 + t * 50L, t / 20.0, 27, 0, 5, "diamond_ore (0/15)", true, true).isEmpty()) dig = true;
            for (int t = 0; t < 20 * 300; t++) if (!w.check(1000 + t * 50L, t / 20.0, 27, 0, 5, -1, false).isEmpty()) walk = true;
            for (int t = 0; t < 20 * 120 && after < 0; t++) if (!w.check(301_000 + t * 50L, 300 + t / 100 % 2 * 20, 27, 0, 5, 0, false).isEmpty()) after = t / 20;
            ok(!dig && !walk && after >= 88 && after <= 92, "gang graven is voortgang, daarna zonder ore na 90 s ingrijpen: " + dig + " " + walk + " " + after);
        }
        ok(Resources.Kit.fits("minecraft:iron_pickaxe", "minecraft:diamond_ore") && !Resources.Kit.fits("minecraft:stone_pickaxe", "minecraft:diamond_ore") && Resources.Kit.fits("minecraft:stone_pickaxe", "minecraft:lapis_ore")
            && !Resources.Kit.fits("minecraft:iron_pickaxe", "minecraft:ancient_debris") && !Resources.Kit.fits("minecraft:iron_axe", "minecraft:diamond_ore")
            && Resources.shovels(10) == 0 && Resources.shovels(80) == 1 && Resources.shovels(500) == 3 && Resources.shovels(5000) == 8 && Resources.Kit.extra(8) == 2 && Resources.Kit.extra(250) == 1 && Resources.Kit.extra(1500) == 0
            && Resources.Kit.wanted(100, 0).isEmpty() && Resources.Kit.wanted(30, 100).isEmpty() && Resources.Kit.wanted(30, 0).getFirst().equals("minecraft:stone_pickaxe") && Resources.Kit.wanted(0, 100).equals(List.of("minecraft:iron_pickaxe")), "genoeg pickaxe voor een mijnreis");
        {
            // Mijn eigen trap ligt open, maar begint 30 blokken verderop: die nemen, niet recht omhoog hakken. Zonder trap: geen open weg.
            DigOut.Grid stair = (x, y, z) -> y >= 64 ? 0 : z != 0 ? 1 : x >= 0 && x <= 30 && y >= 16 && y <= 18 ? 0 : x > 30 && y >= x - 14 && y <= x - 12 ? 0 : 1;
            var so = new DigOut.Search(0, 16, 0, stair, (x, y, z) -> y >= 64 ? 1 : 0, 64); so.openOnly = true; int ro; do ro = so.step(400); while (ro == 0);
            var sn = new DigOut.Search(0, 16, 0, (x, y, z) -> y >= 64 ? 0 : z == 0 && x >= 0 && x <= 30 && (y == 16 || y == 17) ? 0 : 1, (x, y, z) -> y >= 64 ? 1 : 0, 64); sn.openOnly = true; int rn; do rn = sn.step(400); while (rn == 0);
            ok(ro == 1 && so.path.stream().allMatch(q -> stair.at(q[0], q[1], q[2]) == 0) && so.path.getLast()[0] > 60 && rn == -1, "naar boven door mijn eigen trap: " + ro + " " + so.path.size() + " " + rn);
        }
        ok(Skills.Replan.chest("Bij die kist is lava of vuur; ik pak het ergens anders.") && Skills.Replan.chest("Ik kan niet bij de kist komen, hij is niet te bereiken.")
            && !Skills.Replan.chest("Om 2x iron_pickaxe te craften mis ik 5x iron_ingot, en ik ken geen kist waar dat in zit.") && !Skills.Replan.chest(null), "andere kist als deze niet kan");
        owned();
        ok(Gear.dubbel(java.util.Set.of("minecraft:fortune"), List.of(java.util.Set.of("minecraft:fortune", "minecraft:mending"))) && !Gear.dubbel(java.util.Set.of("minecraft:silk_touch"), List.of(java.util.Set.of("minecraft:fortune"))) && !Gear.dubbel(java.util.Set.of("minecraft:fortune"), List.of()), "geen twee netherite pickaxes met dezelfde enchant");
        ok(Schuil.moet(14, 1) && Schuil.moet(5, 4) && !Schuil.moet(15, 4) && !Schuil.moet(5, 0), "schuilen voor phantoms onder de 14 levens");
        ok(Schuil.klaar(19, true, 0) && !Schuil.klaar(12, true, 9999) && !Schuil.klaar(12, false, 100) && Schuil.klaar(12, false, 601), "pas onder het dak weg als ik weer heel ben, of zonder eten als ze weg zijn");
        ok(Schuil.deksel("minecraft:dirt", false) && !Schuil.deksel("minecraft:cobblestone", false) && Schuil.deksel("minecraft:cobblestone", true), "een deksel dat ik er zelf weer af krijg");
        ok(Brain.foodCost(20, 2) > Brain.foodCost(100, 64) && Brain.foodCost(20, 2) > Brain.foodCost(300, 64) && Brain.foodCost(20, 10) < Brain.foodCost(300, 64), "liever een kist met genoeg eten");
        ok(Raap.waarde("minecraft:netherite_boots") < Raap.waarde("minecraft:white_shulker_box") && Raap.waarde("minecraft:bow") < Raap.waarde("minecraft:basalt"), "na doodgaan eerst mijn gear oprapen");
        b.fromJson("kapot{"); b.clear(); ok(b.next(k, java.util.EnumSet.noneOf(Coach.Act.class), false) == null, "meekijken: zonder mogelijke acties niets");
    }
}
