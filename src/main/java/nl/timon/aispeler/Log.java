package nl.timon.aispeler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ConcurrentLinkedQueue;

/** Uitgebreid logboek voor het nakijken achteraf: <instance>/minecraft/aispeler/logboek.log. Per stap wat hij wilde, wat
 * hij deed, aantallen voor en na, bewegingen (twee keer per seconde tijdens een taak) en waarom iets mislukte.
 * Schrijft op de achtergrond; bij 16 MB gaat het oude bestand naar logboek.1.log (dus samen hooguit 32 MB). */
final class Log {
    private Log() {}
    static final long MAX = 16L * 1024 * 1024;
    private static final ConcurrentLinkedQueue<String> QUEUE = new ConcurrentLinkedQueue<>();
    private static final DateTimeFormatter T = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private static volatile Path dir;
    private static final java.util.ArrayDeque<String> RECENT = new java.util.ArrayDeque<>();
    /** De laatste regels zonder de bewegingen, voor het taalmodel. */
    static java.util.List<String> recent() { synchronized (RECENT) { return new java.util.ArrayList<>(RECENT); } }
    private static Thread writer;

    /** Een regel: soort (STAP, KIST, PLAN, BEWEGING, ...) en tekst. */
    static void d(String kind, String text) {
        if (!kind.equals("BEWEGING")) synchronized (RECENT) { RECENT.addLast(kind + "  " + text.replace('\n', ' ')); if (RECENT.size() > 12) RECENT.removeFirst(); }
        QUEUE.add(LocalDateTime.now().format(T) + "  " + String.format("%-8s", kind) + "  " + text.replace('\n', ' '));
        start();
    }
    private static synchronized void start() {
        if (writer != null) return;
        writer = new Thread(() -> {
            while (true) {
                try { Thread.sleep(500); } catch (InterruptedException e) { return; }
                flush();
            }
        }, "AI-speler logboek");
        writer.setDaemon(true);
        writer.start();
    }
    static synchronized void flush() {
        if (QUEUE.isEmpty()) return;
        try {
            if (dir == null) dir = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("aispeler");
            Files.createDirectories(dir);
            var f = dir.resolve("logboek.log");
            if (Files.exists(f) && Files.size(f) > MAX) Files.move(f, dir.resolve("logboek.1.log"), StandardCopyOption.REPLACE_EXISTING);
            var sb = new StringBuilder();
            String line;
            while ((line = QUEUE.poll()) != null) sb.append(line).append(System.lineSeparator());
            Files.writeString(f, sb, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException | RuntimeException e) { QUEUE.clear(); }
    }
    static String items(java.util.Map<String, Integer> m) {
        if (m == null || m.isEmpty()) return "-";
        var sb = new StringBuilder();
        int n = 0;
        for (var e : m.entrySet()) { if (n++ > 0) sb.append(", "); if (n > 40) { sb.append("…"); break; } sb.append(e.getValue()).append("x ").append(e.getKey().replace("minecraft:", "")); }
        return sb.toString();
    }
}
