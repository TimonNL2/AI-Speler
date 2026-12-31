package nl.timon.aispeler;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.*;

/** Wat de AI van de wereld ziet. Alleen geladen blokken tellen als waarheid. */
final class World implements Pathfinder.Grid {
    final ClientLevel level;
    private final BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
    World(ClientLevel level) { this.level = level; }

    @Override public double extra(int x, int y, int z) { return Muur.extra(level.dimension().identifier().toString(), x, y, z); }
    private BlockState at(int x, int y, int z) { return level.getBlockState(mp.set(x, y, z)); }
    @Override public boolean loaded(int x, int y, int z) { return y >= level.getMinY() && y < level.getMaxY() && World.has(level, mp.set(x, y, z)); }
    @Override public boolean passable(int x, int y, int z) {
        var s = at(x, y, z);
        return (s.getCollisionShape(level, mp).isEmpty() || door(s)) && !s.getFluidState().is(Fluids.LAVA) && !s.getFluidState().is(Fluids.FLOWING_LAVA);
    }
    /** Een deur of hek die je met de hand opendoet (geen ijzeren deur): daar kun je doorheen, je doet hem open zoals jij. */
    static boolean door(BlockState s) {
        return (s.is(BlockTags.DOORS) || s.is(BlockTags.FENCE_GATES)) && !s.is(Blocks.IRON_DOOR)
            && s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN);
    }
    /** Blokken die iets doen bij rechtsklikken (menu, deur, knop, hendel, composter): daar zet je niets op neer. */
    static boolean golem(net.minecraft.world.entity.Entity e) { return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().equals("minecraft:iron_golem"); }
    static boolean usable(BlockState s) {
        var b = s.getBlock();
        return door(s) || s.hasBlockEntity() || b instanceof net.minecraft.world.level.block.CraftingTableBlock
            || b instanceof net.minecraft.world.level.block.ButtonBlock || b instanceof net.minecraft.world.level.block.LeverBlock
            || b instanceof net.minecraft.world.level.block.ComposterBlock || b instanceof net.minecraft.world.level.block.DiodeBlock
            || b instanceof net.minecraft.world.level.block.NoteBlock || b instanceof net.minecraft.world.level.block.BedBlock
            || b instanceof net.minecraft.world.level.block.StonecutterBlock || b instanceof net.minecraft.world.level.block.GrindstoneBlock
            || b instanceof net.minecraft.world.level.block.AnvilBlock || b instanceof net.minecraft.world.level.block.LoomBlock
            || b instanceof net.minecraft.world.level.block.CartographyTableBlock || b instanceof net.minecraft.world.level.block.SmithingTableBlock;
    }
    static boolean closedDoor(BlockState s) { return door(s) && !s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN); }
    /** Anderhalf blok hoog (fence, wall, dichte fence gate): daar spring ik niet op, dus het telt als muur (gezien 25-12: 3 keer 6 s
     * tegen een acacia fence gesprongen). */
    static boolean tall(double top) { return top > 1.01; }
    @Override public boolean solid(int x, int y, int z) {
        var s = at(x, y, z);
        if (tall(s.getCollisionShape(level, mp).isEmpty() ? 0 : s.getCollisionShape(level, mp).max(Direction.Axis.Y))) return false;
        return s.isFaceSturdy(level, mp, Direction.UP) || !s.getCollisionShape(level, mp).isEmpty() && s.getCollisionShape(level, mp).max(Direction.Axis.Y) >= .5;
    }
    @Override public boolean danger(int x, int y, int z) {
        if (danger(at(x, y, z))) return true;
        // In de nether: ook niet vlak naast lava of vuur lopen (gezien: van een helling in de lava gestapt).
        if (level.dimension().equals(net.minecraft.world.level.Level.NETHER))
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = -1; dy <= 0; dy++) {
                if (dx == 0 && dz == 0 && dy == 0) continue;
                var s = at(x + dx, y + dy, z + dz);
                if (lava(s) || s.is(Blocks.FIRE) || s.is(Blocks.SOUL_FIRE)) return true;
            }
        return false;
    }
    @Override public boolean water(int x, int y, int z) { var f = at(x, y, z).getFluidState(); return f.is(Fluids.WATER) || f.is(Fluids.FLOWING_WATER); }

    static boolean danger(BlockState s) {
        var f = s.getFluidState();
        return f.is(Fluids.LAVA) || f.is(Fluids.FLOWING_LAVA) || s.is(Blocks.FIRE) || s.is(Blocks.SOUL_FIRE) || s.is(Blocks.MAGMA_BLOCK)
            || s.is(Blocks.CACTUS) || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.POWDER_SNOW) || s.is(Blocks.CAMPFIRE)
            || s.is(Blocks.SOUL_CAMPFIRE) || s.is(Blocks.WITHER_ROSE) || s.is(Blocks.POINTED_DRIPSTONE);
    }
    static boolean lava(BlockState s) { var f = s.getFluidState(); return f.is(Fluids.LAVA) || f.is(Fluids.FLOWING_LAVA); }
    static boolean log(BlockState s) { return s.is(BlockTags.LOGS); }
    /** Is dit stuk wereld echt geladen? Niet hasChunkAt gebruiken: dat is in de client altijd waar, en een niet geladen stuk leest als
     * lucht (24-12: daardoor vergat hij van 1000 blocks ver de labels van zijn 16 kisten). */
    static boolean has(net.minecraft.world.level.Level lvl, BlockPos p) { return has(lvl, p.getX() >> 4, p.getZ() >> 4); }
    static boolean has(net.minecraft.world.level.Level lvl, int cx, int cz) { return lvl != null && lvl.getChunkSource().hasChunk(cx, cz); }
    /** Lava, vuur of magma binnen 2 blokken opzij en tot 3 erboven: daar ga ik niet hangen om een kist te openen.
     * Niet geladen telt als niet heet (ik kijk opnieuw als ik er ben). */
    static boolean hot(net.minecraft.world.level.Level lvl, net.minecraft.core.BlockPos p) {
        if (lvl == null || !World.has(lvl, p)) return false;
        for (var q : net.minecraft.core.BlockPos.betweenClosed(p.offset(-3, -2, -3), p.offset(3, 4, 3))) {
            if (!lvl.getFluidState(q).is(net.minecraft.tags.FluidTags.LAVA)) {
                String id = id(lvl.getBlockState(q));
                if (!(id.endsWith(":fire") || id.endsWith("soul_fire") || id.endsWith("magma_block"))) continue;
            }
            return true;
        }
        return false;
    }
    static String id(BlockState s) { return BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(); }

    /** Kan de speler dit blok nu raken: binnen bereik en zonder iets ertussen? */
    static boolean reachable(Minecraft c, BlockPos pos, double reach) { return aim(c, pos, reach) != null; }
    /** Een punt op het blok dat je vanaf je oog binnen bereik echt raakt, of null. Eerst het dichtstbijzijnde punt,
     * dan het midden van elke zijkant die naar je toe staat (vaak zit een buurblok voor het dichtstbijzijnde punt). */
    static Vec3 aim(Minecraft c, BlockPos pos, double reach) { return aimFrom(c, c.player.getEyePosition(), pos, reach); }
    /** Zelfde, maar vanaf een ander oogpunt (bijvoorbeeld een plek waar hij nog heen moet). */
    static Vec3 aimFrom(Minecraft c, Vec3 eye, BlockPos pos, double reach) {
        var p = c.player;
        for (Vec3 v : candidates(c, eye, pos)) {
            if (eye.distanceTo(v) > reach) continue;
            if (sees(c, eye, v, pos, p)) return v;
        }
        return null;
    }
    /** Mikpunt om op te klikken (kist, werkbank, deur): zo dicht mogelijk bij het midden van het blok, niet op de rand.
     * Een paar graden mis bij het draaien valt dan nog op het blok (en niet op de kist ernaast). */
    static Vec3 aimUse(Minecraft c, BlockPos pos, double reach) {
        var eye = c.player.getEyePosition();
        var cand = new ArrayList<>(candidates(c, eye, pos));
        var center = Vec3.atCenterOf(pos);
        cand.sort(java.util.Comparator.comparingDouble(center::distanceTo));
        // Liefst een punt waar een klein beetje mis nog steeds op dit blok valt (een kist achter de rand van een andere kist:
        // het midden is net te zien, maar een paar tiende graad mis en je opent de kist ernaast).
        Vec3 first = null;
        for (Vec3 v : cand) {
            if (eye.distanceTo(v) > reach || !sees(c, eye, v, pos, c.player)) continue;
            if (first == null) first = v;
            boolean robust = true;
            double far = eye.distanceTo(v) + 1;
            for (double[] d : new double[][]{{.1, 0, 0}, {-.1, 0, 0}, {0, .1, 0}, {0, -.1, 0}, {0, 0, .1}, {0, 0, -.1}})
                if (!sees(c, eye, eye.add(v.add(d[0], d[1], d[2]).subtract(eye).normalize().scale(far)), pos, c.player)) { robust = false; break; }
            if (robust) return v;
        }
        return first;
    }
    /** Zacht spul zonder botsing (gras, bloemen, varens): je vizier blijft erop hangen, één klik slaat het weg. */
    static boolean soft(Minecraft c, BlockPos q) {
        var st = c.level.getBlockState(q);
        return !st.isAir() && st.canBeReplaced() && st.getCollisionShape(c.level, q).isEmpty() && st.getFluidState().isEmpty();
    }
    /** Staat het vizier nu op zacht spul dat niet het doel is? Dan eerst wegslaan. */
    static boolean softInWay(Minecraft c, BlockPos target) {
        return c.hitResult instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK && !b.getBlockPos().equals(target) && soft(c, b.getBlockPos());
    }
    /** Gras, bloemen of struiken die tussen jou en het doel staan (die sla je eerst weg, zoals een speler doet). */
    static BlockPos lastSoft;
    /** Raakt de blik vanaf het oog dit blok? Zacht spul ertussen (gras, bloemen) telt niet als muur: dat slaat hij weg. */
    static boolean seesPoint(Minecraft c, Vec3 eye, Vec3 v, BlockPos pos, double reach) { return eye.distanceTo(v) <= reach && sees(c, eye, v, pos, c.player); }
    private static boolean sees(Minecraft c, Vec3 eye, Vec3 v, BlockPos pos, net.minecraft.world.entity.Entity p) {
        Vec3 from = eye, end = v.add(v.subtract(eye).normalize().scale(.05));
        BlockPos soft = null;
        for (int i = 0; i < 4; i++) {
            var hit = c.level.clip(new ClipContext(from, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
            if (hit.getType() != HitResult.Type.BLOCK) return false;
            if (hit.getBlockPos().equals(pos)) { if (soft != null || i == 0) lastSoft = soft; return true; }
            var st = c.level.getBlockState(hit.getBlockPos());
            if (!(st.canBeReplaced() && st.getCollisionShape(c.level, hit.getBlockPos()).isEmpty() && st.getFluidState().isEmpty())) return false;
            if (soft == null) soft = hit.getBlockPos();
            from = hit.getLocation().add(end.subtract(eye).normalize().scale(.02));
        }
        return false;
    }
    /** Mikpunten op de echte vorm van het blok (een kist is lager dan een vol blok): het dichtste punt, dan per zijkant
     * die naar het oog staat een raster van 3x3 punten, dichtstbij eerst. */
    static List<Vec3> candidates(Minecraft c, Vec3 eye, BlockPos pos) {
        var shape = c.level.getBlockState(pos).getShape(c.level, pos);
        AABB b = shape.isEmpty() ? new AABB(pos) : shape.bounds().move(pos);
        var out = new ArrayList<Vec3>();
        out.add(new Vec3(clamp(eye.x, b.minX + .1, b.maxX - .1), clamp(eye.y, b.minY + .1, b.maxY - .05), clamp(eye.z, b.minZ + .1, b.maxZ - .1)));
        double[] fr = { .5, .2, .8 };
        var faces = new ArrayList<Vec3>();
        for (double u : fr) for (double w : fr) {
            double px = b.minX + (b.maxX - b.minX) * u, py = b.minY + (b.maxY - b.minY) * w, pz = b.minZ + (b.maxZ - b.minZ) * w, pzu = b.minZ + (b.maxZ - b.minZ) * u;
            if (eye.y > b.maxY) faces.add(new Vec3(px, b.maxY - .02, pz));
            if (eye.y < b.minY) faces.add(new Vec3(px, b.minY + .02, pz));
            if (eye.x < b.minX) faces.add(new Vec3(b.minX + .02, py, pzu));
            if (eye.x > b.maxX) faces.add(new Vec3(b.maxX - .02, py, pzu));
            if (eye.z < b.minZ) faces.add(new Vec3(px, py, b.minZ + .02));
            if (eye.z > b.maxZ) faces.add(new Vec3(px, py, b.maxZ - .02));
        }
        faces.sort(java.util.Comparator.comparingDouble(eye::distanceTo));
        out.addAll(faces);
        out.add(b.getCenter());
        return out;
    }
    /** Kandidaat-mikpunten: dichtstbijzijnde punt, dan zijkanten die naar het oog staan, dichtstbij eerst. */
    static List<Vec3> candidates(Vec3 eye, BlockPos pos) {
        var out = new ArrayList<Vec3>();
        out.add(aimPoint(eye, pos));
        for (double[] f : faces(eye.x, eye.y, eye.z, pos.getX(), pos.getY(), pos.getZ())) out.add(new Vec3(f[0], f[1], f[2]));
        return out;
    }
    /** Middens van de zijkanten van blok (bx,by,bz) die naar het oog staan, dichtstbij eerst, en als laatste het midden. */
    static List<double[]> faces(double ex, double ey, double ez, int bx, int by, int bz) {
        double cx = bx + .5, cy = by + .5, cz = bz + .5;
        var f = new ArrayList<double[]>();
        if (ex < bx) f.add(new double[] { bx + .02, cy, cz });
        if (ex > bx + 1) f.add(new double[] { bx + .98, cy, cz });
        if (ey < by) f.add(new double[] { cx, by + .02, cz });
        if (ey > by + 1) f.add(new double[] { cx, by + .98, cz });
        if (ez < bz) f.add(new double[] { cx, cy, bz + .02 });
        if (ez > bz + 1) f.add(new double[] { cx, cy, bz + .98 });
        f.sort(java.util.Comparator.comparingDouble(a -> Math.hypot(Math.hypot(a[0] - ex, a[1] - ey), a[2] - ez)));
        f.add(new double[] { cx, cy, cz });
        return f;
    }
    /** Het punt van het blok dat het dichtst bij het oog ligt, iets naar binnen, zodat de blik het blok echt raakt. */
    static Vec3 aimPoint(Vec3 eye, BlockPos pos) {
        double x = clamp(eye.x, pos.getX() + .15, pos.getX() + .85);
        double y = clamp(eye.y, pos.getY() + .15, pos.getY() + .85);
        double z = clamp(eye.z, pos.getZ() + .15, pos.getZ() + .85);
        return new Vec3(x, y, z);
    }
    private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }
    static Pathfinder.Node node(BlockPos p) { return new Pathfinder.Node(p.getX(), p.getY(), p.getZ()); }
    static BlockPos pos(Pathfinder.Node n) { return new BlockPos(n.x(), n.y(), n.z()); }
    /** Voeten van de speler als knoop; staat hij op een half blok, dan telt het blok erboven. */
    static Pathfinder.Node feet(Minecraft c) {
        var p = c.player;
        var n = new Pathfinder.Node((int) Math.floor(p.getX()), (int) Math.floor(p.getY() + .2), (int) Math.floor(p.getZ()));
        return p.onGround() || p.isInWater() || Skills.Fly.flying(c) ? n : Pathfinder.grond(new World(c.level), n);
    }
}
