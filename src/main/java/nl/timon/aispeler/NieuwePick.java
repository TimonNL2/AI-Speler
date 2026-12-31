package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import java.util.*;

/** Eén stuk gear met gekozen enchants voor de bot zelf, bv. een nieuwe silk touch pickaxe als de oude niet meer op het anvil kan (31-12). Mag als
 * bijzaak midden in een lijst: die lijst staat zo lang opzij. Lukt het niet binnen de tijd, dan gaat hij verder zoals het was. */
final class NieuwePick implements Skills.Task {
    static final String OPDRACHT = "maak een diamond pickaxe met silk touch, efficiency 5 en unbreaking 3 zonder mending voor jezelf";
    private static final long MAX = 75 * 60_000L;
    static volatile long later;
    private final Plan.GearSet order; private final GearSet set; private Gather lijst; private long begin; private boolean klaar;
    NieuwePick(Brain b, Plan.GearSet order) { this.order = order; set = new GearSet(b, order); }
    public String titel() { return "Nieuwe " + Gear.nice(order.stuk()) + " voor mezelf: " + set.titel(); }
    public String doing() { return set.doing(); }
    public void reset() { set.reset(); }
    @Override public boolean unstick(String why) { return set.unstick(why); }
    @Override public int gained(Minecraft c) { return set.gained(c); }

    /** Is er een nieuwe nodig: alleen als elke silk touch pickaxe die ik heb bijna op is, en er een niet meer op het anvil kan. */
    static boolean nodig(Minecraft c) {
        if (System.currentTimeMillis() < later) return false;
        boolean op = false;
        for (var s : c.player.getInventory().getNonEquipmentItems()) {
            if (!Resources.goodSilk(s) && !Opknappen.teDuur(s)) continue;
            if (!Skills.worn(s.getMaxDamage(), s.getDamageValue())) return false;
            if (Opknappen.nodig(s)) return false; // die is nog te repareren
            op |= Opknappen.teDuur(s);
        }
        return op;
    }
    private Skills.Status einde(Minecraft c, Skills.Status s) {
        if (klaar) return s; klaar = true; set.vergeet();
        if (lijst != null && !lijst.isFinished()) Gather.current = lijst;
        Owned.changed = null; Gear.wish(null, null); Resources.Kit.diamondPick = false;
        if (s.state() == Skills.State.KLAAR && Memory.current != null) {
            // Van mij, ook als er een oude met dezelfde enchants bij zit.
            var own = new TreeMap<>(Memory.current.ownGear(Owned.player(c)));
            for (var x : c.player.getInventory().getNonEquipmentItems()) if (heeft(x)) own.merge(Owned.sig(x), Owned.carriedNow(c, Owned.sig(x)), Math::max);
            Memory.current.ownGear(Owned.player(c), own);
        } else later = System.currentTimeMillis() + 3 * 60 * 60_000L;
        return s;
    }
    private boolean heeft(ItemStack x) {
        if (!Gear.id(x).equals(order.stuk())) return false; var e = Stations.enchantsOf(x);
        return order.wens().entrySet().stream().allMatch(w -> e.getOrDefault(w.getKey(), 0) >= w.getValue());
    }
    public Skills.Status tick(Minecraft c, Hands h) {
        long now = System.currentTimeMillis();
        if (begin == 0) { begin = now; lijst = Gather.current; Gather.current = null; Log.d("NIEUW", "begint: " + order.wens()); }
        if (now - begin > MAX) { Skills.Mine.release(c, h); Skills.Walk.stop(c, h); return einde(c, Skills.Status.fail("Een nieuwe " + Gear.nice(order.stuk()) + " maken duurde te lang; ik ga eerst verder met de rest.")); }
        // Af zodra hij in mijn tas zit. De oude heeft dezelfde enchants, dus op naam en enchants kan de gear-opdracht ze niet uit elkaar houden (in de test maakte hij er twee).
        if (c.gui.screen() == null && c.player.containerMenu.getCarried().isEmpty()) for (var x : c.player.getInventory().getNonEquipmentItems())
            if (heeft(x) && x.getDamageValue() * 10 < x.getMaxDamage()) { Skills.Mine.release(c, h); Skills.Walk.stop(c, h); return einde(c, Skills.Status.done("Mijn nieuwe " + Gear.nice(order.stuk()) + " is klaar.")); }
        var s = set.tick(c, h);
        return s.state() == Skills.State.KLAAR || s.state() == Skills.State.MISLUKT ? einde(c, s) : s;
    }
}
