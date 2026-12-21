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
        {"actie":"graaf_gebied","van":[x,y,z],"tot":[x,y,z],"blok":"alles"|"<blok-id>"}  (max 64 per as, 32768 blokken)
        {"actie":"graaf_gebied","selectie":"markering"|"minihud"|"litematica","blok":"alles"}  (markering: met hoeken aangewezen; minihud: de box van MiniHUD; litematica: de Litematica-selectie)
        {"actie":"hak_bomen","aantal":<stammen>,"straal":<blokken, standaard 24>}
        {"actie":"haal_uit_kist","item":"<item-id>","aantal":<n>}
        {"actie":"leg_in_kist","item":"alles"|"<item-id>","plek":"<bekende plek, optioneel>"}
        {"actie":"eet"}
        {"actie":"wacht","seconden":<n>}
        {"actie":"onthoud_plek","naam":"<naam>"}  (de huidige positie van de speler)
        {"actie":"vraag_gebruiker","vraag":"<korte vraag>"}

        Formaat: {"uitleg":"<één korte zin in het Nederlands>","stappen":[ ... maximaal 8 stappen ... ]}
        Is de opdracht onduidelijk of ontbreekt er iets belangrijks, antwoord dan alleen: {"vraag":"<korte vraag>"}.
        Gebruik item- en blok-id's zonder "minecraft:", bijvoorbeeld "oak_log" of "cobblestone".
        Eén stack is 64. "Hier" of "daar" betekent de positie of het blok waar de speler naar kijkt.
        De mod regelt zelf gereedschap kiezen, eten bij honger en een volle inventaris wegbrengen; plan dat niet apart.
        Verzin geen plekken of kisten die niet in de situatie staan.
        """;
    private static final Gson JSON = new Gson();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).proxy(HttpClient.Builder.NO_PROXY).build();
    private final Deque<JsonObject> history = new ArrayDeque<>();

    /** Vraagt een plan; het antwoord komt terug op een achtergrondthread. */
    CompletableFuture<String> ask(Config cfg, String situation, String command) {
        return model(cfg).thenCompose(model -> {
            var messages = new JsonArray();
            messages.add(msg("system", SYSTEM));
            synchronized (history) { for (var h : history) messages.add(h); }
            var user = msg("user", "Situatie:\n" + situation + "\n\nOpdracht: " + command);
            messages.add(user);
            var body = new JsonObject();
            body.addProperty("model", model);
            body.add("messages", messages);
            body.addProperty("temperature", 0.2);
            body.addProperty("stream", false);
            // Denkende modellen (Qwen, gpt-oss) zijn voor een kort plan veel sneller met weinig nadenken.
            if (PREFERRED.stream().anyMatch(w -> family(model, w))) body.addProperty("reasoning_effort", "low");
            var req = request(cfg, "/chat/completions").timeout(Duration.ofSeconds(cfg.wachttijdSeconden))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(body))).build();
            return http.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenApply(r -> {
                if (r.statusCode() / 100 != 2) throw new IllegalStateException("Taalmodel gaf fout " + r.statusCode() + ": " + shorten(r.body()));
                var o = JsonParser.parseString(r.body()).getAsJsonObject();
                String content = o.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message").get("content").getAsString()
                    .replaceAll("(?s)<think>.*?</think>", "").strip();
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
    void forget() { synchronized (history) { history.clear(); } }

    /** Alle modellen die de server aanbiedt, om de verbinding te testen. */
    CompletableFuture<List<String>> models(Config cfg) {
        boolean standard = cfg.adres.equals(Config.OLLAMA) || cfg.adres.equals(Config.MS_S1);
        if (!standard) return models(cfg, cfg.adres);
        String first = working != null ? working : cfg.adres, other = first.equals(Config.OLLAMA) ? Config.MS_S1 : Config.OLLAMA;
        return models(cfg, first).thenApply(l -> { working = first; return l; })
            .exceptionallyCompose(e -> models(cfg, other).thenApply(l -> { working = other; return l; })
                .exceptionallyCompose(e2 -> CompletableFuture.supplyAsync(Planner::findOnNetwork).thenCompose(found -> {
                    if (found == null) return CompletableFuture.failedFuture(new IllegalStateException(
                        "Geen taalmodel-server gevonden op deze pc, als ms-s1 of in je thuisnetwerk (Ollama, llama.cpp of LM Studio). Draait hij? Of vul het adres in op de webinterface (F12)."));
                    return models(cfg, found).thenApply(l -> { working = found; return l; });
                })));
    }
    /** Het adres dat nu gebruikt wordt (gevonden of ingesteld). */
    String address(Config cfg) { return working != null && (cfg.adres.equals(Config.OLLAMA) || cfg.adres.equals(Config.MS_S1)) ? working : cfg.adres; }
    /** Zoekt Ollama (poort 11434) in het eigen thuisnetwerk (/24 van elk privé-adres van deze pc). Alleen privé-adressen. */
    static String findOnNetwork() {
        var candidates = new LinkedHashSet<java.net.InetAddress>();
        try {
            for (var ni : Collections.list(java.net.NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                for (var ia : ni.getInterfaceAddresses()) {
                    if (!(ia.getAddress() instanceof java.net.Inet4Address a) || !a.isSiteLocalAddress()) continue;
                    byte[] b = a.getAddress();
                    for (int i = 1; i < 255; i++) {
                        if (i == (b[3] & 255)) continue;
                        candidates.add(java.net.InetAddress.getByAddress(new byte[] { b[0], b[1], b[2], (byte) i }));
                    }
                }
            }
        } catch (java.io.IOException e) { return null; }
        if (candidates.isEmpty() || candidates.size() > 2048) return null;
        return scan(candidates, PORTS);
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
        var req = b.timeout(Duration.ofSeconds(10)).GET().build();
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
