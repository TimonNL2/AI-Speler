package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.*;
import java.util.function.Predicate;

/** De eigen opslag van de bot (timon 24-12: "maak er wel een eigen storage voor zodat niet alle boeken in mijn storage komen"):
 * nette rijen dubbele kisten met het label "ai boeken" op een vrij, natuurlijk stuk grond bij de base ("maak er 10 a 15
 * dubbelkisten van"). Hierin gaan zijn enchanted books en reservestukken. "@ai bouw eigen opslag" zet ze allemaal neer; heeft hij
 * eerder een kist nodig, dan zet hij alvast de eerste. Een kist die timon zelf zo labelt mag ook. */
final class OwnStore implements Skills.Task {
    static final String LABEL = "ai boeken";
    static final int WANT = 12;
    private static final int NEAR = 6, FAR = 110;
    /** Kisten per rij en aantal rijen; het liefst twee rijen. Per dubbele kist 3 blokken breed, per rij 3 diep (looppad). */
    static final int[][] SHAPES = { { 6, 2 }, { 4, 3 }, { 3, 4 }, { 12, 1 }, { 5, 2 }, { 2, 5 } }; // 10 mag ook ("10 a 15")
    private final Brain b; private final Predicate<ItemStack> what; private Skills.Task sub; private String key = "";
    private final Set<BlockPos> full = new HashSet<>(); private int fails, built, before; private BlockPos box;
    private int want = 1; private boolean look; private BlockPos asked;
    OwnStore(Brain b, Predicate<ItemStack> what) { this.b = b; this.what = what; }
    /** Alle kisten neerzetten; look: alleen zeggen waar ze komen; asked: de hoek die jij kiest, of null. */
    OwnStore(Brain b, int want, boolean look, BlockPos asked) { this(b, null); this.want = want; this.look = look; this.asked = asked; }
    public String titel() { return "Eigen opslag (" + LABEL + ")" + (sub != null ? ": " + sub.titel() : ""); }
    public String doing() { return sub != null ? sub.doing() : "volgende stap kiezen"; }
    public void reset() { if (sub != null) sub.reset(); }
    @Override public boolean unstick(String why) { return sub != null && sub.unstick(why); }
    @Override public int gained(Minecraft c) { return sub == null ? -1 : sub.gained(c); }

