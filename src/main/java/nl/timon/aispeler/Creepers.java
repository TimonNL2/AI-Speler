package nl.timon.aispeler;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.levelgen.Heightmap;

/** Creepers weghouden bij alles wat gebouwd is (25-12: de helft van timons smelter opgeblazen terwijl hij er 's nachts stil naast hing).
 * Een creeper gaat sissen binnen 3 blokken van mij, volgt mij tot 16 blokken en verdwijnt vanzelf als er niemand binnen 32 blokken is.
 * Daarom: omhoog, hem meelokken naar open grond ver van alles, daar vechten, en lukt dat niet dan hoog wegblijven tot hij weg is. */
final class Creepers {
    private Creepers() { }
    static final int SEE = 12, FREE = 10;
    private static int seen; private static BlockPos builtFor; private static long builtT; private static boolean built;

    static Creeper near(Minecraft c, double r) {
        var p = c.player; Creeper best = null; double bd = r;
        for (var e : c.level.getEntitiesOfClass(Creeper.class, p.getBoundingBox().inflate(r), e -> e.isAlive() && !e.hasCustomName())) {
            double d = e.distanceTo(p); if (d <= bd && (d < 7 || p.hasLineOfSight(e))) { bd = d; best = e; }
        }
        return best;
    }
    /** Iets gebouwds, een kist, label of de base zo dichtbij dat een ontploffing het kan raken. */
    static boolean build(Minecraft c, BlockPos at, int r) {
        if (Resources.nearBases(at, r + 6)) return true;
        for (var q : BlockPos.betweenClosed(at.offset(-r, -6, -r), at.offset(r, 6, r))) if (Resources.Dig.builtAt(c.level, q)) return true;
        return false;
    }
    /** Ga ik nu weg? Vlak langs vliegen is geen gevaar (sissen duurt anderhalve seconde), stil hangen of staan wel. */
    static boolean go(double dist, double speed, int checks) { return dist <= SEE && (dist < 5 || speed < .15 && checks >= 2 || checks >= 8); }

