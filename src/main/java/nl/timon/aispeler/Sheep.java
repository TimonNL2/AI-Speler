package nl.timon.aispeler;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;

/** Wool van wilde schapen scheren (gezien 25-12: paintings en beds overgeslagen met "ik mis 47x string"). Met de shears, niet
 * doden: een schaap geeft 1-3 wool en groeit het weer aan. Eerst schapen in de buurt; anders grasland zoeken (Wide.Roam), ver
 * van je bases en farms (daar kunnen jouw schapen staan). */
final class Sheep {
    private Sheep() {}

    /** Een wild schaap met wool van deze kleur (null = elke kleur). */
    static boolean sheep(Entity e, String color) {
        if (!(e instanceof net.minecraft.world.entity.animal.sheep.Sheep s) || !s.isAlive() || s.isSheared() || s.isBaby()) return false;
        return color == null || s.getColor().getName().equals(color);
    }

    /** Kleur uit het item: "minecraft:white_wool" geeft "white". */
    static String color(String item) {
        String id = item.replace("minecraft:", "");
        return id.endsWith("_wool") ? id.substring(0, id.length() - 5) : null;
    }

    /** Alleen grasland waar ik echt een schaap zie (gezien 25-12: 16 keer naar willekeurig gras gevlogen, nergens een schaap). De
     * lijst schapen een seconde onthouden, want dit wordt per blok gevraagd. */
    private static List<BlockPos> seen = List.of(); private static long seenT;
    static boolean near(Minecraft c, BlockPos q, String color) {
        if (System.currentTimeMillis() - seenT > 1000) {
            var l = new java.util.ArrayList<BlockPos>();
            for (var e : c.level.entitiesForRendering()) if (sheep(e, color) && !Resources.nearBases(e.blockPosition(), 150)) l.add(e.blockPosition());
            seen = l; seenT = System.currentTimeMillis();
        }
        for (var b : seen) if (b.distSqr(q) < 12 * 12) return true;
        return false;
    }

    /** Taak voor n wool, of null buiten de overworld. */
    static Skills.Task obtain(String item, int n) {
        var c = Minecraft.getInstance();
        if (c.level == null || !c.level.dimension().identifier().toString().equals("minecraft:overworld")) return null;
        return new Wide.Roam("schapen", List.of("minecraft:grass_block"), 50, 140, 128, 10, mc -> Skills.count(mc, Skills.item(item)),
            (mc, q) -> mc.level.getBlockState(q.above()).isAir() && !Resources.nearBases(q, 150) && !Resources.Dig.built(mc.level, q) && near(mc, q, color(item)),
            new Shear(item, n), q -> new Skills.Seq(List.of(Skills.travel(c, q.above(2), "grasland"), new Shear(item, n))));
    }

    /** Schapen in de buurt scheren tot ik genoeg wool heb. */
    static final class Shear implements Skills.Task {
        final String item, color; final int want; private int start = -1, ticks, idle, sheared, wait; private Entity target; private Skills.Task sub; private Skills.ToHotbar fetch;
        Shear(String item, int want) { this.item = item; this.want = want; this.color = color(item); }
        public String titel() { return "Schapen scheren voor wool (" + got() + "/" + want + ")"; }
        private int got() { return start < 0 ? 0 : Math.max(0, Skills.count(Minecraft.getInstance(), Skills.item(item)) - start); }
        public void reset() { sub = null; target = null; fetch = null; }
        @Override public int gained(Minecraft c) { return got(); }
        public Skills.Status tick(Minecraft c, Hands h) {
            var p = c.player;
            if (start < 0) start = Skills.count(c, Skills.item(item));
            if (got() >= want) { h.hold(c, Hands.Key.GEBRUIK, false); return Skills.Status.done(""); }
            if (++ticks > 20 * 60 * 5) return got() > 0 ? Skills.Status.done("") : Skills.Status.fail("Geen schaap te scheren gekregen.");
            if (!Wide.usableShears(c)) return got() > 0 ? Skills.Status.done("") : Skills.Status.fail("Ik heb geen shears om schapen te scheren.");
            if (fetch != null) { var s = fetch.tick(c, h); if (s.state() == Skills.State.BEZIG) return s; fetch = null; }
            if (sub != null) {
                var s = sub.tick(c, h);
                if (s.state() == Skills.State.BEZIG) {
                    if (target != null && sheep(target, color) && target.distanceTo(p) < 3.0) { sub = null; Skills.Walk.stop(c, h); Skills.Fly.stop(c, h); }
                    else return s;
                } else sub = null;
            }
            if (wait > 0) { wait--; return Skills.Status.BUSY; }
            if (target != null && !sheep(target, color)) {
                // Net geschoren: de wool ligt op de grond.
                sheared++; var at = target.blockPosition(); target = null;
                sub = new Skills.Optional(new Skills.PickUp(at), "Wool oprapen");
                return Skills.Status.BUSY;
            }
            if (target == null || target.distanceTo(p) > 64) {
                target = null; double bd = 1e9;
                for (var e : c.level.entitiesForRendering()) {
                    if (!sheep(e, color) || Resources.nearBases(e.blockPosition(), 150)) continue;
                    double d = e.distanceToSqr(p);
                    if (d < 48 * 48 && d < bd) { bd = d; target = e; }
                }
                if (target == null) { if (++idle > 120) return got() > 0 ? Skills.Status.done("") : Skills.Status.fail("Geen schapen hier."); return Skills.Status.BUSY; }
                idle = 0;
                Log.d("SCHAAP", "schaap bij " + target.blockPosition().toShortString() + " (" + (int) Math.sqrt(bd) + " blokken)");
            }
            if (target.distanceTo(p) > 2.8) {
                if (ticks % 40 == 0 || sub == null) sub = new Skills.Go(target.blockPosition(), "naar het schaap");
                return Skills.Status.BUSY;
            }
            int slot = -1;
            for (int i = 0; i < 36; i++) { var st = p.getInventory().getItem(i); if (Workbench.id(st).equals("minecraft:shears") && st.getMaxDamage() - st.getDamageValue() > Resources.Kit.spare(st) + 1) { slot = i; break; } }
            if (slot < 0) return Skills.Status.fail("Ik heb geen shears om schapen te scheren.");
            if (slot >= 9) { fetch = new Skills.ToHotbar(slot); return Skills.Status.BUSY; }
            if (p.getInventory().getSelectedSlot() != slot) { h.hotbar(c, slot); return Skills.Status.BUSY; }
            Skills.look(c, target.getBoundingBox().getCenter(), 4);
            if (c.hitResult instanceof EntityHitResult eh && eh.getEntity() == target) { h.tap(c, Hands.Key.GEBRUIK); wait = 10; }
            return Skills.Status.BUSY;
        }
    }
}
