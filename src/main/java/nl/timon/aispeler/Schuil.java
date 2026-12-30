package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.*;

/** Schuilen voor phantoms: omlaag en onder een dak, en daar blijven eten tot ik weer heel ben (30-12: 3 minuten omhoog en opzij gevlucht, waar
 * phantoms juist zijn, eten bleef op 11, dood in volle netherite). Is er geen dak in de buurt, dan een gat van drie diep met een blok erop. */
final class Schuil implements Skills.Task {
    static final int KIJK = 48;
    private Skills.Task sub; private Skills.Eat eat; private int t, subT, tries, rust; private BlockPos spot, deksel; private boolean kuil, open; private final Set<BlockPos> slecht = new HashSet<>();
    private boolean binnen;

    static List<Phantom> phantoms(Minecraft c, double r) {
        return c.level.getEntitiesOfClass(Phantom.class, c.player.getBoundingBox().inflate(r), e -> e.isAlive() && !e.hasCustomName());
    }
    /** Moet ik schuilen? Eerder dan bij andere mobs: in de lucht kan ik ze niet kwijtraken. */
    static boolean moet(float hp, int phantoms) { return phantoms > 0 && hp <= 14; }
    static boolean moet(Minecraft c) { return c.player.getHealth() <= 14 && moet(c.player.getHealth(), phantoms(c, KIJK).size()); }
    /** Klaar: weer bijna heel. Kan ik niet genezen (geen eten), dan pas als de phantoms een halve minuut weg zijn. */
    static boolean klaar(float hp, boolean kanGenezen, int rustTikken) { return hp >= 19 || !kanGenezen && rustTikken > 20 * 30; }

    public String titel() { return "Schuilen voor phantoms"; }
    public String doing() { return binnen ? "wacht op levens onder een dak" : sub == null ? "schuilplek zoeken" : sub.doing(); }
    public void reset() { if (sub != null) sub.reset(); eat = null; }
    @Override public boolean unstick(String why) { if (spot != null) slecht.add(spot); sub = null; spot = null; return true; }

