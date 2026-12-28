package nl.timon.aispeler;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;

/** Ink sacs van wilde squids (gezien 25-12: black glass en gray dye bleven weg; timon heeft geen ink sacs). Eerst kijken of er
 * squids in de buurt zwemmen; anders open water zoeken (Wide.Roam), ver van je bases en farms. Alleen water, nooit lava. */
final class Squids {
    private Squids() {}

    static boolean squid(Entity e) {
        var k = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        return k != null && (k.getPath().equals("squid") || k.getPath().equals("glow_squid")) && e.isAlive();
    }

    /** Taak voor n ink sacs, of null buiten de overworld. */
    static Skills.Task obtain(String item, int n) {
        var c = Minecraft.getInstance();
        if (c.level == null || !c.level.dimension().identifier().toString().equals("minecraft:overworld")) return null;
        return new Wide.Roam("squids", List.of("minecraft:water"), 50, 64, 96, 10, mc -> Skills.count(mc, Skills.item(item)),
            (mc, q) -> deep(mc, q) && !Resources.nearBases(q, 150) && !Resources.Dig.built(mc.level, q),
            new Hunt(item, n), q -> new Skills.Seq(List.of(Skills.travel(c, q.above(3), "open water"), new Hunt(item, n))));
    }

    /** Diep water (oceaan of rivier): hier zwemmen squids. */
    static boolean deep(Minecraft c, BlockPos q) {
        if (!c.level.getBlockState(q.above()).isAir()) return false;
        for (int d = 0; d < 6; d++) if (!World.id(c.level.getBlockState(q.below(d))).equals("minecraft:water")) return false;
        return true;
    }

    /** Zoveel water zit er boven deze plek (hooguit 30). */
    static int depth(Minecraft c, BlockPos p) {
        int d = 0; while (d < 30 && !c.level.getFluidState(p.above(d + 1)).isEmpty()) d++;
        return d;
    }
    /** Bij zoveel lucht moet ik omhoog: omhoog zwemmen kost ongeveer 9 ticks per blok, plus een reserve. */
    static int airNeeded(int depth, boolean squids) { return Math.min(260, Math.max(squids ? 150 : 100, 90 + depth * 9)); }

