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

    Bridge(Path configDir) throws IOException {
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
    void publish(Object state) { snapshot = JSON.toJson(state).getBytes(StandardCharsets.UTF_8); }
    Request poll() { return inbox.poll(); }

    private void handle(HttpExchange ex) throws IOException {
        try (ex) {
            var h = ex.getRequestHeaders();
            if (!host.equals(h.getFirst("Host")) || !ex.getRemoteAddress().getAddress().isLoopbackAddress() || h.getFirst("Origin") != null) {
                reply(ex, 403, Map.of("fout", "Alleen lokaal en niet vanuit een browser.")); return;
            }
            if (!("Bearer " + secret).equals(h.getFirst("Authorization"))) { reply(ex, 401, Map.of("fout", "Sleutel ontbreekt of klopt niet.")); return; }
            String path = ex.getRequestURI().getPath();
            if (ex.getRequestMethod().equals("GET") && path.equals("/toestand")) { send(ex, 200, snapshot); return; }
            if (!ex.getRequestMethod().equals("POST") || !Set.of("/invoer", "/opdracht", "/plan", "/stop", "/pauze", "/verder").contains(path)) {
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
                reply(ex, 503, Map.of("fout", "Minecraft reageert niet (menu open of wereld aan het laden?)."));
            }
        }
    }
    private void reply(HttpExchange ex, int code, Object o) throws IOException { send(ex, code, JSON.toJson(o).getBytes(StandardCharsets.UTF_8)); }
    private void send(HttpExchange ex, int code, byte[] b) throws IOException {
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(code, b.length);
        ex.getResponseBody().write(b);
    }
    @Override public void close() {
        Request r; while ((r = inbox.poll()) != null) r.result.complete("Afgesloten.");
        server.stop(0); workers.shutdownNow();
    }
}
