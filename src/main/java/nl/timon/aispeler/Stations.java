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
            default -> new Workbench.Craft(s);
        };
    }

    /** Brandstof voor de oven: id → hoeveel items één stuk smelt. Beste eerst. */
    static final List<Map.Entry<String, Double>> FUELS = List.of(
        Map.entry("minecraft:coal_block", 80.0), Map.entry("minecraft:coal", 8.0), Map.entry("minecraft:charcoal", 8.0),
        Map.entry("minecraft:blaze_rod", 12.0), Map.entry("minecraft:dried_kelp_block", 20.0));
    static double fuelValue(String id) {
        for (var f : FUELS) if (f.getKey().equals(id)) return f.getValue();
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

    static BlockPos find(Minecraft c, String block, int r) {
        var p = c.player.blockPosition(); BlockPos best = null; double bd = Double.MAX_VALUE;
        var m = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) for (int dy = -6; dy <= 6; dy++) for (int dz = -r; dz <= r; dz++) {
            if (!World.id(c.level.getBlockState(m.set(p.getX() + dx, p.getY() + dy, p.getZ() + dz))).equals(block)) continue;
            double d = m.distSqr(p);
            if (d < bd) { bd = d; best = m.immutable(); }
        }
        return best;
    }

    /** Gemeenschappelijk: het blok vinden of neerzetten en openen. */
    private abstract static class Station implements Skills.Task {
        final String block; final String nice; BlockPos at; Skills.Task sub; Skills.Open open; int ticks;
        Station(String block, String nice) { this.block = block; this.nice = nice; }
        public void reset() { sub = null; open = null; ticks = 0; }
        /** null = menu is open en klaar om te bedienen; anders de status om terug te geven. */
        Skills.Status reach(Minecraft c, Hands h, Class<?> menu) {
            if (sub != null) {
                var s = sub.tick(c, h);
                if (s.state() == Skills.State.BEZIG) return s;
                sub = null;
                if (s.state() == Skills.State.MISLUKT) return s;
            }
            var screen = c.gui.screen();
            if (screen instanceof AbstractContainerScreen<?> cs && menu.isInstance(cs.getMenu())) return null;
            if (screen != null) { Hands.closeScreen(c); return Skills.Status.BUSY; }
            if (at == null || !World.id(c.level.getBlockState(at)).equals(block)) {
                at = find(c, block, 24); open = null;
                if (at == null) {
                    if (Skills.count(c, Skills.item(block)) == 0) return Skills.Status.fail("Geen " + nice + " in de buurt en ik heb er geen bij me.");
                    var spot = Skills.freeSpot(c);
                    if (spot == null) return Skills.Status.fail("Geen plek voor een " + nice + ".");
                    sub = new Skills.PlaceAt(spot, Skills.item(block), nice);
                    return Skills.Status.BUSY;
                }
            }
            if (open == null) open = new Skills.Open(at);
            var s = open.tick(c, h);
            return s.state() == Skills.State.MISLUKT ? s : Skills.Status.BUSY;
        }
        static Slot invSlot(Minecraft c, AbstractContainerScreen<?> s, String id) {
            Slot best = null;
            for (var sl : s.getMenu().slots)
                if (sl.container == c.player.getInventory() && !sl.getItem().isEmpty() && Workbench.id(sl.getItem()).equals(id) && (best == null || sl.getItem().getCount() > best.getItem().getCount())) best = sl;
            return best;
        }
    }

    /** Smelten in een oven: ingrediënt en brandstof erin, wachten, resultaat eruit. Wat over is gaat terug. */
    static final class Smelt extends Station {
        final Crafting.Step step; final String in, out; final int want; int got, startCount = -1, idle, fuelPut; boolean finishing;
        Smelt(Crafting.Step s) { super("minecraft:furnace", "oven"); step = s; in = s.chosen().getFirst(); out = s.recipe().result(); want = s.crafts() * s.recipe().count(); }
        public String titel() { return "Smelten: " + out.replace("minecraft:", "").replace('_', ' ') + " (" + got + "/" + want + ")"; }
        public String doing() { return "oven: " + got + " van " + want + " klaar"; }
        public Skills.Status tick(Minecraft c, Hands h) {
            var r = reach(c, h, AbstractFurnaceMenu.class);
            if (r != null) return r;
            var s = (AbstractContainerScreen<?>) c.gui.screen(); var m = (AbstractFurnaceMenu) s.getMenu();
            if (m.getStateId() == 0) return Skills.Status.BUSY; // inhoud nog niet binnen
            if (++ticks % 4 != 0) return Skills.Status.BUSY;
            if (startCount < 0) startCount = Skills.count(c, Skills.item(out));
            got = Math.max(0, Skills.count(c, Skills.item(out)) - startCount);
            var input = m.slots.get(0); var fuel = m.slots.get(1); var result = m.slots.get(2);
            if (!m.getCarried().isEmpty()) { putBack(c, m); return Skills.Status.BUSY; }
            if (!result.getItem().isEmpty()) { Hands.click(c, result, true); idle = 0; return Skills.Status.BUSY; }
            if (got >= want || finishing) {
                // Klaar (of niets meer te doen): wat over is terug in de inventaris.
                if (!input.getItem().isEmpty()) { Hands.click(c, input, true); return Skills.Status.BUSY; }
                Hands.closeScreen(c);
                return got >= want ? Skills.Status.done("") : Skills.Status.fail("Smelten van " + out.replace("minecraft:", "") + " stopte bij " + got + " van " + want + ".");
            }
            int left = want - got - (input.getItem().isEmpty() ? 0 : input.getItem().getCount());
            if (left > 0 && (input.getItem().isEmpty() || Workbench.id(input.getItem()).equals(in) && input.getItem().getCount() < input.getItem().getMaxStackSize())) {
                var from = invSlot(c, s, in);
                if (from != null) { Hands.click(c, from, false); Hands.click(c, input, false); idle = 0; return Skills.Status.BUSY; }
            }
            boolean burning = m.isLit();
            int queued = input.getItem().isEmpty() ? 0 : input.getItem().getCount();
            if (!burning && fuel.getItem().isEmpty() && queued > 0) {
                // Brandstof: precies genoeg (rechtsklik = één stuk), uit de inventaris.
                String best = null; double v = 0;
                for (var sl : m.slots) if (sl.container == c.player.getInventory() && !sl.getItem().isEmpty() && fuelValue(Workbench.id(sl.getItem())) > v) { v = fuelValue(Workbench.id(sl.getItem())); best = Workbench.id(sl.getItem()); }
                if (best == null) { finishing = true; return Skills.Status.fail("Geen brandstof voor de oven (kolen, houtskool of hout)."); }
                int need = Math.max(1, (int) Math.ceil(queued / v));
                var from = invSlot(c, s, best);
                Hands.click(c, from, false);
                for (int i = 0; i < need && i < 64; i++) Hands.click(c, fuel, 1, false);
                return Skills.Status.BUSY;
            }
            if (queued == 0 && !burning && invSlot(c, s, in) == null) { finishing = true; return Skills.Status.BUSY; }
            if (++idle > 20 * 15 / 4) { finishing = true; Brain.note("Oven deed 15 s niets (" + titel() + ")."); }
            return Skills.Status.BUSY;
        }
    }

    /** De steenzaag: steen erin, het juiste recept aanklikken, resultaat eruit. */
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
            return switch (soort) {
                case "hoogoven" -> i.startsWith("raw_") || i.endsWith("_ore") || i.equals("ancient_debris");
                case "roker" -> !i.contains("_ore") && !i.startsWith("raw_") && (i.startsWith("raw") || i.endsWith("beef") || i.endsWith("chicken") || i.endsWith("porkchop") || i.endsWith("mutton") || i.endsWith("rabbit") || i.endsWith("cod") || i.endsWith("salmon") || i.equals("potato") || i.equals("kelp"));
                default -> true;
            };
        }
    }
    /** Hoeveel extra ik erin doe: jouw smelter houdt soms items vast (in trechters en ovens), dus precies genoeg is te weinig. */
    static int margin(int n) { return n <= 0 ? 0 : Math.max(2, (int) Math.ceil(n * .1)); }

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
        static boolean slow(Machine m, String in) { var t = SLOW.get(m.out() + "|" + in); return t != null && System.currentTimeMillis() - t < 20 * 60_000L; }
        private long lastGain; private int flushes;
        /** Iets dat smelt om vastzittende items door de smelter te spoelen (timon 23-12: "5 stacks cobblestone erin, dat spoelt
         * de rest weg"). Brandstof hoeft niet: dat doen zijn tapijt-dupers. */
        private Skills.Task flush(Minecraft c) {
            var mem = Memory.current; if (mem == null) return null;
            String dim = c.level.dimension().identifier().toString(); var me = c.player.blockPosition();
            int have = Skills.count(c, Skills.item("cobblestone"));
            var steps = new ArrayList<Skills.Task>();
            if (have < 320) {
                Memory.Chest best = null; double bd = Double.MAX_VALUE;
                for (var ch : mem.chests()) {
                    if (!ch.dim().equals(dim) || ch.items().getOrDefault("minecraft:cobblestone", 0) < 64 || !mem.mayTake(ch)) continue;
                    var q = new net.minecraft.core.BlockPos(ch.x(), ch.y(), ch.z());
                    if (q.equals(m.in()) || q.equals(m.out()) || World.hot(c.level, q)) continue;
                    double d = q.distSqr(me); if (d < bd) { bd = d; best = ch; }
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
        public String doing() { return sub != null ? sub.titel() : "wachten op de smelter"; }
        public void reset() { if (sub != null) sub.reset(); }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (start < 0) start = Skills.count(c, Skills.item(out));
            int before = got;
            got = Math.max(0, Skills.count(c, Skills.item(out)) - start);
            if (got > before) { int dlt = got - before; PENDING.computeIfPresent(m.out(), (k, v) -> v[0] - dlt <= 0 ? null : new long[] { v[0] - dlt, v[1] }); }
            if (!checked) {
                checked = true;
                var p = PENDING.get(m.out());
                if (p != null && System.currentTimeMillis() - p[1] > 20 * 60_000L) { PENDING.remove(m.out()); p = null; }
                if (p != null && p[0] >= want) { put = true; Log.d("SMELTER", "er zit nog " + p[0] + "x van eerder in de smelter: niet opnieuw vullen"); }
            }
            if (sub != null) {
                var s = sub.tick(c, h);
                if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
                sub = null;
                // De invoer moet er echt in: lukte dat niet, opnieuw (en na twee keer mislukt). Anders telt oud resultaat
                // uit de uitvoerkist als "gesmolten" (gezien op Stonehaven: hij kwam niet bij de invoerkist en meldde 32/32).
                if (putting) {
                    putting = false;
                    int done = invBefore - Skills.count(c, Skills.item(in));
                    if (done > 0) PENDING.merge(m.out(), new long[] { done, System.currentTimeMillis() }, (a, b) -> new long[] { a[0] + b[0], b[1] });
                    if (done <= 0) {
                        put = false;
                        Log.d("SMELTER", "invoer lukte niet: " + s.info());
                        if (++putFails >= 2) return Skills.Status.fail("Ik kreeg het " + in.replace("minecraft:", "") + " niet in de smelter: " + s.info());
                    }
                    return Skills.Status.BUSY;
                }
                if (s.state() == Skills.State.MISLUKT && !(s.info() != null && s.info().startsWith("Niets"))) {
                    Log.d("SMELTER", "stap mislukt: " + s.info());
                    if (s.info() != null && s.info().contains("niet zien of bereiken") && ++outFails >= 3)
                        return Skills.Status.fail("Ik kan niet bij de uitvoerkist van de smelter (" + m.out().toShortString() + "). Wat ik erin deed, zit er nog in.");
                    if (++idle > 6) return Skills.Status.fail("De smelter lukte niet: " + s.info());
                }
                return Skills.Status.BUSY;
            }
            if (got >= want) { Log.d("SMELTER", "klaar: " + got + "/" + want + " " + out); return Skills.Status.done(""); }
            int inInv = Skills.count(c, Skills.item(in));
            if (!put) {
                // Eerste keer: wat nodig is plus de marge erin (wat ik heb).
                put = true; puts++;
                int n = Math.min(inInv, want - got + margin(want - got));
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
                if (got == 0 && inInv > 0 && puts < 2 && outFails == 0) {
                    lastGain = now;
                    int n = Math.min(inInv, want - got + margin(want - got));
                    puts++; idle = 0;
                    Log.d("SMELTER", "te weinig uit de smelter (" + got + "/" + want + "), bijvullen met " + n);
                    sub = new Skills.Chest(m.in(), false, Skills.item(in), n, "Smelter bijvullen: " + n + "x " + in.replace("minecraft:", ""));
                    return Skills.Status.BUSY;
                }
                Log.d("SMELTER", "gestopt bij " + got + "/" + want + "; de rest van " + in + " doe ik 20 min in een gewone oven");
                SLOW.put(m.out() + "|" + in, now); PENDING.remove(m.out());
                return got > 0 ? Skills.Status.done("De smelter gaf " + got + " van " + want + " " + out.replace("minecraft:", "") + ".")
                    : Skills.Status.fail("Er kwam niets uit de smelter (" + out.replace("minecraft:", "") + "). Heeft hij brandstof?");
            }
            // Om de paar seconden de uitvoer leeghalen.
            polls++;
            // Niet elke 6 s: steeds iets langer wachten (4, 7, 10 ... tot 20 s), zodat hij je kisten niet blijft openklikken.
            sub = new Skills.Seq(List.of(new Skills.Wait(Math.min(20, 1 + 3 * polls)),
                new Skills.Chest(m.out(), true, Skills.item(out), want - got, "Uit de smelter: " + out.replace("minecraft:", "") + " (" + got + "/" + want + ")")));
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
