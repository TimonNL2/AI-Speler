package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import java.util.*;

/** Oven en steenzaag bedienen zoals jij: erheen (of er een neerzetten), openen, met de muis de spullen in de vakjes
 * leggen, wachten of het recept aanklikken, en het resultaat eruit shift-klikken. */
final class Stations {
    /** De juiste taak voor een stap uit het craftplan. */
    static Skills.Task step(Crafting.Step s) {
        return switch (s.recipe().kind()) {
            case Recipes.SMELT -> new Smelt(s);
            case Recipes.CUT -> new Cut(s);
            case Recipes.STRIP -> new Strip(s);
            case Recipes.WET -> new Concrete(s);
            default -> new Workbench.Craft(s);
        };
    }

    /** Brandstof voor de oven: id → hoeveel items één stuk smelt. Beste eerst. */
    static final List<Map.Entry<String, Double>> FUELS = List.of(
        Map.entry("minecraft:coal_block", 80.0), Map.entry("minecraft:coal", 8.0), Map.entry("minecraft:charcoal", 8.0),
        Map.entry("minecraft:blaze_rod", 12.0), Map.entry("minecraft:dried_kelp_block", 20.0));
    static double fuelValue(String id) {
        for (var f : FUELS) if (f.getKey().equals(id)) return f.getValue();
        if (id.contains("crimson_") || id.contains("warped_")) return 0; // hout uit de nether brandt niet
        if (id.endsWith("_log") || id.endsWith("_wood") || id.endsWith("_stem") || id.endsWith("_hyphae") || id.endsWith("_planks")) return 1.5;
        return 0;
    }
    /** Welke brandstof en hoeveel voor n keer smelten, uit wat er is. Null als er niets geschikt is. */
    static Map.Entry<String, Integer> fuelFor(int n, Map<String, Integer> have) {
        Map.Entry<String, Integer> best = null;
        for (var f : FUELS) {
            int need = (int) Math.ceil(n / f.getValue());
            if (have.getOrDefault(f.getKey(), 0) >= need) return Map.entry(f.getKey(), need);
        }
        for (var e : have.entrySet()) {
            String id = e.getKey();
            if (fuelValue(id) == 1.5 && !id.contains("crimson") && !id.contains("warped")) {
                int need = (int) Math.ceil(n / 1.5);
                if (e.getValue() >= need && (best == null || e.getValue() > have.get(best.getKey()))) best = Map.entry(id, need);
            }
        }
        return best;
    }