    /** De eigen kisten in deze dimensie, dichtbij eerst; ook als ik er nog niet in keek. */
    static List<BlockPos> boxes(Brain b, Minecraft c) {
        var out = new ArrayList<BlockPos>(); if (Memory.current == null || c.player == null) return out;
        for (var s : Memory.current.labelledSpots(b.dim())) {
            var at = new BlockPos(s[0], s[1], s[2]);
            if (!Memory.sameLabel(Memory.current.label(b.dim(), s[0], s[1], s[2]), LABEL)) continue;
            // Weggehaald door iemand: label ook weg.
            if (World.has(c.level, at) && c.level.getBlockState(at).isAir()) { Memory.current.forgetAt(b.dim(), s[0], s[1], s[2]); Log.d("EIGENKIST", "kist op " + at.toShortString() + " is weg: label vergeten"); continue; }
            if (World.has(c.level, at) && !World.id(c.level.getBlockState(at)).endsWith("chest")) continue;
            out.add(at);
        }
        out.sort(Comparator.comparingDouble(q -> q.distSqr(c.player.blockPosition())));
        return out;
    }
    /** Koos je een andere base, dan tellen kisten ver daarvandaan niet mee: bij de nieuwe base komt een eigen opslag. */
    private boolean moved(BlockPos at) {
        var h = asked == null && Memory.current.homeSet(b.dim()) ? b.home() : null;
        return h != null && Math.hypot(at.getX() - h.getX(), at.getZ() - h.getZ()) > Memory.BASE_BEREIK;
    }
    private List<BlockPos> here(Minecraft c) { var l = boxes(b, c); l.removeIf(this::moved); return l; }
    private void start(String k, Skills.Task t) { key = k; sub = t; Log.d("EIGENKIST", k); }
    private int left(Minecraft c) { return what == null ? 0 : Skills.count(c, what); }
    public Skills.Status tick(Minecraft c, Hands h) {
        if (sub != null) {
            var s = sub.tick(c, h);
            if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
            sub = null;
            if (s.state() == Skills.State.MISLUKT) { Log.d("EIGENKIST", key + " lukte niet: " + s.info()); if (++fails >= 4) return Skills.Status.fail(s.info()); }
            else if (key.equals("neerleggen") && left(c) >= before) full.add(box); // er ging niets in: vol
            return Skills.Status.BUSY;
        }
        var all = here(c); var g = Memory.current.ownStore(b.dim());
        if (g != null && moved(new BlockPos(g[0], g[1], g[2]))) g = null; // de rijen van mijn vorige base
        int have = whole(c, g, all);
        if (all.isEmpty() && have > 0) all = here(c); // labels net hersteld
        if (what == null ? !look && have >= want : left(c) == 0) return Skills.Status.done(what != null || all.isEmpty() ? "" : "Mijn eigen opslag staat er: " + have + " dubbele kisten bij " + all.getFirst().toShortString() + ".");
        all.removeIf(q -> full.stream().anyMatch(f -> f.closerThan(q, 1.5)));
        if (what != null && !all.isEmpty()) {
            box = all.getFirst(); before = left(c);
            var put = new Skills.Chest(box, false, what, 27 * 64, "In mijn eigen opslag leggen");
            start("neerleggen", c.player.blockPosition().distSqr(box) > 32 * 32 ? new Skills.Seq(List.of(Skills.travel(c, box, "mijn eigen opslag"), put)) : put);
            return Skills.Status.BUSY;
        }
        if (what != null && built >= 2) return Skills.Status.fail("Mijn eigen opslag is vol en er een bijzetten lukte niet.");
        var home = asked != null ? asked : b.home();
        if (home == null) return Skills.Status.fail("Ik weet niet waar je base is, dus ik zet geen eigen opslag neer.");
        if (c.player.blockPosition().distSqr(home) > 48 * 48) { if (++fails > 3) return Skills.Status.fail("Ik kwam niet bij je base voor mijn eigen opslag."); start("naar de base", Skills.travel(c, home, "de base")); return Skills.Status.BUSY; }
        // De hoek en vorm blijven bewaard, zodat latere kisten in dezelfde rijen komen.
        if (g == null || asked != null && (g[0] != asked.getX() || g[1] != asked.getY() || g[2] != asked.getZ())) {
            // Staan er al kisten van mij maar weet ik de rij niet meer, dan daar verder (24-12: hij begon ergens anders opnieuw).
            if (asked == null) for (var o : all.stream().sorted(Comparator.comparingInt((BlockPos q) -> q.getX() + q.getZ())).toList()) { if (g == null && !chest(c, o.west())) g = fit(c, o, false); }
            if (g == null || asked != null) g = asked != null ? fit(c, asked, false) : find(c, home);
            if (g == null) return Skills.Status.fail(asked != null ? "Op " + asked.toShortString() + " passen geen 10 dubbele kisten." : "Ik vind bij je base geen vrije plek voor mijn eigen opslag. Zeg \"" + AiSpeler.prefix() + " bouw eigen opslag op x y z\" met de hoek waar het mag.");
            if (!look || asked != null) Memory.current.ownStore(b.dim(), g);
        }
        if (look) return Skills.Status.done("Mijn eigen opslag komt vanaf " + g[0] + " " + g[1] + " " + g[2] + " tot " + (g[0] + 3 * g[3] - 2) + " " + g[1] + " " + (g[2] + 3 * g[4] - 3) + ": " + g[4] + " rijen van " + g[3] + " dubbele kisten.");
        // Twee losse chests naast elkaar, of een helft die de verkeerde kant op kijkt: die helft opnieuw neerzetten (24-12: 3 van de 4).
        for (var o : slots(g)) {
            var bad = wrongHalf(c, o); if (bad == null || fixes.getOrDefault(bad, 0) >= 2) continue;
            fixes.merge(bad, 1, Integer::sum); redo(bad); return Skills.Status.BUSY;
        }
        // Eerst een halve kist afmaken, dan pas een nieuwe.
        BlockPos p = null; int halves = 2;
        for (int half = 1; half >= 0 && p == null; half--) for (var o : slots(g)) {
            boolean l = chest(c, o), r = chest(c, o.east());
            if (l && r || tried.getOrDefault(o, 0) >= 3 || (l || r) != (half == 1) || !l && !cell(c, o, false) || !r && !cell(c, o.east(), false)) continue;
            p = o; halves = l || r ? 1 : 2; break;
        }
        if (p == null) return have > 0 && what == null ? Skills.Status.done("Er staan " + have + " dubbele kisten; de rest van de plek is bezet.") : Skills.Status.fail("De plek van mijn eigen opslag is bezet.");
        int chests = Skills.count(c, Skills.item("minecraft:chest")), need = 2 * Math.max(1, what == null ? want - have : 1);
        if (chests < halves) { if (++fails > 3) return Skills.Status.fail("Ik heb geen chests voor mijn eigen opslag."); start("chests maken", b.makeTask(c, new Plan.Maak("chest", need - chests))); return Skills.Status.BUSY; }
        tried.merge(p, 1, Integer::sum); built++; place(c, p); return Skills.Status.BUSY;
    }
    private final Map<BlockPos, Integer> tried = new HashMap<>(), fixes = new HashMap<>();
    /** De chests in mijn rijen kijken naar het looppad ten zuiden ervan. */
    private static Direction face() { return Direction.SOUTH; }
    private static Direction facing(Minecraft c, BlockPos p) { return c.level.getBlockState(p).getValue(net.minecraft.world.level.block.ChestBlock.FACING); }
    private static boolean single(Minecraft c, BlockPos p) { return c.level.getBlockState(p).getValue(net.minecraft.world.level.block.ChestBlock.TYPE) == net.minecraft.world.level.block.state.properties.ChestType.SINGLE; }
    /** Echt één dubbele kist, en niet twee losse chests naast elkaar. */
    private static boolean joined(Minecraft c, BlockPos o) { return !single(c, o) && !single(c, o.east()) && facing(c, o) == facing(c, o.east()); }
    /** Welke helft opnieuw moet: 0 geen, 1 links, 2 rechts. */
    static int redoHalf(boolean l, boolean r, boolean joined, boolean lOk, boolean rOk) { return l && r && joined ? 0 : l && !lOk ? 1 : r && !rOk ? 2 : l && r ? 2 : 0; }
    private BlockPos wrongHalf(Minecraft c, BlockPos o) {
        boolean l = chest(c, o), r = chest(c, o.east());
        int k = redoHalf(l, r, l && r && joined(c, o), l && single(c, o) && facing(c, o) == face(), r && single(c, o.east()) && facing(c, o.east()) == face());
        var p = k == 0 ? null : k == 1 ? o : o.east();
        return p != null && Memory.sameLabel(Memory.current.label(b.dim(), p.getX(), p.getY(), p.getZ()), LABEL) ? p : null; // alleen mijn eigen chests
    }
    /** Eerst erin kijken: alleen een lege chest haal ik weg. */
    private void redo(BlockPos p) {
        final String dim = b.dim(); final long from = System.currentTimeMillis();
        start("losse helft bij " + p.toShortString() + " opnieuw neerzetten", new Skills.Seq(List.of(new Skills.Optional(new Gather.Peek(p), "In de chest kijken"), new Skills.Later("Chest oppakken", () -> {
            var ch = Memory.current.chestAt(dim, p.getX(), p.getY(), p.getZ());
            if (ch == null || ch.seen() < from || !ch.items().isEmpty()) { Log.d("EIGENKIST", "helft bij " + p.toShortString() + " laat ik staan: " + (ch == null || ch.seen() < from ? "kon er niet in kijken" : "er zit iets in")); fixes.put(p, 9); return new Skills.Wait(0); }
            return new Skills.Mine(List.of(p), bs -> World.id(bs).equals("minecraft:chest"), "Losse chest oppakken", new net.minecraft.world.phys.AABB(p).inflate(2));
        }))));
    }
    private static boolean chest(Minecraft c, BlockPos p) { return World.has(c.level, p) && World.id(c.level.getBlockState(p)).equals("minecraft:chest"); }
    /** Hele dubbele kisten: in mijn rijen kijk ik naar de blokken zelf en geef ik een helft zonder label alsnog een label. */
    private int whole(Minecraft c, int[] g, List<BlockPos> all) {
        if (g == null || !World.has(c.level, new BlockPos(g[0], g[1], g[2]))) return doubles(all.stream().map(q -> new int[] { q.getX(), q.getY(), q.getZ() }).toList());
        int n = 0;
        int whole = 0; for (var o : slots(g)) if (chest(c, o) && chest(c, o.east()) && joined(c, o)) whole++;
        if (lost(all.size(), whole)) {
            Log.d("EIGENKIST", "labels van mijn " + whole + " dubbele kisten waren weg: hersteld");
            for (var o : slots(g)) if (chest(c, o) && chest(c, o.east()) && joined(c, o)) for (var q : List.of(o, o.east())) if (Memory.current.label(b.dim(), q.getX(), q.getY(), q.getZ()).equals("opslag")) Memory.current.label(b.dim(), q.getX(), q.getY(), q.getZ(), LABEL);
        }
        for (var o : slots(g)) {
            boolean l = chest(c, o), r = chest(c, o.east()); if (l && r && joined(c, o)) n++;
            for (var q : List.of(o, o.east())) if (empty(c, q) && Memory.current.label(b.dim(), q.getX(), q.getY(), q.getZ()).equals("opslag") && l && r) Memory.current.label(b.dim(), q.getX(), q.getY(), q.getZ(), LABEL);
            for (var q : List.of(o, o.east())) if (chest(c, q) && (l && r) && Memory.current.label(b.dim(), q.getX(), q.getY(), q.getZ()).equals("opslag") && (all.contains(o) || all.contains(o.east()))) Memory.current.label(b.dim(), q.getX(), q.getY(), q.getZ(), LABEL);
        }
        return n;
    }
    /** Geen enkel label meer, maar precies in mijn rijen staan er minstens 4: dan zijn die van mij en is alleen het label kwijt. */
    static boolean lost(int labelled, int standing) { return labelled == 0 && standing >= 4; }
    private static Skills.Task step(BlockPos at) {
        return new Skills.Later("Ervoor gaan staan", () -> chest(Minecraft.getInstance(), at) ? new Skills.Wait(0) : new Skills.Optional(new Skills.Walk(at.relative(face(), 2), .5, null), "Ervoor gaan staan"));
    }
    /** Eén helft neerzetten; staat hij er al, dan niets. Lukt het niet, dan maakt een volgende ronde hem af. */
    private static Skills.Task half(BlockPos at, Predicate<ItemStack> chest) {
        return new Skills.Later("Chest", () -> chest(Minecraft.getInstance(), at) ? new Skills.Wait(0) : new Skills.Optional(new Skills.PlaceAt(at, chest, "chest").facing(face()), "chest"));
    }
    /** Twee chests naast elkaar, vanaf het looppad ten zuiden ervan: dan kijken ze dezelfde kant op en groeien ze samen. */
    private void place(Minecraft c, BlockPos p) {
        final BlockPos q = p.east(), stand = p.south(2); final String dim = b.dim(); Predicate<ItemStack> chest = Skills.item("minecraft:chest"); final int n = built;
        start("neerzetten", new Skills.Seq(List.of(c.player.blockPosition().distSqr(stand) > 12 * 12 ? Skills.travel(c, stand, "de plek voor mijn eigen opslag") : new Skills.Wait(0),
            step(p), half(p, chest), step(q), half(q, chest), new Skills.Later("Label", () -> {
            var mc = Minecraft.getInstance(); boolean any = false;
            for (var at : List.of(p, q)) {
                if (chest(mc, at)) { Memory.current.label(dim, at.getX(), at.getY(), at.getZ(), LABEL); any = true; }
            }
            if (any && n == 1) b.sayGear("Mijn eigen opslag komt bij " + p.toShortString() + " (label " + LABEL + "). Daar gaan mijn books en reservestukken in.");
            // Kwam er een naast de rij terecht: weer oppakken, anders staat hij in het looppad.
            var wrong = new ArrayList<Skills.Task>();
            for (var at : List.of(p, q)) {
                var real = Skills.PlaceAt.MOVED.remove(at);
                if (real == null || real.equals(p) || real.equals(q) || !chest(mc, real) || !Memory.current.label(dim, real.getX(), real.getY(), real.getZ()).equals("opslag")) continue;
                var known = Memory.current.chestAt(dim, real.getX(), real.getY(), real.getZ()); if (known != null) continue; // ooit geopend: dan is hij van timon
                wrong.add(new Skills.Optional(new Skills.Mine(List.of(real), bs -> World.id(bs).equals("minecraft:chest"), "Verkeerd geplaatste chest oppakken", new net.minecraft.world.phys.AABB(real).inflate(2)), "Chest oppakken"));
            }
            return !wrong.isEmpty() ? new Skills.Seq(wrong) : any ? new Skills.Wait(0) : Skills.failing("De chest voor mijn eigen opslag staat er niet.");
        }))));
    }
    /** Hoeveel dubbele kisten: twee helften naast elkaar tellen als één. */
    static int doubles(List<int[]> all) {
        var left = new HashSet<String>(); for (var p : all) left.add(p[0] + " " + p[1] + " " + p[2]); int n = 0;
        for (var p : all) if (left.remove(p[0] + " " + p[1] + " " + p[2])) {
            n++;
            for (var d : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) if (left.remove((p[0] + d[0]) + " " + p[1] + " " + (p[2] + d[1]))) break;
        }
        return n;
    }
    /** De linkerhelften van alle kisten in deze vorm (x, y, z, per rij, rijen). */
    static List<int[]> cells(int[] g) {
        var out = new ArrayList<int[]>();
        for (int row = 0; row < g[4]; row++) for (int k = 0; k < g[3]; k++) out.add(new int[] { g[0] + 3 * k, g[1], g[2] + 3 * row });
        return out;
    }
    private static List<BlockPos> slots(int[] g) { return cells(g).stream().map(p -> new BlockPos(p[0], p[1], p[2])).toList(); }