    /** Elke paar tikken gevraagd: de creeper waarvoor ik weg moet, of null. */
    static Creeper danger(Minecraft c) {
        var p = c.player; var cr = near(c, SEE);
        if (cr == null) { seen = 0; return null; }
        seen++;
        if (!go(cr.distanceTo(p), p.getDeltaMovement().horizontalDistance(), seen)) return null;
        // Bij mij of bij de creeper: hij ontploft waar hij dan staat, ergens daartussen. Hooguit eens per seconde uitrekenen.
        var me = p.blockPosition(); long now = System.currentTimeMillis();
        if (builtFor == null || now - builtT > 1000 || builtFor.distSqr(me) > 3 * 3) { builtFor = me; builtT = now; built = build(c, me, 8) || build(c, cr.blockPosition(), 8); }
        return built ? cr : null;
    }
    /** Hoe goed is een plek om heen te lokken: liefst aan de kant waar de creeper al is (dan komt hij niet langs het gebouwde), rond 28 ver. */
    static double score(double dx, double dz, double cx, double cz) {
        double d = Math.hypot(dx, dz), k = Math.hypot(cx, cz);
        return (k < .5 ? 0 : 12 * (dx * cx + dz * cz) / (d * k)) - Math.abs(d - 28);
    }
    /** Open grond zonder iets gebouwds, water of lava in de buurt; null = nergens. */
    static BlockPos lure(Minecraft c, Creeper cr) {
        var me = c.player.blockPosition(); var l = c.level; var spots = new ArrayList<double[]>();
        for (int d : new int[] { 22, 28, 36, 46 }) for (int a = 0; a < 16; a++) {
            int dx = (int) Math.round(d * Math.cos(a * Math.PI / 8)), dz = (int) Math.round(d * Math.sin(a * Math.PI / 8));
            spots.add(new double[] { score(dx, dz, cr.getX() - c.player.getX(), cr.getZ() - c.player.getZ()), me.getX() + dx, me.getZ() + dz });
        }
        spots.sort(Comparator.comparingDouble(s -> -s[0]));
        for (var s : spots) {
            int x = (int) s[1], z = (int) s[2]; if (!World.has(l, new BlockPos(x, 64, z))) continue;
            var g = new BlockPos(x, l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
            if (Math.abs(g.getY() - cr.getBlockY()) > 12 || !l.getBlockState(g.below()).isCollisionShapeFullBlock(l, g.below()) || World.log(l.getBlockState(g.below()))) continue;
            if (!l.getFluidState(g.below()).isEmpty() || Resources.Dig.hotNear(l, g, 5) || build(c, g, FREE)) continue;
            return g;
        }
        return null;
    }

    static final class Away implements Skills.Task {
        /** Zo lang doe ik daarna niets met creepers, om niet tussen twee taken heen en weer te gaan. */
        static volatile long ended;
        private final int id; private BlockPos ground; private Skills.Task sub; private int phase, wait; private long since; private boolean moved;
        Away(Creeper cr) { id = cr.getId(); }
        public String titel() { return "Creeper weghouden bij wat er gebouwd is"; }
        public String doing() { return switch (phase) { case 0, 1 -> "omhoog en weg, wacht nog met de opdracht"; case 2, 3, 4 -> "creeper meelokken, wacht nog met de opdracht"; case 5, 6 -> "creeper aanpakken, wacht nog met de opdracht"; default -> "wacht tot de creeper weg is"; }; }
        public void reset() { if (sub != null) sub.reset(); }
        /** Ver van alles aan het vechten: dan mag "vluchten voor een sissende creeper" er gewoon tussen. */
        boolean fighting() { return phase == 6; }
        private Creeper target(Minecraft c) { return c.level.getEntity(id) instanceof Creeper cr && cr.isAlive() ? cr : null; }
        private Skills.Status end(Minecraft c, Hands h, String how) {
            h.hold(c, Hands.Key.AANVAL, false); Skills.Walk.stop(c, h); Skills.Fly.stop(c, h); ended = System.currentTimeMillis();
            Log.d("VEILIG", "creeper: " + how); return Skills.Status.done("");
        }
        private void next(int p) { phase = p; sub = null; wait = 0; }
        public Skills.Status tick(Minecraft c, Hands h) {
            var p = c.player; var cr = target(c); long now = System.currentTimeMillis();
            if (since == 0) { since = now; h.releaseAll(c); }
            if (cr == null) return end(c, h, "die is weg, ik ga verder");
            if (now - since > 4 * 60_000) return end(c, h, "na 4 minuten is hij er nog, ik ga verder");
            if (sub != null) {
                var s = sub.tick(c, h);
                boolean late = ++wait > 20 * (phase == 6 ? 45 : 20);
                if (s.state() == Skills.State.BEZIG && !late) return Skills.Status.BUSY;
                Skills.Walk.stop(c, h); Skills.Fly.stop(c, h); sub = null; wait = 0;
                // Nergens heen kunnen (dicht dak): dan maar meteen erop slaan, voor hij gaat sissen.
                if (phase <= 2 && !moved && (late || s.state() == Skills.State.MISLUKT) && cr.distanceTo(p) < 8) { Log.d("VEILIG", "creeper: ik kan niet weg, ik val aan"); next(6); sub = new Skills.Defend(); }
                return Skills.Status.BUSY;
            }
            switch (phase) {
                case 0 -> { // boven zijn bereik: vanaf 3 blokken afstand sist hij niet
                    phase = 1;
                    if (Skills.openUp(c)) { sub = Skills.Fly.to(c, p.getBlockX(), Math.max(p.getBlockY(), cr.getBlockY()) + 8, p.getBlockZ(), "Omhoog voor een creeper"); }
                }
                case 1 -> {
                    if (cr.distanceTo(p) > 6) moved = true;
                    ground = lure(c, cr); phase = 2;
                    if (ground == null) { Log.d("VEILIG", "creeper: geen open plek zonder iets gebouwds, ik blijf er hoog boven"); ground = p.blockPosition(); next(7); break; }
                    Log.d("VEILIG", "creeper: ik lok hem naar " + ground.toShortString());
                    // Eerst halverwege, zodat hij mij blijft zien (tot 16 blokken).
                    int x = (p.getBlockX() + ground.getX()) / 2, z = (p.getBlockZ() + ground.getZ()) / 2;
                    int y = Math.max(c.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), ground.getY()) + 9;
                    sub = new Skills.Go(new BlockPos(x, y, z), "creeper meelokken");
                }
                case 2 -> { moved = true; if (Math.hypot(cr.getX() - p.getX(), cr.getZ() - p.getZ()) < 8 || ++wait > 20 * 6) { next(3); sub = new Skills.Go(ground.above(9), "creeper meelokken"); } }
                case 3 -> { if (Math.hypot(cr.getX() - p.getX(), cr.getZ() - p.getZ()) < 12 || ++wait > 20 * 8) next(4); }
                case 4 -> {
                    boolean near = Math.hypot(cr.getX() - p.getX(), cr.getZ() - p.getZ()) < 14 && !build(c, cr.blockPosition(), 8);
                    if (!near || p.getHealth() < 16 || Skills.weapon(c) < 0) { next(7); break; }
                    // Niet boven op hem landen: een stuk ervandaan, dan komt hij naar mij toe.
                    double dx = ground.getX() + .5 - cr.getX(), dz = ground.getZ() + .5 - cr.getZ(), d = Math.max(.1, Math.hypot(dx, dz));
                    int x = (int) Math.floor(cr.getX() + dx / d * 9), z = (int) Math.floor(cr.getZ() + dz / d * 9);
                    var to = new BlockPos(x, c.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
                    if (!c.level.getFluidState(to.below()).isEmpty() || Resources.Dig.hotNear(c.level, to, 4) || build(c, to, 8)) { next(7); break; }
                    next(5); sub = new Skills.Seq(List.of(new Skills.Go(to, "naast de creeper"), new Skills.Optional(new Skills.Land(), "Landen")));
                }
                case 5 -> { Log.d("VEILIG", "creeper: hier is niets gebouwd, ik val aan"); next(6); sub = new Skills.Defend(); }
                case 6 -> next(7); // niet gelukt
                case 7 -> { phase = 8; if (ground == null) ground = p.blockPosition(); Log.d("VEILIG", "creeper: ik blijf hoog tot hij weg is"); sub = new Skills.Go(ground.above(40), "wegblijven van de creeper"); }
                default -> { if (++wait > 20 * 75) return end(c, h, "hij is er nog, ik kijk opnieuw"); }
            }
            return Skills.Status.BUSY;
        }
    }
}
