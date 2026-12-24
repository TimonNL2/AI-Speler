package nl.timon.aispeler;

import com.google.gson.*;
import com.sun.net.httpserver.*;
import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Lokale koppeling voor een apart programma op dezelfde pc (bijvoorbeeld een Python-brein dat met het taalmodel
 * of het stijlmodel praat). Het programma ziet wat er in het spel gebeurt en stuurt dezelfde virtuele toetsen en
 * muis als de AI zelf. Alleen bereikbaar via 127.0.0.1 en met de sleutel uit config/timon-aispeler/koppeling.json. */
final class Bridge implements AutoCloseable {
    private static final Gson JSON = new GsonBuilder().disableHtmlEscaping().create();
    record Request(String path, JsonObject body, CompletableFuture<String> result) {}

    private final HttpServer server;
    private final String secret = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
    private final String host;
    private final ExecutorService workers = Executors.newFixedThreadPool(2, Thread.ofPlatform().daemon().name("AiSpeler-koppeling-", 0).factory());
    private final ArrayBlockingQueue<Request> inbox = new ArrayBlockingQueue<>(256);
    private volatile byte[] snapshot = "{}".getBytes(StandardCharsets.UTF_8);
    private final Map<String, byte[]> assets = new HashMap<>();

    Bridge(Path configDir) throws IOException {
        for (String f : List.of("index.html", "app.js", "style.css")) {
            try (var in = Bridge.class.getResourceAsStream("/assets/aispeler/web/" + f)) {
                if (in != null) assets.put("/" + f, in.readAllBytes());
            }
        }
        InetAddress local = InetAddress.getByName("127.0.0.1");
        HttpServer bound = null;
        for (int p = 8790; p < 8800 && bound == null; p++) {
            try { bound = HttpServer.create(new InetSocketAddress(local, p), 16); } catch (BindException ignored) {}
        }
        if (bound == null) throw new BindException("Poorten 8790-8799 zijn bezet.");
        server = bound;
        host = "127.0.0.1:" + server.getAddress().getPort();
        server.setExecutor(workers);
        server.createContext("/", this::handle);
        server.start();
        // Het externe programma leest adres en sleutel uit dit bestand. Alleen lokaal; nooit delen.
        Files.createDirectories(configDir);
        Files.writeString(configDir.resolve("koppeling.json"), JSON.toJson(Map.of("adres", "http://" + host, "sleutel", secret)), StandardCharsets.UTF_8);
    }
    String address() { return "http://" + host; }
    /** Link naar de webinterface. De sleutel staat achter # en gaat dus nooit mee in een verzoek of de geschiedenis van de server. */
    URI link() { return URI.create("http://" + host + "/#" + secret); }
    void publish(Object state) { snapshot = JSON.toJson(state).getBytes(StandardCharsets.UTF_8); }
    Request poll() { return inbox.poll(); }

    private void handle(HttpExchange ex) throws IOException {
        try (ex) {
            var h = ex.getRequestHeaders();
            String path = ex.getRequestURI().getPath();
            String origin = h.getFirst("Origin");
            if (!host.equals(h.getFirst("Host")) || !ex.getRemoteAddress().getAddress().isLoopbackAddress()) {
                reply(ex, 403, Map.of("fout", "Alleen lokaal.")); return;
            }
            boolean get = ex.getRequestMethod().equals("GET");
            if (path.equals("/")) path = "/index.html";
            // Webinterface: de pagina zelf mag zonder sleutel; de sleutel staat in de link achter #.
            if (get && assets.containsKey(path) && origin == null) {
                String type = path.endsWith(".css") ? "text/css" : path.endsWith(".js") ? "text/javascript" : "text/html";
                send(ex, 200, type, assets.get(path)); return;
            }
            boolean browser = path.startsWith("/api/");
            // Een browser mag alleen vanaf onze eigen pagina; een extern programma stuurt geen Origin mee.
            if (browser ? origin != null && !address().equals(origin) : origin != null) {
                reply(ex, 403, Map.of("fout", "Niet vanaf een andere website.")); return;
            }
            if (!("Bearer " + secret).equals(h.getFirst("Authorization"))) { reply(ex, 401, Map.of("fout", "Sleutel ontbreekt of klopt niet. Open de webinterface opnieuw vanuit Minecraft.")); return; }
            if (get && (path.equals("/toestand") || path.equals("/api/toestand"))) { send(ex, 200, "application/json", snapshot); return; }
            if (browser && !address().equals(origin)) { reply(ex, 403, Map.of("fout", "Alleen vanaf de webinterface.")); return; }
            if (ex.getRequestMethod().equals("POST") && !"application/json".equalsIgnoreCase(String.valueOf(h.getFirst("Content-Type")).split(";")[0].strip())) {
                reply(ex, 415, Map.of("fout", "Stuur JSON.")); return;
            }
            if (!ex.getRequestMethod().equals("POST") || !Set.of("/invoer", "/opdracht", "/plan", "/stop", "/pauze", "/verder", "/api/actie").contains(path)) {
                reply(ex, 404, Map.of("fout", "Onbekend verzoek.")); return;
            }
            byte[] data = ex.getRequestBody().readNBytes(16385);
            if (data.length > 16384) { reply(ex, 413, Map.of("fout", "Te groot.")); return; }
            JsonObject body;
            try { body = data.length == 0 ? new JsonObject() : JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject(); }
            catch (RuntimeException e) { reply(ex, 400, Map.of("fout", "Geen geldige JSON.")); return; }
            var req = new Request(path, body, new CompletableFuture<>());
            if (!inbox.offer(req)) { reply(ex, 429, Map.of("fout", "Te veel verzoeken.")); return; }
            try {
                String result = req.result.get(3, TimeUnit.SECONDS);
                reply(ex, result.isEmpty() ? 200 : 409, result.isEmpty() ? Map.of("ok", true) : Map.of("fout", result));
            } catch (TimeoutException | ExecutionException | InterruptedException e) {
                inbox.remove(req); req.result.cancel(false);
                reply(ex, 503, Map.of("fout", "Minecraft reageert niet (wereld aan het laden of spel gepauzeerd?)."));
            }
        }
    }
    private void reply(HttpExchange ex, int code, Object o) throws IOException { send(ex, code, "application/json", JSON.toJson(o).getBytes(StandardCharsets.UTF_8)); }
    private void send(HttpExchange ex, int code, byte[] b) throws IOException { send(ex, code, "application/json", b); }
    private void send(HttpExchange ex, int code, String mime, byte[] b) throws IOException {
        var r = ex.getResponseHeaders();
        r.set("Content-Type", mime + "; charset=utf-8");
        r.set("Cache-Control", "no-store");
        r.set("Content-Security-Policy", "default-src 'self'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'; object-src 'none'");
        r.set("X-Content-Type-Options", "nosniff");
        r.set("Referrer-Policy", "no-referrer");
        ex.sendResponseHeaders(code, b.length);
        ex.getResponseBody().write(b);
    }
    @Override public void close() {
        Request r; while ((r = inbox.poll()) != null) r.result.complete("Afgesloten.");
        server.stop(0); workers.shutdownNow();
    }
}
