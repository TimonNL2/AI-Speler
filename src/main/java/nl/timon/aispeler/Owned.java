package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.*;

/** Wat de bot in deze gear-opdracht zelf maakte. Alleen dat mag hij enchanten, grinden, combineren of naar netherite brengen
 * (24-12: hij haalde timons diamond shovel met enchants uit een kist en haalde die er in de grindstone af). Een stuk staat
 * erin met zijn soort, enchants en naam; elke bewerking vervangt de oude door de nieuwe. Bij twijfel is het niet van mij. */
final class Owned {
    private Owned() { }
    private static final Map<String, Integer> MADE = new TreeMap<>();
    /** Hieraan kon de grindstone niets veranderen: nooit nog eens proberen. */
    private static final Set<String> STUCK = new HashSet<>();
    /** Bewaart de stand op schijf na elke wijziging (gezet door GearSet). */
    static volatile Runnable changed;

    /** Een nieuwe opdracht (leeg) of verder met een bewaarde stand. */
    static synchronized void start(Map<String, Integer> saved) { MADE.clear(); STUCK.clear(); if (saved != null) saved.forEach((k, n) -> { if (n != null && n > 0) MADE.put(k, n); }); }
    /** Wat ik voor mezelf maakte en nu nog bij me heb. Heb ik er meer bij me dan ik maakte, dan telt alleen het aantal dat ik maakte. */
    static Map<String, Integer> carried(Map<String, Integer> made, Map<String, Integer> have) {
        var out = new TreeMap<String, Integer>(); made.forEach((k, n) -> { int h = have.getOrDefault(k, 0); if (h > 0) out.put(k, Math.min(h, n)); }); return out;
    }
    /** Twee standen samen: per stuk het hoogste aantal. */
    static Map<String, Integer> merge(Map<String, Integer> a, Map<String, Integer> b) { var out = new TreeMap<String, Integer>(); if (a != null) out.putAll(a); b.forEach((k, n) -> out.merge(k, n, Math::max)); return out; }
    static String player(Minecraft c) { return c.player.getName().getString(); }
    /** Alle losse diamond gear die ik nu bij me heb (zonder netherite). */
    static Map<String, Integer> gear(Minecraft c) { var m = new TreeMap<String, Integer>(); for (var s : Gear.all(c)) if (Gear.PIECES.contains(Workbench.id(s))) m.merge(sig(s), 1, Integer::sum); return m; }
    /** Ook wat ik al naar netherite bracht. */
    static Map<String, Integer> gearAll(Minecraft c) { var m = new TreeMap<String, Integer>(); for (var s : Gear.all(c)) if (Gear.PIECES.contains(Gear.base(Workbench.id(s)))) m.merge(sig(s), 1, Integer::sum); return m; }
    /** Is deze netherite tool van mij: in een gear-opdracht zelf gemaakt, nu of eerder (28-12: hij telde zijn eigen netherite pickaxe als die van timon,
     * zocht een nieuwe en zou hem ook nooit repareren). Heb ik er meer gelijke bij me dan ik maakte, dan kan er een van timon bij zitten: dan niet. */
    static boolean ownTool(ItemStack s) {
        var c = Minecraft.getInstance(); if (c == null || c.player == null || s.isEmpty()) return false;
        String k = sig(s); int n = made(k);
        if (Memory.current != null) n = Math.max(n, Memory.current.ownGear(player(c)).getOrDefault(k, 0));
        return n > 0 && carriedNow(c, k) <= n;
    }
    /** Mijn eigen gear met enchants: die leg ik niet weg als "dubbel gereedschap" of omdat een plan dat bedacht (30-12: allebei zijn netherite pickaxes). */
    static boolean blijft(ItemStack s) { return enchanted(s) && s.isDamageableItem() && ownTool(s); }
    /** Een stuk in een kist dat precies zo is als eigen gear die ik nu mis: soort, enchants en naam gelijk, en ik heb er minder bij me dan ik heb. */
    static boolean terug(ItemStack s) {
        var c = Minecraft.getInstance(); if (c == null || c.player == null || s.isEmpty() || Memory.current == null) return false;
        String k = sig(s); return mist(Memory.current.ownGear(player(c)).getOrDefault(k, 0), carriedNow(c, k));
    }
    static boolean mist(int heb, int bijMe) { return heb > bijMe; }
    static synchronized Map<String, Integer> all() { return new TreeMap<>(MADE); }
    static synchronized int made(String sig) { return MADE.getOrDefault(sig, 0); }
    static void add(String sig, int n) { if (n <= 0) return; synchronized (Owned.class) { MADE.merge(sig, n, Integer::sum); } tell(); }
    /** Bewerkt: het oude stuk bestaat niet meer, het nieuwe is van mij. Was het oude niet van mij, dan het nieuwe ook niet. */
    static void replace(String old, String now) {
        synchronized (Owned.class) { if (!drop(old)) return; MADE.merge(now, 1, Integer::sum); }
        tell();
    }
    /** Opgebruikt op het anvil. */
    static void used(String sig) { boolean b; synchronized (Owned.class) { b = drop(sig); } if (b) tell(); }
    private static boolean drop(String sig) {
        int n = MADE.getOrDefault(sig, 0); if (n <= 0) return false;
        if (n == 1) MADE.remove(sig); else MADE.put(sig, n - 1);
        return true;
    }
    /** Loopt er nu een gear-opdracht? Wat ik daarbuiten craft (jouw "maak een diamond shovel") is van jou. */
    private static volatile long beat;
    static void busy() { beat = System.currentTimeMillis(); }
    static boolean active() { return System.currentTimeMillis() - beat < 5000; }
    private static void tell() { var r = changed; if (r != null) r.run(); }

