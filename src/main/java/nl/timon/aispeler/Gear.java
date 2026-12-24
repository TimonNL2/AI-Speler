package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.*;

/** Een complete set gear maken (timon 23-12, nadat hij in de lava doodging): elk stuk halen of craften, enchanten op de
 * enchantment table bij de xp-farm, Mending erop met een boek van de librarian en het anvil, en daarna alles aantrekken.
 * Geen Fire Aspect op het zwaard (timon: "dat wil ik ook niet"). Per stuk hooguit een paar pogingen, dan het volgende. */
final class Gear implements Skills.Task {
    static final List<String> PIECES = List.of("minecraft:diamond_helmet", "minecraft:diamond_chestplate", "minecraft:diamond_leggings",
        "minecraft:diamond_boots", "minecraft:diamond_sword", "minecraft:diamond_pickaxe", "minecraft:diamond_pickaxe",
        "minecraft:diamond_axe", "minecraft:diamond_shovel");
    static final String MENDING = "minecraft:mending";
    private final Brain b;
    private Skills.Task sub; private String subKey = "";
    private int i; private final Map<String, Integer> fails = new HashMap<>();
    private final List<String> skipped = new ArrayList<>();
    private boolean worn;
    Gear(Brain b) { this.b = b; }
    public String titel() { return "Gear maken (" + Math.min(i + 1, PIECES.size()) + "/" + PIECES.size() + (sub != null ? ": " + sub.titel() : "") + ")"; }
    public String doing() { return sub != null ? sub.doing() : "volgende stap kiezen"; }
    public void reset() { if (sub != null) sub.reset(); }

    static String id(ItemStack s) { return Brain.itemId(s); }
    /** Klaar: geënchant en met Mending, en (zwaard) zonder Fire Aspect. */
    static boolean ready(ItemStack s) { return s.isEnchanted() && Skills.mending(s) && !bad(s); }
    static boolean bad(ItemStack s) { return Stations.level(s, "minecraft:fire_aspect") > 0 || Stations.level(s, "minecraft:binding_curse") > 0 || Stations.level(s, "minecraft:vanishing_curse") > 0; }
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
    int count(Minecraft c, String item) { return Skills.count(c, Skills.item(item)); }
    int books(Minecraft c, String ench) { return Skills.count(c, s -> s.is(Items.ENCHANTED_BOOK) && Stations.level(s, ench) > 0); }

