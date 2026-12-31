package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.*;

/** Een set gear maken (timon 23-12, en 24-12: "ik wil het aan mijn bot vragen, binnen 2 uur"). In drie ronden, zodat hij
 * niet per stuk heen en weer reist: eerst elk stuk halen of craften en enchanten, dan alle books in één keer kopen (Mending
 * en wat nog mist), dan alles op het anvil. Geen Fire Aspect op het zwaard (timon: "dat wil ik ook niet"). Lukt iets een paar
 * keer niet, dan slaat hij alleen dat over. Netherite stukken tellen ook als klaar. */
final class Gear implements Skills.Task {
    static final List<String> PIECES = List.of("minecraft:diamond_helmet", "minecraft:diamond_chestplate", "minecraft:diamond_leggings",
        "minecraft:diamond_boots", "minecraft:diamond_sword", "minecraft:diamond_pickaxe", "minecraft:diamond_pickaxe",
        "minecraft:diamond_axe", "minecraft:diamond_shovel");
    static final String MENDING = "minecraft:mending";
    /** Ongeveer wat een enchanted book kost (gezien: Mending 18, Unbreaking 3 ongeveer 16). */
    static final int BOOK_PRICE = 20;
    private final Brain b; private final List<String> pieces; private final java.util.function.Predicate<ItemStack> only;
    private Skills.Task sub; private String subKey = "";
    private final Map<String, Integer> fails = new HashMap<>();
    private final Set<Integer> skip = new HashSet<>(); private int cur = -1;
    private final List<String> skipped = new ArrayList<>();
    /** Alleen Fortune op de ene en Silk Touch op de andere pickaxe: met books, zonder eerst te enchanten op de table. */
    boolean picks;
    private boolean worn; private final boolean wear; private final long until;
    /** only: alleen deze stukken (wat ik in deze opdracht zelf maakte). wear: aan het eind aantrekken. until: na dit tijdstip
     * koop ik geen books meer. */
    Gear(Brain b, List<String> pieces, java.util.function.Predicate<ItemStack> only, boolean wear, long until) { this.wear = wear; this.until = until; this.b = b; this.pieces = pieces; this.only = only; }
    public String titel() { return "Gear maken" + (cur >= 0 && cur < pieces.size() ? " (" + nice(pieces.get(cur)) + ")" : "") + (sub != null ? ": " + sub.titel() : ""); }
    public String doing() { return sub != null ? sub.doing() : "volgende stap kiezen"; }
    public void reset() { if (sub != null) sub.reset(); }
    @Override public boolean unstick(String why) { return sub != null && sub.unstick(why); }
        @Override public int gained(Minecraft c) { return sub == null ? -1 : sub.gained(c); }

    static String id(ItemStack s) { return Brain.itemId(s); }
    /** Het diamond-stuk waar dit bij hoort: een netherite helmet telt als een (al opgewaardeerde) diamond helmet. */
    static String base(String id) { return id.replace("minecraft:netherite_", "minecraft:diamond_"); }
    static String nice(String id) { return id.replace("minecraft:", "").replace("diamond_", "").replace("netherite_", "").replace('_', ' '); }
    /** Klaar: geënchant en met Mending, en (zwaard) zonder Fire Aspect. */
    static boolean ready(ItemStack s) { return s.isEnchanted() && Skills.mending(s) && !bad(s); }
    static boolean bad(ItemStack s) { return bad(Stations.enchantsOf(s)); }
    /** Nooit op de gear: Fire Aspect en Knockback (timon 23-12 en 24-12) en curses. Thorns vroeg hij niet en kost durability. */
    static final Set<String> NEVER = Set.of("minecraft:fire_aspect", "minecraft:knockback", "minecraft:thorns", "minecraft:binding_curse", "minecraft:vanishing_curse");
    static boolean bad(Map<String, Integer> have) { for (var n : NEVER) if (have.containsKey(n) && !wished(n)) return true; return false; }
    /** Mag door de grindstone om opnieuw te enchanten: nooit een stuk dat al netherite is of Mending heeft. */
    static boolean reroll(ItemStack s) { return Owned.grindable(Stations.enchantsOf(s)) && !id(s).contains("netherite") && !Skills.mending(s); }
    /** Er zit iets op dat een gewenste enchant blokkeert (Fire Protection op een chestplate, Smite op een sword). Zolang er
     * nog geen Mending op zit: grindstone en opnieuw. */
    static boolean poor(ItemStack s) { return !id(s).contains("netherite") && s.isEnchanted() && !Skills.mending(s) && blocked(kind(s), Stations.enchantsOf(s)); }
    static boolean blocked(String kind, Map<String, Integer> have) {
        for (var w : want("minecraft:diamond_" + kind)) if (!have.containsKey((String) w[0]) && Books.conflicts(have, (String) w[0])) return true;
        return false;
    }
    static String kind(ItemStack s) { return nice(id(s)); }
    /** Hoeveel van de gewenste levels erop zitten; het beste stuk van een soort is het stuk waar ik mee verder ga. */
    static int value(String kind, Map<String, Integer> have) {
        int v = 0;
        for (var w : want("minecraft:diamond_" + kind)) v += 10 * Math.min((Integer) w[1], have.getOrDefault((String) w[0], 0));
        for (var e : List.of("minecraft:fortune", "minecraft:silk_touch")) if (kind.equals("pickaxe") && have.containsKey(e)) v += 25;
        return v;
    }
    /** Wat er van de gevraagde enchants nog mist, zonder Mending. timon 24-12: altijd allemaal, anders is een stuk niet klaar. */
    static List<String> lacks(String kind, Map<String, Integer> have) {
        var out = new ArrayList<String>();
        for (var w : want("minecraft:diamond_" + kind)) if (have.getOrDefault((String) w[0], 0) < (Integer) w[1]) out.add(((String) w[0]).replace("minecraft:", "").replace('_', ' ') + " " + w[1]);
        return out;
    }
    static List<String> lacks(ItemStack s) { return lacks(kind(s), Stations.enchantsOf(s)); }
    /** Te vaak op het anvil geweest om nog af te komen: dan maak ik een nieuw stuk. */
    static boolean hopeless(ItemStack s) { return WANT.containsKey(id(s)) && s.isEnchanted() && (penalty(s) >= FULL && !lacks(s).isEmpty() || penalty(s) > FULL && !mendingOk(s)); }
    /** Maakt dit reservestuk minstens één gevraagde enchant helemaal af? */
    static boolean completes(Map<String, Integer> have, Map<String, Integer> add, Map<String, Integer> need) {
        for (var e : need.entrySet()) { int cur = have.getOrDefault(e.getKey(), 0), lv = add.getOrDefault(e.getKey(), 0); if (lv > 0 && (lv == cur ? cur + 1 : lv) >= e.getValue()) return true; }
        return false;
    }
    /** Wat ik nooit van een reservestuk op het echte stuk wil krijgen. */
    static final Set<String> UNWANTED = Set.of("minecraft:fire_aspect", "minecraft:knockback", "minecraft:thorns", "minecraft:binding_curse", "minecraft:vanishing_curse", "minecraft:fire_protection",
        "minecraft:blast_protection", "minecraft:projectile_protection", "minecraft:smite", "minecraft:bane_of_arthropods", "minecraft:frost_walker", "minecraft:silk_touch", "minecraft:fortune");
    /** Wat een reservestuk oplevert op het anvil: levels van enchants die nog missen (need), 0 = niets, -1 = er komt iets
     * ongewensts bij. Wat botst met wat er al op zit, slaat het anvil over. */
    static int donorGain(String kind, Map<String, Integer> have, Map<String, Integer> add, Map<String, Integer> need) {
        int g = 0;
        for (var e : add.entrySet()) {
            String n = e.getKey(); int cur = have.getOrDefault(n, 0), lv = e.getValue();
            if (!Books.applies(kind, n) || Books.conflicts(have, n)) continue;
            if (!need.containsKey(n)) { if (cur == 0 && UNWANTED.contains(n)) return -1; continue; }
            int res = Math.min(need.get(n), lv == cur ? cur + 1 : Math.max(cur, lv));
            g += Math.max(0, res - cur);
        }
        return g;
    }
    static boolean armor(String id) { return id.endsWith("_helmet") || id.endsWith("_chestplate") || id.endsWith("_leggings") || id.endsWith("_boots"); }
    /** Alles wat ik heb: inventaris en wat ik draag. */
    static List<ItemStack> all(Minecraft c) {
        var out = new ArrayList<ItemStack>();
        for (var s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty()) out.add(s);
        for (var slot : new net.minecraft.world.entity.EquipmentSlot[] { net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET, net.minecraft.world.entity.EquipmentSlot.OFFHAND }) {
            var s = c.player.getItemBySlot(slot); if (!s.isEmpty()) out.add(s);
        }
        return out;
    }
    /** De stukken waar deze opdracht over gaat: alles, of alleen wat bij deze opdracht hoort (ook als ik het draag). */
    /** Heeft deze pickaxe fortune of silk touch die een andere al heeft? */
    static boolean dubbel(Set<String> ench, List<Set<String>> andere) { for (var e : List.of("minecraft:fortune", "minecraft:silk_touch")) if (ench.contains(e)) for (var a : andere) if (a.contains(e)) return true; return false; }
    static List<ItemStack> mine(Minecraft c, java.util.function.Predicate<ItemStack> only) {
        if (only == null) { var a = all(c); a.removeIf(Gear::hopeless); return a; }
        var out = new ArrayList<ItemStack>();
        for (var s : all(c)) if (only.test(s) && !hopeless(s) && !opgebruikt(s)) out.add(s);
        return out;
    }
    /** Welk stuk hoort bij welke plek in de lijst (twee pickaxes: twee verschillende), null = heb ik niet. Beste eerst. */
    static ItemStack[] assign(Minecraft c, List<String> pieces, java.util.function.Predicate<ItemStack> only) {
        var out = new ItemStack[pieces.size()]; var left = mine(c, only);
        left.sort(Comparator.comparingInt((ItemStack s) -> (id(s).contains("netherite") ? 1000 : 0) + (Skills.mending(s) ? 500 : 0) + (bad(s) ? -100 : 0) + value(kind(s), Stations.enchantsOf(s)) + (s.isEnchanted() ? 1 : 0)).reversed());
        for (int k = 0; k < out.length; k++) for (var it = left.iterator(); it.hasNext(); ) { var s = it.next(); if (base(id(s)).equals(pieces.get(k))) { out[k] = s; it.remove(); break; } }
        return out;
    }
    int count(Minecraft c, String item) { return Skills.count(c, Skills.item(item)); }

    /** Hoe vaak een stap mag mislukken voordat ik hem oversla. */
    static int maxFails(String key) { return key.equals("levels halen") || key.equals("bijkomen") ? 8 : 3; }
    private int f(String key) { return fails.getOrDefault(key, 0); }

