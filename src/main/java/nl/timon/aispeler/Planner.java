package nl.timon.aispeler;

import com.google.gson.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Vraagt het lokale taalmodel (Ollama, LM Studio of iets anders met een OpenAI-compatibele API) om een plan.
 * Het model antwoordt alleen met bouwstenen; {@link Plan} controleert die voordat er iets gebeurt. */
final class Planner {
    static final String SYSTEM = """
        Je bent de planner van een AI-speler in Minecraft. De speler geeft een opdracht in gewone taal (meestal Nederlands).
        Je antwoordt met precies één JSON-object en verder niets. Kies alleen uit deze bouwstenen:

        {"actie":"ga_naar","plek":"<bekende plek>"}  of  {"actie":"ga_naar","doel":[x,y,z]}
        {"actie":"graaf_gebied","van":[x,y,z],"tot":[x,y,z],"blok":"alles"|"<blok-id>"}  (groot mag: tot 1024 breed en 400 hoog, de AI deelt het zelf op)
        {"actie":"graaf_gebied","selectie":"markering"|"minihud"|"litematica","blok":"alles"}  (markering: met hoeken aangewezen; minihud: de box van MiniHUD; litematica: de Litematica-selectie)
          Met "blok":"water" (of "lava") haal je het water uit het gebied: laag voor laag dichtzetten en weer weghakken.
        {"actie":"hak_bomen","aantal":<stammen>,"straal":<blokken, standaard 24>}
        {"actie":"haal_uit_kist","item":"<item-id>","aantal":<n>,"plek":"<optioneel: x y z of naam van de kist>"}
        {"actie":"leg_in_kist","item":"alles"|"<item-id>","aantal":<optioneel, anders alles>,"plek":"<bekende plek, optioneel>"}
        {"actie":"beweeg","noord":<n>,"zuid":<n>,"oost":<n>,"west":<n>,"omhoog":<n>,"omlaag":<n>,"vliegen":true|false}  (ten opzichte van de speler; laat richtingen weg die 0 zijn; vliegen=true als de speler vliegt of wil vliegen. Verplaatsen gaat standaard vliegend; de AI zet vliegen zelf aan met de vliegtoets, dus gebruik druk_toets daarvoor alleen als de speler zelf om een toets vraagt)
        {"actie":"druk_toets","toets":"<letter, cijfer of f1-f12>"}  (een sneltoets van een mod, bijvoorbeeld "v" om Meteor Flight aan te zetten als de speler dat zegt)
        {"actie":"eet"}
        {"actie":"verwerk","item":"<item-id>","aantal":<n>}  (in een machine die bij "Machines" staat, bijvoorbeeld de smelter: erin, wachten, resultaat ophalen)
        {"actie":"verzamel_materialen","naam":"<schematic, leeg = geselecteerde>","shulkers":<true als hij shulkerboxen wil>,"shulker_label":"<label van de kisten of shulkers waar het in moet, letterlijk zoals hij het zegt, ook een reeks zoals 'sh1 tot sh5'>","kist":"<label van de kist waar hij daarna de gevulde shulkers in moet leggen, of leeg>","keer":<hoe vaak, bv. 5 bij \"5x de schematic\", anders 1>}  (alle items van een Litematica-schematic uit kisten en shulkers halen, craften/smelten/zagen wat ontbreekt, in zijn gelabelde kisten/shulkers, of in eigen nieuwe kisten of shulkerboxen)
        {"actie":"gebruik_farm","naam":"<farm uit 'Farms en precieze plekken'>","minuten":<n>}  (precies op de plek, houding en kijkrichting, en doen wat de speler daar doet)
        {"actie":"repareer"}  (naar de xp-farm, mobs slaan tot gereedschap met Mending weer heel is; gebeurt ook vanzelf als het bijna op is)
        {"actie":"mending_op_tools"}  (Mending op de tools die jij zelf gebruikt en ze daarna repareren; verdient de emeralds zelf met iron en pakt niets uit kisten)
        {"actie":"mine_erts","item":"diamond"|"lapis_lazuli","aantal":<n>}  (zelf diep in de grond minen, ver van de base; alleen diamonds en lapis)
        {"actie":"gear_set","aantal":<sets>,"soort":"armor"|"tools"|"alles","materiaal":"netherite"|"diamond","extra":true|false}  (hele sets netherite gear maken, enchanten en afleveren; doet alles zelf: ancient debris, templates, books, anvil. extra=true: voor in een kist, false: voor de speler zelf)
        {"actie":"opruimen"}  (inventaris gesorteerd in kisten: elk item naar een kist waar het al in zit, de rest naar "opslag"; gereedschap en eten blijven)
        {"actie":"wacht","seconden":<n>}
        {"actie":"onthoud_plek","naam":"<naam>"}  (de huidige positie van de speler)
        {"actie":"vraag_gebruiker","vraag":"<korte vraag>"}

        Houd rekening met "Gevaren dichtbij" (lava, water, vallend grind of zand, diepe val) en doe het zoals in "Jouw oplossingen" staat: zo lost de speler zulke dingen zelf op. Graven maakt vrijkomende lava zelf dicht.

        Formaat: {"uitleg":"<één korte zin in het Nederlands>","stappen":[ ... maximaal 8 stappen ... ]}
        Is de opdracht onduidelijk of ontbreekt er iets belangrijks, antwoord dan alleen: {"vraag":"<korte vraag>"}.
        Is het geen opdracht maar uitleg, een regel of een voorkeur ("in die kist zitten mijn bouwblokken", "gebruik nooit mijn
        silk touch op netherrack", "de iron farm staat achter de berg"), doe dan NIETS en antwoord alleen:
        {"onthoud":"<de uitleg kort, in zijn woorden, met coördinaten uit de situatie als hij 'hier' of 'deze' zegt>","antwoord":"<korte bevestiging>"}
        Stelt hij een vraag of praat hij gewoon, antwoord dan alleen: {"antwoord":"<kort antwoord in het Nederlands, op basis van de situatie>"}
        Houd je altijd aan "Wat de speler je uitlegde" in de situatie.
        Gebruik item- en blok-id's zonder "minecraft:", bijvoorbeeld "oak_log" of "cobblestone".
        Noord is -z, zuid +z, oost +x, west -x. Gebruik "beweeg" voor "x blokken naar ..." en nooit ga_naar met plek "hier".
        Eén stack is 64. "Hier" of "daar" betekent de positie of het blok waar de speler naar kijkt.
        De mod regelt zelf gereedschap kiezen, eten bij honger en een volle inventaris wegbrengen; plan dat niet apart.
        Verzin geen plekken of kisten die niet in de situatie staan.
        De speler praat gewoon, met spelfouten en in de spreektaal van Minecraft ("minen", "flyen", "gaan", "even"). Begrijp wat hij bedoelt
        en vertaal het naar bouwstenen. Vraag alleen iets als het echt niet duidelijk is.

        Voorbeelden:
        Opdracht: zet flight aan met v en vlieg 20 naar het noorden en 3 omhoog  (Vliegt nu: nee)
        {"uitleg":"Flight aan en 20 noord, 3 omhoog vliegen.","stappen":[{"actie":"druk_toets","toets":"v"},{"actie":"beweeg","noord":20,"omhoog":3,"vliegen":true}]}
        Opdracht: vlieg 50 blokken oost  (Vliegt nu: ja)
        {"uitleg":"50 blokken naar het oosten vliegen.","stappen":[{"actie":"beweeg","oost":50,"vliegen":true}]}
        Opdracht: loop 10 blokke naar links  (kijkrichting north)
        {"uitleg":"10 blokken naar links (west) lopen.","stappen":[{"actie":"beweeg","west":10}]}
        Opdracht: mine het gebied in de minihud box uit
        {"uitleg":"De MiniHUD-box uitgraven.","stappen":[{"actie":"graaf_gebied","selectie":"minihud","blok":"alles"}]}
        Opdracht: haal 2 stacks cobble uit de kist en ga dan terug naar basis
        {"uitleg":"Cobblestone halen en terug.","stappen":[{"actie":"haal_uit_kist","item":"cobblestone","aantal":128},{"actie":"ga_naar","plek":"basis"}]}
        Opdracht: hak een paar bomen
        {"uitleg":"Bomen hakken.","stappen":[{"actie":"hak_bomen","aantal":16}]}
        Links en rechts hangen af van de kijkrichting (north: links = west, rechts = oost; south: links = oost; east: links = noord; west: links = zuid).
        """;
    private static final Gson JSON = new Gson();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).proxy(HttpClient.Builder.NO_PROXY).build();
    private final Deque<JsonObject> history = new ArrayDeque<>();

    /** Vraagt een plan; het antwoord komt terug op een achtergrondthread. */
    /** De AI speelt zelf: dezelfde bouwstenen, maar steeds een paar stappen per beurt met terugkoppeling. */
    static final String AGENT = """
        Je BENT een speler in Minecraft. Je speelt zelf, namens de echte speler, om zijn doel te bereiken. Je werkt in beurten:
        elke beurt zie je de situatie en wat er met je vorige stappen gebeurde, en kies je de volgende 1 tot 4 stappen.
        Denk zoals een ervaren speler: kijk wat je hebt en wat er in de buurt is, bedenk wat er nodig is (gereedschap,
        materialen, een werkbank, een plek), los problemen zelf op en probeer iets anders als een stap mislukt.
        Doe het zoals de speler het zelf zou doen: zie "Jouw oplossingen", "Hoe jij klussen aanpakt", zijn routes en farms.

        Antwoord met precies één JSON-object en verder niets:
        {"denk":"<één korte zin: wat je nu doet en waarom>","stappen":[ ... 1 tot 4 bouwstenen ... ],"klaar":true|false,"zeg":"<optioneel, kort bericht aan de speler>"}
        "klaar":true betekent: na deze stappen is het doel bereikt (dan krijg je geen beurt meer). Is het doel al bereikt, geef dan "stappen":[] en "klaar":true.
        Kan het echt niet, of moet de speler iets kiezen: {"vraag":"<korte vraag>"}. Kan het niet veilig: geef "stappen":[], "klaar":true en leg het uit in "zeg".

        Bouwstenen:
        """ + SYSTEM.substring(SYSTEM.indexOf("{\"actie\":\"ga_naar\""), SYSTEM.indexOf("Houd rekening met")) + """
        {"actie":"breek_blok","pos":[x,y,z]}  (één blok breken; de mod kiest zelf het gereedschap)
        {"actie":"plaats_blok","item":"<item-id>","pos":[x,y,z]}  (een blok uit je inventaris op een lege plek zetten)
        {"actie":"craft","item":"<item-id>","aantal":<n>}  (craften uit je inventaris met de recepten die de speler kent; tussenproducten gaan vanzelf; werkbank zoekt of zet hij zelf)
        {"actie":"gebruik_blok","pos":[x,y,z]}  (rechtsklik: deur, knop, hendel, oven, bed...)
        {"actie":"vaardigheid","naam":"<naam van een eigen vaardigheid>"}

        Houd rekening met "Gevaren dichtbij" en "Dichtbij". Gebruik alleen coördinaten, plekken en kisten die in de situatie staan.
        Gebruik item- en blok-id's zonder "minecraft:". Noord is -z, zuid +z, oost +x, west -x. Eén stack is 64.
        De mod regelt zelf gereedschap kiezen, eten bij honger, een volle inventaris wegbrengen en repareren; plan dat niet apart.
        Grote klussen (een gebied uitgraven, bomen hakken, materialen van een schematic) zijn één bouwsteen: gebruik die in plaats van blok voor blok.
        """;
    CompletableFuture<String> agent(Config cfg, String prompt) { return once(cfg, AGENT, prompt); }
    /** Eén losse vraag, zonder de gespreksgeschiedenis. */
    CompletableFuture<String> once(Config cfg, String system, String prompt) {
        return model(cfg).thenCompose(model -> {
            var messages = new JsonArray();
            messages.add(msg("system", system));
            messages.add(msg("user", prompt));
            var body = new JsonObject();
            body.addProperty("model", model);
            body.add("messages", messages);
            body.addProperty("temperature", 0.3);
            body.addProperty("stream", false);
            noThinking(model, body);
            return send(cfg, body);
        });
    }
    /** Een vraag met beelden erbij: om en om een bijschrift en een JPEG. */
    CompletableFuture<String> kijk(Config cfg, String system, String vraag, List<Map.Entry<String, String>> beelden) {
        return model(cfg).thenCompose(model -> {
            var inhoud = new JsonArray(); inhoud.add(deel(vraag));
            for (var b : beelden) {
                inhoud.add(deel(b.getKey()));
                var url = new JsonObject(); url.addProperty("url", "data:image/jpeg;base64," + b.getValue());
                var d = new JsonObject(); d.addProperty("type", "image_url"); d.add("image_url", url); inhoud.add(d);
            }
            var user = new JsonObject(); user.addProperty("role", "user"); user.add("content", inhoud);
            var messages = new JsonArray(); messages.add(msg("system", system)); messages.add(user);
            var body = new JsonObject();
            body.addProperty("model", model); body.add("messages", messages); body.addProperty("temperature", 0.1); body.addProperty("stream", false);
            noThinking(model, body);
            return send(cfg, body);
        });
    }
    private static JsonObject deel(String t) { var o = new JsonObject(); o.addProperty("type", "text"); o.addProperty("text", t); return o; }
    /** Een bericht in het gesprek, met de laatste berichten erbij. */
    CompletableFuture<String> praat(Config cfg, String situation, String getypt) {
        String bericht = Gesprek.typ(getypt);
        return model(cfg).thenCompose(model -> {
            var messages = new JsonArray(); messages.add(msg("system", Gesprek.SYSTEM));
            synchronized (history) { for (var h : history) messages.add(h); }
            messages.add(msg("user", "Situatie:\n" + situation + "\n" + Kennis.block(bericht, 4) + "\nBericht: " + bericht));
            var body = new JsonObject();
            body.addProperty("model", model); body.add("messages", messages); body.addProperty("temperature", 0.2); body.addProperty("stream", false);
            noThinking(model, body);
            return send(cfg, body).thenApply(content -> {
                synchronized (history) {
                    history.add(msg("user", "Bericht: " + bericht)); history.add(msg("assistant", content));
                    while (history.size() > 12) history.removeFirst();
                }
                return content;
            });
        });
    }
    CompletableFuture<String> ask(Config cfg, String situation, String command) {
        return model(cfg).thenCompose(model -> {
            var messages = new JsonArray();
            messages.add(msg("system", SYSTEM));
            synchronized (history) { for (var h : history) messages.add(h); }
            var user = msg("user", "Situatie:\n" + situation + "\n" + Kennis.block(command, 4) + "\nOpdracht: " + command);
            messages.add(user);
            var body = new JsonObject();
            body.addProperty("model", model);
            body.add("messages", messages);
            body.addProperty("temperature", 0.2);
            body.addProperty("stream", false);
            // Denkende modellen (Qwen, gpt-oss) zijn voor een kort plan veel sneller met weinig nadenken.
            noThinking(model, body);
            return send(cfg, body).thenApply(content -> {

                // Korte geschiedenis, zodat een antwoord op een vraag in context blijft.
                synchronized (history) {
                    history.add(msg("user", "Opdracht: " + command));
                    history.add(msg("assistant", content));
                    while (history.size() > 6) history.removeFirst();
                }
                return content;
            });
        });
    }
    /** Denkende modellen (Qwen, gpt-oss) zijn voor een kort plan veel sneller zonder lang nadenken: reasoning_effort
     * laag, en voor Qwen op llama.cpp het denken uit via het chat-sjabloon. */
    static void noThinking(String model, JsonObject body) {
        if (PREFERRED.stream().noneMatch(w -> family(model, w))) return;
        // "none" zet het nadenken uit (llama.cpp met Qwen4, gpt-oss); kent de server of het sjabloon dat niet, dan
        // probeert send() het opnieuw met "low" en daarna zonder.
        body.addProperty("reasoning_effort", "none");
    }
    private CompletableFuture<String> send(Config cfg, JsonObject body) {
        // Weigert de server de denk-instelling (400, of 500 uit het chat-sjabloon), dan eerst "low", daarna zonder.
        var tries = new ArrayList<JsonObject>();
        tries.add(body);
        if (body.has("reasoning_effort")) {
            if (!body.get("reasoning_effort").getAsString().equals("low")) { var low = body.deepCopy(); low.addProperty("reasoning_effort", "low"); tries.add(low); }
            var plain = body.deepCopy(); plain.remove("reasoning_effort"); tries.add(plain);
        }
        return attempt(cfg, tries, 0);
    }
    private CompletableFuture<String> attempt(Config cfg, List<JsonObject> tries, int i) {
        var req = request(cfg, "/chat/completions").timeout(Duration.ofSeconds(cfg.wachttijdSeconden))
            .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(tries.get(i)))).build();
        return http.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenCompose(r -> {
            if ((r.statusCode() == 400 || r.statusCode() == 500) && i + 1 < tries.size()) return attempt(cfg, tries, i + 1);
            if (r.statusCode() / 100 != 2) throw new IllegalStateException("De taalmodel-server draait, maar gaf fout " + r.statusCode() + ": " + shorten(r.body()));
            var o = JsonParser.parseString(r.body()).getAsJsonObject();
            var m = o.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message");
            var ce = m.get("content");
            if (ce == null || ce.isJsonNull() || ce.getAsString().isBlank()) throw new IllegalStateException("Het taalmodel dacht na maar gaf geen antwoord. Probeer het nog eens, of verhoog de wachttijd.");
            return CompletableFuture.completedFuture(ce.getAsString().replaceAll("(?s)<think>.*?</think>", "").strip());
        });
    }
    /** Staat er een model uit de voorkeurslijst op de server? */
    static boolean good(List<String> models) {
        for (String m : models) for (String want : PREFERRED) if (family(m, want)) return true;
        return false;
    }
    /** Laat Ollama een model downloaden (POST /api/pull) en meldt de voortgang. Alleen voor Ollama. */
    CompletableFuture<Void> install(Config cfg, String model, java.util.function.Consumer<String> progress) {
        return models(cfg).handle((l, e) -> null).thenCompose(x -> {
            String base = address(cfg);
            String root = base.endsWith("/v1") ? base.substring(0, base.length() - 3) : base;
            var body = new JsonObject(); body.addProperty("model", model); body.addProperty("stream", true);
            var b = HttpRequest.newBuilder(URI.create(root + "/api/pull")).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(body)));
            if (!cfg.sleutel.isBlank()) b.header("Authorization", "Bearer " + cfg.sleutel);
            return http.sendAsync(b.build(), HttpResponse.BodyHandlers.ofLines()).thenAccept(r -> {
                if (r.statusCode() == 404 || r.statusCode() == 405) throw new IllegalStateException("je server is geen Ollama (bijvoorbeeld llama.cpp); daar kies je het model op de server zelf");
                if (r.statusCode() / 100 != 2) throw new IllegalStateException("Ollama gaf fout " + r.statusCode() + " bij downloaden.");
                var it = r.body().iterator();
                String last = "";
                while (it.hasNext()) {
                    String line = it.next();
                    if (line.isBlank()) continue;
                    var o = JsonParser.parseString(line).getAsJsonObject();
                    if (o.has("error")) throw new IllegalStateException(o.get("error").getAsString());
                    String status = o.has("status") ? o.get("status").getAsString() : "";
                    if (o.has("total") && o.has("completed") && o.get("total").getAsLong() > 0) {
                        long total = o.get("total").getAsLong(), done = o.get("completed").getAsLong();
                        status = "downloaden " + (done * 100 / total) + "% van " + (total >> 30) + " GB";
                    }
                    if (!status.equals(last)) { progress.accept(status); last = status; }
                }
            });
        });
    }
    /** Iets wat buiten het gesprek om gebeurde (een schematic erbij, een les geleerd), zodat "deze" daarna klopt. */
    void gebeurd(String wat, String ik) {
        var o = new JsonObject(); o.addProperty("zeg", ik); o.add("doe", new JsonArray());
        synchronized (history) { history.add(msg("user", wat)); history.add(msg("assistant", o.toString())); while (history.size() > 12) history.removeFirst(); }
    }
    void forget() { synchronized (history) { history.clear(); } }

    /** Alle modellen die de server aanbiedt, om de verbinding te testen. */
    CompletableFuture<List<String>> models(Config cfg) {
        // Eerst het laatst gevonden of ingestelde adres, dan de standaarden, dan zoeken in het thuisnetwerk.
        var tries = new LinkedHashSet<String>();
        if (working != null) tries.add(working);
        tries.add(cfg.adres); tries.add(Config.OLLAMA); tries.add(Config.MS_S1);
        CompletableFuture<List<String>> f = CompletableFuture.failedFuture(new IllegalStateException("start"));
        Throwable[] first = new Throwable[1];
        for (String base : tries) f = f.exceptionallyCompose(e -> { if (first[0] == null && !"start".equals(e.getMessage())) first[0] = e; return models(cfg, base).thenApply(l -> { working = base; return l; }); });
        return f.exceptionallyCompose(e -> CompletableFuture.supplyAsync(Planner::findOnNetwork).thenCompose(found -> {
            if (found == null) return CompletableFuture.failedFuture(new IllegalStateException(
                "Geen taalmodel-server gevonden op " + cfg.adres + ", op deze pc, als ms-s1 of in je thuisnetwerk (Ollama, llama.cpp of LM Studio). Draait hij? Vul anders het adres in op de webinterface (F12)."));
            return models(cfg, found).thenApply(l -> { working = found; return l; });
        })).orTimeout(90, java.util.concurrent.TimeUnit.SECONDS);
    }
    void forgetAddress() { working = null; }
    /** Het adres dat nu gebruikt wordt (gevonden of ingesteld). */
    String address(Config cfg) { return working != null ? working : cfg.adres; }
    /** Zoekt Ollama (poort 11434) in het eigen thuisnetwerk (/24 van elk privé-adres van deze pc). Alleen privé-adressen. */
    static String findOnNetwork() {
        var nets = new ArrayList<byte[]>();
        try {
            for (var ni : Collections.list(java.net.NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                String n = (ni.getName() + " " + ni.getDisplayName()).toLowerCase(Locale.ROOT);
                if (n.matches(".*(vethernet|virtualbox|vmware|hyper-v|wsl|docker|vpn|tailscale|zerotier|hamachi|loopback|bluetooth).*")) continue;
                for (var ia : ni.getInterfaceAddresses())
                    if (ia.getAddress() instanceof java.net.Inet4Address a && a.isSiteLocalAddress()) nets.add(a.getAddress());
            }
        } catch (java.io.IOException e) { return null; }
        // Thuisnetwerken (192.168.x.x) eerst, dan 10.x, dan 172.16-31.x.
        nets.sort(Comparator.comparingInt(b -> (b[0] & 255) == 192 ? 0 : (b[0] & 255) == 10 ? 1 : 2));
        for (byte[] b : nets) {
            var candidates = new ArrayList<java.net.InetAddress>();
            for (int i = 1; i < 255; i++) {
                if (i == (b[3] & 255)) continue;
                try { candidates.add(java.net.InetAddress.getByAddress(new byte[] { b[0], b[1], b[2], (byte) i })); } catch (java.io.IOException e) { }
            }
            String found = scan(candidates, PORTS);
            if (found != null) return found;
        }
        return null;
    }
    /** Poorten van Ollama, llama.cpp (llama-server) en LM Studio. */
    static final int[] PORTS = { 11434, 8080, 1234 };
    /** Het eerste adres waar iets luistert op de poort, als OpenAI-adres van Ollama. */
    static String scan(Collection<java.net.InetAddress> candidates, int... ports) {
        var probe = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(800)).proxy(HttpClient.Builder.NO_PROXY).build();
        int total = candidates.size() * ports.length;
        try (var pool = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var done = new java.util.concurrent.ExecutorCompletionService<String>(pool);
            for (var addr : candidates) for (int port : ports) done.submit(() -> {
                try (var s = new java.net.Socket()) { s.connect(new java.net.InetSocketAddress(addr, port), 500); }
                catch (java.io.IOException e) { return null; }
                // Iets luistert; is het een taalmodel-server met een OpenAI-API?
                String base = "http://" + addr.getHostAddress() + ":" + port + "/v1";
                try {
                    var r = probe.send(HttpRequest.newBuilder(URI.create(base + "/models")).timeout(Duration.ofSeconds(3)).GET().build(), HttpResponse.BodyHandlers.ofString());
                    var o = JsonParser.parseString(r.body()).getAsJsonObject();
                    return r.statusCode() == 200 && o.has("data") ? base : null;
                } catch (Exception e) { return null; }
            });
            for (int i = 0; i < total; i++) {
                String r = done.take().get();
                if (r != null) { pool.shutdownNow(); return r; }
            }
        } catch (InterruptedException | java.util.concurrent.ExecutionException e) { Thread.currentThread().interrupt(); }
        return null;
    }

    private CompletableFuture<List<String>> models(Config cfg, String base) {
        var b = HttpRequest.newBuilder(URI.create(base + "/models"));
        if (!cfg.sleutel.isBlank()) b.header("Authorization", "Bearer " + cfg.sleutel);
        var req = b.timeout(Duration.ofSeconds(6)).GET().build();
        return http.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenApply(r -> {
            if (r.statusCode() / 100 != 2) throw new IllegalStateException("Server antwoordde met " + r.statusCode() + ".");
            var out = new ArrayList<String>();
            var data = JsonParser.parseString(r.body()).getAsJsonObject().getAsJsonArray("data");
            if (data != null) for (var e : data) out.add(e.getAsJsonObject().get("id").getAsString());
            return out;
        });
    }
    /** Modellen in volgorde van voorkeur voor het plannen (eerste deel van de naam bij Ollama). */
    /** Het model dat de mod aanraadt en kan installeren: snel (3B actief) en past met ruimte in 64 GB. */
    static final String RECOMMENDED = "qwen4:35b-a3b";
    static final List<String> PREFERRED = List.of("qwen4", "qwen3.6", "qwen3.5", "gpt-oss", "qwen3", "mistral-small", "gemma4", "gemma3", "llama3.3");
    /** Kiest het beste geïnstalleerde model; geen voorkeur gevonden, dan het eerste dat geen embedding-model is. */
    /** Hoort deze modelnaam bij die familie? Werkt voor Ollama ("qwen4:35b-a3b") en llama.cpp ("Qwen3-Coder-30B-A3B-Instruct-Q5_K_M.gguf"). */
    static boolean family(String model, String want) {
        String m = model.toLowerCase(Locale.ROOT);
        int slash = m.lastIndexOf('/'); if (slash >= 0) m = m.substring(slash + 1);
        return m.equals(want) || m.startsWith(want + ":") || m.startsWith(want + "-") || m.startsWith(want + "_") || m.startsWith(want + ".");
    }
    static String pick(List<String> models) {
        for (String want : PREFERRED)
            for (String m : models) if (family(m, want)) return m;
        for (String m : models) if (!m.contains("embed")) return m;
        return models.isEmpty() ? null : models.get(0);
    }
    private CompletableFuture<String> model(Config cfg) {
        if (!cfg.model.isBlank()) return CompletableFuture.completedFuture(cfg.model);
        return models(cfg).thenApply(list -> {
            String m = pick(list);
            if (m == null) throw new IllegalStateException("Ollama heeft nog geen taalmodel. Typ \"@ai model installeren\" of druk op de knop in de webinterface (F12).");
            return m;
        });
    }
    /** Het adres dat werkt. Staat het adres op de standaard en antwoordt daar niets, dan ook de MS-S1 Max proberen. */
    private volatile String working;
    private HttpRequest.Builder request(Config cfg, String path) {
        var b = HttpRequest.newBuilder(URI.create(address(cfg) + path));
        if (!cfg.sleutel.isBlank()) b.header("Authorization", "Bearer " + cfg.sleutel);
        return b;
    }
    private static JsonObject msg(String role, String content) {
        var o = new JsonObject(); o.addProperty("role", role); o.addProperty("content", content); return o;
    }
    private static String shorten(String s) { return s == null ? "" : s.length() > 160 ? s.substring(0, 160) + "…" : s; }
}