    /** Een dak binnen 5 blokken boven mij en boven bijna alle vakjes om mij heen. */
    static boolean dak(Minecraft c, BlockPos q) {
        int over = 0;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            boolean dicht = false;
            for (int dy = 0; dy <= 5 && !dicht; dy++) { var b = q.offset(dx, dy, dz); dicht = (dy >= 2 || dx != 0 || dz != 0) && !c.level.getBlockState(b).getCollisionShape(c.level, b).isEmpty(); }
            if (dicht) over++; else if (dx == 0 && dz == 0) return false;
        }
        return over >= 8;
    }
    /** De dichtstbijzijnde plek onder een dak, boom of overhang, niet diep onder de grond. */
    private BlockPos zoek(Minecraft c) {
        var me = c.player.blockPosition(); var w = new World(c.level); BlockPos best = null; double bd = 1e18;
        for (int dx = -32; dx <= 32; dx++) for (int dz = -32; dz <= 32; dz++) {
            int x = me.getX() + dx, z = me.getZ() + dz; double flat = dx * dx + dz * dz;
            if (flat >= bd || !World.has(c.level, new BlockPos(x, me.getY(), z))) continue;
            int top = c.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            for (int y = top - 3; y >= top - 14; y--) {
                var q = new BlockPos(x, y, z); double d = flat + (y - me.getY()) * (y - me.getY()) * .25;
                if (d >= bd || slecht.contains(q) || !Pathfinder.walkable(w, x, y, z) || !c.level.getFluidState(q).isEmpty() || World.hot(c.level, q) || !dak(c, q)) continue;
                bd = d; best = q;
            }
        }
        return best;
    }
    /** Een plek op de grond, liefst waar ik een gat mag graven. */
    private BlockPos grond(Minecraft c) {
        var me = c.player.blockPosition(); var w = new World(c.level); BlockPos best = null; double bd = 1e18;
        for (int dx = -24; dx <= 24; dx++) for (int dz = -24; dz <= 24; dz++) {
            int x = me.getX() + dx, z = me.getZ() + dz; int y = c.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z); var q = new BlockPos(x, y, z);
            if (!World.has(c.level, q) || slecht.contains(q) || !Pathfinder.walkable(w, x, y, z) || !c.level.getFluidState(q).isEmpty() || World.hot(c.level, q)) continue;
            double d = dx * dx + dz * dz + (graafbaar(c, q) ? 0 : 5000); if (d < bd) { bd = d; best = q; }
        }
        return best;
    }
    /** Drie blokken aarde of steen onder mij, dicht rondom, en niets van een basis in de buurt. */
    private static boolean graafbaar(Minecraft c, BlockPos q) {
        if (Resources.nearBases(q, 32)) return false;
        boolean houweel = houweel(c);
        for (int k = 1; k <= 4; k++) for (var d : new BlockPos[] { q.below(k), q.below(k).north(), q.below(k).south(), q.below(k).east(), q.below(k).west() }) {
            String id = World.id(c.level.getBlockState(d));
            if (!houweel && !id.matches(ZACHT)) return false;
            if (!id.matches("minecraft:(dirt|grass_block|coarse_dirt|podzol|rooted_dirt|mycelium|stone|deepslate|andesite|diorite|granite|tuff|sandstone|red_sandstone|terracotta|snow_block|calcite|.*_ore)")) return false;
        }
        return true;
    }
    private boolean trap;
    /** De kant waar een trapje kan: vaste grond onder elke tree, en nergens water of lava ernaast. */
    private static Direction trapkant(Minecraft c, BlockPos top) {
        for (var d : Direction.Plane.HORIZONTAL) {
            var a = top.relative(d); var b = a.relative(d); boolean ok = true;
            for (var q : new BlockPos[] { a.below(2), b.below() }) ok &= !c.level.getBlockState(q).getCollisionShape(c.level, q).isEmpty();
            for (var q : new BlockPos[] { a.above(), b.above(), b.above(2) }) ok &= c.level.getBlockState(q).getCollisionShape(c.level, q).isEmpty();
            for (var q : new BlockPos[] { a, a.below(), b }) for (var n : Direction.values()) ok &= c.level.getFluidState(q).isEmpty() && c.level.getFluidState(q.relative(n)).isEmpty();
            if (ok) return d;
        }
        return null;
    }
    private static boolean houweel(Minecraft c) { return Skills.count(c, st -> Workbench.id(st).endsWith("_pickaxe")) > 0; }
    static final String ZACHT = "minecraft:(dirt|grass_block|coarse_dirt|podzol|rooted_dirt|mycelium)";
    /** Het deksel moet ik er zelf weer af krijgen: zonder pickaxe alleen iets zachts (clienttest: opgesloten onder cobblestone). */
    static boolean deksel(String id, boolean houweel) { return Skills.FILLERS.contains(id) && (houweel || id.matches(ZACHT)); }
    private Skills.Status einde(Minecraft c, Hands h, String wat) {
        h.hold(c, Hands.Key.GEBRUIK, false); Skills.Walk.stop(c, h);
        Log.d("VEILIG", "klaar met schuilen na " + t / 20 + " s: " + (int) c.player.getHealth() + " levens, " + wat); return Skills.Status.done("");
    }
    private boolean eten(Minecraft c, Hands h) {
        if (c.player.getFoodData().getFoodLevel() >= 20 && eat == null || Skills.count(c, Skills::food) == 0) { eat = null; return false; }
        if (eat == null) eat = new Skills.Eat();
        if (eat.tick(c, h).state() != Skills.State.BEZIG) eat = null;
        return true;
    }
    public Skills.Status tick(Minecraft c, Hands h) {
        var p = c.player; t++;
        if (t == 1) { h.releaseAll(c); Log.d("VEILIG", phantoms(c, KIJK).size() + " phantoms, " + (int) p.getHealth() + " levens: omlaag en onder een dak"); }
        rust = phantoms(c, KIJK).isEmpty() ? rust + 1 : 0;
        boolean kan = Skills.count(c, Skills::food) > 0 || p.getFoodData().getFoodLevel() >= 18;
        if (open) { // het deksel weer weg
            if (sub != null && ++subT < 200) {
                var s = sub.tick(c, h); if (s.state() == Skills.State.BEZIG) return Skills.Status.BUSY;
                Log.d("VEILIG", "gat open maken: " + s + ", deksel nu " + World.id(c.level.getBlockState(deksel)));
            }
            // Kan ik niet vliegen, dan een trapje naar boven hakken: drie blokken opzij is genoeg om eruit te springen.
            Direction d; if (!trap && kuil && !Skills.Fly.canFly(c) && (d = trapkant(c, deksel)) != null) {
                trap = true; subT = 0; var a = deksel.relative(d); var b = a.relative(d);
                sub = new Skills.Seq(List.of(Skills.area(a.below(), a, st -> !st.isAir(), "Trapje uit het gat"), Skills.area(b, b, st -> !st.isAir(), "Trapje uit het gat"))); return Skills.Status.BUSY;
            }
            return einde(c, h, "weer uit het gat");
        }
        if ((binnen || spot == null) && klaar(p.getHealth(), kan, rust) || t > 20 * 60 * 5) {
            h.hold(c, Hands.Key.GEBRUIK, false); eat = null;
            if (deksel == null || c.level.getBlockState(deksel).isAir()) return einde(c, h, rust > 0 ? "phantoms weg" : "ik ga verder");
            open = true; subT = 0; sub = Skills.area(deksel, deksel, st -> !st.isAir(), "Deksel weg"); return Skills.Status.BUSY;
        }
        if (binnen) {
            if (eten(c, h)) return Skills.Status.BUSY;
            // Niet meer onder een dak (weggeduwd): opnieuw.
            if (t % 20 == 0 && deksel == null && !kuil && spot != null && !dak(c, p.blockPosition()) && tries < 4) { binnen = false; spot = null; }
            return Skills.Status.BUSY;
        }
        if (sub != null) {
            var s = sub.tick(c, h);
            if (s.state() == Skills.State.BEZIG && ++subT < 20 * 20) return Skills.Status.BUSY;
            Skills.Walk.stop(c, h); Skills.Fly.stop(c, h); sub = null;
            if (kuil) { binnen = true; Log.d("VEILIG", deksel != null && !c.level.getBlockState(deksel).isAir() ? "in een gat met een deksel erop" : "in een gat, zonder deksel"); return Skills.Status.BUSY; }
            if (spot != null && spot.distSqr(p.blockPosition()) <= 9 && dak(c, p.blockPosition())) { binnen = true; Log.d("VEILIG", "onder een dak bij " + p.blockPosition().toShortString()); return Skills.Status.BUSY; }
            if (spot != null) slecht.add(spot);
            spot = null; return Skills.Status.BUSY;
        }
        if (dak(c, p.blockPosition()) && p.onGround()) { spot = p.blockPosition(); binnen = true; return Skills.Status.BUSY; }
        if (tries++ < 3 && (spot = zoek(c)) != null) { sub = new Skills.Go(spot, "een schuilplek"); subT = 0; Log.d("VEILIG", "schuilplek bij " + spot.toShortString()); return Skills.Status.BUSY; }
        // Geen dak: naar de grond, en een gat als het daar mag.
        spot = null; var g = grond(c);
        if (g == null) { binnen = true; return Skills.Status.BUSY; } // niets te vinden (zee): blijven eten
        if (g.distSqr(p.blockPosition()) > 2 && tries < 8) { spot = g; sub = new Skills.Go(g, "de grond"); subT = 0; tries++; return Skills.Status.BUSY; }
        var me = p.blockPosition();
        if (p.onGround() && graafbaar(c, me)) {
            kuil = true; subT = 0; deksel = me.below();
            sub = new Skills.Seq(List.of(Skills.area(me.below(3), me.below(), st -> !st.isAir(), "Gat om te schuilen"),
                new Skills.Later("Deksel", () -> new Skills.PlaceAt(deksel, st -> deksel(Workbench.id(st), houweel(Minecraft.getInstance())), "deksel"))));
            Log.d("VEILIG", "geen dak in de buurt: gat bij " + me.toShortString()); return Skills.Status.BUSY;
        }
        binnen = true; return Skills.Status.BUSY;
    }
}
