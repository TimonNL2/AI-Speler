package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.function.Predicate;

/** Veel steen halen zoals een speler dat doet: een gang van 3 breed en 3 hoog recht vooruit. De spullen vallen op zijn pad en gaan
 * vanzelf mee, en tijdens de vaste pauze na elk blok draait hij al naar het volgende. Aan het eind 3 opzij en ernaast terug.
 * Lava: geen plak met lava binnen 5 blokken, geen blok met lava binnen 2 of water ernaast, en elke tik opnieuw kijken om hem heen. */
final class Galerij {
    static final int LANG = 32;
    private static final Set<String> STEEN = Set.of("minecraft:stone", "minecraft:deepslate", "minecraft:andesite", "minecraft:diorite", "minecraft:granite", "minecraft:tuff", "minecraft:netherrack", "minecraft:blackstone", "minecraft:sandstone", "minecraft:calcite");
    /** Alleen steen dat in grote stukken voorkomt, en pas bij grote hoeveelheden. */
    static boolean steen(String block) { return STEEN.contains(block); }
    static boolean loont(String block, int nog) { return STEEN.contains(block) && nog >= 96; }

    private final Predicate<String> want; private final Predicate<BlockPos> verboden;
    private List<BlockPos> pad = List.of(); private int at; private Direction dir, opzij; private boolean zij;
    private final Set<BlockPos> skip = new HashSet<>(); private final Map<BlockPos, Integer> geslagen = new HashMap<>();
    private final Set<BlockPos> slecht = new HashSet<>();
    private Skills.Task go; private int goT, goFails; private double goBest;
    /** Plekken waar water in de gang kwam: daar 6 blokken omheen geen nieuwe gang (30-12: 5 keer achter elkaar hetzelfde water op y 30). */
    private static final List<BlockPos> NAT = new ArrayList<>(); private static String natDim = "";
    static boolean dichtbij(List<int[]> nat, int x, int y, int z, int r) { for (var n : nat) if ((n[0] - x) * (n[0] - x) + (n[1] - y) * (n[1] - y) + (n[2] - z) * (n[2] - z) <= r * r) return true; return false; }
    private static void nat(Minecraft c, BlockPos q) { bijNat(c, q); if (NAT.size() > 200) NAT.removeFirst(); NAT.add(q); }
    private static boolean bijNat(Minecraft c, BlockPos f) {
        String d = c.level.dimension().identifier().toString(); if (!d.equals(natDim)) { natDim = d; NAT.clear(); }
        return dichtbij(NAT.stream().map(q -> new int[] { q.getX(), q.getY(), q.getZ() }).toList(), f.getX(), f.getY(), f.getZ(), 6);
    }
    /** Water binnen dezelfde afstand als waarop ik in de gang alarm sla: daar begin ik niet aan, ook niet als er nog een muur tussen zit. */
    private static boolean water(Minecraft c, BlockPos f) {
        for (var q : BlockPos.betweenClosed(f.offset(-2, -2, -2), f.offset(2, 2, 2))) if (q.distSqr(f) < 9 && !c.level.getFluidState(q).isEmpty()) return true;
        return false;
    }
    /** Ben ik echt aan het hakken, en niet onderweg naar de gang? */
    boolean hakt() { return go == null && fetch == null && plug == null; } private Skills.ToHotbar fetch; private Skills.Plug plug; private int plugs;
    private BlockPos doel; private Vec3 mik; private int mikT, slaT, wachtT; int gangen, gebroken;

    Galerij(Predicate<String> want, Predicate<BlockPos> verboden) { this.want = want; this.verboden = verboden; }
    String doing() { return fetch != null ? "gereedschap pakken" : plug != null ? "lava/water dichtmaken" : go != null ? "naar mijn gang" : "gang van 3 breed, stap " + at + " van " + (pad.size() - 1); }
    void reset() { if (go != null) go = null; fetch = null; doel = null; }
    /** Vast: deze gang laten en een andere kiezen. */
    void laat() { if (at < pad.size()) slecht.add(pad.get(at)); pad = List.of(); go = null; doel = null; }

