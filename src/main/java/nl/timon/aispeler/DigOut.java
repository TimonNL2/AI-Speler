package nl.timon.aispeler;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Uit een gat of dichte holte komen (timon 24-12: "hij mag ook naar buiten minen als het niet in of bij gebouwen is"). Zoekt vanaf mijn
 * plek de goedkoopste weg naar open ruimte: vrije vakjes zijn goedkoop, een blok weghakken kost iets meer. Een blok mag alleen weg als er
 * niets van lava of water bij zit; dat kijkt hij vlak voor het hakken nog eens na. */
final class DigOut implements Skills.Task {
    /** Wat er op een vakje zit: 0 = vrij, 1 = mag ik weghakken, -1 = blijf ik vanaf. */
    interface Grid { int at(int x, int y, int z); }
    static final int OPEN = 1500, MAX = 24_000;

    /** De zoektocht zelf, los van het spel (en dus te testen). Ik ben 2 hoog: elk vakje is mijn voeten, het vak erboven mijn hoofd. */
    static final class Search {
        private final Grid grid; private final int[] start;
        private final PriorityQueue<double[]> open = new PriorityQueue<>(Comparator.comparingDouble(a -> a[0]));
        private final Map<Long, double[]> best = new HashMap<>(); private final Map<Long, int[]> prev = new HashMap<>();
        private final Set<Long> closed = new HashSet<>(), done = new HashSet<>(); private int seen;
        List<int[]> path = List.of();
        /** Alleen bij "helemaal naar boven": wanneer ben ik er, en hoe hoog ligt de grond (stuurt het zoeken recht omhoog). */
        private Grid top; private int surface = Integer.MIN_VALUE;
        Search(int x, int y, int z, Grid grid, Grid top, int surface) { this(x, y, z, grid); this.top = top; this.surface = surface; }
        /** Alleen door open ruimte (mijn eigen trap, een grot): niets hakken. */
        boolean openOnly;
        /** Naar een vaste plek: hoe ver hoogstens zoeken, en de schatting stuurt erheen (twee keer zo zwaar: sneller klaar, weg iets langer). */
        private int[] doel; private int max = MAX;
        Search(int x, int y, int z, Grid grid, int[] doel, int max) { this(x, y, z, grid); this.doel = doel; this.max = max; top = (a, b, d) -> Math.abs(a - doel[0]) + Math.abs(b - doel[1]) + Math.abs(d - doel[2]) <= 2 ? 1 : 0; }
        private double guess(int[] n) { return doel == null ? guess(n[1]) : 2 * (Math.abs(n[0] - doel[0]) + Math.abs(n[1] - doel[1]) + Math.abs(n[2] - doel[2])); }
        private double guess(int y) { return top == null ? 0 : openOnly ? Math.max(0, surface - y) : 5.2 * Math.max(0, surface - y); }
        Search(int x, int y, int z, Grid grid) { this.grid = grid; start = new int[] { x, y, z }; best.put(key(start), new double[] { 0 }); open.add(new double[] { 0, x, y, z }); }
        private static long key(int[] p) { return ((long) (p[0] & 0x3ffffff) << 38) | ((long) (p[2] & 0x3ffffff) << 12) | (p[1] & 0xfff); }
        private boolean free(int x, int y, int z) { return grid.at(x, y, z) == 0 && grid.at(x, y + 1, z) == 0; }
        /** Hier is echt ruimte: 3x3 breed en 3 hoog vrij, en het hangt vast aan een grote open ruimte (niet mijn eigen uitgehakte holte). */
        boolean outside(int[] p) {
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 0; dy <= 2; dy++) if (grid.at(p[0] + dx, p[1] + dy, p[2] + dz) != 0) return false;
            if (closed.contains(key(p))) return false;
            var q = new ArrayDeque<int[]>(); var was = new HashSet<Long>(); q.add(p); was.add(key(p));
            while (!q.isEmpty() && was.size() < OPEN) {
                var a = q.poll();
                for (int[] d : DIRS) { var n = new int[] { a[0] + d[0], a[1] + d[1], a[2] + d[2] }; if (free(n[0], n[1], n[2]) && was.add(key(n))) q.add(n); }
            }
            if (was.size() >= OPEN) return true;
            closed.addAll(was); return false;
        }
        private static final int[][] DIRS = { { 0, 1, 0 }, { 1, 0, 0 }, { -1, 0, 0 }, { 0, 0, 1 }, { 0, 0, -1 }, { 0, -1, 0 } };
        /** 1 = gevonden, 0 = nog bezig, -1 = geen weg. */
        int step(int budget) {
            while (budget-- > 0) {
                var a0 = open.poll(); if (a0 == null || seen > max) return -1;
                var p = new int[] { (int) a0[1], (int) a0[2], (int) a0[3] };
                if (!done.add(key(p))) continue;
                seen++;
                if (top != null ? top.at(p[0], p[1], p[2]) == 1 : outside(p)) {
                    var out = new ArrayList<int[]>(); for (var a = p; a != null; a = prev.get(key(a))) out.add(a);
                    Collections.reverse(out); path = out; return 1;
                }
                for (int[] d : DIRS) {
                    var n = new int[] { p[0] + d[0], p[1] + d[1], p[2] + d[2] };
                    if (done.contains(key(n))) continue;
                    int feet = grid.at(n[0], n[1], n[2]), head = grid.at(n[0], n[1] + 1, n[2]);
                    if (feet < 0 || head < 0 || openOnly && feet + head > 0) continue;
                    // Liever omhoog of opzij dan omlaag; elk blok hakken telt als twee vakjes extra vliegen.
                    double cost = best.get(key(p))[0] + 1 + 2 * (feet + head) + (d[1] < 0 ? .5 : 0);
                    var b = best.get(key(n));
                    if (b == null || cost < b[0]) { best.put(key(n), new double[] { cost }); prev.put(key(n), p); open.add(new double[] { cost + guess(n), n[0], n[1], n[2] }); }
                }
            }
            return 0;
        }
    }

    /** Tot wanneer ik bezig ben eruit te komen (dan telt stilstaan elders niet als vastzitten), en waar het laatst niet lukte. */
    private static long busyT, failT; private static BlockPos failAt;
    static boolean busy() { return System.currentTimeMillis() - busyT < 300; }
    /** Hier net nog geprobeerd en niet gelukt? Dan niet meteen weer. */
    static boolean hopeless(BlockPos me) { return failAt != null && failAt.distSqr(me) < 4 * 4 && System.currentTimeMillis() - failT < 60_000; }
    /** Steeds weer vast op dezelfde plek: het mag toch nog eens. */
    static void retry() { failAt = null; }
    /** Helemaal naar boven, tot onder de open lucht (gezien 24-12: in een grot met water na het moss halen; gewoon "uit het gat" vond daar
     * de grot zelf goed genoeg, en elke vlucht gaf "geen route op de kaart"). Mag ook door water heen, nooit langs lava. */
    private final boolean up; private int startY = Integer.MIN_VALUE;
    DigOut() { this(false); }
    private DigOut(boolean up) { this.up = up; }
    /** Zit ik diep onder de grond: dan helemaal naar boven, anders gewoon uit het gat. */
    static DigOut best(Minecraft c) { return new DigOut(deep(c)); }
    /** Naar een bekende plek (het portaal) over mijn hele kaart, vliegend door wat vrij is en hakkend waar het dicht zit, nooit langs lava
     * (30-12: nieuwe lava op mijn eigen weg terug in de nether, een minuut dezelfde route geprobeerd en toen gestopt). */
    static DigOut naar(BlockPos to) { var d = new DigOut(false); d.doel = to; return d; }
    private BlockPos doel, start0;
    /** Een vakje dat nu niet geladen is, uit de kaart: 0 = vrij, 1 = dicht (hakken; vlakbij kijk ik nog eens echt), -1 = onbekend, water of lava ernaast. */
    static int kaart(String dim, int x, int y, int z) {
        var so = WorldMap.solid(dim, x, y, z); if (so == null || WorldMap.water(dim, x, y, z)) return -1;
        for (int ox = -1; ox <= 1; ox++) for (int oy = -1; oy <= 1; oy++) for (int oz = -1; oz <= 1; oz++) if (WorldMap.danger(dim, x + ox, y + oy, z + oz)) return -1;
        return so ? 1 : 0;
    }
    private boolean raised;
    /** Hoe hoog na het naar boven komen: 4 boven het land eromheen, hooguit 24 hoger dan nu. */
    static int boven(int y, int land) { return Math.max(y, Math.min(y + 24, land + 4)); }
    static DigOut toSurface() { return new DigOut(true); }
    boolean surfacing() { return up; }
    /** Hoogte van de grond. In mijn eigen schacht (één blok breed, open naar boven) is dat de rand eromheen en niet de bodem. */
    static int ground(Minecraft c, int x, int z) { return ground(top(c, x, z), top(c, x + 3, z), top(c, x - 3, z), top(c, x, z + 3), top(c, x, z - 3)); }
    static int ground(int here, int a, int b, int d, int e) { return Math.max(here, Math.min(Math.min(a, b), Math.min(d, e))); }
    private static int top(Minecraft c, int x, int z) { return c.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z); }
    /** In de overworld, minstens 12 blokken onder de grond boven mij. */
    static boolean deep(Minecraft c) {
        var me = c.player.blockPosition();
        return c.level.dimension().identifier().toString().equals("minecraft:overworld") && me.getY() < 56 && ground(c, me.getX(), me.getZ()) - me.getY() >= 12;
    }
    /** Ligt het doel niet meer hier onder de grond, dan begint de reis met naar boven gaan. dy: hoeveel hoger, far: hoe ver opzij. */
    static boolean first(int dy, double far, int toY) { return dy >= 12 || far > 24 && toY >= 50; }
    static boolean first(BlockPos me, BlockPos to) { return first(to.getY() - me.getY(), Math.hypot(to.getX() - me.getX(), to.getZ() - me.getZ()), to.getY()); }
    private Search search; private List<BlockPos> path; private int i = 1, tries, dug, trails; private boolean noOpen, noStairs, stairs; private Skills.Task sub; private boolean mining;
    private final Map<Long, Integer> memo = new HashMap<>(); private final Set<BlockPos> bad = new HashSet<>();
    public String titel() { return doel != null ? "Een andere weg naar " + doel.toShortString() : up ? "Naar boven, de grond uit" : "Uit het gat komen"; }
    public String doing() { return stairs && sub != null ? sub.doing() : path == null ? "weg naar buiten zoeken" : (mining ? "uitgang hakken" : "naar buiten") + " (" + i + "/" + (path.size() - 1) + ")"; }
    public void reset() { if (stairs) sub.reset(); else sub = null; }

    private boolean walked, trail; private int walkFrom, walks, stepFails;
    /** Vrije plekken waar een stap niet lukte: niet meer als vrij tellen. */
    private final java.util.Set<BlockPos> blocked = new java.util.HashSet<>();
    private int look(Minecraft c, BlockPos q) {
        var l = c.level; if (!World.has(l, q)) return doel == null || blocked.contains(q) || bad.contains(q) ? -1 : kaart(l.dimension().identifier().toString(), q.getX(), q.getY(), q.getZ());
        var st = l.getBlockState(q);
        if (blocked.contains(q)) return -1;
        if (up && st.getCollisionShape(l, q).isEmpty() && st.getFluidState().is(net.minecraft.tags.FluidTags.WATER)) return Resources.Dig.hotNear(l, q, 1) ? -1 : 0;
        // Vlak bij het begin mag een vrij vakje schuin naast lava: daar hang ik al, en anders kom ik nooit weg.
        if (doel != null && start0 != null && q.distSqr(start0) <= 5 * 5 && st.getCollisionShape(l, q).isEmpty() && st.getFluidState().isEmpty() && !World.danger(st)) {
            for (var d : Direction.values()) if (World.lava(l.getBlockState(q.relative(d)))) return -1;
            return 0;
        }
        if (st.getCollisionShape(l, q).isEmpty()) return st.getFluidState().isEmpty() && !Resources.Dig.hotNear(l, q, 1) && !World.danger(st) ? 0 : -1;
        return bad.contains(q) || !may(c, q) ? -1 : 1;
    }
    /** Mag dit blok weg: gewone grond, geen lava, water, zand of gravel erbij, en niets gebouwds of een bekende kist in de buurt. */
    static boolean mayDig(Minecraft c, BlockPos q) { return mayDig(c, q, false, false); }
    private static boolean mayDig(Minecraft c, BlockPos q, boolean waterBelow, boolean waterBeside) {
        var l = c.level;
        if (l.getBlockEntity(q) != null || !Resources.Dig.diggable(c, q, waterBelow, waterBeside)) return false;
        for (int[] o : new int[][] { { 0, 0 }, { 5, 0 }, { -5, 0 }, { 0, 5 }, { 0, -5 } }) if (Resources.Dig.built(l, q.offset(o[0], 0, o[1]))) return false;
        var m = Memory.current; if (m == null) return true;
        String dim = l.dimension().identifier().toString();
        for (var ch : m.chests()) if (ch.dim().equals(dim) && q.distSqr(new BlockPos(ch.x(), ch.y(), ch.z())) < 16 * 16) return false;
        return true;
    }
    /** Naar boven door een plafond boven water: water eronder (of vlak bij het begin ernaast) mag dan. */
    private boolean may(Minecraft c, BlockPos q) { return mayDig(c, q, up, up && q.getY() <= startY + 3); }
    private void again(String why) { Log.d("UITGANG", why + ": opnieuw zoeken"); path = null; search = null; sub = null; memo.clear(); tries++; noOpen = false; }

    public Skills.Status tick(Minecraft c, Hands h) {
        busyT = System.currentTimeMillis();
        var s = run(c, h);
        if (s.state() == Skills.State.MISLUKT) { failT = busyT; failAt = c.player.blockPosition(); Skills.Mine.release(c, h); Skills.Fly.stop(c, h); }
        return s;
    }
    private boolean centred;
    private int bestI = -1, bestY = Integer.MIN_VALUE; private long progT;
    private Skills.Status run(Minecraft c, Hands h) {
        var me = c.player.blockPosition(); if (startY == Integer.MIN_VALUE) startY = me.getY();
        // Voortgang meten in stappen en hoogte, niet in bewegen: springen tegen een muur is ook bewegen (gezien 25-12: minuten tegen
        // redstone ore gesprongen). 15 s niets beter: deze stap telt als mislukt.
        long now = System.currentTimeMillis(); if (progT == 0) progT = now;
        if (i > bestI || me.getY() > bestY) { bestI = Math.max(bestI, i); bestY = Math.max(bestY, me.getY()); progT = now; }
        else if (now - progT > 15_000 && !mining && path != null) {
            progT = now; Log.d("UITGANG", "15 s geen voortgang bij " + me.toShortString());
            if (sub != null) { sub = null; Skills.Walk.stop(c, h); Skills.Fly.stop(c, h); }
            if (i < path.size()) blocked.add(path.get(i)); trail = false; trails = 2; noOpen = true;
            if (++stepFails >= 2 && up && !noStairs) {
                noStairs = stairs = true; path = null; search = null; Log.d("UITGANG", "vrije weg lukt niet: ik land en hak een trap naar boven");
                sub = new Skills.Seq(List.of(new Skills.Optional(new Skills.Land(), "Landen"), new Resources.TunnelTo(new BlockPos(me.getX(), ground(c, me.getX(), me.getZ()), me.getZ())))); return Skills.Status.BUSY;
            }
            again("geen voortgang"); bestI = -1; return Skills.Status.BUSY;
        }
        if (stairs) {
            var s = sub.tick(c, h); if (s.state() == Skills.State.BEZIG) return s;
            stairs = false; sub = null; Skills.Mine.release(c, h); Skills.Walk.stop(c, h);
            if (s.state() == Skills.State.KLAAR && !deep(c)) return Skills.Status.done("");
            return Skills.Status.BUSY;
        }
        // Onder een dak op de grond (een huis): te voet door de deur naar buiten (gezien 25-12: 2 minuten vast in een village house).
        if (!up && !walked && c.level.dimension().identifier().toString().equals("minecraft:overworld") && c.player.onGround() && !c.level.canSeeSky(me.above())) {
            walked = true; var f = World.feet(c); var out = Skills.Go.toSky(c, f, f);
            if (out != null) { Log.d("UITGANG", "onder een dak: te voet naar buiten bij " + out.toShortString()); h.releaseAll(c); stairs = true; sub = new Skills.Walk(out, .8, "buiten"); return Skills.Status.BUSY; }
        }
        if (path == null) {
            if (tries > (doel != null ? 12 : 3)) return Skills.Status.fail("Ik kom niet uit het gat bij " + me.toShortString() + ".");
            // Mijn eigen weg omlaag terug, als die er nog is.
            if (up && trails < 2 && search == null) {
                trails++; var back = Crumbs.out(c);
                // Een lang kronkelpad door mijn eigen mijn (gezien 25-12: 164 stappen voor 30 blokken omhoog, en vast tegen redstone ore):
                // dan liever recht omhoog hakken.
                int depth = Math.max(1, ground(c, me.getX(), me.getZ()) - me.getY());
                if (back != null && back.size() > 2 * depth + 30) { Log.d("UITGANG", "mijn eigen weg is te lang (" + back.size() + " stappen voor " + depth + " omhoog), ik hak liever"); back = null; trails = 2; }
                if (back != null) { trail = true; path = back; i = 1; h.releaseAll(c); Log.d("UITGANG", "langs mijn eigen weg terug: " + back.size() + " stappen naar " + back.getLast().toShortString()); return Skills.Status.BUSY; }
            }
            if (search == null) {
                h.releaseAll(c); start0 = me;
                search = doel != null ? new Search(me.getX(), me.getY(), me.getZ(), (x, y, z) -> memo.computeIfAbsent(new BlockPos(x, y, z).asLong(), k -> look(c, new BlockPos(x, y, z))), new int[] { doel.getX(), doel.getY(), doel.getZ() }, 600_000)
                    : new Search(me.getX(), me.getY(), me.getZ(), (x, y, z) -> memo.computeIfAbsent(new BlockPos(x, y, z).asLong(), k -> look(c, new BlockPos(x, y, z))),
                    up ? (x, y, z) -> y >= ground(c, x, z) ? 1 : 0 : null, up ? ground(c, me.getX(), me.getZ()) : 0);
                // Eerst kijken of er al een open weg is: mijn eigen trap of een grot (gezien 24-12: hij hakte recht omhoog tot zijn pickaxe
                // brak, terwijl zijn trap nog open lag).
                search.openOnly = up && !noOpen;
            }
            int r = search.step(doel != null ? 3000 : 400);
            if (r == 0) return Skills.Status.BUSY;
            if (r < 0 && search.openOnly) {
                noOpen = true; search = null;
                // Zonder pickaxe: een trap hakken vanaf de grond. Zwevend recht omhoog duurt met de hand vijf keer zo lang.
                var left = Resources.Kit.uses(c, "minecraft:stone");
                if (!noStairs && left[0] + left[1] <= 0) {
                    noStairs = stairs = true; Log.d("UITGANG", "geen open weg en geen pickaxe: ik hak een trap met de hand");
                    sub = new Skills.Seq(List.of(new Skills.Optional(new Skills.Land(), "Landen"), new Resources.TunnelTo(new BlockPos(me.getX(), ground(c, me.getX(), me.getZ()), me.getZ()))));
                }
                return Skills.Status.BUSY;
            }
            // Recht omhoog vindt hij niets veiligs: dan een trap, die zoekt veel verder opzij (24-12: opgegeven op y -26).
            if (r < 0 && up && !noStairs) {
                noStairs = stairs = true; search = null; Log.d("UITGANG", "geen weg omhoog gevonden: ik zoek een trap naar boven");
                sub = new Skills.Seq(List.of(new Skills.Optional(new Skills.Land(), "Landen"), new Resources.TunnelTo(new BlockPos(me.getX(), ground(c, me.getX(), me.getZ()), me.getZ())))); return Skills.Status.BUSY;
            }
            if (r < 0) { Log.d("UITGANG", "geen veilige weg naar buiten vanaf " + me.toShortString()); return Skills.Status.fail("Ik vind geen veilige weg uit het gat bij " + me.toShortString() + "."); }
            path = search.path.stream().map(a -> new BlockPos(a[0], a[1], a[2])).toList(); search = null; i = 1;
            if (path.size() < 2) return Skills.Status.done("");
            int n = 0; for (var q : path.subList(1, path.size())) n += (solid(c, q) ? 1 : 0) + (solid(c, q.above()) ? 1 : 0);
            Log.d("UITGANG", "naar buiten vanaf " + me.toShortString() + " via " + path.size() + " stappen naar " + path.getLast().toShortString() + ", " + n + " blokken hakken");
        }
        if (sub != null) {
            var s = sub.tick(c, h);
            if (s.state() == Skills.State.BEZIG) return s;
            boolean was = mining; sub = null; mining = false;
            Skills.Mine.release(c, h);
            if (s.state() == Skills.State.OPSLAG_NODIG) return Skills.Status.fail("Mijn inventaris is vol.");
            if (s.state() == Skills.State.MISLUKT && walkFrom > 0) { Log.d("UITGANG", "mijn trap oplopen lukte niet (" + s.info() + "), dan vliegend"); trail = false; walks = 60; i = walkFrom; walkFrom = 0; path = null; search = null; trails = Math.max(0, trails - 1); return Skills.Status.BUSY; }
            walkFrom = 0;
            if (s.state() == Skills.State.MISLUKT && !was) {
                // Een vrije stap die niet lukt (vliegend tegen een rand): die plek niet nog eens; na twee keer landen en een trap hakken
                // (gezien 25-12: 10 minuten dezelfde 51 stappen, steeds tegen dezelfde muur op y 23).
                if (i < path.size()) blocked.add(path.get(i)); trail = false; trails = 2; noOpen = true;
                if (++stepFails >= 2 && up && !noStairs) {
                    noStairs = stairs = true; path = null; search = null; Log.d("UITGANG", "vrije weg lukt niet: ik land en hak een trap naar boven");
                    var me2 = c.player.blockPosition();
                    sub = new Skills.Seq(List.of(new Skills.Optional(new Skills.Land(), "Landen"), new Resources.TunnelTo(new BlockPos(me2.getX(), ground(c, me2.getX(), me2.getZ()), me2.getZ())))); return Skills.Status.BUSY;
                }
            }
            if (s.state() == Skills.State.MISLUKT) { again(was ? "hakken lukte niet" : "stap lukte niet (" + s.info() + ")"); return Skills.Status.BUSY; }
            if (!was) i++; else if (++dug > (up || doel != null ? 300 : 80)) return Skills.Status.fail("Ik ben te lang aan het hakken om uit het gat te komen.");
            return Skills.Status.BUSY;
        }
        if (i >= path.size()) {
            // Echt aan het einde? (26-12: "buiten bij y -5" terwijl mijn weg naar y 63 ging; de vlucht meldde klaar zonder er te zijn.)
            var end = path.getLast();
            if (me.distSqr(end) > 3 * 3 && (deep(c) || !c.level.canSeeSky(me.above()))) { again("niet bij het einde van mijn weg (" + me.toShortString() + ", einde " + end.toShortString() + ")"); return Skills.Status.BUSY; }
            // Buiten, maar nog in de opening van de grot (2-1: 56 minuten lang plande de vlucht naar huis vanaf y 60 steeds weer omlaag, dezelfde grot in):
            // eerst recht omhoog tot boven het land eromheen, dan is de weg naar huis open.
            if (up && !raised && Skills.Fly.canFly(c) && c.level.canSeeSky(me.above())) {
                raised = true; int land = -1000; for (int dx = -6; dx <= 6; dx += 3) for (int dz = -6; dz <= 6; dz += 3) land = Math.max(land, top(c, me.getX() + dx, me.getZ() + dz));
                int y = boven(me.getY(), land);
                if (y > me.getY()) { Log.d("UITGANG", "boven de opening uit: van y " + me.getY() + " naar " + y); var f = Skills.Fly.to(c, me.getX(), y, me.getZ(), "Boven de grot uit").precise(.4); f.raw = true; sub = f; return Skills.Status.BUSY; }
            }
            Log.d("UITGANG", "buiten bij " + me.toShortString()); return Skills.Status.done("");
        }
        var next = path.get(i);
        var cells = new ArrayList<BlockPos>();
        if (solid(c, next.above())) cells.add(next.above());
        if (solid(c, next)) cells.add(next);
        if (!cells.isEmpty()) {
            // Vlak voor het hakken nog een keer kijken: lava kan intussen gestroomd zijn.
            for (var q : cells) if (!may(c, q)) { bad.add(q); again("niet veilig om te hakken bij " + q.toShortString()); return Skills.Status.BUSY; }
            if (cells.stream().anyMatch(bad::contains)) { again("blok bleef staan"); return Skills.Status.BUSY; }
            // Rechtdoor of recht omhoog: tot 3 stappen tegelijk hakken, dan in één keer verder (blok voor blok kostte 25-12 vier minuten).
            var dir = next.subtract(path.get(i - 1));
            if (dir.getY() >= 0) for (int k = i + 1; k < Math.min(path.size(), i + 3); k++) {
                var q = path.get(k); if (!q.subtract(path.get(k - 1)).equals(dir)) break;
                var more = new ArrayList<BlockPos>(); for (var b : List.of(q, q.above())) if (solid(c, b) && !cells.contains(b)) more.add(b);
                if (more.stream().anyMatch(b -> bad.contains(b) || !may(c, b))) break;
                cells.addAll(more);
            }
            var m = new Skills.Mine(cells, st -> false, "Uitgang hakken", new net.minecraft.world.phys.AABB(next).inflate(4));
            m.tunnel.addAll(cells); m.noFly = true; m.noPickup = true; m.volMag = true; /* 30-12: met een volle tas kwam hij de grot niet uit om weg te leggen */ m.hand = true; m.hoverOk = true; m.noWaterPlug = up;
            bad.addAll(cells); mining = true; sub = m; // blijft het staan, dan een andere weg
            return Skills.Status.BUSY;
        }
        // Mijn eigen trap loop ik op. Vliegend botste hij in elke bocht (gezien 25-12: 8 keer "er zit iets in de weg" tegen dezelfde muur).
        if (trail && walks < 60) {
            int far = -1; for (int k = i; k < Math.min(path.size(), i + 20); k++) { var q = path.get(k); if (solid(c, q) || solid(c, q.above())) break; if (solid(c, q.below())) far = k; }
            if (far >= i) { walks++; walkFrom = i; i = far; var w = new Skills.Walk(path.get(far), .5, "mijn trap op"); w.quick = true; sub = w; return Skills.Status.BUSY; }
        }
        // Rechte vrije stukken in één keer vliegen.
        int last = i; var d = next.subtract(path.get(i - 1));
        // Recht omhoog of omlaag door een schacht van 1x1: eerst precies in het midden (26-12: 5 cm ernaast en hij bleef aan de rand hangen).
        if (d.getX() == 0 && d.getZ() == 0 && !centred) {
            var p0 = path.get(i - 1); double ox = c.player.getX() - (p0.getX() + .5), oz = c.player.getZ() - (p0.getZ() + .5);
            if (ox * ox + oz * oz > .15 * .15) { centred = true; var cf = Skills.Fly.to(c, p0.getX(), c.player.getBlockY(), p0.getZ(), "Midden in de schacht").precise(.1); cf.raw = true; sub = cf; i--; return Skills.Status.BUSY; }
        }
        centred = false;
        while (last + 1 < path.size() && path.get(last + 1).subtract(path.get(last)).equals(d) && !solid(c, path.get(last + 1)) && !solid(c, path.get(last + 1).above())
            && (doel == null || last - i < 24 && !heet(c, path.get(last)))) last++; // vlak bij lava stap voor stap: na een lang stuk glijdt hij door
        i = last; var to = path.get(last);
        var f = Skills.Fly.to(c, to.getX(), to.getY(), to.getZ(), "Uit het gat komen").precise(.2); f.raw = true; sub = f;
        return Skills.Status.BUSY;
    }
    /** Lava of vuur binnen 7 blokken opzij of 3 hoger of lager. */
    private static boolean heet(Minecraft c, BlockPos q) {
        String dim = c.level.dimension().identifier().toString();
        for (int x = -7; x <= 7; x++) for (int y = -3; y <= 3; y++) for (int z = -7; z <= 7; z++) if (WorldMap.danger(dim, q.getX() + x, q.getY() + y, q.getZ() + z)) return true;
        return false;
    }
    private static boolean solid(Minecraft c, BlockPos q) { return !c.level.getBlockState(q).getCollisionShape(c.level, q).isEmpty(); }
}
