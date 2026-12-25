package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import java.util.*;

/** Mijn weg omlaag onder de grond, blok voor blok, om langs dezelfde weg weer naar buiten te gaan (24-12: hij vond geen weg omhoog terwijl
 * zijn eigen trap 25 blokken verderop open lag). Lussen vallen eruit. Blijft per speler bewaard, dus ook na een herstart. */
final class Crumbs {
    private Crumbs() { }
    static final int MAX = 3000;
    private static List<int[]> way; private static String who = ""; private static int saved;

    /** Eén stap erbij. Kwam ik hier al (of pal ernaast), dan vervalt alles daarna; na een sprong begint het opnieuw. */
    static void add(List<int[]> way, int[] p) { add(way, p, MAX); }
    static void add(List<int[]> way, int[] p, int max) {
        if (!way.isEmpty()) {
            var last = way.getLast(); int d = dist(last, p); if (d == 0) return;
            if (d > 8) way.clear();
        }
        for (int i = 0; i < way.size() - 1; i++) if (dist(way.get(i), p) <= 1) { way.subList(i + 1, way.size()).clear(); break; }
        if (way.isEmpty() || dist(way.getLast(), p) > 0) way.add(p);
        if (way.size() > max) way.removeFirst();
    }
    static int dist(int[] a, int[] b) { return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]); }
    /** De vakjes van a naar b (zonder a), één tegelijk: omhoog eerst, omlaag als laatste, zoals op een trap. */
    static List<int[]> link(int[] a, int[] b) {
        var out = new ArrayList<int[]>(); int[] p = a.clone();
        for (int axis : b[1] > a[1] ? new int[] { 1, 0, 2 } : new int[] { 0, 2, 1 }) while (p[axis] != b[axis]) { p[axis] += Integer.signum(b[axis] - p[axis]); out.add(p.clone()); }
        return out;
    }
    /** De weg terug vanaf stap i naar het begin, alle vakjes. */
    static List<int[]> back(List<int[]> way, int i) {
        var out = new ArrayList<int[]>(); out.add(way.get(i));
        for (int k = i; k > 0; k--) out.addAll(link(way.get(k), way.get(k - 1)));
        return out;
    }

    /** Elke tik: waar ben ik nu? Boven de grond begint het spoor steeds opnieuw. */
    static void tick(Minecraft c) {
        if (c.player == null || c.level == null) return;
        // In de nether: het spoor vanaf het portaal waar ik uit kwam, voor de weg terug.
        if (c.level.dimension().identifier().toString().equals("minecraft:the_nether")) {
            var n = c.player.blockPosition(); var q = new int[] { n.getX(), n.getY(), n.getZ(), Skills.Fly.flying(c) ? 1 : 0 }; // gevlogen stukken ook terug vliegen
            if (World.id(c.level.getBlockState(n)).endsWith("nether_portal")) { nether.clear(); from = true; }
            if (!nether.isEmpty() && dist(nether.getLast(), q) > 8) from = false; // een sprong: het begin klopt niet meer
            if (from) { if (nether.size() < 4 * MAX) add(nether, q, 4 * MAX); else from = false; }
            return;
        }
        nether.clear(); from = false;
        if (Memory.current == null || !c.level.dimension().identifier().toString().equals("minecraft:overworld")) return;
        String me = Owned.player(c);
        if (way == null || !who.equals(me)) { who = me; way = new ArrayList<>(Memory.current.trail(me)); saved = way.size(); }
        var b = c.player.blockPosition(); var p = new int[] { b.getX(), b.getY(), b.getZ() };
        if (!way.isEmpty() && dist(way.getLast(), p) == 0) return;
        if (p[1] >= DigOut.ground(c, p[0], p[2])) way.clear();
        add(way, p);
        if (Math.abs(way.size() - saved) >= 8) { saved = way.size(); Memory.current.trail(me, way); }
    }
    private static final List<int[]> nether = new ArrayList<>(); private static boolean from;
    /** Mijn weg terug naar het portaal waar ik uit kwam, of null als ik geen heel spoor heb. */
    static List<int[]> toPortal(Minecraft c) {
        if (!from || nether.size() < 4) return null;
        return back(nether, nether.size() - 1);
    }
    /** Mijn weg naar buiten vanaf hier, of null als mijn spoor hier niet in de buurt komt of niet boven begint. */
    static List<BlockPos> out(Minecraft c) {
        if (way == null || way.size() < 4) return null;
        var first = way.getFirst(); if (first[1] < DigOut.ground(c, first[0], first[2]) - 2) return null;
        var me = c.player.blockPosition(); var p = new int[] { me.getX(), me.getY(), me.getZ() };
        int best = -1; for (int i = 0; i < way.size(); i++) if (best < 0 || dist(way.get(i), p) < dist(way.get(best), p)) best = i;
        var at = new BlockPos(way.get(best)[0], way.get(best)[1], way.get(best)[2]); var out = new ArrayList<BlockPos>(); out.add(me);
        if (dist(way.get(best), p) > 1) { var near = Skills.FlyRoute.near(c, at); if (near == null) return null; out.addAll(near); }
        for (var q : back(way, best)) { var b = new BlockPos(q[0], q[1], q[2]); if (!b.equals(out.getLast())) out.add(b); }
        return out.size() < 2 ? null : out;
    }
}
