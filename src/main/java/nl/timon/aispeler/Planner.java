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
        {"actie":"graaf_gebied","selectie":"markering","blok":"alles"}  (het gebied dat de speler met hoeken aanwees)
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
            var req = request(cfg, "/chat/completions").timeout(Duration.ofSeconds(cfg.wachttijdSeconden))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(body))).build();
            return http.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenApply(r -> {
                if (r.statusCode() / 100 != 2) throw new IllegalStateException("Taalmodel gaf fout " + r.statusCode() + ": " + shorten(r.body()));
                var o = JsonParser.parseString(r.body()).getAsJsonObject();
                String content = o.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message").get("content").getAsString();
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
    void forget() { synchronized (history) { history.clear(); } }

    /** Alle modellen die de server aanbiedt, om de verbinding te testen. */
    CompletableFuture<List<String>> models(Config cfg) {
        var req = request(cfg, "/models").timeout(Duration.ofSeconds(10)).GET().build();
        return http.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenApply(r -> {
            if (r.statusCode() / 100 != 2) throw new IllegalStateException("Server antwoordde met " + r.statusCode() + ".");
            var out = new ArrayList<String>();
            var data = JsonParser.parseString(r.body()).getAsJsonObject().getAsJsonArray("data");
            if (data != null) for (var e : data) out.add(e.getAsJsonObject().get("id").getAsString());
            return out;
        });
    }
    private CompletableFuture<String> model(Config cfg) {
        if (!cfg.model.isBlank()) return CompletableFuture.completedFuture(cfg.model);
        var req = request(cfg, "/models").timeout(Duration.ofSeconds(10)).GET().build();
        return http.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenApply(r -> {
            if (r.statusCode() / 100 != 2) throw new IllegalStateException("Kan de modellen niet ophalen (" + r.statusCode() + ").");
            var data = JsonParser.parseString(r.body()).getAsJsonObject().getAsJsonArray("data");
            if (data == null || data.isEmpty()) throw new IllegalStateException("De server biedt geen model aan.");
            return data.get(0).getAsJsonObject().get("id").getAsString();
        });
    }
    private HttpRequest.Builder request(Config cfg, String path) {
        var b = HttpRequest.newBuilder(URI.create(cfg.adres + path));
        if (!cfg.sleutel.isBlank()) b.header("Authorization", "Bearer " + cfg.sleutel);
        return b;
    }
    private static JsonObject msg(String role, String content) {
        var o = new JsonObject(); o.addProperty("role", role); o.addProperty("content", content); return o;
    }
    private static String shorten(String s) { return s == null ? "" : s.length() > 160 ? s.substring(0, 160) + "…" : s; }
}