    /** Squids in de buurt slaan tot ik genoeg ink sacs heb. */
    static final class Hunt implements Skills.Task {
        final String item; final int want; private int start = -1, ticks, idle, kills, chase; private Entity target; private Skills.Task sub; private BlockPos lastAt, lastOpen;
        /** Squids die ik 30 s achterna zat zonder ze te raken: laten (27-12: minutenlang op en neer achter dezelfde squid). */
        private final java.util.Set<Integer> giveUp = new java.util.HashSet<>();
        Hunt(String item, int want) { this.item = item; this.want = want; }
        public String titel() { return "Squids zoeken voor ink sacs (" + got() + "/" + want + ")"; }
        private int got() { return start < 0 ? 0 : Math.max(0, Skills.count(Minecraft.getInstance(), Skills.item(item)) - start); }
        public void reset() { sub = null; target = null; }
        @Override public int gained(Minecraft c) { return got(); }
        public Skills.Status tick(Minecraft c, Hands h) {
            var p = c.player;
            if (start < 0) start = Skills.count(c, Skills.item(item));
            if (got() >= want) { h.hold(c, Hands.Key.AANVAL, false); return Skills.Status.done(""); }
            if (++ticks > 20 * 60 * 6) return got() > 0 ? Skills.Status.done("") : Skills.Status.fail("Geen squid te pakken gekregen.");
            // Weinig levens: stoppen; lucht regelt Brain (bovenkomen).
            if (p.getHealth() < 8) return Skills.Status.fail("Te weinig levens om squids te jagen.");
            // Onder een rand of in een grot gezwommen achter de squid aan: die laten en terug naar open water, zolang ik nog lucht heb.
            if (!p.isUnderWater() || Brain.openWaterAbove(c, p.blockPosition())) lastOpen = p.blockPosition();
            else if (target != null && lastOpen != null) {
                Log.d("SQUID", "geen open water boven mij: deze squid laat ik, terug naar " + lastOpen.toShortString());
                giveUp.add(target.getId()); target = null; Skills.Walk.stop(c, h); Skills.Fly.stop(c, h); h.hold(c, Hands.Key.AANVAL, false);
                sub = new Skills.Go(lastOpen, "terug naar open water");
                return Skills.Status.BUSY;
            }
            if (sub != null) {
                var s = sub.tick(c, h);
                if (s.state() == Skills.State.BEZIG) {
                    // Onderweg: is de squid al dichtbij, dan meteen slaan.
                    if (target != null && target.isAlive() && target.distanceTo(p) < 3.5) { sub = null; Skills.Walk.stop(c, h); Skills.Fly.stop(c, h); }
                    else return s;
                } else {
                    // Er niet heen gekomen: deze squid laten, niet steeds opnieuw proberen.
                    if (s.state() == Skills.State.MISLUKT && target != null) { Log.d("SQUID", "geen weg naar de squid: die laat ik"); giveUp.add(target.getId()); target = null; }
                    sub = null;
                }
            }
            if (target == null || !target.isAlive() || target.distanceTo(p) > 64) {
                if (target != null && !target.isAlive()) {
                    kills++; lastAt = target.blockPosition();
                    target = null;
                    // De ink sac drijft op: even oprapen.
                    sub = new Skills.Optional(new Skills.PickUp(lastAt), "Ink sac oprapen");
                    return Skills.Status.BUSY;
                }
                target = null; double bd = 1e9;
                for (var e : c.level.entitiesForRendering()) {
                    // Alleen gewone squids (glow squids geven geen ink sac) in open water: boven hem alleen water tot de lucht
                    // (27-12: 2,5 min naar squids in een grot onder de rivierbodem gedoken, 19x geen vrije weg, lucht tot 50).
                    if (!squid(e) || giveUp.contains(e.getId()) || Resources.nearBases(e.blockPosition(), 150)) continue;
                    if (item.equals("minecraft:ink_sac") && BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().equals("glow_squid")) continue;
                    if (depth(c, e.blockPosition()) > 12 || !Brain.openWaterAbove(c, e.blockPosition())) continue;
                    double d = e.distanceToSqr(p);
                    if (d < 48 * 48 && d < bd) { bd = d; target = e; }
                }
                if (target == null) { if (++idle > 60) return got() > 0 ? Skills.Status.done("") : Skills.Status.fail("Geen squids hier."); return Skills.Status.BUSY; }
                idle = 0; chase = 0;
                Log.d("SQUID", "squid bij " + target.blockPosition().toShortString() + " (" + (int) Math.sqrt(bd) + " blokken)");
            }
            if (++chase > 20 * 30) { Log.d("SQUID", "squid na 30 s niet geraakt, ik laat hem"); giveUp.add(target.getId()); target = null; sub = null; Skills.Walk.stop(c, h); Skills.Fly.stop(c, h); return Skills.Status.BUSY; }
            double d = target.distanceTo(p);
            if (d > 3.2) {
                if (ticks % 40 == 0 || sub == null) { var at = target.blockPosition(); sub = new Skills.Go(at, "naar de squid"); }
                return Skills.Status.BUSY;
            }
            int w = Skills.weapon(c);
            if (w >= 0 && p.getInventory().getSelectedSlot() != w) { h.hotbar(c, w); return Skills.Status.BUSY; }
            Skills.look(c, target.getBoundingBox().getCenter(), 4);
            boolean on = c.hitResult instanceof EntityHitResult eh && eh.getEntity() == target;
            if (on && p.getAttackStrengthScale(0) >= .9f) h.tap(c, Hands.Key.AANVAL);
            return Skills.Status.BUSY;
        }
    }
}
