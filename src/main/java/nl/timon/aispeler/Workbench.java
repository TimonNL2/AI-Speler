package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.*;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Craften zoals jij: recepten uit je eigen receptenboek, de werkbank openen (of je inventaris voor kleine recepten),
 * ingrediënten met de muis in het raster leggen en het resultaat eruit shift-klikken. */
final class Workbench {
    static String id(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).toString(); }

    /** Alle craftrecepten die je kent (je receptenboek), per resultaat. */
    static Map<String, List<Crafting.Recipe>> recipes(Minecraft c) {
        var out = new HashMap<String, List<Crafting.Recipe>>();
        var ctx = SlotDisplayContext.fromLevel(c.level);
        for (var col : c.player.getRecipeBook().getCollections())
            for (var e : col.getRecipes()) {
                try {
                    List<SlotDisplay> ing; int w = 0, h = 0;
                    if (e.display() instanceof ShapedCraftingRecipeDisplay sd) { ing = sd.ingredients(); w = sd.width(); h = sd.height(); }
                    else if (e.display() instanceof ShapelessCraftingRecipeDisplay sl) ing = sl.ingredients();
                    else continue;
                    var res = e.resultItems(ctx);
                    if (res.isEmpty() || res.getFirst().isEmpty()) continue;
                    var cells = new ArrayList<List<String>>();
                    for (var d : ing) {
                        var ids = new ArrayList<String>();
                        for (var st : d.resolveForStacks(ctx)) { String i = id(st); if (!ids.contains(i)) ids.add(i); if (ids.size() >= 32) break; }
                        cells.add(ids);
                    }
                    var r = new Crafting.Recipe(id(res.getFirst()), res.getFirst().getCount(), w, h, cells);
                    out.computeIfAbsent(r.result(), k -> new ArrayList<>()).add(r);
                } catch (RuntimeException ex) { /* vreemd recept: overslaan */ }
            }
        return out;
    }

    /** Een recept een aantal keer craften. Opent zelf de werkbank (of je inventaris als 2x2 genoeg is). */
    /** Klikken per tik in het craftraster. Meer dan één tegelijk liet items in het verkeerde vak belanden (getest in een echte client). */
    static int CLICKS = Integer.getInteger("aispeler.craftClicks", 1);
    /** Vaste grond met twee vrij erboven, hooguit 12 opzij en 40 lager dan ik; de dichtstbijzijnde. Nooit in of vlak bij water, lava of vuur. */
    static BlockPos schuin(Minecraft c) {
        var me = c.player.blockPosition(); BlockPos best = null; double bd = Double.MAX_VALUE;
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) for (int d = 1; d < 40; d++) {
            var q = me.offset(x, -d, z); var st = c.level.getBlockState(q);
            if (st.isAir()) continue;
            if (st.getFluidState().isEmpty() && st.isFaceSturdy(c.level, q, net.minecraft.core.Direction.UP) && c.level.getBlockState(q.above()).isAir() && c.level.getBlockState(q.above(2)).isAir() && !World.hot(c.level, q.above())) {
                double r = q.distSqr(me); if (r < bd) { bd = r; best = q.above(); }
            }
            break;
        }
        return best;
    }
    static final class Craft implements Skills.Task {
        final Crafting.Recipe r; final List<String> chosen; private boolean some; private int zeroes, left, batch, wait, idle, wrong, check = -1, checkT, lastSeen, stable, made, dbg, dbgClick, lastState = -1, quiet, settleT; private boolean clicked, madeTable, askedTable, dugNiche; private int downs; private Skills.Task sub; private int approach;
        private net.minecraft.core.BlockPos toTable, spotWas; private int misses;
        private static final Map<BlockPos, Long> NOSPOT = new java.util.concurrent.ConcurrentHashMap<>();
        Craft(Crafting.Step s) { r = s.recipe(); chosen = s.chosen(); left = s.crafts(); }
        public String titel() { return "Craften: " + r.result().replace("minecraft:", "").replace('_', ' ') + " (nog " + left + "x)"; }
        public void reset() { sub = null; batch = 0; wait = 0; check = -1; }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (left <= 0) { Hands.closeScreen(c); return Skills.Status.done(""); }
            // Al in open-afstand van de werkbank: aangekomen (24-12: 6 s zweven op minder dan één blok van het punt).
            if (sub != null && toTable != null && World.aimUse(c, toTable, Skills.REACH) != null) { sub = null; toTable = null; Skills.Mine.release(c, h); Skills.Walk.stop(c, h); return Skills.Status.BUSY; }
            if (sub != null) {
                var s = sub.tick(c, h);
                if (s.state() == Skills.State.BEZIG) return s;
                sub = null; toTable = null;
                if (s.state() == Skills.State.MISLUKT) return s;
            }
            var screen = c.gui.screen();
            if (screen instanceof AbstractContainerScreen<?> cs && cs.getMenu() instanceof AbstractCraftingMenu m && (m.getGridWidth() >= 3 || r.small())) {
                wait = 0;
                return work(c, m);
            }
            if (screen != null) {
                // Een verkeerd menu (bijvoorbeeld een kist naast de werkbank): sluiten en opnieuw richten.
                if (screen instanceof AbstractContainerScreen<?> && ++wrong % 20 == 1) Log.d("CRAFT", "verkeerd menu open (" + screen.getClass().getSimpleName() + "), ik sluit het");
                if (wrong > 200) return Skills.Status.fail("Er ging steeds een ander menu open in plaats van de werkbank.");
                Hands.closeScreen(c); idle = 0; return Skills.Status.BUSY;
            }
            if (r.small()) {
                if (wait++ % 20 == 0) h.tap(c, Hands.Key.INVENTARIS);
                return wait > 80 ? Skills.Status.fail("Inventaris ging niet open.") : Skills.Status.BUSY;
            }
            if (spotWas != null && World.id(c.level.getBlockState(spotWas)).equals("minecraft:crafting_table")) { OWN.add(spotWas); Brain.note("Eigen werkbank neergezet op " + spotWas.toShortString() + "."); spotWas = null; }
            // Een werkbank: binnen bereik openen, anders erheen, anders er een neerzetten.
            // Onder de grond met een eigen werkbank bij me: niet door het gesteente naar een werkbank verderop.
            var table = findTable(c, 5);
            if (table == null && !(Resources.Kit.below(c) && Skills.count(c, Skills.item("crafting_table")) > 0)) table = findTable(c, 24);
            if (table == null) {
                if (Skills.count(c, Skills.item("crafting_table")) == 0) {
                    // Zelf een werkbank maken uit planken of stammen die ik bij me heb (in de 2x2 van de inventaris).
                    if (!madeTable) {
                        madeTable = true;
                        var inv = new HashMap<String, Integer>();
                        for (var st : c.player.getInventory().getNonEquipmentItems()) if (!st.isEmpty()) inv.merge(id(st), st.getCount(), Integer::sum);
                        var tp = Crafting.plan(Map.of("minecraft:crafting_table", 1), inv, Recipes.all(c));
                        if (tp.missing().isEmpty() && !tp.steps().isEmpty() && tp.steps().stream().allMatch(st -> st.recipe().small())) {
                            Log.d("CRAFT", "geen bruikbare werkbank: ik maak er zelf een");
                            sub = new Skills.Seq(tp.steps().stream().map(st -> (Skills.Task) new Craft(st)).toList());
                            return Skills.Status.BUSY;
                        }
                    }
                    // Geen planks bij me: er eerst een halen of maken (hout uit een kist of van een boom).
                    if (!askedTable && Resources.supply != null) {
                        askedTable = true; Log.d("CRAFT", "geen werkbank en geen hout bij me: eerst een crafting table halen");
                        sub = new Skills.Optional(Resources.supply.apply("crafting_table", 1), "Crafting table halen"); return Skills.Status.BUSY;
                    }
                    return Skills.Status.fail("Geen werkbank in de buurt en ik heb er geen bij me.");
                }
                // Kwam de vorige er niet te staan: die plek een minuut overslaan (24-12: 30 keer dezelfde plek in 10 s).
                if (spotWas != null) { NOSPOT.put(spotWas, System.currentTimeMillis()); Log.d("CRAFT", "werkbank kwam niet op " + spotWas.toShortString() + ", ik neem een andere plek"); spotWas = null; if (++misses > 4) return Skills.Status.fail("De crafting table neerzetten lukte hier niet."); }
                NOSPOT.values().removeIf(at -> System.currentTimeMillis() - at > 60_000);
                var spot = Skills.tableSpot(c, NOSPOT.keySet());
                if (spot == null && !dugNiche && Resources.Kit.below(c)) { dugNiche = true; sub = Skills.niche(c); if (sub != null) { Log.d("CRAFT", "geen plek voor de werkbank: ik hak er een in de wand"); return Skills.Status.BUSY; } }
                // Hoog in de lucht (gezien 25-12: na een creeper weglokken bleef hij hangen, en drie items mislukten): eerst naar de
                // grond eronder, dan opnieuw zoeken.
                if (spot == null && downs < 2) {
                    var p0 = c.player.blockPosition();
                    for (int d = 1; d < 80; d++) {
                        var q = p0.below(d); var st = c.level.getBlockState(q);
                        if (!st.getFluidState().isEmpty()) break; // water of lava: niet hier
                        if (st.isFaceSturdy(c.level, q, net.minecraft.core.Direction.UP) && c.level.getBlockState(q.above()).isAir() && c.level.getBlockState(q.above(2)).isAir()) {
                            if (d <= 2) break; // ik sta al op de grond
                            downs++; Log.d("CRAFT", "geen plek voor de werkbank in de lucht: eerst naar de grond op " + q.above().toShortString());
                            sub = new Skills.Optional(new Skills.Seq(List.of(new Skills.Go(q.above(), "de grond"), new Skills.Optional(new Skills.Land(), "Landen"))), "Naar de grond");
                            return Skills.Status.BUSY;
                        }
                    }
                }
                // Recht onder mij niets (31-12: zwevend boven huis): de dichtstbijzijnde vaste grond schuin onder mij.
                if (spot == null && downs < 3 && !c.player.onGround()) {
                    var grond = schuin(c);
                    if (grond != null) { downs++; Log.d("CRAFT", "geen plek voor de werkbank: ik land op " + grond.toShortString()); sub = new Skills.Optional(new Skills.Seq(List.of(new Skills.Go(grond, "de grond"), new Skills.Optional(new Skills.Land(), "Landen"))), "Naar de grond"); return Skills.Status.BUSY; }
                }
                if (spot == null) return Skills.Status.fail("Geen plek voor een werkbank.");
                Log.d("CRAFT", "ik zet mijn eigen werkbank neer op " + spot.toShortString());
                spotWas = spot.immutable(); sub = new Skills.Optional(new Skills.PlaceAt(spot, Skills.item("crafting_table"), "werkbank"), "Werkbank neerzetten");
                return Skills.Status.BUSY;
            }
            Vec3 aim = World.aimUse(c, table, Skills.REACH);
            if (aim == null) {
                sub = new Skills.Go(table, "de werkbank"); toTable = table;
                // Deze werkbank is niet te bereiken (bv. ingebouwd met een blok erop): een andere nemen, of er zelf een neerzetten.
                if (++wait > 3) { BAD.add(table); wait = 0; Log.d("CRAFT", "werkbank " + table.toShortString() + " is niet te bereiken, ik neem een andere"); sub = null; return Skills.Status.BUSY; }
                return Skills.Status.BUSY;
            }
            Skills.lookAt(c, table, aim, 2);
            // Alleen klikken als ik echt op de werkbank richt, anders gaat er een kist ernaast open.
            boolean onTable = c.hitResult instanceof net.minecraft.world.phys.BlockHitResult b && b.getBlockPos().equals(table);
            if (onTable && Skills.safeHand(c, h)) return Skills.Status.BUSY;
            if (++idle % 10 == 0 && onTable) h.tap(c, Hands.Key.GEBRUIK);
            // Na 2 s zonder menu: dichterbij gaan staan (gezien: 40 s klikken vanaf 4,5 blok, net buiten bereik).
            if (idle % 40 == 0 && approach < 3) {
                approach++;
                Log.d("CRAFT", "werkbank " + table.toShortString() + " gaat niet open (" + (onTable ? "klik kwam niet aan" : "ik richt op " + (c.hitResult instanceof net.minecraft.world.phys.BlockHitResult b2 ? World.id(c.level.getBlockState(b2.getBlockPos())) + " " + b2.getBlockPos().toShortString() : "niets")) + ", afstand " + String.format(java.util.Locale.ROOT, "%.1f", c.player.getEyePosition().distanceTo(Vec3.atCenterOf(table))) + "): dichterbij (" + approach + ")");
                sub = new Skills.Walk(table, approach == 1 ? 1.8 : 1.2, null);
                return Skills.Status.BUSY;
            }
            if (idle > 200) return Skills.Status.fail("De werkbank ging niet open.");
            return Skills.Status.BUSY;
        }
        static final Set<BlockPos> BAD = java.util.concurrent.ConcurrentHashMap.newKeySet();
        /** Werkbanken die ik zelf neerzette: na de opdracht weer opruimen. */
        static final Set<BlockPos> OWN = java.util.concurrent.ConcurrentHashMap.newKeySet();
        static BlockPos findTable(Minecraft c, int r) {
            var p = c.player.blockPosition(); BlockPos best = null; double bd = Double.MAX_VALUE;
            var m = new BlockPos.MutableBlockPos();
            for (int dx = -r; dx <= r; dx++) for (int dy = -6; dy <= 6; dy++) for (int dz = -r; dz <= r; dz++) {
                if (!World.id(c.level.getBlockState(m.set(p.getX() + dx, p.getY() + dy, p.getZ() + dz))).equals("minecraft:crafting_table") || BAD.contains(m)) continue;
                double d = m.distSqr(p);
                if (d < bd) { bd = d; best = m.immutable(); }
            }
            return best;
        }
        /** Raster-index voor ingrediënt i van het recept in een raster van gw breed. */
        int cell(int i, int gw) {
            if (r.width() > 0) return (i / r.width()) * gw + (i % r.width());
            int k = 0;
            for (int j = 0; j < i; j++) if (!chosen.get(j).isEmpty()) k++;
            return k;
        }
        private Skills.Status work(Minecraft c, AbstractCraftingMenu m) {
            var grid = m.getInputGridSlots(); int gw = m.getGridWidth();
            var inv = c.player.getInventory();
            // Na klikken eerst wachten tot de server bijgewerkt is (de menu-teller staat 2 tikken stil). Anders zet een
            // late update van de server het raster terug, klik ik opnieuw en komen er dubbel zoveel items in een vak
            // (gezien in een echte client: 12 in plaats van 6). Op een server met vertraging is dit nog belangrijker.
            int sid = m.getStateId();
            if (sid != lastState) { lastState = sid; quiet = 0; } else quiet++;
            if (clicked && quiet < 3 && settleT++ < 40) return Skills.Status.BUSY;
            clicked = false; settleT = 0;
            // Na het pakken van het resultaat: pas doortellen als de items echt in mijn inventaris zitten.
            if (check >= 0) {
                // Shift-klik op het resultaat komt in delen binnen (de server bevestigt per craft): wachten tot het aantal
                // een paar tikken niet meer verandert, en dan pas tellen hoeveel crafts het waren.
                int now = Skills.count(c, Skills.item(r.result()));
                if (now != lastSeen) { lastSeen = now; stable = 0; }
                checkT++;
                if (++stable < 6 && checkT < 60) return Skills.Status.BUSY;
                int got = now - check, per = Math.max(1, r.count());
                Log.d("CRAFT", r.result().replace("minecraft:", "") + ": " + got + " erbij (" + (got + per - 1) / per + " crafts), nog " + Math.max(0, left - (got + per - 1) / per) + " te gaan");
                if (got > 0 && Owned.active() && Gear.PIECES.contains(r.result())) Owned.add(Owned.sig(r.result(), Map.of(), ""), got);
                if (got > 0) { left -= (got + per - 1) / per; zeroes = 0; some = true; }
                else {
                    Log.d("CRAFT", "resultaat " + r.result() + " kwam niet in mijn inventaris; opnieuw");
                    // Drie keer niets: mijn tas is vol (27-12: 21 keer 25 s stil bij oak planks). Met wat ik heb verder; de volgende stap maakt er iets van.
                    if (++zeroes >= 3) { Log.d("CRAFT", r.result() + ": geen plek meer, verder met wat ik heb (nog " + left + ")"); Hands.closeScreen(c); return Skills.Status.done(""); }
                }
                check = -1; batch = 0; idle = 0;
                if (left <= 0) { Hands.closeScreen(c); return Skills.Status.done(""); }
            }
            if (batch == 0) {
                // Hoeveel keer nu: beperkt door de stapelgrootte en wat ik bij me heb.
                var uses = new HashMap<String, Integer>();
                for (var ch : chosen) if (!ch.isEmpty()) uses.merge(ch, 1, Integer::sum);
                int b = Math.min(left, 64);
                for (var e : uses.entrySet()) {
                    int have = Skills.count(c, Skills.item(e.getKey()).and(Owned::plain)); // nooit iets met enchants of een naam opmaken
                    for (var g : grid) if (!g.getItem().isEmpty() && id(g.getItem()).equals(e.getKey())) have += g.getItem().getCount();
                    b = Math.min(b, have / e.getValue());
                    var proto = new ItemStack(BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(e.getKey())));
                    b = Math.min(b, proto.getMaxStackSize());
                }
                if (b <= 0) {
                    var why = new StringBuilder();
                    for (var e : uses.entrySet()) why.append(' ').append(e.getKey().replace("minecraft:", "")).append(' ').append(Skills.count(c, Skills.item(e.getKey()))).append('/').append(e.getValue());
                    Log.d("CRAFT", "niet genoeg ingrediënten voor " + r.result() + ", nog " + left + " crafts; per craft (heb/nodig):" + why + " | raster " + gw + " breed, recept " + chosen + " | in raster " + grid.stream().map(g -> g.getItem().isEmpty() ? "-" : id(g.getItem()).replace("minecraft:", "") + "x" + g.getItem().getCount()).toList());
                    // Al een deel gemaakt (de vorige stap stopte vroeg met een volle tas): dat is geen mislukking, de lijst rekent opnieuw.
                    if (some) { Log.d("CRAFT", r.result() + ": deel gemaakt, rest later (nog " + left + ")"); Hands.closeScreen(c); return Skills.Status.done(""); }
                    return Skills.Status.fail("Niet genoeg ingrediënten voor " + r.result().replace("minecraft:", "") + " (nog " + left + "x).");
                }
                batch = b;
            }
            var carried = m.getCarried();
            if (++dbg % 60 == 0) Log.d("CRAFT", "bezig " + r.result().replace("minecraft:", "") + " batch " + batch + ", cursor " + (carried.isEmpty() ? "-" : id(carried) + "x" + carried.getCount())
                + ", raster " + grid.stream().map(g -> g.getItem().isEmpty() ? "-" : id(g.getItem()).replace("minecraft:", "") + "x" + g.getItem().getCount()).toList());
            clicked = true;
            for (int clicks = 0; clicks < CLICKS; clicks++) {
                carried = m.getCarried();
                // Vakje met het verkeerde item: eerst leeg maken.
                for (int i = 0; i < grid.size(); i++) {
                    var g = grid.get(i).getItem();
                    if (g.isEmpty()) continue;
                    String want = wantAt(i, gw);
                    if (want == null || !id(g).equals(want)) { if (!carried.isEmpty()) { putBack(c, m); } else Hands.click(c, grid.get(i), true); return Skills.Status.BUSY; }
                }
                int todo = -1;
                for (int i = 0; i < chosen.size(); i++) {
                    if (chosen.get(i).isEmpty()) continue;
                    int at = cell(i, gw);
                    if (at >= grid.size()) return Skills.Status.fail("Recept past niet in dit raster.");
                    if (grid.get(at).getItem().getCount() < batch) { todo = i; break; }
                }
                if (todo < 0) break;
                String want = chosen.get(todo); var slot = grid.get(cell(todo, gw));
                if (carried.isEmpty() || !id(carried).equals(want)) {
                    if (!carried.isEmpty()) { putBack(c, m); return Skills.Status.BUSY; }
                    Slot from = null;
                    for (var s : m.slots) if (s.container == inv && !s.getItem().isEmpty() && id(s.getItem()).equals(want) && Owned.plain(s.getItem()) && (from == null || s.getItem().getCount() > from.getItem().getCount())) from = s;
                    if (from == null) {
                        // Niets meer in mijn inventaris. Liggen alle vakken al vol genoeg voor minstens één craft: dan zoveel craften.
                        // Anders het raster leeghalen (shift-klik terug) en opnieuw tellen, zodat het eerlijk verdeeld wordt.
                        int min = Integer.MAX_VALUE;
                        for (int i = 0; i < chosen.size(); i++) if (!chosen.get(i).isEmpty()) min = Math.min(min, grid.get(cell(i, gw)).getItem().getCount());
                        if (min >= 1 && min != Integer.MAX_VALUE) { batch = min; break; }
                        for (var g : grid) if (!g.getItem().isEmpty()) { Hands.click(c, g, true); return Skills.Status.BUSY; }
                        batch = 0; return Skills.Status.BUSY;
                    }
                    Hands.click(c, from, false);
                    continue;
                }
                int need = batch - slot.getItem().getCount();
                // Alles erin als het past; anders precies het aantal met rechtsklikken (in één keer, niet één per tik).
                if (carried.getCount() <= need) Hands.click(c, slot, 0, false);
                else {
                    // Rechtsklik legt er één neer; nakijken na elke klik (soms gaan er twee), zodat er niet te veel in een vak komt.
                    for (int k = 0; k < 70 && slot.getItem().getCount() < batch && !m.getCarried().isEmpty(); k++) {
                        int before = slot.getItem().getCount();
                        Hands.click(c, slot, 1, false);
                        int d = slot.getItem().getCount() - before;
                        if (d != 1 && dbgClick++ < 5) Log.d("CRAFT", "rechtsklik legde er " + d + " neer (vak " + slot.index + ", nu " + slot.getItem().getCount() + ", nodig " + batch + ")");
                        if (d <= 0) break;
                    }
                }
            }
            carried = m.getCarried();
            boolean filled = true;
            for (int i = 0; i < chosen.size(); i++) if (!chosen.get(i).isEmpty() && grid.get(cell(i, gw)).getItem().getCount() < batch) filled = false;
            if (!filled) return Skills.Status.BUSY;
            if (!carried.isEmpty()) { putBack(c, m); return Skills.Status.BUSY; }
            var result = m.getResultSlot();
            if (result.getItem().isEmpty()) { if (++idle > 40) return Skills.Status.fail("Het recept gaf niets (" + r.result().replace("minecraft:", "") + ")."); return Skills.Status.BUSY; }
            if (Skills.free(c) == 0 && Skills.count(c, Skills.item(r.result())) == 0) return Skills.Status.fail("Mijn inventaris is te vol om te craften.");
            check = Skills.count(c, Skills.item(r.result())); checkT = 0; lastSeen = check; stable = 0;
            Hands.click(c, result, true);
            return Skills.Status.BUSY;
        }
        private String wantAt(int gridIndex, int gw) {
            for (int i = 0; i < chosen.size(); i++) if (!chosen.get(i).isEmpty() && cell(i, gw) == gridIndex) return chosen.get(i);
            return null;
        }
        private static void putBack(Minecraft c, AbstractCraftingMenu m) {
            var carried = m.getCarried(); var inv = c.player.getInventory();
            Slot empty = null;
            for (var s : m.slots) {
                // Alleen gewone vakken (niet harnas of tweede hand: daar past het niet en dan blijft het aan de muis hangen).
                if (s.container != inv || s.getContainerSlot() >= 36 || !s.mayPlace(carried)) continue;
                if (!s.getItem().isEmpty() && ItemStack.isSameItemSameComponents(s.getItem(), carried) && s.getItem().getCount() < s.getItem().getMaxStackSize()) { Hands.click(c, s, false); return; }
                if (s.getItem().isEmpty() && empty == null) empty = s;
            }
            if (empty != null) Hands.click(c, empty, false);
        }
    }
}
