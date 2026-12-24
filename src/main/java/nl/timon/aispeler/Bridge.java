package nl.timon.aispeler;

import com.google.gson.*;
import com.sun.net.httpserver.*;
import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.GZIPInputStream;

/** Lokale koppeling voor een apart programma op dezelfde pc (bijvoorbeeld een Python-brein dat met het taalmodel
 * of het stijlmodel praat). Het programma ziet wat er in het spel gebeurt en stuurt dezelfde virtuele toetsen en
 * muis als de AI zelf. Alleen bereikbaar via 127.0.0.1 en met de sleutel uit config/timon-aispeler/koppeling.json. */
final class Bridge implements AutoCloseable {
    private static final Gson JSON = new GsonBuilder().disableHtmlEscaping().create();
    record Request(String path, JsonObject body, CompletableFuture<String> result) {}

    private final HttpServer server;
    private volatile String secret;
    /** Dezelfde webinterface op je eigen thuisnetwerk, alleen als jij dat aanzet: adres (ip:poort) → server. */
    private final Map<String, HttpServer> thuis = new ConcurrentHashMap<>();
    /** Een video-les is een paar MB (beelden), de rest van de verzoeken is klein. */
    static final int MAX_VIDEO = 40 << 20, MAX_SCHEMATIC = 16 << 20;
    private final String host;
    private final ExecutorService workers = Executors.newFixedThreadPool(2, Thread.ofPlatform().daemon().name("AiSpeler-koppeling-", 0).factory());
    private final ArrayBlockingQueue<Request> inbox = new ArrayBlockingQueue<>(256);
    private volatile byte[] snapshot = "{}".getBytes(StandardCharsets.UTF_8);
    private final Map<String, byte[]> assets = new HashMap<>();

