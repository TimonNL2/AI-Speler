package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import java.util.*;

/** Zijn eigen silk touch pickaxe zonder Mending met diamonds heel maken op het anvil: 4 diamonds en een paar levels, in plaats van een hele nieuwe
 * met books (31-12: twee keer mislukt, 2,5 uur). De books en enchants blijven. */
final class Opknappen implements Skills.Task {
    private static final String DIAMOND = "minecraft:diamond";
    /** Na een mislukking even niet vanzelf opnieuw. */
    static volatile long later;
    private final Brain b; private Skills.Task sub; private String key = ""; private final Map<String, Integer> fails = new HashMap<>(); private boolean done;
    Opknappen(Brain b) { this.b = b; }
    public String titel() { return "Mijn silk touch pickaxe repareren met diamonds" + (sub == null ? "" : ": " + sub.titel()); }
    public String doing() { return sub == null ? "volgende stap kiezen" : sub.doing(); }
    public void reset() { if (sub != null) sub.reset(); }
    @Override public boolean unstick(String why) { return sub != null && sub.unstick(why); }
    @Override public int gained(Minecraft c) { return sub == null ? -1 : sub.gained(c); }

    /** Zoveel diamonds maken hem weer heel: elk een kwart. */
    static int diamonds(int max, int damage) { return damage <= 0 ? 0 : Math.min(4, (damage + max / 4 - 1) / (max / 4)); }
    /** Wat het anvil aan levels vraagt: één per diamond plus de straf van eerdere keren. Vanaf 40 kan het niet meer. */
    static int levels(int straf, int diamonds) { return straf + diamonds; }
    static boolean geschikt(ItemStack s) { return Gear.id(s).equals("minecraft:diamond_pickaxe") && Skills.silk(s) && !Skills.mending(s) && s.getDamageValue() > 0 && Owned.ownTool(s); }
    private static ItemStack pick(Minecraft c) {
        ItemStack best = null; for (var s : c.player.getInventory().getNonEquipmentItems()) if (geschikt(s) && !teDuur(s) && (best == null || s.getDamageValue() > best.getDamageValue())) best = s;
        return best;
    }
    static boolean heel(Minecraft c) {
        for (var s : c.player.getInventory().getNonEquipmentItems()) if (Resources.goodSilk(s) && !Skills.worn(s.getMaxDamage(), s.getDamageValue())) return true;
        return false;
    }
    private static int straf(ItemStack s) { return s.getOrDefault(net.minecraft.core.component.DataComponents.REPAIR_COST, 0); }
    /** Kan dit nu vanzelf (bijna op, en nog niet te duur)? */
    static boolean nodig(ItemStack s) { return System.currentTimeMillis() > later && geschikt(s) && Skills.worn(s.getMaxDamage(), s.getDamageValue()) && levels(straf(s), diamonds(s.getMaxDamage(), s.getDamageValue())) < 40; }

    /** Bijna op en te vaak op het anvil geweest (de prijs verdubbelt elke keer): dan is een nieuwe nodig. */
    static boolean teDuur(ItemStack s) { return geschikt(s) && Skills.worn(s.getMaxDamage(), s.getDamageValue()) && levels(straf(s), diamonds(s.getMaxDamage(), s.getDamageValue())) >= 40; }
    private Skills.Status mis(String why) { later = System.currentTimeMillis() + 60 * 60_000; return Skills.Status.fail(why); }
    private void start(String k, Skills.Task t) { key = k; sub = t; fails.merge(k, 1, Integer::sum); Log.d("OPKNAPPEN", k); }
    private int f(String k) { return fails.getOrDefault(k, 0); }
    public Skills.Status tick(Minecraft c, Hands h) {
        if (sub != null) {
            var s = sub.tick(c, h);
            if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
            if (s.state() == Skills.State.MISLUKT) Log.d("OPKNAPPEN", key + " lukte niet: " + s.info());
            else if (key.equals("anvil")) done = true;
            sub = null; return Skills.Status.BUSY;
        }
        if (done) return Skills.Status.done("Mijn silk touch pickaxe is weer heel.");
        var p = pick(c);
        // Al vanzelf gedaan vlak voor deze opdracht: klaar, geen fout.
        if (p == null && heel(c)) return Skills.Status.done("Mijn silk touch pickaxe is al heel.");
        if (p == null) return mis("Ik heb geen eigen silk touch pickaxe van diamond bij me die gerepareerd moet worden.");
        int n = diamonds(p.getMaxDamage(), p.getDamageValue()), lv = levels(straf(p), n);
        if (lv >= 40) return mis("Mijn silk touch pickaxe is te vaak op het anvil geweest, die kan ik niet meer repareren.");
        int have = Skills.count(c, Skills.item(DIAMOND));
        if (have < n) {
            if (f("diamonds pakken") < 2) { var t = b.stockTask(c, DIAMOND, n - have); if (t != null) { start("diamonds pakken", t); return Skills.Status.BUSY; } fails.put("diamonds pakken", 2); }
            if (f("diamonds minen") < 1) { var t = b.mineTask(DIAMOND, n - have); if (t != null) { start("diamonds minen", t); return Skills.Status.BUSY; } }
            return mis("Ik heb geen " + n + " diamonds om mijn silk touch pickaxe te repareren.");
        }
        if (c.player.experienceLevel < lv) {
            var t = f("levels halen") < 3 ? b.levelsTask(c, lv + 2) : null; if (t == null) return mis("Ik krijg geen " + lv + " levels bij elkaar voor het anvil.");
            start("levels halen", t); return Skills.Status.BUSY;
        }
        boolean near = false; for (var a : List.of("minecraft:anvil", "minecraft:chipped_anvil", "minecraft:damaged_anvil")) near |= Stations.find(c, a, 24) != null;
        if (!near) {
            var farm = b.xpFarm(); if (farm == null || f("naar het anvil") >= 3) return mis("Ik ken geen anvil waar ik bij kan.");
            start("naar het anvil", Skills.travel(c, farm, "de xp farm")); return Skills.Status.BUSY;
        }
        if (f("anvil") >= 4) return mis("Repareren op het anvil lukte niet.");
        String sig = Owned.sig(p); int slijt = p.getDamageValue();
        var a = new Stations.Anvil(s -> Owned.sig(s).equals(sig) && s.getDamageValue() == slijt, Skills.item(DIAMOND), "pickaxe + diamonds"); a.yourGear = true; a.materiaal = true;
        start("anvil", a); return Skills.Status.BUSY;
    }
}
