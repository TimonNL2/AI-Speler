import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.*;

/** Vat logboek.1.log + logboek.log samen zonder AI: waar gaat de tijd heen, waar staat de bot stil, wat herhaalt hij, waar vliegt hij heen en weer.
 * Gebruik: java Traag.java <map met logboek.log> [uren terug, standaard 3]. Uitvoer hooguit ongeveer 110 regels. Leest alleen. */
public class Traag {
    static final class Som { double tijd, stil, weg; int keer; }
    static final DateTimeFormatter T = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS"), KORT = DateTimeFormatter.ofPattern("HH:mm:ss");
    static final Pattern BEW = Pattern.compile("^(-?[\\d.]+) (-?[\\d.]+) (-?[\\d.]+)\\s+v \\S+ \\S+ \\S+\\s+kijk \\S+\\s+toetsen ([^|]*)\\|([^|]*)\\|?(.*)$");
    static String vorm(String s) { s = s.replaceAll("-?\\d+([.,]\\d+)?", "#").replaceAll("(#[ ,/x]*){2,}", "# ").trim(); return s.length() > 120 ? s.substring(0, 120) : s; }
    static String tijd(double s) { return s >= 90 ? String.format(Locale.ROOT, "%.1f min", s / 60) : String.format(Locale.ROOT, "%.0f s", s); }