    /** Volgorde van zoeken: vanaf 6 blokken van de base, dichtbij eerst. */
    static List<int[]> ring() {
        var out = new ArrayList<int[]>();
        for (int x = -FAR; x <= FAR; x++) for (int z = -FAR; z <= FAR; z++) { int r = Math.max(Math.abs(x), Math.abs(z)); if (r >= NEAR && x * x + z * z <= FAR * FAR) out.add(new int[] { x, z }); }
        out.sort(Comparator.comparingInt(o -> o[0] * o[0] + o[1] * o[1]));
        return out;
    }
    static boolean ground(String id) { return id.matches("minecraft:(grass_block|dirt|coarse_dirt|podzol|rooted_dirt|moss_block|stone|andesite|diorite|granite|sandstone|snow_block)"); }
    /** Een vrije plek voor alle kisten: vlakke natuurlijke grond, met niets van timon, geen water, lava, vuur of portaal ernaast. */
    private static int[] find(Minecraft c, BlockPos home) {
        for (var o : ring()) for (int dy : new int[] { 0, 1, -1, 2, -2, 3, -3, 4 }) { var g = fit(c, home.offset(o[0], dy, o[1]), true); if (g != null) return g; }
        return null;
    }
    /** strict: ook natuurlijke grond en afstand tot bouwsels; bij een hoek die jij koos hoeft dat niet. */
    private static int[] fit(Minecraft c, BlockPos at, boolean strict) {
        if (!cell(c, at, strict) && (strict || !mineAt(c, at) && !empty(c, at))) return null;
        shape: for (var sh : SHAPES) {
            var g = new int[] { at.getX(), at.getY(), at.getZ(), sh[0], sh[1] }; var all = slots(g);
            for (var p : all) for (var q : List.of(p, p.east(), p.south(), p.south(2), p.east().south(2))) if (!cell(c, q, strict) && (strict || !mineAt(c, q) && !empty(c, q))) continue shape;
            var boxes = ClientMods.minihudBoxes();
            for (var p : all) if (danger(c, p) || strict && (Resources.Dig.built(c.level, p) || Resources.Dig.built(c.level, p.east()) || boxes.stream().anyMatch(a -> inside(a, p)))) continue shape;
            return g;
        }
        return null;
    }
    private static boolean inside(ClientMods.Area a, BlockPos p) { return p.getX() >= a.x1() - 2 && p.getX() <= a.x2() + 2 && p.getZ() >= a.z1() - 2 && p.getZ() <= a.z2() + 2; }
    /** Lucht of gras (ook de bovenste helft van tall_grass; daar vond hij eerst geen enkele plek door). */
    private static boolean open(net.minecraft.world.level.Level lvl, BlockPos p) { var s = lvl.getBlockState(p); return s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty(); }
    /** Een kist in mijn rijen waarvan ik weet dat hij leeg is (ooit geopend). */
    private static boolean empty(Minecraft c, BlockPos p) {
        if (!chest(c, p) || Memory.current == null) return false;
        var ch = Memory.current.chestAt(c.level.dimension().identifier().toString(), p.getX(), p.getY(), p.getZ()); return ch != null && ch.seen() > 0 && ch.items().isEmpty();
    }
    private static boolean mineAt(Minecraft c, BlockPos p) { return chest(c, p) && Memory.sameLabel(Memory.current.label(c.level.dimension().identifier().toString(), p.getX(), p.getY(), p.getZ()), LABEL); }
    private static boolean cell(Minecraft c, BlockPos p, boolean strict) {
        var lvl = c.level; if (!World.has(lvl, p)) return false;
        var s = lvl.getBlockState(p);
        return s.canBeReplaced() && s.getFluidState().isEmpty() && open(lvl, p.above()) && open(lvl, p.above(2)) && lvl.getBlockEntity(p.below()) == null
            && (strict ? ground(World.id(lvl.getBlockState(p.below()))) : !lvl.getBlockState(p.below()).getCollisionShape(lvl, p.below()).isEmpty() && !World.usable(lvl.getBlockState(p.below())));
    }
    private static boolean danger(Minecraft c, BlockPos p) {
        for (var q : BlockPos.betweenClosed(p.offset(-6, -4, -6), p.offset(7, 5, 7))) {
            var s = c.level.getBlockState(q);
            if (World.lava(s) || World.id(s).matches("minecraft:(fire|soul_fire|magma_block|nether_portal)")) return true;
            if (!s.getFluidState().isEmpty() && q.closerThan(p, 3)) return true;
        }
        return false;
    }

