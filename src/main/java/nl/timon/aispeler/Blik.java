package nl.timon.aispeler;

import net.minecraft.client.player.LocalPlayer;

/** Houdt de kijkrichting vast als iets anders in het spel hem elke tik terugzet (28-12: na het aanzetten van Flight sprong de yaw
 * steeds terug naar oost, zo vloog hij een uur lang achteruit naar elk doel en miste hij kisten). De AI draait alleen met de muis
 * (Hands); dit zet uitsluitend de blik terug die hij zelf al had. */
public final class Blik {
    private Blik() {}
    /** Zoveel tikken achter elkaar teruggezet: dan is het geen losse verplaatsing door de server. */
    static final int KEER = 3; static final long ONTHOUD_MS = 60_000;

    /** Het rekenwerk, zonder Minecraft te testen. */
    static final class Wacht {
        private double eind = Double.NaN; private boolean geteld; private int terug; private long tot;
        /** De blik na alles wat de AI of de speler zelf deed. */
        void einde(double yaw) { eind = yaw; }
        /** Einde van de beurt van de AI: een nieuwe tik begint. */
        void tik(double yaw) { if (!geteld) terug = 0; geteld = false; eind = yaw; }
        void uit() { eind = Double.NaN; terug = 0; geteld = false; }
        double eind() { return eind; }
        boolean verdacht() { return terug > 0; }
        boolean vast(long now) { return now < tot; }
        /** Midden in de tik: de yaw die terug moet, of NaN als alles klopt (of het nog één losse sprong kan zijn). */
        double terug(double yaw, long now) {
            if (Double.isNaN(eind)) return Double.NaN;
            double af = Math.abs(Skills.wrap(yaw - eind));
            if (af <= (vast(now) ? .5 : 5)) return Double.NaN;
            if (!geteld) { geteld = true; terug++; }
            if (terug < KEER && !vast(now)) return Double.NaN;
            tot = now + ONTHOUD_MS; return eind;
        }
    }
    private static final Wacht W = new Wacht(); private static LocalPlayer van; private static boolean zelf, gemeld; private static String wie = "";

    /** Na de beurt van de AI in deze tik. */
    static void tik(LocalPlayer p) {
        if (p == null || !Recorder.botActive || p.isPassenger() || p.isSleeping()) { W.uit(); van = null; return; }
        if (p != van) { W.uit(); van = p; }
        W.tik(p.getYRot());
        if (!W.vast(System.currentTimeMillis())) { gemeld = false; if (!W.verdacht()) wie = ""; }
    }
    /** Na elke frame waarin Minecraft met de muis draaide. */
    public static void frame(LocalPlayer p) { if (p != null && p == van && Recorder.botActive) W.einde(p.getYRot()); }
    /** Vlak voor het vizier en vlak voor het bewegen. */
    public static void herstel(LocalPlayer p) {
        if (p == null || p != van || !Recorder.botActive) return;
        float was = p.getYRot(); double y = W.terug(was, System.currentTimeMillis());
        if (Double.isNaN(y)) return;
        if (!gemeld) { gemeld = true; Log.d("BLIK", "mijn draai wordt elke tik teruggezet naar " + Math.round(was) + " (ik keek naar " + Math.round(y) + "): ik houd mijn eigen blik vast" + (wie.isEmpty() ? "" : "; gedaan door " + wie)); }
        zelf = true; try { p.setYRot((float) y); p.yRotO = (float) y; } finally { zelf = false; }
    }
    /** Zolang het misgaat: welke code draait mijn blik? Alleen voor het log. */
    public static void gezet(Object e, float yaw) {
        if (zelf || e != van || van == null || !W.verdacht() || !wie.isEmpty() || Math.abs(Skills.wrap(yaw - W.eind())) <= 5) return;
        String wat = StackWalker.getInstance().walk(s -> s.skip(2).limit(7).map(f -> f.getClassName().replaceAll(".*\\.", "") + "." + f.getMethodName()).collect(java.util.stream.Collectors.joining(" < ")));
        if (!wat.contains("handleAccumulatedMovement") && !wat.contains("Hands.fallback")) wie = wat; // de muis: dat ben ik zelf of de speler
    }
}
