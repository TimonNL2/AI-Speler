package nl.timon.aispeler;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.GZIPOutputStream;

/** Schrijft opnameregels op een eigen thread naar gecomprimeerde bestanden van één minuut, zodat de spelthread niet
 * op de schijf wacht en de laatste minuten los weg te gooien zijn. Map: opnames/&lt;server&gt;/&lt;sessie&gt;/deel-0001.ndjson.gz */
final class Sink implements AutoCloseable {
    static final long PART_NANOS = 60_000_000_000L;
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private sealed interface Cmd permits Line, Discard, Close {}
    private record Line(String text) implements Cmd {}
    private record Discard(int minutes, CompletableFuture<Integer> done) implements Cmd {}
    private record Close() implements Cmd {}

    private final BlockingQueue<Cmd> queue = new LinkedBlockingQueue<>(200_000);
    private final Path dir;
    private final List<Path> parts = new ArrayList<>();
    private final Thread thread;
    private final String header;
    private Writer out;
    private long partStart;
    private int seq;
    private volatile long dropped, written;

    /** @param header eerste regel van ieder deel, zodat elk bestand op zichzelf te lezen is. */
    Sink(Path serverDir, String header, long maxBytes) throws IOException {
        Files.createDirectories(serverDir);
        prune(serverDir, maxBytes);
        String name = STAMP.format(LocalDateTime.now());
        Path d = serverDir.resolve(name);
        for (int i = 2; Files.exists(d); i++) d = serverDir.resolve(name + "-" + i);
        dir = Files.createDirectories(d);
        this.header = header;
        thread = Thread.ofPlatform().daemon().name("AiSpeler-opname").start(this::run);
    }

    Path dir() { return dir; }
    long dropped() { return dropped; }
    long written() { return written; }

    void add(String line) { if (!queue.offer(new Line(line))) dropped++; }

    /** Gooit het huidige deel en de minuten daarvoor weg. Geeft het aantal verwijderde delen terug. */
    CompletableFuture<Integer> discard(int minutes) {
        var f = new CompletableFuture<Integer>();
        try { queue.put(new Discard(minutes, f)); } catch (InterruptedException e) { Thread.currentThread().interrupt(); f.complete(0); }
        return f;
    }

    @Override public void close() {
        try { queue.put(new Close()); thread.join(5000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    private void run() {
        try {
            while (true) {
                Cmd c = queue.take();
                switch (c) {
                    case Line l -> {
                        if (out == null || System.nanoTime() - partStart > PART_NANOS) roll();
                        out.write(l.text()); out.write('\n');
                        written += l.text().length() + 1;
                    }
                    case Discard d -> {
                        finish();
                        int n = 0;
                        for (int i = 0; i < d.minutes() + 1 && !parts.isEmpty(); i++) {
                            Files.deleteIfExists(parts.removeLast()); n++;
                        }
                        d.done().complete(n);
                    }
                    case Close x -> { finish(); if (parts.isEmpty()) deleteEmpty(); return; }
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            AiSpeler.LOG.error("Opname gestopt: schrijven mislukt", e);
        } finally {
            try { finish(); } catch (IOException ignored) {}
        }
    }
    private void roll() throws IOException {
        finish();
        Path p = dir.resolve(String.format("deel-%04d.ndjson.gz", ++seq));
        out = new BufferedWriter(new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(p), 1 << 16), StandardCharsets.UTF_8), 1 << 16);
        parts.add(p);
        partStart = System.nanoTime();
        out.write(header); out.write('\n');
    }
    private void finish() throws IOException {
        if (out != null) { out.close(); out = null; }
    }
    private void deleteEmpty() {
        try (var s = Files.list(dir)) { if (s.findAny().isEmpty()) Files.delete(dir); } catch (IOException ignored) {}
    }

    /** Verwijdert de oudste sessies tot de map onder de grens zit. */
    static void prune(Path serverDir, long maxBytes) {
        try (var s = Files.list(serverDir)) {
            var sessions = s.filter(Files::isDirectory).sorted().toList();
            long total = 0;
            var sizes = new ArrayList<Long>();
            for (var d : sessions) { long b = size(d); sizes.add(b); total += b; }
            for (int i = 0; i < sessions.size() && total > maxBytes; i++) {
                deleteTree(sessions.get(i)); total -= sizes.get(i);
                AiSpeler.LOG.info("Oude opname verwijderd wegens schijfgrens: {}", sessions.get(i).getFileName());
            }
        } catch (IOException e) { AiSpeler.LOG.warn("Opnamemap niet opgeruimd", e); }
    }
    static long size(Path d) {
        try (var s = Files.walk(d)) { return s.filter(Files::isRegularFile).mapToLong(p -> p.toFile().length()).sum(); }
        catch (IOException e) { return 0; }
    }
    static void deleteTree(Path d) throws IOException {
        try (var s = Files.walk(d)) {
            for (var p : s.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
        }
    }
}