    // ---- books eruit
    static boolean book(ItemStack s) { return s.is(Items.ENCHANTED_BOOK); }
    /** Los materiaal halen, maar alleen uit mijn eigen kisten dichtbij; null = daar ligt het niet. */
    static Skills.Task fetch(Brain b, Minecraft c, String id, int n) {
        var tasks = new ArrayList<Skills.Task>(); int left = n;
        for (var at : boxes(b, c)) {
            var ch = at.closerThan(c.player.blockPosition(), 64) ? Memory.current.chestAt(b.dim(), at.getX(), at.getY(), at.getZ()) : null;
            int take = ch == null ? 0 : Math.min(left, ch.items().getOrDefault(id, 0)); if (take <= 0) continue;
            tasks.add(new Skills.Chest(at, true, Skills.item(id), take, "Haal " + take + "x " + id.replace("minecraft:", "") + " uit mijn eigen opslag")); left -= take;
        }
        return tasks.isEmpty() ? null : new Skills.Seq(tasks);
    }
    /** Books pakken uit deze kist; wat erbij komt mag ik in deze opdracht gebruiken. */
    static Skills.Task books(BlockPos at, java.util.function.Supplier<Predicate<ItemStack>> want, int max, String why) {
        var had = new HashMap<String, Integer>();
        return new Skills.Seq(List.of(new Skills.Later(why, () -> {
            var mc = Minecraft.getInstance(); had.clear(); had.putAll(carried(mc));
            var w = want.get(); if (w == null) return new Skills.Wait(0);
            return new Skills.Optional(new Skills.Chest(at, true, s -> book(s) && w.test(s), max, why).enchantedToo(), why);
        }), new Skills.Later(why, () -> {
            more(had, carried(Minecraft.getInstance())).forEach((k, n) -> { Owned.add(k, n); Log.d("BOOKS", why + ": " + n + "x " + k); });
            return new Skills.Wait(0);
        })));
    }
    private static Map<String, Integer> carried(Minecraft c) { var m = new HashMap<String, Integer>(); for (var s : c.player.getInventory().getNonEquipmentItems()) if (book(s)) m.merge(Owned.sig(s), 1, Integer::sum); return m; }
    /** Wat er in now meer is dan in had. */
    static Map<String, Integer> more(Map<String, Integer> had, Map<String, Integer> now) {
        var out = new TreeMap<String, Integer>(); now.forEach((k, n) -> { int d = n - had.getOrDefault(k, 0); if (d > 0) out.put(k, d); }); return out;
    }
}
