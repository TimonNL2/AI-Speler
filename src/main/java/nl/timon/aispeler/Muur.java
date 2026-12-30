package nl.timon.aispeler;

import java.util.*;

/** Vastlopen tegen een muur (timon 28-12: "als hij 5 seconden vast staat, zelfs korter, dat hij er omheen gaat"). Meet los van
 * de titel van de taak of ik echt opschiet, en onthoudt waar het misging, zodat de volgende route daar echt omheen gaat in plaats
 * van dezelfde weg opnieuw te nemen. Zuiver Java, dus te testen zonder Minecraft. */
final class Muur {
    private Muur() {}

    /** Zo lang mag ik bij een reis op dezelfde plek hangen, en zo lang duwen zonder vooruit te komen bij ander werk. */
    static final long STIL_MS = 3000, DUW_MS = 2500, RONDJES_MS = 5000;

    // ------------------------------------------------------------------ waar ga ik heen
    /** De reis die nu loopt; elke vlieg- of looptaak zet dit elke tik, ook als hij diep in een andere taak zit. */
    record Reis(double x, double y, double z, long t) {
        double ver(double px, double py, double pz) { return Math.sqrt((x - px) * (x - px) + (y - py) * (y - py) + (z - pz) * (z - pz)); }
    }
    private static volatile Reis reis;
    static void reis(double x, double y, double z, long now) { reis = new Reis(x, y, z, now); }
    /** null: ik ben nu niet onderweg. */
    static Reis reis(long now) { var r = reis; return r == null || now - r.t() > 300 ? null : r; }

    static void geenReis() { reis = null; }
    /** Welke kant ik nu op stuur (het eerstvolgende punt van de route min mijn plek). */
    private static volatile double[] kant = { 0, 0, 0 };
    static void kant(double dx, double dy, double dz) { kant = new double[] { dx, dy, dz }; }
    static double[] kant() { return kant; }

    // ------------------------------------------------------------------ hang ik vast?
    static final class Wacht {
        private double ax, ay, az, bx, by, bz; private long since, ruim, duw, bots, last; private int inv = -1;
        void opnieuw() { inv = -1; duw = bots = 0; }
        /** Geeft een reden als ik vasthang, anders "". bezig = er gebeurt iets nuttigs (een blok breken, een menu, wachten). */
        String kijk(long now, double x, double y, double z, int spullen, boolean toets, boolean botst, boolean bezig, Reis r) {
            long dt = Math.min(200, Math.max(0, now - last)); boolean gat = now - last > 1000; last = now;
            if (bezig || gat || spullen != inv) { inv = spullen; ax = bx = x; ay = by = y; az = bz = z; since = ruim = now; duw = bots = 0; return ""; }
            if (ver(x, y, z, ax, ay, az) > 1.5) { ax = x; ay = y; az = z; since = now; duw = bots = 0; }
            if (ver(x, y, z, bx, by, bz) > 4) { bx = x; by = y; bz = z; ruim = now; }
            // De tijd telt pas vanaf het vertrek (28-12: 3 s stil bij een villager, en op de eerste tik van de volgende reis al "vast").
            if (r == null) since = ruim = now;
            if (toets) duw += dt;
            if (botst) bots += dt;
            boolean onderweg = r != null && r.ver(x, y, z) > 2.5;
            if (onderweg && now - since > STIL_MS) return "al 3 seconden op dezelfde plek";
            // Springen tegen een muur is geen vooruitgang (28-12: 59 s in een mijngang, het doel was maar 2 blokken verder).
            if (duw > DUW_MS && bots > duw / 3 || r != null && duw > DUW_MS && now - since > STIL_MS) return "ik duw tegen iets aan";
            if (onderweg && now - ruim > RONDJES_MS) return "ik blijf hier heen en weer gaan";
            return "";
        }
        private static double ver(double x, double y, double z, double a, double b, double c) { return Math.sqrt((x - a) * (x - a) + (y - b) * (y - b) + (z - c) * (z - c)); }
    }

    // ------------------------------------------------------------------ waar liep ik vast?
    record Plek(String dim, double x, double y, double z, double straal, long tot) {}
    private static volatile List<Plek> plekken = List.of();
    /** Verandert zodra ik vastliep: elke route die dan al klaarlag is niets meer waard. */
    private static volatile int beurt;
    static int beurt() { return beurt; }
    /** Hier al vaker vastgelopen: dan mag het zoeken naar een route langer duren (een grote grot of muur). */
    static boolean lastig() { return keer >= 2 && System.currentTimeMillis() - vt < 90_000; }
    private static double vx, vy, vz; private static volatile long vt; private static volatile int keer; private static String vdim = "";

    /** Hier liep ik vast, op weg naar r. De plek vlak vóór mij mijd ik twee minuten. Geeft hoe vaak dit hier al gebeurde. */
    static int vast(String dim, double x, double y, double z, double[] kant, long now) {
        keer = dim.equals(vdim) && now - vt < 90_000 && Wacht.ver(x, y, z, vx, vy, vz) < 8 ? keer + 1 : 1;
        vdim = dim; vx = x; vy = y; vz = z; vt = now;
        double len = Math.sqrt(kant[0] * kant[0] + kant[1] * kant[1] + kant[2] * kant[2]);
        if (len > .01) {
            double straal = Math.min(4, 1 + keer * .7), k = straal + .6;
            var n = new ArrayList<Plek>(); for (var p : plekken) if (p.tot() > now) n.add(p);
            if (n.size() > 40) n.removeFirst();
            n.add(new Plek(dim, x + kant[0] / len * k, y + .9 + kant[1] / len * k, z + kant[2] / len * k, straal, now + 120_000));
            plekken = List.copyOf(n);
        }
        beurt++;
        return keer;
    }
    static void vergeet() { plekken = List.of(); keer = 0; vt = 0; reis = null; }
    /** Extra kosten voor een route door dit blok: hoog bij een plek waar ik net vastliep. Nooit helemaal dicht, want het kan de enige weg zijn. */
    static double extra(String dim, double x, double y, double z) {
        var l = plekken; double gevaar = Gevaar.extra(dim, x, y, z); if (l.isEmpty()) return gevaar;
        long now = System.currentTimeMillis();
        for (var p : l) if (p.tot() > now && p.dim().equals(dim) && Wacht.ver(x + .5, y + .5, z + .5, p.x(), p.y(), p.z()) < p.straal()) return 25 + gevaar;
        return gevaar;
    }
    /** Komt de rechte lijn a-b langs een plek waar ik net vastliep? */
    static boolean kruist(String dim, double[] a, double[] b) {
        double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2], len = Math.sqrt(dx * dx + dy * dy + dz * dz); int n = (int) Math.ceil(len * 2);
        for (int i = 0; i <= n; i++) { double t = n == 0 ? 0 : (double) i / n; if (extra(dim, a[0] + dx * t, a[1] + dy * t, a[2] + dz * t) > 0) return true; }
        return false;
    }
}
