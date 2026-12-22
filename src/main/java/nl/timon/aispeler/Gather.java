package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import java.util.*;
import java.util.function.Consumer;

/** "Verzamel alle materialen van deze schematic": per item uit de materialenlijst haalt de AI wat er al in je kisten
 * (en in shulkers in je kisten) ligt, craft, smelt of zaagt wat ontbreekt (eerst tussenproducten, met alle
 * Minecraft-recepten), en legt het resultaat weg: in kisten of shulkers met jouw label, in shulkers die hij neerzet,
 * of in een eigen nieuwe kist per item. Kisten in de buurt die hij nog niet kent, opent hij eerst om te kijken.
 * Wat er al bij je is (ook in shulkers in je inventaris) telt mee. Wat niet te krijgen is, meldt hij. */
final class Gather implements Skills.Task {
    private final List<Map.Entry<String, Integer>> items;
    private final Memory memory; private final String dim; private final Consumer<String> say; private final String name;
    private final Map<String, Integer> delivered = new LinkedHashMap<>(), missing = new LinkedHashMap<>(), already = new LinkedHashMap<>();
    private final Map<String, BlockPos> outChest = new HashMap<>();
    private final Set<BlockPos> ours = new HashSet<>(), full = new HashSet<>();
    private final List<String> problems = new ArrayList<>();
    private final Deque<BlockPos> toPeek = new ArrayDeque<>();
    private Map<String, List<Crafting.Recipe>> recipes;
    private BlockPos base; private int idx, noProgress, fetchFails; private Skills.Task batch; private String batchItem; private boolean fetching, told;
    private int deliveredBefore, invBefore;

    private final boolean shulkers; private final String label;
    Gather(String name, Map<String, Integer> want, Memory memory, String dim, Consumer<String> say) { this(name, want, memory, dim, say, false, ""); }
    Gather(String name, Map<String, Integer> want, Memory memory, String dim, Consumer<String> say, boolean shulkers, String label) {
        this.label = label == null ? "" : label;
        this.shulkers = shulkers; this.name = name; this.items = new ArrayList<>(want.entrySet()); this.memory = memory; this.dim = dim; this.say = say;
    }
    /** Alles achter elkaar in dezelfde bak tot hij vol is (shulkers of gelabelde kisten), of per item een eigen kist. */
    private boolean fill() { return shulkers || !label.isEmpty(); }
    public String titel() {
        if (!toPeek.isEmpty()) return "Materialen voor " + name + ": kisten bekijken (nog " + toPeek.size() + ")" + (batch != null ? " · " + batch.titel() : "");
        String now = idx < items.size() ? items.get(idx).getKey().replace("minecraft:", "").replace('_', ' ') : "klaar";
        return "Materialen voor " + name + ": " + Math.min(idx + 1, items.size()) + " van " + items.size() + " (" + now + ")" + (batch != null ? " · " + batch.titel() : "");
    }
    public String doing() { return batch != null ? batch.doing() : ""; }
    public void reset() { if (batch != null) batch.reset(); }

