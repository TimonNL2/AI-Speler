package nl.timon.aispeler;

import java.util.*;
import java.util.function.Predicate;

/** A* over blokken waar de speler kan staan. Breekt en plaatst niets: alleen lopen, een blok opstappen,
 * tot drie blokken zakken en zwemmen. Zuiver Java via {@link Grid}, zodat het zonder Minecraft te testen is. */
final class Pathfinder {
    private Pathfinder() {}

    interface Grid {
        boolean loaded(int x, int y, int z);
        /** Geen botsing: lucht, gras, bloemen, water. */
        boolean passable(int x, int y, int z);
        /** Heeft een stevige bovenkant om op te staan. */
        boolean solid(int x, int y, int z);
        /** Lava, vuur, magma, cactus, poedersneeuw en dergelijke. */
        boolean danger(int x, int y, int z);
        boolean water(int x, int y, int z);
        /** Extra kosten: hoog waar ik net vastliep. */
        default double extra(int x, int y, int z) { return 0; }
    }
    record Node(int x, int y, int z) {
        double dist(Node o) { return Math.sqrt(sq(x - o.x) + sq(y - o.y) + sq(z - o.z)); }
        private static double sq(double d) { return d * d; }
    }
    /** Resultaat: het pad (start niet meegeteld) en of het doel echt bereikt wordt. */
    record Result(List<Node> path, boolean complete) {}

    static boolean walkable(Grid g, int x, int y, int z) {
        if (!g.loaded(x, y, z)) return false;
        if (!g.passable(x, y, z) || !g.passable(x, y + 1, z)) return false;
        if (g.danger(x, y, z) || g.danger(x, y + 1, z) || g.danger(x, y - 1, z)) return false;
        return g.solid(x, y - 1, z) || g.water(x, y, z);
    }

    /** Midden in een sprong of val: de plek op de grond eronder, hooguit 3 lager (28-12: het pad begon in de lucht, waardoor de
     * volgende stap 2 blokken hoog was en hij minutenlang tegen de muur sprong). */
    static Node grond(Grid g, Node n) {
        for (int k = 0; k <= 3; k++) {
            if (k > 0 && !g.passable(n.x, n.y - k, n.z)) return n;
            if (walkable(g, n.x, n.y - k, n.z)) return new Node(n.x, n.y - k, n.z);
        }
        return n;
    }
    /** Lava, vuur en dergelijke vlak naast deze plek (ook een blok lager, zoals de rand van een lavameer): liever een stuk om. */
    static boolean besideDanger(Grid g, int x, int y, int z) {
        for (int[] d : DIRS) for (int dy = -1; dy <= 1; dy++) if (g.danger(x + d[0], y + dy, z + d[1])) return true;
        return false;
    }
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    static Result find(Grid g, Node start, Predicate<Node> goal, Node target, int maxNodes) {
        record Entry(Node node, double f) {}
        var open = new PriorityQueue<Entry>(Comparator.comparingDouble(Entry::f));
        var cost = new HashMap<Node, Double>();
        var from = new HashMap<Node, Node>();
        cost.put(start, 0.0);
        open.add(new Entry(start, start.dist(target)));
        Node best = start; double bestH = start.dist(target);
        int seen = 0;
        while (!open.isEmpty() && seen < maxNodes) {
            var e = open.poll();
            Node n = e.node();
            double c = cost.get(n);
            if (e.f() > c + n.dist(target) + 1e-9) continue;
            seen++;
            if (goal.test(n)) return new Result(path(from, n), true);
            double h = n.dist(target);
            if (h < bestH) { bestH = h; best = n; }
            for (int[] d : DIRS) {
                int nx = n.x + d[0], nz = n.z + d[1];
                boolean diag = d[0] != 0 && d[1] != 0;
                if (diag && !(g.passable(n.x + d[0], n.y, n.z) && g.passable(n.x + d[0], n.y + 1, n.z)
                    && g.passable(n.x, n.y, n.z + d[1]) && g.passable(n.x, n.y + 1, n.z + d[1]))) continue;
                for (int dy = 1; dy >= -3; dy--) {
                    int ny = n.y + dy;
                    if (!walkable(g, nx, ny, nz)) continue;
                    if (dy == 1 && (!g.passable(n.x, n.y + 2, n.z) || g.water(n.x, n.y, n.z) && !g.solid(n.x, n.y - 1, n.z) && false)) break;
                    if (dy < 0) {
                        boolean clear = true;
                        for (int k = ny + 2; k <= n.y + 1 && clear; k++) clear = g.passable(nx, k, nz);
                        if (!clear) break;
                    }
                    // Het water in is duur (gezien: van de kant het water in gelopen en daar vastgezeten): liever een stuk om.
                    double step = (diag ? 1.414 : 1) + (dy > 0 ? .6 : dy < 0 ? .2 * -dy : 0) + (g.water(nx, ny, nz) ? g.water(n.x, n.y, n.z) ? 3 : 14 : 0)
                        + (besideDanger(g, nx, ny, nz) ? 8 : 0) + g.extra(nx, ny, nz);
                    Node m = new Node(nx, ny, nz);
                    double nc = c + step;
                    Double old = cost.get(m);
                    if (old == null || nc < old - 1e-9) {
                        cost.put(m, nc); from.put(m, n);
                        open.add(new Entry(m, nc + m.dist(target)));
                    }
                    break;
                }
                // Recht omhoog in water: zwemmen.
            }
            if (g.water(n.x, n.y, n.z) && walkable(g, n.x, n.y + 1, n.z)) {
                Node m = new Node(n.x, n.y + 1, n.z);
                double nc = c + 1.5;
                Double old = cost.get(m);
                if (old == null || nc < old - 1e-9) { cost.put(m, nc); from.put(m, n); open.add(new Entry(m, nc + m.dist(target))); }
            }
        }
        return new Result(best.equals(start) ? List.of() : path(from, best), false);
    }

    private static List<Node> path(Map<Node, Node> from, Node end) {
        var list = new ArrayList<Node>();
        for (Node n = end; from.containsKey(n); n = from.get(n)) list.add(n);
        Collections.reverse(list);
        return list;
    }
}