    public static void main(String[] a) throws IOException {
        var map = Path.of(a[0]);
        var vanaf = LocalDateTime.now().minusMinutes((long) (60 * (a.length > 1 ? Double.parseDouble(a[1]) : 3)));
        var taken = new HashMap<String, Som>(); var doen = new HashMap<String, Som>(); var regels = new HashMap<String, int[]>(); var voorbeeld = new HashMap<String, String>();
        var lang = new ArrayList<Object[]>(); var ritten = new HashMap<String, Som>(); var tijdregels = new ArrayDeque<String>();
        LocalDateTime vorig = null, eerst = null, stilT = null, ritT = null; double x = 0, y = 0, z = 0, totaal = 0, stilTot = 0, rx = 0, rz = 0, ritWeg = 0, ritStil = 0; String vorigeTaak = null, vorigeDoen = null, laatste = "", stilBij = "", stilTaak = "";
        for (var naam : List.of("logboek.1.log", "logboek.log")) {
            var f = map.resolve(naam); if (!Files.exists(f)) continue;
            try (var in = new BufferedReader(new InputStreamReader(Files.newInputStream(f), StandardCharsets.UTF_8))) {
                for (String r; (r = in.readLine()) != null; ) {
                    if (r.length() < 30) continue;
                    LocalDateTime t; try { t = LocalDateTime.parse(r.substring(0, 23), T); } catch (RuntimeException e) { continue; }
                    if (t.isBefore(vanaf)) continue;
                    if (eerst == null) eerst = t;
                    var rest = r.substring(25); var soort = rest.split(" ", 2)[0]; var tekst = rest.substring(soort.length()).trim();
                    if (!soort.equals("BEWEGING")) {
                        var k = soort + "  " + vorm(tekst); regels.computeIfAbsent(k, q -> new int[1])[0]++; voorbeeld.put(k, t.format(KORT) + " " + tekst);
                        laatste = soort + " " + tekst;
                        if (soort.equals("TIJD") || soort.equals("MEEKIJKEN") || soort.equals("VOORTGANG")) { tijdregels.add(t.format(KORT) + " " + soort + " " + tekst); if (tijdregels.size() > 14) tijdregels.poll(); }
                        continue;
                    }
                    var m = BEW.matcher(tekst); if (!m.find()) continue;
                    double nx = Double.parseDouble(m.group(1)), ny = Double.parseDouble(m.group(2)), nz = Double.parseDouble(m.group(3));
                    var taak = vorm(m.group(5)); var d = vorm(m.group(6));
                    if (vorig != null) {
                        double dt = Duration.between(vorig, t).toMillis() / 1000.0, weg = Math.sqrt((nx - x) * (nx - x) + (ny - y) * (ny - y) + (nz - z) * (nz - z));
                        if (dt > 3 || dt < 0) { dt = 0; stilT = null; ritT = null; }
                        boolean stil = weg < 0.1;
                        totaal += dt; if (stil) stilTot += dt;
                        var s = taken.computeIfAbsent(taak, q -> new Som()); s.tijd += dt; if (stil) s.stil += dt; s.weg += weg; if (!taak.equals(vorigeTaak)) s.keer++;
                        var dk = taak + "  >  " + d; var ds = doen.computeIfAbsent(dk, q -> new Som()); ds.tijd += dt; if (stil) ds.stil += dt; ds.weg += weg; if (!dk.equals(vorigeDoen)) ds.keer++;
                        vorigeTaak = taak; vorigeDoen = dk;
                        if (stil && dt > 0) { if (stilT == null) { stilT = vorig; stilBij = laatste; stilTaak = m.group(5).trim() + " > " + m.group(6).trim(); } }
                        else if (stilT != null) { double duur = Duration.between(stilT, vorig).toMillis() / 1000.0; if (duur >= 8) lang.add(new Object[] { duur, stilT.format(KORT) + String.format(Locale.ROOT, " bij %.0f %.0f %.0f  ", x, y, z) + stilTaak + "  |  ervoor: " + stilBij }); stilT = null; }
                        // een rit: horizontaal sneller dan 4 blokken/s; eindigt na 2 s langzamer
                        double hor = dt > 0 ? Math.hypot(nx - x, nz - z) / dt : 0;
                        if (hor > 4) { if (ritT == null) { ritT = vorig; rx = x; rz = z; ritWeg = 0; } ritWeg += weg; ritStil = 0; }
                        else if (ritT != null && (ritStil += dt) > 2) {
                            if (Math.hypot(nx - rx, nz - rz) > 24) {
                                var p = String.format("%d %d", Math.round(rx / 16) * 16, Math.round(rz / 16) * 16); var q = String.format("%d %d", Math.round(nx / 16) * 16, Math.round(nz / 16) * 16);
                                var rs = ritten.computeIfAbsent(p.compareTo(q) < 0 ? p + " <> " + q : q + " <> " + p, w -> new Som()); rs.keer++; rs.weg += ritWeg; rs.tijd += Duration.between(ritT, t).toMillis() / 1000.0;
                            }
                            ritT = null;
                        }
                    }
                    vorig = t; x = nx; y = ny; z = nz;
                }
            }
        }
        if (eerst == null || vorig == null) { System.out.println("Geen regels in deze periode."); return; }
        System.out.printf(Locale.ROOT, "%s tot %s, %s gemeten, %.0f%% stil%n", eerst.format(KORT), vorig.format(KORT), tijd(totaal), 100 * stilTot / Math.max(1, totaal));
        System.out.println("\n== TIJD PER TAAK (tijd, stil, afstand, keer begonnen)"); toon(taken, 22, Comparator.comparingDouble(s -> -s.tijd));
        System.out.println("\n== STIL PER TAAK EN BEZIGHEID"); toon(doen, 22, Comparator.comparingDouble(s -> -s.stil));
        System.out.println("\n== VAAKST BEGONNEN (korte stukjes, zoeken)"); toon(doen, 14, Comparator.comparingInt(s -> -s.keer));
        System.out.println("\n== HEEN EN WEER (zelfde rit, heen of terug)");
        ritten.entrySet().stream().filter(e -> e.getValue().keer > 1).sorted(Comparator.comparingDouble(e -> -e.getValue().tijd)).limit(12).forEach(e -> System.out.printf(Locale.ROOT, "%3dx %9s %6.0f blokken  %s%n", e.getValue().keer, tijd(e.getValue().tijd), e.getValue().weg, e.getKey()));
        System.out.println("\n== VAAKST HERHAALDE REGELS");
        regels.entrySet().stream().sorted(Comparator.comparingInt(e -> -e.getValue()[0])).limit(28).forEach(e -> { var v = voorbeeld.get(e.getKey()); System.out.printf("%5dx %s | laatst %s%n", e.getValue()[0], e.getKey().split(" ", 2)[0], v.length() > 190 ? v.substring(0, 190) : v); });
        System.out.println("\n== LANGST STIL");
        lang.stream().sorted(Comparator.comparingDouble(o -> -(double) o[0])).limit(14).forEach(o -> { var v = (String) o[1]; System.out.println(tijd((double) o[0]) + "  " + (v.length() > 300 ? v.substring(0, 300) : v)); });
        System.out.println("\n== LAATSTE TIJD/VOORTGANG/MEEKIJKEN"); tijdregels.forEach(v -> System.out.println(v.length() > 220 ? v.substring(0, 220) : v));
    }
    static void toon(Map<String, Som> m, int n, Comparator<Som> c) {
        m.entrySet().stream().sorted((p, q) -> c.compare(p.getValue(), q.getValue())).limit(n).forEach(e -> { var s = e.getValue();
            System.out.printf(Locale.ROOT, "%9s  stil %9s  %6.0f m  %4dx  %s%n", tijd(s.tijd), tijd(s.stil), s.weg, s.keer, e.getKey()); });
    }
}
