package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import java.util.*;

/** Wat er om de speler heen is, als één regel in het logboek (timon 23-12: "bouw de mod zo dat het lijkt alsof je echt
 * in de wereld kijkt"). Om de 10 seconden, en elke seconde als er lava, vuur of een vijand dichtbij is. */
final class Senses {
    private Senses() {}
    private static long last; private static String lastLine = "";
    static void tick(Minecraft c) {
        var p = c.player; if (p == null || c.level == null) return;
        long now = System.currentTimeMillis();
        var lvl = c.level; var me = p.blockPosition();
        // Dichtstbijzijnde lava/vuur binnen 8.
        BlockPos hot = null; double hd = 1e9;
        for (var q : BlockPos.betweenClosed(me.offset(-8, -8, -8), me.offset(8, 6, 8))) {
            boolean lava = lvl.getFluidState(q).is(net.minecraft.tags.FluidTags.LAVA);
            if (!lava && !World.id(lvl.getBlockState(q)).endsWith("fire")) continue;
            double d = q.distSqr(me); if (d < hd) { hd = d; hot = q.immutable(); }
        }
        var mobs = lvl.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(16), e -> e != p && e.isAlive() && e instanceof net.minecraft.world.entity.monster.Enemy);
        boolean urgent = hot != null && hd < 5 * 5 || p.isInLava() || p.isOnFire() || mobs.stream().anyMatch(e -> e.distanceToSqr(p) < 6 * 6);
        if (now - last < (urgent ? 1000 : 10_000)) return;
        last = now;
        // Hoe ver naar beneden tot iets vasts (en wat).
        int drop = 0; String below = "leegte";
        for (int dy = 1; dy <= 64; dy++) {
            var q = me.below(dy);
            if (lvl.getFluidState(q).is(net.minecraft.tags.FluidTags.LAVA)) { drop = dy; below = "LAVA"; break; }
            if (!lvl.getBlockState(q).getCollisionShape(lvl, q).isEmpty() || !lvl.getFluidState(q).isEmpty()) { drop = dy; below = World.id(lvl.getBlockState(q)).replace("minecraft:", ""); break; }
        }
        var sb = new StringBuilder();
        sb.append("hp ").append((int) p.getHealth()).append(" eten ").append(p.getFoodData().getFoodLevel()).append(" lvl ").append(p.experienceLevel)
          .append(" | ").append(lvl.dimension().identifier().getPath()).append(" y ").append(me.getY())
          .append(Skills.Fly.flying(c) ? " vliegt" : p.onGround() ? " staat" : " valt/zweeft")
          .append(p.isInLava() ? " IN LAVA" : "").append(p.isOnFire() ? " BRANDT" : "").append(p.isInWater() ? " in water" : "")
          .append(" | onder: ").append(below).append(drop > 0 ? " op " + drop : "");
        if (hot != null) sb.append(" | lava/vuur op ").append(String.format(Locale.ROOT, "%.1f", Math.sqrt(hd))).append(" (").append(dir(hot.getX() - me.getX(), hot.getY() - me.getY(), hot.getZ() - me.getZ())).append(")");
        if (!mobs.isEmpty()) {
            mobs.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
            sb.append(" | vijanden:");
            for (var e : mobs.subList(0, Math.min(4, mobs.size()))) sb.append(" ").append(e.getType().toShortString()).append(" ").append((int) Math.sqrt(e.distanceToSqr(p)));
        }
        var held = p.getMainHandItem(); if (!held.isEmpty()) sb.append(" | hand: ").append(Brain.itemId(held).replace("minecraft:", ""));
        String line = sb.toString();
        if (line.equals(lastLine) && !urgent) return;
        lastLine = line;
        Log.d("OMGEVING", line);
    }
    static String dir(int dx, int dy, int dz) {
        String h = Math.abs(dx) < 1 && Math.abs(dz) < 1 ? "" : (Math.abs(dz) >= Math.abs(dx) ? (dz < 0 ? "noord" : "zuid") : (dx < 0 ? "west" : "oost"));
        String v = dy < -1 ? "onder" : dy > 1 ? "boven" : "";
        return (h + (h.isEmpty() || v.isEmpty() ? "" : "-") + v).isEmpty() ? "hier" : h + (h.isEmpty() || v.isEmpty() ? "" : "-") + v;
    }
}