    static boolean hopperAt(Minecraft c, BlockPos q) {
        for (var d : net.minecraft.core.Direction.values()) if (World.id(c.level.getBlockState(q.relative(d))).equals("minecraft:hopper")) return true;
        return !c.level.getEntitiesOfClass(net.minecraft.world.entity.vehicle.minecart.MinecartHopper.class, new net.minecraft.world.phys.AABB(q.below()).inflate(.5)).isEmpty();
    }
    /** Ovens die ik zelf neerzette (timon 25-12: "maak wel even een nieuwe eigen furnace ervoor"). Alleen die gebruik ik; die van jou niet. */
    static final Set<String> OWN = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static volatile boolean ownLoaded;
    private static java.nio.file.Path ownFile() {
        try { return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("aispeler").resolve("eigen-ovens.txt"); } catch (Throwable t) { return null; } }
    static boolean furnaceLike(String block) { return block.endsWith("furnace") || block.endsWith("smoker"); }
    private static String ownKey(Minecraft c, BlockPos q) { return c.level.dimension().identifier() + " " + q.getX() + " " + q.getY() + " " + q.getZ(); }
    static boolean own(Minecraft c, BlockPos q) {
        if (!ownLoaded) { ownLoaded = true; var f = ownFile(); try { if (f != null && java.nio.file.Files.exists(f)) OWN.addAll(java.nio.file.Files.readAllLines(f)); } catch (Exception ignored) {} }
        return OWN.contains(ownKey(c, q));
    }
    static void markOwn(Minecraft c, BlockPos q) {
        own(c, q); OWN.add(ownKey(c, q)); Log.d("OVEN", "eigen oven bij " + q.toShortString());
        var f = ownFile(); if (f == null) return;
        try { java.nio.file.Files.createDirectories(f.getParent()); java.nio.file.Files.write(f, OWN); } catch (Exception ignored) {}
    }
    /** Werkplekken waar ik net niet bij kon, met het moment; na 20 minuten mag het weer. */
    private static final Map<BlockPos, Long> BLOCKED = new java.util.concurrent.ConcurrentHashMap<>();
    private static boolean blocked(BlockPos p) { Long t = BLOCKED.get(p); return t != null && System.currentTimeMillis() - t < 20 * 60_000; }
    /** Zoeken kost 31.000 blokken per keer, en het rekenen aan porties vraagt het tientallen keren achter elkaar (test 2-1: het spel liep op een halve beeld per seconde): een seconde onthouden. */
    private static final Map<String, Object[]> GEVONDEN = new java.util.concurrent.ConcurrentHashMap<>();
    static BlockPos findKort(Minecraft c, String block, int r) {
        String k = block + r + c.player.blockPosition(); var v = GEVONDEN.get(k); long nu = System.currentTimeMillis();
        if (v != null && nu - (long) v[0] < 1000) return (BlockPos) v[1];
        if (GEVONDEN.size() > 64) GEVONDEN.clear(); var q = find(c, block, r); GEVONDEN.put(k, new Object[] { System.currentTimeMillis(), q }); return q;
    }
    static BlockPos find(Minecraft c, String block, int r) {
        var p = c.player.blockPosition(); BlockPos best = null; double bd = Double.MAX_VALUE;
        var m = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) for (int dy = -6; dy <= 6; dy++) for (int dz = -r; dz <= r; dz++) {
            if (!World.id(c.level.getBlockState(m.set(p.getX() + dx, p.getY() + dy, p.getZ() + dz))).equals(block)) continue;
            if (blocked(m)) continue;
            // Een oven met een hopper erboven, eronder of ernaast hoort bij een machine van jou: het resultaat zakt meteen weg
            // (gezien 25-12: glass verdween in timons kist, "Oven deed 15 s niets", 0 van 104).
            if (furnaceLike(block) && (hopperAt(c, m.immutable()) || !own(c, m.immutable()))) continue;
            double d = m.distSqr(p);
            if (d < bd) { bd = d; best = m.immutable(); }
        }
        return best;
    }

    /** Gemeenschappelijk: het blok vinden of neerzetten en openen. */
    private abstract static class Station implements Skills.Task {
        final String block; final String nice; BlockPos at, placing; Skills.Task sub; Skills.Open open; int ticks;
        Station(String block, String nice) { this.block = block; this.nice = nice; }
        public void reset() { sub = null; open = null; ticks = 0; }
        /** null = menu is open en klaar om te bedienen; anders de status om terug te geven. */
        Skills.Status reach(Minecraft c, Hands h, Class<?> menu) {
            if (sub != null) {
                var s = sub.tick(c, h);
                if (s.state() == Skills.State.BEZIG) return s;
                sub = null;
                if (placing != null) {
                    var real = Skills.PlaceAt.MOVED.getOrDefault(placing, placing);
                    if (furnaceLike(block) && World.id(c.level.getBlockState(real)).equals(block)) markOwn(c, real);
                    placing = null;
                }
                if (s.state() == Skills.State.MISLUKT) return s;
            }
            var screen = c.gui.screen();
            if (screen instanceof AbstractContainerScreen<?> cs && menu.isInstance(cs.getMenu())) {
                // In de xp farm raapt hij door: het vak van een stuk in de table of grindstone was al weer vol, en bij het
                // sluiten viel het op de grond (zo raakte op 24-12 een paar leggings kwijt). Hou twee vakken vrij.
                if (Resources.Toss.free(c) < 2 && cs.getMenu().getCarried().isEmpty()) {
                    Slot j = null;
                    for (var sl : cs.getMenu().slots) if (sl.container == c.player.getInventory() && sl.getContainerSlot() < 36 && Gear.junk(sl.getItem())
                        && (j == null || Workbench.id(j.getItem()).contains("prismarine_") && !Workbench.id(sl.getItem()).contains("prismarine_"))) j = sl;
                    if (j != null) { Log.d("GEAR", "vak vrijhouden: " + j.getItem().getCount() + "x " + Workbench.id(j.getItem()).replace("minecraft:", "") + " weggooien"); Hands.throwStack(c, j); return Skills.Status.BUSY; }
                }
                return null;
            }
            if (screen != null) { Hands.closeScreen(c); return Skills.Status.BUSY; }
            if (at == null || !World.id(c.level.getBlockState(at)).equals(block)) {
                at = find(c, block, 24); open = null;
                if (at == null) {
                    if (Skills.count(c, Skills.item(block)) == 0) return Skills.Status.fail("Geen " + nice + " in de buurt en ik heb er geen bij me.");
                    var spot = Skills.freeSpot(c);
                    if (spot == null) return Skills.Status.fail("Geen plek voor een " + nice + ".");
                    sub = new Skills.PlaceAt(spot, Skills.item(block), nice); placing = spot;
                    return Skills.Status.BUSY;
                }
            }
            if (open == null) open = new Skills.Open(at);
            var s = open.tick(c, h);
            if (s.state() == Skills.State.MISLUKT && block.equals("minecraft:grindstone") && elsewhere < 2) {
                // Kan ik er niet bij: een andere, of zelf een neerzetten (28-12: 24x "geen weg" naar de grindstone in de xp farm, boots nooit af).
                elsewhere++; BLOCKED.put(at.immutable(), System.currentTimeMillis()); open = null;
                Log.d("GEAR", "kom niet bij de " + nice + " op " + at.toShortString() + " (" + s.info() + "): een andere zoeken of zelf neerzetten");
                at = null;
                if (find(c, block, 24) == null && Skills.count(c, Skills.item(block)) == 0 && Resources.supply != null) sub = Resources.supply.apply("grindstone", 1);
                return Skills.Status.BUSY;
            }
            return s.state() == Skills.State.MISLUKT ? s : Skills.Status.BUSY;
        }
        private int elsewhere;
        static Slot invSlot(Minecraft c, AbstractContainerScreen<?> s, String id) {
            Slot best = null;
            for (var sl : s.getMenu().slots)
                if (sl.container == c.player.getInventory() && !sl.getItem().isEmpty() && Workbench.id(sl.getItem()).equals(id) && Owned.plain(sl.getItem()) && (best == null || sl.getItem().getCount() > best.getItem().getCount())) best = sl;
            return best;
        }
    }

    /** Smelten in een oven: ingrediënt en brandstof erin, wachten, resultaat eruit. Wat over is gaat terug. */
    static final class Smelt extends Station {
        final Crafting.Step step; final String in, out; final int want; int got, startCount = -1, idle, fuelPut, noFuel, fuelAsks; boolean finishing, askedOven, askedFuel;
        Smelt(Crafting.Step s) { super("minecraft:furnace", "oven"); step = s; in = s.chosen().getFirst(); out = s.recipe().result(); want = s.crafts() * s.recipe().count(); }
        public String titel() { return "Smelten: " + out.replace("minecraft:", "").replace('_', ' ') + " (" + got + "/" + want + ")"; }
        public String doing() { return "oven: " + got + " van " + want + " klaar"; }
        /** Laatste keer dat een oven iets opleverde of ik iets erin deed; tijdens het smelten. Voor Coach (timon 26-12: "zorg dat mijn AI kan ingrijpen"). */
        static volatile long progressT, activeT;
        static boolean stalled() { long now = System.currentTimeMillis(); return now - activeT < 5_000 && now - progressT > 120_000; }
        private long lastT; private int lastGot = -1;
        private long stallT; private int stallGot = -1, stalls;
        /** Na 30 s stilte een keer opnieuw openen, na 60 s stoppen. */
        static boolean stalled(long quiet, int stalls) { return quiet > (stalls == 0 ? 30_000 : 60_000); }
        private static String stackText(ItemStack st) { return st.isEmpty() ? "niets" : st.getCount() + "x " + Workbench.id(st).replace("minecraft:", ""); }
        public Skills.Status tick(Minecraft c, Hands h) {
            long now = System.currentTimeMillis(); activeT = now;
            if (sub != null) { lastT = 0; stallT = 0; } // coal halen of een oven neerzetten is geen stilstand
            if (lastT == 0 || got != lastGot) { lastT = now; lastGot = got; progressT = now; }
            // Een oven die 3 minuten niets oplevert (26-12: twee keer vast op 8/69, 13 min): stoppen, zodat de opdracht verder kan.
            if (sub == null && now - lastT > 180_000) {
                Log.d("OVEN", "3 min geen voortgang bij " + titel() + ": ik stop met deze oven");
                Brain.note("Oven gaf 3 minuten niets (" + titel() + ").");
                if (c.gui.screen() != null) Hands.closeScreen(c);
                return Skills.Status.fail("De oven gaf 3 minuten niets (" + got + "/" + want + " " + out.replace("minecraft:", "") + ").");
            }
            // Geen oven hier en geen bij me: eerst een maken (8 cobblestone).
            if (sub == null && c.gui.screen() == null && !askedOven && Resources.supply != null && Skills.count(c, Skills.item(block)) == 0 && find(c, block, 24) == null) {
                askedOven = true; Log.d("OVEN", "geen furnace hier: ik maak er een");
                sub = new Skills.Optional(Resources.supply.apply("furnace", 1), "Furnace maken");
            }
            var r = reach(c, h, AbstractFurnaceMenu.class);
            if (r != null) return r;
            var s = (AbstractContainerScreen<?>) c.gui.screen(); var m = (AbstractFurnaceMenu) s.getMenu();
            if (m.getStateId() == 0) return Skills.Status.BUSY; // inhoud nog niet binnen
            if (++ticks % 4 != 0) return Skills.Status.BUSY;
            if (startCount < 0) startCount = Skills.count(c, Skills.item(out));
            got = Math.max(0, Skills.count(c, Skills.item(out)) - startCount);
            var input = m.slots.get(0); var fuel = m.slots.get(1); var result = m.slots.get(2);
            // Een oven die aan staat geeft elke 10 s iets. Blijft het stil, dan opschrijven wat erin ligt, een keer opnieuw openen, en anders alles
            // eruit halen en stoppen (28-12: 3 minuten wachten en 12 ancient debris achtergelaten).
            if (got != stallGot || stallT == 0) { stallGot = got; stallT = now; stalls = 0; }
            if (!finishing && stalled(now - stallT, stalls)) {
                stalls++;
                Log.d("OVEN", "al " + (now - stallT) / 1000 + " s niets bij " + (at == null ? "?" : at.toShortString()) + ": invoer " + stackText(input.getItem()) + ", brandstof " + stackText(fuel.getItem()) + ", brandt " + m.isLit()
                    + ", aan de muis " + stackText(m.getCarried()) + ", vrije vakken " + Resources.Toss.free(c) + ", in tas " + Skills.count(c, Skills.item(in)) + "x " + in.replace("minecraft:", "") + ": " + (stalls == 1 ? "opnieuw openen" : "alles eruit en stoppen"));
                if (stalls == 1) { Hands.closeScreen(c); open = null; return Skills.Status.BUSY; }
                finishing = true;
            }
            if (!m.getCarried().isEmpty()) { putBack(c, m); return Skills.Status.BUSY; }
            if (!result.getItem().isEmpty()) { Hands.click(c, result, true); idle = 0; return Skills.Status.BUSY; }
            if (got >= want || finishing) {
                // Klaar (of niets meer te doen): wat over is terug in de inventaris.
                if (!input.getItem().isEmpty()) { Hands.click(c, input, true); return Skills.Status.BUSY; }
                Log.d("OVEN", "klaar bij " + (at == null ? "?" : at.toShortString()) + ": " + got + "/" + want + " " + out.replace("minecraft:", "") + ", brandstof over " + stackText(fuel.getItem()));
                Hands.closeScreen(c);
                return got >= want ? Skills.Status.done("") : Skills.Status.fail("Smelten van " + out.replace("minecraft:", "") + " stopte bij " + got + " van " + want + ".");
            }
            // Zonder brandstof leg ik er niets in.
            if (input.getItem().isEmpty() && !m.isLit() && fuel.getItem().isEmpty() && invMatch(c, s, st -> fuelValue(Workbench.id(st)) > 0) == null) {
                Hands.closeScreen(c); return fuel();
            }
            int left = want - got - (input.getItem().isEmpty() ? 0 : input.getItem().getCount());
            if (left > 0 && (input.getItem().isEmpty() || Workbench.id(input.getItem()).equals(in) && input.getItem().getCount() < input.getItem().getMaxStackSize())) {
                var from = invSlot(c, s, in);
                if (from != null) { Log.d("OVEN", "erin bij " + (at == null ? "?" : at.toShortString()) + ": " + stackText(from.getItem()) + ", er lag al " + stackText(input.getItem())); Hands.click(c, from, false); Hands.click(c, input, false); idle = 0; return Skills.Status.BUSY; }
            }
            boolean burning = m.isLit();
            int queued = input.getItem().isEmpty() ? 0 : input.getItem().getCount();
            if (!burning && fuel.getItem().isEmpty() && queued > 0) {
                // Brandstof: precies genoeg (rechtsklik = één stuk), uit de inventaris.
                String best = null; double v = 0;
                for (var sl : m.slots) if (sl.container == c.player.getInventory() && !sl.getItem().isEmpty() && fuelValue(Workbench.id(sl.getItem())) > v) { v = fuelValue(Workbench.id(sl.getItem())); best = Workbench.id(sl.getItem()); }
                if (best == null) {
                    // De invoer niet achterlaten (gezien: ancient debris bleef in de furnace liggen).
                    Hands.click(c, input, true);
                    if (++noFuel < 3) return Skills.Status.BUSY;
                    Hands.closeScreen(c); return fuel();
                }
                int need = Math.max(1, (int) Math.ceil(queued / v));
                var from = invSlot(c, s, best);
                if (from == null) { finishing = true; return Skills.Status.BUSY; }
                Log.d("OVEN", "brandstof bij " + (at == null ? "?" : at.toShortString()) + ": " + Math.min(need, from.getItem().getCount()) + " van " + stackText(from.getItem()) + " voor " + queued + " stuks");
                Hands.click(c, from, false);
                for (int i = 0; i < need && i < 64; i++) Hands.click(c, fuel, 1, false);
                return Skills.Status.BUSY;
            }
            if (queued == 0 && !burning && invSlot(c, s, in) == null) { finishing = true; return Skills.Status.BUSY; }
            if (++idle > 20 * 15 / 4) { finishing = true; Brain.note("Oven deed 15 s niets (" + titel() + ")."); }
            return Skills.Status.BUSY;
        }
        /** Brandstof op: eerst coal halen (uit een kist of zelf minen), daarna weer hier verder. */
        private Skills.Status fuel() {
            // Ruim genoeg in één keer, en mag tot drie keer (gezien 25-12: 1 coal gehaald, daarna weer zonder brandstof en 3,5 min stil).
            if (fuelAsks >= 3 || Resources.supply == null) return Skills.Status.fail("Geen brandstof voor de oven (kolen, houtskool of hout).");
            fuelAsks++; askedFuel = true; open = null; noFuel = 0; int n = Math.max(8, (want - got + 7) / 8 + 2);
            Log.d("OVEN", "geen brandstof: eerst " + n + " coal halen");
            sub = new Skills.Optional(Resources.supply.apply("coal", n), "Coal halen"); return Skills.Status.BUSY;
        }
    }

    /** De steenzaag: steen erin, het juiste recept aanklikken, resultaat eruit. */
    /** Strippen met een axe: een log (of wood) naast me neerzetten, met de axe rechtsklikken, hakken en oprapen. Per stuk. */
    static final class Strip implements Skills.Task {
        final String in, out; final int want; private int start = -1, fails, phase, moves, bucketTries; private boolean side; private net.minecraft.core.BlockPos spot; private Skills.Task sub; private Skills.ToHotbar fetch;
        /** Haalt een item uit een bekende kist (gezet door Brain). */
        static volatile java.util.function.Function<String, Skills.Task> fetchItem;
        /** Haalt n stuks uit bekende kisten (gezet door Brain). */
        static volatile java.util.function.BiFunction<String, Integer, Skills.Task> fetchN;
        Strip(Crafting.Step s) { in = s.chosen().getFirst(); out = s.recipe().result(); want = s.crafts() * s.recipe().count(); }
        /** Laatst bezig met een cobweb voor string: dan kiest bestTool het sword in plaats van de shears. */
        static volatile long webT;
        private boolean web() { return in.equals("minecraft:cobweb"); }
        private boolean wet() { return in.endsWith("_concrete_powder"); }
        private final java.util.Set<net.minecraft.core.BlockPos> bad = new java.util.HashSet<>();
        private int wetT; private boolean poured;
        public String titel() { return (web() ? "String maken: " : wet() ? "Concrete maken: " : "Strippen: ") +  ""  + out.replace("minecraft:", "") + " (" + got() + "/" + want + ")"; }
        private int got() { return start < 0 ? 0 : Math.max(0, Skills.count(net.minecraft.client.Minecraft.getInstance(), Skills.item(out)) - start); }
        public void reset() { sub = null; fetch = null; phase = 0; spot = null; }
        private boolean buiten;
        private net.minecraft.core.BlockPos pick(net.minecraft.client.Minecraft c) {
            var p = pick(c, true); return p != null || wet() && !buiten ? p : pick(c, false); // water gieten niet tussen de kisten: dan eerst naar open grond
        }
        private net.minecraft.core.BlockPos pick(net.minecraft.client.Minecraft c, boolean open) {
            var me = c.player.blockPosition();
            // Ook tussen bomen of op een helling een plek vinden (gezien 25-12: "Geen plek om een log neer te zetten").
            for (int r = 2; r <= 3; r++) for (int dy : new int[] { 0, -1, 1 }) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                var q = me.offset(dx, dy, dz);
                if (c.level.getBlockState(q).isAir() && c.level.getBlockState(q.above()).isAir() && c.level.getBlockState(q.below()).isFaceSturdy(c.level, q.below(), net.minecraft.core.Direction.UP) && !World.hot(c.level, q)
                    // Niet op een kist of shulker (gezien 25-12: steeds de cobweb bovenop een shulkerbox) en niet op een plek die al mislukte.
                    && c.level.getBlockEntity(q.below()) == null && !World.usable(c.level.getBlockState(q.below())) && !bad.contains(q) && (!open || roomy(c, q))) return q;
            }
            return null;
        }
        private int slotOf(net.minecraft.client.Minecraft c, String id) {
            var inv = c.player.getInventory(); int slot = -1;
            for (int i = 0; i < 36; i++) if (Workbench.id(inv.getItem(i)).equals(id) && (slot < 0 || i < 9 && slot >= 9)) slot = i;
            return slot;
        }
        /** Een volle bucket regelen: uit een kist, zelf maken, en dan vullen. */
        Skills.Task neem() { var t = sub; sub = null; side = false; return t; }
        Skills.Status vullen(net.minecraft.client.Minecraft c) {
            if (slotOf(c, "minecraft:bucket") < 0) {
                // Een bucket uit een kist halen (gezien 25-12: 49 buckets in een kist, toch opgegeven).
                if (bucketTries++ < 2 && fetchItem != null) {
                    var t = fetchItem.apply(bucketTries == 1 ? "water_bucket" : "bucket");
                    if (t != null) { Log.d("STRIPPEN", "geen bucket bij me, ik haal er een"); sub = new Skills.Optional(t, "Bucket halen"); side = true; wetT = 0; return Skills.Status.BUSY; }
                }
                // Die uit de kisten lukte niet (2-1: de enige lag in de nether): zelf een bucket maken.
                if (bucketTries++ < 4 && Resources.supply != null) { Log.d("STRIPPEN", "geen bucket te halen, ik maak er een"); sub = new Skills.Optional(Resources.supply.apply("bucket", 1), "Bucket maken"); side = true; wetT = 0; return Skills.Status.BUSY; }
                return Skills.Status.fail("Ik heb geen bucket om " + out.replace("minecraft:", "") + " nat te maken.");
            }
            sub = Resources.obtain("minecraft:water_bucket", 1, java.util.List.of()); side = sub != null; wetT = 0;
            return sub == null ? Skills.Status.fail("Ik vind geen water voor concrete.") : Skills.Status.BUSY;
        }
        /** Water op de powder gieten, wachten tot het concrete is, en het water terug in de bucket. */
        private Skills.Status pour(net.minecraft.client.Minecraft c, Hands h) {
            if (spot == null) { phase = 0; return Skills.Status.BUSY; }
            var above = spot.above();
            boolean water = c.level.getFluidState(above).isSource() && World.id(c.level.getBlockState(above)).equals("minecraft:water");
            // Eerst het laatste stromende water weg laten lopen: dat spoelde het gehakte blok weg (clienttest 2-1: 5 van de 8 over).
            if (World.id(c.level.getBlockState(spot)).equals(out) && !water && wetT < 120) { boolean nat = false; for (var q : net.minecraft.core.BlockPos.betweenClosed(spot.offset(-3, 0, -3), spot.offset(3, 1, 3))) nat |= !c.level.getFluidState(q).isEmpty() && !c.level.getFluidState(q).isSource(); if (nat) { wetT++; return Skills.Status.BUSY; } }
            if (World.id(c.level.getBlockState(spot)).equals(out) && !water) { phase = 2; poured = false; wetT = 0; return Skills.Status.BUSY; }
            if (++wetT > 200) { fails++; bad.add(spot); phase = 0; wetT = 0; return Skills.Status.fail("Concrete maken lukte hier niet (" + spot.toShortString() + ")."); }
            String need = water || World.id(c.level.getBlockState(spot)).equals(out) ? "minecraft:bucket" : "minecraft:water_bucket";
            int slot = slotOf(c, need);
            if (slot < 0 && need.equals("minecraft:water_bucket")) return vullen(c);
            if (slot < 0) return Skills.Status.fail("Mijn bucket is weg.");
            if (slot >= 9) { fetch = new Skills.ToHotbar(slot); return Skills.Status.BUSY; }
            h.hotbar(c, slot);
            var aim = water ? net.minecraft.world.phys.Vec3.atCenterOf(above) : new net.minecraft.world.phys.Vec3(spot.getX() + .5, spot.getY() + 1.0, spot.getZ() + .5);
            if (c.player.getEyePosition().distanceTo(aim) > 4.2) { sub = new Skills.Go(spot, "bij de powder"); side = true; return Skills.Status.BUSY; }
            boolean on = Skills.lookAt(c, spot, aim, 2);
            if (on && wetT % 10 == 5 && c.player.getInventory().getSelectedSlot() == slot) h.tap(c, Hands.Key.GEBRUIK);
            return Skills.Status.BUSY;
        }
        /** Open plek: geen kist, shulker of oven ernaast of eronder in de buurt (gezien 25-12: tussen shulkers en furnaces bij base1
         * lukte mikken niet, en de cobweb kwam ernaast terecht). */
        private static boolean roomy(net.minecraft.client.Minecraft c, net.minecraft.core.BlockPos q) {
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = -1; dy <= 1; dy++) {
                var n = q.offset(dx, dy, dz);
                if (n.equals(q.below())) continue;
                if (c.level.getBlockEntity(n) != null || World.usable(c.level.getBlockState(n))) return false;
                if (dy >= 0 && !(dx == 0 && dz == 0) && !c.level.getBlockState(n).getCollisionShape(c.level, n).isEmpty() && dy == 0) return false; // vrij rondom op dezelfde hoogte
            }
            return true;
        }
        public Skills.Status tick(net.minecraft.client.Minecraft c, Hands h) {
            if (start < 0) start = Skills.count(c, Skills.item(out));
            // Volle inventaris: het gestripte blok (of de string) kan ik niet oprapen. Eerst opruimen.
            if (phase == 0 && sub == null && fetch == null && Skills.free(c) < 2) return new Skills.Status(Skills.State.OPSLAG_NODIG, "Inventaris vol (" + titel() + ")");
            if (web() && phase == 2) webT = System.currentTimeMillis();
            if (got() >= want) return Skills.Status.done("");
            if (fails > 4) return Skills.Status.fail("Strippen lukte niet (" + got() + "/" + want + " " + out.replace("minecraft:", "") + ").");
            if (fetch != null) { var s = fetch.tick(c, h); if (s.state() == Skills.State.BEZIG) return s; fetch = null; if (s.state() == Skills.State.MISLUKT) fails++; return Skills.Status.BUSY; }
            if (sub != null) {
                var s = sub.tick(c, h);
                if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
                sub = null;
                // Een tussenstap (naar open grond, een bucket halen, naar de powder lopen) is geen fase: niet doortellen
                // (gezien 25-12: na het verplaatsen phase 1 zonder plek, NullPointerException en de hele lijst gestopt).
                if (side) { side = false; return Skills.Status.BUSY; }
                if (s.state() == Skills.State.MISLUKT) {
                    Log.d("STRIPPEN", "stap mislukt: " + s.info()); fails++;
                    // Niets achterlaten (gezien 25-12: losse cobwebs rond base1): wat ik neerzette weer weghalen.
                    var left = spot == null ? null : Skills.PlaceAt.MOVED.getOrDefault(spot, spot);
                    if (spot != null) bad.add(spot);
                    phase = 0; spot = null;
                    if (left != null) { String id = World.id(c.level.getBlockState(left)); if (id.equals(in) || id.equals(out)) {
                        final var lp = left;
                        sub = new Skills.Seq(List.of(Skills.area(lp, lp, bs -> World.id(bs).equals(in) || World.id(bs).equals(out), "Neergezet blok weer weghalen"), new Skills.Optional(new Skills.PickUp(lp), "Oprapen"))); phase = -1; } }
                    return Skills.Status.BUSY;
                }
                if (phase == -1) { phase = 0; return Skills.Status.BUSY; } // opgeruimd na een mislukte poging
                if (phase == 0 && spot != null) spot = Skills.PlaceAt.MOVED.getOrDefault(spot, spot); // kwam ernaast terecht: daar verder
                phase++;
                if (phase == 3) { phase = 0; spot = null; }
                return Skills.Status.BUSY;
            }
            switch (phase) {
                case 0 -> {
                    if (Skills.count(c, Skills.item(in)) <= 0) return Skills.Status.fail("Ik heb geen " + in.replace("minecraft:", "") + " om te strippen.");
                    // Eerst een volle bucket, dan pas neerzetten (2-1: de powder bleef tussen de kisten staan terwijl hij een bucket ging maken).
                    if (wet() && slotOf(c, "minecraft:water_bucket") < 0) return vullen(c);
                    spot = pick(c);
                    if (spot == null && moves < 3) {
                        // Te krap hier (bij een kistenmuur): eerst een stuk naar open grond (gezien 25-12: 4 keer meteen opgegeven bij de kisten).
                        moves++; var away = Wide.arrive(c, c.player.blockPosition().offset(moves * 7, 0, moves % 2 == 0 ? 7 : -7));
                        if (away != null) { Log.d("STRIPPEN", "te krap hier, ik ga naar " + away.toShortString()); var w = new Skills.Walk(away, 1.0, "open grond"); sub = c.player.blockPosition().distSqr(away) > 20 * 20 ? new Skills.Go(away, "open grond") : w; side = true; return Skills.Status.BUSY; }
                    }
                    // Overal kisten en ovens (2-1 bij de base: "Geen plek om de concrete powder neer te zetten", drie rondes lang): naar open gras.
                    if (spot == null && !buiten) { buiten = true; moves = 0; var gras = WheatPlot.verderop(c); if (gras != null) { Log.d("STRIPPEN", "hier geen plek, naar het gras bij " + gras.toShortString()); sub = new Skills.Go(gras, "open grond"); side = true; return Skills.Status.BUSY; } }
                    if (spot == null) { fails++; return Skills.Status.fail(wet() ? "Geen plek om de concrete powder neer te zetten." : "Geen plek om een log neer te zetten om te strippen."); }
                    sub = new Skills.PlaceAt(spot, Skills.item(in), in.replace("minecraft:", "") + " om te strippen");
                }
                case 1 -> {
                    if (web()) { phase = 2; return Skills.Status.BUSY; }
                    if (wet()) return pour(c, h);
                    var st = c.level.getBlockState(spot);
                    int slot = -1; var inv = c.player.getInventory();
                    for (int i = 0; i < 36; i++) { var it = inv.getItem(i); if (Workbench.id(it).endsWith("_axe") && !Skills.mine(it) && !GearSet.reserved(c, it)) { if (slot < 0 || i < 9 && slot >= 9) slot = i; } }
                    if (slot < 0) return Skills.Status.fail("Ik heb geen axe om " + in.replace("minecraft:", "") + " te strippen.");
                    if (slot >= 9) { fetch = new Skills.ToHotbar(slot); return Skills.Status.BUSY; }
                    if (World.id(st).equals(out)) { phase = 2; return Skills.Status.BUSY; }
                    h.hotbar(c, slot);
                    sub = new Skills.UseBlock(spot);
                }
                default -> {
                    var p = spot;
                    if (web()) {
                        webT = System.currentTimeMillis();
                        boolean sword = false; for (var it : c.player.getInventory().getNonEquipmentItems()) sword |= Workbench.id(it).endsWith("_sword") && !Skills.mine(it);
                        if (!sword) return Skills.Status.fail("Ik heb geen sword om string uit een cobweb te slaan.");
                        sub = new Skills.Seq(List.of(Skills.area(p, p, bs -> World.id(bs).equals("minecraft:cobweb"), "Cobweb kapotslaan voor string"), new Skills.Optional(new Skills.PickUp(p), "Oprapen")));
                        return Skills.Status.BUSY;
                    }
                    if (!World.id(c.level.getBlockState(p)).equals(out)) Log.d("STRIPPEN", "blok werd niet gestript: " + World.id(c.level.getBlockState(p)));
                    sub = new Skills.Seq(List.of(Skills.area(p, p, bs -> !bs.isAir() && bs.getFluidState().isEmpty(), "Gestript blok hakken"), new Skills.Optional(new Skills.PickUp(p), "Oprapen")));
                }
            }
            return Skills.Status.BUSY;
        }
    }

    static final class Cut extends Station {
        final Crafting.Step step; final String in, out; final int want; int got, startCount = -1, scrolled, tries;
        Cut(Crafting.Step s) { super("minecraft:stonecutter", "steenzaag"); step = s; in = s.chosen().getFirst(); out = s.recipe().result(); want = s.crafts() * s.recipe().count(); }
        public String titel() { return "Steenzaag: " + out.replace("minecraft:", "").replace('_', ' ') + " (" + got + "/" + want + ")"; }
        public Skills.Status tick(Minecraft c, Hands h) {
            var r = reach(c, h, StonecutterMenu.class);
            if (r != null) return r;
            var s = (AbstractContainerScreen<?>) c.gui.screen(); var m = (StonecutterMenu) s.getMenu();
            if (++ticks % 4 != 0) return Skills.Status.BUSY;
            if (startCount < 0) startCount = Skills.count(c, Skills.item(out));
            got = Math.max(0, Skills.count(c, Skills.item(out)) - startCount);
            var input = m.slots.get(StonecutterMenu.INPUT_SLOT); var result = m.slots.get(StonecutterMenu.RESULT_SLOT);
            if (!m.getCarried().isEmpty()) { putBack(c, m); return Skills.Status.BUSY; }
            if (got >= want || ++tries > 200) {
                if (!input.getItem().isEmpty()) { Hands.click(c, input, true); return Skills.Status.BUSY; }
                Hands.closeScreen(c);
                return got >= want ? Skills.Status.done("") : Skills.Status.fail("Steenzaag: " + got + " van " + want + " " + out.replace("minecraft:", "") + ".");
            }
            if (input.getItem().isEmpty() || !Workbench.id(input.getItem()).equals(in)) {
                if (!input.getItem().isEmpty()) { Hands.click(c, input, true); return Skills.Status.BUSY; }
                var from = invSlot(c, s, in);
                if (from == null) { Hands.closeScreen(c); return Skills.Status.fail("Ik heb geen " + in.replace("minecraft:", "") + " meer voor de steenzaag."); }
                Hands.click(c, from, false); Hands.click(c, input, false); scrolled = 0;
                return Skills.Status.BUSY;
            }
            if (!result.getItem().isEmpty() && Workbench.id(result.getItem()).equals(out)) { Hands.click(c, result, true); return Skills.Status.BUSY; }
            // Het recept in de lijst aanklikken (4 per rij, 3 rijen zichtbaar; verder: scrollen).
            var ctx = SlotDisplayContext.fromLevel(c.level);
            var list = m.getVisibleRecipes().entries();
            int idx = -1;
            for (int i = 0; i < list.size(); i++) {
                ItemStack st = list.get(i).recipe().optionDisplay().resolveForFirstStack(ctx);
                if (!st.isEmpty() && Workbench.id(st).equals(out)) { idx = i; break; }
            }
            if (idx < 0) { Hands.closeScreen(c); return Skills.Status.fail("De steenzaag kent geen recept voor " + out.replace("minecraft:", "") + " uit " + in.replace("minecraft:", "") + "."); }
            int row = idx / 4, left = Access.left(s), top = Access.top(s);
            int needScroll = Math.max(0, row - 2);
            if (scrolled < needScroll) { Hands.scroll(c, left + 60, top + 30, -1); scrolled++; return Skills.Status.BUSY; }
            Hands.clickAt(c, left + 52 + (idx % 4) * 16 + 8, top + 14 + (row - scrolled) * 18 + 9);
            return Skills.Status.BUSY;
        }
    }

    /** Een smeltmachine van jou: invoerkist en uitvoerkist (met labels zoals "smelter invoer" / "smelter uitvoer", of zelf
     * afgeleid uit wat jij erin en eruit haalde). soort: smelter (ovens), hoogoven (ertsen) of roker (eten). */
    record Machine(BlockPos in, BlockPos out, String soort, String naam) {
        boolean smelts(String input) {
            String i = input.replace("minecraft:", "");
            if (!Recipes.smeltable(i)) return false;
            return switch (soort) {
                case "hoogoven" -> i.startsWith("raw_") || i.endsWith("_ore") || i.equals("ancient_debris");
                case "roker" -> !i.contains("_ore") && !i.startsWith("raw_") && (i.startsWith("raw") || i.endsWith("beef") || i.endsWith("chicken") || i.endsWith("porkchop") || i.endsWith("mutton") || i.endsWith("rabbit") || i.endsWith("cod") || i.endsWith("salmon") || i.equals("potato") || i.equals("kelp"));
                default -> true;
            };
        }
    }
    /** Hoeveel extra ik erin doe: jouw smelter houdt soms items vast (in trechters en ovens), dus precies genoeg is te weinig. */
    static int margin(int n) { return n <= 0 ? 0 : Math.min(96, Math.max(2, (int) Math.ceil(n * .1))); }

    /** Smelten met jouw machine: invoer in de invoerkist (met marge), dan bij de uitvoerkist steeds het resultaat ophalen
     * en echt tellen. Komt er te weinig uit en heb ik nog invoer: bijvullen. Komt er lang niets meer: melden hoeveel het werd. */
    static final class MachineSmelt implements Skills.Task {
        final Machine m; final String in, out; final int want; private int start = -1, got, lastGot, idle, puts, polls, putFails, outFails, invBefore = -1; private Skills.Task sub; private boolean put, putting, checked;
        /** Wat ik in een smelter deed en er nog niet uit haalde (per uitvoerkist), met de tijd. Een nieuwe poging na een fout
         * vult dan niet opnieuw bij (gezien: 128 zand in de smelter voor een opdracht van 32, omdat de uitvoerkist niet open ging). */
        static final Map<net.minecraft.core.BlockPos, long[]> PENDING = new java.util.concurrent.ConcurrentHashMap<>();
        /** Smelter + invoer die het laatst te traag ging: 20 minuten de gewone oven gebruiken (gezien op Stonehaven: 5 van 10
         * coal kwamen nooit, en hij opende 4 minuten lang elke 6 s de uitvoerkist). */
        static final Map<String, Long> SLOW = new java.util.concurrent.ConcurrentHashMap<>();
        /** Stilstand onthouden over een herstart heen (gezien 25-12: na een herstart vulde hij de stille smelter weer met 18 ore). */
        private static java.nio.file.Path slowFile() {
            try { return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("aispeler").resolve("smelter-stil.txt"); } catch (Throwable t) { return null; } }
        private static volatile boolean slowLoaded;
        static void markSlow(Machine m, String in) {
            SLOW.put(m.out() + "|" + in, System.currentTimeMillis()); PROEF.add(m.out());
            Brain.note("De smelter geeft niets meer terug. Is de brandstof op?");
            var f = slowFile(); if (f == null) return;
            try { var sb = new StringBuilder(); for (var e : SLOW.entrySet()) sb.append(e.getValue()).append(' ').append(e.getKey()).append('\n');
                java.nio.file.Files.createDirectories(f.getParent()); java.nio.file.Files.writeString(f, sb); } catch (Exception e) { Log.d("SMELTER", "stilstand niet bewaard: " + e); }
        }
        private static void loadSlow() {
            if (slowLoaded) return; slowLoaded = true; var f = slowFile(); if (f == null) return;
            try { if (java.nio.file.Files.exists(f)) for (String l : java.nio.file.Files.readAllLines(f)) { int i = l.indexOf(' '); if (i > 0) SLOW.putIfAbsent(l.substring(i + 1), Long.parseLong(l.substring(0, i))); } } catch (Exception ignored) {}
        }
        /** "smelter aan": hij doet het weer, dus alles vergeten wat ik over stilstand wist. */
        static void clearSlow() { loadSlow(); SLOW.clear(); PENDING.clear(); PROEF.clear(); var f = slowFile(); try { if (f != null) java.nio.file.Files.deleteIfExists(f); } catch (Exception ignored) {} }
        static boolean slow(Machine m, String in) {
            loadSlow();
            // Stil voor het ene, dan ook voor het andere (gezien 25-12: stil met sand, daarna toch gevuld met quartz ore).
            long now = System.currentTimeMillis(); String pre = m.out() + "|";
            for (var e : SLOW.entrySet()) if (e.getKey().startsWith(pre) && now - e.getValue() < 30 * 60_000L) { Log.d("SMELTER", "smelter " + m.out().toShortString() + " overgeslagen: stil gezien om " + java.time.Instant.ofEpochMilli(e.getValue()) + " (" + e.getKey() + "); '@ai smelter aan' wist dat"); return true; }
            return false; } // 30 minuten: een vals oordeel kost dan niet de hele avond (29-12)
        private long lastGain; private int flushes; private boolean proef;
        private static final java.util.Set<net.minecraft.core.BlockPos> PROEF = java.util.concurrent.ConcurrentHashMap.newKeySet();
        /** Leeghaal-taak voor een (bijna) volle uitvoerkist, of null (gezet door Brain). Tweede argument: wat ik er nu uit wil. */
        static volatile java.util.function.BiFunction<net.minecraft.core.BlockPos, String, Skills.Task> clearOut;
        /** Iets dat smelt om vastzittende items door de smelter te spoelen (timon 23-12: "5 stacks cobblestone erin, dat spoelt
         * de rest weg"). Brandstof hoeft niet: dat doen zijn tapijt-dupers. */
        private Skills.Task flush(Minecraft c) {
            var mem = Memory.current; if (mem == null) return null;
            String dim = c.level.dimension().identifier().toString(); var me = c.player.blockPosition();
            int have = Skills.count(c, Skills.item("cobblestone"));
            var steps = new ArrayList<Skills.Task>();
            if (have < 320) {
                // Binnen 80 blokken (anders breken de dupers), en liefst een kist met genoeg (2-1: met 86 doorgespoeld, dat was te weinig; 5 stacks is goed).
                Memory.Chest best = null; double bd = Double.MAX_VALUE;
                for (var ch : mem.chests()) {
                    if (!ch.dim().equals(dim) || ch.items().getOrDefault("minecraft:cobblestone", 0) < 64 || !mem.mayTake(ch)) continue;
                    var q = new net.minecraft.core.BlockPos(ch.x(), ch.y(), ch.z());
                    if (q.equals(m.in()) || q.equals(m.out()) || World.hot(c.level, q)) continue;
                    double d = q.distSqr(me); if (q.distSqr(m.in()) > 80 * 80) continue;
                    if (ch.items().getOrDefault("minecraft:cobblestone", 0) < 320 - have) d += 1e6;
                    if (d < bd) { bd = d; best = ch; }
                }
                if (best == null && have == 0) return null;
                if (best != null) steps.add(new Skills.Chest(new net.minecraft.core.BlockPos(best.x(), best.y(), best.z()), true, Skills.item("cobblestone"), 320 - have, "Keien halen om de smelter door te spoelen"));
            }
            steps.add(new Skills.Later("Smelter doorspoelen", () -> { int n = Math.min(320, Skills.count(Minecraft.getInstance(), Skills.item("cobblestone")));
                return n <= 0 ? new Skills.Fail("geen keien om door te spoelen") : new Skills.Chest(m.in(), false, Skills.item("cobblestone"), n, "Smelter doorspoelen: " + n + "x cobblestone"); }));
            return new Skills.Seq(steps);
        }
        MachineSmelt(Crafting.Step s, Machine m) { this.m = m; in = s.chosen().getFirst(); out = s.recipe().result(); want = s.crafts() * s.recipe().count(); }
        public String titel() { return "Smelter" + (m.naam().isEmpty() ? "" : " " + m.naam()) + ": " + out.replace("minecraft:", "").replace('_', ' ') + " (" + got + "/" + want + ")"; }
        /** Na het vullen niet bij de smelter blijven wachten: Gather doet intussen de andere items en haalt het later op. */
        boolean defer, deferred;
        int want() { return want; }
        /** Alleen ophalen wat ik er eerder in deed. */
        boolean collects() { return collecting; }
        /** Hoe lang een item in deze smelter duurt (ms), gemeten tijdens het wachten. */
        private static volatile double msPer = 260; private long vulT;
        static long duur(int n) { return 10_000 + (long) (n * msPer); }
        private void meet() { if (want < 256 || vulT == 0 || got < want) return; double v = (double) (System.currentTimeMillis() - vulT) / got; msPer = polls >= 2 ? Math.max(40, Math.min(5000, v)) : Math.min(msPer, v) * .9; Log.d("SMELTER", "tempo " + (int) msPer + " ms per item"); }
        static MachineSmelt collect(MachineSmelt from) { var t = new MachineSmelt(from.m, from.in, from.out, from.want); t.put = t.collecting = true; t.vulT = from.vulT; t.putTotal = from.putTotal; return t; }
        private boolean collecting, stalled, probed; private int putTotal, probeGot; private Skills.Task probe;
        /** De smelter bewaakt zelf hoe lang het duurt (en gaat na 150 s naar een furnace): meekijken blijft er dan af. */
        private static volatile long activeT;
        static boolean active() { return System.currentTimeMillis() - activeT < 2000; }
        private MachineSmelt(Machine m, String in, String out, int want) { this.m = m; this.in = in; this.out = out; this.want = want; }
        public String doing() { return sub != null ? sub.titel() : "wachten op de smelter"; }
        public void reset() { if (sub != null) sub.reset(); }
        public Skills.Status tick(Minecraft c, Hands h) {
            activeT = System.currentTimeMillis();
            if (start < 0) start = Skills.count(c, Skills.item(out));
            int before = got;
            got = Math.max(0, Skills.count(c, Skills.item(out)) - start);
            if (got > before) { int dlt = got - before; PENDING.computeIfPresent(m.out(), (k, v) -> v[0] - dlt <= 0 ? null : new long[] { v[0] - dlt, v[1] }); }
            if (probe != null) { var s = probe.tick(c, h); if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s; probe = null; return Skills.Status.BUSY; }
            if (!checked) {
                checked = true;
                // Uitvoerkist bijna vol met iets anders (timon: zat vol met stone): eerst leeghalen en wegleggen.
                var co = clearOut; var t = co == null ? null : co.apply(m.out(), out);
                if (t != null) { sub = t; Log.d("SMELTER", "uitvoerkist bijna vol: eerst leeghalen"); }
                var p = PENDING.get(m.out());
                if (p != null && System.currentTimeMillis() - p[1] > 20 * 60_000L) { PENDING.remove(m.out()); p = null; }
                // Al lang (2,5 min) iets in de smelter en er komt niets uit: hij staat stil (gezien 25-12: steeds opnieuw "er zit nog
                // 115x van eerder", dus de wachttijd begon telkens opnieuw en de gewone oven kwam nooit). Meteen naar een gewone oven.
                // Een paar stuks over (de marge van een vorige stap, of al uit de uitvoer gepakt): geen stilstand (gezien 25-12: "2x
                // zonder uitvoer" waren de 2 extra logs van de lanterns, en dan ging hij voor niets een eigen oven maken).
                if (p != null && p[0] <= 32 && System.currentTimeMillis() - p[1] > 150_000L) { PENDING.remove(m.out()); p = null; }
                // Eerst in de uitvoerkist kijken: ligt mijn resultaat daar gewoon klaar, dan doet de smelter het.
                if (p != null && sub == null && System.currentTimeMillis() - p[1] > 150_000L && !probed) {
                    probed = true; checked = false; probeGot = Skills.count(c, Skills.item(out));
                    Log.d("SMELTER", p[0] + "x van eerder in de smelter: eerst in de uitvoerkist kijken");
                    probe = new Skills.Optional(new Skills.Chest(m.out(), true, Skills.item(out), (int) Math.min(p[0], want), "Kijken wat er klaar is in de smelter"), "Uitvoer bekijken");
                    return Skills.Status.BUSY;
                }
                if (probed && p != null && Skills.count(c, Skills.item(out)) > probeGot) { Log.d("SMELTER", "er lag resultaat klaar: de smelter werkt"); PENDING.remove(m.out()); p = null; }
                if (probed && p != null && System.currentTimeMillis() - p[1] > 150_000L) {
                    Log.d("SMELTER", "er zit al " + (System.currentTimeMillis() - p[1]) / 1000 + " s " + p[0] + "x in de smelter zonder uitvoer: hij staat stil, de rest doe ik in een gewone oven");
                    markSlow(m, in); PENDING.remove(m.out());
                    // Eerst mijn invoer terug uit de invoerkist (gezien 25-12: 115 sand bleef erin, de oven kreeg een portie van 7).
                    stalled = true;
                    sub = new Skills.Chest(m.in(), true, Skills.item(in), (int) Math.min(p[0], 27 * 64), "Mijn " + in.replace("minecraft:", "") + " terug uit de smelter");
                    return Skills.Status.BUSY;
                }
                if (p != null && p[0] >= want) { put = true; Log.d("SMELTER", "er zit nog " + p[0] + "x van eerder in de smelter: niet opnieuw vullen"); }
            }
            if (sub != null) {
                var s = sub.tick(c, h);
                if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
                sub = null;
                if (stalled) return Skills.Status.fail("De smelter staat stil (" + m.in().toShortString() + "): ik smelt " + in.replace("minecraft:", "") + " in een gewone oven.");
                // De invoer moet er echt in: lukte dat niet, opnieuw (en na twee keer mislukt). Anders telt oud resultaat
                // uit de uitvoerkist als "gesmolten" (gezien op Stonehaven: hij kwam niet bij de invoerkist en meldde 32/32).
                if (putting) {
                    putting = false;
                    int done = invBefore - Skills.count(c, Skills.item(in));
                    if (done > 0) { putTotal += done; if (vulT == 0) vulT = System.currentTimeMillis(); }
                    if (done > 0) PENDING.merge(m.out(), new long[] { done, System.currentTimeMillis() }, (a, b) -> new long[] { a[0] + b[0], b[1] });
                    if (done <= 0) {
                        put = false;
                        Log.d("SMELTER", "invoer lukte niet: " + s.info());
                        if (++putFails >= 2) return Skills.Status.fail("Ik kreeg het " + in.replace("minecraft:", "") + " niet in de smelter: " + s.info());
                    } else if (defer && !proef) { deferred = true; return Skills.Status.fail("de smelter is bezig met " + out.replace("minecraft:", "")); }
                    return Skills.Status.BUSY;
                }
                if (s.state() == Skills.State.MISLUKT && !(s.info() != null && s.info().startsWith("Niets"))) {
                    Log.d("SMELTER", "stap mislukt: " + s.info());
                    // Zit er nog iets van mij in, dan blijf ik hier (timon: anders breken de dupers; 26-12 vloog hij 300 blokken weg).
                    boolean inside = PENDING.get(m.out()) != null && System.currentTimeMillis() - PENDING.get(m.out())[1] < 10 * 60_000L;
                    if (inside) { Log.d("SMELTER", "uitvoerkist niet bereikt, maar er zit nog invoer in: ik blijf in de buurt en probeer opnieuw"); sub = new Skills.Wait(3); return Skills.Status.BUSY; }
                    if (s.info() != null && s.info().contains("niet zien of bereiken") && ++outFails >= 3)
                        return Skills.Status.fail("Ik kan niet bij de uitvoerkist van de smelter (" + m.out().toShortString() + "). Wat ik erin deed, zit er nog in.");
                    if (++idle > 6) return Skills.Status.fail("De smelter lukte niet: " + s.info());
                }
                return Skills.Status.BUSY;
            }
            // Alles binnen: wat er nu nog in zit is mijn marge, geen stilstand (29-12: 39 cobblestone over van 449, smelter 2 uur overgeslagen).
            if (got >= want) { meet(); PENDING.remove(m.out()); Log.d("SMELTER", "klaar: " + got + "/" + want + " " + out); return Skills.Status.done(""); }
            int inInv = Skills.count(c, Skills.item(in));
            if (got > 0) PROEF.remove(m.out());
            if (proef && got > 0 && inInv > 0) { proef = false; put = false; puts = 0; Log.d("SMELTER", "de proef lukte: nu de rest"); }
            if (!put) {
                // Eerste keer: wat nodig is plus de marge erin (wat ik heb).
                put = true; puts++;
                int n = Math.min(inInv, want - got + margin(want - got));
                // Stond hij net stil, dan eerst een stapel als proef, niet meteen alles.
                proef = PROEF.contains(m.out()); if (proef) n = Math.min(n, 64);
                var pend = PENDING.get(m.out()); if (pend != null) n = Math.max(0, n - (int) pend[0]);
                if (n <= 0 && pend != null) { Log.d("SMELTER", "er zit al " + pend[0] + "x in de smelter"); return Skills.Status.BUSY; }
                if (n <= 0) return Skills.Status.fail("Ik heb geen " + in.replace("minecraft:", "") + " om te smelten.");
                Log.d("SMELTER", "invoer " + n + "x " + in + " (nodig " + (want - got) + ", marge " + margin(want - got) + ") in " + m.in().toShortString());
                invBefore = inInv; putting = true;
                sub = new Skills.Chest(m.in(), false, Skills.item(in), n, "In de smelter: " + n + "x " + in.replace("minecraft:", ""));
                return Skills.Status.BUSY;
            }
            long now = System.currentTimeMillis();
            if (lastGain == 0) lastGain = now;
            if (got > lastGot) { lastGot = got; idle = 0; lastGain = now; }
            else if (polls > 0) idle++;
            // Lang niets nieuws (1 minuut na de eerste uitvoer, 2 minuten zonder): bijvullen als ik nog invoer heb en er
            // nog niets kwam, anders stoppen met wat er is en de rest in een gewone oven.
            // Er kwam wel iets, maar de rest blijft hangen: eerst doorspoelen met keien (ongeveer 5 stacks), dan nog een minuut.
            if (got > 0 && flushes == 0 && outFails == 0 && now - lastGain > 30_000) {
                var f = flush(c);
                if (f != null) { flushes++; lastGain = now; Log.d("SMELTER", "uitvoer blijft hangen (" + got + "/" + want + "): ik spoel de smelter door met keien"); sub = f; return Skills.Status.BUSY; }
            }
            if (now - lastGain > (got > 0 ? 60_000 : 120_000)) {
                // Er ging veel in en er kwam niets uit: niet bijvullen, want dan raakt er nog meer zoek (2-1: 2.850 erin en 8 minuten niets, de brandstof was op).
                if (got == 0 && inInv > 0 && puts < 2 && outFails == 0 && putTotal < 64) {
                    lastGain = now;
                    int n = Math.min(inInv, want - got + margin(want - got));
                    puts++; idle = 0;
                    Log.d("SMELTER", "te weinig uit de smelter (" + got + "/" + want + "), bijvullen met " + n);
                    sub = new Skills.Chest(m.in(), false, Skills.item(in), n, "Smelter bijvullen: " + n + "x " + in.replace("minecraft:", ""));
                    return Skills.Status.BUSY;
                }
                // Bijna alles kwam eruit (26-12: 109/110 zette de smelter 2 uur uit voor alle stone): goed, de smelter doet het gewoon.
                if (got > 0) { PENDING.remove(m.out()); Log.d("SMELTER", "bijna alles uit de smelter (" + got + "/" + want + "): de smelter werkt, ik ga door"); return Skills.Status.done("De smelter gaf " + got + " van " + want + " " + out.replace("minecraft:", "") + "."); }
                Log.d("SMELTER", "gestopt bij " + got + "/" + want + "; de rest van " + in + " doe ik 20 min in een gewone oven");
                markSlow(m, in); PENDING.remove(m.out());
                // Niets uitgekomen: mijn invoer weer uit de invoerkist (gezien 25-12: 249 sand bleef in de smelter, hij ging nieuw graven).
                if (got == 0 && !stalled && putTotal > 0) { stalled = true; sub = new Skills.Chest(m.in(), true, Skills.item(in), putTotal, "Mijn " + in.replace("minecraft:", "") + " terug uit de smelter"); return Skills.Status.BUSY; }
                return got > 0 ? Skills.Status.done("De smelter gaf " + got + " van " + want + " " + out.replace("minecraft:", "") + ".")
                    : Skills.Status.fail("Er kwam niets uit de smelter (" + out.replace("minecraft:", "") + "). Heeft hij brandstof?");
            }
            // Om de paar seconden de uitvoer leeghalen.
            polls++;
            // Niet elke 6 s: steeds iets langer wachten (4, 7 en dan 10 s), zodat hij je kisten niet blijft openklikken.
            sub = new Skills.Seq(List.of(new Skills.Wait(collecting && polls == 1 ? 0 : Math.min(10, 1 + 3 * polls)),
                new Skills.Chest(m.out(), true, Skills.item(out), want - got, "Uit de smelter: " + out.replace("minecraft:", "") + " (" + got + "/" + want + ")")));
            return Skills.Status.BUSY;
        }
    }

    // ------------------------------------------------------------------ enchanten (timon 23-12: "full gear, fully enchanted")
    /** Enchant-niveau van een item (of van een boek) voor een enchant-id als "minecraft:mending". */
    static int level(ItemStack s, String ench) {
        int best = 0;
        for (var comp : List.of(net.minecraft.core.component.DataComponents.ENCHANTMENTS, net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS)) {
            var e = s.get(comp); if (e == null) continue;
            for (var en : e.entrySet()) if (en.getKey().getRegisteredName().equals(ench)) best = Math.max(best, en.getIntValue());
        }
        return best;
    }
    static Map<String, Integer> enchantsOf(ItemStack s) {
        var out = new java.util.LinkedHashMap<String, Integer>();
        for (var comp : List.of(net.minecraft.core.component.DataComponents.ENCHANTMENTS, net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS)) {
            var e = s.get(comp); if (e == null) continue;
            for (var en : e.entrySet()) out.merge(en.getKey().getRegisteredName(), en.getIntValue(), Math::max);
        }
        return out;
    }
    static String enchants(ItemStack s) {
        var out = new ArrayList<String>();
        for (var comp : List.of(net.minecraft.core.component.DataComponents.ENCHANTMENTS, net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS)) {
            var e = s.get(comp); if (e == null) continue;
            for (var en : e.entrySet()) out.add(en.getKey().getRegisteredName().replace("minecraft:", "") + " " + en.getIntValue());
        }
        return String.join(", ", out);
    }
    static Slot invMatch(Minecraft c, AbstractContainerScreen<?> s, java.util.function.Predicate<ItemStack> what) {
        for (var sl : s.getMenu().slots) if (sl.container == c.player.getInventory() && !sl.getItem().isEmpty() && what.test(sl.getItem())) return sl;
        return null;
    }

    /** Enchantment table: het item erin, lapis erbij, de bovenste (duurste) optie aanklikken, item eruit. */
    static final class Enchant extends Station {
        final java.util.function.Predicate<ItemStack> what; final String nice; int waited, clicks; boolean clicked; private String before;
        Enchant(java.util.function.Predicate<ItemStack> what, String nice) { super("minecraft:enchanting_table", "enchantment table"); this.what = what; this.nice = nice; }
        /** Alleen de onderste optie (30 levels): voor books, de rest is zonde van het book. */
        boolean onlyTop;
        public String titel() { return "Enchanten: " + nice; }
        public Skills.Status tick(Minecraft c, Hands h) {
            var r = reach(c, h, net.minecraft.world.inventory.EnchantmentMenu.class);
            if (r != null) return r;
            var s = (AbstractContainerScreen<?>) c.gui.screen(); var m = (net.minecraft.world.inventory.EnchantmentMenu) s.getMenu();
            if (++ticks % 4 != 0) return Skills.Status.BUSY;
            var item = m.slots.get(0); var lapis = m.slots.get(1);
            if (!m.getCarried().isEmpty()) { putBack(c, m); return Skills.Status.BUSY; }
            if (!item.getItem().isEmpty() && (item.getItem().isEnchanted() || item.getItem().is(net.minecraft.world.item.Items.ENCHANTED_BOOK))) {
                String got = enchants(item.getItem()), now = Owned.sig(item.getItem());
                if (item.getItem().is(net.minecraft.world.item.Items.ENCHANTED_BOOK)) Owned.add(now, 1); else if (before != null) Owned.replace(before, now);
                Hands.click(c, item, true);
                if (!lapis.getItem().isEmpty()) Hands.click(c, lapis, true);
                Hands.closeScreen(c);
                Log.d("ENCHANT", nice + ": " + got);
                return Skills.Status.done(nice + " enchant: " + got);
            }
            if (item.getItem().isEmpty()) {
                var from = invMatch(c, s, st -> what.test(st) && !st.isEnchanted() && (st.is(net.minecraft.world.item.Items.BOOK) || Owned.owns(c, st)));
                if (from == null) { Hands.closeScreen(c); return Skills.Status.fail("Geen " + nice + " zonder enchants bij me die ik zelf maakte."); }
                before = Owned.sig(from.getItem()); Hands.click(c, from, true); return Skills.Status.BUSY; // shift-klik: gaat in het item-vak
            }
            if (lapis.getItem().getCount() < 3) {
                var from = invSlot(c, s, "minecraft:lapis_lazuli");
                if (from == null) { Hands.closeScreen(c); return Skills.Status.fail("Geen lapis lazuli bij me."); }
                Hands.click(c, from, true); return Skills.Status.BUSY;
            }
            // Duurste optie die ik kan betalen (meestal de onderste, 30 levels met 15 boekenkasten).
            int pick = -1;
            for (int k = 2; k >= 0; k--) if (m.costs[k] > 0 && c.player.experienceLevel >= m.costs[k]) { pick = k; break; }
            if (pick < 0 || m.costs[2] > 0 && pick < 2 && c.player.experienceLevel < m.costs[2]) {
                if (++waited > 40) { Hands.click(c, item, true); Hands.closeScreen(c); return Skills.Status.fail("Te weinig levels voor de enchantment table (" + c.player.experienceLevel + ", nodig " + m.costs[2] + ")."); }
                return Skills.Status.BUSY;
            }
            if (m.costs[pick] < 20 && waited++ < 10) return Skills.Status.BUSY; // eerst even wachten tot de opties binnen zijn
            if (onlyTop && (pick != 2 || m.costs[2] < 30)) { if (++waited > 40) { Hands.click(c, item, true); Hands.closeScreen(c); return Skills.Status.fail("Geen optie van 30 levels."); } return Skills.Status.BUSY; }
            if (++clicks > 6) { Hands.click(c, item, true); Hands.closeScreen(c); return Skills.Status.fail("Enchanten lukte niet."); }
            Log.d("ENCHANT", nice + ": optie " + (pick + 1) + " voor " + m.costs[pick] + " levels");
            Hands.clickAt(c, Access.left(s) + 60 + 54, Access.top(s) + 14 + 19 * pick + 9);
            return Skills.Status.BUSY;
        }
    }

    /** Aambeeld: item links, boek (of tweede item) rechts, resultaat eruit als ik de levels heb. */
    static final class Anvil extends Station {
        final java.util.function.Predicate<ItemStack> what, book; final String nice; int waited; int maxCost = 40;
        /** Jij vroeg om books op je eigen gear: dan mag het stuk links van jou zijn. Wat opgaat (rechts) is altijd van mij. */
        boolean yourGear;
        /** Rechts ligt materiaal (diamonds) om het stuk heel te maken: er komt geen enchant bij. */
        boolean materiaal;
        Anvil(java.util.function.Predicate<ItemStack> what, java.util.function.Predicate<ItemStack> book, String nice) { super("minecraft:anvil", "anvil"); this.what = what; this.book = book; this.nice = nice; }
        public String titel() { return "Anvil: " + nice; }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (at == null) for (var b : List.of("minecraft:chipped_anvil", "minecraft:damaged_anvil")) { var f = find(c, b, 24); if (f != null && find(c, block, 24) == null) { at = f; break; } }
            var r = reachAny(c, h);
            if (r != null) return r;
            var s = (AbstractContainerScreen<?>) c.gui.screen(); var m = (net.minecraft.world.inventory.AnvilMenu) s.getMenu();
            if (++ticks % 4 != 0) return Skills.Status.BUSY;
            var a = m.slots.get(0); var b = m.slots.get(1); var out = m.slots.get(2);
            if (!m.getCarried().isEmpty()) { putBack(c, m); return Skills.Status.BUSY; }
            if (a.getItem().isEmpty()) { var f = invMatch(c, s, x -> what.test(x) && (yourGear && !x.is(net.minecraft.world.item.Items.ENCHANTED_BOOK) || Owned.owns(c, x))); if (f == null) { Hands.closeScreen(c); return Skills.Status.fail("Geen " + nice + " bij me die ik zelf maakte."); } Hands.click(c, f, true); return Skills.Status.BUSY; }
            if (b.getItem().isEmpty()) { var f = invMatch(c, s, x -> book.test(x) && (materiaal || Owned.owns(c, x))); if (f == null) { Hands.click(c, a, true); Hands.closeScreen(c); return Skills.Status.fail("Geen boek voor " + nice + "."); } Hands.click(c, f, true); return Skills.Status.BUSY; }
            int cost = m.getCost();
            if (out.getItem().isEmpty() || cost <= 0) {
                if (++waited > 15) { Hands.click(c, a, true); Hands.click(c, b, true); Hands.closeScreen(c); return Skills.Status.fail("Het anvil geeft niets voor " + nice + "."); }
                return Skills.Status.BUSY;
            }
            // Raakt het resultaat iets kwijt wat het stuk al had (bv. een conflicterende enchant)? Dan niet.
            var before = enchantsOf(a.getItem()); var after = enchantsOf(out.getItem());
            for (var e : before.entrySet()) if (after.getOrDefault(e.getKey(), 0) < e.getValue()) { Hands.click(c, a, true); Hands.click(c, b, true); Hands.closeScreen(c); return Skills.Status.fail("Het anvil zou " + e.getKey().replace("minecraft:", "") + " weghalen."); }
            if (!(materiaal && out.getItem().getDamageValue() < a.getItem().getDamageValue()) && !after.entrySet().stream().anyMatch(e -> before.getOrDefault(e.getKey(), 0) < e.getValue()) && !a.getItem().is(net.minecraft.world.item.Items.ENCHANTED_BOOK)) { Hands.click(c, a, true); Hands.click(c, b, true); Hands.closeScreen(c); return Skills.Status.fail("Het anvil voegt niets toe."); }
            if (cost >= maxCost) { Hands.click(c, a, true); Hands.click(c, b, true); Hands.closeScreen(c); return Skills.Status.fail("Te duur op het anvil (" + cost + ")."); }
            if (c.player.experienceLevel < cost) { Hands.click(c, a, true); Hands.click(c, b, true); Hands.closeScreen(c); return Skills.Status.fail("Te weinig levels voor het anvil (" + c.player.experienceLevel + " van " + cost + ")."); }
            String got = enchants(out.getItem());
            Log.d("GEAR", "anvil " + Owned.text(a.getItem()) + " + " + Owned.text(b.getItem()) + " → " + Owned.text(out.getItem()));
            if (!materiaal) Owned.used(Owned.sig(b.getItem())); Owned.replace(Owned.sig(a.getItem()), Owned.sig(out.getItem()));
            Hands.click(c, out, true);
            Hands.closeScreen(c);
            if (at != null) GOOD.put(at.immutable(), c.player.position());
            Log.d("ENCHANT", nice + " op het anvil (" + cost + " levels): " + got);
            return Skills.Status.done(nice + ": " + got);
        }
        private int closer;
        /** Waar ik stond toen het anvil lukte (per anvil), zodat ik daar de volgende keer meteen heen kan. */
        static final Map<BlockPos, net.minecraft.world.phys.Vec3> GOOD = new java.util.concurrent.ConcurrentHashMap<>();
        private Skills.Status reachAny(Minecraft c, Hands h) {
            var screen = c.gui.screen();
            if (screen instanceof AbstractContainerScreen<?> cs && cs.getMenu() instanceof net.minecraft.world.inventory.AnvilMenu) return null;
            if (at != null && World.id(c.level.getBlockState(at)).endsWith("anvil")) {
                if (sub != null) { var st = sub.tick(c, h); if (st.state() == Skills.State.BEZIG) return st; sub = null; if (st.state() == Skills.State.MISLUKT && closer >= 3) return st; }
                if (screen != null) { Hands.closeScreen(c); return Skills.Status.BUSY; }
                if (open == null) open = new Skills.Open(at);
                var st = open.tick(c, h);
                if (st.state() == Skills.State.MISLUKT && closer++ < 3) { // gezien: vanaf de kill-plek niet te zien en "geen pad"; vanaf de hoek bij de tafel wel
                    open = null; var g = GOOD.get(at);
                    if (g != null && closer == 1) { Log.d("ANVIL", "niet te bereiken, naar de plek waar het vorige keer lukte"); sub = Skills.Fly.to(c, (int) Math.floor(g.x), (int) Math.floor(g.y), (int) Math.floor(g.z), "Naar het anvil").precise(.3); }
                    else { Log.d("ANVIL", "niet te bereiken, dichterbij gaan staan"); sub = new Skills.Walk(at, 1.3, null); }
                    return Skills.Status.BUSY;
                }
                return st.state() == Skills.State.MISLUKT ? st : Skills.Status.BUSY;
            }
            return reach(c, h, net.minecraft.world.inventory.AnvilMenu.class);
        }
    }

    /** Grindstone: alle enchants eraf (bv. Fire Aspect op het zwaard, dat wil timon niet). */
    static final class Grind extends Station {
        final java.util.function.Predicate<ItemStack> what; final String nice; int waited; private String before, after, text;
        Grind(java.util.function.Predicate<ItemStack> what, String nice) { super("minecraft:grindstone", "grindstone"); this.what = what; this.nice = nice; }
        public String titel() { return "Grindstone: " + nice; }
        public Skills.Status tick(Minecraft c, Hands h) {
            var r = reach(c, h, net.minecraft.world.inventory.GrindstoneMenu.class);
            if (r != null) return r;
            var s = (AbstractContainerScreen<?>) c.gui.screen(); var m = s.getMenu();
            if (++ticks % 4 != 0) return Skills.Status.BUSY;
            var a = m.slots.get(0); var out = m.slots.get(2);
            if (!m.getCarried().isEmpty()) { putBack(c, m); return Skills.Status.BUSY; }
            if (a.getItem().isEmpty()) {
                if (after != null) { Hands.closeScreen(c); return finish(); }
                var f = invMatch(c, s, x -> what.test(x) && Owned.owns(c, x) && Owned.mayGrind(Owned.sig(x), Owned.carriedNow(c, Owned.sig(x)), enchantsOf(x)));
                if (f == null) { Hands.closeScreen(c); return Skills.Status.fail("Geen " + nice + " bij me die ik zelf maakte en waar de grindstone iets af kan halen."); }
                Hands.click(c, f, false); Hands.click(c, a, false); return Skills.Status.BUSY;
            }
            if (out.getItem().isEmpty()) { if (++waited > 15) { Hands.click(c, a, true); Hands.closeScreen(c); return Skills.Status.fail("De grindstone geeft niets."); } return Skills.Status.BUSY; }
            if (after == null) { before = Owned.sig(a.getItem()); after = Owned.sig(out.getItem()); text = Owned.text(a.getItem()) + " → " + Owned.text(out.getItem()); }
            // Er gaat niets af (alleen een curse): terug en nooit nog eens (gezien 24-12: 97 keer hetzelfde stuk).
            if (before.equals(after)) { Hands.click(c, a, true); Hands.closeScreen(c); return finish(); }
            Hands.click(c, out, true);
            // Geen vrij vak: niet sluiten, dan valt het op de grond.
            if (!out.getItem().isEmpty() && ++waited < 60) return Skills.Status.BUSY;
            Hands.closeScreen(c);
            return finish();
        }
        private Skills.Status finish() {
            Log.d("GEAR", "grindstone " + text);
            if (!Owned.ground(before, after)) return Skills.Status.fail("De grindstone haalt niets van " + text + " af; ik stop ermee.");
            if (after.startsWith("minecraft:book ")) Owned.used(before); else Owned.replace(before, after); // een gewoon book is materiaal
            return Skills.Status.done(nice + ": enchants eraf.");
        }
    }

    /** Smithing table: template, diamond item en netherite ingot erin, netherite item eruit (enchants blijven). */
    static class Smith extends Station {
        final String piece; final String nice; int waited;
        /** Alleen dit exemplaar (bij een extra set niet mijn eigen stuk); standaard alles van deze soort. */
        java.util.function.Predicate<ItemStack> only = s -> true;
        Smith(String piece) { super("minecraft:smithing_table", "smithing table"); this.piece = piece; nice = piece.replace("minecraft:", "").replace('_', ' '); }
        public String titel() { return "Smithing: " + nice + " naar netherite"; }
        public Skills.Status tick(Minecraft c, Hands h) {
            var r = reach(c, h, net.minecraft.world.inventory.SmithingMenu.class);
            if (r != null) return r;
            var s = (AbstractContainerScreen<?>) c.gui.screen(); var m = s.getMenu();
            if (++ticks % 4 != 0) return Skills.Status.BUSY;
            if (!m.getCarried().isEmpty()) { putBack(c, m); return Skills.Status.BUSY; }
            var t = m.slots.get(0); var base = m.slots.get(1); var add = m.slots.get(2); var out = m.slots.get(3);
            if (t.getItem().isEmpty()) { var f = invSlot(c, s, "minecraft:netherite_upgrade_smithing_template"); if (f == null) { Hands.closeScreen(c); return Skills.Status.fail("Geen netherite upgrade template bij me."); } Hands.click(c, f, false); Hands.click(c, t, 1, false); putBack(c, m); return Skills.Status.BUSY; }
            if (base.getItem().isEmpty()) {
                // Het beste exemplaar: met de meeste enchants (de gear die ik net maakte, niet een kaal reserve-item).
                Slot best = null;
                for (var sl : m.slots) if (sl.container == c.player.getInventory() && !sl.getItem().isEmpty() && Workbench.id(sl.getItem()).equals(piece) && only.test(sl.getItem())
                    && (best == null || enchants(sl.getItem()).length() > enchants(best.getItem()).length())) best = sl;
                if (best == null) { Hands.click(c, t, true); Hands.closeScreen(c); return Skills.Status.fail("Geen " + nice + " bij me."); }
                Hands.click(c, best, false); Hands.click(c, base, false); return Skills.Status.BUSY;
            }
            if (add.getItem().isEmpty()) { var f = invSlot(c, s, "minecraft:netherite_ingot"); if (f == null) { Hands.click(c, t, true); Hands.click(c, base, true); Hands.closeScreen(c); return Skills.Status.fail("Geen netherite ingot bij me."); } Hands.click(c, f, false); Hands.click(c, add, 1, false); putBack(c, m); return Skills.Status.BUSY; }
            if (out.getItem().isEmpty()) { if (++waited > 15) { Hands.click(c, t, true); Hands.click(c, base, true); Hands.click(c, add, true); Hands.closeScreen(c); return Skills.Status.fail("De smithing table geeft niets."); } return Skills.Status.BUSY; }
            String got = Workbench.id(out.getItem()) + " [" + enchants(out.getItem()) + "]";
            Owned.replace(Owned.sig(base.getItem()), Owned.sig(out.getItem()));
            Hands.click(c, out, true); Hands.closeScreen(c);
            Log.d("GEAR", "smithing: " + got);
            return Skills.Status.done(got);
        }
    }

    /** Ruilen met een villager: de librarian zoeken die dit boek verkoopt, de ruil aanklikken en het boek pakken. */
    static final class Trade implements Skills.Task {
        final String ench; final int want; final BlockPos hall; int got, start = -1, ticks, clicks, scrolled, waitT, aimT, aimTries; Skills.Task sub;
        net.minecraft.world.entity.npc.villager.Villager target, opened; boolean onBefore; final Set<Integer> checked = new HashSet<>();
        int minLv = 1, reroutes;
        /** Wat elke librarian verkoopt (enchant#level), per villager: na één keer kijken weet hij waar hij heen moet. */
        /** Laagste prijs in emeralds die ik zag, per "enchant#level". */
        static final Map<String, Integer> PRICES = new java.util.concurrent.ConcurrentHashMap<>();
        /** Wat een book met minstens dit level kost, of -1 als ik het nog nergens zag. */
        static int seenPrice(String ench, int lv) {
            int best = -1;
            for (var e : PRICES.entrySet()) { var k = e.getKey().split("#"); if (k[0].equals(ench) && Integer.parseInt(k[1]) >= lv && (best < 0 || e.getValue() < best)) best = e.getValue(); }
            return best;
        }
        static final Map<java.util.UUID, List<String>> OFFERS = new java.util.concurrent.ConcurrentHashMap<>();
        Trade(String ench, int want, BlockPos hall) { this.ench = ench; this.want = want; this.hall = hall; }
        Trade(String ench, int minLv, int want, BlockPos hall) { this(ench, want, hall); this.minLv = minLv; }
        /** Een gewoon item kopen (bows bij de fletcher): bij elke villager met een beroep, niet alleen librarians. */
        boolean itemMode;
        static Trade item(String id, int want, BlockPos hall) { var t = new Trade(id.contains(":") ? id : "minecraft:" + id, want, hall); t.itemMode = true; return t; }
        /** Welk beroep dit item verkoopt (null: onbekend, dan iedereen langs). Gezien: 3 minuten langs alle villagers voor bows. */
        static String seller(String id) {
            return switch (id.replace("minecraft:", "")) {
                case "bow", "crossbow", "arrow", "tipped_arrow", "flint" -> "fletcher";
                case "glass", "bookshelf", "lantern", "clock", "compass", "name_tag", "enchanted_book" -> "librarian";
                case "bread", "golden_carrot", "apple", "cookie", "cake", "pumpkin_pie", "glistering_melon_slice" -> "farmer";
                case "ender_pearl", "redstone", "lapis_lazuli", "glowstone", "experience_bottle" -> "cleric";
                case "quartz_block", "quartz_pillar", "bricks", "polished_andesite", "polished_diorite", "polished_granite", "dripstone_block", "chiseled_stone_bricks", "terracotta" -> "mason";
                default -> null;
            };
        }
        boolean matches(ItemStack st) { return itemMode ? Workbench.id(st).equals(ench) : level(st, ench) >= minLv; }
        public String titel() { return "Ruilen: " + want + "x " + (itemMode ? "" : "boek ") + ench.replace("minecraft:", "") + (minLv > 1 ? " " + minLv : ""); }
        public String doing() { String who = !itemMode ? "librarian" : seller(ench) != null ? seller(ench) : "villager"; return target == null ? who + " zoeken (" + checked.size() + " bekeken)" : "ruilen met " + who; }
        public void reset() { sub = null; target = null; }
        static boolean sells(net.minecraft.world.item.trading.MerchantOffer o, String ench) { return sells(o, ench, 1); }
        static boolean sells(net.minecraft.world.item.trading.MerchantOffer o, String ench, int lv) { return !o.isOutOfStock() && level(o.getResult(), ench) >= lv; }
        int books(Minecraft c) { return itemMode ? Skills.count(c, Skills.item(ench)) : Skills.count(c, st -> st.is(net.minecraft.world.item.Items.ENCHANTED_BOOK) && level(st, ench) >= minLv); }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (start < 0) start = books(c);
            got = books(c) - start;
            if (got >= want && !(c.gui.screen() instanceof AbstractContainerScreen<?> cs0 && !cs0.getMenu().getCarried().isEmpty())) { if (c.gui.screen() != null) Hands.closeScreen(c); return Skills.Status.done(got + (ench.contains(":") && !ench.startsWith("minecraft:") || net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.Identifier.parse(ench.contains(":") ? ench : "minecraft:" + ench)) ? "x " : " boek(en) ") + ench.replace("minecraft:", "") + " gekocht."); }
            // Geen emeralds meer: stoppen, niet de andere villagers langs (gezien bij "koop 10 bow").
            int ems = Skills.count(c, Skills.item("minecraft:emerald"));
            // Ook wat in de betaalvakken van het ruilmenu ligt (of aan de cursor hangt).
            if (c.gui.screen() instanceof AbstractContainerScreen<?> cs2 && cs2.getMenu() instanceof net.minecraft.world.inventory.MerchantMenu mm2) {
                for (int k = 0; k < 2; k++) if (mm2.slots.get(k).getItem().is(net.minecraft.world.item.Items.EMERALD)) ems += mm2.slots.get(k).getItem().getCount();
                if (mm2.getCarried().is(net.minecraft.world.item.Items.EMERALD)) ems += mm2.getCarried().getCount();
            }
            if (ems == 0 && !(c.gui.screen() instanceof AbstractContainerScreen<?> cs1 && !cs1.getMenu().getCarried().isEmpty())) {
                if (c.gui.screen() != null) Hands.closeScreen(c);
                return got > 0 ? Skills.Status.done(got + "x " + ench.replace("minecraft:", "") + " gekocht; mijn emeralds zijn op.") : Skills.Status.fail("Te weinig emeralds om " + ench.replace("minecraft:", "") + " te kopen.");
            }
            if (sub != null) { var st = sub.tick(c, h); if (st.state() == Skills.State.BEZIG) return st; sub = null; }
            var screen = c.gui.screen();
            if (screen instanceof AbstractContainerScreen<?> cs && cs.getMenu() instanceof net.minecraft.world.inventory.MerchantMenu m) {
                if (++ticks % 4 != 0) return Skills.Status.BUSY;
                // Welke villager staat er echt open? Die in mijn richtkruis (gezien: hij opende de buurman en strepen de
                // bedoelde af, zodat hij de Mending-librarian oversloeg).
                if (opened == null) opened = c.hitResult instanceof net.minecraft.world.phys.EntityHitResult eh0 && eh0.getEntity() instanceof net.minecraft.world.entity.npc.villager.Villager v0 ? v0 : target;
                var offers = m.getOffers();
                // De ruilen komen pas na het openen binnen (gezien: na 0,5 s afgewezen terwijl hij Mending wél verkoopt).
                // Altijd minstens 1,5 s wachten, en tot 4 s als de lijst nog leeg is.
                if (++waitT < 10 || offers.isEmpty()) { if (waitT > 25) { Hands.closeScreen(c); if (opened != null) checked.add(opened.getId()); if (opened == target) target = null; } return Skills.Status.BUSY; }
                if (waitT == 10 && opened != null) { var lst = new ArrayList<String>(); for (var o : offers) for (var en : enchantsOf(o.getResult()).entrySet()) lst.add(en.getKey() + "#" + en.getValue()); for (var o : offers) lst.add("item:" + Workbench.id(o.getResult()) + "#1"); OFFERS.put(opened.getUUID(), lst); }
                if (waitT == 10) for (var o : offers) if (o.getResult().is(net.minecraft.world.item.Items.ENCHANTED_BOOK) && o.getCostA().is(net.minecraft.world.item.Items.EMERALD))
                    for (var en : enchantsOf(o.getResult()).entrySet()) PRICES.merge(en.getKey() + "#" + en.getValue(), o.getCostA().getCount(), Math::min);
                if (waitT == 10) { var sb = new StringBuilder(); for (var o : offers) sb.append(" [").append(Workbench.id(o.getResult()).replace("minecraft:", "")).append(" ").append(enchants(o.getResult())).append(o.isOutOfStock() ? " UITVERKOCHT" : "").append("]"); Log.d("RUILEN", "aanbod:" + sb); }
                int idx = -1;
                for (int i = 0; i < offers.size(); i++) if (itemMode ? !offers.get(i).isOutOfStock() && matches(offers.get(i).getResult()) : sells(offers.get(i), ench, minLv)) { idx = i; break; }
                if (waitT == 10 && idx >= 0) Log.d("RUILEN", "prijs " + ench.replace("minecraft:", "") + ": " + offers.get(idx).getCostA().getCount() + "x " + Workbench.id(offers.get(idx).getCostA()).replace("minecraft:", ""));
                var result = m.slots.get(2);
                // Eén tegelijk: shift-klik koopt er zoveel als de emeralds toelaten (gezien: 1 gevraagd, 3 gekocht). Gewoon
                // pakken en in een leeg vak leggen.
                if (!m.getCarried().isEmpty()) {
                    for (int k = 3; k < m.slots.size(); k++) if (m.slots.get(k).getItem().isEmpty()) {
                        if (m.getCarried().is(net.minecraft.world.item.Items.ENCHANTED_BOOK)) Owned.add(Owned.sig(m.getCarried()), 1); // zelf gekocht
                        Hands.click(c, m.slots.get(k), false); return Skills.Status.BUSY; }
                    Hands.closeScreen(c); return Skills.Status.fail("Geen vrij vak voor het boek.");
                }
                if (!result.getItem().isEmpty() && matches(result.getItem())) { Hands.click(c, result, false); clicks = 0; return Skills.Status.BUSY; }
                if (idx < 0 || ++clicks > 8) {
                    if (opened != null) { checked.add(opened.getId()); Log.d("RUILEN", "deze villager verkoopt geen " + ench + (idx >= 0 ? (!itemMode && Skills.count(c, Skills.item("minecraft:book")) + inTrade(c, "minecraft:book") == 0 ? " (ik heb geen book)" : " die ik kan betalen (prijs " + offers.get(idx).getCostA().getCount() + ", ik heb " + (Skills.count(c, Skills.item(Workbench.id(offers.get(idx).getCostA()))) + inTrade(c, Workbench.id(offers.get(idx).getCostA()))) + ")") : "")); }
                    if (opened == target) target = null; Hands.closeScreen(c); return Skills.Status.BUSY;
                }
                int left = Access.left(cs), top = Access.top(cs);
                int need = Math.max(0, idx - 6);
                if (scrolled < need) { Hands.scroll(c, left + 50, top + 60, -1); scrolled++; return Skills.Status.BUSY; }
                Hands.clickAt(c, left + 5 + 44, top + 18 + (idx - scrolled) * 20 + 10);
                return Skills.Status.BUSY;
            }
            if (screen != null) { Hands.closeScreen(c); return Skills.Status.BUSY; }
            scrolled = 0; waitT = 0; clicks = 0; opened = null;
            var p = c.player;
            if (target == null || !target.isAlive() || checked.contains(target.getId())) {
                target = null;
                double bd = 1e9;
                var area = hall != null && p.blockPosition().distSqr(hall) > 40 * 40 ? null : p.getBoundingBox().inflate(40, 12, 40);
                if (area == null) { sub = Skills.travel(c, hall, "de villagers"); return Skills.Status.BUSY; }
                for (var v : c.level.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, area,
                        v -> v.isAlive() && !v.isBaby() && !checked.contains(v.getId()) && (itemMode && !ench.equals("minecraft:bookshelf") // die verkoopt alleen een librarian
                            ? (seller(ench) == null || v.getVillagerData().profession().unwrapKey().map(k -> k.identifier().getPath().equals(seller(ench))).orElse(false))
                                && !v.getVillagerData().profession().is(net.minecraft.world.entity.npc.villager.VillagerProfession.NONE) && !v.getVillagerData().profession().is(net.minecraft.world.entity.npc.villager.VillagerProfession.NITWIT)
                            : v.getVillagerData().profession().is(net.minecraft.world.entity.npc.villager.VillagerProfession.LIBRARIAN)))) {
                    // Al eerder bekeken? Dan weet ik wat hij verkoopt (gezien: 85 s zoeken naar Unbreaking).
                    var known = OFFERS.get(v.getUUID()); boolean has = false; String key = itemMode ? "item:" + ench : ench;
                    if (known != null) { for (var k : known) { var kk = k.split("#"); if (kk[0].equals(key) && Integer.parseInt(kk[1]) >= minLv) has = true; } if (!has) continue; }
                    double d = v.distanceToSqr(p) - (has ? 1e6 : 0); if (d < bd) { bd = d; target = v; }
                }
                // Niet bij de hal (bv. de trap op de route ging mis)? Dan eerst opnieuw erheen, niet meteen "niet te koop".
                if (target == null && hall != null && p.blockPosition().distSqr(hall) > 8 * 8 && ++reroutes <= 3) { Log.d("RUILEN", "niet bij de librarians, opnieuw naar de hal"); sub = Skills.travel(c, hall, "de villagers"); return Skills.Status.BUSY; }
                if (target == null && got == 0 && !itemMode && seenPrice(ench, minLv) > ems) return Skills.Status.fail("Te weinig emeralds: " + ench.replace("minecraft:", "") + " kost er " + seenPrice(ench, minLv) + ", ik heb er " + ems + ".");
                if (target == null) return Skills.Status.fail("Geen " + (!itemMode ? "librarian" : seller(ench) != null ? seller(ench) : "villager") + " (meer) gevonden die " + ench.replace("minecraft:", "") + " verkoopt; " + got + " gekocht.");
                ticks = 0;
            }
            var eye = target.getEyePosition();
            if (p.getEyePosition().distanceTo(eye) > Skills.REACH - .7) {
                if (++ticks > 20 * 40) { checked.add(target.getId()); target = null; return Skills.Status.BUSY; }
                if (sub == null) sub = new Skills.Walk(target.blockPosition(), 2.2, null);
                return Skills.Status.BUSY;
            }
            Skills.Walk.stop(c, h);
            boolean on = Skills.look(c, target.getBoundingBox().getCenter(), 3) && c.hitResult instanceof net.minecraft.world.phys.EntityHitResult eh && eh.getEntity() == target;
            if (on && onBefore) { h.tap(c, Hands.Key.GEBRUIK); aimT = 0; onBefore = false; } // twee tikken achter elkaar op de goede villager
            else if (on) onBefore = true;
            else if (!on && (onBefore = false) == false && ++aimT > 30) {
                // Er zit iets tussen (muur, werkblok): dichterbij, recht ervoor. Na 3 keer: deze villager laten.
                aimT = 0;
                if (++aimTries > 3) { Log.d("RUILEN", "ik kan de villager niet aanklikken; volgende"); checked.add(target.getId()); target = null; aimTries = 0; return Skills.Status.BUSY; }
                sub = new Skills.Walk(target.blockPosition(), 1.2, null);
            }
            return Skills.Status.BUSY;
        }
    }

    /** Hoeveel hiervan in de twee betaalvakken van een open ruilscherm ligt. */
    static int inTrade(Minecraft c, String item) {
        int n = 0;
        if (c.gui.screen() instanceof AbstractContainerScreen<?> cs && cs.getMenu() instanceof net.minecraft.world.inventory.MerchantMenu m)
            for (int k = 0; k < 2; k++) { var st = m.slots.get(k).getItem(); if (!st.isEmpty() && Workbench.id(st).equals(item)) n += st.getCount(); }
        return n;
    }
    /** Iets verkopen voor emeralds (iron, coal): bij elke villager die het koopt behalve librarians, tot ik er genoeg heb. */
    static final class Sell implements Skills.Task {
        final String item; final int wantEm; final BlockPos hall; int startEm = -1, ticks, waitT, aimT, scrolled, clicks, reroutes; Skills.Task sub; private int achter; private boolean dichterbij;
        net.minecraft.world.entity.npc.villager.Villager target, opened; boolean onBefore; final Set<Integer> checked = new HashSet<>();
        Sell(String item, int wantEm, BlockPos hall) { this.item = item.contains(":") ? item : "minecraft:" + item; this.wantEm = wantEm; this.hall = hall; }
        public String titel() { return "Verkopen: " + item.replace("minecraft:", "") + " voor " + wantEm + " emeralds"; }
        public String doing() { return target == null ? "villager zoeken (" + checked.size() + " bekeken)" : "ruilen"; }
        public void reset() { sub = null; target = null; }
        int em(Minecraft c) { return Skills.count(c, Skills.item("minecraft:emerald")); }
        private int price = 1;
        /** Ook wat al in de ruilvakken ligt (gezien: de laatste stapel lag daar, hij dacht dat het op was en sloot het scherm). */
        int have(Minecraft c) { return Skills.count(c, Skills.item(item)) + inTrade(c, item); }
        boolean buys(net.minecraft.world.item.trading.MerchantOffer o) {
            var a = o.getCostA();
            return !o.isOutOfStock() && Workbench.id(a).equals(item) && a.getCount() <= 10 && o.getCostB().isEmpty() && o.getResult().is(net.minecraft.world.item.Items.EMERALD);
        }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (startEm < 0) startEm = em(c);
            int got = em(c) - startEm;
            boolean carrying = c.gui.screen() instanceof AbstractContainerScreen<?> cs0 && !cs0.getMenu().getCarried().isEmpty();
            if ((got >= wantEm || have(c) < price) && !carrying) { if (c.gui.screen() != null) Hands.closeScreen(c); return Skills.Status.done(got + " emeralds verdiend" + (have(c) < price ? " (niet genoeg " + item.replace("minecraft:", "") + " meer)" : "") + "."); }
            if (sub != null) { var st = sub.tick(c, h); if (st.state() == Skills.State.BEZIG) return st; sub = null; }
            var screen = c.gui.screen();
            if (screen instanceof AbstractContainerScreen<?> cs && cs.getMenu() instanceof net.minecraft.world.inventory.MerchantMenu m) {
                if (++ticks % 4 != 0) return Skills.Status.BUSY;
                if (opened == null) opened = c.hitResult instanceof net.minecraft.world.phys.EntityHitResult eh0 && eh0.getEntity() instanceof net.minecraft.world.entity.npc.villager.Villager v0 ? v0 : target;
                var offers = m.getOffers();
                if (++waitT < 10 || offers.isEmpty()) { if (waitT > 25) { Hands.closeScreen(c); if (opened != null) checked.add(opened.getId()); if (opened == target) target = null; } return Skills.Status.BUSY; }
                if (!m.getCarried().isEmpty()) { putBack(c, m); return Skills.Status.BUSY; }
                int idx = -1; for (int i = 0; i < offers.size(); i++) if (buys(offers.get(i))) { idx = i; price = Math.max(1, offers.get(i).getCostA().getCount()); break; }
                var result = m.slots.get(2);
                if (result.getItem().is(net.minecraft.world.item.Items.EMERALD)) {
                    int before = em(c);
                    Hands.click(c, result, true); clicks = 0;
                    Log.d("RUILEN", "verkocht: " + item.replace("minecraft:", "") + " -> emerald bij " + (opened == null ? "?" : opened.getVillagerData().profession().unwrapKey().map(k -> k.identifier().getPath()).orElse("?")) + (idx >= 0 ? ", prijs " + offers.get(idx).getCostA().getCount() : "") + " (had " + before + ")");
                    return Skills.Status.BUSY;
                }
                if (idx < 0 || ++clicks > 8) {
                    if (opened != null) checked.add(opened.getId());
                    if (opened == target) target = null; Hands.closeScreen(c); return Skills.Status.BUSY;
                }
                int left = Access.left(cs), top = Access.top(cs);
                int need = Math.max(0, idx - 6);
                if (scrolled < need) { Hands.scroll(c, left + 50, top + 60, -1); scrolled++; return Skills.Status.BUSY; }
                Hands.clickAt(c, left + 5 + 44, top + 18 + (idx - scrolled) * 20 + 10);
                return Skills.Status.BUSY;
            }
            if (screen != null) { Hands.closeScreen(c); return Skills.Status.BUSY; }
            scrolled = 0; waitT = 0; clicks = 0; opened = null;
            var p = c.player;
            if (target == null || !target.isAlive() || checked.contains(target.getId())) {
                target = null; double bd = 1e9;
                var area = hall != null && p.blockPosition().distSqr(hall) > 40 * 40 ? null : p.getBoundingBox().inflate(40, 12, 40);
                if (area == null) { sub = Skills.travel(c, hall, "de villagers"); return Skills.Status.BUSY; }
                for (var v : c.level.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, area, v -> v.isAlive() && !v.isBaby() && !checked.contains(v.getId())
                        && !v.getVillagerData().profession().is(net.minecraft.world.entity.npc.villager.VillagerProfession.LIBRARIAN)
                        && !v.getVillagerData().profession().is(net.minecraft.world.entity.npc.villager.VillagerProfession.NONE)
                        && !v.getVillagerData().profession().is(net.minecraft.world.entity.npc.villager.VillagerProfession.NITWIT))) {
                    double d = v.distanceToSqr(p); if (d < bd) { bd = d; target = v; }
                }
                if (target == null && hall != null && p.blockPosition().distSqr(hall) > 8 * 8 && ++reroutes <= 3) { sub = Skills.travel(c, hall, "de villagers"); return Skills.Status.BUSY; }
                achter = 0; dichterbij = false;
                if (target == null) return got > 0 ? Skills.Status.done("Alle villagers bekeken: " + got + " emeralds verdiend.") : Skills.Status.fail("Geen villager gevonden die " + item.replace("minecraft:", "") + " koopt.");
                ticks = 0;
            }
            var eye = target.getEyePosition();
            if (p.getEyePosition().distanceTo(eye) > Skills.REACH - .7) {
                if (++ticks > 20 * 40) { checked.add(target.getId()); target = null; return Skills.Status.BUSY; }
                if (sub == null) sub = new Skills.Walk(target.blockPosition(), 2.2, null);
                return Skills.Status.BUSY;
            }
            Skills.Walk.stop(c, h);
            boolean recht = Skills.look(c, target.getBoundingBox().getCenter(), 3), on = recht && c.hitResult instanceof net.minecraft.world.phys.EntityHitResult eh && eh.getEntity() == target;
            // Ik kijk goed maar er staat een blok tussen (28-12: steeds stil achter een trap): één keer dichterbij, anders de volgende.
            if (recht && !on && ++achter > 8) {
                achter = 0; aimT = 0; onBefore = false;
                if (!dichterbij) { dichterbij = true; var w = new Skills.Walk(target.blockPosition(), 1.2, null); w.quick = true; sub = w; }
                else { checked.add(target.getId()); target = null; }
                return Skills.Status.BUSY;
            }
            if (on && onBefore) { h.tap(c, Hands.Key.GEBRUIK); aimT = 0; achter = 0; onBefore = false; }
            else if (on) onBefore = true;
            else { onBefore = false; if (++aimT > 20 * 4) { aimT = 0; checked.add(target.getId()); target = null; } }
            return Skills.Status.BUSY;
        }
    }

    static void putBack(Minecraft c, net.minecraft.world.inventory.AbstractContainerMenu m) {
        var carried = m.getCarried(); Slot empty = null;
        for (var s : m.slots) {
            if (s.container != c.player.getInventory() || s.getContainerSlot() >= 36 || !s.mayPlace(carried)) continue;
            if (!s.getItem().isEmpty() && ItemStack.isSameItemSameComponents(s.getItem(), carried) && s.getItem().getCount() < s.getItem().getMaxStackSize()) { Hands.click(c, s, false); return; }
            if (s.getItem().isEmpty() && empty == null) empty = s;
        }
        if (empty != null) Hands.click(c, empty, false);
    }
}