    public Skills.Status tick(Minecraft c, Hands h) {
        if (sub != null) {
            var s = sub.tick(c, h);
            if (s.state() == Skills.State.BEZIG) return s;
            sub = null;
            if (s.state() == Skills.State.MISLUKT) {
                int f = fails.merge(subKey, 1, Integer::sum);
                Log.d("GEAR", "stap " + subKey + " lukte niet (" + f + "x): " + s.info());
                if (subKey.startsWith("extra ")) { /* extra() telt zelf en slaat over na 2 keer */ }
                else if (i >= PIECES.size()) { if (f >= (subKey.equals("levels halen") || subKey.equals("bijkomen") ? 8 : 3)) { skipped.add(subKey); b.sayGear("'" + subKey + "' lukte niet; ik ga verder."); extraSkip.add("*"); } }
                else if (f >= (subKey.equals("levels halen") || subKey.equals("bijkomen") ? 8 : 3)) {
                    String piece = i < PIECES.size() ? PIECES.get(i) : "";
                    b.sayGear("Bij " + piece.replace("minecraft:", "") + " lukte '" + subKey + "' drie keer niet (" + s.info() + "); ik ga door met het volgende stuk.");
                    skipped.add(piece + " (" + subKey + ")");
                    i++; fails.keySet().removeIf(k -> true);
                }
            } else if (!s.info().isBlank()) Log.d("GEAR", s.info());
            return Skills.Status.BUSY;
        }
        if (c.gui.screen() != null && !(c.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)) { Hands.closeScreen(c); return Skills.Status.BUSY; }
        if (prep < 0) prep = 0;
        if (prep < 100) { var t = prep(c); if (t != null) return Skills.Status.BUSY; }
        // Klaar met stukken: eerst de extra enchants (timon wil alles "fully enchanted"), dan aantrekken.
        if (i >= PIECES.size()) {
            var ex = nextExtra(c);
            if (ex != null) { worn = false; extra(c, ex); return Skills.Status.BUSY; }
            if (!worn) { worn = true; start("aantrekken", new Wear()); return Skills.Status.BUSY; }
            var sb = new StringBuilder("Gear klaar:");
            for (var s : all(c)) if (s.isEnchanted() && PIECES.contains(id(s))) sb.append(" ").append(id(s).replace("minecraft:diamond_", "")).append(" [").append(Stations.enchants(s)).append("]");
            if (!skipped.isEmpty()) sb.append(". Niet gelukt: ").append(String.join(", ", skipped));
            return Skills.Status.done(sb.toString());
        }
        String piece = PIECES.get(i);
        // Hoeveel van dit stuk zijn al klaar, en hoeveel moeten er klaar zijn tot en met deze?
        int need = 0; for (int k = 0; k <= i; k++) if (PIECES.get(k).equals(piece)) need++;
        int done = 0; ItemStack work = null;
        for (var s : all(c)) {
            if (!id(s).equals(piece)) continue;
            if (ready(s)) done++;
            else if (work == null || s.isEnchanted() && !work.isEnchanted()) work = s;
        }
        if (done >= need) { Log.d("GEAR", piece + " " + need + " klaar"); i++; fails.clear(); return Skills.Status.BUSY; }
        if (work == null) {
            // Halen uit een kist, anders craften.
            var f = b.fetchTask(c, piece, 1);
            if (f != null && fails.getOrDefault("halen", 0) == 0) { start("halen", f); return Skills.Status.BUSY; }
            start("craften", b.makeTask(c, new Plan.Maak(piece.replace("minecraft:", ""), 1)));
            return Skills.Status.BUSY;
        }
        final String nice = piece.replace("minecraft:", "").replace('_', ' ');

        if (bad(work)) { if (unwear(c, work)) return Skills.Status.BUSY; start("grindstone", new Stations.Grind(s -> id(s).equals(piece) && bad(s), nice)); return Skills.Status.BUSY; }
        if (!work.isEnchanted()) {
            if (count(c, "minecraft:lapis_lazuli") < 3) { var f = b.fetchTask(c, "minecraft:lapis_lazuli", 64); start("lapis halen", f != null ? f : Skills.failing("Ik ken geen kist met lapis lazuli.")); return Skills.Status.BUSY; }
            if (c.player.experienceLevel < 30) { toFarm(c, 32); return Skills.Status.BUSY; }
            if (unwear(c, work)) return Skills.Status.BUSY;
            start("enchanten", new Skills.Seq(List.of(nearXp(c), new Stations.Enchant(s -> id(s).equals(piece) && !s.isEnchanted(), nice))));
            return Skills.Status.BUSY;
        }
        // Mending erop.
        if (books(c, MENDING) == 0) {
            if (count(c, "minecraft:emerald") < 24) { var f = b.fetchTask(c, "minecraft:emerald", 64); start("emeralds halen", f != null ? f : Skills.failing("Ik ken geen kist met emeralds.")); return Skills.Status.BUSY; }
            if (count(c, "minecraft:book") < 1) { var f = b.fetchTask(c, "minecraft:book", 8); start("books halen", f != null ? f : Skills.failing("Ik ken geen kist met books.")); return Skills.Status.BUSY; }
            var hall = b.placeLike("villager", "librarian", "trading", "handel");
            int want = Math.max(1, Math.min(count(c, "minecraft:emerald") / 24, Math.min(count(c, "minecraft:book"), remaining(c))));
            start("mending kopen", new Stations.Trade(MENDING, want, hall));
            return Skills.Status.BUSY;
        }
        if (c.player.experienceLevel < 12) { toFarm(c, 32); return Skills.Status.BUSY; }
        if (unwear(c, work)) return Skills.Status.BUSY;
        start("anvil", new Skills.Seq(List.of(nearXp(c), new Stations.Anvil(s -> id(s).equals(piece) && s.isEnchanted() && !Skills.mending(s),
            s -> s.is(Items.ENCHANTED_BOOK) && Stations.level(s, MENDING) > 0, nice + " + mending"))));
        return Skills.Status.BUSY;
    }
    /** Extra enchants per stuk, te koop bij de librarians in de hal (gezien: unbreaking 3, sharpness 5, efficiency 4,
     * fortune 3, silk touch). Eén pickaxe krijgt Fortune, de andere Silk Touch. */
    record Extra(ItemStack stack, String ench, int lv) { String key() { return "extra " + id(stack).replace("minecraft:diamond_", "") + " " + ench.replace("minecraft:", "") + " " + lv; } }
    static final Map<String, List<Object[]>> WANT = Map.of(
        "minecraft:diamond_leggings", List.<Object[]>of(new Object[] { "minecraft:unbreaking", 3 }),
        "minecraft:diamond_sword", List.<Object[]>of(new Object[] { "minecraft:sharpness", 5 }, new Object[] { "minecraft:unbreaking", 3 }),
        "minecraft:diamond_pickaxe", List.<Object[]>of(new Object[] { "minecraft:efficiency", 4 }, new Object[] { "minecraft:unbreaking", 3 }),
        "minecraft:diamond_shovel", List.<Object[]>of(new Object[] { "minecraft:efficiency", 4 }, new Object[] { "minecraft:unbreaking", 3 }),
        "minecraft:diamond_helmet", List.<Object[]>of(new Object[] { "minecraft:unbreaking", 3 }),
        "minecraft:diamond_chestplate", List.<Object[]>of(new Object[] { "minecraft:unbreaking", 3 }),
        "minecraft:diamond_boots", List.<Object[]>of(new Object[] { "minecraft:unbreaking", 3 }),
        "minecraft:diamond_axe", List.<Object[]>of(new Object[] { "minecraft:unbreaking", 3 }));
    private final java.util.Set<String> extraSkip = new java.util.HashSet<>();
    Extra nextExtra(Minecraft c) { var l = extras(c); return l.isEmpty() ? null : l.getFirst(); }
    List<Extra> extras(Minecraft c) {
        var out = new ArrayList<Extra>();
        if (extraSkip.contains("*")) return out;
        var picks = new ArrayList<ItemStack>();
        for (var s : all(c)) {
            if (!PIECES.contains(id(s)) || !ready(s)) continue;
            if (id(s).equals("minecraft:diamond_pickaxe")) picks.add(s);
            for (var w : WANT.getOrDefault(id(s), List.of())) {
                var e = new Extra(s, (String) w[0], (Integer) w[1]);
                if (Stations.level(s, e.ench()) < e.lv() && !extraSkip.contains(e.key())) out.add(e);
            }
        }
        if (picks.size() >= 2) {
            boolean fort = picks.stream().anyMatch(p -> Stations.level(p, "minecraft:fortune") > 0), silk = picks.stream().anyMatch(p -> Stations.level(p, "minecraft:silk_touch") > 0);
            for (var p : picks) {
                if (Stations.level(p, "minecraft:fortune") > 0 || Stations.level(p, "minecraft:silk_touch") > 0) continue;
                var e = !fort ? new Extra(p, "minecraft:fortune", 3) : !silk ? new Extra(p, "minecraft:silk_touch", 1) : null;
                if (e == null) continue;
                if (e.ench().endsWith("fortune")) fort = true; else silk = true;
                if (!extraSkip.contains(e.key())) out.add(e);
            }
        }
        return out;
    }
    private int bookCount(Minecraft c, String ench, int lv) { return Skills.count(c, s -> s.is(Items.ENCHANTED_BOOK) && Stations.level(s, ench) >= lv); }
    /** Eerst alle books kopen in één keer bij de librarians, daarna alles op het anvil (gezien: per book heen en weer, 2 minuten per stuk). */
    private void extra(Minecraft c, Extra ignored) {
        var list = extras(c);
        // Weinig emeralds: het belangrijkste eerst, Silk Touch als laatste.
        var prio = List.of("minecraft:sharpness", "minecraft:fortune", "minecraft:efficiency", "minecraft:unbreaking", "minecraft:silk_touch");
        list.sort(java.util.Comparator.comparingInt(e -> { int k = prio.indexOf(e.ench()); return k < 0 ? 99 : k; }));
        var groups = new java.util.LinkedHashMap<String, Integer>();
        for (var e : list) groups.merge(e.ench() + "#" + e.lv(), 1, Integer::sum);
        for (var g : groups.entrySet()) {
            String ench = g.getKey().split("#")[0]; int lv = Integer.parseInt(g.getKey().split("#")[1]);
            int miss = g.getValue() - bookCount(c, ench, lv);
            if (miss <= 0) continue;
            String gkey = "extra koop " + ench.replace("minecraft:", "") + " " + lv;
            if (fails.getOrDefault(gkey, 0) >= 2) {
                for (var e : list) if (e.ench().equals(ench) && e.lv() == lv && bookCount(c, ench, lv) == 0) { extraSkip.add(e.key()); skipped.add(e.key().substring(6) + " (geen book te koop)"); }
                b.sayGear("Geen " + ench.replace("minecraft:", "") + " " + lv + " book te koop; ik sla het over.");
                return;
            }
            int em = Math.min(64, 25 * miss);
            if (count(c, "minecraft:emerald") < em && fails.getOrDefault("emeralds halen", 0) < 2) { var f = b.fetchTask(c, "minecraft:emerald", em - count(c, "minecraft:emerald")); if (f != null) { start("emeralds halen", f); return; } }
            if (count(c, "minecraft:book") < miss && fails.getOrDefault("books halen", 0) < 2) { var f = b.fetchTask(c, "minecraft:book", miss - count(c, "minecraft:book")); if (f != null) { start("books halen", f); return; } }
            // Geen kist met books bekend: zelf maken (3 paper en 1 leather).
            if (count(c, "minecraft:book") < miss && fails.getOrDefault("books maken", 0) < 2) { start("books maken", b.makeTask(c, new Plan.Maak("book", miss - count(c, "minecraft:book")))); return; }
            subKey = gkey; sub = new Stations.Trade(ench, lv, miss, b.placeLike("villager", "librarian", "trading", "handel"));
            Log.d("GEAR", "start: " + gkey + " (" + miss + "x)");
            return;
        }
        for (var ex : list) {
            final String ench = ex.ench(); final int lv = ex.lv();
            if (bookCount(c, ench, lv) == 0) continue;
            String key = ex.key();
            if (fails.getOrDefault(key, 0) >= 2) { extraSkip.add(key); skipped.add(key.substring(6)); b.sayGear("'" + key.substring(6) + "' lukte niet; ik sla het over."); return; }
            final String piece = id(ex.stack()); final String sig = Stations.enchants(ex.stack());
            final String nice = piece.replace("minecraft:", "").replace('_', ' ') + " + " + ench.replace("minecraft:", "") + " " + lv;
            if (c.player.experienceLevel < 15) { toFarm(c, 30); return; }
            if (unwear(c, ex.stack())) return;
            subKey = key;
            // Een anvil vlakbij (bv. in de hal) is ook goed; anders naar die bij de xp farm.
            boolean near = Stations.find(c, "minecraft:anvil", 24) != null || Stations.find(c, "minecraft:chipped_anvil", 24) != null || Stations.find(c, "minecraft:damaged_anvil", 24) != null;
            sub = new Skills.Seq(List.of(near ? new Skills.Wait(0) : nearXp(c), new Stations.Anvil(s -> id(s).equals(piece) && Stations.enchants(s).equals(sig),
                s -> s.is(Items.ENCHANTED_BOOK) && Stations.level(s, ench) >= lv, nice)));
            Log.d("GEAR", "start: " + key + " (anvil)");
            return;
        }
        // Niets meer te doen met wat ik heb: de rest overslaan.
        extraSkip.add("*");
    }
    /** Naar de xp-farm voor levels, maar eerst armor aan (gezien 23-12: zonder armor van 20 naar 5 levens door de guardians). */
    private void toFarm(Minecraft c, int lv) {
        boolean bare = false;
        for (var st : c.player.getInventory().getNonEquipmentItems()) {
            if (st.isEmpty()) continue;
            var eq = c.player.getEquipmentSlotForItem(st);
            if (eq.isArmor() && c.player.getItemBySlot(eq).isEmpty()) bare = true;
        }
        if (bare && fails.getOrDefault("aantrekken", 0) == 0) { start("aantrekken", new Wear()); return; }
        if (c.player.getHealth() < 12) { start("bijkomen", new Skills.Wait(20)); return; }
        var t = b.levelsTask(c, lv);
        start("levels halen", t != null ? t : Skills.failing("Ik ken geen xp farm."));
    }
    /** Draag ik dit stuk? Dan eerst uittrekken (pas vlak voor de tafel, het anvil of de grindstone: die pakken alleen uit
     * de inventaris). Gezien 23-12: eerder uittrekken en dan voor de levels weer aantrekken liep eindeloos rond. */
    private boolean unwear(Minecraft c, ItemStack work) {
        // Het resultaat van tafel, anvil en grindstone moet ergens heen: minstens één vrij vak.
        boolean free = false; for (int k = 0; k < 36; k++) if (c.player.getInventory().getItem(k).isEmpty()) free = true;
        if (!free) {
            // Liefst in een kist vlakbij (de kist naast de tafel); weggooien raapt hij meteen weer op.
            var farm = b.xpFarm();
            var box = farm != null && c.player.blockPosition().distSqr(farm) < 16 * 16 ? b.chestNear(c, 10) : null; // alleen de kist bij de farm, niet die van je villagers
            if (box != null && fails.getOrDefault("rommel wegleggen", 0) < 2) { start("rommel wegleggen", new Skills.Chest(box, false, Gear::junk, 64 * 4, "Rommel in de kist leggen")); return true; }
            start("ruimte maken", new Unwear(null)); return true;
        }
        for (var sl : net.minecraft.world.entity.EquipmentSlot.values())
            if (sl.isArmor() && c.player.getItemBySlot(sl) == work) { start("uittrekken", new Unwear(sl)); return true; }
        return false;
    }
    private int prep = -1;
    /** Eerst alles in één keer pakken (stukken, lapis, emeralds, books, eten), dan de lege vakken vullen met dirt: anders raapt
     * hij in de xp-farm alle guardian drops op en zit zijn inventaris vol (timon 23-12). Geeft de gestarte taak, of null als klaar. */
    private Skills.Task prep(Minecraft c) {
        while (prep < 100) {
            int k = prep++;
            Skills.Task t = null; String key = null;
            if (k < PIECES.size()) {
                String piece = PIECES.get(k);
                int need = 0; for (int j = 0; j <= k; j++) if (PIECES.get(j).equals(piece)) need++;
                if (count(c, piece) + worn(c, piece) < need) { t = b.fetchTask(c, piece, 1); key = "halen"; }
            } else if (k == 20) { if (count(c, "minecraft:lapis_lazuli") < 32) { t = b.fetchTask(c, "minecraft:lapis_lazuli", 64 - count(c, "minecraft:lapis_lazuli")); key = "lapis halen"; } }
            else if (k == 21) { int e = 20 * toBuy(c) - count(c, "minecraft:emerald"); if (e > 0) { t = b.fetchTask(c, "minecraft:emerald", e); key = "emeralds halen"; } }
            else if (k == 22) { int n = toBuy(c) == 0 ? 0 : toBuy(c) + 1 - count(c, "minecraft:book"); if (n > 0) { t = b.fetchTask(c, "minecraft:book", n); key = "books halen"; } }
            else if (k == 23) {
                if (Skills.count(c, Skills::food) < 16) for (var f : List.of("minecraft:cooked_porkchop", "minecraft:cooked_beef", "minecraft:golden_carrot", "minecraft:bread", "minecraft:baked_potato", "minecraft:cooked_mutton", "minecraft:cooked_chicken",
                        "minecraft:cooked_cod", "minecraft:cooked_salmon", "minecraft:pumpkin_pie", "minecraft:apple", "minecraft:carrot", "minecraft:potato", "minecraft:melon_slice", "minecraft:sweet_berries")) {
                    t = b.fetchTask(c, f, 32); if (t != null) { key = "eten halen"; break; }
                }
            } else if (k >= 30 && k < 30 + PIECES.size()) {
                // Wat er niet in een kist lag: craften (diamonds uit je kisten).
                String piece = PIECES.get(k - 30);
                int need = 0; for (int j = 0; j <= k - 30; j++) if (PIECES.get(j).equals(piece)) need++;
                if (count(c, piece) + worn(c, piece) < need) { t = b.makeTask(c, new Plan.Maak(piece.replace("minecraft:", ""), 1)); key = "craften"; }
            } else if (k == 60) {
                int free = 0; for (int j = 0; j < 36; j++) if (c.player.getInventory().getItem(j).isEmpty()) free++;
                free = Math.max(0, free - 3); // drie vakken vrij voor wat er bij het enchanten, ruilen en craften bijkomt
                // Alles al Mending? Dan komen er books bij (ruilen) en hoeft hij niet lang in de farm: niet vullen
                // (gezien: 320 cobblestone gepakt en daarna op de vloer van de hal gegooid).
                boolean allReady = true; for (var pc : PIECES) if (all(c).stream().noneMatch(st -> id(st).equals(pc) && ready(st))) allReady = false;
                if (allReady) free = 0;
                if (free > 0) for (var f : List.of("minecraft:dirt", "minecraft:cobblestone", "minecraft:netherrack", "minecraft:cobbled_deepslate")) {
                    t = b.fetchTask(c, f, free * 64, 64); if (t != null) { key = "vakken vullen met " + f.replace("minecraft:", ""); break; } // alleen vlakbij
                }
            }
            if (t != null) { var tt = new Skills.Optional(t, key); start(key, tt); return tt; }
        }
        return null;
    }
    private int worn(Minecraft c, String id) { int n = 0; for (var sl : net.minecraft.world.entity.EquipmentSlot.values()) if (sl.isArmor() && id(c.player.getItemBySlot(sl)).equals(id)) n++; return n; }
    /** Hoeveel Mending-books ik nog moet kopen: Mending-books die ik al bij me heb tellen mee (gezien: hij ging met 6 op zak naar de hal). */
    private int toBuy(Minecraft c) {
        int n = 0; var have = new HashMap<String, Integer>();
        for (var s : all(c)) if (Skills.mending(s)) have.merge(id(s), 1, Integer::sum);
        for (int k = i; k < PIECES.size(); k++) { var p = PIECES.get(k); if (have.getOrDefault(p, 0) > 0) have.merge(p, -1, Integer::sum); else n++; }
        return Math.max(0, n - books(c, MENDING));
    }
    /** Hoeveel stukken nog Mending nodig hebben (zoveel boeken in één keer kopen). */
    private int remaining(Minecraft c) {
        int n = 0; var have = new HashMap<String, Integer>();
        for (var s : all(c)) if (Skills.mending(s)) have.merge(id(s), 1, Integer::sum);
        for (int k = i; k < PIECES.size(); k++) { var p = PIECES.get(k); if (have.getOrDefault(p, 0) > 0) have.merge(p, -1, Integer::sum); else n++; }
        return Math.max(1, n);
    }
    /** De enchantment table, grindstone en het anvil staan bij de xp-farm: daarheen als ik niet in de buurt ben. */
    private Skills.Task nearXp(Minecraft c) {
        var farm = b.xpFarm();
        if (farm == null || Stations.find(c, "minecraft:enchanting_table", 24) != null || c.player.blockPosition().distSqr(farm) < 32 * 32) return new Skills.Wait(0);
        return Skills.travel(c, farm, "de xp farm");
    }
    private void start(String key, Skills.Task t) { subKey = key; sub = t; Log.d("GEAR", (i < PIECES.size() ? PIECES.get(i).replace("minecraft:", "") + ": " : "") + key); }