    // ------------------------------------------------------------------ gang kiezen
    /** De 9 vakjes van een plak: eerst het midden (daar loop ik), dan de zijkanten. */
    static int[][] vakken(int dx, int dz) {
        var out = new int[9][]; int n = 0;
        for (int s : new int[] { 0, -1, 1 }) for (int up = 0; up < 3; up++) out[n++] = new int[] { -dz * s, up, dx * s };
        return out;
    }
    private static List<BlockPos> cellen(BlockPos f, Direction d) {
        var out = new ArrayList<BlockPos>(9); for (var v : vakken(d.getStepX(), d.getStepZ())) out.add(f.offset(v[0], v[1], v[2])); return out;
    }
    private boolean wil(Minecraft c, BlockPos q) { return want.test(World.id(c.level.getBlockState(q))); }
    private int rijk(Minecraft c, BlockPos f, Direction d) { int n = 0; for (var q : cellen(f, d)) if (wil(c, q)) n++; return n; }
    /** Kan ik over deze plek lopen als de plak weg is: vaste vloer, midden te hakken, en alles ver van lava, base en bouwsels? */
    private boolean kan(Minecraft c, BlockPos f, boolean omlaag) {
        var l = c.level;
        if (!World.has(l, f) || slecht.contains(f) || verboden.test(f)) return false;
        var vloer = l.getBlockState(f.below());
        if (!vloer.getFluidState().isEmpty() || World.danger(vloer) || !vloer.isCollisionShapeFullBlock(l, f.below())) return false;
        for (int up = 0; up < (omlaag ? 3 : 2); up++) { var q = f.above(up); if (!l.getBlockState(q).isAir() && !Resources.Dig.diggable(c, q)) return false; if (!l.getFluidState(q).isEmpty()) return false; }
        return !water(c, f) && !bijNat(c, f) && !Resources.Dig.hotNear(l, f, 5);
    }
    /** Lucht waar ik vanaf hier door open ruimte bij kan (28 blokken rond, begrensd): een grot achter een muur is geen begin. */
    private static Set<Long> bereik(Minecraft c, BlockPos me) {
        var seen = new HashSet<Long>(); var q = new ArrayDeque<BlockPos>(); q.add(me); seen.add(me.asLong());
        while (!q.isEmpty() && seen.size() < 60_000) {
            var p = q.poll();
            for (var d : Direction.values()) {
                var n = p.relative(d);
                if (Math.abs(n.getX() - me.getX()) > 28 || Math.abs(n.getZ() - me.getZ()) > 28 || n.getY() > me.getY() + 16 || n.getY() < me.getY() - 34 || seen.contains(n.asLong())) continue;
                var st = c.level.getBlockState(n); if (!st.getCollisionShape(c.level, n).isEmpty() || !st.getFluidState().isEmpty()) continue;
                seen.add(n.asLong()); q.add(n);
            }
        }
        return seen;
    }
    /** Een gang vanaf hier: rechtdoor zolang er genoeg steen is, anders een trede omlaag (hooguit zoveel). Stopt bij gevaar of na 4 arme plakken. */
    private List<BlockPos> plan(Minecraft c, BlockPos from, Direction d, int len, int omlaag) {
        var out = new ArrayList<BlockPos>(); out.add(from); var p = from; int arm = 0, goed = 1;
        for (int k = 0; k < len; k++) {
            var vlak = p.relative(d); var lager = vlak.below();
            boolean kv = kan(c, vlak, false), kl = omlaag > 0 && kan(c, lager, true);
            if (!kv && !kl) break;
            int rv = kv ? rijk(c, vlak, d) : -1, rl = kl ? rijk(c, lager, d) : -1;
            var n = kv && (rv >= 6 || !kl || rv >= rl) ? vlak : lager;
            if (n == lager) omlaag--;
            int r = n == vlak ? rv : rl; out.add(n); p = n;
            if (r >= 4) { arm = 0; goed = out.size(); } else if (++arm > (n == lager ? 6 : 4)) break;
        }
        return new ArrayList<>(out.subList(0, goed));
    }
    private int opbrengst(Minecraft c, List<BlockPos> p, Direction d) { int n = 0; for (int i = 1; i < p.size(); i++) n += rijk(c, p.get(i), d); return n; }
    private boolean neem(Minecraft c, List<BlockPos> p, Direction d) { pad = p; at = 1; dir = d; doel = null; skip.clear(); gangen++; return true; }
    /** Beste nieuwe gang: vanaf waar ik sta, anders vanaf een plek binnen 24 blokken. */
    private boolean kies(Minecraft c) {
        zij = false; opzij = null; long t0 = System.nanoTime();
        var me = c.player.blockPosition(); if (!Terrain.standable(c, me)) for (int k = 1; k < 4 && !Terrain.standable(c, me); k++) me = me.below();
        record K(BlockPos p, Direction d, double w) {}
        var open = bereik(c, c.player.blockPosition());
        var ks = new ArrayList<K>(); var mp = new BlockPos.MutableBlockPos();
        for (int dx = -24; dx <= 24; dx += 3) for (int dz = -24; dz <= 24; dz += 3) for (int y = me.getY() + 12; y >= me.getY() - 32; y--) {
            mp.set(me.getX() + dx, y, me.getZ() + dz);
            if (c.level.getBlockState(mp.below()).isAir() || !open.contains(mp.asLong()) || !Terrain.standable(c, mp)) continue;
            var s = mp.immutable();
            for (var d : Direction.Plane.HORIZONTAL) {
                int n = 0; for (int k = 1; k <= 13; k += 3) n += rijk(c, s.relative(d, k).below(k <= 4 ? 0 : 1), d);
                if (n >= 15) ks.add(new K(s, d, n - Math.sqrt(s.distSqr(me)) * .6));
            }
        }
        if (Terrain.standable(c, me)) for (var d : Direction.Plane.HORIZONTAL) ks.add(new K(me, d, 60));
        ks.sort(Comparator.comparingDouble(k -> -k.w));
        List<BlockPos> best = null; Direction bd = null; double bw = 0; int t = 0;
        for (var k : ks) {
            if (++t > 24) break;
            var p = plan(c, k.p, k.d, LANG, 10); int n = opbrengst(c, p, k.d);
            double w = n / (p.size() + 4.0) - Math.sqrt(k.p.distSqr(me)) * .05;
            if (n >= 48 && w > bw && !slecht.contains(k.p) && !water(c, k.p) && !bijNat(c, k.p) && !verboden.test(k.p) && !Resources.Dig.hotNear(c.level, k.p, 5)) { best = p; bd = k.d; bw = w; }
        }
        if (best == null) return false;
        Log.d("GALERIJ", "gang van " + (best.size() - 1) + " stappen vanaf " + best.getFirst().toShortString() + " naar het " + bd.getName() + ", " + opbrengst(c, best, bd) + " blokken (gezocht in " + (System.nanoTime() - t0) / 1_000_000 + " ms)");
        return neem(c, best, bd);
    }
    /** Aan het eind: 3 opzij, en dan ernaast terug. Zo gaat een hele laag weg zonder lopen. */
    private boolean verder(Minecraft c) {
        if (pad.size() < 2) return kies(c);
        var hier = pad.getLast();
        if (!zij) {
            for (var o : opzij != null ? List.of(opzij) : List.of(dir.getClockWise(), dir.getCounterClockWise())) {
                var p = plan(c, hier, o, 3, 0); if (p.size() < 4) continue;
                var terug = plan(c, p.getLast(), dir.getOpposite(), LANG, 0); if (opbrengst(c, terug, dir.getOpposite()) < 36) continue;
                opzij = o; heen = dir; zij = true; return neem(c, p, o);
            }
            return kies(c);
        }
        zij = false; var d = heen.getOpposite(); var p = plan(c, hier, d, LANG, 0);
        return opbrengst(c, p, d) >= 24 ? neem(c, p, d) : kies(c);
    }
    private Direction heen;

