package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.function.*;

/** Zoeken in alles wat geladen is (de hele render distance) in plaats van 48 blokken om mij heen, en als het daar niet ligt een
 * stuk verder vliegen en opnieuw kijken. timon 24-12: "hij moet ten alle tijden alle blokken uit zijn render distance precies
 * weten". Hiermee vindt hij ook dingen zonder vaste biome of plek: wilde pumpkins, lava en cobwebs. */
final class Wide {
    private Wide() {}

    /** Hop k van de verkenning, in stappen: in vierkanten steeds verder om het beginpunt heen, elke hop één stap van de vorige. */
    static int[] hop(int k) {
        int x = 0, z = 0, dx = 1, dz = 0, len = 1, left = 1, turns = 0;
        for (int i = 0; i < k; i++) {
            x += dx; z += dz;
            if (--left == 0) { int t = dx; dx = -dz; dz = t; if (++turns % 2 == 0) len++; left = len; }
        }
        return new int[] { x, z };
    }

    /** Eén zoekbeurt, de dichtstbijzijnde chunk eerst, een paar milliseconden per tik. */
    static final class Scan {
        private final Set<Block> blocks = new HashSet<>(); private final Predicate<BlockPos> ok; private final BlockPos me; private final int minY, maxY;
        private List<LevelChunk> todo; private int i; private double bd = Double.MAX_VALUE; BlockPos best;
        Scan(Minecraft c, Collection<String> ids, int minY, int maxY, Predicate<BlockPos> ok) {
            for (var id : ids) blocks.add(BuiltInRegistries.BLOCK.getValue(Identifier.parse(id)));
            this.ok = ok; this.minY = minY; this.maxY = maxY; me = c.player.blockPosition();
        }
        private double flat(LevelChunk ch) { return Math.hypot(ch.getPos().x() * 16 + 8 - me.getX(), ch.getPos().z() * 16 + 8 - me.getZ()); }
        /** Klaar? Dan staat de beste plek in best (null: niets). */
        boolean step(Minecraft c, long budgetNs) {
            long end = System.nanoTime() + budgetNs;
            if (todo == null) {
                todo = new ArrayList<>(); int far = Math.min(32, c.options.getEffectiveRenderDistance()) + 1, pcx = me.getX() >> 4, pcz = me.getZ() >> 4;
                for (int dx = -far; dx <= far; dx++) for (int dz = -far; dz <= far; dz++) {
                    var ch = c.level.getChunkSource().getChunk(pcx + dx, pcz + dz, ChunkStatus.FULL, false);
                    if (ch != null) todo.add(ch);
                }
                todo.sort(Comparator.comparingDouble(this::flat));
            }
            for (; i < todo.size(); i++) {
                if (System.nanoTime() > end) return false;
                var ch = todo.get(i);
                if (flat(ch) - 24 > bd) break; // dichterbij kan niet meer
                var secs = ch.getSections(); int low = c.level.getMinSectionY(), bx = ch.getPos().x() << 4, bz = ch.getPos().z() << 4;
                for (int s = 0; s < secs.length; s++) {
                    int by = (s + low) << 4; var sec = secs[s];
                    if (sec == null || by + 15 < minY || by > maxY || sec.hasOnlyAir() || !sec.maybeHas(this::is)) continue;
                    int asked = 0;
                    for (int y = 15; y >= 0 && asked < 400; y--) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                        if (by + y < minY || by + y > maxY || !is(sec.getBlockState(x, y, z))) continue;
                        var q = new BlockPos(bx + x, by + y, bz + z); double d = Math.sqrt(q.distSqr(me));
                        if (d >= bd) continue;
                        asked++;
                        if (ok.test(q)) { bd = d; best = q; }
                    }
                }
            }
            return true;
        }
        private boolean is(BlockState st) { return blocks.contains(st.getBlock()); }
    }

    /** Ligt dit open aan de oppervlakte en droog? (water telt mee in de hoogte, dus zand op de zeebodem valt af) */
    static boolean surface(Minecraft c, BlockPos q, int below) { return q.getY() >= c.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, q.getX(), q.getZ()) - 1 - below; }
    /** Water binnen 3 blokken: zodra ik hier graaf loopt het vol (gezien 24-12: sand scheppen onder water op een afgegraven strand). */
    static boolean damp(net.minecraft.world.level.Level l, BlockPos p) {
        for (var q : BlockPos.betweenClosed(p.offset(-3, 0, -3), p.offset(3, 1, 3))) if (l.getFluidState(q).is(net.minecraft.tags.FluidTags.WATER)) return true;
        return false;
    }

    /** Werk doen op de plekken die de zoekbeurt vindt; niets te vinden dan een stuk verder vliegen, hooguit zoveel keer. */
    static final class Roam implements Skills.Task {
        private static final int HOP = 256, PLACES = 14; private static final long MAX_MS = 12 * 60_000;
        private final String name; private final Collection<String> ids; private final int minY, maxY, apart, hops; private final BiPredicate<Minecraft, BlockPos> ok; private final Function<BlockPos, Skills.Task> at;
        private final List<BlockPos> been = new ArrayList<>(); private Skills.Task cur; private Scan scan; private BlockPos target, origin; private int hop, places, wait; private boolean moving; private long since; private int had = -1;
        private Skills.Status last; private final ToIntFunction<Minecraft> have;
        Roam(String name, Collection<String> ids, int minY, int maxY, int apart, int hops, ToIntFunction<Minecraft> have, BiPredicate<Minecraft, BlockPos> ok, Skills.Task first, Function<BlockPos, Skills.Task> at) {
            this.name = name; this.ids = ids; this.minY = minY; this.maxY = maxY; this.apart = apart; this.hops = hops; this.have = have; this.ok = ok; this.at = at; cur = first;
            last = Skills.Status.fail("Geen " + name + " gevonden.");
        }
        public String titel() { return cur != null ? cur.titel() : "Zoeken naar " + name; }
        public String doing() { return cur != null ? cur.doing() : "alles om mij heen bekijken"; }
        public void reset() { if (cur != null) cur.reset(); }
        @Override public int gained(Minecraft c) { return cur == null || moving ? -1 : cur.gained(c); }
        @Override public boolean unstick(String why) {
            if (cur == null) return false;
            if (cur.unstick(why)) return true;
            // De taak zelf weet niets meer: deze plek laten en verder zoeken.
            Log.d("ZOEKEN", "vast (" + why + "): deze plek voor " + name + " laat ik"); leave(); return true;
        }
        /** Waar ik een materiaal niet zag: {x, z, tijd}. Een uur lang daar niet weer zoeken. */
        private static final Map<String, List<long[]>> LEEG = new java.util.concurrent.ConcurrentHashMap<>();
        static void leeg(String wat, int x, int z, long now) { var l = LEEG.computeIfAbsent(wat, k -> new java.util.concurrent.CopyOnWriteArrayList<>()); l.removeIf(v -> now - v[2] > 3_600_000 || Math.hypot(v[0] - x, v[1] - z) < 32); l.add(new long[] { x, z, now }); }
        static boolean alLeeg(String wat, int x, int z, long now) { return LEEG.getOrDefault(wat, List.of()).stream().anyMatch(v -> now - v[2] <= 3_600_000 && Math.hypot(v[0] - x, v[1] - z) < 96); }
        private final Set<Long> gezocht = new HashSet<>(); private boolean hinted, travelled, saved; private BlockPos from, outAt;
        private String spotName() { return ids.iterator().next().replace("minecraft:", "") + " vindplaats"; }
        private static boolean near(Memory.Place p, BlockPos me, int r) { return Math.hypot(p.x() - me.getX(), p.z() - me.getZ()) < r; }
        private void remember(Minecraft c) {
            if (Memory.current == null) return;
            try { Memory.current.vindplaats(spotName(), new Memory.Place(c.level.dimension().identifier().toString(), target.getX(), target.getY(), target.getZ(), System.currentTimeMillis())); Log.d("ZOEKEN", "vindplaats van " + name + " onthouden"); }
            catch (IllegalArgumentException full) { Log.d("ZOEKEN", "geen ruimte om de vindplaats te onthouden"); }
        }
        private void leave() { var me = Minecraft.getInstance().player.blockPosition(); been.add(target != null && !moving ? target : me); cur = null; target = null; moving = false; scan = null; }
        public Skills.Status tick(Minecraft c, Hands h) {
            long now = System.currentTimeMillis(); int n = have.applyAsInt(c);
            if (had >= 0 && n > had && target != null && !moving && !saved) { saved = true; remember(c); }
            if (since == 0 || n > had) since = now;
            had = n;
            if (cur != null) {
                var s = cur.tick(c, h);
                if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
                Skills.Mine.release(c, h); Skills.Walk.stop(c, h);
                // Niet van mijn plek gekomen: dan ligt het aan mijn gat en niet aan de plek (gezien 25-12: in 20 s alle quartz afgestreept vanuit een gat).
                var me = c.player.blockPosition();
                if (!moving && target != null && from != null && s.state() == Skills.State.MISLUKT && !(cur instanceof Webs) && from.distSqr(me) < 8 * 8
                    && (outAt == null || outAt.distSqr(me) > 12 * 12) && Skills.Fly.canFly(c) && !DigOut.hopeless(me)) {
                    outAt = me; Log.d("ZOEKEN", "ik kom hier niet weg (" + s.info() + "): eerst uit het gat, dan weer naar " + name); final var to = target;
                    cur = new Skills.Seq(List.of(new Skills.Optional(DigOut.best(c), "Uit het gat"), new Skills.Later(name, () -> at.apply(to)))); return Skills.Status.BUSY;
                }
                if (!moving) { if (s.state() == Skills.State.KLAAR) return s; last = s; leave(); }
                cur = null; moving = false; wait = travelled ? 40 : 0; travelled = false; return Skills.Status.BUSY;
            }
            if (wait-- > 0) return Skills.Status.BUSY; // de chunks hier moeten nog binnenkomen
            if (places >= PLACES || now - since > MAX_MS) return last;
            if (scan == null) scan = new Scan(c, ids, minY, maxY, q -> been.stream().noneMatch(b -> b.distSqr(q) < (double) apart * apart) && ok.test(c, q));
            if (!scan.step(c, 4_000_000)) return Skills.Status.BUSY;
            target = scan.best; scan = null;
            if (target != null) {
                places++; Log.d("ZOEKEN", name + " gezien bij " + target.toShortString() + " (" + (int) Math.sqrt(target.distSqr(c.player.blockPosition())) + " blokken)");
                from = c.player.blockPosition(); cur = at.apply(target); return Skills.Status.BUSY;
            }
            // Eerst naar waar het de vorige keer lag (gezien 25-12: een bekende lavaplas vergeten en 6 rondes verkennen).
            var m = Memory.current; String here = c.level.dimension().identifier().toString();
            if (!hinted && hops > 0 && m != null) {
                hinted = true; var pl = m.vindplaats(spotName()); var me = c.player.blockPosition();
                if (pl != null && pl.dim().equals(here) && !near(pl, me, 48) && near(pl, me, 3000) && Skills.Fly.canFly(c)) {
                    Log.d("ZOEKEN", name + ": naar de vorige vindplaats"); moving = true; travelled = true;
                    cur = Skills.travel(c, new BlockPos(pl.x(), Math.max(pl.y() + 20, 100), pl.z()), "vindplaats van " + name); return Skills.Status.BUSY;
                }
            }
            // Dan naar een chunk waarvan ik weet dat het erin zit, ook als die nu niet geladen is.
            if (hops > 0 && gezocht.size() < 6 && Skills.Fly.canFly(c)) {
                var me = c.player.blockPosition();
                var v = Blokken.zoek(here, ids, me.getX(), me.getZ(), minY, maxY, 3000, q -> gezocht.contains((long) (q.x() >> 4) << 32 | (q.z() >> 4) & 0xFFFFFFFFL)
                    || World.has(c.level, new BlockPos(q.x(), q.y(), q.z())) || been.stream().anyMatch(b -> Math.hypot(b.getX() - q.x(), b.getZ() - q.z()) < apart));
                if (v != null && here.equals("minecraft:overworld")) {
                    gezocht.add((long) (v.x() >> 4) << 32 | (v.z() >> 4) & 0xFFFFFFFFL);
                    Log.d("ZOEKEN", name + ": volgens mijn kaart " + v.aantal() + "x " + v.soort().replace("minecraft:", "") + " bij " + v.x() + " " + v.y() + " " + v.z()); moving = true; travelled = true;
                    cur = Skills.travel(c, new BlockPos(v.x(), Math.max(v.y() + 20, 100), v.z()), "bekende plek met " + name); return Skills.Status.BUSY;
                }
            }
            if (hops > 0) { var hier = c.player.blockPosition(); leeg(here + " " + name, hier.getX(), hier.getZ(), now); }
            if (hop >= hops || !Skills.Fly.canFly(c) || !c.level.dimension().identifier().toString().equals("minecraft:overworld")) return last;
            if (origin == null) origin = c.player.blockPosition();
            // Niet nog eens hetzelfde rondje (2-1: vijf keer 10 stops voor poplar, samen ruim 11 minuten).
            while (hop < hops) { var v = hop(hop + 1); if (!alLeeg(here + " " + name, origin.getX() + v[0] * HOP, origin.getZ() + v[1] * HOP, now)) break; hop++; }
            if (hop >= hops) { Log.d("ZOEKEN", "hier in de buurt zocht ik net al naar " + name); return last; }
            var d = hop(++hop); var to = new BlockPos(origin.getX() + d[0] * HOP, Math.max(150, c.player.blockPosition().getY()), origin.getZ() + d[1] * HOP);
            Log.d("ZOEKEN", "nergens " + name + " in wat ik zie: verkennen " + hop + "/" + hops);
            moving = true; travelled = true; cur = Skills.travel(c, to, "verkennen voor " + name); return Skills.Status.BUSY;
        }
    }

    // ------------------------------------------------------------------ lava scheppen
    /** Mag ik hier staan om lava te scheppen? Vaste vloer, ruimte voor mij, en geen lava of vuur direct naast mij of naast mijn
     * vloer (timon 24-12: alleen scheppen als hij op vaste grond staat). */
    static boolean stand(Minecraft c, BlockPos s) {
        var l = c.level;
        if (!World.has(l, s) || !l.getBlockState(s.below()).isCollisionShapeFullBlock(l, s.below()) || World.danger(l.getBlockState(s.below()))) return false;
        for (int k = 0; k < 3; k++) { var q = s.above(k); if (!l.getBlockState(q).getCollisionShape(l, q).isEmpty() || !l.getFluidState(q).isEmpty() || World.danger(l.getBlockState(q))) return false; }
        for (var q : BlockPos.betweenClosed(s.offset(-1, -2, -1), s.offset(1, 2, 1))) if (World.lava(l.getBlockState(q)) || World.danger(l.getBlockState(q))) return false;
        return true;
    }
    static Vec3 top(BlockPos lava) { return new Vec3(lava.getX() + .5, lava.getY() + .8, lava.getZ() + .5); }
    /** Zie ik deze lava vanaf dit oogpunt, dichtbij genoeg voor een bucket? */
    static boolean scoopable(Minecraft c, Vec3 eye, BlockPos lava) {
        var f = c.level.getFluidState(lava);
        if (!f.isSource() || eye.distanceTo(top(lava)) > 4.2) return false;
        var hit = c.level.clip(new ClipContext(eye, top(lava), ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, c.player));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && hit.getBlockPos().equals(lava);
    }
    /** De veiligste plek om deze lava vanaf te scheppen: zo ver mogelijk ervan af. */
    static BlockPos bank(Minecraft c, BlockPos lava) {
        BlockPos best = null; double bd = 0; double min = World.lava(c.level.getBlockState(lava)) ? 2 : 1;
        for (int dy = 1; dy <= 2; dy++) for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            double d = Math.hypot(dx, dz); if (d < min || d <= bd) continue;
            var s = lava.offset(dx, dy, dz);
            if (!stand(c, s) || !scoopable(c, new Vec3(s.getX() + .5, s.getY() + 1.27, s.getZ() + .5), lava)) continue;
            bd = d; best = s;
        }
        return best;
    }
    /** Een plek op de grond, een stuk van de lava af, om te landen en vandaar te lopen. */
    static BlockPos arrive(Minecraft c, BlockPos bank) {
        var w = new World(c.level); BlockPos best = null; double bd = Double.MAX_VALUE;
        for (int dx = -14; dx <= 14; dx++) for (int dz = -14; dz <= 14; dz++) for (int dy = -4; dy <= 5; dy++) {
            var q = bank.offset(dx, dy, dz); double d = q.distSqr(bank);
            if (d >= bd || !Pathfinder.walkable(w, q.getX(), q.getY(), q.getZ()) || !c.level.getFluidState(q).isEmpty() || World.hot(c.level, q) || Skills.Unstuck.headroom(c, q) < 4) continue;
            bd = d; best = q;
        }
        return best;
    }
    static boolean lavaSpot(Minecraft c, BlockPos q) {
        return c.level.getFluidState(q).isSource() && c.level.getBlockState(q.above()).isAir() && c.level.getBlockState(q.above(2)).isAir()
            && (!c.level.dimension().identifier().toString().equals("minecraft:overworld") || c.level.canSeeSky(q.above()))
            && (World.lava(c.level.getBlockState(q)) || !Resources.Dig.hotNear(c.level, q, 6)) && !Resources.nearBases(q, 64) && !Resources.Dig.built(c.level, q) && bank(c, q) != null;
    }
    static Skills.Task lava(int goal) {
        int[] start = { -1 }; ToIntFunction<Minecraft> have = c -> Skills.count(c, Skills.item("minecraft:lava_bucket"));
        IntSupplier left = () -> { int n = have.applyAsInt(Minecraft.getInstance()); if (start[0] < 0 || n < start[0]) start[0] = n; return goal - (n - start[0]); };
        left.getAsInt();
        return fluid("lava", goal, have, left);
    }
    /** Water buckets: hetzelfde, maar dan met water aan de oppervlakte. */
    static Skills.Task water(int goal) {
        int[] start = { -1 }; ToIntFunction<Minecraft> have = c -> Skills.count(c, Skills.item("minecraft:water_bucket"));
        IntSupplier left = () -> { int n = have.applyAsInt(Minecraft.getInstance()); if (start[0] < 0 || n < start[0]) start[0] = n; return goal - (n - start[0]); };
        left.getAsInt();
        return fluid("water", goal, have, left);
    }
    /** Eerst de lege buckets, dan pas zoeken: anders vloog hij van de gevonden plek terug naar huis en was hij die kwijt (gezien 25-12). */
    private static Skills.Task fluid(String fluid, int goal, ToIntFunction<Minecraft> have, IntSupplier left) {
        return new Skills.Seq(List.of(new Room(), new Skills.Later("Buckets pakken", () -> {
            int miss = goal - Skills.count(Minecraft.getInstance(), Skills.item("minecraft:bucket"));
            var t = miss <= 0 || Resources.buckets == null ? null : Resources.buckets.apply(miss); return t != null ? new Skills.Optional(t, "Buckets pakken") : new Skills.Wait(1);
        // Zonder bucket niet gaan zoeken (30-12: 37 keer een bucket willen craften bij steeds een andere plek water).
        }), new Skills.Later("Heb ik een bucket?", () -> Skills.count(Minecraft.getInstance(), Skills.item("minecraft:bucket")) > 0 ? new Skills.Wait(0) : new Skills.Fail("Ik heb geen lege bucket en kan er geen halen of maken.")),
            new Roam(fluid, List.of("minecraft:" + fluid), -64, 319, 5, 10, have, Wide::lavaSpot, null, q -> new Lava(q, left, fluid))));
    }
    /** Eén keer om ruimte vragen als er te weinig vakken vrij zijn om buckets te craften en te vullen. */
    static final class Room implements Skills.Task {
        private boolean asked;
        public String titel() { return "Ruimte voor buckets"; }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (asked || Skills.free(c) >= 3) return Skills.Status.done("");
            asked = true; Log.d("SCHEPPEN", "te weinig plek voor buckets (vrij " + Skills.free(c) + "): eerst wegleggen");
            return new Skills.Status(Skills.State.OPSLAG_NODIG, "Te weinig plek voor buckets.");
        }
    }
    /** Buckets vullen bij één lavaplas (of bij water): ernaast landen, erheen lopen, gebukt blijven staan en scheppen. */
    static final class Lava implements Skills.Task {
        private final BlockPos first; private final IntSupplier left; private final String fluid; private Skills.Task sub; private Skills.ToHotbar fetch; private BlockPos lava, bank; private int t, still, moves; private boolean asked, walking;
        Lava(BlockPos first, IntSupplier left, String fluid) { this.first = first; this.left = left; this.fluid = fluid; }
        private boolean is(Minecraft c, BlockPos q) { return World.id(c.level.getBlockState(q)).equals("minecraft:" + fluid); }
        public String titel() { return (fluid.equals("lava") ? "Lava" : "Water") + " scheppen (nog " + Math.max(0, left.getAsInt()) + ")"; }
        public String doing() { return sub != null ? sub.doing() : "scheppen vanaf vaste grond"; }
        public void reset() { sub = null; fetch = null; t = 0; still = 0; }
        @Override public int gained(Minecraft c) { return sub != null ? -1 : Skills.count(c, Skills.item("minecraft:" + fluid + "_bucket")); }
        private Skills.Status end(Minecraft c, Hands h, Skills.Status s) { h.hold(c, Hands.Key.SNEAK, false); Skills.Walk.stop(c, h); return s; }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (left.getAsInt() <= 0) return end(c, h, Skills.Status.done("Buckets gevuld."));
            if (sub != null) {
                var s = sub.tick(c, h); if (s.state() == Skills.State.BEZIG) return s;
                sub = null; if (s.state() == Skills.State.MISLUKT) return end(c, h, s);
                return Skills.Status.BUSY;
            }
            if (fetch != null) { var s = fetch.tick(c, h); if (s.state() == Skills.State.BEZIG) return s; fetch = null; }
            if (c.gui.screen() != null) { Hands.closeScreen(c); return Skills.Status.BUSY; }
            var inv = c.player.getInventory(); int slot = -1, full = Skills.count(c, Skills.item("minecraft:" + fluid + "_bucket"));
            if (full > got) { moves = 0; taps = 0; } got = full;
            for (int i = 0; i < 36; i++) if (Workbench.id(inv.getItem(i)).equals("minecraft:bucket")) { slot = i; if (i < 9) break; }
            if (slot < 0) {
                if (!asked && Resources.buckets != null) { asked = true; sub = Resources.buckets.apply(left.getAsInt()); if (sub != null) return Skills.Status.BUSY; }
                return end(c, h, Skills.Status.fail("Ik heb geen lege bucket om lava te scheppen."));
            }
            // Tas vol met volle buckets: klaar voor nu, dan legt de lijst ze eerst in een shulker en komt terug (29-12: 25 minuten vast op "geen plek voor een volle bucket").
            if (inv.getFreeSlot() < 0 && inv.getItem(slot).getCount() > 1 && full >= 4 && (bulkOut || Brain.bulk(c) == null)) { Log.d("SCHEPPEN", "tas vol met " + full + " volle buckets: eerst wegleggen"); return end(c, h, Skills.Status.done("")); }
            if (inv.getFreeSlot() < 0 && inv.getItem(slot).getCount() > 1) { bulkOut = true; h.hold(c, Hands.Key.SNEAK, false); return new Skills.Status(Skills.State.OPSLAG_NODIG, "Geen plek voor een volle bucket."); }
            if (lava == null || !c.level.getFluidState(lava).isSource()) {
                lava = null; t = 0; var p = c.player;
                // Vanaf waar ik al veilig sta nog een stuk lava? Anders een andere plek aan deze plas.
                // Liefst wat het dichtst bij mijn kijkrichting ligt (gezien 25-12: 1121 graden rondgedraaid bij het scheppen).
                double bt = Double.MAX_VALUE; var eye = p.getEyePosition();
                if (bank != null && p.blockPosition().equals(bank) && stand(c, bank)) for (var q : BlockPos.betweenClosed(bank.offset(-4, -3, -4), bank.offset(4, 1, 4))) {
                    if (!is(c, q) || !scoopable(c, eye, q)) continue;
                    double turn = Skills.Mine.turnCost(eye.x, eye.y, eye.z, p.getYRot(), p.getXRot(), top(q).x, top(q).y, top(q).z);
                    if (turn < bt) { bt = turn; lava = q.immutable(); }
                }
                if (lava == null) {
                    double bd = Double.MAX_VALUE; bank = null; walking = false;
                    for (var q : BlockPos.betweenClosed(first.offset(-10, -2, -10), first.offset(10, 2, 10))) {
                        double d = q.distSqr(p.blockPosition());
                        if (d < bd && World.has(c.level, q) && is(c, q) && lavaSpot(c, q)) { bd = d; lava = q.immutable(); }
                    }
                    if (lava == null && p.blockPosition().distSqr(first) > 60 * 60) lava = first;
                    if (lava == null || moves++ > 12) return end(c, h, Skills.Status.fail("Hier kan ik geen lava meer scheppen vanaf vaste grond."));
                    bank = bank(c, lava);
                    if (bank == null) return end(c, h, Skills.Status.fail("Geen veilige vaste grond bij deze lava."));
                }
            }
            if (!c.player.blockPosition().equals(bank)) {
                h.hold(c, Hands.Key.SNEAK, false); still = 0;
                if (!walking) {
                    var a = arrive(c, bank); if (a == null) return end(c, h, Skills.Status.fail("Geen veilige plek om bij deze lava te landen."));
                    walking = true;
                    if (c.player.blockPosition().distSqr(bank) > 20 * 20 || !c.player.onGround()) { sub = new Skills.Seq(List.of(Skills.travel(c, a, "vaste grond bij de lava"), new Skills.Land())); return Skills.Status.BUSY; }
                }
                if (moves++ > 30) return end(c, h, Skills.Status.fail("Ik kom niet op de vaste grond bij de lava."));
                var w = new Skills.Walk(bank, .1, "de rand van " + (fluid.equals("lava") ? "de lava" : "het water")); w.quick = true; sub = w; return Skills.Status.BUSY;
            }
            // Alleen scheppen als ik echt stilsta op vaste grond.
            if (!stand(c, bank)) { lava = null; return Skills.Status.BUSY; }
            Skills.Walk.stop(c, h); h.hold(c, Hands.Key.SNEAK, true);
            if (!c.player.onGround() || Skills.Fly.flying(c) || c.player.getDeltaMovement().horizontalDistance() > .02) { still = 0; if (++t > 100) return end(c, h, Skills.Status.fail("Ik sta niet stil op vaste grond bij de lava.")); return Skills.Status.BUSY; }
            if (++still < 5) return Skills.Status.BUSY;
            if (slot >= 9) { fetch = new Skills.ToHotbar(slot); return Skills.Status.BUSY; }
            if (inv.getSelectedSlot() != slot) { h.hotbar(c, slot); return Skills.Status.BUSY; }
            if (++t > 100) return end(c, h, Skills.Status.fail("Scheppen lukte hier niet."));
            if (!scoopable(c, c.player.getEyePosition(), lava)) { if (t > 20) return end(c, h, Skills.Status.fail("Ik zie de lava niet vanaf vaste grond.")); return Skills.Status.BUSY; }
            if (Skills.lookAt(c, lava, top(lava), 2) && t % 8 == 0) {
                var eye = c.player.getEyePosition();
                var hit = c.level.clip(new ClipContext(eye, eye.add(c.player.getViewVector(1).scale(4.4)), ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, c.player));
                if (is(c, hit.getBlockPos())) { h.tap(c, Hands.Key.GEBRUIK); t = 0; still = 0; if (++taps > 60) return end(c, h, Skills.Status.fail("De buckets worden hier niet vol.")); }
            }
            return Skills.Status.BUSY;
        }
        private int taps, got; private boolean bulkOut;
    }

    // ------------------------------------------------------------------ obsidian
    /** Een water bucket halen (gezet door Brain), of null. */
    static Supplier<Skills.Task> waterBucket;
    /** Obsidian maken: water over een lavaplas gieten vanaf vaste grond, water terugpakken, en alleen hakken wat nergens aan lava grenst. */
    static Skills.Task obsidian(int goal) {
        int[] start = { -1 }; ToIntFunction<Minecraft> have = c -> Skills.count(c, Skills.item("minecraft:obsidian"));
        IntSupplier left = () -> { int n = have.applyAsInt(Minecraft.getInstance()); if (start[0] < 0 || n < start[0]) start[0] = n; return goal - (n - start[0]); };
        left.getAsInt();
        return new Skills.Seq(List.of(new Skills.Later("Water bucket pakken", () -> {
            var c = Minecraft.getInstance();
            if (Skills.bestTool(c, net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState()) < 0) return new Skills.Fail("Ik heb geen diamond pickaxe voor obsidian.");
            if (Skills.count(c, Skills.item("minecraft:water_bucket")) > 0) return new Skills.Wait(1);
            var t = waterBucket == null ? null : waterBucket.get(); return t != null ? t : water(1);
        }), new Roam("lava voor obsidian", List.of("minecraft:lava"), -64, 319, 5, 10, have, (c, q) -> lavaSpot(c, q) && pool(c, q) >= 6 && rim(c, q) != null, null, q -> new Obsidian(q, left))));
    }
    /** Hoeveel lava bronnen er in dit vlak vlakbij liggen. */
    private static int pool(Minecraft c, BlockPos q) { int n = 0; for (var p : BlockPos.betweenClosed(q.offset(-4, 0, -4), q.offset(4, 0, 4))) if (World.lava(c.level.getBlockState(p)) && c.level.getFluidState(p).isSource()) n++; return n; }
    /** {waar ik sta, het randblok waar het water op komt}: het randblok ligt naast de lava, ik sta er minstens 2 blokken vanaf. */
    static BlockPos[] rim(Minecraft c, BlockPos lava) {
        var l = c.level;
        for (var q : BlockPos.betweenClosed(lava.offset(-5, 0, -5), lava.offset(5, 0, 5))) {
            if (!l.getBlockState(q).isCollisionShapeFullBlock(l, q) || !l.getBlockState(q.above()).isAir()) continue;
            boolean beside = false; for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) beside |= World.lava(l.getBlockState(q.relative(d)));
            if (!beside) continue;
            for (var s : BlockPos.betweenClosed(q.offset(-3, 1, -3), q.offset(3, 2, 3))) {
                if (Math.hypot(s.getX() - q.getX(), s.getZ() - q.getZ()) < 1 || !stand(c, s)) continue;
                var eye = new Vec3(s.getX() + .5, s.getY() + 1.27, s.getZ() + .5); var to = Vec3.atBottomCenterOf(q.above());
                if (eye.distanceTo(to) > 4) continue;
                var hit = l.clip(new ClipContext(eye, to.add(to.subtract(eye).scale(.05)), ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, c.player));
                if (hit.getBlockPos().equals(q) && hit.getDirection() == net.minecraft.core.Direction.UP) return new BlockPos[] { s.immutable(), q.immutable() };
            }
        }
        return null;
    }
    static final class Obsidian implements Skills.Task {
        private final BlockPos at; private final IntSupplier left; private Skills.Task sub; private Skills.ToHotbar fetch; private BlockPos stand, rim; private int phase, t, still, walks;
        Obsidian(BlockPos at, IntSupplier left) { this.at = at; this.left = left; }
        public String titel() { return "Obsidian maken (nog " + Math.max(0, left.getAsInt()) + ")"; }
        public String doing() { return sub != null ? sub.doing() : phase == 0 ? "water over de lava gieten" : "water wacht: het stroomt over de lava"; }
        public void reset() { sub = null; fetch = null; t = 0; still = 0; }
        @Override public boolean unstick(String why) { return sub != null && sub.unstick(why); }
        @Override public int gained(Minecraft c) { return phase >= 3 ? Skills.count(c, Skills.item("minecraft:obsidian")) : -1; }
        private Skills.Status end(Minecraft c, Hands h, Skills.Status s) { h.hold(c, Hands.Key.SNEAK, false); Skills.Mine.release(c, h); Skills.Walk.stop(c, h); return s; }
        public Skills.Status tick(Minecraft c, Hands h) {
            var l = c.level; var p = c.player;
            if (sub != null) {
                var s = sub.tick(c, h); if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
                sub = null; if (s.state() == Skills.State.MISLUKT) return end(c, h, s);
                return Skills.Status.BUSY;
            }
            if (fetch != null) { var s = fetch.tick(c, h); if (s.state() == Skills.State.BEZIG) return s; fetch = null; }
            if (c.gui.screen() != null) { Hands.closeScreen(c); return Skills.Status.BUSY; }
            if (left.getAsInt() <= 0 && phase != 1 && phase != 2) return end(c, h, Skills.Status.done("Obsidian gehaald."));
            if (stand == null) {
                var r = rim(c, at); if (r == null) return end(c, h, Skills.Status.fail("Geen veilige rand om water op te gieten."));
                stand = r[0]; rim = r[1]; var a = arrive(c, stand); if (a == null) return end(c, h, Skills.Status.fail("Geen veilige plek om bij deze lava te landen."));
                sub = new Skills.Seq(List.of(Skills.travel(c, a, "vaste grond bij de lava"), new Skills.Land())); return Skills.Status.BUSY;
            }
            boolean poured = World.id(l.getBlockState(rim.above())).equals("minecraft:water") && l.getFluidState(rim.above()).isSource();
            if (phase == 0 && poured) { phase = 1; t = 0; }
            if (phase == 1) { if (++t < 20 * 7) { h.hold(c, Hands.Key.SNEAK, false); Skills.Walk.stop(c, h); return Skills.Status.BUSY; } phase = 2; t = 0; }
            if (phase == 2 && !poured) { phase = 3; t = 0; walks = 0; }
            if (phase == 0 || phase == 2) {
                if (!p.blockPosition().equals(stand)) {
                    h.hold(c, Hands.Key.SNEAK, false); still = 0;
                    if (walks++ > 5) { if (phase == 0) return end(c, h, Skills.Status.fail("Ik kom niet op de vaste grond bij de lava.")); phase = 3; t = 0; return Skills.Status.BUSY; }
                    var w = new Skills.Walk(stand, .1, "de rand van de lava"); w.quick = true; sub = phase == 0 ? w : new Skills.Optional(w, "Water terugpakken"); return Skills.Status.BUSY;
                }
                if (phase == 0 && !stand(c, stand)) return end(c, h, Skills.Status.fail("Hier sta ik niet veilig."));
                Skills.Walk.stop(c, h); h.hold(c, Hands.Key.SNEAK, true);
                if (++t > 200) { if (phase == 0) return end(c, h, Skills.Status.fail("Water gieten lukte hier niet.")); phase = 3; t = 0; return Skills.Status.BUSY; }
                if (!p.onGround() || Skills.Fly.flying(c) || phase == 0 && p.getDeltaMovement().horizontalDistance() > .02 || ++still < 5) return Skills.Status.BUSY;
                String want = phase == 0 ? "minecraft:water_bucket" : "minecraft:bucket"; int slot = -1; var inv = p.getInventory();
                for (int i = 0; i < 36; i++) if (Workbench.id(inv.getItem(i)).equals(want)) { slot = i; if (i < 9) break; }
                if (slot < 0) { if (phase == 0) return end(c, h, Skills.Status.fail("Ik heb geen water bucket meer.")); phase = 3; t = 0; return Skills.Status.BUSY; }
                if (slot >= 9) { fetch = new Skills.ToHotbar(slot); return Skills.Status.BUSY; }
                if (inv.getSelectedSlot() != slot) { h.hotbar(c, slot); return Skills.Status.BUSY; }
                var aim = phase == 0 ? Vec3.atBottomCenterOf(rim.above()) : Vec3.atCenterOf(rim.above());
                if (!Skills.lookAt(c, rim, aim, 1.5) || t % 8 != 0) return Skills.Status.BUSY;
                // Alleen gieten als mijn vizier echt op de bovenkant van het randblok staat.
                if (phase == 0 && !(c.hitResult instanceof BlockHitResult b && b.getBlockPos().equals(rim) && b.getDirection() == net.minecraft.core.Direction.UP)) return Skills.Status.BUSY;
                h.tap(c, Hands.Key.GEBRUIK); return Skills.Status.BUSY;
            }
            h.hold(c, Hands.Key.SNEAK, false);
            if (phase == 3) {
                if (++t < 60) return Skills.Status.BUSY; // het water zakt weg
                phase = 4; var found = new ArrayList<BlockPos>();
                for (var q : BlockPos.betweenClosed(rim.offset(-8, -2, -8), rim.offset(8, 1, 8))) {
                    if (!World.id(l.getBlockState(q)).equals("minecraft:obsidian")) continue;
                    boolean lava = false; for (var d : net.minecraft.core.Direction.values()) lava |= World.lava(l.getBlockState(q.relative(d)));
                    if (!lava) found.add(q.immutable());
                }
                if (found.isEmpty()) return end(c, h, Skills.Status.fail("Hier ligt geen obsidian die ik veilig kan hakken."));
                found.sort(Comparator.comparingDouble(q -> q.distSqr(p.blockPosition())));
                Log.d("ZOEKEN", found.size() + " obsidian veilig te hakken bij " + rim.toShortString());
                sub = new Skills.Mine(new ArrayList<>(found.subList(0, Math.min(found.size(), left.getAsInt()))), st -> World.id(st).equals("minecraft:obsidian"), "Obsidian hakken", new AABB(rim).inflate(9, 3, 9));
                return Skills.Status.BUSY;
            }
            return end(c, h, Skills.Status.fail("Deze plas is klaar."));
        }
    }

    // ------------------------------------------------------------------ cobwebs
    /** Shears halen of craften (gezet door Brain). */
    static Supplier<Skills.Task> shears;
    private static boolean web(Minecraft c, BlockPos q) { return World.id(c.level.getBlockState(q)).equals("minecraft:cobweb"); }
    /** Een spawner binnen zoveel blokken: daar blijf ik weg (cave spiders). */
    static boolean spawner(Minecraft c, BlockPos q, int r) {
        for (int cx = q.getX() - r >> 4; cx <= q.getX() + r >> 4; cx++) for (int cz = q.getZ() - r >> 4; cz <= q.getZ() + r >> 4; cz++) {
            var ch = c.level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false); if (ch == null) continue;
            for (var e : ch.getBlockEntities().keySet()) if (e.distSqr(q) < (double) r * r && World.id(c.level.getBlockState(e)).endsWith("spawner")) return true;
        }
        return false;
    }
    /** Vaste vloer vlak bij de cobweb waar ik kan staan zonder erin te hangen. */
    static BlockPos beside(Minecraft c, BlockPos web) {
        BlockPos best = null; double bd = Double.MAX_VALUE; var l = c.level;
        for (var q : BlockPos.betweenClosed(web.offset(-3, -3, -3), web.offset(3, 0, 3))) {
            double d = q.distSqr(web); if (d >= bd || d < 2) continue;
            if (!l.getBlockState(q.below()).isCollisionShapeFullBlock(l, q.below()) || !l.getBlockState(q).isAir() || !l.getBlockState(q.above()).isAir()) continue;
            bd = d; best = q.immutable();
        }
        return best;
    }
    /** Een plek aan de oppervlakte vlak boven dit punt waar ik een trap omlaag kan beginnen: geen water, sand of gravel. */
    static BlockPos entry(Minecraft c, BlockPos at) {
        var l = c.level; BlockPos best = null; double bd = Double.MAX_VALUE;
        for (int dx = -48; dx <= 48; dx += 2) for (int dz = -48; dz <= 48; dz += 2) {
            double d = Math.hypot(dx, dz); int x = at.getX() + dx, z = at.getZ() + dz;
            if (d >= bd || !World.has(l, x >> 4, z >> 4)) continue;
            var s = new BlockPos(x, l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
            if (World.log(l.getBlockState(s.below())) || !l.getBlockState(s.below()).isCollisionShapeFullBlock(l, s.below()) || damp(l, s.below()) || Resources.nearBases(s, 32) || Resources.Dig.built(l, s) || Resources.Dig.hotNear(l, s, 4)) continue;
            boolean good = true; for (int k = 1; k <= 6 && good; k++) good = Resources.Dig.diggable(c, s.below(k));
            if (good) { bd = d; best = s; }
        }
        return best;
    }
    static Skills.Task webs(int goal) {
        int[] start = { -1 }; ToIntFunction<Minecraft> have = c -> Skills.count(c, Skills.item("minecraft:cobweb"));
        IntSupplier left = () -> { int n = have.applyAsInt(Minecraft.getInstance()); if (start[0] < 0 || n < start[0]) start[0] = n; return goal - (n - start[0]); };
        left.getAsInt();
        // Liefst een mineshaft die niet zo diep zit (gezien 25-12: twee gangen van bijna 100 diep, samen 25 minuten); pas als die er niet is, elke.
        java.util.function.BiFunction<Integer, Integer, Skills.Task> search = (deepest, hops) -> new Roam("cobweb", List.of("minecraft:cobweb"), -60, 200, 10, hops, have,
            (c, q) -> !Webs.skipped(q) && (DigOut.deep(c) || DigOut.ground(c, q.getX(), q.getZ()) - q.getY() <= deepest) && !Resources.nearBases(q, 48) && !spawner(c, q, 20) && !Resources.Dig.hotNear(c.level, q, 4) && beside(c, q) != null, null, q -> new Webs(q, left));
        return new Skills.Seq(List.of(needShears("cobweb"), new Skills.Else(search.apply(70, 3), () -> search.apply(400, 10))));
    }
    /** Shears die nog niet bijna op zijn (de laatste 8 keer gebruikt bestTool ze niet meer). */
    static boolean usableShears(Minecraft c) { return Skills.count(c, s -> Workbench.id(s).equals("minecraft:shears") && s.getMaxDamage() - s.getDamageValue() > Resources.Kit.spare(s) + 8) > 0; } // bijna kapot telt niet: dan nieuwe maken
    static Skills.Task needShears(String what) {
        return new Skills.Later("Shears pakken", () -> {
            if (usableShears(Minecraft.getInstance())) return new Skills.Wait(1);
            var t = shears == null ? null : shears.get(); return t != null ? t : new Skills.Fail("Ik heb geen shears voor " + what + ".");
        });
    }
    /** Wanneer ik het laatst leaves aan het verzamelen was: dan altijd met de shears, anders vallen er geen leaves. */
    static volatile long leavesT;
    /** De cobwebs op één plek: van boven landen, een gang erheen, met de shears weghalen. */
    static final class Webs implements Skills.Task {
        private final BlockPos at; private final IntSupplier left; private Skills.Task sub; private int phase; private boolean direct;
        Webs(BlockPos at, IntSupplier left) { this.at = at; this.left = left; }
        public String titel() { return sub != null ? sub.titel() : "Cobwebs halen"; }
        public String doing() { return sub != null ? sub.doing() : ""; }
        public void reset() { if (sub != null) sub.reset(); }
        /** Een nieuwe route naar dezelfde plek helpt hooguit twee keer; daarna is de plek zelf het probleem. */
        @Override public boolean unstick(String why) { if (++stucks > 2) { skip(at, "steeds vast"); return false; } return sub != null && sub.unstick(why); }
        private int stucks; private long began;
        /** Hier kwam ik niet bij, of mijn AI sloeg het over: deze sessie niet meer, ook niet de cobwebs ernaast (gezien 25-12: na "overslaan" weer erheen). */
        private static final List<BlockPos> SKIP = java.util.Collections.synchronizedList(new ArrayList<>());
        private static volatile BlockPos busyAt;
        static boolean skipped(BlockPos q) { synchronized (SKIP) { return SKIP.stream().anyMatch(b -> b.distSqr(q) < 24 * 24); } }
        private static void skip(BlockPos q, String why) { if (skipped(q)) return; SKIP.add(q.immutable()); Log.d("ZOEKEN", "cobwebs bij " + q.toShortString() + " sla ik deze sessie over: " + why); }
        /** "Overslaan" gekozen terwijl ik hier mee bezig was. */
        static void skipCurrent() { var q = busyAt; if (q != null && System.currentTimeMillis() - belowT < 10_000) skip(q, "overslaan gekozen"); }
        private boolean surfaced; private int settle, shearsTries;
        /** Ik werk nu met opzet onder de grond: vastzitten betekent dan niet "helemaal naar boven". */
        private static volatile long belowT;
        static boolean below(Minecraft c) { return System.currentTimeMillis() - belowT < 5000 && DigOut.deep(c); }
        @Override public int gained(Minecraft c) { return phase == 3 ? Skills.count(c, Skills.item("minecraft:cobweb")) : -1; }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (began == 0) began = System.currentTimeMillis();
            busyAt = at; if (phase > 1 || direct) belowT = System.currentTimeMillis();
            if (phase < 3 && System.currentTimeMillis() - began > 8 * 60_000) { Skills.Mine.release(c, h); Skills.Walk.stop(c, h); skip(at, "na 8 minuten nog niet bij"); return Skills.Status.fail("Ik kom na 8 minuten nog niet bij de cobwebs."); }
            if (left.getAsInt() <= 0) { Skills.Mine.release(c, h); return Skills.Status.done("Cobwebs gehaald."); }
            if (sub != null) {
                var s = sub.tick(c, h); if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
                sub = null;
                if (s.state() == Skills.State.MISLUKT) { if (!direct) { if (phase >= 2 && usableShears(c)) skip(at, s.info()); return s; } direct = false; phase = 0; Log.d("GRAVEN", "niet rechtstreeks te bereiken (" + s.info() + "): via boven"); return Skills.Status.BUSY; }
                direct = false; return Skills.Status.BUSY;
            }
            switch (phase++) {
                case 0 -> {
                    // Al diep in de grond en de volgende ligt vlakbij: er rechtstreeks heen graven (gezien 25-12: 6 min omhoog en 3 omlaag voor 43 blokken).
                    var me = c.player.blockPosition(); var b0 = beside(c, at);
                    if (!surfaced && b0 != null && !c.player.onGround() && DigOut.deep(c) && settle++ < 60) { phase = 0; if (Skills.Fly.flying(c)) sub = new Skills.Optional(new Skills.Land(), "Landen"); return Skills.Status.BUSY; }
                    if (!surfaced && b0 != null && c.player.onGround() && DigOut.deep(c) && Math.hypot(me.getX() - at.getX(), me.getZ() - at.getZ()) < 90 && Math.abs(me.getY() - at.getY()) < 30) {
                        surfaced = true; direct = true; phase = 2; var tt = new Resources.TunnelTo(b0); tt.expand = 120_000; sub = tt; return Skills.Status.BUSY;
                    }
                    Log.d("GRAVEN", "cobweb bij " + at.toShortString() + " via boven, ik ben op " + me.toShortString() + (b0 == null ? ", geen plek ernaast" : "") + (DigOut.deep(c) ? " (diep)" : "") + (c.player.onGround() ? "" : " (niet op de grond)"));
                    if (DigOut.deep(c) && c.player.blockPosition().distSqr(at) < 30 * 30 && c.player.onGround()) return Skills.Status.BUSY; // al onder de grond vlakbij
                    var in = entry(c, at); if (in == null) return Skills.Status.fail("Hier kan ik nergens veilig omlaag graven.");
                    sub = new Skills.Seq(List.of(Skills.travel(c, in, "boven de mineshaft"), new Skills.Optional(new Skills.Land(), "Landen")));
                }
                case 1 -> { var b = beside(c, at); if (b == null) return Skills.Status.fail("Ik kan nergens naast de cobweb staan."); var tt = new Resources.TunnelTo(b); tt.expand = 120_000; sub = tt; }
                case 2 -> {
                    if (!usableShears(c)) { phase = 2; sub = needShears("cobweb"); if (shearsTries++ > 1) return Skills.Status.fail("Mijn shears zijn op."); return Skills.Status.BUSY; }
                    var found = new ArrayList<BlockPos>();
                    for (var q : BlockPos.betweenClosed(at.offset(-6, -3, -6), at.offset(6, 4, 6))) if (web(c, q) && !spawner(c, q, 18)) found.add(q.immutable());
                    if (found.isEmpty()) return Skills.Status.fail("De cobwebs zijn hier weg.");
                    found.sort(Comparator.comparingDouble(q -> q.distSqr(c.player.blockPosition())));
                    var m = new Skills.Mine(found, st -> World.id(st).equals("minecraft:cobweb"), "Cobwebs weghalen", new AABB(at).inflate(7)); m.noFly = true; sub = m;
                }
                default -> { return Skills.Status.fail("Hier zijn geen cobwebs meer."); }
            }
            return Skills.Status.BUSY;
        }
    }
}
