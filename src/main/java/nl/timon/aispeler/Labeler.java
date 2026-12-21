package nl.timon.aispeler;

import java.util.ArrayDeque;

/** Eenvoudige regels die per tick bepalen wat de speler doet. Zuiver Java, zodat het zonder Minecraft te testen is.
 * Een nieuw label gaat pas in als het {@link #HOLD} ticks achter elkaar de beste kandidaat is, zodat korte uitschieters
 * (een blok breken tijdens het lopen) geen losse stukjes opleveren. Later vervangt een getraind model deze regels. */
final class Labeler {
    enum Act { VLIEGEN, HAKKEN, GRAVEN, BOUWEN, SORTEREN, ETEN, VECHTEN, LOPEN, STIL }

    /** Toestand van één tick. */
    record Tick(boolean elytra, boolean flying, boolean container, boolean eating, double speed) {}

    static final int WINDOW = 60, HOLD = 10;
    private record Mark(int logs, int digs, int places, int hits) {}
    private final ArrayDeque<Mark> marks = new ArrayDeque<>();
    private final ArrayDeque<Tick> ticks = new ArrayDeque<>();
    private int logs, digs, places, hits;
    private Act current = Act.STIL, candidate = Act.STIL;
    private int held;

    void broke(boolean log) { if (log) logs++; else digs++; }
    void placed() { places++; }
    void hit() { hits++; }
    Act current() { return current; }

    /** Verwerkt een tick en geeft het label terug. */
    Act update(Tick t) {
        marks.addLast(new Mark(logs, digs, places, hits));
        logs = digs = places = hits = 0;
        ticks.addLast(t);
        if (marks.size() > WINDOW) marks.removeFirst();
        if (ticks.size() > WINDOW) ticks.removeFirst();
        Act best = classify();
        if (best == current) { held = 0; candidate = best; }
        else if (best == candidate) { if (++held >= HOLD) { current = best; held = 0; } }
        else { candidate = best; held = 1; if (HOLD <= 1) current = best; }
        return current;
    }

    /** Deel van de laatste 20 ticks dat de speler vloog (elytra, creative of een vliegmodule). */
    double flyingShare() {
        int n = 0, f = 0, i = 0;
        for (Tick t : ticks) { if (i++ >= ticks.size() - 20) { n++; if (t.elytra() || t.flying()) f++; } }
        return n == 0 ? 0 : (double) f / n;
    }

    private Act classify() {
        int l = 0, d = 0, p = 0, h = 0, fly = 0, box = 0, eat = 0, move = 0, recent = 0;
        int i = 0, n = ticks.size();
        var it = ticks.iterator();
        for (Mark m : marks) {
            Tick t = it.next();
            l += m.logs; d += m.digs; p += m.places; h += m.hits;
            if (i >= n - 20) {
                recent++;
                if (t.elytra() || t.flying()) fly++;
                if (t.container()) box++;
                if (t.eating()) eat++;
                if (t.speed() > 0.05) move++;
            }
            i++;
        }
        // Wat je met blokken doet gaat voor: hakken terwijl je zweeft of met een vliegmodule vliegt blijft hakken.
        // Of je daarbij vloog staat apart in het label ("vliegend").
        if (box * 2 >= recent && box > 0) return Act.SORTEREN;
        if (eat * 2 >= recent && eat > 0) return Act.ETEN;
        if (h >= 2 && h >= l + d) return Act.VECHTEN;
        if (l > 0 && l >= d) return Act.HAKKEN;
        if (d >= 2 && d >= p) return Act.GRAVEN;
        if (p >= 2) return Act.BOUWEN;
        if (recent > 0 && fly * 2 >= recent) return Act.VLIEGEN;
        if (move * 2 >= recent && move > 0) return Act.LOPEN;
        return Act.STIL;
    }

    static boolean isLog(String id) {
        return id.endsWith("_log") || id.endsWith("_wood") || id.endsWith("_stem") || id.endsWith("_hyphae");
    }
}
