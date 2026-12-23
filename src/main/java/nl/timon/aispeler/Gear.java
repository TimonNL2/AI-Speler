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
                if (f >= 3) {
                    String piece = i < PIECES.size() ? PIECES.get(i) : "";
                    b.sayGear("Bij " + piece.replace("minecraft:", "") + " lukte '" + subKey + "' drie keer niet (" + s.info() + "); ik ga door met het volgende stuk.");
                    skipped.add(piece + " (" + subKey + ")");
                    i++; fails.keySet().removeIf(k -> true);
                }
            } else if (!s.info().isBlank()) Log.d("GEAR", s.info());
            return Skills.Status.BUSY;
        }
        if (c.gui.screen() != null && !(c.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)) { Hands.closeScreen(c); return Skills.Status.BUSY; }
        // Klaar met stukken: aantrekken.
        if (i >= PIECES.size()) {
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
        if (bad(work)) { start("grindstone", new Stations.Grind(s -> id(s).equals(piece) && bad(s), nice)); return Skills.Status.BUSY; }
        if (!work.isEnchanted()) {
            if (count(c, "minecraft:lapis_lazuli") < 3) { var f = b.fetchTask(c, "minecraft:lapis_lazuli", 64); start("lapis halen", f != null ? f : Skills.failing("Ik ken geen kist met lapis lazuli.")); return Skills.Status.BUSY; }
            if (c.player.experienceLevel < 30) { var t = b.levelsTask(c, 32); start("levels halen", t != null ? t : Skills.failing("Ik ken geen xp farm.")); return Skills.Status.BUSY; }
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
        if (c.player.experienceLevel < 12) { var t = b.levelsTask(c, 32); start("levels halen", t != null ? t : Skills.failing("Ik ken geen xp farm.")); return Skills.Status.BUSY; }
        start("anvil", new Skills.Seq(List.of(nearXp(c), new Stations.Anvil(s -> id(s).equals(piece) && s.isEnchanted() && !Skills.mending(s),
            s -> s.is(Items.ENCHANTED_BOOK) && Stations.level(s, MENDING) > 0, nice + " + mending"))));
        return Skills.Status.BUSY;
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
                if (eq != null && eq.isArmor() && p.getItemBySlot(eq).isEmpty() && s.isEnchanted()) need = true;
            }
            if (!need) { if (screen != null) Hands.closeScreen(c); return Skills.Status.done("Gear aangetrokken."); }
            if (!(screen instanceof InventoryScreen inv)) { if (screen != null) Hands.closeScreen(c); else if (t % 10 == 1) h.tap(c, Hands.Key.INVENTARIS); return Skills.Status.BUSY; }
            if (t % 4 != 0) return Skills.Status.BUSY;
            for (var sl : inv.getMenu().slots) {
                var s = sl.getItem();
                if (sl.container != p.getInventory() || s.isEmpty() || sl.getContainerSlot() >= 36) continue;
                var eq = p.getEquipmentSlotForItem(s);
                if (eq.isArmor() && p.getItemBySlot(eq).isEmpty() && s.isEnchanted()) { Hands.click(c, sl, true); return Skills.Status.BUSY; }
            }
            return Skills.Status.BUSY;
        }
    }
}