    // ------------------------------------------------------------------ hakken en lopen
    private void los(Minecraft c, Hands h) { Skills.Mine.release(c, h); Skills.Walk.stop(c, h); }
    private List<BlockPos> open(Minecraft c, int i) {
        var out = new ArrayList<BlockPos>(); if (i >= pad.size()) return out;
        var f = pad.get(i); boolean omlaag = f.getY() < pad.get(i - 1).getY(); int n = 0;
        for (var q : cellen(f, dir)) {
            boolean moet = n < (omlaag ? 3 : 2); n++;
            var st = c.level.getBlockState(q);
            if (st.isAir() || st.getCollisionShape(c.level, q).isEmpty() && !moet || skip.contains(q) || !moet && (!wil(c, q) || !Resources.Dig.diggable(c, q) || verboden.test(q))) continue;
            out.add(q);
        }
        return out;
    }
    private boolean moet(BlockPos q) { var f = pad.get(at); return q.getX() == f.getX() && q.getZ() == f.getZ() && q.getY() - f.getY() < (f.getY() < pad.get(at - 1).getY() ? 3 : 2); }
    /** Het punt op dit blok dat het minst draaien kost: waar mijn blik nu het dichtst langs komt, een stukje van de rand af. */
    static double[] dichtst(double[] eye, double[] kijk, int[] b) {
        double mx = b[0] + .5 - eye[0], my = b[1] + .5 - eye[1], mz = b[2] + .5 - eye[2];
        double t = Math.max(.1, mx * kijk[0] + my * kijk[1] + mz * kijk[2]); var out = new double[3];
        for (int i = 0; i < 3; i++) out[i] = Math.max(b[i] + .2, Math.min(b[i] + .8, eye[i] + kijk[i] * t));
        // Naar de zijkant van het blok die naar mij toe staat, zodat het punt op de buitenkant ligt.
        for (int i = 0; i < 3; i++) if (eye[i] < b[i]) { out[i] = b[i] + .02; break; } else if (eye[i] > b[i] + 1) { out[i] = b[i] + .98; break; }
        return out;
    }
    private Vec3 mikpunt(Minecraft c, BlockPos q) {
        var e = c.player.getEyePosition(); var v = c.player.getViewVector(1);
        for (int as = 0; as < 3; as++) {
            // Per as de zijkant proberen die naar mij toe staat.
            double[] p = dichtst(new double[] { e.x, e.y, e.z }, new double[] { v.x, v.y, v.z }, new int[] { q.getX(), q.getY(), q.getZ() });
            int[] b = { q.getX(), q.getY(), q.getZ() }; double[] eye = { e.x, e.y, e.z };
            if (as > 0) { int i = as == 1 ? (dir.getAxis() == Direction.Axis.X ? 0 : 2) : 1; if (eye[i] >= b[i] && eye[i] <= b[i] + 1) continue; for (int j = 0; j < 3; j++) p[j] = Math.max(b[j] + .2, Math.min(b[j] + .8, p[j])); p[i] = eye[i] < b[i] ? b[i] + .02 : b[i] + .98; }
            var a = new Vec3(p[0], p[1], p[2]); if (World.seesPoint(c, e, a, q, Skills.REACH)) return a;
        }
        return World.aimUse(c, q, Skills.REACH);
    }
    private static double draai(Minecraft c, Vec3 a) { var e = c.player.getEyePosition(); return Skills.Mine.turnCost(e.x, e.y, e.z, c.player.getYRot(), c.player.getXRot(), a.x, a.y, a.z); }

