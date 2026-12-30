package nl.timon.aispeler;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Plekken in de nether waar mobs mij net sloegen: daar vliegt een route liever omheen (30-12: de terugweg liep weer langs dezelfde
 * piglins en hoglins). Bewaard in aispeler/gevaar.txt, zodat het ook na een herstart geldt. Regels: "tot dim x y z". */
final class Gevaar {
    private Gevaar() {}
    record Plek(long tot, String dim, int x, int y, int z) {}
    static final int STRAAL = 18; static final double KOST = 12; private static final long DUUR = 20 * 60_000L;
    private static volatile List<Plek> plekken; private static volatile Path bestand;
    /** Een ander bestand gebruiken (tests). */
    static void bestand(Path p) { bestand = p; plekken = null; }

    private static Path pad() {
        if (bestand != null) return bestand;
        try { return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("aispeler").resolve("gevaar.txt"); } catch (Throwable t) { return null; }
    }
    private static List<Plek> alle() {
        var l = plekken; if (l != null) return l;
        synchronized (Gevaar.class) {
            if (plekken != null) return plekken;
            var out = new ArrayList<Plek>(); var f = pad();
            try { if (f != null && Files.exists(f)) for (var r : Files.readAllLines(f)) { var p = lees(r); if (p != null) out.add(p); } } catch (Exception e) { Log.d("GEVAAR", "gevaar.txt lezen lukte niet: " + e); }
            return plekken = List.copyOf(out);
        }
    }
    static Plek lees(String r) {
        var d = r.strip().split("\\s+"); if (d.length != 5) return null;
        try { return new Plek(Long.parseLong(d[0]), d[1], Integer.parseInt(d[2]), Integer.parseInt(d[3]), Integer.parseInt(d[4])); } catch (NumberFormatException e) { return null; }
    }
    static synchronized void meld(String dim, int x, int y, int z) {
        long now = System.currentTimeMillis(); var out = new ArrayList<Plek>();
        for (var p : alle()) { if (p.tot() <= now) continue; if (p.dim().equals(dim) && ver(p.x(), p.y(), p.z(), x, y, z) < 6) { if (p.tot() - now > DUUR - 30_000) return; continue; } out.add(p); }
        out.add(new Plek(now + DUUR, dim, x, y, z)); while (out.size() > 60) out.removeFirst();
        plekken = List.copyOf(out); var f = pad(); if (f == null) return;
        var sb = new StringBuilder(); for (var p : out) sb.append(p.tot()).append(' ').append(p.dim()).append(' ').append(p.x()).append(' ').append(p.y()).append(' ').append(p.z()).append('\n');
        Thread.ofVirtual().start(() -> { synchronized (Gevaar.class) { try { Files.writeString(f, sb); } catch (Exception e) { Log.d("GEVAAR", "gevaar.txt schrijven lukte niet: " + e); } } });
    }
    private static double ver(double a, double b, double c, double x, double y, double z) { return Math.sqrt((a - x) * (a - x) + (b - y) * (b - y) + (c - z) * (c - z)); }
    /** Extra kosten voor een route: hoog, maar niet dicht, want het kan de enige weg zijn. */
    static double extra(String dim, double x, double y, double z) {
        var l = alle(); if (l.isEmpty()) return 0; long now = System.currentTimeMillis();
        for (var p : l) if (p.tot() > now && p.dim().equals(dim) && ver(x, y, z, p.x(), p.y(), p.z()) < STRAAL) return KOST;
        return 0;
    }
}