    /** Daarna (timon: "de ancient debris komt pas op het laatste"): stuk voor stuk naar netherite. Belangrijkste eerst, zodat
     * er bij te weinig debris toch het meeste netherite is. Ingots maken uit scrap en gold; ontbreekt er scrap, dan haalt
     * hij ancient debris in de nether (zelf graven moet aan staan). */
    static final class Netherite implements Skills.Task {
        static final List<String> ORDER = List.of("minecraft:diamond_chestplate", "minecraft:diamond_leggings", "minecraft:diamond_helmet",
            "minecraft:diamond_boots", "minecraft:diamond_sword", "minecraft:diamond_pickaxe", "minecraft:diamond_axe", "minecraft:diamond_shovel", "minecraft:diamond_pickaxe");
        private final Brain b; private Skills.Task sub; private String subKey = ""; private int i, done; private final Map<String, Integer> fails = new HashMap<>();
        private final List<String> skipped = new ArrayList<>(); private boolean worn;
        Netherite(Brain b) { this.b = b; }
        public String titel() { return "Netherite (" + Math.min(i + 1, ORDER.size()) + "/" + ORDER.size() + (sub != null ? ": " + sub.titel() : "") + ")"; }
        public String doing() { return sub != null ? sub.doing() : "volgende stap kiezen"; }
        public void reset() { if (sub != null) sub.reset(); }
        @Override public boolean unstick(String why) { return sub != null && sub.unstick(why); }
        private void start(String key, Skills.Task t) { subKey = key; sub = t; Log.d("GEAR", "netherite " + (i < ORDER.size() ? ORDER.get(i).replace("minecraft:diamond_", "") + ": " : "") + key); }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (sub != null) {
                var s = sub.tick(c, h);
                if (s.state() == Skills.State.BEZIG) return s;
                sub = null;
                if (s.state() == Skills.State.MISLUKT) {
                    int f = fails.merge(subKey, 1, Integer::sum);
                    Log.d("GEAR", "netherite stap " + subKey + " lukte niet (" + f + "x): " + s.info());
                    if (f >= 3 && !subKey.equals("debris graven") && !subKey.equals("spullen thuislaten")) { skipped.add(ORDER.get(Math.min(i, ORDER.size() - 1)) + " (" + subKey + ")"); i++; fails.clear(); }
                }
                return Skills.Status.BUSY;
            }
            if (c.gui.screen() != null && !(c.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)) { Hands.closeScreen(c); return Skills.Status.BUSY; }
            if (i >= ORDER.size()) {
                if (!worn) { worn = true; start("aantrekken", new Wear()); return Skills.Status.BUSY; }
                return Skills.Status.done(done + " stuks naar netherite." + (skipped.isEmpty() ? "" : " Niet gelukt: " + String.join(", ", skipped)));
            }
            String piece = ORDER.get(i), nether = piece.replace("diamond_", "netherite_");
            int need = 0; for (int k = 0; k <= i; k++) if (ORDER.get(k).equals(piece)) need++;
            int have = 0; boolean dia = false;
            for (var s : all(c)) { if (id(s).equals(nether)) have++; if (id(s).equals(piece)) dia = true; }
            if (have >= need) { i++; fails.clear(); return Skills.Status.BUSY; }
            if (!dia) { skipped.add(piece + " (geen diamond versie)"); i++; return Skills.Status.BUSY; }
            // Eerst alle ancient debris (timon: "de ancient debris komt pas op het laatste"), en templates, gold en scrap
            // laat ik thuis tot de debris er is: sterf ik in de nether, dan ben ik die niet kwijt.
            int rem = 0; for (int k = i; k < ORDER.size(); k++) rem++;
            rem -= have;
            int scrapAll = Skills.count(c, Skills.item("minecraft:netherite_scrap")) + Skills.count(c, Skills.item("minecraft:ancient_debris")) + b.known("minecraft:netherite_scrap") + b.known("minecraft:ancient_debris")
                + 4 * (Skills.count(c, Skills.item("minecraft:netherite_ingot")) + b.known("minecraft:netherite_ingot"));
            if (scrapAll < 4 * rem && fails.getOrDefault("debris graven", 0) < 3) {
                java.util.function.Predicate<net.minecraft.world.item.ItemStack> precious = st -> st.is(net.minecraft.world.item.Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE) || st.is(net.minecraft.world.item.Items.GOLD_INGOT)
                    || st.is(net.minecraft.world.item.Items.NETHERITE_SCRAP) || st.is(net.minecraft.world.item.Items.NETHERITE_INGOT) || st.is(net.minecraft.world.item.Items.EMERALD);
                var box = Skills.count(c, precious) > 0 && fails.getOrDefault("spullen thuislaten", 0) < 2 ? b.chestNear(c, 32) : null;
                if (box != null) { start("spullen thuislaten", new Skills.Chest(box, false, precious, 64 * 27, "Templates en gold thuislaten")); return Skills.Status.BUSY; }
                start("debris graven", b.makeTask(c, new Plan.Maak("ancient_debris", Math.min(4 * rem - scrapAll, 16))));
                return Skills.Status.BUSY;
            }
            if (Skills.count(c, Skills.item("minecraft:netherite_upgrade_smithing_template")) < 1) {
                var f = b.fetchTask(c, "minecraft:netherite_upgrade_smithing_template", Math.min(ORDER.size() - i, 9));
                start("templates halen", f != null ? f : Skills.failing("Ik ken geen kist met netherite upgrade templates."));
                return Skills.Status.BUSY;
            }
            if (Skills.count(c, Skills.item("minecraft:netherite_ingot")) < 1) {
                if (Skills.count(c, Skills.item("minecraft:netherite_scrap")) < 4) {
                    var f = fails.getOrDefault("scrap halen", 0) == 0 ? b.fetchTask(c, "minecraft:netherite_scrap", 64) : null;
                    if (f != null) { start("scrap halen", f); return Skills.Status.BUSY; }
                }
                if (Skills.count(c, Skills.item("minecraft:gold_ingot")) < 4) {
                    var f = b.fetchTask(c, "minecraft:gold_ingot", 4 * (ORDER.size() - i));
                    start("gold halen", f != null ? f : Skills.failing("Ik ken geen kist met gold ingots."));
                    return Skills.Status.BUSY;
                }
                // Craften; mist er scrap, dan haalt Maak de ancient debris zelf (nether) en smelt hij die.
                start("ingot maken", b.makeTask(c, new Plan.Maak("netherite_ingot", 1)));
                return Skills.Status.BUSY;
            }
            // Gedragen armor eerst uittrekken (de smithing table pakt alleen uit de inventaris).
            for (var slot : new net.minecraft.world.entity.EquipmentSlot[] { net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                    net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET }) {
                if (id(c.player.getItemBySlot(slot)).equals(piece)) { start("uittrekken", new Unwear(slot)); return Skills.Status.BUSY; }
            }
            if (Stations.find(c, "minecraft:smithing_table", 24) == null && Skills.count(c, Skills.item("minecraft:smithing_table")) == 0) {
                var f = b.fetchTask(c, "minecraft:smithing_table", 1);
                start("smithing table", f != null && fails.getOrDefault("smithing table", 0) == 0 ? f : b.makeTask(c, new Plan.Maak("smithing_table", 1)));
                return Skills.Status.BUSY;
            }
            start("smithing", new Stations.Smith(piece) {
                @Override public Skills.Status tick(Minecraft c2, Hands h2) { var st = super.tick(c2, h2); if (st.state() == Skills.State.KLAAR) done++; return st; }
            });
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
            "chestplate", Set.of("minecraft:unbreaking", "minecraft:mending"));
        static final Map<String, Integer> MAX = Map.of("minecraft:sharpness", 5, "minecraft:efficiency", 5, "minecraft:feather_falling", 4, "minecraft:sweeping_edge", 3,
            "minecraft:aqua_affinity", 1, "minecraft:protection", 4, "minecraft:unbreaking", 3);
        private final Brain b; private Skills.Task sub; private String key = ""; private final Map<String, Integer> fails = new HashMap<>();
        private final Set<String> bad = new HashSet<>(); private int phase, made, batch, junkBefore, fetchedFrom; private boolean worn, onlyApply, again; private BlockPos home;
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
        static int junkBooks(Minecraft c) { var all = all(c); int n = 0; for (var st : c.player.getInventory().getNonEquipmentItems()) if (st.is(Items.ENCHANTED_BOOK) && useless(all, st)) n++; return n; }
        private String anvilKey(ItemStack piece, ItemStack book) { return "anvil " + kind(piece) + " [" + Stations.enchants(piece) + "] + [" + Stations.enchants(book) + "]"; }
        /** Is er een book dat ik nog op een stuk kan zetten (en dat nog niet mislukte)? */
        private boolean anyUseful(Minecraft c) {
            for (var piece : all(c)) if (netherite(piece))
                for (var st : c.player.getInventory().getNonEquipmentItems())
                    if (st.is(Items.ENCHANTED_BOOK) && useful(piece, st)) { var k = anvilKey(piece, st); if (!bad.contains(k) && fails.getOrDefault(k, 0) < 1) return true; }
            return false;
        }
        public String titel() { return "Books enchanten (" + made + " gemaakt" + (sub != null ? ": " + sub.titel() : "") + ")"; }
        public String doing() { return sub != null ? sub.doing() : "volgende stap kiezen"; }
        public void reset() { if (sub != null) sub.reset(); }
        @Override public boolean unstick(String why) { return sub != null && sub.unstick(why); }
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
                if (plain == 0 && Skills.count(c, Skills.item("minecraft:lapis_lazuli")) < 60 && fails.getOrDefault("lapis halen", 0) < 2) { var f = b.fetchTask(c, "minecraft:lapis_lazuli", 64); if (f != null) { start("lapis halen", f); return Skills.Status.BUSY; } }
                if (plain == 0) { var f = fails.getOrDefault("books halen", 0) < 2 ? b.fetchTask(c, "minecraft:book", 20) : null; if (f != null) { start("books halen", f); return Skills.Status.BUSY; } phase = 1; return Skills.Status.BUSY; }
                if (Skills.count(c, Skills.item("minecraft:lapis_lazuli")) < 3) { var f = fails.getOrDefault("lapis halen", 0) < 2 ? b.fetchTask(c, "minecraft:lapis_lazuli", 64) : null; if (f != null) { start("lapis halen", f); return Skills.Status.BUSY; } phase = 1; return Skills.Status.BUSY; }
                if (fails.getOrDefault("enchanten", 0) >= 4 || fails.getOrDefault("levels halen", 0) >= 6) { phase = 1; return Skills.Status.BUSY; }
                var farmAt = b.xpFarm();
                boolean atFarm = farmAt != null && c.player.blockPosition().distSqr(farmAt) < 128 * 128;
                // Books die nergens op passen: nooit weggooien, en niet in de (volle) kist bij de farm. Bij de base wegleggen,
                // waar ik toch de volgende books haal.
                int junk = junkBooks(c);
                if (junk > 0 && !atFarm && fails.getOrDefault("books wegleggen", 0) < 3) {
                    junkBefore = junk; start("books wegleggen", b.storeTask(c, st -> st.is(Items.ENCHANTED_BOOK) && useless(all(Minecraft.getInstance()), st))); return Skills.Status.BUSY;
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
                var books = new ArrayList<ItemStack>(); for (var st : c.player.getInventory().getNonEquipmentItems()) if (st.is(Items.ENCHANTED_BOOK)) books.add(st);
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
                        a.maxCost = 39;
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
                order.sort(Comparator.comparingInt((net.minecraft.world.inventory.Slot sl) -> -sl.getItem().getCount()));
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
    static final class Wear implements Skills.Task {
        int t;
        public String titel() { return "Gear aantrekken"; }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (++t > 20 * 15) { Hands.closeScreen(c); return Skills.Status.done("Aantrekken: niet alles lukte."); }
            var p = c.player;
            var screen = c.gui.screen();
            boolean need = false;
            for (var s : p.getInventory().getNonEquipmentItems()) {
                var eq = s.isEmpty() ? null : p.getEquipmentSlotForItem(s);
                if (eq != null && eq.isArmor() && p.getItemBySlot(eq).isEmpty()) need = true;
            }
            if (!need) { if (screen != null) Hands.closeScreen(c); return Skills.Status.done("Gear aangetrokken."); }
            if (!(screen instanceof InventoryScreen inv)) { if (screen != null) Hands.closeScreen(c); else if (t % 10 == 1) h.tap(c, Hands.Key.INVENTARIS); return Skills.Status.BUSY; }
            if (t % 4 != 0) return Skills.Status.BUSY;
            for (var sl : inv.getMenu().slots) {
                var s = sl.getItem();
                if (sl.container != p.getInventory() || s.isEmpty() || sl.getContainerSlot() >= 36) continue;
                var eq = p.getEquipmentSlotForItem(s);
                if (eq.isArmor() && p.getItemBySlot(eq).isEmpty()) { Hands.click(c, sl, true); return Skills.Status.BUSY; }
            }
            return Skills.Status.BUSY;
        }
    }
}