    /** Voor wat niet terug te draaien is (grindstone): heb ik er meer bij me dan ik er maakte, dan is er een van timon bij en kan ik ze niet
     * uit elkaar houden: geen van alle. */
    static boolean mine(String sig, int carried) { return carried > 0 && made(sig) >= carried; }
    static int carriedNow(Minecraft c, String sig) { int n = 0; for (var x : Gear.all(c)) if (sig(x).equals(sig)) n++; return n; }
    /** Telt dit stuk mee als het mijne? Van precies gelijke stukken (soort, enchants en naam) zoveel als ik er maakte; de rest blijft over.
     * Eerder telde er dan geen een mee, en maakte hij steeds dezelfde leggings opnieuw (28-12: 5 stuks met alle enchants, telkens weer
     * 7 diamonds minen). */
    static boolean owns(Minecraft c, ItemStack s) {
        if (s.isEmpty() || c.player == null) return false;
        String k = sig(s); int made = made(k), n = 0; if (made == 0) return false;
        for (var x : Gear.all(c)) { if (x == s) return n < made; if (sig(x).equals(k)) n++; }
        return n > 0 && n <= made; // een kopie van een stuk (niet hetzelfde object)
    }
    static String sig(String id, Map<String, Integer> enchants, String name) { return id + " " + new TreeMap<>(enchants) + (name.isEmpty() ? "" : " \"" + name + "\""); }
    static String sig(ItemStack s) {
        var n = s.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        return sig(Workbench.id(s), Stations.enchantsOf(s), n == null ? "" : n.getString());
    }

    // ---- grindstone
    static boolean curse(String e) { return e.endsWith("_curse"); }
    /** Heeft de grindstone hier iets aan? Curses gaan er nooit af. */
    static boolean grindable(Map<String, Integer> enchants) { for (var e : enchants.keySet()) if (!curse(e)) return true; return false; }
    /** Mag dit de grindstone in: zelf gemaakt, er is iets af te halen, en het liep hier niet eerder vast. */
    static synchronized boolean mayGrind(String sig, int carried, Map<String, Integer> enchants) { return mine(sig, carried) && grindable(enchants) && !STUCK.contains(sig); }
    /** Na het grinden: ging er iets af? Zo niet, dan nooit nog eens. */
    static synchronized boolean ground(String before, String after) { if (!before.equals(after)) return true; STUCK.add(before); return false; }

    // ---- kisten en recepten
    /** Een item zonder enchants en zonder eigen naam: alleen dat gaat op als materiaal (recept, smelter, brandstof). */
    /** Gewoon te gebruiken als grondstof: geen enchants, geen eigen naam, en geen shulker met inhoud (26-12: een shulker met 1719
     * iron blocks van timon werd wit geverfd als "lege shulker voor white_shulker_box"). */
    static boolean plain(ItemStack s) { return !enchanted(s) && !s.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME) && !filled(s); }
    static boolean filled(ItemStack s) { var ct = s.get(net.minecraft.core.component.DataComponents.CONTAINER); return ct != null && ct.nonEmptyItems().iterator().hasNext(); }
    static boolean enchanted(ItemStack s) { return s.isEnchanted() || s.is(Items.ENCHANTED_BOOK); }
    /** Mag dit uit een kist? Iets met enchants alleen als de taak daar zelf om vraagt (jouw "pak", of je eigen gear terug). */
    static boolean fromChest(boolean enchanted, boolean asked) { return !enchanted || asked; }
    /** Voor het log en het kistgeheugen: "diamond_shovel [unbreaking 3]". */
    static String text(ItemStack s) { return Workbench.id(s).replace("minecraft:", "") + " [" + Stations.enchants(s) + "]"; }
    /** Hoeveel van dit item in een kist enchants hebben, volgens de onthouden lijst. */
    static int enchantedIn(List<String> list, String id, boolean shulker) {
        if (list == null) return 0;
        String start = (shulker ? "@" : "") + id.replace("minecraft:", "") + " ["; int n = 0;
        for (var x : list) if (x.startsWith(start)) n++;
        return n;
    }
}