    static String nieuweSleutel() { return UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", ""); }
    private final Path configDir;
    Bridge(Path configDir) throws IOException { this(configDir, ""); }
    Bridge(Path configDir, String vast) throws IOException {
        this.configDir = configDir; secret = vast.length() >= 32 ? vast : nieuweSleutel();
        for (String f : List.of("index.html", "app.js", "lezer.js", "leren.js", "style.css")) {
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
        koppeling();
    }
    /** Het externe programma leest adres en sleutel uit dit bestand. Alleen lokaal; nooit delen. */
    private void koppeling() throws IOException {
        Files.createDirectories(configDir);
        Files.writeString(configDir.resolve("koppeling.json"), JSON.toJson(Map.of("adres", "http://" + host, "sleutel", secret)), StandardCharsets.UTF_8);
    }
    /** Alleen adressen in je eigen netwerk (192.168.x.x en dergelijke), nooit een openbaar adres. */
    void thuisnetwerk(boolean aan, String sleutel) {
        for (var s : thuis.values()) s.stop(0);
        thuis.clear();
        if (!aan) return;
        try {
            if (sleutel.length() >= 32 && !sleutel.equals(secret)) { secret = sleutel; koppeling(); }
            for (var ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (var a : Collections.list(ni.getInetAddresses())) {
                    if (!(a instanceof Inet4Address) || !a.isSiteLocalAddress()) continue;
                    try {
                        var s = HttpServer.create(new InetSocketAddress(a, server.getAddress().getPort()), 16);
                        s.setExecutor(workers); s.createContext("/", this::handle); s.start();
                        thuis.put(a.getHostAddress() + ":" + server.getAddress().getPort(), s);
                    } catch (IOException e) { AiSpeler.LOG.warn("Webinterface niet te openen op {}", a, e); }
                }
            }
        } catch (IOException e) { AiSpeler.LOG.warn("Webinterface in het thuisnetwerk mislukt", e); }
    }
    /** Links voor je andere pc's, met de sleutel achter #. Leeg als het uitstaat. */
    List<String> links() { return thuis.keySet().stream().sorted().map(h -> "http://" + h + "/#" + secret).toList(); }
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
            String eigen = h.getFirst("Host"); var van = ex.getRemoteAddress().getAddress();
            boolean lokaal = host.equals(eigen) && van.isLoopbackAddress();
            boolean net = eigen != null && thuis.containsKey(eigen) && van.isSiteLocalAddress();
            if (!lokaal && !net) { reply(ex, 403, Map.of("fout", "Alleen lokaal.")); return; }
            String zelf = "http://" + eigen;
            boolean get = ex.getRequestMethod().equals("GET");
            if (path.equals("/")) path = "/index.html";
            // Webinterface: de pagina zelf mag zonder sleutel; de sleutel staat in de link achter #.
            if (get && assets.containsKey(path) && origin == null) {
                String type = path.endsWith(".css") ? "text/css" : path.endsWith(".js") ? "text/javascript" : "text/html";
                send(ex, 200, type, assets.get(path)); return;
            }
            boolean browser = path.startsWith("/api/");
            // Een browser mag alleen vanaf onze eigen pagina; een extern programma stuurt geen Origin mee.
            if (browser ? origin != null && !zelf.equals(origin) : origin != null || !lokaal) {
                reply(ex, 403, Map.of("fout", "Niet vanaf een andere website.")); return;
            }
            if (!("Bearer " + secret).equals(h.getFirst("Authorization"))) { reply(ex, 401, Map.of("fout", "Sleutel ontbreekt of klopt niet. Open de webinterface opnieuw vanuit Minecraft.")); return; }
            if (get && (path.equals("/toestand") || path.equals("/api/toestand"))) { send(ex, 200, "application/json", snapshot); return; }
            if (browser && !zelf.equals(origin)) { reply(ex, 403, Map.of("fout", "Alleen vanaf de webinterface.")); return; }
            if (ex.getRequestMethod().equals("POST") && path.equals("/api/schematic")) { schematic(ex, h); return; }
            if (ex.getRequestMethod().equals("POST") && !"application/json".equalsIgnoreCase(String.valueOf(h.getFirst("Content-Type")).split(";")[0].strip())) {
                reply(ex, 415, Map.of("fout", "Stuur JSON.")); return;
            }
            if (!ex.getRequestMethod().equals("POST") || !Set.of("/invoer", "/opdracht", "/plan", "/stop", "/pauze", "/verder", "/api/actie", "/api/video").contains(path)) {
                reply(ex, 404, Map.of("fout", "Onbekend verzoek.")); return;
            }
            int max = path.equals("/api/video") ? MAX_VIDEO : 16384;
            byte[] data = ex.getRequestBody().readNBytes(max + 1);
            if (data.length > max) { reply(ex, 413, Map.of("fout", "Te groot.")); return; }
            JsonObject body;
            try { body = data.length == 0 ? new JsonObject() : JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject(); }
            catch (RuntimeException e) { reply(ex, 400, Map.of("fout", "Geen geldige JSON.")); return; }
            naarSpel(ex, new Request(path, body, new CompletableFuture<>()));
        }
    }
    /** Een schematic die je in de webinterface sleept, komt in de map schematics. Een bestand dat er al staat, blijft staan. */
    private void schematic(HttpExchange ex, Headers h) throws IOException {
        String naam = URLDecoder.decode(String.valueOf(h.getFirst("X-Bestandsnaam")), StandardCharsets.UTF_8).replaceAll("[^\\p{L}0-9 ._()\\-]", "_").strip();
        if (!naam.toLowerCase(Locale.ROOT).endsWith(".litematic") || naam.startsWith(".") || naam.length() > 120) { reply(ex, 400, Map.of("fout", "Dat is geen .litematic-bestand.")); return; }
        byte[] b = ex.getRequestBody().readNBytes(MAX_SCHEMATIC + 1);
        if (b.length > MAX_SCHEMATIC) { reply(ex, 413, Map.of("fout", "Te groot.")); return; }
        try (var z = new GZIPInputStream(new java.io.ByteArrayInputStream(b))) { if (z.read() != 10) throw new IOException("geen NBT"); }
        catch (IOException e) { reply(ex, 400, Map.of("fout", "Dit bestand is geen geldige schematic.")); return; }
        Path dir = schematics.get(), to = dir.resolve(naam); Files.createDirectories(dir);
        for (int i = 2; Files.exists(to) && !Arrays.equals(Files.readAllBytes(to), b); i++) to = dir.resolve(naam.substring(0, naam.length() - 10) + " (" + i + ").litematic");
        Files.write(to, b);
        var body = new JsonObject(); body.addProperty("actie", "schematic"); body.addProperty("bestand", to.getFileName().toString());
        naarSpel(ex, new Request("/api/actie", body, new CompletableFuture<>()));
    }
    /** Waar schematics komen (Litematica); een test zet hier een eigen map. */
    java.util.function.Supplier<Path> schematics = () -> net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("schematics");
    private void naarSpel(HttpExchange ex, Request req) throws IOException {
            if (!inbox.offer(req)) { reply(ex, 429, Map.of("fout", "Te veel verzoeken.")); return; }
            try {
                String result = req.result.get(3, TimeUnit.SECONDS);
                reply(ex, result.isEmpty() ? 200 : 409, result.isEmpty() ? Map.of("ok", true) : Map.of("fout", result));
            } catch (TimeoutException | ExecutionException | InterruptedException e) {
                inbox.remove(req); req.result.cancel(false);
                reply(ex, 503, Map.of("fout", "Minecraft reageert niet (wereld aan het laden of spel gepauzeerd?)."));
            }
    }
    private void reply(HttpExchange ex, int code, Object o) throws IOException { send(ex, code, "application/json", JSON.toJson(o).getBytes(StandardCharsets.UTF_8)); }
    private void send(HttpExchange ex, int code, byte[] b) throws IOException { send(ex, code, "application/json", b); }
    private void send(HttpExchange ex, int code, String mime, byte[] b) throws IOException {
        var r = ex.getResponseHeaders();
        r.set("Content-Type", mime + "; charset=utf-8");
        r.set("Cache-Control", "no-store");
        r.set("Content-Security-Policy", "default-src 'self'; media-src 'self' blob:; img-src 'self' blob: data:; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'; object-src 'none'");
        r.set("X-Content-Type-Options", "nosniff");
        r.set("Referrer-Policy", "no-referrer");
        ex.sendResponseHeaders(code, b.length);
        ex.getResponseBody().write(b);
    }
    @Override public void close() {
        Request r; while ((r = inbox.poll()) != null) r.result.complete("Afgesloten.");
        for (var s : thuis.values()) s.stop(0);
        server.stop(0); workers.shutdownNow();
    }
}