    private boolean fresh = true;
    public Skills.Status tick(Minecraft c, Hands h) {
        if (fresh) { fresh = false; tooPoor = false; }
        if (sub != null) {
            var s = sub.tick(c, h);
            if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG && subKey.isEmpty()) return s;
            sub = null;
            if (s.state() != Skills.State.KLAAR) {
                int f = fails.merge(subKey, 1, Integer::sum);
                if (subKey.startsWith("koop ") && s.info().contains("Geen librarian")) fails.merge(subKey, 2, Integer::sum);
                Log.d("GEAR", "stap " + subKey + " lukte niet (" + f + "x): " + s.info());
                // Een stap van één stuk: alleen dat stuk overslaan. Wat voor alle stukken geldt, telt gewoon door.
                if (cur >= 0 && f >= maxFails(subKey)) {
                    b.sayGear("Bij de " + nice(pieces.get(cur)) + " lukte '" + subKey + "' niet (" + s.info() + "); ik ga door met de rest.");
                    skipped.add(nice(pieces.get(cur)) + " (" + subKey + ")"); skip.add(cur); fails.remove(subKey);
                }
            } else { if (subKey.equals("levels halen")) fails.remove(subKey); if (!s.info().isBlank()) Log.d("GEAR", s.info()); }
            return Skills.Status.BUSY;
        }
        if (c.gui.screen() != null && !(c.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)) { Hands.closeScreen(c); return Skills.Status.BUSY; }
        cur = -1;
        if (prep < 100 && prep(c) != null) return Skills.Status.BUSY;
        var got = assign(c, pieces, only);
        // Ronde 1: elk stuk halen, zo nodig ontdoen van foute enchants, en enchanten op de table.
        for (int k = 0; k < got.length; k++) {
            if (skip.contains(k)) continue;
            var s = got[k]; if (picks && s != null) continue;
            if (s != null && s.isEnchanted() && !(bad(s) && reroll(s)) && !(poor(s) && f("opnieuw " + k) < 5 && f("grindstone") < 2)) continue;
            cur = k; stage1(c, k, s); return Skills.Status.BUSY;
        }
        cur = -1;
        // timon 24-12: "alle enchants via de enchantment table, met de grindstone steeds rerollen, combinen met de anvil, en
        // Mending na alle enchants". Eerst reservestukken, dan de books die nog missen, dan zo nodig nog meer reservestukken.
        if ((!picks || shopped && hisBooks > 0) && donors(c, shopped ? 8 : 3)) return Skills.Status.BUSY;
        if (!shopped) { if (shop(c)) return Skills.Status.BUSY; shopped = true; return Skills.Status.BUSY; }
        if (books(c, false)) return Skills.Status.BUSY;
        if (lastBooks(c)) return Skills.Status.BUSY;
        if (books(c, true)) return Skills.Status.BUSY; // Mending als laatste
        if (Stations.find(c, "minecraft:grindstone", 24) != null && grindBooks(c)) return Skills.Status.BUSY; // ik sta er toch
        if (wear && !worn) { worn = true; start("aantrekken", new Wear()); return Skills.Status.BUSY; }
        var sb = new StringBuilder("Enchanten klaar:");
        for (var s : assign(c, pieces, only)) if (s != null) sb.append(" ").append(nice(id(s))).append(" [").append(Stations.enchants(s)).append("]");
        for (var e : extras(c)) skipped.add(e.key().substring(6));
        if (!skipped.isEmpty()) sb.append(". Niet gelukt: ").append(String.join(", ", new LinkedHashSet<>(skipped)));
        return Skills.Status.done(sb.toString());
    }
    private void stage1(Minecraft c, int k, ItemStack work) {
        final String piece = pieces.get(k), nice = nice(piece);
        if (work == null) {
            // Altijd zelf craften, nooit een stuk uit een kist: dat is van timon. Blijft het na een paar keer weg, dan ligt er een
            // gelijk stuk van hem bij en weet ik niet welk van mij is: overslaan.
            if (fails.merge("maken " + k, 1, Integer::sum) > 3) {
                b.sayGear("De " + nice + " sla ik over: ik kan mijn stuk niet van een ander onderscheiden of het maken lukt niet.");
                skipped.add(nice + " (maken)"); skip.add(k); return;
            }
            start("craften", b.makeTask(c, new Plan.Maak(piece.replace("minecraft:", ""), 1))); return;
        }
        final String have = id(work), sig = Stations.enchants(work);
        java.util.function.Predicate<ItemStack> same = s -> id(s).equals(have) && Stations.enchants(s).equals(sig) && (only == null || only.test(s));
        if (bad(work) && reroll(work) || poor(work)) {
            if (unwear(c, work)) return;
            if (bad(work) && fails.merge("grind " + k, 1, Integer::sum) > 6) {
                b.sayGear("De " + nice + " bleef na 6 keer grinden foute enchants krijgen; ik stop ermee."); skipped.add(nice + " (grindstone)"); skip.add(k); return;
            }
            if (!bad(work)) { fails.merge("opnieuw " + k, 1, Integer::sum); Log.d("GEAR", nice + " heeft [" + sig + "], geen Protection: opnieuw enchanten"); }
            start("grindstone", new Skills.Seq(List.of(nearXp(c), new Stations.Grind(same, nice)))); return;
        }
        if (count(c, "minecraft:lapis_lazuli") < 3) { var t = b.stockTask(c, "minecraft:lapis_lazuli", 64); if (t == null) t = b.mineTask("minecraft:lapis_lazuli", 32); start("lapis halen", t != null ? t : Skills.failing("Ik ken geen kist met lapis lazuli.")); return; }
        // Elk stuk kost 3 levels en moet er 30 hebben. Een paar extra levels scheelt een ronde, veel extra kost juist tijd.
        if (c.player.experienceLevel < 30) { int todo = 0; for (var s : assign(c, pieces, only)) if (s == null || !s.isEnchanted()) todo++; toFarm(c, 30 + 3 * Math.min(2, Math.max(0, todo - 1))); return; }
        if (unwear(c, work)) return;
        start("enchanten", new Skills.Seq(List.of(nearXp(c), new Stations.Enchant(s -> !s.isEnchanted() && same.test(s), nice))));
    }
    /** Een enchant die nog op een stuk moet, met een book van de librarians. Eén pickaxe krijgt Fortune, de andere Silk Touch. */
    record Extra(ItemStack stack, String ench, int lv) { String key() { return "extra " + nice(id(stack)) + " " + ench.replace("minecraft:", "") + " " + lv; } }
    /** Eén stuk met enchants naar keuze ("diamond shovel met silk touch, efficiency 5"): geldt alleen zolang die opdracht loopt. */
    static volatile Map<String, List<Object[]>> wish;
    static List<Object[]> want(String piece) {
        var w = wish; if (w != null && Owned.active() && w.containsKey(piece)) return w.get(piece);
        return WANT.getOrDefault(piece, List.of());
    }
    /** Je vroeg om een stuk zonder Mending. */
    static volatile boolean zonderMending;
    static boolean mendingOk(ItemStack s) { return Skills.mending(s) || zonderMending && wish != null && Owned.active(); }
    /** Een bijna versleten stuk zonder Mending is niet het stuk waar je om vroeg (31-12: de oude pickaxe telde als de nieuwe). */
    private static boolean opgebruikt(ItemStack s) { return zonderMending && wish != null && !Skills.mending(s) && s.isDamageableItem() && Skills.worn(s.getMaxDamage(), s.getDamageValue()); }
    static void wish(String piece, Map<String, Integer> enchants) {
        if (piece == null || enchants == null) { wish = null; zonderMending = false; return; }
        zonderMending = !enchants.containsKey(MENDING);
        var l = new ArrayList<Object[]>(); enchants.forEach((k, v) -> { if (!k.equals(MENDING)) l.add(new Object[] { k, v }); });
        wish = Map.of(piece, l);
    }
    private static boolean wished(String ench) { var w = wish; if (w == null || !Owned.active()) return false; for (var l : w.values()) for (var x : l) if (x[0].equals(ench)) return true; return false; }
    static final Map<String, List<Object[]>> WANT = Map.of(
        "minecraft:diamond_helmet", List.<Object[]>of(new Object[] { "minecraft:protection", 4 }, new Object[] { "minecraft:respiration", 3 }, new Object[] { "minecraft:aqua_affinity", 1 }, new Object[] { "minecraft:unbreaking", 3 }),
        "minecraft:diamond_chestplate", List.<Object[]>of(new Object[] { "minecraft:protection", 4 }, new Object[] { "minecraft:unbreaking", 3 }),
        "minecraft:diamond_leggings", List.<Object[]>of(new Object[] { "minecraft:protection", 4 }, new Object[] { "minecraft:unbreaking", 3 }),
        "minecraft:diamond_boots", List.<Object[]>of(new Object[] { "minecraft:protection", 4 }, new Object[] { "minecraft:feather_falling", 4 }, new Object[] { "minecraft:depth_strider", 3 }, new Object[] { "minecraft:unbreaking", 3 }),
        "minecraft:diamond_sword", List.<Object[]>of(new Object[] { "minecraft:sharpness", 5 }, new Object[] { "minecraft:looting", 3 }, new Object[] { "minecraft:sweeping_edge", 3 }, new Object[] { "minecraft:unbreaking", 3 }),
        "minecraft:diamond_pickaxe", List.<Object[]>of(new Object[] { "minecraft:efficiency", 5 }, new Object[] { "minecraft:unbreaking", 3 }),
        "minecraft:diamond_shovel", List.<Object[]>of(new Object[] { "minecraft:efficiency", 5 }, new Object[] { "minecraft:unbreaking", 3 }),
        "minecraft:diamond_axe", List.<Object[]>of(new Object[] { "minecraft:efficiency", 5 }, new Object[] { "minecraft:unbreaking", 3 }));
    /** Belangrijkste eerst, voor als er te weinig emeralds zijn. Mending vooraan: die geeft de table nooit. */
    static final List<String> PRIO = List.of(MENDING, "minecraft:protection", "minecraft:sharpness", "minecraft:feather_falling", "minecraft:looting", "minecraft:fortune", "minecraft:efficiency", "minecraft:unbreaking",
        "minecraft:silk_touch", "minecraft:respiration", "minecraft:sweeping_edge", "minecraft:depth_strider", "minecraft:aqua_affinity");
    /** Boven deze anvil-straf komt er niets meer bij behalve Mending: nog een beurt en het stuk is te duur (40 levels). */
    static final int FULL = 31;
    private static int penalty(ItemStack s) { return s.getOrDefault(net.minecraft.core.component.DataComponents.REPAIR_COST, 0); }
    static int price(String ench, int lv) { int seen = Stations.Trade.seenPrice(ench, lv); return seen > 0 ? seen : lv >= 5 ? 64 : BOOK_PRICE; }
    private boolean shopped;
    private final Set<String> extraSkip = new HashSet<>(), noBuy = new HashSet<>();
    List<Extra> extras(Minecraft c) {
        var out = new ArrayList<Extra>(); var picks = new ArrayList<ItemStack>();
        for (var s : assign(c, pieces, only)) {
            if (s == null || !this.picks && (!s.isEnchanted() || bad(s) && reroll(s))) continue;
            String kind = base(id(s));
            if (kind.equals("minecraft:diamond_pickaxe")) picks.add(s);
            if (this.picks) continue;
            if (!mendingOk(s) && penalty(s) <= FULL) out.add(new Extra(s, MENDING, 1));
            if (penalty(s) >= FULL) continue;
            for (var w : want(kind)) {
                String e = (String) w[0];
                if (Stations.level(s, e) < (Integer) w[1] && !Books.conflicts(Stations.enchantsOf(s), e)) out.add(new Extra(s, e, bookLevel(e, (Integer) w[1])));
            }
        }
        if (picks.size() >= 2) {
            boolean fort = picks.stream().anyMatch(p -> Stations.level(p, "minecraft:fortune") > 0), silk = picks.stream().anyMatch(p -> Stations.level(p, "minecraft:silk_touch") > 0);
            for (var p : picks) {
                if (Stations.level(p, "minecraft:fortune") > 0 || Stations.level(p, "minecraft:silk_touch") > 0) continue;
                var e = !fort ? new Extra(p, "minecraft:fortune", 3) : !silk ? new Extra(p, "minecraft:silk_touch", 1) : null;
                if (e == null) continue;
                if (e.ench().endsWith("fortune")) fort = true; else silk = true;
                out.add(e);
            }
        }
        out.removeIf(e -> extraSkip.contains(e.key()));
        out.sort(Comparator.comparingInt(e -> { int k = PRIO.indexOf(e.ench()); return k < 0 ? 99 : k; }));
        return out;
    }
    private int bookCount(Minecraft c, String ench, int lv) { return Skills.count(c, s -> s.is(Items.ENCHANTED_BOOK) && Stations.level(s, ench) >= lv && Owned.owns(c, s)); }
    /** Welk book ik zoek: het hoogste level, of als dat niet te koop is één lager (twee keer Sweeping Edge 2 wordt 3). */
    private int bookLevel(String ench, int full) { return full > 1 && noBuy.contains(ench + "#" + full) && !noBuy.contains(ench + "#" + (full - 1)) ? full - 1 : full; }
    /** De reservestukken: diamond stukken van deze soort die niet het beste stuk zijn, zonder Mending. */
    private List<ItemStack> spares(Minecraft c, String piece) {
        var used = assign(c, pieces, only); var out = new ArrayList<ItemStack>();
        for (var s : mine(c, only)) if (id(s).equals(piece) && !Skills.mending(s) && Arrays.stream(used).noneMatch(u -> u == s)) out.add(s);
        return out;
    }
    private final int[] rolls = new int[16];
    /** Rondes met reservestukken: enchanten op de table, wat iets oplevert op het anvil bij het echte stuk, de rest in de
     * grindstone en opnieuw. Geeft true als er een stap begon. */
    private boolean donors(Minecraft c, int cap) {
        if (System.currentTimeMillis() > until - 50 * 60_000L && until != Long.MAX_VALUE) return false;
        var main = assign(c, pieces, only); var missing = extras(c);
        ItemStack plain = null, dull = null; int plainK = -1, dullK = -1, plains = 0; var seen = Collections.newSetFromMap(new IdentityHashMap<ItemStack, Boolean>());
        for (int k = 0; k < main.length; k++) {
            var m = main[k];
            if (m == null || skip.contains(k) || !id(m).equals(pieces.get(k))) continue;
            var need = new HashMap<String, Integer>();
            for (var e : missing) if (e.stack() == m && !e.ench().equals(MENDING) && bookCount(c, e.ench(), e.lv()) == 0) need.put(e.ench(), fullLevel(e));
            if (need.isEmpty()) continue;
            for (var d : spares(c, pieces.get(k))) {
                if (!seen.add(d)) continue;
                if (!d.isEnchanted()) { if (rolls[k] < cap) { plains++; if (plain == null) { plain = d; plainK = k; } } continue; }
                final String ms = Stations.enchants(m), ds = Stations.enchants(d), p = pieces.get(k); String key = "combineren " + nice(p) + " [" + ms + "] + [" + ds + "]";
                if (donorGain(kind(m), Stations.enchantsOf(m), Stations.enchantsOf(d), need) > 0 && f(key) < 2
                    // Elke anvil-beurt maakt de volgende duurder: later alleen nog voor een enchant die er helemaal mee af is.
                    && (penalty(m) < 3 && !picks || completes(Stations.enchantsOf(m), Stations.enchantsOf(d), need))) {
                    int lv = Math.min(39, penalty(m) + penalty(d) + 16);
                    if (c.player.experienceLevel < lv) { if (f("levels halen") < 8) { toFarm(c, Math.max(30, lv)); return true; } return false; }
                    if (unwear(c, m)) return true;
                    start(key, new Skills.Seq(List.of(nearAnvil(c), new Stations.Anvil(s -> id(s).equals(p) && Stations.enchants(s).equals(ms) && mayUse(s), s -> id(s).equals(p) && Stations.enchants(s).equals(ds) && mayUse(s), nice(p) + " + reserve [" + ds + "]"))));
                    return true;
                }
                if (dull == null && rolls[k] < cap && reroll(d)) { dull = d; dullK = k; }
            }
        }
        // Grindstone en table staan naast elkaar: eerst alles schoon, dan alles opnieuw.
        if (dull != null && f("reserve schoonmaken") < 3) {
            final String p = id(dull), ds = Stations.enchants(dull);
            if (Resources.Toss.free(c) == 0 && unwear(c, dull)) return true;
            start("reserve schoonmaken", new Skills.Seq(List.of(nearXp(c), new Stations.Grind(s -> id(s).equals(p) && Stations.enchants(s).equals(ds) && mayUse(s), nice(p) + " (reserve)"))));
            return true;
        }
        if (plain == null || f("reserve enchanten") >= 3) return false;
        if (count(c, "minecraft:lapis_lazuli") < 3) {
            if (f("reserve lapis") >= 2) return false;
            fails.merge("reserve lapis", 1, Integer::sum);
            var t = b.stockTask(c, "minecraft:lapis_lazuli", 64); if (t == null) t = b.mineTask("minecraft:lapis_lazuli", 48);
            if (t == null) return false;
            start("lapis halen", new Skills.Optional(t, "Lapis halen")); return true;
        }
        if (c.player.experienceLevel < 30) { if (f("levels halen") >= 8) return false; toFarm(c, 30 + 3 * Math.min(2, plains - 1)); return true; }
        if (Resources.Toss.free(c) == 0 && unwear(c, plain)) return true;
        final String p = id(plain); final int pk = plainK;
        start("reserve enchanten", new Skills.Seq(List.of(nearXp(c), new Stations.Enchant(s -> !s.isEnchanted() && id(s).equals(p) && mayUse(s), nice(p) + " (reserve)"), new Skills.Later("Tellen", () -> { rolls[pk]++; return new Skills.Wait(0); }))));
        return true;
    }
    private boolean mayUse(ItemStack s) { return only == null || only.test(s); }
    /** Het gewenste eindlevel van deze enchant (het book kan één level lager zijn). */
    private static int fullLevel(Extra e) {
        for (var w : want(base(id(e.stack())))) if (w[0].equals(e.ench())) return (Integer) w[1];
        return e.lv();
    }
    /** Een anvil vlakbij (bv. in de hal) is ook goed; anders naar die bij de xp farm. */
    private Skills.Task nearAnvil(Minecraft c) {
        for (var a : List.of("minecraft:anvil", "minecraft:chipped_anvil", "minecraft:damaged_anvil")) if (Stations.find(c, a, 24) != null) return new Skills.Wait(0);
        return nearXp(c);
    }
    /** Alle books die nog missen in één keer kopen bij de librarians (gezien: per book heen en weer, 2 minuten per stuk). */
    /** Kwam ik in de laatste ronde emeralds tekort (en dus niet: niemand verkoopt het)? Dan heeft wachten op de villagers zin. */
    static volatile boolean tooPoor;
    private boolean shop(Minecraft c) {
        boolean late = System.currentTimeMillis() > until;
        var list = extras(c);
        // Mending eerst: die geeft de table nooit, en zonder Mending gaat een stuk niet naar netherite.
        list.sort(Comparator.comparing((Extra e) -> !e.ench().equals(MENDING)));
        if (late) list.removeIf(e -> !e.ench().equals(MENDING));
        var groups = new LinkedHashMap<String, Integer>();
        // Eén level lager dan gewenst: twee books, die samen het hoogste level geven.
        for (var e : list) groups.merge(e.ench() + "#" + e.lv(), e.lv() < fullLevel(e) && Stations.level(e.stack(), e.ench()) < e.lv() ? 2 : 1, Integer::sum);
        int buy = 0, cost = 0;
        for (var g : groups.entrySet()) if (!noBuy.contains(g.getKey())) { var k = g.getKey().split("#"); int lv = Integer.parseInt(k[1]), n = Math.max(0, g.getValue() - bookCount(c, k[0], lv)); buy += n; cost += n * price(k[0], lv); }
        if (buy == 0) return false;
        // Vóór de reis naar de hal: levels voor de anvil-beurten, emeralds, books en een leeg vak per book. De inventaris zit
        // vol vulsel van de xp farm.
        int lv0 = Math.min(32, 4 * list.size() + 8);
        if (c.player.experienceLevel < lv0 && f("levels vooraf") == 0) { fails.merge("levels vooraf", 1, Integer::sum); toFarm(c, lv0); return true; }
        // Eerst plek in de inventory (gezien: vol, dus uit geen enkele kist kwam een emerald of iron ingot).
        int room = Math.min(buy + 5, 14);
        if (Resources.Toss.free(c) < room && f("ruimte") < 2) {
            fails.merge("ruimte", 1, Integer::sum);
            var seq = new ArrayList<Skills.Task>(); var home = b.home();
            if (Resources.Toss.stacks(c, s -> junk(s) && !id(s).contains("prismarine_")) > 1) seq.add(new Skills.Optional(new Resources.Toss(room, s -> junk(s) && !id(s).contains("prismarine_")), "Puin weggooien"));
            if (home != null && c.player.blockPosition().distSqr(home) > 60 * 60) seq.add(new Skills.Optional(Skills.travel(c, home, "je base"), "Naar de base"));
            seq.add(new Skills.Later("Wegleggen wat ik niet nodig heb", () -> { var mc = Minecraft.getInstance(); return Resources.Toss.free(mc) >= room ? new Skills.Wait(0) : new Skills.Optional(b.storeTask(mc, Gear::spareStuff), "Wegleggen wat ik niet nodig heb"); }));
            start("ruimte maken", new Skills.Seq(seq)); return true;
        }
        // Eerst mijn eigen opslag: passende books, en overbodige om er gewone books van te maken (timon 24-12).
        if (f("eigen books") == 0) {
            fails.merge("eigen books", 1, Integer::sum);
            var seq = new ArrayList<Skills.Task>(); final int most = buy;
            for (var at : OwnStore.boxes(b, c)) if (seq.size() < OwnStore.WANT) { var ch = Memory.current.chestAt(b.dim(), at.getX(), at.getY(), at.getZ()); if (ch != null && ch.items().getOrDefault("minecraft:enchanted_book", 0) > 0)
                seq.add(OwnStore.books(at, () -> { var miss = missingBooks(Minecraft.getInstance()); return miss.isEmpty() ? null : s -> fits(s, miss) || surplus(s, miss); }, 2 * most, "Books uit mijn eigen opslag")); }
            if (!seq.isEmpty()) { start("eigen books", new Skills.Seq(seq)); return true; }
        }
        if (count(c, "minecraft:book") < buy && grindBooks(c)) return true;
        int plain = Math.max(0, buy - count(c, "minecraft:book") - b.known("minecraft:book")), shelves = (plain + 2) / 3;
        cost += shelves * SHELF_PRICE;
        if (count(c, "minecraft:emerald") < cost && f("emeralds") < 2) { var t = b.emeraldsTask(c, cost); fails.merge("emeralds", t == null ? 2 : 1, Integer::sum); if (t != null) { start("emeralds halen", t); return true; } }
        if (count(c, "minecraft:book") < buy && f("books halen") < 2) { var t = b.fetchTask(c, "minecraft:book", buy - count(c, "minecraft:book")); fails.merge("books halen", 1, Integer::sum); if (t != null) { start("books halen", t); return true; } }
        // Een librarian verkoopt bookshelves; neerzetten en breken geeft 3 books per stuk. Sneller dan sugar cane en leather zoeken.
        if (count(c, "minecraft:book") < buy && f("bookshelves") < 2 && count(c, "minecraft:emerald") >= SHELF_PRICE) { fails.merge("bookshelves", 1, Integer::sum); start("bookshelves", new Skills.Optional(shelves(b, c, (buy - count(c, "minecraft:book") + 2) / 3), "Bookshelves kopen")); return true; }
        // Geen kist met books bekend: zelf maken (3 paper en 1 leather).
        if (count(c, "minecraft:book") < buy && f("books maken") < 1) { fails.merge("books maken", 1, Integer::sum); start("books maken", new Skills.Optional(b.makeTask(c, new Plan.Maak("book", buy - count(c, "minecraft:book"))), "Books maken")); return true; }
        for (var g : groups.entrySet()) {
            String ench = g.getKey().split("#")[0]; int lv = Integer.parseInt(g.getKey().split("#")[1]);
            int miss = g.getValue() - bookCount(c, ench, lv);
            if (miss <= 0 || noBuy.contains(g.getKey())) continue;
            String gkey = "koop " + ench.replace("minecraft:", "") + " " + lv;
            // Geen book of te weinig emeralds: dan komt deze enchant van een reservestuk.
            if (f(gkey) >= 2 || count(c, "minecraft:book") == 0 || count(c, "minecraft:emerald") < (Stations.Trade.seenPrice(ench, lv) > 0 ? price(ench, lv) : price(ench, lv) / 2)) { if (f(gkey) < 2 && count(c, "minecraft:book") > 0) tooPoor = true; noBuy.add(g.getKey()); Log.d("GEAR", gkey + ": niet te koop (" + count(c, "minecraft:emerald") + " emeralds, " + count(c, "minecraft:book") + " books)"); return true; }
            start(gkey, new Stations.Trade(ench, lv, miss, b.placeLike("villager", "librarian", "trading", "handel")));
            return true;
        }
        return false;
    }
    /** Wat een librarian ongeveer vraagt voor een bookshelf. */
    static final int SHELF_PRICE = 9;
    /** Bookshelves kopen, neerzetten en breken. */
    static Skills.Task shelves(Brain b, Minecraft c, int n) {
        String shelf = "minecraft:bookshelf"; int had = Skills.count(c, Skills.item(shelf));
        var seq = new ArrayList<Skills.Task>();
        seq.add(new Skills.Optional(Stations.Trade.item(shelf, n, b.placeLike("villager", "librarian", "trading", "handel")), "Bookshelves kopen"));
        for (int k = 0; k < n; k++) seq.add(new Skills.Later("Bookshelf uit elkaar", () -> {
            var mc = Minecraft.getInstance();
            if (Skills.count(mc, Skills.item(shelf)) <= had) return new Skills.Wait(0);
            var at = Skills.freeSpot(mc); if (at == null) return Skills.failing("Geen vrije plek voor een bookshelf.");
            return new Skills.Seq(List.of(new Skills.PlaceAt(at, Skills.item(shelf), "bookshelf"), new Skills.Later("Bookshelf breken", () -> {
                var q = Skills.PlaceAt.MOVED.getOrDefault(at, at);
                return new Skills.Mine(List.of(q), s -> World.id(s).equals(shelf), "Bookshelf breken", new net.minecraft.world.phys.AABB(q).inflate(2));
            })));
        }));
        return new Skills.Seq(seq);
    }
    private List<Extra> missingBooks(Minecraft c) { var miss = new ArrayList<Extra>(); for (var e : extras(c)) if (bookCount(c, e.ench(), e.lv()) == 0) miss.add(e); return miss; }
    /** Een book met iets dat nog mist en zonder iets dat ik niet wil. */
    private static boolean fits(ItemStack s, List<Extra> miss) {
        if (!s.is(Items.ENCHANTED_BOOK) || bad(Stations.enchantsOf(s))) return false;
        for (var e : miss) if (Stations.level(s, e.ench()) >= e.lv()) return true;
        return false;
    }
    /** Een book dat het bewaren waard is: een enchant die ik op gear zet, op het hoogste level of één eronder. */
    static boolean keepBook(Map<String, Integer> have) {
        for (var n : NEVER) if (have.containsKey(n)) return false;
        for (var e : have.entrySet()) {
            var wi = wish; if (wi != null && Owned.active()) for (var l : wi.values()) for (var w : l) if (w[0].equals(e.getKey()) && e.getValue() >= Math.max(1, (Integer) w[1] - 1)) return true;
            if (Set.of(MENDING, "minecraft:silk_touch", "minecraft:fortune").contains(e.getKey())) return true;
            for (var l : WANT.values()) for (var w : l) if (w[0].equals(e.getKey()) && e.getValue() >= Math.max(1, (Integer) w[1] - 1)) return true;
        }
        return false;
    }
    /** Mag door de grindstone voor een gewoon book: nergens goed voor. Een book met alleen een curse komt er niet schoon uit. */
    private static boolean surplus(ItemStack s, List<Extra> miss) { return s.is(Items.ENCHANTED_BOOK) && !fits(s, miss) && surplus(Stations.enchantsOf(s)); }
    static boolean surplus(Map<String, Integer> have) { for (var e : have.keySet()) if (Owned.curse(e)) return false; return !have.isEmpty() && !keepBook(have); }
    /** Overbodige eigen books in de grindstone: het gewone book gebruik ik opnieuw. */
    private boolean grindBooks(Minecraft c) {
        var miss = extras(c); if (f("books grinden") >= 3 || Skills.count(c, s -> surplus(s, miss) && Owned.owns(c, s)) == 0) return false;
        start("books grinden", new Skills.Seq(List.of(nearXp(c), new Stations.Grind(s -> surplus(s, miss), "overbodig book")))); return true;
    }
    private int hisBooks;
    /** Als eigen stukken en de librarians het niet opleverden: hooguit 3 passende books uit timons kisten ("hij mag wel boeken gebruiken"). */
    private boolean lastBooks(Minecraft c) {
        if (hisBooks++ > 0) return false;
        var miss = missingBooks(c); if (miss.isEmpty()) return false;
        var seq = new ArrayList<Skills.Task>(); final int had = Skills.count(c, OwnStore::book), max = Math.min(3, miss.size());
        for (var at : b.hisBooks(c)) if (seq.size() < 4) seq.add(new Skills.Later("Books uit je kisten", () -> {
            var mc = Minecraft.getInstance(); int left = max - (Skills.count(mc, OwnStore::book) - had);
            return left <= 0 ? new Skills.Wait(0) : OwnStore.books(at, () -> { var m = missingBooks(Minecraft.getInstance()); return m.isEmpty() ? null : s -> fits(s, m); }, left, "Books uit je kisten");
        }));
        if (seq.isEmpty()) return false;
        seq.add(new Skills.Later("Melden", () -> { int n = Skills.count(Minecraft.getInstance(), OwnStore::book) - had; if (n > 0) b.sayGear("Ik gebruik " + n + " van je eigen enchanted books, want die kon ik niet zelf maken of kopen."); return new Skills.Wait(0); }));
        start("books uit je kisten", new Skills.Seq(seq)); return true;
    }
    /** Mag even in een kist tijdens het maken van een set: alles behalve wat de set nodig heeft. */
    static boolean spareStuff(ItemStack s) {
        return !s.isDamageableItem() && !id(s).matches("minecraft:(diamond|lapis_lazuli|emerald|book|enchanted_book|bookshelf|iron_ingot|iron_block|gold_ingot|netherite_.*|ancient_debris|coal|charcoal|crafting_table|furnace|blast_furnace|flint_and_steel|stick)");
    }
    /** De gekochte books op het anvil. last: alleen Mending (als laatste, vlak voor netherite); anders al het andere. */
    private boolean books(Minecraft c, boolean last) {
        for (var ex : extras(c)) {
            final String ench = ex.ench(), key = ex.key(); final int lv = ex.lv();
            if (ench.equals(MENDING) != last || bookCount(c, ench, lv) == 0) continue;
            if (last && !lacks(ex.stack()).isEmpty()) continue; // Mending pas als al het andere erop zit
            if (f(key) >= 3) { extraSkip.add(key); skipped.add(key.substring(6)); return true; }
            final String piece = id(ex.stack()), sig = Stations.enchants(ex.stack());
            // De straf voor eerdere anvil-beurten telt mee.
            int need = Math.min(39, penalty(ex.stack()) + 8);
            if (c.player.experienceLevel < need && f("levels halen") < 8) { toFarm(c, Math.max(30, need)); return true; }
            if (unwear(c, ex.stack())) return true;
            start(key, new Skills.Seq(List.of(nearAnvil(c), new Stations.Anvil(s -> id(s).equals(piece) && Stations.enchants(s).equals(sig) && mayUse(s),
                s -> s.is(Items.ENCHANTED_BOOK) && Stations.level(s, ench) >= lv, nice(piece) + " + " + ench.replace("minecraft:", "") + " " + lv))));
            return true;
        }
        return false;
    }
    /** Naar de xp-farm voor levels, maar eerst armor aan (gezien 23-12: zonder armor van 20 naar 5 levens door de guardians). */
    private void toFarm(Minecraft c, int lv) {
        boolean bare = false;
        for (var st : c.player.getInventory().getNonEquipmentItems()) {
            if (st.isEmpty()) continue;
            var eq = c.player.getEquipmentSlotForItem(st);
            if (eq.isArmor() && c.player.getItemBySlot(eq).isEmpty()) bare = true;
        }
        if (bare && wear && f("aantrekken") < 2) { fails.merge("aantrekken", 1, Integer::sum); start("aantrekken", new Wear()); return; }
        if (c.player.getHealth() < 12) { start("bijkomen", new Skills.Wait(20)); return; }
        var t = b.levelsTask(c, lv);
        start("levels halen", t != null ? t : Skills.failing("Ik ken geen xp farm."));
    }
    /** Draag ik dit stuk? Dan eerst uittrekken (pas vlak voor de tafel, het anvil of de grindstone: die pakken alleen uit
     * de inventaris). Gezien 23-12: eerder uittrekken en dan voor de levels weer aantrekken liep eindeloos rond. */
    private boolean unwear(Minecraft c, ItemStack work) {
        // Het resultaat van tafel, anvil en grindstone moet ergens heen: minstens één vrij vak.
        if (Resources.Toss.free(c) == 0) {
            // Liefst in een kist vlakbij (de kist naast de tafel); weggooien raapt hij meteen weer op.
            var farm = b.xpFarm();
            var box = farm != null && c.player.blockPosition().distSqr(farm) < 16 * 16 ? b.chestNear(c, 10) : null; // alleen de kist bij de farm, niet die van je villagers
            if (box != null && f("rommel wegleggen") < 2) { fails.merge("rommel wegleggen", 1, Integer::sum); start("rommel wegleggen", new Skills.Chest(box, false, Gear::junk, 64 * 4, "Rommel in de kist leggen")); return true; }
            start("ruimte maken", new Unwear(null)); return true;
        }
        for (var sl : net.minecraft.world.entity.EquipmentSlot.values())
            if (sl.isArmor() && c.player.getItemBySlot(sl) == work) { start("uittrekken", new Unwear(sl)); return true; }
        return false;
    }
    private int prep;
    /** Eerst alles in één keer pakken (stukken, lapis, eten), dan de lege vakken vullen met dirt: anders raapt hij in de xp-farm
     * alle guardian drops op en zit zijn inventaris vol (timon 23-12). Geeft de gestarte taak, of null als klaar. */
    private Skills.Task prep(Minecraft c) {
        while (prep < 100) {
            int k = prep++;
            Skills.Task t = null; String key = null;
            var got = assign(c, pieces, only);
            boolean table = false; if (!picks) for (var s : got) if (s == null || !s.isEnchanted()) table = true;
            if (k >= 20 && k < 20 + pieces.size()) {
                // Zelf craften, met diamonds uit je kisten. Stukken uit een kist blijven liggen: die zijn van timon.
                if (got[k - 20] == null) { t = b.makeTask(c, new Plan.Maak(pieces.get(k - 20).replace("minecraft:", ""), 1)); key = "craften"; }
            } else if (k >= 30 && k < 30 + pieces.size()) {
                if (picks) continue; // geen reservestukken
                // Een reservestuk van elke soort, om te enchanten en op het anvil te combineren.
                String piece = pieces.get(k - 30); var m = got[k - 30]; int mains = 0, spare = spares(c, piece).size();
                for (int j = 0; j <= k - 30; j++) if (pieces.get(j).equals(piece)) mains++;
                if (m != null && id(m).equals(piece) && (!m.isEnchanted() || !lacks(m).isEmpty()) && spare < mains) {
                    if (count(c, GearSet.DIAMOND) + b.known(GearSet.DIAMOND) >= GearSet.diamonds(piece)) t = b.makeTask(c, new Plan.Maak(piece.replace("minecraft:", ""), 1));
                    key = "reserve maken";
                }
            } else if (k == 40) { int n = 64 - count(c, "minecraft:lapis_lazuli"); if (table && n > 32) { t = b.stockTask(c, "minecraft:lapis_lazuli", n); key = "lapis halen"; } }
            else if (k == 41) {
                if (Skills.count(c, Skills::food) < 16) for (var f : List.of("minecraft:cooked_porkchop", "minecraft:cooked_beef", "minecraft:golden_carrot", "minecraft:bread", "minecraft:baked_potato", "minecraft:cooked_mutton", "minecraft:cooked_chicken",
                        "minecraft:cooked_cod", "minecraft:cooked_salmon", "minecraft:pumpkin_pie", "minecraft:apple", "minecraft:carrot", "minecraft:potato", "minecraft:melon_slice", "minecraft:sweet_berries")) {
                    t = b.fetchTask(c, f, 32); if (t != null) { key = "eten halen"; break; }
                }
            } else if (k == 60 && table) {
                int free = Math.max(0, Resources.Toss.free(c) - 3); // drie vakken vrij voor wat er bij het enchanten bijkomt
                if (free > 0) for (var f : List.of("minecraft:dirt", "minecraft:cobblestone", "minecraft:netherrack", "minecraft:cobbled_deepslate")) {
                    t = OwnStore.fetch(b, c, f, free * 64); if (t != null) { key = "vakken vullen met " + f.replace("minecraft:", ""); break; } // nooit uit timons kisten (24-12: 68 dirt)
                }
            }
            if (t != null) { var tt = new Skills.Optional(t, key); start(key, tt); return tt; }
        }
        return null;
    }
    /** De enchantment table, grindstone en het anvil staan bij de xp-farm: daarheen als ik niet in de buurt ben. */
    private Skills.Task nearXp(Minecraft c) {
        var farm = b.xpFarm();
        if (farm == null || Stations.find(c, "minecraft:enchanting_table", 24) != null || c.player.blockPosition().distSqr(farm) < 32 * 32) return new Skills.Wait(0);
        return Skills.travel(c, farm, "de xp farm");
    }
    private void start(String key, Skills.Task t) { subKey = key; sub = t; Log.d("GEAR", (cur >= 0 ? nice(pieces.get(cur)) + ": " : "") + key); }

    /** Daarna (timon: "de ancient debris komt pas op het laatste"): stuk voor stuk naar netherite. Belangrijkste eerst, zodat
     * er bij te weinig debris toch het meeste netherite is. Ingots maken uit scrap en gold; ontbreekt er scrap, dan haalt
     * hij ancient debris in de nether (zelf graven moet aan staan). */
    static final class Netherite implements Skills.Task {
        static final List<String> ORDER = List.of("minecraft:diamond_chestplate", "minecraft:diamond_leggings", "minecraft:diamond_helmet",
            "minecraft:diamond_boots", "minecraft:diamond_sword", "minecraft:diamond_pickaxe", "minecraft:diamond_axe", "minecraft:diamond_shovel", "minecraft:diamond_pickaxe");
        private final Brain b; private Skills.Task sub; private String subKey = ""; private int done; private final Map<String, Integer> fails = new HashMap<>();
        private final List<String> pieces; private final java.util.function.Predicate<ItemStack> only;
        private final List<String> skipped = new ArrayList<>(); private final Map<String, Integer> skip = new HashMap<>(); private boolean worn; private String now = "";
        private final boolean wear;
        /** Jouw opdracht om je eigen gear naar netherite te brengen (de enchants blijven erop). */
        Netherite(Brain b) { this(b, PIECES, null, true); }
        /** only: alleen deze stukken. wear: zelf debris halen als het mist, en daarna aantrekken. */
        Netherite(Brain b, List<String> pieces, java.util.function.Predicate<ItemStack> only, boolean wear) { this.b = b; this.wear = wear; this.only = only; this.pieces = new ArrayList<>(pieces); this.pieces.sort(Comparator.comparingInt(ORDER::indexOf)); }
        public String titel() { return "Netherite" + (now.isEmpty() ? "" : " (" + nice(now) + ")") + (sub != null ? ": " + sub.titel() : ""); }
        public String doing() { return sub != null ? sub.doing() : "volgende stap kiezen"; }
        public void reset() { if (sub != null) sub.reset(); }
        @Override public boolean unstick(String why) { return sub != null && sub.unstick(why); }
        @Override public int gained(Minecraft c) { return sub == null ? -1 : sub.gained(c); }
        private void start(String key, Skills.Task t) { subKey = key; sub = t; Log.d("GEAR", "netherite " + (now.isEmpty() ? "" : nice(now) + ": ") + key); }
        private int f(String key) { return fails.getOrDefault(key, 0); }
        private static int have(Minecraft c, String id) { return Skills.count(c, Skills.item(id)); }
        static boolean precious(ItemStack st) {
            return st.is(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE) || st.is(Items.GOLD_INGOT) || st.is(Items.NETHERITE_SCRAP) || st.is(Items.ANCIENT_DEBRIS) || st.is(Items.NETHERITE_INGOT) || st.is(Items.EMERALD) || st.is(Items.DIAMOND);
        }
        /** Alles wat kostbaar is in een kist leggen. Lukt het bij de ene kist niet, dan de volgende (28-12: hij kwam niet bij een losse
         * kist en ging toen met alles op zak naar de nether). Lukt het nergens, dan ga ik niet. */
        static final class LeaveHome implements Skills.Task {
            static final int BOXES = 6;
            private final Brain b; private final Set<BlockPos> not = new HashSet<>(); private Skills.Task sub; private String last = "geen kist in de buurt"; private int tried;
            LeaveHome(Brain b) { this.b = b; }
            public String titel() { return "Spullen thuislaten"; }
            public String doing() { return sub == null ? "een kist zoeken" : sub.doing(); }
            public void reset() { if (sub != null) sub.reset(); }
            @Override public boolean unstick(String why) { return sub != null && sub.unstick(why); }
            public Skills.Status tick(Minecraft c, Hands h) {
                if (sub != null) {
                    var s = sub.tick(c, h);
                    if (s.state() == Skills.State.BEZIG) return s;
                    if (s.info() != null && !s.info().isBlank()) last = s.info();
                    sub = null; return Skills.Status.BUSY;
                }
                if (Skills.count(c, Netherite::precious) == 0) return Skills.Status.done("");
                var box = tried >= BOXES ? null : b.chestNear(c, 32, not);
                if (box != null && Skills.Chest.seenFull(box)) { not.add(box); return Skills.Status.BUSY; }
                tried++;
                if (box == null) return Skills.Status.fail("Ik kan mijn templates, gold en diamonds niet thuis wegleggen, dus ik ga niet naar de nether. " + last);
                not.add(box); sub = new Skills.Chest(box, false, Netherite::precious, 64 * 27, "Templates en gold thuislaten");
                return Skills.Status.BUSY;
            }
        }
        /** Een reis naar de nether voor n ancient debris (hooguit 16 per keer). Templates, gold, scrap, emeralds en diamonds laat
         * ik thuis: sterf ik daar, dan ben ik die niet kwijt. */
        static Skills.Task debrisTrip(Brain b, Minecraft c, int n, boolean leave) {
            var tasks = new ArrayList<Skills.Task>();
            if (leave && Skills.count(c, Netherite::precious) > 0) {
                var home = b.home();
                if (b.chestNear(c, 32) == null && home != null) tasks.add(new Skills.Optional(Skills.travel(c, home, "de base"), "Spullen thuislaten"));
                tasks.add(new LeaveHome(b));
            }
            tasks.add(new Skills.Later("Ancient debris halen", () -> b.makeTask(Minecraft.getInstance(), new Plan.Maak("ancient_debris", Math.min(Math.max(1, n), 16)))));
            return new Skills.Seq(tasks);
        }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (sub != null) {
                var s = sub.tick(c, h);
                if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
                sub = null;
                if (s.state() != Skills.State.KLAAR) {
                    int n = fails.merge(subKey, 1, Integer::sum);
                    Log.d("GEAR", "netherite stap " + subKey + " lukte niet (" + n + "x): " + s.info());
                    // Uittrekken en smithing horen bij één stuk: dat stuk overslaan. De rest geldt voor alle stukken.
                    if (n >= 3 && (subKey.equals("smithing") || subKey.equals("uittrekken"))) { skipped.add(nice(now) + " (" + s.info() + ")"); skip.merge(now, 1, Integer::sum); fails.remove(subKey); }
                }
                return Skills.Status.BUSY;
            }
            if (c.gui.screen() != null && !(c.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)) { Hands.closeScreen(c); return Skills.Status.BUSY; }
            // Nog in de nether (de reis stopte daar)? Eerst naar huis: templates, gold en smithing table zijn daar (28-12: "ik heb geen
            // netherite upgrade template meer" terwijl ze thuis in een kist lagen).
            if (wear && b.dim().endsWith("the_nether")) {
                var bk = f("terug uit de nether") < 4 ? Resources.Nether.back(c) : null;
                if (bk == null) return Skills.Status.fail("Ik kom niet terug uit de nether, dus ik kan niet verder met het netherite.");
                fails.merge("terug uit de nether", 1, Integer::sum); start("terug naar de overworld", bk); return Skills.Status.BUSY;
            }
            fails.remove("terug uit de nether");
            // Welke stukken moeten nog? Per soort telt hoeveel ik er al van netherite heb.
            var got = assign(c, pieces, only); var todo = new ArrayList<ItemStack>(); var skips = new HashMap<>(skip); now = "";
            for (var s : got) if (s != null && !id(s).contains("netherite")) {
                // Een tweede pickaxe met dezelfde fortune of silk touch blijft diamond: van netherite is die niet meer te veranderen (30-12: twee keer fortune).
                if (id(s).endsWith("_pickaxe") && dubbel(Stations.enchantsOf(s).keySet(), Arrays.stream(got).filter(x -> x != null && x != s && id(x).equals("minecraft:netherite_pickaxe")).map(x -> Stations.enchantsOf(x).keySet()).toList())) { skipped.add("de tweede pickaxe (zelfde enchant als de eerste, de andere moet silk touch of fortune zijn)"); continue; }
                if (skips.getOrDefault(id(s), 0) > 0) { skips.merge(id(s), -1, Integer::sum); continue; }
                todo.add(s);
            }
            if (todo.isEmpty() || stop != null) {
                if (stop != null && !todo.isEmpty()) { skipped.add(todo.size() + " stukken bleven diamond: " + stop); }
                if (wear && !worn) { worn = true; start("aantrekken", new Wear()); return Skills.Status.BUSY; }
                String msg = done + " stuks naar netherite." + (skipped.isEmpty() ? "" : " Niet gelukt: " + String.join(", ", new LinkedHashSet<>(skipped)));
                return stop != null && done == 0 ? Skills.Status.fail(msg) : Skills.Status.done(msg);
            }
            var work = todo.getFirst(); final String piece = id(work); now = piece;
            final String INGOT = GearSet.INGOT, SCRAP = GearSet.SCRAP, DEBRIS = GearSet.DEBRIS, TEMPLATE = GearSet.TEMPLATE;
            int scrapAll = have(c, SCRAP) + have(c, DEBRIS) + b.known(SCRAP) + b.known(DEBRIS) + 4 * (have(c, INGOT) + b.known(INGOT));
            // Pas naar de nether als ik met wat ik heb niets meer kan maken: eerst smelten en upgraden, dan hoeft de debris niet mee
            // (28-12: hij nam de 8 die hij had mee de nether in en telde ze mee voor de 16 van de reis).
            int total = scrapAll + 4 * done; // met wat er al in stukken zit, anders lijkt een goede reis na het upgraden op niets
            if (wear && scrapAll < 4 && f("debris graven") < 5) {
                if (total == lastScrap) fails.merge("debris graven", 1, Integer::sum); // de vorige reis leverde niets op
                else if (total > lastScrap) fails.remove("debris graven"); // wel iets: gewoon door tot het genoeg is
                lastScrap = total;
                start("debris graven", debrisTrip(b, c, 4 * todo.size() - scrapAll, true)); return Skills.Status.BUSY;
            }
            if (scrapAll < 4) { stop = "geen ancient debris meer"; return Skills.Status.BUSY; }
            // De laatste template blijft altijd over (timon 27-12); een in een kist ver weg telt niet mee.
            int tm = have(c, TEMPLATE) + b.templatesHome();
            if (tm <= 1) { stop = tm == 1 ? "de laatste netherite upgrade template bewaar ik" : "ik heb geen netherite upgrade template meer"; return Skills.Status.BUSY; }
            if (have(c, TEMPLATE) < 1) {
                var t = f("templates halen") < 3 ? b.fetchTask(c, TEMPLATE, Math.min(todo.size(), tm - 1), 500) : null;
                if (t == null) { stop = "ik heb geen netherite upgrade template meer"; return Skills.Status.BUSY; }
                start("templates halen", t); return Skills.Status.BUSY;
            }
            if (have(c, INGOT) < 1) return ingots(c, todo.size());
            // Gedragen armor eerst uittrekken (de smithing table pakt alleen uit de inventaris).
            for (var sl : net.minecraft.world.entity.EquipmentSlot.values()) if (sl.isArmor() && c.player.getItemBySlot(sl) == work) { start("uittrekken", new Unwear(sl)); return Skills.Status.BUSY; }
            if (Stations.find(c, "minecraft:smithing_table", 24) == null && have(c, "minecraft:smithing_table") == 0) {
                if (f("smithing table") >= 3) { stop = "ik kan geen smithing table vinden of maken"; return Skills.Status.BUSY; }
                var t = f("smithing table") == 0 ? b.fetchTask(c, "minecraft:smithing_table", 1) : null;
                start("smithing table", t != null ? t : b.makeTask(c, new Plan.Maak("smithing_table", 1)));
                return Skills.Status.BUSY;
            }
            var smith = new Stations.Smith(piece) {
                @Override public Skills.Status tick(Minecraft c2, Hands h2) { var st = super.tick(c2, h2); if (st.state() == Skills.State.KLAAR) { done++; fails.remove("smithing"); } return st; }
            };
            if (only != null) smith.only = only;
            start("smithing", smith);
            return Skills.Status.BUSY;
        }
        private String stop; private int lastScrap = -1;
        /** Alle ingots in één keer: scrap en gold halen, ancient debris smelten (met brandstof en een furnace erbij), en craften. */
        private Skills.Status ingots(Minecraft c, int want) {
            final String INGOT = GearSet.INGOT, SCRAP = GearSet.SCRAP, DEBRIS = GearSet.DEBRIS, GOLD = GearSet.GOLD;
            if (b.known(INGOT) > 0 && f("ingots halen") < 2) { fails.merge("ingots halen", 1, Integer::sum); var t = b.fetchTask(c, INGOT, want); if (t != null) { start("ingots halen", t); return Skills.Status.BUSY; } }
            int needScrap = 4 * want;
            if (have(c, SCRAP) < needScrap && b.known(SCRAP) > 0 && f("scrap halen") < 2) { fails.merge("scrap halen", 1, Integer::sum); var t = b.fetchTask(c, SCRAP, needScrap - have(c, SCRAP)); if (t != null) { start("scrap halen", t); return Skills.Status.BUSY; } }
            if (have(c, SCRAP) + have(c, DEBRIS) < needScrap && b.known(DEBRIS) > 0 && f("debris halen") < 2) { fails.merge("debris halen", 1, Integer::sum); var t = b.fetchTask(c, DEBRIS, needScrap - have(c, SCRAP) - have(c, DEBRIS)); if (t != null) { start("debris halen", t); return Skills.Status.BUSY; } }
            int ore = have(c, DEBRIS);
            if (ore > 0 && have(c, SCRAP) < needScrap && f("smelten") < 4) {
                // Eerst brandstof (gezien: de debris lag in de furnace en er was geen coal).
                var inv = new HashMap<String, Integer>();
                for (var s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty()) inv.merge(id(s), s.getCount(), Integer::sum);
                if (Stations.fuelFor(ore, inv) == null && f("brandstof halen") < 5) {
                    fails.merge("brandstof halen", 1, Integer::sum);
                    for (var fuel : List.of("minecraft:coal", "minecraft:charcoal", "minecraft:coal_block", "minecraft:dried_kelp_block")) { var t = b.fetchTask(c, fuel, Math.max(1, (int) Math.ceil(ore / Stations.fuelValue(fuel)))); if (t != null) { start("brandstof halen", t); return Skills.Status.BUSY; } }
                }
                if (Stations.find(c, "minecraft:furnace", 24) == null && have(c, "minecraft:furnace") == 0 && f("furnace halen") < 2) {
                    var t = f("furnace halen") == 0 ? b.fetchTask(c, "minecraft:furnace", 1) : null; fails.merge("furnace halen", 1, Integer::sum);
                    start("furnace halen", t != null ? t : b.makeTask(c, new Plan.Maak("furnace", 1))); return Skills.Status.BUSY;
                }
                var rec = new Crafting.Recipe(SCRAP, 1, 1, 1, List.of(List.of(DEBRIS)), Recipes.SMELT);
                start("smelten", new Stations.Smelt(new Crafting.Step(rec, ore, List.of(DEBRIS)))); return Skills.Status.BUSY;
            }
            int n = Math.min(want, have(c, SCRAP) / 4);
            if (n == 0) { stop = "te weinig netherite scrap"; return Skills.Status.BUSY; }
            if (have(c, GOLD) < 4 * n && f("gold halen") < 2) { fails.merge("gold halen", 1, Integer::sum); var t = b.fetchTask(c, GOLD, 4 * n - have(c, GOLD)); if (t != null) { start("gold halen", t); return Skills.Status.BUSY; } }
            n = Math.min(n, have(c, GOLD) / 4);
            if (n == 0) { stop = "te weinig gold ingots"; return Skills.Status.BUSY; }
            if (f("ingots maken") >= 3) { stop = "ingots craften lukte niet"; return Skills.Status.BUSY; }
            start("ingots maken", b.makeTask(c, new Plan.Maak("netherite_ingot", n)));
            return Skills.Status.BUSY;
        }
    }
    /** Books enchanten op de table (30 levels, levels uit de xp farm) en wat nuttig is met het anvil op de netherite
     * stukken zetten (timon wilde o.a. Feather Falling, Aqua Affinity, Sweeping Edge, Sharpness 5 en Efficiency 5). Nooit de
     * grindstone, nooit iets wat een enchant weghaalt, anvil hooguit 38 levels. */
    static final class Books implements Skills.Task {
        /** Wat per stuk welkom is (een book met iets anders erop gebruik ik niet voor dat stuk). */
        static final Map<String, Set<String>> OK = Map.of(
            "sword", Set.of("minecraft:sharpness", "minecraft:sweeping_edge", "minecraft:unbreaking", "minecraft:mending", "minecraft:looting"),
            "pickaxe", Set.of("minecraft:efficiency", "minecraft:unbreaking", "minecraft:mending"),
            "axe", Set.of("minecraft:efficiency", "minecraft:unbreaking", "minecraft:mending"),
            "shovel", Set.of("minecraft:efficiency", "minecraft:unbreaking", "minecraft:mending"),
            "helmet", Set.of("minecraft:aqua_affinity", "minecraft:protection", "minecraft:respiration", "minecraft:unbreaking", "minecraft:mending"),
            "boots", Set.of("minecraft:feather_falling", "minecraft:protection", "minecraft:depth_strider", "minecraft:unbreaking", "minecraft:mending"),
            "leggings", Set.of("minecraft:protection", "minecraft:unbreaking", "minecraft:mending"),
            "chestplate", Set.of("minecraft:protection", "minecraft:unbreaking", "minecraft:mending"));
        static final Map<String, Integer> MAX = Map.of("minecraft:sharpness", 5, "minecraft:efficiency", 5, "minecraft:feather_falling", 4, "minecraft:sweeping_edge", 3,
            "minecraft:aqua_affinity", 1, "minecraft:protection", 4, "minecraft:unbreaking", 3, "minecraft:looting", 3, "minecraft:respiration", 3);
        private final Brain b; private Skills.Task sub; private String key = ""; private final Map<String, Integer> fails = new HashMap<>();
        private final Set<String> bad = new HashSet<>(); private int phase, made, batch, junkBefore, fetchedFrom; private boolean worn, onlyApply, again, stored; private BlockPos home;
        Books(Brain b) { this.b = b; }
        /** "books op de gear": meteen naar het anvil, niet eerst enchanten. */
        Books(Brain b, boolean onlyApply) { this.b = b; this.onlyApply = onlyApply; if (onlyApply) phase = 1; }
        static final Set<String> KEEP = Set.of("minecraft:sharpness", "minecraft:efficiency", "minecraft:feather_falling", "minecraft:sweeping_edge", "minecraft:aqua_affinity");
        /** Een book dat geen enkel stuk iets geeft en dat ik ook niet bewaar om samen te voegen. */
        static boolean useless(List<ItemStack> all, ItemStack book) {
            for (var p : all) if (netherite(p) && useful(p, book)) return false;
            for (var e : Stations.enchantsOf(book).keySet()) if (KEEP.contains(e)) return false;
            return true;
        }
        /** Mag weg bij de enchanting table: puin en wat de guardians laten vallen. */
        static boolean drop(ItemStack s) {
            if (Resources.Toss.rubble(s)) return true;
            var i = id(s);
            return i.equals("minecraft:prismarine_shard") || i.equals("minecraft:prismarine_crystals") || i.endsWith("cod") || i.endsWith("salmon")
                || i.equals("minecraft:pufferfish") || i.equals("minecraft:tropical_fish") || i.equals("minecraft:rotten_flesh");
        }
        static int junkBooks(Minecraft c) { var all = all(c); int n = 0; for (var st : c.player.getInventory().getNonEquipmentItems()) if (st.is(Items.ENCHANTED_BOOK) && Owned.made(Owned.sig(st)) > 0 && useless(all, st)) n++; return n; }
        private String anvilKey(ItemStack piece, ItemStack book) { return "anvil " + kind(piece) + " [" + Stations.enchants(piece) + "] + [" + Stations.enchants(book) + "]"; }
        /** Is er een book dat ik nog op een stuk kan zetten (en dat nog niet mislukte)? */
        private boolean anyUseful(Minecraft c) {
            for (var piece : all(c)) if (netherite(piece))
                for (var st : c.player.getInventory().getNonEquipmentItems())
                    if (st.is(Items.ENCHANTED_BOOK) && Owned.owns(c, st) && useful(piece, st)) { var k = anvilKey(piece, st); if (!bad.contains(k) && fails.getOrDefault(k, 0) < 1) return true; }
            return false;
        }
        public String titel() { return "Books enchanten (" + made + " gemaakt" + (sub != null ? ": " + sub.titel() : "") + ")"; }
        public String doing() { return sub != null ? sub.doing() : "volgende stap kiezen"; }
        public void reset() { if (sub != null) sub.reset(); }
        @Override public boolean unstick(String why) { return sub != null && sub.unstick(why); }
        @Override public int gained(Minecraft c) { return sub == null ? -1 : sub.gained(c); }
        static String kind(ItemStack s) { var i = id(s); int u = i.lastIndexOf('_'); return u < 0 ? "" : i.substring(u + 1); }
        static boolean netherite(ItemStack s) { return id(s).startsWith("minecraft:netherite_") && !kind(s).equals("ingot") && !kind(s).equals("scrap"); }
        private void start(String k, Skills.Task t) {
            // Naar de farm nooit zonder armor (guardians): eerst aantrekken wat los in de inventaris zit.
            if (k.equals("levels halen") && fails.getOrDefault("aantrekken", 0) < 2) {
                var c = Minecraft.getInstance();
                for (var st : c.player.getInventory().getNonEquipmentItems()) { if (st.isEmpty()) continue; var eq = c.player.getEquipmentSlotForItem(st); if (eq.isArmor() && c.player.getItemBySlot(eq).isEmpty()) { k = "aantrekken"; t = new Wear(); break; } }
            }
            key = k; sub = t; Log.d("BOOKS", k);
            var mc = Minecraft.getInstance();
            if (k.equals("books halen")) fetchedFrom = Skills.count(mc, st -> st.is(Items.BOOK));
            if (k.equals("lapis halen")) fetchedFrom = Skills.count(mc, Skills.item("minecraft:lapis_lazuli"));
        }
        /** Wat het anvil op dit soort stuk kan zetten (vanilla). Wat niet past, slaat het anvil gewoon over. */
        static final Set<String> ARMOR = Set.of("minecraft:protection", "minecraft:fire_protection", "minecraft:blast_protection", "minecraft:projectile_protection",
            "minecraft:thorns", "minecraft:unbreaking", "minecraft:mending", "minecraft:binding_curse", "minecraft:vanishing_curse");
        static final Set<String> DIG = Set.of("minecraft:efficiency", "minecraft:silk_touch", "minecraft:fortune", "minecraft:unbreaking", "minecraft:mending", "minecraft:vanishing_curse");
        static boolean applies(String kind, String e) {
            return switch (kind) {
                case "sword" -> Set.of("minecraft:sharpness", "minecraft:smite", "minecraft:bane_of_arthropods", "minecraft:knockback", "minecraft:fire_aspect", "minecraft:looting",
                    "minecraft:sweeping_edge", "minecraft:unbreaking", "minecraft:mending", "minecraft:vanishing_curse").contains(e);
                case "axe" -> DIG.contains(e) || e.equals("minecraft:sharpness") || e.equals("minecraft:smite") || e.equals("minecraft:bane_of_arthropods");
                case "pickaxe", "shovel", "hoe" -> DIG.contains(e);
                case "helmet" -> ARMOR.contains(e) || e.equals("minecraft:respiration") || e.equals("minecraft:aqua_affinity");
                case "chestplate" -> ARMOR.contains(e);
                case "leggings" -> ARMOR.contains(e) || e.equals("minecraft:swift_sneak");
                case "boots" -> ARMOR.contains(e) || Set.of("minecraft:feather_falling", "minecraft:depth_strider", "minecraft:frost_walker", "minecraft:soul_speed").contains(e);
                default -> false;
            };
        }
        static final List<Set<String>> EXCLUSIVE = List.of(
            Set.of("minecraft:protection", "minecraft:fire_protection", "minecraft:blast_protection", "minecraft:projectile_protection"),
            Set.of("minecraft:sharpness", "minecraft:smite", "minecraft:bane_of_arthropods"),
            Set.of("minecraft:silk_touch", "minecraft:fortune"), Set.of("minecraft:depth_strider", "minecraft:frost_walker"));
        static boolean conflicts(Map<String, Integer> have, String e) {
            for (var g : EXCLUSIVE) if (g.contains(e)) for (var h : have.keySet()) if (!h.equals(e) && g.contains(h)) return true;
            return false;
        }
        /** Hoeveel levels dit book dit stuk oplevert; 0 = niets, -1 = er komt iets ongewensts op. Wat niet past of botst met
         * wat er al op zit, zet het anvil niet op (alleen 1 level extra), dus dat is geen bezwaar. */
        static int gain(ItemStack piece, ItemStack book) { return gain(kind(piece), Stations.enchantsOf(piece), Stations.enchantsOf(book)); }
        static int gain(String k, Map<String, Integer> have, Map<String, Integer> add) {
            var ok = new HashSet<>(OK.getOrDefault(k, Set.of())); if (k.equals("axe")) ok.add("minecraft:sharpness");
            int g = 0;
            for (var e : add.entrySet()) {
                String n = e.getKey();
                if (!applies(k, n) || conflicts(have, n)) continue;
                if (!ok.contains(n)) return -1;
                int cur = have.getOrDefault(n, 0), lv = e.getValue();
                int res = lv == cur ? Math.min(cur + 1, MAX.getOrDefault(n, cur)) : Math.max(cur, lv);
                g += Math.max(0, res - cur);
            }
            return g;
        }
        /** Levert dit book iets op voor dit stuk, en komt er niets ongewensts op? */
        static boolean useful(ItemStack piece, ItemStack book) { return gain(piece, book) > 0; }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (sub != null) {
                var s = sub.tick(c, h);
                if (s.state() == Skills.State.BEZIG) return s;
                sub = null;
                if (s.state() == Skills.State.MISLUKT) { int f = fails.merge(key, 1, Integer::sum); Log.d("BOOKS", key + " lukte niet (" + f + "x): " + s.info()); if (key.startsWith("anvil ")) {
                        // Kwam ik niet bij het anvil, dan ligt het niet aan de combinatie: later nog eens (hooguit 4 keer).
                        if (s.info() != null && s.info().contains("pad") && fails.merge("anvil pad", 1, Integer::sum) <= 4) fails.remove(key); else bad.add(key);
                    } }
                else {
                    if (key.equals("enchanten")) made++;
                    if (key.equals("levels halen")) { fails.remove("levels halen"); fails.remove("weggooien"); }
                    if (key.equals("books halen")) home = c.player.blockPosition();
                    // "Niets gepakt" is ook mislukt.
                    if ((key.equals("books halen") && Skills.count(c, st -> st.is(Items.BOOK)) <= fetchedFrom)
                        || (key.equals("lapis halen") && Skills.count(c, Skills.item("minecraft:lapis_lazuli")) <= fetchedFrom)) { int f = fails.merge(key, 1, Integer::sum); Log.d("BOOKS", key + ": niets gepakt (" + f + "x)"); }
                    // "Niets weggelegd" is ook mislukt (gezien: 97 klikken in een volle kist en dan opnieuw).
                    if (key.equals("books wegleggen") && junkBooks(c) >= junkBefore) { int f = fails.merge(key, 1, Integer::sum); Log.d("BOOKS", "books wegleggen: niets weggelegd (" + f + "x)"); }
                    if (!s.info().isBlank()) Log.d("BOOKS", s.info());
                }
                return Skills.Status.BUSY;
            }
            if (c.gui.screen() != null && !(c.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)) { Hands.closeScreen(c); return Skills.Status.BUSY; }
            // Bij het anvil minstens één vak vrij (uittrekken). Bij de xp farm juist een volle inventory (anders pakt hij alle
            // guardian-drops op), dus pas weggooien vlak voor het enchanten.
            if (phase == 1 && Resources.Toss.free(c) < 1 && Resources.Toss.stacks(c, Books::drop) > 1 && fails.getOrDefault("weggooien", 0) < 3) { start("weggooien", new Resources.Toss(2, Books::drop)); return Skills.Status.BUSY; }
            if (phase == 0) {
                int plain = Skills.count(c, st -> st.is(Items.BOOK));
                // Ophalen met een volle inventory pakt niets (gezien: eindeloos "lapis halen"): eerst ruimte maken.
                boolean needFetch = plain == 0 || Skills.count(c, Skills.item("minecraft:lapis_lazuli")) < 3;
                if (needFetch && Resources.Toss.free(c) < 2 && Resources.Toss.stacks(c, Books::drop) > 1 && fails.getOrDefault("weggooien", 0) < 3) { start("weggooien", new Resources.Toss(2, Books::drop)); return Skills.Status.BUSY; }
                // Lapis meteen mee als ik toch books ga halen: 3 per book.
                if (plain == 0 && Skills.count(c, Skills.item("minecraft:lapis_lazuli")) < 60 && fails.getOrDefault("lapis halen", 0) < 2) { var f = b.stockTask(c, "minecraft:lapis_lazuli", 64); if (f != null) { start("lapis halen", f); return Skills.Status.BUSY; } }
                if (plain == 0) { var f = fails.getOrDefault("books halen", 0) < 2 ? b.fetchTask(c, "minecraft:book", 20) : null; if (f != null) { start("books halen", f); return Skills.Status.BUSY; } phase = 1; return Skills.Status.BUSY; }
                if (Skills.count(c, Skills.item("minecraft:lapis_lazuli")) < 3) { var f = fails.getOrDefault("lapis halen", 0) < 2 ? b.stockTask(c, "minecraft:lapis_lazuli", 64) : null; if (f != null) { start("lapis halen", f); return Skills.Status.BUSY; } phase = 1; return Skills.Status.BUSY; }
                if (fails.getOrDefault("enchanten", 0) >= 4 || fails.getOrDefault("levels halen", 0) >= 6) { phase = 1; return Skills.Status.BUSY; }
                var farmAt = b.xpFarm();
                boolean atFarm = farmAt != null && c.player.blockPosition().distSqr(farmAt) < 128 * 128;
                // Books die nergens op passen: nooit weggooien, en niet in de (volle) kist bij de farm. Bij de base wegleggen,
                // waar ik toch de volgende books haal.
                int junk = junkBooks(c);
                // Een overbodig book bij de farm: grindstone, en het gewone book meteen opnieuw enchanten (timon 24-12).
                if (junk > 0 && atFarm && fails.getOrDefault("books grinden", 0) < 3 && Stations.find(c, "minecraft:grindstone", 24) != null) {
                    var al = all(c); java.util.function.Predicate<ItemStack> old = st -> st.is(Items.ENCHANTED_BOOK) && useless(al, st) && Gear.surplus(Stations.enchantsOf(st));
                    if (Skills.count(c, st -> old.test(st) && Owned.owns(c, st)) > 0) { start("books grinden", new Stations.Grind(old, "overbodig book")); return Skills.Status.BUSY; }
                }
                if (junk > 0 && !atFarm && fails.getOrDefault("books wegleggen", 0) < 3) {
                    junkBefore = junk; start("books wegleggen", new OwnStore(b, st -> st.is(Items.ENCHANTED_BOOK) && Owned.made(Owned.sig(st)) > 0 && useless(all(Minecraft.getInstance()), st))); return Skills.Status.BUSY;
                }
                // In porties: na 20 eerst op de gear zetten.
                if (made - batch >= 20) { batch = made; again = true; phase = 1; Log.d("BOOKS", "portie klaar (" + made + " gemaakt): op de gear zetten"); return Skills.Status.BUSY; }
                // Weg van de table (levels op) en er is iets op te zetten: nu, met de levels die over zijn.
                if (c.player.experienceLevel < 30 && c.player.experienceLevel >= 20 && anyUseful(c)) { again = true; phase = 1; Log.d("BOOKS", "nuttige books: eerst op de gear"); return Skills.Status.BUSY; }
                if (Resources.Toss.free(c) < 2) {
                    if (anyUseful(c)) { again = true; phase = 1; return Skills.Status.BUSY; }
                    if (junk > 0 && atFarm && home != null && fails.getOrDefault("naar de base", 0) < 2) { start("naar de base", Skills.travel(c, home, "de base")); return Skills.Status.BUSY; }
                    if (Resources.Toss.stacks(c, Books::drop) <= 1) { Log.d("BOOKS", "inventory vol"); phase = 2; return Skills.Status.BUSY; }
                }
                if (c.player.experienceLevel < 30) {
                    if (c.player.getHealth() < 12) { start("bijkomen", new Skills.Wait(20)); return Skills.Status.BUSY; }
                    var t = b.levelsTask(c, 48); if (t == null) { phase = 1; return Skills.Status.BUSY; }
                    start("levels halen", t); return Skills.Status.BUSY;
                }
                var farm = b.xpFarm();
                var go = farm == null || Stations.find(c, "minecraft:enchanting_table", 24) != null || c.player.blockPosition().distSqr(farm) < 32 * 32 ? (Skills.Task) new Skills.Wait(0) : Skills.travel(c, farm, "de xp farm");
                // Vlak voor het enchanten: net genoeg ruimte voor de books van deze ronde (3 levels per book).
                int need = Math.min(plain, Math.max(1, (c.player.experienceLevel - 27) / 3 + 1)) + 1;
                boolean atTable = Stations.find(c, "minecraft:enchanting_table", 24) != null;
                if (atTable && Resources.Toss.free(c) < need && Resources.Toss.stacks(c, Books::drop) > 1 && fails.getOrDefault("weggooien", 0) < 3) { start("weggooien", new Resources.Toss(need, Books::drop)); return Skills.Status.BUSY; }
                var e = new Stations.Enchant(st -> st.is(Items.BOOK), "book"); e.onlyTop = true;
                start("enchanten", new Skills.Seq(List.of(go, e)));
                return Skills.Status.BUSY;
            }
            if (phase == 1) {
                var all = all(c);
                var books = new ArrayList<ItemStack>(); for (var st : c.player.getInventory().getNonEquipmentItems()) if (st.is(Items.ENCHANTED_BOOK) && Owned.owns(c, st)) books.add(st); // jouw books maak ik niet op
                // Twee books met hetzelfde level samenvoegen (3+3=4) als het stuk dan een level hoger kan (4+4=5). Andere
                // enchants op die books mogen, als ze niet op het stuk passen of ermee botsen (Fortune gaat niet op een sword).
                for (String e : List.of("minecraft:sharpness", "minecraft:efficiency", "minecraft:feather_falling", "minecraft:sweeping_edge"))
                for (int x = 0; x < books.size(); x++) for (int y = x + 1; y < books.size(); y++) {
                    var bx = books.get(x); var by = books.get(y);
                    int lx = Stations.level(bx, e), ly = Stations.level(by, e);
                    if (lx == 0 || lx != ly || lx + 1 >= MAX.getOrDefault(e, 1) + 1) continue;
                    var merged = new HashMap<String, Integer>(Stations.enchantsOf(bx));
                    for (var en : Stations.enchantsOf(by).entrySet()) merged.merge(en.getKey(), en.getValue(), Math::max);
                    merged.put(e, lx + 1);
                    boolean helps = false;
                    for (var piece : all) {
                        if (!netherite(piece) || !applies(kind(piece), e)) continue;
                        var have = Stations.enchantsOf(piece);
                        // Alleen als dit book meer oplevert dan elk book los.
                        // Ook als het stuk die enchant nog niet heeft: Sweeping Edge 2+2=3 eerst samenvoegen, dan één keer op het
                        // sword (elke anvil-beurt maakt de volgende duurder).
                        if (gain(kind(piece), have, merged) > Math.max(gain(piece, bx), gain(piece, by))) helps = true;
                    }
                    if (!helps) continue;
                    // Links het book met de minste enchants (daar komt het andere bij).
                    var left = Stations.enchantsOf(bx).size() <= Stations.enchantsOf(by).size() ? bx : by; var right = left == bx ? by : bx;
                    String ls = Stations.enchants(left), rs = Stations.enchants(right);
                    String k = "anvil book [" + ls + "] + [" + rs + "]";
                    if (bad.contains(k) || fails.getOrDefault(k, 0) >= 2) continue;
                    if (c.player.experienceLevel < 10) { var t = b.levelsTask(c, 48); if (t != null) { start("levels halen", t); return Skills.Status.BUSY; } }
                    var a = new Stations.Anvil(st -> st.is(Items.ENCHANTED_BOOK) && Stations.enchants(st).equals(ls), st -> st.is(Items.ENCHANTED_BOOK) && Stations.enchants(st).equals(rs), e.replace("minecraft:", "") + " " + lx + " + " + lx);
                    a.maxCost = 39; start(k, a); return Skills.Status.BUSY;
                }
                // Grootste winst eerst (Efficiency 5 op een pickaxe vóór Sharpness 3 op het sword).
                var pairs = new ArrayList<ItemStack[]>();
                for (var piece : all) if (netherite(piece)) for (var book : books) if (gain(piece, book) > 0 && !bad.contains(anvilKey(piece, book)) && fails.getOrDefault(anvilKey(piece, book), 0) < 1) pairs.add(new ItemStack[]{piece, book});
                pairs.sort((x, y) -> gain(y[0], y[1]) - gain(x[0], x[1]));
                for (var pr : pairs) {
                    var piece = pr[0]; var book = pr[1];
                    {
                        String sig = Stations.enchants(piece), bsig = Stations.enchants(book);
                        String k = anvilKey(piece, book);
                        if (bad.contains(k) || fails.getOrDefault(k, 0) >= 1) continue;
                        // Genoeg levels voor deze beurt: de straf voor eerdere anvil-beurten telt mee (een sword met 5 beurten
                        // kost 31 + de enchants).
                        int need = Math.min(39, piece.getOrDefault(net.minecraft.core.component.DataComponents.REPAIR_COST, 0) + book.getOrDefault(net.minecraft.core.component.DataComponents.REPAIR_COST, 0) + 8);
                        if (c.player.experienceLevel < Math.max(20, need)) { if (fails.getOrDefault("levels halen", 0) < 6) { var t = b.levelsTask(c, 48); if (t != null) { start("levels halen", t); return Skills.Status.BUSY; } } }
                        // Gedragen armor eerst uittrekken (het anvil pakt alleen uit de inventaris).
                        for (var sl : net.minecraft.world.entity.EquipmentSlot.values())
                            if (sl.isArmor() && c.player.getItemBySlot(sl) == piece) { start("uittrekken", new Unwear(sl)); return Skills.Status.BUSY; }
                        final String pid = id(piece);
                        var a = new Stations.Anvil(st -> id(st).equals(pid) && Stations.enchants(st).equals(sig), st -> st.is(Items.ENCHANTED_BOOK) && Stations.enchants(st).equals(bsig), kind(piece) + " + " + bsig);
                        a.maxCost = 39; a.yourGear = true;
                        var farm = b.xpFarm();
                        boolean near = Stations.find(c, "minecraft:anvil", 24) != null || Stations.find(c, "minecraft:chipped_anvil", 24) != null || Stations.find(c, "minecraft:damaged_anvil", 24) != null;
                        start(k, new Skills.Seq(List.of(near || farm == null ? new Skills.Wait(0) : Skills.travel(c, farm, "de xp farm"), a)));
                        return Skills.Status.BUSY;
                    }
                }
                // Terug naar enchanten (wat nergens op past leg ik bij de base weg, zie fase 0).
                if (again) { again = false; phase = 0; return Skills.Status.BUSY; }
                phase = 2; return Skills.Status.BUSY;
            }
            if (!worn) { worn = true; start("aantrekken", new Wear()); return Skills.Status.BUSY; }
            if (!stored) { stored = true; start("books opbergen", new Skills.Optional(new OwnStore(b, st -> st.is(Items.ENCHANTED_BOOK) && Owned.made(Owned.sig(st)) > 0), "Books opbergen")); return Skills.Status.BUSY; }
            var sb = new StringBuilder("Books klaar (" + made + " gemaakt):");
            for (var st : all(c)) if (netherite(st)) sb.append(" ").append(id(st).replace("minecraft:netherite_", "")).append(" [").append(Stations.enchants(st)).append("]");
            return Skills.Status.done(sb.toString());
        }
    }
    /** Eén stuk armor uittrekken: inventaris open, shift-klik op het armorvak. */
    static final class Unwear implements Skills.Task {
        final net.minecraft.world.entity.EquipmentSlot slot; int t;
        Unwear(net.minecraft.world.entity.EquipmentSlot slot) { this.slot = slot; }
        public String titel() { return slot == null ? "Ruimte maken in de inventaris" : "Uittrekken: " + slot.getName(); }
        public Skills.Status tick(Minecraft c, Hands h) {
            var p = c.player;
            boolean anyFree = false; for (int k = 0; k < 36; k++) if (p.getInventory().getItem(k).isEmpty()) anyFree = true;
            if (slot == null ? anyFree : p.getItemBySlot(slot).isEmpty()) { if (c.gui.screen() != null) Hands.closeScreen(c); return Skills.Status.done(""); }
            if (++t > 20 * 15) { Hands.closeScreen(c); return Skills.Status.fail("Uittrekken lukte niet."); }
            if (!(c.gui.screen() instanceof InventoryScreen inv)) { if (c.gui.screen() != null) Hands.closeScreen(c); else if (t % 10 == 1) h.tap(c, Hands.Key.INVENTARIS); return Skills.Status.BUSY; }
            if (t % 4 != 0) return Skills.Status.BUSY;
            // Geen vrij vak (guardian drops vulden de laatste vakken): eerst een stapel rommel weggooien.
            if (!inv.getMenu().getCarried().isEmpty()) { Hands.clickAt(c, 3, c.getWindow().getGuiScaledHeight() - 3); return Skills.Status.BUSY; }
            boolean free = false; for (int k = 0; k < 36; k++) if (p.getInventory().getItem(k).isEmpty()) free = true;
            if (!free) {
                var order = new ArrayList<>(inv.getMenu().slots);
                // Eerst puin en vis; prismarine is bruikbaar en gaat alleen weg als er niets anders is.
                order.sort(Comparator.comparing((net.minecraft.world.inventory.Slot sl) -> id(sl.getItem()).contains("prismarine_")).thenComparingInt(sl -> -sl.getItem().getCount()));
                for (var sl : order) {
                    if (sl.container != p.getInventory() || sl.getContainerSlot() >= 36 || sl.getItem().isEmpty()) continue;
                    if (junk(sl.getItem())) { Log.d("GEAR", "inventaris vol: " + sl.getItem().getCount() + "x " + id(sl.getItem()).replace("minecraft:", "") + " weggooien"); Hands.throwStack(c, sl); return Skills.Status.BUSY; }
                }
                Hands.closeScreen(c); return Skills.Status.fail("Inventaris vol en niets om weg te gooien.");
            }
            if (slot != null) for (var sl : inv.getMenu().slots) if (sl.container == p.getInventory() && sl.getItem() == p.getItemBySlot(slot)) { Hands.click(c, sl, true); break; }
            return Skills.Status.BUSY;
        }
    }

    /** Wat weg mag als de inventaris vol is: vulsel en guardian drops. */
    static boolean junk(ItemStack s) {
        String i = id(s);
        return i.endsWith(":cod") || i.endsWith(":salmon") || i.contains("prismarine_") || i.endsWith(":dirt") || i.endsWith(":cobblestone") || i.endsWith(":netherrack")
            || i.endsWith(":rotten_flesh") || i.endsWith(":cobbled_deepslate") || i.endsWith("tropical_fish") || i.endsWith("pufferfish");
    }
    /** Armor aantrekken: inventaris open, shift-klik op elk stuk. */
    /** Hoe goed is dit armor-stuk, of -1 als het geen gewoon armor is (elytra, hoofden). */
    static int armorTier(String id) {
        if (!id.matches("minecraft:\\w+_(helmet|chestplate|leggings|boots)")) return -1;
        return id.contains("netherite") ? 6 : id.contains("diamond") ? 5 : id.contains("iron") ? 4 : id.contains("copper") || id.contains("chainmail") ? 3 : 2;
    }
    /** Beter dan wat ik aan heb: van beter materiaal en niet minder Protection. */
    static boolean betterArmor(int tier, int prot, int wornTier, int wornProt) { return wornTier >= 0 && tier > wornTier && prot >= wornProt; }
    /** Mijn eigen armor in de tas dat beter is dan wat ik draag (29-12: hij liep dagen in diamond met drie netherite stukken in zijn tas,
     * omdat aantrekken alleen in een leeg vak kon). Alleen wat ik zelf maakte: gear voor een kist of van timon trek ik niet aan. */
    static ItemStack upgrade(Minecraft c, java.util.function.Predicate<ItemStack> what) {
        for (var s : c.player.getInventory().getNonEquipmentItems()) {
            if (s.isEmpty() || armorTier(Workbench.id(s)) < 0 || !what.test(s)) continue;
            var eq = c.player.getEquipmentSlotForItem(s); if (!eq.isArmor()) continue;
            var on = c.player.getItemBySlot(eq); if (on.isEmpty()) continue;
            String prot = "minecraft:protection";
            if (betterArmor(armorTier(Workbench.id(s)), Stations.level(s, prot), armorTier(Workbench.id(on)), Stations.level(on, prot)) && Owned.ownTool(s) && Stations.level(on, "minecraft:binding_curse") == 0) return s;
        }
        return ItemStack.EMPTY;
    }
    static final class Wear implements Skills.Task {
        int t; private int swaps;
        /** Alleen deze stukken aantrekken. */
        java.util.function.Predicate<ItemStack> what = s -> true;
        public String titel() { return "Gear aantrekken"; }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (++t > 20 * 15) { Hands.closeScreen(c); return Skills.Status.done("Aantrekken: niet alles lukte."); }
            var p = c.player;
            var screen = c.gui.screen();
            boolean need = false;
            for (var s : p.getInventory().getNonEquipmentItems()) {
                var eq = s.isEmpty() || !what.test(s) ? null : p.getEquipmentSlotForItem(s);
                if (eq != null && eq.isArmor() && p.getItemBySlot(eq).isEmpty()) need = true;
            }
            // Iets beters in de tas dan ik draag: het oude eerst uit (dat kan alleen met een leeg vak).
            var up = swaps < 8 && Skills.free(c) > 0 ? upgrade(c, what) : ItemStack.EMPTY;
            if (!up.isEmpty()) need = true;
            if (!need) { if (screen != null) Hands.closeScreen(c); return Skills.Status.done("Gear aangetrokken."); }
            if (!(screen instanceof InventoryScreen inv)) { if (screen != null) Hands.closeScreen(c); else if (t % 10 == 1) h.tap(c, Hands.Key.INVENTARIS); return Skills.Status.BUSY; }
            if (t % 4 != 0) return Skills.Status.BUSY;
            // Het beste stuk voor een leeg vak, niet het eerste (anders ging het oude diamond stuk er weer in).
            net.minecraft.world.inventory.Slot best = null; int bt = Integer.MIN_VALUE;
            for (var sl : inv.getMenu().slots) {
                var s = sl.getItem();
                if (sl.container != p.getInventory() || s.isEmpty() || sl.getContainerSlot() >= 36 || !what.test(s)) continue;
                var eq = p.getEquipmentSlotForItem(s);
                if (!eq.isArmor() || !p.getItemBySlot(eq).isEmpty()) continue;
                int v = armorTier(Workbench.id(s)) * 10 + Stations.level(s, "minecraft:protection") + (armorTier(Workbench.id(s)) == 6 && Owned.ownTool(s) ? 5 : 0);
                if (v > bt) { bt = v; best = sl; }
            }
            if (best != null) { Log.d("GEAR", "aantrekken: " + Owned.text(best.getItem())); Hands.click(c, best, true); return Skills.Status.BUSY; }
            if (!up.isEmpty()) {
                var on = p.getItemBySlot(p.getEquipmentSlotForItem(up));
                for (var sl : inv.getMenu().slots) if (sl.container == p.getInventory() && sl.getContainerSlot() >= 36 && sl.getItem() == on) {
                    swaps++; Log.d("GEAR", "uittrekken: " + Owned.text(on) + ", want ik heb " + Owned.text(up)); Hands.click(c, sl, true); return Skills.Status.BUSY;
                }
            }
            return Skills.Status.BUSY;
        }
    }
}