    /** KLAAR of MISLUKT: hier is geen goede gang (meer). */
    Skills.Status tick(Minecraft c, Hands h) {
        var p = c.player; var l = c.level;
        if (fetch != null) { var s = fetch.tick(c, h); if (s.state() == Skills.State.BEZIG) return s; fetch = null; if (s.state() == Skills.State.MISLUKT) return s; }
        if (plug != null) { var s = plug.tick(c, h); if (s.state() == Skills.State.BEZIG) return s; plug = null; laat(); return Skills.Status.BUSY; }
        if (Skills.free(c) == 0) { los(c, h); return new Skills.Status(Skills.State.OPSLAG_NODIG, "Inventaris vol."); }
        if (p.isOnFire()) { los(c, h); return Skills.Status.fail("vuur in de gang"); }
        // Lava of water dat vrijkwam (een server kan het verborgen houden tot het blok ervoor weg is): dichtmaken en hier weg.
        // Alleen op mijn plek in de gang: ben ik op weg naar een andere gang, dan ga ik er al vandaan.
        if (go == null && !pad.isEmpty() && at <= pad.size() && Math.hypot(pad.get(at - 1).getX() + .5 - p.getX(), pad.get(at - 1).getZ() + .5 - p.getZ()) <= 2.2) {
            BlockPos lek = null; var me = p.blockPosition();
            for (var q : BlockPos.betweenClosed(me.offset(-3, -2, -3), me.offset(3, 4, 3))) { var fs = l.getFluidState(q); if (!fs.isEmpty() && (World.lava(l.getBlockState(q)) || q.distSqr(me) < 9) && (lek == null || World.lava(l.getBlockState(q)) && q.distSqr(me) < lek.distSqr(me))) lek = q.immutable(); }
            if (lek != null) {
                boolean lava = World.lava(l.getBlockState(lek)); los(c, h); Log.d("GALERIJ", (lava ? "lava" : "water") + " bij " + lek.toShortString() + ": dichtmaken en een andere gang");
                if (at < pad.size()) slecht.add(pad.get(at));
                if (!lava) nat(c, lek);
                if (++plugs > 6 || Skills.filler(c) < 0 || !World.has(l, lek)) return Skills.Status.fail((lava ? "lava" : "water") + " in de gang");
                plug = new Skills.Plug(lek); return Skills.Status.BUSY;
            }
        }
        if (pad.isEmpty() || at >= pad.size()) {
            h.hold(c, Hands.Key.AANVAL, false);
            if (!(pad.isEmpty() ? kies(c) : verder(c))) { los(c, h); return Skills.Status.done("geen goede gang meer"); }
        }
        // Op mijn plek in de gang staan: het midden van de laatste lege plak.
        var sta = pad.get(at - 1); double dx = sta.getX() + .5 - p.getX(), dz = sta.getZ() + .5 - p.getZ(), ver = Math.hypot(dx, dz);
        if (go != null) {
            var s = go.tick(c, h);
            // Zolang ik dichterbij kom is het goed, ook als het ver is (na het wegleggen); 12 s niet dichterbij: een andere gang.
            double nogVer = p.position().distanceTo(Vec3.atBottomCenterOf(sta)); if (nogVer < goBest - 1) { goBest = nogVer; goT = 0; }
            if (s.state() == Skills.State.BEZIG && ++goT < 20 * 12) return Skills.Status.BUSY;
            go = null; los(c, h); if (Skills.Fly.flying(c)) Skills.Fly.stop(c, h);
            if (s.state() != Skills.State.KLAAR) { slecht.add(pad.get(0)); laat(); if (++goFails >= 3) return Skills.Status.fail("ik kom niet bij mijn gang"); }
            return Skills.Status.BUSY;
        }
        if (ver > 2.2 || p.getY() < sta.getY() - .6 || p.getY() > sta.getY() + 1.7 && p.onGround()) { los(c, h); goT = 0; goBest = 1e9; go = Skills.travel(c, sta, "de gang"); return Skills.Status.BUSY; }
        if (Skills.Fly.flying(c)) { los(c, h); go = new Skills.Land(); goT = 0; goBest = 0; return Skills.Status.BUSY; }

        var nog = open(c, at);
        // Plak leeg: door naar de volgende, zonder te stoppen met slaan. Eerst kijken of die nog veilig is.
        if (nog.isEmpty()) {
            var f = pad.get(at);
            if (!kan(c, f, false)) { Log.d("GALERIJ", "bij " + f.toShortString() + " gaat het niet verder"); los(c, h); var goed = pad.subList(0, at); pad = new ArrayList<>(goed); if (at < 3) laat(); return Skills.Status.BUSY; }
            at++; doel = null;
            if (at < pad.size()) { if (!kan(c, pad.get(at), pad.get(at).getY() < f.getY())) pad = new ArrayList<>(pad.subList(0, at)); nog = open(c, at); }
        }
        sta = pad.get(at - 1);
        loop(c, h, sta);
        if (nog.isEmpty()) { h.hold(c, Hands.Key.AANVAL, false); return Skills.Status.BUSY; }

        // Het blok dat het minst draaien kost. Eenmaal gekozen blijf ik erbij tot het weg is.
        if (doel == null || !nog.contains(doel) || mik == null || !World.seesPoint(c, p.getEyePosition(), mik, doel, Skills.REACH)) {
            boolean weg = doel != null && l.getBlockState(doel).isAir(); if (weg) gebroken++;
            BlockPos b = null; Vec3 ba = null; double bw = 1e9;
            if (doel != null && nog.contains(doel)) { ba = mikpunt(c, doel); if (ba != null) b = doel; }
            if (b == null) for (var q : nog) { var a = mikpunt(c, q); if (a == null) continue; double w = draai(c, a); if (w < bw) { bw = w; b = q; ba = a; } }
            if (b == null) {
                h.hold(c, Hands.Key.AANVAL, false);
                if (++wachtT > 30) { wachtT = 0; boolean m = nog.stream().anyMatch(this::moet); skip.addAll(nog); if (m) { Log.d("GALERIJ", "ik zie het blok voor me niet: andere gang"); laat(); } }
                return Skills.Status.BUSY;
            }
            if (!b.equals(doel)) { slaT = 0; mikT = 0; }
            doel = b; mik = ba; wachtT = 0;
        }
        var st = l.getBlockState(doel); int tool = Skills.bestTool(c, st);
        if (tool < 0 && st.requiresCorrectToolForDrops()) { los(c, h); return Skills.Status.fail("geen gereedschap voor " + World.id(st)); }
        if (tool >= 9) { los(c, h); fetch = new Skills.ToHotbar(tool); return Skills.Status.BUSY; }
        if (tool >= 0 && p.getInventory().getSelectedSlot() != tool) { h.hotbar(c, tool); return Skills.Status.BUSY; }
        boolean raak = c.hitResult instanceof BlockHitResult hb && hb.getType() == HitResult.Type.BLOCK && nog.contains(hb.getBlockPos());
        // Onderweg al een ander blok van deze plak in het vizier: dat dan eerst, tenzij ik nog in de pauze zit.
        int pauze = c.gameMode instanceof nl.timon.aispeler.mixin.BreekAccess b ? b.aispeler$pauze() : 0;
        boolean opDoel = raak && ((BlockHitResult) c.hitResult).getBlockPos().equals(doel);
        if (raak && !opDoel && pauze <= 1) { doel = ((BlockHitResult) c.hitResult).getBlockPos().immutable(); mik = c.hitResult.getLocation(); opDoel = true; slaT = 0; mikT = 0; }
        if (!opDoel) {
            Skills.lookAt(c, doel, mik, .2);
            if (++mikT > 30) { mikT = 0; if (moet(doel)) { laat(); los(c, h); } else skip.add(doel); doel = null; return Skills.Status.BUSY; }
        } else {
            mikT = 0;
            if (++slaT > 40 + 3 / Math.max(.002f, st.getDestroyProgress(p, l, doel)) || slaT == 1 && geslagen.merge(doel, 1, Integer::sum) > 5) {
                Log.d("GALERIJ", "blok bij " + doel.toShortString() + " gaat niet weg"); slaT = 0; if (moet(doel)) { laat(); los(c, h); } else skip.add(doel); doel = null; return Skills.Status.BUSY;
            }
        }
        // De pauze na een blok loopt alleen af met de toets ingedrukt: vasthouden terwijl ik al naar het volgende draai.
        h.hold(c, Hands.Key.AANVAL, raak || pauze > 1 && c.options.keyAttack.isDown());
        return Skills.Status.BUSY;
    }
    /** Naar het midden van deze plak schuiven zonder van het blok weg te kijken: vooruit, opzij of achteruit, wat het beste past. */
    private void loop(Minecraft c, Hands h, BlockPos sta) {
        var p = c.player; double dx = sta.getX() + .5 - p.getX(), dz = sta.getZ() + .5 - p.getZ(), ver = Math.hypot(dx, dz);
        boolean[] k = ver < .2 ? new boolean[4] : toetsen(dx, dz, p.getYRot());
        h.hold(c, Hands.Key.VOORUIT, k[0]); h.hold(c, Hands.Key.ACHTERUIT, k[1]); h.hold(c, Hands.Key.LINKS, k[2]); h.hold(c, Hands.Key.RECHTS, k[3]);
        h.hold(c, Hands.Key.SPRINT, false); h.hold(c, Hands.Key.SPRING, false);
    }
    /** Welke van vooruit, achteruit, links, rechts mij die kant op brengen bij deze kijkrichting. */
    static boolean[] toetsen(double dx, double dz, double yaw) {
        double hoek = Skills.wrap(Math.toDegrees(Math.atan2(-dx, dz)) - yaw), a = Math.abs(hoek);
        return new boolean[] { a < 67.5, a > 112.5, hoek < -22.5 && hoek > -157.5, hoek > 22.5 && hoek < 157.5 };
    }
}
