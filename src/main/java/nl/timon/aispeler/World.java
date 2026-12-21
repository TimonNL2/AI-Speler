package nl.timon.aispeler;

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

    private BlockState at(int x, int y, int z) { return level.getBlockState(mp.set(x, y, z)); }
    @Override public boolean loaded(int x, int y, int z) { return y >= level.getMinY() && y < level.getMaxY() && level.hasChunkAt(mp.set(x, y, z)); }
    @Override public boolean passable(int x, int y, int z) {
        var s = at(x, y, z);
        return s.getCollisionShape(level, mp).isEmpty() && !s.getFluidState().is(Fluids.LAVA) && !s.getFluidState().is(Fluids.FLOWING_LAVA);
    }
    @Override public boolean solid(int x, int y, int z) {
        var s = at(x, y, z);
        return s.isFaceSturdy(level, mp, Direction.UP) || !s.getCollisionShape(level, mp).isEmpty() && s.getCollisionShape(level, mp).max(Direction.Axis.Y) >= .5;
    }
    @Override public boolean danger(int x, int y, int z) { return danger(at(x, y, z)); }
    @Override public boolean water(int x, int y, int z) { var f = at(x, y, z).getFluidState(); return f.is(Fluids.WATER) || f.is(Fluids.FLOWING_WATER); }

    static boolean danger(BlockState s) {
        var f = s.getFluidState();
        return f.is(Fluids.LAVA) || f.is(Fluids.FLOWING_LAVA) || s.is(Blocks.FIRE) || s.is(Blocks.SOUL_FIRE) || s.is(Blocks.MAGMA_BLOCK)
            || s.is(Blocks.CACTUS) || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.POWDER_SNOW) || s.is(Blocks.CAMPFIRE)
            || s.is(Blocks.SOUL_CAMPFIRE) || s.is(Blocks.WITHER_ROSE) || s.is(Blocks.POINTED_DRIPSTONE);
    }
    static boolean lava(BlockState s) { var f = s.getFluidState(); return f.is(Fluids.LAVA) || f.is(Fluids.FLOWING_LAVA); }
    static boolean log(BlockState s) { return s.is(BlockTags.LOGS); }
    static String id(BlockState s) { return BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(); }

    /** Kan de speler dit blok nu raken: binnen bereik en zonder iets ertussen? */
    static boolean reachable(Minecraft c, BlockPos pos, double reach) {
        var p = c.player;
        Vec3 eye = p.getEyePosition();
        Vec3 aim = aimPoint(eye, pos);
        if (eye.distanceTo(aim) > reach) return false;
        var hit = c.level.clip(new ClipContext(eye, aim.add(aim.subtract(eye).normalize().scale(.05)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos);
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
        return new Pathfinder.Node((int) Math.floor(p.getX()), (int) Math.floor(p.getY() + .2), (int) Math.floor(p.getZ()));
    }
}
