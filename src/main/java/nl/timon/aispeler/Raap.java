package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import java.util.*;

/** Mijn spullen ophalen na doodgaan: alles wat binnen 40 blokken rond en onder de plek ligt, mijn gear eerst. */
final class Raap implements Skills.Task {
    private final BlockPos at; private Skills.Task sub; private int t, leeg, n; private boolean gegaan; private final Map<Integer, Integer> keer = new HashMap<>();
    Raap(BlockPos at) { this.at = at; }
    public String titel() { return "Mijn spullen oprapen"; }
    public void reset() { if (sub != null) sub.reset(); }
    @Override public boolean unstick(String why) { sub = null; return true; }
    /** De eerste vaste grond (of water) onder deze plek, als dat stuk wereld geladen is. */
    static BlockPos onder(Minecraft c, BlockPos at) {
        if (!World.has(c.level, at)) return at;
        for (var q = at; q.getY() > c.level.getMinY() + 1 && at.getY() - q.getY() < 200; q = q.below())
            if (!c.level.getBlockState(q.below()).getCollisionShape(c.level, q.below()).isEmpty() || !c.level.getFluidState(q.below()).isEmpty()) return q;
        return at;
    }
    /** Gear en shulkers eerst: items blijven maar 5 minuten liggen. */
    static int waarde(String id) { return id.contains("netherite") ? 0 : id.contains("shulker_box") || id.contains("diamond") || id.matches(".*(bow|elytra|totem_of_undying|enchanted_book)") ? 1 : 2; }
    public Skills.Status tick(Minecraft c, Hands h) {
        if (++t > 20 * 60 * 6 || Skills.free(c) == 0) { Skills.Walk.stop(c, h); return Skills.Status.done("Spullen opgeraapt (" + n + " plekken)."); }
        if (sub != null) { if (sub.tick(c, h).state() == Skills.State.BEZIG) return Skills.Status.BUSY; sub = null; Skills.Walk.stop(c, h); }
        var items = c.level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(40, 6, 40).expandTowards(0, -120, 0), e -> e.isAlive() && keer.getOrDefault(e.getId(), 0) < 2 && !World.hot(c.level, e.blockPosition()));
        if (items.isEmpty()) {
            // Nog niets te zien: eerst naar de grond onder de plek, dan nog even wachten.
            if (!gegaan) { gegaan = true; var g = onder(c, at); if (g.distSqr(c.player.blockPosition()) > 16) { sub = new Skills.Optional(new Skills.Go(g, "de grond onder mijn spullen"), "Naar de grond"); return Skills.Status.BUSY; } }
            if (++leeg < 60) return Skills.Status.BUSY;
            Log.d("DOOD", "geen spullen meer te zien, " + n + " plekken opgeraapt"); return Skills.Status.done("");
        }
        leeg = 0;
        var e = items.stream().min(Comparator.<ItemEntity>comparingInt(i -> waarde(Workbench.id(i.getItem()))).thenComparingDouble(i -> i.distanceToSqr(c.player))).get();
        keer.merge(e.getId(), 1, Integer::sum); n++;
        if (n <= 40) Log.d("DOOD", "oprapen: " + Workbench.id(e.getItem()) + " bij " + e.blockPosition().toShortString());
        var q = e.blockPosition(); Skills.Task pick = new Skills.PickUp(q);
        sub = q.distSqr(c.player.blockPosition()) > 6 * 6 ? new Skills.Seq(List.of(new Skills.Optional(new Skills.Go(q, "mijn spullen"), "Naar mijn spullen"), pick)) : pick;
        return Skills.Status.BUSY;
    }
}
