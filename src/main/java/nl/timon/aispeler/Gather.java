package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import java.util.*;
import java.util.function.Consumer;

/** "Craft alle items van deze schematic": per item uit de materialenlijst haalt de AI wat er al in je kisten ligt,
 * craft wat ontbreekt (eerst tussenproducten), en zet het resultaat in een eigen nieuwe kist naast de vorige, zodat
 * elk item apart staat. Grote aantallen gaan in porties die in je inventaris passen. Wat niet te krijgen is, meldt hij. */
final class Gather implements Skills.Task {
    private final List<Map.Entry<String, Integer>> items;
    private final Memory memory; private final String dim; private final Consumer<String> say; private final String name;
    private final Map<String, Integer> delivered = new LinkedHashMap<>(), missing = new LinkedHashMap<>(), already = new LinkedHashMap<>();
    private final Map<String, BlockPos> outChest = new HashMap<>();
    private final Set<BlockPos> ours = new HashSet<>(), full = new HashSet<>();
    private final List<String> problems = new ArrayList<>();
    private Map<String, List<Crafting.Recipe>> recipes;
    private BlockPos base; private int idx, noProgress; private Skills.Task batch; private String batchItem; private int deliveredBefore;

    private final boolean shulkers; private final String shulkerLabel;
    Gather(String name, Map<String, Integer> want, Memory memory, String dim, Consumer<String> say) { this(name, want, memory, dim, say, false, ""); }
    Gather(String name, Map<String, Integer> want, Memory memory, String dim, Consumer<String> say, boolean shulkers, String shulkerLabel) {
        this.shulkerLabel = shulkerLabel == null ? "" : shulkerLabel;
        this.shulkers = shulkers || !this.shulkerLabel.isEmpty(); this.name = name; this.items = new ArrayList<>(want.entrySet()); this.memory = memory; this.dim = dim; this.say = say;
    }
    public String titel() {
        String now = idx < items.size() ? items.get(idx).getKey().replace("minecraft:", "").replace('_', ' ') : "klaar";
        return "Materialen voor " + name + ": " + Math.min(idx + 1, items.size()) + " van " + items.size() + " (" + now + ")" + (batch != null ? " · " + batch.titel() : "");
    }
    public void reset() { if (batch != null) batch.reset(); }