    static int stackSize(String id) {
        try { return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id))).getMaxStackSize(); } catch (RuntimeException e) { return 64; }
    }
    private Map<String, Integer> inventory(Minecraft c) {
        var m = new HashMap<String, Integer>();
        for (var s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty()) m.merge(Workbench.id(s), s.getCount(), Integer::sum);
        return m;
    }
    private int invTotal(Minecraft c) { int n = 0; for (var s : c.player.getInventory().getNonEquipmentItems()) n += s.getCount(); return n; }
    /** Een bak waar het heen moet (of die we zelf neerzetten) is geen bron. */
    private boolean source(Memory.Chest ch) {
        var p = new BlockPos(ch.x(), ch.y(), ch.z());
        if (!ch.dim().equals(dim) || ours.contains(p) || !memory.mayTake(ch)) return false;
        return label.isEmpty() || !Memory.labelIn(memory.label(ch.dim(), ch.x(), ch.y(), ch.z()), label);
    }
    private Map<String, Integer> available(Minecraft c) {
        var m = inventory(c);
        for (var ch : memory.chests()) {
            if (!source(ch)) continue;
            // Ook wat in shulkers in je kisten zit (die haalt hij er dan uit, zie Skills.fromShulker).
            ch.items().forEach((k, v) -> { if (!k.contains("#") && !k.contains(":leeg")) m.merge(k.endsWith("@shulker") ? k.substring(0, k.length() - 8) : k, v, Integer::sum); });
        }
        return m;
    }

    public Skills.Status tick(Minecraft c, Hands h) {
        if (recipes == null) start(c);
        if (batch != null) {
            var s = batch.tick(c, h);
            if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
            batch = null;
            if (s.state() == Skills.State.MISLUKT && s.info() != null && s.info().startsWith("Ik stop:")) {
                problems.add(s.info().substring(8).strip());
                if (total() <= 0) return Skills.Status.fail(s.info());
                say.accept(s.info()); return Skills.Status.done(summary());
            }
            if (batchItem == null) return Skills.Status.BUSY; // kist bekeken
            if (fetching) {
                // Ophalen: kwam er echt iets bij? Twee keer niets: dit item lukt niet, door naar het volgende.
                boolean gained = invTotal(c) > invBefore;
                if (s.state() == Skills.State.MISLUKT) problems.add(batchItem.replace("minecraft:", "") + " ophalen: " + s.info());
                fetchFails = gained ? 0 : fetchFails + 1;
                if (fetchFails >= 2) {
                    missing.merge(batchItem, Math.max(0, want(batchItem) - delivered.getOrDefault(batchItem, 0)), Integer::sum);
                    say.accept("Ik kon de spullen voor " + batchItem.replace("minecraft:", "") + " niet uit de kisten halen. Ik ga door met het volgende item.");
                    idx++; fetchFails = 0; noProgress = 0;
                }
                return Skills.Status.BUSY;
            }
            if (s.state() == Skills.State.MISLUKT) {
                problems.add(batchItem.replace("minecraft:", "") + ": " + s.info());
                say.accept("Bij " + batchItem.replace("minecraft:", "") + " ging iets mis (" + s.info() + "). Ik ga door met het volgende item.");
                Hands.closeScreen(c); idx++; noProgress = 0; return Skills.Status.BUSY;
            }
            noProgress = delivered.getOrDefault(batchItem, 0) > deliveredBefore ? 0 : noProgress + 1;
            return Skills.Status.BUSY;
        }
        // Eerst: kisten in de buurt die ik nog niet ken, één keer openen om te zien wat erin ligt.
        if (!toPeek.isEmpty()) {
            var p = toPeek.poll();
            if (memory.chestAt(dim, p.getX(), p.getY(), p.getZ()) == null && c.level.getBlockEntity(p) instanceof Container) { batch = new Peek(p); batchItem = null; fetching = false; }
            return Skills.Status.BUSY;
        }
        if (!told) { told = true; overview(c); }
        if (idx >= items.size()) return Skills.Status.done(summary());
        var e = items.get(idx);
        String item = e.getKey();
        int rest = e.getValue() - delivered.getOrDefault(item, 0);
        if (rest <= 0 || noProgress >= 3) { if (rest > 0) missing.merge(item, rest, Integer::sum); idx++; noProgress = 0; fetchFails = 0; return Skills.Status.BUSY; }
        var have = available(c);
        String key = fill() ? "*" : item;
        // Waar het heen gaat: een bak met jouw label, een shulker die ik neerzet, of een nieuwe kist.
        BlockPos out = outChest.get(key);
        if (out == null && !label.isEmpty()) {
            out = labelledTarget(c);
            if (out != null) { outChest.put(key, out); ours.add(out); }
            else if (!shulkers) return stop("ik vind geen (lege) kist met label \"" + label + "\" in de buurt");
        }
        boolean needShulker = out == null && shulkers, needChest = out == null && !shulkers;
        // Een portie die in de inventaris past.
        int free = Skills.free(c);
        int n = rest; Crafting.Result plan = null;
        while (n > 0) {
            plan = planFor(c, item, n, needChest, have);
            var hold = new HashMap<>(plan.raw()); hold.merge(item, n, Integer::sum);
            if (plan.missing().isEmpty() && Crafting.slots(hold, Gather::stackSize) <= free + slotsOf(c, hold) - (needShulker ? 2 : 1)) break;
            n = plan.missing().isEmpty() ? n / 2 : n - Math.max(1, n / 4);
        }
        if (n <= 0 || plan == null) {
            var p = Crafting.plan(Map.of(item, rest), have, recipes);
            String why = p.missing().isEmpty() ? "past niet in mijn inventaris" : "ik mis " + String.join(", ", p.missing().entrySet().stream().map(m -> m.getValue() + "x " + m.getKey().replace("minecraft:", "")).toList());
            missing.merge(item, rest, Integer::sum);
            problems.add(item.replace("minecraft:", "") + ": " + why);
            idx++; return Skills.Status.BUSY;
        }
        // 1. Ophalen wat nog niet in de inventaris zit (kisten, shulkers in kisten, een shulker om te vullen).
        var inv = inventory(c);
        var tasks = new ArrayList<Skills.Task>();
        for (var r : plan.raw().entrySet()) {
            int need = r.getValue() - inv.getOrDefault(r.getKey(), 0);
            if (need > 0) fetch(c, r.getKey(), need, tasks);
        }
        if (needShulker && !hasUsableShulker(c)) {
            var from = memory.chests().stream().filter(ch -> source(ch)
                    && ch.items().entrySet().stream().anyMatch(en -> (label.isEmpty() ? en.getKey().equals("shulker:leeg") : en.getKey().startsWith("shulker#") && Memory.labelIn(en.getKey().substring(8), label)) && en.getValue() > 0))
                .min(Comparator.comparingDouble(ch -> c.player.blockPosition().distSqr(new BlockPos(ch.x(), ch.y(), ch.z())))).orElse(null);
            if (from == null) return stop(label.isEmpty() ? "geen lege shulkerbox meer (niet bij me en niet in een kist die ik ken)"
                : "geen shulker \"" + label + "\" met ruimte (niet neergezet, niet bij me en niet in een kist die ik ken)");
            tasks.add(new Skills.Chest(new BlockPos(from.x(), from.y(), from.z()), true, this::usable, 1, label.isEmpty() ? "Lege shulkerbox ophalen" : "Shulker \"" + label + "\" ophalen"));
        }
        if (!tasks.isEmpty()) {
            batch = new Skills.Seq(tasks); batchItem = item; fetching = true; invBefore = invTotal(c);
            return Skills.Status.BUSY;
        }
        // 2. Alles is er: craften / smelten / zagen, dan wegleggen.
        for (var st : plan.steps()) tasks.add(Stations.step(st));
        if (out == null) {
            out = spot(c);
            if (out == null) return stop("geen plek meer voor een nieuwe " + (shulkers ? "shulkerbox" : "kist") + " bij " + base.toShortString());
            outChest.put(key, out); ours.add(out); final BlockPos fout = out;
            tasks.add(new Skills.Go(out.offset(0, 0, -2), "het beginpunt"));
            tasks.add(shulkers ? new Skills.Later("shulkerbox neerzetten", () -> hasUsableShulker(Minecraft.getInstance()) ? new Skills.PlaceAt(fout, this::usable, label.isEmpty() ? "shulkerbox voor de materialen" : "shulker " + label)
                    : new Skills.Fail("Ik stop: ik vond geen " + (label.isEmpty() ? "lege shulkerbox" : "shulker \"" + label + "\" met ruimte") + "."))
                : new Skills.PlaceAt(out, Skills.item("chest"), "kist voor " + item.replace("minecraft:", "")));
        }
        tasks.add(new Deposit(item, out));
        batch = new Skills.Seq(tasks); batchItem = item; fetching = false; deliveredBefore = delivered.getOrDefault(item, 0);
        return Skills.Status.BUSY;
    }
    private int want(String item) { for (var e : items) if (e.getKey().equals(item)) return e.getValue(); return 0; }
    private int total() { return delivered.values().stream().mapToInt(Integer::intValue).sum(); }
    private Skills.Status stop(String why) {
        problems.add(why);
        if (total() <= 0) return Skills.Status.fail("Ik stop: " + why + ".");
        say.accept("Ik stop: " + why + "."); return Skills.Status.done(summary());
    }

    /** Het craftplan voor n stuks, met brandstof en een oven of steenzaag erbij als die nodig zijn en er geen is. */
    private Crafting.Result planFor(Minecraft c, String item, int n, boolean needChest, Map<String, Integer> have) {
        boolean tableNear = Workbench.Craft.findTable(c, 24) != null || Skills.count(c, Skills.item("crafting_table")) > 0;
        boolean furnaceNear = Stations.find(c, "minecraft:furnace", 24) != null || Skills.count(c, Skills.item("furnace")) > 0;
        boolean cutterNear = Stations.find(c, "minecraft:stonecutter", 24) != null || Skills.count(c, Skills.item("stonecutter")) > 0;
        return planWith(item, n, needChest, have, recipes, tableNear, furnaceNear, cutterNear);
    }
    /** Het rekenwerk van planFor, zonder Minecraft (te testen). */
    static Crafting.Result planWith(String item, int n, boolean needChest, Map<String, Integer> have, Map<String, List<Crafting.Recipe>> recipes,
                                    boolean tableNear, boolean furnaceNear, boolean cutterNear) {
        var stations = new LinkedHashMap<String, Integer>(); Map.Entry<String, Integer> fuel = null;
        Crafting.Result plan = null;
        // Twee rondes: een oven of steenzaag die ik moet maken, heeft zelf ook een werkbank nodig.
        for (int round = 0; round < 3; round++) {
            var want = new LinkedHashMap<String, Integer>(stations); // werkbank/oven/zaag eerst: die zijn nodig voor de rest
            if (fuel != null) want.merge(fuel.getKey(), fuel.getValue(), Integer::sum);
            if (needChest && !item.equals("minecraft:chest")) want.merge("minecraft:chest", 1, Integer::sum);
            want.merge(item, n, Integer::sum);
            plan = Crafting.plan(want, have, recipes);
            int smelts = 0; boolean cut = false, table = false;
            for (var st : plan.steps()) {
                if (st.recipe().kind().equals(Recipes.SMELT)) smelts += st.crafts();
                if (st.recipe().kind().equals(Recipes.CUT)) cut = true;
                if (st.recipe().kind().equals(Recipes.CRAFT) && !st.recipe().small()) table = true;
            }
            var next = new LinkedHashMap<String, Integer>();
            if (table && !tableNear && !item.equals("minecraft:crafting_table")) next.put("minecraft:crafting_table", 1);
            if (smelts > 0 && !furnaceNear && !item.equals("minecraft:furnace")) next.put("minecraft:furnace", 1);
            if (cut && !cutterNear && !item.equals("minecraft:stonecutter")) next.put("minecraft:stonecutter", 1);
            Map.Entry<String, Integer> nextFuel = null;
            if (smelts > 0) {
                // Brandstof uit wat er over is na het plan (niet de planken die ik zelf nodig heb).
                var left = new HashMap<>(have); plan.raw().forEach((k, v) -> left.merge(k, -v, Integer::sum));
                if (fuel != null) left.merge(fuel.getKey(), fuel.getValue(), Integer::sum);
                nextFuel = Stations.fuelFor(smelts, left);
                if (nextFuel == null) nextFuel = Map.entry("minecraft:coal", (int) Math.ceil(smelts / 8.0));
            }
            if (next.equals(stations) && Objects.equals(nextFuel, fuel)) break;
            stations = next; fuel = nextFuel;
        }
        return plan;
    }
    /** Ophaaltaken voor een grondstof: eerst losse items uit kisten, dan uit shulkers in kisten. */
    private void fetch(Minecraft c, String id, int need, List<Skills.Task> tasks) {
        var me = c.player.blockPosition();
        var direct = memory.chests().stream().filter(ch -> source(ch) && ch.items().getOrDefault(id, 0) > 0)
            .sorted(Comparator.comparingDouble(ch -> me.distSqr(new BlockPos(ch.x(), ch.y(), ch.z())))).toList();
        for (var ch : direct) {
            if (need <= 0) return;
            int take = Math.min(need, ch.items().get(id));
            tasks.add(new Skills.Chest(new BlockPos(ch.x(), ch.y(), ch.z()), true, Skills.item(id), take, "Ophalen: " + take + "x " + id.replace("minecraft:", "")));
            need -= take;
        }
        var inShulkers = memory.chests().stream().filter(ch -> source(ch) && ch.items().getOrDefault(id + "@shulker", 0) > 0)
            .sorted(Comparator.comparingDouble(ch -> me.distSqr(new BlockPos(ch.x(), ch.y(), ch.z())))).toList();
        for (var ch : inShulkers) {
            if (need <= 0) return;
            int take = Math.min(need, ch.items().get(id + "@shulker"));
            tasks.add(Skills.fromShulker(new BlockPos(ch.x(), ch.y(), ch.z()), id, take));
            need -= take;
        }
    }
    /** Neergezette kist of shulker met jouw label (ook een reeks zoals "sh1 tot sh5"), dichtstbijzijnde eerst. */
    private BlockPos labelledTarget(Minecraft c) {
        var me = c.player.blockPosition(); BlockPos best = null; double bd = Double.MAX_VALUE;
        for (var xyz : memory.labelledSpots(dim)) {
            var q = new BlockPos(xyz[0], xyz[1], xyz[2]);
            if (full.contains(q) || q.distSqr(me) > 160 * 160) continue;
            if (!Memory.labelIn(memory.label(dim, xyz[0], xyz[1], xyz[2]), label)) continue;
            String type = c.level.isLoaded(q) ? World.id(c.level.getBlockState(q)) : Optional.ofNullable(memory.chestAt(dim, xyz[0], xyz[1], xyz[2])).map(Memory.Chest::type).orElse("");
            if (c.level.isLoaded(q) && !(c.level.getBlockEntity(q) instanceof Container)) continue; // weg: geen doel meer
            // Gevraagd om shulkers: die eerst; een kist met precies dat label mag ook (het label is wat je noemde).
            double d = q.distSqr(me) + (shulkers && !type.endsWith("shulker_box") ? 1e9 : 0);
            if (d < bd) { bd = d; best = q; }
        }
        return best;
    }
    /** Hij zegt vooraf wat hij al weet: zo zie je meteen of hij je kisten kent. */
    private void overview(Minecraft c) {
        var avail = available(c); var mine = inventory(c); int inv = 0, chests = 0, todo = 0;
        for (var e : items) {
            int a = Math.min(e.getValue(), mine.getOrDefault(e.getKey(), 0)); inv += a;
            int b = Math.max(0, Math.min(e.getValue() - a, avail.getOrDefault(e.getKey(), 0) - mine.getOrDefault(e.getKey(), 0))); chests += b;
            todo += e.getValue() - a - b;
        }
        int sh = already.values().stream().mapToInt(Integer::intValue).sum();
        long known = memory.chests().stream().filter(ch -> ch.dim().equals(dim)).count();
        say.accept("Al bij je: " + (inv + sh) + " items" + (sh > 0 ? " (" + sh + " in shulkers in je inventaris, die laat ik met rust)" : "") + ". In de " + known
            + " kisten die ik ken: " + chests + ". Nog te craften, smelten of zagen (of niet gevonden): " + todo + ".");
    }
    private void start(Minecraft c) {
        recipes = Recipes.all(c); base = c.player.blockPosition();
        // Wat al in shulkers in je inventaris zit (bv. wither roses), telt als binnen: die shulkers laat hij met rust.
        var have = new HashMap<String, Integer>();
        for (var st : c.player.getInventory().getNonEquipmentItems()) {
            var cont = Skills.shulker(st) ? st.get(net.minecraft.core.component.DataComponents.CONTAINER) : null;
            if (cont != null) cont.nonEmptyItemCopyStream().forEach(x -> have.merge(Workbench.id(x), x.getCount(), Integer::sum));
        }
        for (int i = 0; i < items.size(); i++) {
            var e = items.get(i); int got = Math.min(e.getValue(), have.getOrDefault(e.getKey(), 0));
            if (got <= 0) continue;
            already.put(e.getKey(), got);
            items.set(i, Map.entry(e.getKey(), e.getValue() - got));
        }
        items.removeIf(e -> e.getValue() <= 0);
        // Kisten, vaten en shulkers binnen 32 blokken die ik nog niet ken: eerst even in kijken (dichtstbij eerst, als een route).
        var found = new ArrayList<BlockPos>();
        int cx = base.getX() >> 4, cz = base.getZ() >> 4;
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (!c.level.hasChunk(cx + dx, cz + dz)) continue;
            for (var be : c.level.getChunk(cx + dx, cz + dz).getBlockEntities().values()) {
                if (!(be instanceof Container)) continue;
                var p = be.getBlockPos();
                String id = World.id(be.getBlockState());
                if (!(id.endsWith("chest") || id.endsWith("barrel") || id.endsWith("shulker_box")) || id.endsWith("ender_chest")) continue;
                if (p.distSqr(base) > 32 * 32 || memory.chestAt(dim, p.getX(), p.getY(), p.getZ()) != null) continue;
                String l = memory.label(dim, p.getX(), p.getY(), p.getZ());
                if (l.equals("niet aanraken") || l.equals("invoer") || !label.isEmpty() && Memory.labelIn(l, label)) continue;
                // Dubbele kist: één helft is genoeg.
                var st = be.getBlockState();
                if (st.hasProperty(net.minecraft.world.level.block.ChestBlock.TYPE) && st.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE) {
                    var other = p.relative(net.minecraft.world.level.block.ChestBlock.getConnectedDirection(st));
                    if (found.contains(other) || memory.chestAt(dim, other.getX(), other.getY(), other.getZ()) != null) continue;
                }
                found.add(p.immutable());
            }
        }
        // Volgorde: steeds de dichtstbijzijnde vanaf de vorige.
        var at = base;
        while (!found.isEmpty() && toPeek.size() < 48) {
            final var from = at;
            var next = found.stream().min(Comparator.comparingDouble(q -> q.distSqr(from))).get();
            found.remove(next); toPeek.add(next); at = next;
        }
        if (!toPeek.isEmpty()) say.accept("Ik kijk eerst even in " + toPeek.size() + (toPeek.size() == 1 ? " kist" : " kisten") + " in de buurt die ik nog niet ken.");
    }
    /** Een kist openen, wachten tot de inhoud binnen is (dan onthoudt de mod hem), en weer dicht. */
    private static final class Peek implements Skills.Task {
        final BlockPos at; Skills.Open open; int ticks; boolean marked;
        Peek(BlockPos at) { this.at = at; }
        public String titel() { return "In de kist kijken bij " + at.toShortString(); }
        public void reset() { open = null; ticks = 0; }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (c.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> s && !(s.getMenu() instanceof net.minecraft.world.inventory.InventoryMenu)) {
                if (!marked) { AiSpeler.usedBlock(at); marked = true; }
                if (++ticks < 16 || s.getMenu().getStateId() == 0 && ticks < 100) return Skills.Status.BUSY;
                Hands.closeScreen(c);
                return Skills.Status.done("");
            }
            if (c.gui.screen() != null) { Hands.closeScreen(c); return Skills.Status.BUSY; }
            if (ticks > 0) return Skills.Status.done(""); // ging dicht
            if (open == null) open = new Skills.Open(at);
            var s = open.tick(c, h);
            return s.state() == Skills.State.MISLUKT ? Skills.Status.done("") : Skills.Status.BUSY; // niet te openen: overslaan
        }
    }
    /** Wegzetten in de eigen kist en tellen hoeveel er echt in ging. Bleef er iets over, dan was de kist vol. */
    private final class Deposit implements Skills.Task {
        final String item; final BlockPos at; final Skills.Chest inner; int before = -1;
        Deposit(String item, BlockPos at) { this.item = item; this.at = at; inner = new Skills.Chest(at, false, Skills.item(item), Integer.MAX_VALUE - 1, "In de kist: " + item.replace("minecraft:", "")); }
        public String titel() { return inner.titel(); }
        public void reset() { inner.reset(); }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (before < 0) before = Skills.count(c, Skills.item(item));
            var s = inner.tick(c, h);
            if (s.state() == Skills.State.BEZIG) return s;
            int after = Skills.count(c, Skills.item(item));
            delivered.merge(item, before - after, Integer::sum);
            if (after > 0) { outChest.remove(fill() ? "*" : item); full.add(at); }
            return s.state() == Skills.State.MISLUKT ? s : Skills.Status.done("");
        }
    }
    /** Een shulker die ik mag vullen: met jouw label (in het shulkermenu gegeven, of de naam uit een aambeeld) en nog ruimte,
     * of zonder label een lege. */
    boolean usable(ItemStack s) {
        if (!Skills.shulker(s)) return false;
        if (label.isEmpty()) return empty(s);
        return Skills.shulkerRoom(s) > 0 && Memory.labelIn(Skills.shulkerLabel(s, memory), label);
    }
    static boolean empty(ItemStack s) {
        var cont = s.get(net.minecraft.core.component.DataComponents.CONTAINER);
        return cont == null || cont.nonEmptyItemCopyStream().findAny().isEmpty();
    }
    private boolean hasUsableShulker(Minecraft c) {
        for (var s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty() && usable(s)) return true;
        return false;
    }
    /** Vakken die deze items nu al innemen (die komen niet bovenop de vrije vakken). */
    private int slotsOf(Minecraft c, Map<String, Integer> items) {
        int n = 0;
        for (var s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty() && items.containsKey(Workbench.id(s))) n++;
        return n;
    }
    /** De volgende plek in een rij kisten naast het beginpunt: om de twee blokken (zodat ze geen dubbele kist worden). */
    private BlockPos spot(Minecraft c) {
        var lvl = c.level;
        for (int row = 0; row < 6; row++)
            for (int k = 0; k < 16; k++) {
                int dx = (k % 2 == 0 ? 1 : -1) * (k / 2) * 2; // vanaf het midden naar buiten, niet eerst 15 blokken opzij
                for (int dy : new int[] { 0, 1, -1 }) {
                    var p = base.offset(dx, dy, 3 + row * 3);
                    if (ours.contains(p)) continue;
                    var st = lvl.getBlockState(p);
                    if (!st.canBeReplaced() || !st.getFluidState().isEmpty() || !lvl.getBlockState(p.above()).isAir()) continue;
                    if (lvl.getBlockState(p.below()).getCollisionShape(lvl, p.below()).isEmpty()) continue;
                    boolean chestNext = false;
                    if (!shulkers) for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) chestNext |= World.id(lvl.getBlockState(p.relative(d))).endsWith("chest");
                    if (!chestNext) return p;
                }
            }
        return null;
    }
    private String summary() {
        int types = 0, total = 0;
        for (var v : delivered.values()) if (v > 0) { types++; total += v; }
        String where = !label.isEmpty() ? (shulkers ? " shulkers" : " bakken") + " met label \"" + label + "\"" : shulkers ? " shulkerboxen bij " + base.toShortString() : " nieuwe kisten bij " + base.toShortString();
        var sb = new StringBuilder("Materialen voor " + name + ": " + total + " items van " + types + " soorten in " + ours.size() + where + ".");
        if (!already.isEmpty()) sb.append(" Zat al in shulkers in je inventaris: ").append(String.join(", ", already.entrySet().stream().limit(8).map(m -> m.getValue() + "x " + m.getKey().replace("minecraft:", "")).toList())).append('.');
        if (!missing.isEmpty()) sb.append(" Niet gelukt: ").append(String.join(", ", missing.entrySet().stream().limit(12).map(m -> m.getValue() + "x " + m.getKey().replace("minecraft:", "")).toList())).append('.');
        if (!problems.isEmpty()) sb.append(" (").append(String.join("; ", problems.stream().limit(5).toList())).append(')');
        return sb.toString();
    }
}
