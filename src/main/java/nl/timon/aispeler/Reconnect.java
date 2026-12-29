package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/** Viel de verbinding weg tijdens een opdracht (29-12: twee keer "Connection reset", daarna uren stil), dan zelf terug naar dezelfde
 * server en verder. Alleen als de verbinding of de server zelf wegviel: na een kick, ban of inloggen op een andere plek niet, en ook
 * niet als timon zelf de wereld verliet (dan is er geen verbroken-scherm). */
final class Reconnect {
    private static final int MAX = 12;
    private boolean wanted; private ServerData where; private long nextT, joinedT; private int tries; private boolean refused;

    /** Net uit de wereld. working: er liep een opdracht die niet gepauzeerd was. */
    void left(ServerData server, boolean working) {
        boolean pending = wanted && joinedT != 0; // teruggekomen, maar de opdracht was nog niet hervat
        wanted = (working || pending) && where(server) != null; joinedT = 0; nextT = 0; refused = false;
    }
    private ServerData where(ServerData s) { if (s != null) where = s; return where; }
    void joined(ServerData s) { where(s); joinedT = System.currentTimeMillis(); nextT = 0; }
    void cancel() { wanted = false; tries = 0; }
    /** In de wereld: is het tijd om de opdracht te hervatten? Eén keer waar. */
    boolean resumeNow() {
        if (joinedT == 0) return false;
        long on = System.currentTimeMillis() - joinedT;
        if (on > 10 * 60_000) tries = 0;
        if (!wanted || on < 8_000) return false;
        wanted = false; return true;
    }
    /** Zonder wereld: wachten en dan opnieuw verbinden. */
    void tick(Minecraft c) {
        if (!wanted || refused || where == null || !(c.gui.screen() instanceof DisconnectedScreen ds)) return;
        long now = System.currentTimeMillis();
        if (nextT == 0) {
            String why = text(ds.getNarrationMessage());
            if (!lost(why)) { refused = true; wanted = false; Log.d("VERBINDING", "niet zelf terug: " + why); return; }
            if (tries >= MAX) { refused = true; wanted = false; Log.d("VERBINDING", "na " + MAX + " pogingen gestopt: " + why); return; }
            nextT = now + pause(tries) * 1000L; Log.d("VERBINDING", "weggevallen (" + why + "): over " + pause(tries) + " s poging " + (tries + 1));
            return;
        }
        if (now < nextT) return;
        nextT = 0; tries++;
        Log.d("VERBINDING", "opnieuw verbinden, poging " + tries);
        ConnectScreen.startConnecting(new TitleScreen(), c, ServerAddress.parseString(where.ip), where, false, null);
    }
    static int pause(int tries) { return new int[] { 20, 60, 120, 300 }[Math.min(tries, 3)]; }
    /** Ligt het aan de verbinding of een server die herstart? Een kick of ban niet. */
    static boolean lost(String why) {
        String w = why.toLowerCase(java.util.Locale.ROOT);
        if (w.matches("(?s).*(banned|verbannen|kicked|whitelist|duplicate_login|another location|not_whitelisted|unverified_username|flying).*")) return false;
        return w.matches("(?s).*(connection reset|timed out|timeout|socketexception|closedchannel|broken pipe|connection refused|end of stream|endofstream|server_shutdown|server closed|unknownhost|no route to host).*");
    }
    /** De tekst plus de vertaalsleutels, zodat het in elke taal klopt. */
    private static String text(Component m) {
        var sb = new StringBuilder(m.getString()); keys(m, sb); return sb.toString().replace('\n', ' ');
    }
    private static void keys(Component m, StringBuilder sb) {
        if (m.getContents() instanceof TranslatableContents t) { sb.append(" [").append(t.getKey()).append(']'); for (var a : t.getArgs()) if (a instanceof Component x) keys(x, sb); }
        for (var s : m.getSiblings()) keys(s, sb);
    }
}