    static int stackSize(String id) {
        try { return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id))).getMaxStackSize(); } catch (RuntimeException e) { return 64; }
    }
    private Map<String, Integer> inventory(Minecraft c) {
        var m = new HashMap<String, Integer>();
        for (var s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty()) m.merge(Workbench.id(s), s.getCount(), Integer::sum);
        return m;
    }
    /** Een neergezette shulker met het doellabel is waar het heen moet, niet waar ik het vandaan haal. */
    private boolean target(Memory.Chest ch) {
        return !shulkerLabel.isEmpty() && ch.type().endsWith("shulker_box") && Memory.labelIn(memory.label(ch.dim(), ch.x(), ch.y(), ch.z()), shulkerLabel);
    }
    private Map<String, Integer> available(Minecraft c) {
        var m = inventory(c);
        for (var ch : memory.chests()) {
            if (!ch.dim().equals(dim) || ours.contains(new BlockPos(ch.x(), ch.y(), ch.z())) || !memory.mayTake(ch) || target(ch)) continue;
            // Ook wat in shulkers in je kisten zit (die haalt hij er dan uit, zie fromShulker).
            ch.items().forEach((k, v) -> m.merge(k.endsWith("@shulker") ? k.substring(0, k.length() - 8) : k, v, Integer::sum));
        }
        return m;
    }

    public Skills.Status tick(Minecraft c, Hands h) {
        if (recipes == null) {
            recipes = Workbench.recipes(c); base = c.player.blockPosition();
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
            // Vooraf zeggen wat hij al weet: zo zie je meteen of hij je kisten kent.
            var avail = available(c); int inv = 0, chests = 0, todo = 0;
            var mine = inventory(c);
            for (var e : items) { int a = Math.min(e.getValue(), mine.getOrDefault(e.getKey(), 0)); inv += a; int b = Math.min(e.getValue() - a, avail.getOrDefault(e.getKey(), 0) - mine.getOrDefault(e.getKey(), 0)); chests += Math.max(0, b); todo += e.getValue() - a - Math.max(0, b); }
            int sh = already.values().stream().mapToInt(Integer::intValue).sum();
            say.accept("Al bij je: " + (inv + sh) + " items" + (sh > 0 ? " (" + sh + " in shulkers, die laat ik met rust)" : "") + ". In kisten die ik ken: " + chests + ". Te craften of nog niet gevonden: " + todo + ".");
        }
        if (batch != null) {
            var s = batch.tick(c, h);
            if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
            batch = null;
            if (s.state() == Skills.State.MISLUKT) {
                if (s.info() != null && s.info().startsWith("Ik stop:")) {
                    problems.add(s.info().substring(8).strip());
                    if (delivered.values().stream().mapToInt(Integer::intValue).sum() <= 0) return Skills.Status.fail(s.info());
                    say.accept(s.info()); return Skills.Status.done(summary());
                }
                problems.add(batchItem.replace("minecraft:", "") + ": " + s.info());
                say.accept("Bij " + batchItem.replace("minecraft:", "") + " ging iets mis (" + s.info() + "). Ik ga door met het volgende item.");
                Hands.closeScreen(c); idx++; noProgress = 0; return Skills.Status.BUSY;
            }
            noProgress = delivered.getOrDefault(batchItem, 0) > deliveredBefore ? 0 : noProgress + 1;
            return Skills.Status.BUSY;
        }
        if (idx >= items.size()) return Skills.Status.done(summary());
        var e = items.get(idx);
        String item = e.getKey();
        int rest = e.getValue() - delivered.getOrDefault(item, 0);
        if (rest <= 0 || noProgress >= 3) { if (rest > 0) missing.merge(item, rest, Integer::sum); idx++; noProgress = 0; return Skills.Status.BUSY; }
        // Een portie die in de inventaris past (ook de kist om het in te zetten).
        var have = available(c);
        String key = shulkers ? "*" : item; // shulkers: alles in de huidige shulker tot hij vol is
        boolean needChest = !outChest.containsKey(key);
        int free = Skills.free(c);
        int n = rest; Crafting.Result plan = null;
        while (n > 0) {
            var want = new LinkedHashMap<String, Integer>();
            if (needChest && !shulkers && !item.equals("minecraft:chest")) want.put("minecraft:chest", 1);
            want.put(item, n);
            plan = Crafting.plan(want, have, recipes);
            var hold = new HashMap<>(plan.raw()); hold.merge(item, n, Integer::sum);
            if (plan.missing().isEmpty() && Crafting.slots(hold, Gather::stackSize) <= free + slotsOf(c, hold) - 1) break;
            n = plan.missing().isEmpty() ? n / 2 : n - Math.max(1, n / 4);
        }
        if (n <= 0 || plan == null) {
            var p = Crafting.plan(Map.of(item, rest), have, recipes);
            String why = p.missing().isEmpty() ? "past niet in mijn inventaris" : "ik mis " + String.join(", ", p.missing().entrySet().stream().map(m -> m.getValue() + "x " + m.getKey().replace("minecraft:", "")).toList());
            missing.merge(item, rest, Integer::sum);
            problems.add(item.replace("minecraft:", "") + ": " + why);
            idx++; return Skills.Status.BUSY;
        }
        var tasks = new ArrayList<Skills.Task>();
        // Ophalen uit kisten wat nog niet in de inventaris zit.
        var inv = inventory(c);
        for (var r : plan.raw().entrySet()) {
            int need = r.getValue() - inv.getOrDefault(r.getKey(), 0);
            if (need <= 0) continue;
            var chests = memory.chests().stream().filter(ch -> ch.dim().equals(dim) && memory.mayTake(ch) && !target(ch) && ch.items().getOrDefault(r.getKey(), 0) > 0 && !ours.contains(new BlockPos(ch.x(), ch.y(), ch.z())))
                .sorted(Comparator.comparingDouble(ch -> c.player.blockPosition().distSqr(new BlockPos(ch.x(), ch.y(), ch.z())))).toList();
            for (var ch : chests) {
                if (need <= 0) break;
                int take = Math.min(need, ch.items().get(r.getKey()));
                tasks.add(new Skills.Chest(new BlockPos(ch.x(), ch.y(), ch.z()), true, Skills.item(r.getKey()), take, "Ophalen: " + take + "x " + r.getKey().replace("minecraft:", "")));
                need -= take;
            }
            if (need > 0) {
                var shulkerChests = memory.chests().stream().filter(ch -> ch.dim().equals(dim) && memory.mayTake(ch) && !target(ch) && ch.items().getOrDefault(r.getKey() + "@shulker", 0) > 0 && !ours.contains(new BlockPos(ch.x(), ch.y(), ch.z())))
                    .sorted(Comparator.comparingDouble(ch -> c.player.blockPosition().distSqr(new BlockPos(ch.x(), ch.y(), ch.z())))).toList();
                for (var ch : shulkerChests) {
                    if (need <= 0) break;
                    int take = Math.min(need, ch.items().get(r.getKey() + "@shulker"));
                    tasks.add(Skills.fromShulker(new BlockPos(ch.x(), ch.y(), ch.z()), r.getKey(), take));
                    need -= take;
                }
            }
        }
        for (var st : plan.steps()) tasks.add(new Workbench.Craft(st));
        // In een eigen kist (of de huidige shulkerbox) bij het beginpunt.
        BlockPos out = outChest.get(key);
        if (out == null && !shulkerLabel.isEmpty()) {
            // Shulkers met jouw label die al ergens neerstaan: daar direct in, de dichtstbijzijnde eerst.
            var me = c.player.blockPosition();
            // Alleen shulkers: een kist met hetzelfde label is een gewone kist en geen doel.
            var placed = memory.labelledAny(dim, shulkerLabel).stream().filter(ch -> c.level.isLoaded(new BlockPos(ch.x(), ch.y(), ch.z())) || ch.type().endsWith("shulker_box"))
                .map(ch -> new BlockPos(ch.x(), ch.y(), ch.z()))
                .filter(q -> !full.contains(q) && q.distSqr(me) < 160 * 160 && (!c.level.isLoaded(q) || World.id(c.level.getBlockState(q)).endsWith("shulker_box")))
                .min(Comparator.comparingDouble(q -> q.distSqr(me))).orElse(null);
            if (placed != null) { out = placed; outChest.put(key, out); ours.add(out); }
        }
        if (out == null) {
            if (shulkers && !hasEmptyShulker(c)) {
                var from = memory.chests().stream().filter(ch -> ch.dim().equals(dim) && memory.mayTake(ch) && !ours.contains(new BlockPos(ch.x(), ch.y(), ch.z()))
                        && ch.items().entrySet().stream().anyMatch(en -> (shulkerLabel.isEmpty() ? en.getKey().equals("shulker:leeg") : en.getKey().startsWith("shulker#") && Memory.labelIn(en.getKey().substring(8), shulkerLabel)) && en.getValue() > 0))
                    .min(Comparator.comparingDouble(ch -> c.player.blockPosition().distSqr(new BlockPos(ch.x(), ch.y(), ch.z())))).orElse(null);
                if (from == null) { String why = shulkerLabel.isEmpty() ? "geen lege shulkerbox meer (niet bij me en niet in een bekende kist)" : "geen shulker \"" + shulkerLabel + "\" met ruimte meer (niet bij me en niet in een bekende kist)"; problems.add(why);
                    if (delivered.values().stream().mapToInt(Integer::intValue).sum() <= 0) return Skills.Status.fail("Ik stop: " + why + ". " + (shulkerLabel.isEmpty() ? "Leg lege shulkers in een kist of je inventaris." : "Zet ze neer en geef ze dat label in hun menu, of leg ze in je inventaris of een kist die ik ken."));
                    say.accept("Ik stop: " + why + "."); return Skills.Status.done(summary()); }
                tasks.add(new Skills.Chest(new BlockPos(from.x(), from.y(), from.z()), true, this::usable, 1, shulkerLabel.isEmpty() ? "Lege shulkerbox ophalen" : "Shulker \"" + shulkerLabel + "\" ophalen"));
            }
            out = spot(c);
            if (out == null) { problems.add("geen plek meer voor een nieuwe " + (shulkers ? "shulkerbox" : "kist") + " bij " + base.toShortString()); return Skills.Status.done(summary()); }
            outChest.put(key, out); ours.add(out); final BlockPos fout = out;
            tasks.add(new Skills.Go(out.offset(0, 0, -2), "het beginpunt"));
            tasks.add(shulkers ? new Skills.Later("shulkerbox neerzetten", () -> hasEmptyShulker(Minecraft.getInstance()) ? new Skills.PlaceAt(fout, this::usable, shulkerLabel.isEmpty() ? "shulkerbox voor de materialen" : "shulker " + shulkerLabel)
                    : new Skills.Fail(shulkerLabel.isEmpty() ? "Ik stop: ik vond geen lege shulkerbox (de shulkers in je kisten zitten vol). Leg lege shulkers in een kist of je inventaris, of zeg het zonder shulkerboxen."
                        : "Ik stop: ik vond geen lege shulkerbox met het label \"" + shulkerLabel + "\" (geef ze dat label in hun menu)."))
                : new Skills.PlaceAt(out, Skills.item("chest"), "kist voor " + item.replace("minecraft:", "")));
        }
        tasks.add(new Deposit(item, out));
        batch = new Skills.Seq(tasks); batchItem = item; deliveredBefore = delivered.getOrDefault(item, 0);
        return Skills.Status.BUSY;
    }
    /** Wegzetten in de eigen kist en tellen hoeveel er echt in ging. Bleef er iets over, dan was de kist vol. */
    private final class Deposit implements Skills.Task {
        final String item; final BlockPos at; final Skills.Chest inner; int before = -1;
        Deposit(String item, BlockPos at) { this.item = item; this.at = at; inner = new Skills.Chest(at, false, Skills.item(item), Integer.MAX_VALUE, "In de kist: " + item.replace("minecraft:", "")); }
        public String titel() { return inner.titel(); }
        public void reset() { inner.reset(); }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (before < 0) before = Skills.count(c, Skills.item(item));
            var s = inner.tick(c, h);
            if (s.state() == Skills.State.BEZIG) return s;
            int after = Skills.count(c, Skills.item(item));
            delivered.merge(item, before - after, Integer::sum);
            if (after > 0) { outChest.remove(shulkers ? "*" : item); full.add(at); }
            return s.state() == Skills.State.MISLUKT ? s : Skills.Status.done("");
        }
    }
    /** Een shulker die ik mag vullen: met jouw label (in het shulkermenu gegeven, of de naam uit een aambeeld) en nog ruimte,
     * of zonder label een lege. */
    boolean usable(ItemStack s) {
        if (!Skills.shulker(s)) return false;
        if (shulkerLabel.isEmpty()) return empty(s);
        return Skills.shulkerRoom(s) > 0 && Memory.labelIn(Skills.shulkerLabel(s, memory), shulkerLabel);
    }
    static boolean empty(ItemStack s) {
        var cont = s.get(net.minecraft.core.component.DataComponents.CONTAINER);
        return cont == null || cont.nonEmptyItemCopyStream().findAny().isEmpty();
    }
    private boolean hasEmptyShulker(Minecraft c) {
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
        var sb = new StringBuilder("Materialen voor " + name + ": " + total + " items van " + types + " soorten in " + ours.size() + (shulkers ? " shulkerboxen bij " : " nieuwe kisten bij ") + base.toShortString() + ".");
        if (!already.isEmpty()) sb.append(" Zat al in shulkers in je inventaris: ").append(String.join(", ", already.entrySet().stream().limit(8).map(m -> m.getValue() + "x " + m.getKey().replace("minecraft:", "")).toList())).append('.');
        if (!missing.isEmpty()) sb.append(" Niet gelukt: ").append(String.join(", ", missing.entrySet().stream().limit(12).map(m -> m.getValue() + "x " + m.getKey().replace("minecraft:", "")).toList())).append('.');
        if (!missing.isEmpty()) {
            long known = memory.chests().stream().filter(ch -> ch.dim().equals(dim) && !ch.items().isEmpty()).count();
            sb.append(" Ik ken de inhoud van ").append(known).append(known == 1 ? " kist" : " kisten").append(" in deze wereld; open een kist één keer zodat ik zie wat erin ligt.");
        }
        if (!problems.isEmpty()) sb.append(" (").append(String.join("; ", problems.stream().limit(5).toList())).append(')');
        return sb.toString();
    }
}
