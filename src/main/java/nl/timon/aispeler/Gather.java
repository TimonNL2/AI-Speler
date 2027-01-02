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
    private Memory memory; private final String dim; private final Consumer<String> say; private final String name;
    private final Map<String, Integer> delivered = new LinkedHashMap<>(), missing = new LinkedHashMap<>(), already = new LinkedHashMap<>();
    private final Map<String, BlockPos> outChest = new HashMap<>();
    private final Set<BlockPos> ours = new HashSet<>(), full = new HashSet<>();
    private final List<String> problems = new ArrayList<>();
    private final Deque<BlockPos> toPeek = new ArrayDeque<>();
    private Map<String, List<Crafting.Recipe>> recipes;
    private int chestRetries;
    private final java.util.Set<BlockPos> fetchFrom = new java.util.HashSet<>();
    private BlockPos base; private int idx, noProgress, fetchFails; private Skills.Task batch; private String batchItem; private boolean fetching, told;
    private int deliveredBefore, invBefore, makeFails;
    private final Map<String, Integer> obtainTries = new HashMap<>();
    private Stations.Machine machine; private boolean machineLooked;
    /** Doelshulkers die uit een kist kwamen: neergezette plek → die kist. Vol of klaar: terugleggen. */
    private final Map<BlockPos, BlockPos> returnTo = new LinkedHashMap<>();
    private final Deque<BlockPos> toReturn = new ArrayDeque<>();
    private BlockPos pendingOrigin; private boolean returning; private final List<String> returned = new ArrayList<>();

    private final boolean shulkers; private final String label;
    /** Label van de kist waar de gevulde shulkers van deze opdracht aan het eind in gaan (leeg = laten staan / terugleggen). */
    private final String storeIn;
    private int storeFails, storeRounds;
    private boolean storing; private final Map<BlockPos, Integer> planned = new HashMap<>(); private final List<String> stored = new ArrayList<>();
    private int shulkerCrafts; private boolean shulkerThuis;
    /** Shulkers die je al bij je had toen de opdracht begon (bv. met wither roses): die zijn niet van deze opdracht. */
    private final Set<String> mineAtStart = new HashSet<>();
    Gather(String name, Map<String, Integer> want, Memory memory, String dim, Consumer<String> say) { this(name, want, memory, dim, say, false, ""); }
    Gather(String name, Map<String, Integer> want, Memory memory, String dim, Consumer<String> say, boolean shulkers, String label) { this(name, want, memory, dim, say, shulkers, label, ""); }
    static boolean netherish(String id) {
        String i = id.replace("minecraft:", "");
        return i.contains("quartz") || i.equals("comparator") || i.equals("observer") || i.startsWith("nether_brick") || i.startsWith("red_nether") || i.startsWith("warped_") || i.startsWith("crimson_")
            || i.startsWith("soul_") || i.contains("blackstone") || i.contains("basalt") || i.equals("netherrack") || i.equals("glowstone") || i.equals("magma_block") || i.contains("wither_skeleton");
    }
    static boolean notMaterial(String id) { return id.endsWith("_spawn_egg") || id.endsWith(":fire") || id.endsWith(":soul_fire") || id.endsWith(":air") || id.endsWith(":water") || id.endsWith(":lava") || id.endsWith(":bubble_column"); }
    Gather(String name, Map<String, Integer> want, Memory memory, String dim, Consumer<String> say, boolean shulkers, String label, String storeIn) {
        this.storeIn = storeIn == null ? "" : storeIn;
        this.label = label == null ? "" : label;
        // Geen echte materialen: de mobs die in de schematic zijn opgeslagen (spawn eggs) en vuur.
        var real = new LinkedHashMap<String, Integer>(want); real.keySet().removeIf(Gather::notMaterial); want = real;
        this.shulkers = shulkers; this.name = name; this.items = new ArrayList<>(want.entrySet()); laterFirst(this.items); this.memory = memory; this.dim = dim; this.say = say;
        this.orig.putAll(want);
        skip.addAll(skipsFor(skipKey()));
        if (!skip.isEmpty()) Log.d("GATHER", "overslaan (eerder door jou): " + skip);
        current = this;
    }
    /** Wat jij liet overslaan blijft overgeslagen, ook als de lijst opnieuw begint of het spel herstart (27-12: "sla stone over" was na
     * een herstart van de lijst weer weg). Per lijst: naam + doelkist. Regels "sleutel<TAB>item" in aispeler/overslaan.txt. */
    private String skipKey() { return (name + "|" + storeIn).toLowerCase(java.util.Locale.ROOT).replace('\t', ' '); }
    private static java.nio.file.Path skipFile() { try { return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("aispeler").resolve("overslaan.txt"); } catch (Throwable t) { return null; } }
    private static Set<String> skipsFor(String key) {
        var out = new HashSet<String>(); var f = skipFile();
        try { if (f != null && java.nio.file.Files.exists(f)) for (var l : java.nio.file.Files.readAllLines(f)) { int i = l.indexOf('\t'); if (i > 0 && l.substring(0, i).equals(key)) out.add(l.substring(i + 1)); } } catch (Exception e) { Log.d("GATHER", "overslaan.txt lezen lukte niet: " + e); }
        return out;
    }
    /** "Zet X weer aan" zonder lopende lijst: X uit alle bewaarde overslaan-regels halen (een * past op alles). Geeft het aantal regels. */
    static int unskipSaved(String item) {
        var f = skipFile(); if (f == null || item == null) return 0;
        try {
            if (!java.nio.file.Files.exists(f)) return 0;
            String re = item.replace("minecraft:", "").replace("*", ".*");
            var lines = new ArrayList<>(java.nio.file.Files.readAllLines(f)); int before = lines.size();
            lines.removeIf(l -> { int i = l.indexOf('\t'); return i > 0 && l.substring(i + 1).replace("minecraft:", "").matches(re); });
            java.nio.file.Files.write(f, lines); Log.d("GATHER", "overslaan uit voor " + item + ": " + (before - lines.size()) + " regels"); return before - lines.size();
        } catch (Exception e) { Log.d("GATHER", "overslaan.txt aanpassen lukte niet: " + e); return 0; }
    }
    boolean isFinished() { return finished; }
    private static void saveSkip(String key, String item, boolean on) {
        var f = skipFile(); if (f == null) return;
        try {
            var lines = java.nio.file.Files.exists(f) ? new ArrayList<>(java.nio.file.Files.readAllLines(f)) : new ArrayList<String>();
            String line = key + "\t" + item; lines.remove(line); if (on) lines.add(line);
            java.nio.file.Files.createDirectories(f.getParent()); java.nio.file.Files.write(f, lines);
        } catch (Exception e) { Log.d("GATHER", "overslaan.txt schrijven lukte niet: " + e); }
    }
    /** De materialenlijst die nu loopt (of het laatst liep), voor de webinterface. */
    static volatile Gather current;
    private final Map<String, Integer> orig = new LinkedHashMap<>();
    private final Set<String> skip = new HashSet<>();
    private final Deque<String> revisit = new ArrayDeque<>();
    private final Set<String> retried = new HashSet<>();
    private final Set<BlockPos> badSpots = new HashSet<>();
    private String stuck;
    /** Items die in de smelter zitten: eerst de rest van de lijst, dan ophalen en afmaken. */
    private Stations.MachineSmelt filling;
    /** Wat er na het smelten nog moet (ophalen, volgende stappen, wegleggen), wanneer het klaar is, en het werk voor tussendoor. */
    private List<Skills.Task> smeltNa, smeltRest = List.of(); private long smeltKlaar; private int smeltIdx, bij = -1; private final Set<String> bijFout = new HashSet<>();
    private int obtainBefore = -1, obtainTrips; private final Map<String, Integer> obtainCounts = new HashMap<>();
    /** Items die kort geleden mislukten (ook bij een vorige opdracht in deze sessie): die komen achteraan, zodat hij niet
     * bij elke nieuwe start eerst 4 minuten aan hetzelfde vastloopt. */
    static final Map<String, Long> FAILED = new java.util.concurrent.ConcurrentHashMap<>();
    static void laterFirst(List<Map.Entry<String, Integer>> list) {
        long now = System.currentTimeMillis();
        list.sort(Comparator.comparingInt(e -> now - FAILED.getOrDefault(e.getKey(), 0L) < 30 * 60_000 ? 1 : 0)); // stabiel: verder dezelfde volgorde
        // Wat (meestal) uit de nether komt pas na de overworld-items: dan één netherreis voor alles samen.
        list.sort(Comparator.comparingInt(e -> netherish(e.getKey()) ? 1 : 0));
        // Wat enorm veel hakken kost (blue ice = 81 ice per stuk) helemaal achteraan, zodat de rest niet wacht (27-12: 3 uur blue ice, alles stond stil).
        list.sort(Comparator.comparingInt(e -> huge(e.getKey(), e.getValue()) ? 1 : 0));
    }
    static boolean huge(String id, int n) { return id.equals("minecraft:blue_ice") && n > 32 || id.equals("minecraft:packed_ice") && n > 288 || id.equals("minecraft:cobbled_deepslate") && n > 2048 || id.equals("minecraft:cobblestone") && n > 4096; }
    /** Wegleggen wat niet voor deze opdracht is (gezet door Brain); voor een volle inventaris. */
    /** Ook lijstspullen thuis wegleggen die dit item niet nodig heeft (gezet door Brain); krijgt wat bij me moet blijven. */
    java.util.function.Function<java.util.function.Predicate<String>, Skills.Task> clearMore;
    /** Helpt gewoon wegleggen niet, dan ook grondstoffen voor latere items: die haalt hij straks weer op (30-12: alles leek nodig, 3 keer "Niets om
     * weg te leggen", en daarna water buckets halen met 1 vak vrij). */
    private Skills.Task roomFor(String item, Crafting.Result p) {
        var keep = new HashSet<>(keepFor(item, p));
        return new Skills.Later("Meer ruimte maken", () -> {
            var c = Minecraft.getInstance(); if (clearMore == null || Skills.free(c) >= 12) return new Skills.Wait(0);
            if (volMetZelf(Skills.count(c, Skills.item(item)), Skills.free(c))) keep.remove(item); // ligt het in een kist, dan pakt hij het daar later uit
            Log.d("GATHER", "wegleggen gaf te weinig ruimte (vrij " + Skills.free(c) + "): ook grondstoffen voor latere items");
            return new Skills.Optional(clearMore.apply(keep::contains), "Meer ruimte maken");
        });
    }
    /** De laatste plek "x, y, z" in een melding, of null. */
    static int[] plekIn(String info) {
        var m = java.util.regex.Pattern.compile("(-?\\d+), (-?\\d+), (-?\\d+)").matcher(info); int[] r = null;
        while (m.find()) r = new int[] { Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)) };
        return r;
    }
    static boolean bijPlek(int[] p, int x, int y, int z) { return Math.abs(p[0] - x) <= 4 && Math.abs(p[1] - y) <= 4 && Math.abs(p[2] - z) <= 4; }
    /** Weinig plek doordat er al veel van het item zelf in de tas zit. */
    static boolean volMetZelf(int bij, int vrij) { return bij >= 512 && vrij < 8; }
    /** Wat bij me blijft voor dit item: het item zelf, de grondstoffen, de tussenstappen en lege buckets. */
    static Set<String> keepFor(String item, Crafting.Result p) {
        var keep = new HashSet<String>(List.of(item, "minecraft:bucket"));
        if (p != null) { keep.addAll(p.raw().keySet()); keep.addAll(p.missing().keySet()); for (var st : p.steps()) { keep.add(st.recipe().result()); keep.addAll(st.chosen()); } }
        return keep;
    }
    java.util.function.Supplier<Skills.Task> clearInv; private int fulls; private long fullT;
    /** Drie keer wegleggen per item, en na 5 minuten weer opnieuw (2-1: een item van uren was na drie keer op, en werd overgeslagen met "past niet"). */
    private long clearsT; private boolean clearsOud(String item) { return !item.equals(clearsFor) || System.currentTimeMillis() - clearsT > 5 * 60_000; }
    /** Dubbel gereedschap wegleggen (gezet door Brain), één keer vóór de eerste reis. Null = niets weg te leggen. */
    private int pickaxes;
    java.util.function.Supplier<Skills.Task> foodAlong; java.util.function.Supplier<Skills.Task> stashTools; private boolean stashed; private long stashT;
    /** Wat op een reis thuis kan blijven: van elke soort gereedschap alles behalve het beste stuk, en bij pickaxes ook het beste
     * met Silk Touch. Op identiteit, zodat van twee gelijke stukken er altijd één bij me blijft. */
    static Set<ItemStack> spares(Minecraft c) {
        var out = Collections.<ItemStack>newSetFromMap(new IdentityHashMap<>());
        if (c.player == null) return out;
        var tools = new ArrayList<ItemStack>(); var spec = new ArrayList<int[]>(); var kinds = new ArrayList<String>();
        for (var s : c.player.getInventory().getNonEquipmentItems()) {
            String k = toolKind(Workbench.id(s)); if (s.isEmpty() || k == null || Skills.mine(s)) continue; // timons netherite telt niet mee
            if (k.equals("_shovel") && !s.isEnchanted() && System.currentTimeMillis() - schepT < 1_800_000) continue; // net gemaakt voor deze haalrit
            // Bows van skeletons: hooguit één op zak (2-1: 13 bows, daardoor paste er geen steen meer bij), behalve als ze in deze lijst nodig zijn.
            if (k.equals(":bow") && current != null && (current.wants("minecraft:bow") || current.ingredient("minecraft:bow"))) continue;
            // Goede shovels voor het graafwerk van deze lijst houd ik allemaal (2-1: 6 verse shovels weggelegd, de versleten bleef).
            if (k.equals("_shovel") && current != null && current.bezig() && !Skills.worn(s.getMaxDamage(), s.getDamageValue())) continue;
            int v = tier(Workbench.id(s)) * 10 + (k.startsWith(":") && s.getMaxDamage() > 0 ? 9 * (s.getMaxDamage() - s.getDamageValue()) / s.getMaxDamage() : 0); for (int lv : Stations.enchantsOf(s).values()) v += lv * 2;
            v = v * 10 + (s.getMaxDamage() > 0 ? 9 * (s.getMaxDamage() - s.getDamageValue()) / s.getMaxDamage() : 0); // bij gelijke tools de minst versleten houden
            tools.add(s); kinds.add(k); spec.add(new int[] { v, Stations.level(s, "minecraft:silk_touch") > 0 ? 1 : 0 });
        }
        for (int i : spareIndex(kinds, spec)) out.add(tools.get(i));
        return out;
    }
    private static long schepT; private long shovelT; // laatste keer shovels gemaakt
    static String toolKind(String id) { for (var k : List.of("_pickaxe", "_axe", "_shovel", "_hoe", "_sword", ":bow", ":crossbow")) if (id.endsWith(k)) return k; return null; }
    private static int tier(String id) { return id.contains("netherite") ? 6 : id.contains("diamond") ? 5 : id.contains("iron") ? 3 : id.contains("copper") || id.contains("stone") ? 2 : 1; }
    static List<Integer> spareIndex(List<String> kinds, List<int[]> spec) {
        var keep = new HashSet<Integer>();
        for (var k : new HashSet<>(kinds)) for (int silk = 0; silk <= (k.equals("_pickaxe") ? 1 : 0); silk++) {
            int best = -1;
            for (int i = 0; i < kinds.size(); i++) if (kinds.get(i).equals(k) && (!k.equals("_pickaxe") || spec.get(i)[1] == silk) && (best < 0 || spec.get(i)[0] > spec.get(best)[0])) best = i;
            if (best >= 0) keep.add(best);
        }
        var out = new ArrayList<Integer>(); for (int i = 0; i < kinds.size(); i++) if (!keep.contains(i)) out.add(i);
        return out;
    }
    // ------------------------------------------------------------------ natellen
    private int recounts; private String recounted = "";
    /** Opent een kist of neergezette shulker en telt wat er echt in zit, ook in de shulkers daarin. */
    private static final class Count implements Skills.Task {
        final BlockPos at; final Map<String, Integer> into; final Set<BlockPos> failed; private Skills.Open open; private int ticks; private boolean marked;
        Count(BlockPos at, Map<String, Integer> into, Set<BlockPos> failed) { this.at = at; this.into = into; this.failed = failed; }
        public String titel() { return "Natellen wat er in de kist ligt"; }
        public void reset() { open = null; ticks = 0; }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (c.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> s && !(s.getMenu() instanceof net.minecraft.world.inventory.InventoryMenu)) {
                if (!marked) { AiSpeler.usedBlock(at); marked = true; }
                if (++ticks < 16 || s.getMenu().getStateId() == 0 && ticks < 100) return Skills.Status.BUSY;
                for (var slot : s.getMenu().slots) if (!(slot.container instanceof net.minecraft.world.entity.player.Inventory)) add(slot.getItem(), into);
                Hands.closeScreen(c); return Skills.Status.done("");
            }
            if (c.gui.screen() != null) { Hands.closeScreen(c); return Skills.Status.BUSY; }
            if (ticks > 0) { failed.add(at); return Skills.Status.done(""); } // ging dicht voordat ik kon tellen
            if (open == null) open = new Skills.Open(at);
            if (open.tick(c, h).state() == Skills.State.MISLUKT) { failed.add(at); return Skills.Status.done(""); }
            return Skills.Status.BUSY;
        }
    }
    private static void add(ItemStack s, Map<String, Integer> into) {
        if (s.isEmpty()) return;
        into.merge(Workbench.id(s), s.getCount(), Integer::sum);
        var cont = s.get(net.minecraft.core.component.DataComponents.CONTAINER);
        if (cont != null) cont.nonEmptyItemCopyStream().forEach(x -> into.merge(Workbench.id(x), x.getCount(), Integer::sum));
    }
    /** Hoeveel er minder ligt dan ik dacht: gemeld (hooguit wat gevraagd was) min wat ik echt telde. */
    static Map<String, Integer> gaps(Map<String, Integer> asked, Map<String, Integer> claimed, Map<String, Integer> real) {
        var out = new LinkedHashMap<String, Integer>();
        asked.forEach((k, n) -> { int gap = Math.min(n, claimed.getOrDefault(k, 0)) - real.getOrDefault(k, 0); if (gap > 0) out.put(k, gap); });
        return out;
    }
    /** Aan het eind de doelkisten openen en alles natellen. Ligt er minder dan ik dacht, dan haal ik dat alsnog (één keer). */
    /** Niet natellen (mijnen: elke ronde 25 s voor vier kisten, terwijl het wegleggen al "echt" telde). */
    boolean noRecount;
    /** Alleen uit deze kisten pakken (opruimen), en niets zelf halen of maken als het er niet ligt. */
    Set<BlockPos> onlyFrom; boolean stockOnly;
    private Skills.Task recount(Minecraft c) {
        if (noRecount) return null;
        if (recounts >= 2 || total() + already.size() <= 0) return null;
        recounts++;
        var spots = new LinkedHashSet<BlockPos>();
        if (!storeIn.isEmpty()) for (var ch : memory.labelled(dim, storeIn)) spots.add(new BlockPos(ch.x(), ch.y(), ch.z()));
        for (var q : ours) spots.add(q);
        // Een kist die nog niet geladen of te ver is, telt niet; van een dubbele kist is één helft genoeg.
        var list = new ArrayList<BlockPos>(); int hidden = 0;
        for (var q : spots) {
            // Niet te zien: dan weet ik niet wat erin zit, en is een verschil geen bewijs dat er iets mist.
            if (base != null && q.distSqr(base) > 96 * 96 || !World.has(c.level, q)) { hidden++; continue; }
            if (!(c.level.getBlockEntity(q) instanceof Container)) continue;
            var st = c.level.getBlockState(q); var tp = net.minecraft.world.level.block.ChestBlock.TYPE;
            if (st.hasProperty(tp) && st.getValue(tp) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE && list.contains(q.relative(net.minecraft.world.level.block.ChestBlock.getConnectedDirection(st)))) continue;
            list.add(q);
        }
        if (list.isEmpty()) return null;
        var real = new HashMap<String, Integer>(); var failed = new HashSet<BlockPos>(); var tasks = new ArrayList<Skills.Task>();
        for (var q : list) tasks.add(new Count(q, real, failed));
        final int unseen = hidden;
        tasks.add(new Skills.Later("Natellen", () -> { counted(Minecraft.getInstance(), real, failed.size() + unseen, list.size() + unseen); return new Skills.Wait(0); }));
        return new Skills.Seq(tasks);
    }
    private void counted(Minecraft c, Map<String, Integer> real, int failed, int boxes) {
        // Ook wat ik bij me heb: pakketten van een eerdere poging, en wat niet meer paste.
        for (var s : c.player.getInventory().getNonEquipmentItems()) add(s, real);
        var claimed = new HashMap<String, Integer>(delivered); already.forEach((k, v) -> claimed.merge(k, v, Integer::sum));
        var gap = gaps(orig, claimed, real);
        int ok = 0; for (var e : orig.entrySet()) if (real.getOrDefault(e.getKey(), 0) >= e.getValue()) ok++;
        recounted = " Nageteld: " + ok + " van " + orig.size() + " soorten compleet" + (failed > 0 ? " (" + failed + " van " + boxes + " kisten kon ik niet openen)" : "") + ".";
        Log.d("GATHER", "nageteld in " + (boxes - failed) + " kisten: " + ok + " van " + orig.size() + " soorten compleet; minder dan gedacht: " + Log.items(gap));
        if (failed > 0 || gap.isEmpty() || recounts >= 2) return; // niet alles gezien: dan is een verschil geen bewijs
        say.accept("Bij het natellen mis ik nog " + Log.items(gap) + ". Dat haal ik nu.");
        gap.forEach((k, n) -> { if (indexOf(k) < 0) { items.add(Map.entry(k, n)); already.merge(k, -n, Integer::sum); } else delivered.merge(k, -n, Integer::sum); missing.remove(k); obtainTries.remove(k); if (!revisit.contains(k)) revisit.add(k); });
        returning = storing = false; storeFails = storeRounds = 0;
    }
    private int clears; private String clearsFor = ""; private boolean homeAtEnd;
    /** Vers: niets van de lijst (of de grondstoffen ervan) uit je voorraad, alles zelf uit de wereld. Gereedschap en lege buckets wel. */
    boolean fresh;
    /** Bij "vers" geldt het alleen voor de lijst zelf, niet voor shulkers en kisten om het in te doen (gezien 25-12: "geen lege
     * shulkerbox meer, ik kan er geen maken" met 352 shulker shells in de kist, en "geen kist: mist 2x oak_log"). */
    private boolean infra;
    private boolean freshSkip(String id) { return fresh && !infra && (wants(id) || Resources.blockFor(id) != null); }
    private int silkFetches;
    private boolean lastPass; private int passes;
    /** Kist waar ik een Silk Touch tool uit leende: aan het eind van de opdracht leg ik hem daar terug. */
    private BlockPos silkFrom;
    private boolean silkReturned;
    /** Dichtstbijzijnde bekende kist bij de basis (binnen RANGE) met een Silk Touch tool (kistscan: "tool:silk_touch").
     *  Kisten verder weg (farms, jouw eigen gear elders) laat ik met rust. */
    private BlockPos silkChest(Minecraft c) {
        BlockPos best = null; double bd = Double.MAX_VALUE;
        for (var ch : memory.chests()) {
            if (!ch.dim().equals(dim) || ch.items().getOrDefault("tool:silk_touch", 0) <= 0) continue;
            var p = new BlockPos(ch.x(), ch.y(), ch.z()); double d = p.distSqr(base);
            if (d > (double) RANGE * RANGE) continue;
            if (d < bd) { bd = d; best = p; }
        }
        return best;
    }
    /** Staat dit op een lijst die nog loopt? */
    /** Staat zelf op de lijst (niet: grondstof). Voor puin weggooien: cobblestone voor stone bricks mag dan toch weg. */
    // Overgeslagen items tellen niet: die mogen weg (27-12: 448 gravel en 394 cobblestone voor overgeslagen items bleven in de tas, geen plek voor lava buckets).
    private int astray, strays;
    /** Tikken achter elkaar in de verkeerde wereld zonder dat een netherreis bezig is. */
    static int astray(int n, boolean wrongDim, boolean tripBusy) { return wrongDim && !tripBusy ? n + 1 : 0; }
    static boolean listed(String id) { var g = current; return g != null && !g.finished && g.wants(id) && !g.skip.contains(id); }
    static boolean wanted(String id) { var g = current; return g != null && !g.finished && (g.wants(id) && !g.skip.contains(id) || g.ingredient(id)); }
    /** Grondstoffen en tussenproducten die de rest van de lijst nog nodig heeft: niet wegleggen of weggooien (gezien 26-12: 24
     * cobwebs weggelegd bij het opruimen, daarna voor alle 55 opnieuw de grot in). Tien seconden onthouden. */
    private Set<String> ingredients = Set.of(); private long ingredientsT;
    /** Al helemaal afgeleverd (27-12: cactus en white carpet bleven als lijstspullen in de tas en de porties chests krompen). */
    boolean doneItem(String id) { for (var en : items) if (en.getKey().equals(id)) return en.getValue() - delivered.getOrDefault(id, 0) <= 0 && !revisit.contains(id); return false; }
    /** Hiervan maakt hij nu net een lege shulker box: niet wegleggen (31-12: shells gepakt, tas vol, weggelegd, en daarna "0 shells" en gestopt). */
    static boolean voorShulker(boolean bezig, String id) { return bezig && (id.equals("minecraft:shulker_shell") || id.equals("minecraft:crafting_table") || id.equals("minecraft:chest")); }
    static boolean voorShulker(String id) { var g = current; return g != null && !g.finished && voorShulker(g.craftingShulker, id); }
    boolean ingredient(String id) {
        if (voorShulker(craftingShulker, id)) return true;
        if (recipes == null) return false;
        if (System.currentTimeMillis() - ingredientsT > 10_000) {
            ingredientsT = System.currentTimeMillis();
            try {
                var remain = new LinkedHashMap<String, Integer>();
                for (var en : items) { if (skip.contains(en.getKey())) continue; int r = en.getValue() - delivered.getOrDefault(en.getKey(), 0); if (r > 0) remain.merge(en.getKey(), r, Integer::sum); }
                var set = new HashSet<String>();
                if (!remain.isEmpty()) {
                    var pl = Crafting.plan(remain, new HashMap<>(), recipes);
                    set.addAll(pl.raw().keySet()); set.addAll(pl.missing().keySet());
                    for (var st : pl.steps()) { set.add(st.recipe().result()); set.addAll(st.chosen()); }
                }
                set.removeIf(k -> k.endsWith("_planks") || k.equals("minecraft:stick")); // goedkoop, mag weg
                ingredients = set;
            } catch (RuntimeException e) { ingredients = Set.of(); }
        }
        return ingredients.contains(id);
    }
    /** Een reis die echt wat opleverde telt niet mee voor de grens van 12 (1-1: polished deepslate na 12 goede ritten overgeslagen, met nog 42.375 te gaan). */
    static boolean goedeReis(int erbij) { return erbij >= 96; }
    boolean skipped(String id) { return skip.contains(id); }
    boolean wants(String id) { for (var e : items) if (e.getKey().equals(id)) return true; return false; }
    /** Alle shulkers/kisten die ik voor deze opdracht neerzette (ook als ze daarna weggelegd zijn). */
    private final Set<BlockPos> placed = new HashSet<>();
    /** Een onderdeel loopt vast: alleen dat onderdeel (dit item) laten mislukken, de rest van de lijst gaat door. */
    @Override public boolean unstick(String why) {
        if (batch == null) return false;
        if (batch.unstick(why)) return true; // bv. graven: een andere plek kiezen
        Log.d("GATHER", "vastgelopen bij " + (batchItem == null ? batch.titel() : batchItem) + ": " + why);
        stuck = why; return true;
    }
    @Override public int gained(Minecraft c) { return batch == null ? -1 : batch.gained(c); }
    @Override public boolean defer(String why) {
        if (batch == null) return false;
        // Tijdens zelf halen is er nog geen batchItem: dan dit item laten zitten, niet de hele lijst laten mislukken (1-1).
        if (batchItem == null && (obtainBefore < 0 || idx >= items.size())) return false;
        Log.d("GATHER", (batchItem == null ? items.get(idx).getKey() : batchItem) + " laat ik zitten: " + why); stuck = why; return true;
    }
    private volatile boolean finished;

    // --- aanpassen vanuit de webinterface (op de client-thread) ---
    /** Hoeveel er in totaal nodig is aanpassen. */
    void setWant(String item, int total) {
        total = Math.max(0, Math.min(1_000_000, total));
        orig.put(item, total);
        int rest = Math.max(0, total - already.getOrDefault(item, 0));
        int i = indexOf(item);
        if (i < 0) { if (rest > 0) { items.add(Map.entry(item, rest)); } }
        else items.set(i, Map.entry(item, rest));
        missing.remove(item);
        if (i >= 0 && i < idx && rest > delivered.getOrDefault(item, 0) && !revisit.contains(item)) revisit.add(item);
        Log.d("GATHER", "jij paste aan: " + item + " nu " + total + " nodig");
    }
    /** "quartz blocks", "cobbled deepslate", "minecraft:tuff" → item-id, of null als het spel het niet kent. */
    /** "Zet gray concrete weer aan", "sla stone niet meer over": het item dat ik niet meer moet overslaan, of null. Zonder taalmodel, want dat weigerde het zonder lopende lijst (28-12). */
    static String unskipText(String low) {
        var m = java.util.regex.Pattern.compile("(?:zet )?(.+?) weer aan|sla (.+?) niet (?:meer|langer) over|(.+?) niet (?:meer|langer) overslaan").matcher(low.strip().replaceAll("[.!]+$", ""));
        return m.matches() ? (m.group(1) != null ? m.group(1) : m.group(2) != null ? m.group(2) : m.group(3)).strip() : null;
    }
    static String itemId(String name) {
        String w = name.toLowerCase(Locale.ROOT).strip().replaceAll("^(?:de|het|een)\\s+", "").replace("minecraft:", "").replaceAll("[\\s-]+", "_");
        for (var c : new String[] { w, w.replaceAll("es$", ""), w.replaceAll("s$", ""), w.replaceAll("s_", "_") }) {
            try { var id = net.minecraft.resources.Identifier.parse("minecraft:" + c); if (BuiltInRegistries.ITEM.containsKey(id)) return id.toString(); } catch (RuntimeException e) { }
        }
        return null;
    }
    /** De items op de lijst die bij een naam of patroon met * horen. */
    Map<String, String> passend(String patroon, String naar) { return Plan.passend(patroon, naar, items.stream().map(Map.Entry::getKey).toList()); }
    /** Vervangt alles wat op het patroon past. Geeft terug hoeveel soorten dat waren. */
    int vervang(String patroon, String naar) {
        int n = 0;
        for (var e : passend(patroon, naar).entrySet()) { String to = itemId(e.getValue()); if (to != null && substitute(e.getKey(), to)) n++; }
        return n;
    }
    /** In plaats van from neemt hij to, voor wat er van from nog niet weggelegd is ("gebruik cobbled deepslate in plaats van
     * quartz blocks", timon 24-12). Kan ook tijdens een lopende lijst. Onwaar als from niet op de lijst staat. */
    boolean substitute(String from, String to) {
        int i = indexOf(from);
        if (i < 0 || from.equals(to)) return false;
        int total = orig.getOrDefault(from, already.getOrDefault(from, 0) + items.get(i).getValue());
        int done = already.getOrDefault(from, 0) + delivered.getOrDefault(from, 0);
        int rest = Math.max(0, total - done);
        if (rest == 0) return false;
        setWant(from, total - rest);
        if (total - rest == 0) skip.add(from);
        setWant(to, orig.getOrDefault(to, 0) + rest);
        skip.remove(to); FAILED.remove(to);
        if (!revisit.contains(to) && indexOf(to) < idx) revisit.add(to);
        Log.d("GATHER", "jij verving " + from + " door " + to + " (" + rest + ")");
        return true;
    }
    private final long begonnen = System.currentTimeMillis();
    /** Hoe ver de lijst is, in één of twee zinnen, met wat er nog open staat. */
    String voortgang() {
        int alles = 0, klaar = 0, zelf = 0, soorten = 0, af = 0; var open = new ArrayList<Map.Entry<String, Integer>>(); var mis = new ArrayList<String>(); var over = new ArrayList<String>();
        for (var e : orig.entrySet()) {
            String id = e.getKey().replace("minecraft:", "");
            if (skip.contains(e.getKey())) { over.add(id); continue; }
            int need = e.getValue(), have = Math.min(need, already.getOrDefault(e.getKey(), 0) + delivered.getOrDefault(e.getKey(), 0));
            soorten++; alles += need; klaar += have; zelf += Math.max(0, delivered.getOrDefault(e.getKey(), 0));
            if (have >= need) af++; else if (missing.containsKey(e.getKey())) mis.add(missing.get(e.getKey()) + "x " + id); else open.add(Map.entry(id, need - have));
        }
        open.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
        long min = (System.currentTimeMillis() - begonnen) / 60_000;
        String s = name + ": " + af + " van de " + soorten + " soorten klaar, " + klaar + " van de " + alles + " items (" + (alles == 0 ? 100 : (int) (100L * klaar / alles)) + "%).";
        if (!open.isEmpty()) s += " Nog te doen: " + String.join(", ", open.stream().limit(8).map(e -> e.getValue() + "x " + e.getKey()).toList()) + (open.size() > 8 ? " en nog " + (open.size() - 8) + " soorten" : "") + ".";
        if (!mis.isEmpty()) s += " Lukte nog niet: " + String.join(", ", mis) + ".";
        if (!over.isEmpty()) s += " Overgeslagen: " + String.join(", ", over) + ".";
        // Alleen een schatting als er genoeg gebeurd is om op te rekenen.
        if (!finished && min >= 5 && zelf > alles / 10 && klaar < alles) s += " In dit tempo nog ongeveer " + Math.max(1, Math.round((double) min * (alles - klaar) / zelf)) + " minuten.";
        return s;
    }
    boolean bezig() { return !finished; }
    /** Overslaan aan/uit: hij haalt dit item niet (meer). */
    void setSkip(String item, boolean on) {
        if (on) skip.add(item); else { skip.remove(item); missing.remove(item); int i = indexOf(item); if (i >= 0 && i < idx && !revisit.contains(item)) revisit.add(item); }
        saveSkip(skipKey(), item, on);
        // Is dit het item waar ik nu mee bezig ben: daar meteen mee stoppen (27-12: na "sla stone over" ging het lopende stone gewoon door).
        // Ook als de stap een grondstof voor dit item haalt (27-12: na "sla gray_concrete over" ging hij gewoon door met ink sacs).
        if (on && batch != null && (item.equals(batchItem) || idx < items.size() && items.get(idx).getKey().equals(item))) stuck = "overgeslagen door jou";
        Log.d("GATHER", "jij zette " + item + (on ? " op overslaan" : " weer aan"));
    }
    private int indexOf(String item) { for (int i = 0; i < items.size(); i++) if (items.get(i).getKey().equals(item)) return i; return -1; }
    /** De hele lijst: per item nodig, al gedaan, wat er in de wereld ligt (kisten, shulkers, inventaris) en de status. */
    Map<String, Object> table(Minecraft c) {
        var world = new HashMap<String, int[]>(); // [in kisten, in shulkers]
        for (var ch : memory.chests()) {
            if (!ch.dim().equals(dim)) continue;
            boolean sh = ch.type().endsWith("shulker_box");
            ch.items().forEach((k, v) -> {
                if (k.contains("#") || k.contains(":leeg") || k.endsWith("@leeg")) return;
                if (k.endsWith("@shulker")) world.computeIfAbsent(k.substring(0, k.length() - 8), x -> new int[2])[1] += v;
                else world.computeIfAbsent(k, x -> new int[2])[sh ? 1 : 0] += v;
            });
        }
        var inv = new HashMap<String, Integer>();
        if (c.player != null) for (var st : c.player.getInventory().getNonEquipmentItems()) {
            if (st.isEmpty()) continue;
            inv.merge(Workbench.id(st), st.getCount(), Integer::sum);
            var cont = Skills.shulker(st) ? st.get(net.minecraft.core.component.DataComponents.CONTAINER) : null;
            if (cont != null) cont.nonEmptyItemCopyStream().forEach(x -> inv.merge(Workbench.id(x), x.getCount(), Integer::sum));
        }
        String now = !finished && idx < items.size() ? items.get(idx).getKey() : "";
        var rows = new ArrayList<Map<String, Object>>();
        for (var e : orig.entrySet()) {
            String id = e.getKey();
            int al = already.getOrDefault(id, 0), done = delivered.getOrDefault(id, 0), need = e.getValue();
            int[] w = world.getOrDefault(id, new int[2]);
            String st = skip.contains(id) ? "overslaan" : al + done >= need ? "klaar" : id.equals(now) ? "bezig" : missing.containsKey(id) ? "mist " + missing.get(id) : "wacht";
            var r = new LinkedHashMap<String, Object>();
            r.put("id", id.replace("minecraft:", "")); r.put("nodig", need); r.put("verzameld", al + done);
            r.put("kisten", w[0]); r.put("shulkers", w[1]); r.put("inventaris", inv.getOrDefault(id, 0)); r.put("status", st); r.put("overslaan", skip.contains(id));
            rows.add(r);
        }
        var m = new LinkedHashMap<String, Object>();
        m.put("naam", name); m.put("bezig", !finished); m.put("waar", label.isEmpty() ? (shulkers ? "shulkerboxen" : "nieuwe kisten") : "\"" + label + "\"");
        m.put("items", rows);
        return m;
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
    /** Na opnieuw verbinden: het nieuwe geheugen gebruiken en het huidige onderdeel opnieuw beginnen (de rest weet ik nog). */
    void reconnected(Memory m) { memory = m; batch = null; fetching = false; stuck = null; }

    static int stackSize(String id) {
        try { return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id))).getMaxStackSize(); } catch (RuntimeException e) { return 64; }
    }
    private Map<String, Integer> inventory(Minecraft c) {
        var m = new HashMap<String, Integer>();
        for (var s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty() && !Owned.enchanted(s) && !(Skills.shulker(s) && !empty(s))) m.merge(Workbench.id(s), s.getCount(), Integer::sum); // nooit iets met enchants opmaken; een gevulde shulker is geen grondstof (27-12: white shulker boxes "niet genoeg ingrediënten")
        return m;
    }
    private int invTotal(Minecraft c) { int n = 0; for (var s : c.player.getInventory().getNonEquipmentItems()) n += s.getCount(); return n; }
    /** Een bak waar het heen moet (of die we zelf neerzetten) is geen bron. */
    static final int RANGE = Integer.getInteger("aispeler.bereik", 300);
    private boolean source(Memory.Chest ch) {
        var p = new BlockPos(ch.x(), ch.y(), ch.z());
        if (teVer(p) || !ch.dim().equals(dim) && (bij >= 0 || dichtbij != null)) return false;
        // Je kisten in de nether tellen ook mee, als ik een portaal ken (timon 23-12: nether bricks uit zijn kisten daar).
        if (netherSource(ch)) return memory.mayTake(ch) && !Skills.Open.UNREACHABLE.contains(p);
        if (!ch.dim().equals(dim) || ours.contains(p) || !memory.mayTake(ch)) return false;
        if (Skills.Open.UNREACHABLE.contains(p)) return false;
        // "Kom niet snel bij de losse kist" (2 keer mislukt): niet meer als voorraad tellen (gezien 25-12: elke test rekende hij op
        // 5 paper uit dezelfde onbereikbare kist en maakte hij voor de laatste bookshelf een extra tocht).
        if (Skills.Open.FAILS.getOrDefault(p, 0) >= 2) { farOff(ch.dim(), p, true); return false; }
        if (farOff(ch.dim(), p, false)) return false;
        // Lava of vuur vlakbij: niet uit pakken (gezien: open lava boven een kist van je iron farm, en een noodstop daar).
        if (LavaOk.hot(Minecraft.getInstance().level, p)) return false;
        // "Smelter uit": ook de kisten van de smelter niet als voorraad (gezien 25-12: hij haalde cobblestone uit de uitvoerkist
        // terwijl timon de smelter repareerde).
        if (Brain.smelterUit) { String r = Memory.role(memory.label(ch.dim(), ch.x(), ch.y(), ch.z())); if (r.equals("uitvoer") || r.equals("invoer")) return false; }
        // Alleen voorraad in de buurt (standaard 300 blokken): niet 1400 blokken lopen voor 4 kisten die hij hier ook kan maken.
        // Verder weg (tot 2000 blokken, bv. je tree farm) alleen als het hier niet ligt: zie far() en available(c, true).
        if (base != null && Math.max(Math.abs(p.getX() - base.getX()), Math.abs(p.getZ() - base.getZ())) > FAR) return false;
        return label.isEmpty() || !Memory.labelIn(memory.label(ch.dim(), ch.x(), ch.y(), ch.z()), label);
    }
    /** Kisten waar ik niet bij kom, ook na een herstart onthouden (3 dagen), in aispeler/onbereikbaar.txt (gezien 26-12: na elke
     * herstart rekende hij weer op de 5 paper uit dezelfde kist). */
    private static final Map<String, Long> OFF = new java.util.concurrent.ConcurrentHashMap<>(); private static volatile boolean offLoaded;
    private static java.nio.file.Path offFile() { try { return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("aispeler").resolve("onbereikbaar2.txt"); } catch (Throwable t) { return null; } }
    static boolean farOff(String dim, BlockPos p, boolean add) {
        var f = offFile();
        if (!offLoaded) { offLoaded = true; try { if (f != null && java.nio.file.Files.exists(f)) for (var l : java.nio.file.Files.readAllLines(f)) { int i = l.lastIndexOf(' '); if (i > 0) OFF.put(l.substring(0, i), Long.parseLong(l.substring(i + 1))); } } catch (Exception ignored) {} }
        String k = dim + " " + p.getX() + " " + p.getY() + " " + p.getZ(); long now = System.currentTimeMillis();
        if (!add) { Long t = OFF.get(k); return t != null && now - t < 3L * 24 * 3600_000; }
        if (OFF.containsKey(k) && now - OFF.get(k) < 3600_000) return true;
        OFF.put(k, now); OFF.values().removeIf(t -> now - t > 3L * 24 * 3600_000);
        if (f != null) try { java.nio.file.Files.createDirectories(f.getParent()); java.nio.file.Files.write(f, OFF.entrySet().stream().map(e -> e.getKey() + " " + e.getValue()).toList()); } catch (Exception ignored) {}
        return true;
    }
    /** Lege shulkers mag ik ook uit een doelkist pakken (gezien: "Ik ken er 0 lege" met 12 lege in de kist materials). */
    boolean emptySource(Memory.Chest ch) {
        if (source(ch)) return true;
        var p = new BlockPos(ch.x(), ch.y(), ch.z());
        if (!ch.dim().equals(dim) || teVer(p) || ours.contains(p) || Skills.Open.UNREACHABLE.contains(p) || World.hot(Minecraft.getInstance().level, p) || memory.forbidden(ch.dim(), ch.x(), ch.y(), ch.z())) return false;
        String lb = memory.label(ch.dim(), ch.x(), ch.y(), ch.z());
        // De doelkist van een andere lijst blijft heel, ook de lege shulkers erin (gezien 25-12: 9 lege white shulker boxes
        // uit "slime farm" gebruikt, terwijl die zelf op die lijst stonden).
        if (lb != null && !lb.isBlank() && !Memory.labelIn(lb, storeIn) && memory.targets().contains(lb.strip().toLowerCase(java.util.Locale.ROOT))) return false;
        // Uit mijn eigen doelkist geen "lege" shulker als er shulker boxes op de lijst staan: dat zijn dan afgeleverde materialen
        // (gezien 25-12: een van de 7 gray shulker boxes uit test7 gehaald om te vullen).
        // Wat de lijst zelf vraagt blijft liggen; andere lege mag ik vullen (30-12: "ik ken er 0 lege" met 96 lege in "stone farm").
        if (lb != null && Memory.labelIn(lb, storeIn) && spareEmpty(ch.items(), overEmpty()) <= 0) return false;
        String r = Memory.role(lb);
        return !r.equals("invoer") && !r.equals("niet aanraken");
    }
    /** Hoeveel lege shulkers van deze kleur er zeker in de kist liggen. Per kleur onthouden (sinds .170, sleutel "<id>@leeg"); van een
     * oudere blik in de kist alleen het zekere deel: alle lege, min alle shulkers van een andere kleur. */
    static int sureEmpty(Map<String, Integer> chest, String id) {
        int n = chest.getOrDefault("shulker:leeg", 0); if (n <= 0) return 0;
        if (chest.keySet().stream().anyMatch(k -> k.endsWith("@leeg"))) return chest.getOrDefault(id + "@leeg", 0);
        for (var e : chest.entrySet()) if (e.getKey().endsWith("shulker_box") && !e.getKey().equals(id)) n -= e.getValue();
        return Math.max(0, Math.min(n, chest.getOrDefault(id, 0)));
    }
    /** Hoeveel lege shulkers ik uit deze doelkist mag vullen: wat geen kleur van de lijst is, plus van zo'n kleur wat er over is (over). */
    static int spareEmpty(Map<String, Integer> chest, Map<String, Integer> over) {
        int n = chest.getOrDefault("shulker:leeg", 0), more = 0; if (n <= 0) return 0;
        boolean exact = chest.keySet().stream().anyMatch(k -> k.endsWith("@leeg"));
        for (var o : over.entrySet()) { int sure = sureEmpty(chest, o.getKey()); n -= exact ? sure : chest.getOrDefault(o.getKey(), 0); more += Math.min(sure, Math.max(0, o.getValue())); }
        return Math.max(0, n) + more;
    }
    private boolean ownTarget(Memory.Chest ch) { return ch.dim().equals(dim) && Memory.labelIn(memory.label(ch.dim(), ch.x(), ch.y(), ch.z()), storeIn); }
    /** Per shulker-kleur op de lijst: hoeveel lege er in de doelkisten meer liggen dan de lijst vraagt. Twee extra blijven liggen, want er gaan er
     * soms twee tegelijk mee (30-12: 96 vooral witte lege in "stone farm", terwijl hij steeds nieuwe craftte). */
    private Map<String, Integer> overEmpty() {
        var out = new HashMap<String, Integer>();
        for (var e : orig.entrySet()) if (e.getKey().endsWith("shulker_box")) {
            int n = -e.getValue() - 2; for (var ch : memory.chests()) if (ownTarget(ch)) n += sureEmpty(ch.items(), e.getKey());
            out.put(e.getKey(), Math.max(0, n));
        }
        return out;
    }
    /** Mag ik deze shulker uit die kist pakken? Uit mijn doelkist geen kleur die de lijst zelf nog nodig heeft. */
    boolean mayFill(Memory.Chest ch, ItemStack st) {
        return !ownTarget(ch) || !orig.containsKey(Workbench.id(st)) || overEmpty().getOrDefault(Workbench.id(st), 0) > 0;
    }
    static final int FAR = 2000;
    /** Een kist in deze wereld, verder dan RANGE van het begin (timon 23-12: 12.600 oak logs bij zijn tree farm op 750 blokken). */
    private boolean far(Memory.Chest ch) {
        return base != null && ch.dim().equals(dim) && Math.max(Math.abs(ch.x() - base.getX()), Math.abs(ch.z() - base.getZ())) > RANGE;
    }
    /** Een kist in de nether, ik ben in de overworld en ken een portaal, en de kist ligt binnen 2000 blokken van waar dat uitkomt. */
    private boolean netherSource(Memory.Chest ch) {
        if (!ch.dim().equals("minecraft:the_nether") || !dim.equals("minecraft:overworld")) return false;
        // Een portaal aan dezelfde kant van het bedrock als de kist (dak of eronder), en dat werkt.
        var q = Resources.portal(Minecraft.getInstance(), ch.y() >= 128);
        return q != null && Math.max(Math.abs(ch.x() - q.tx()), Math.abs(ch.z() - q.tz())) <= 2000;
    }
    private Map<String, Integer> available(Minecraft c) { return available(c, true); }
    static final Set<String> CHEAP = Set.of("minecraft:stick", "minecraft:torch", "minecraft:crafting_table", "minecraft:ladder", "minecraft:oak_planks", "minecraft:spruce_planks", "minecraft:birch_planks", "minecraft:jungle_planks", "minecraft:acacia_planks", "minecraft:dark_oak_planks", "minecraft:mangrove_planks", "minecraft:cherry_planks", "minecraft:bamboo_planks", "minecraft:crimson_planks", "minecraft:warped_planks");
    private Map<String, Integer> available(Minecraft c, boolean nether) {
        var m = inventory(c);
        for (var g : GUARDED) if (guarded(g)) m.remove(g); // ook niet de wither roses die ik toevallig bij me heb
        for (var ch : memory.chests()) {
            if (onlyFrom != null && ch.dim().equals(dim) && onlyFrom.contains(new BlockPos(ch.x(), ch.y(), ch.z()))) { ch.items().forEach((k, n) -> { if (wants(k)) m.merge(k, n, Integer::sum); }); continue; }
            if (!source(ch) || !nether && (netherSource(ch) || far(ch))) continue;
            final boolean farCh = far(ch);
            // Ook wat in shulkers in je kisten zit (die haalt hij er dan uit, zie Skills.fromShulker).
            ch.items().forEach((k, v) -> {
                // Goedkoop te craften uit wat hier ligt: daar niet ver voor vliegen (gezien 25-12: 700 blokken voor 3 sticks, en vast).
                if (k.endsWith("@leeg") || farCh && CHEAP.contains(k.replace("@shulker", ""))) return;
                // Een lege shulker die zelf op de lijst staat (shulker_box als materiaal) telt wel mee.
                if (k.endsWith(":leeg") && wants(k.substring(0, k.length() - 5))) { m.merge(k.substring(0, k.length() - 5), v, Integer::sum); return; }
                // Een shulker in een kist is geen grondstof: die kan vol zitten (shulker 77 met ijzerblokken werd zo "1x shulker_box").
                if (k.endsWith("shulker_box")) return;
                if (k.endsWith("@shulker")) { String id = k.substring(0, k.length() - 8); if (!freshSkip(id) && !guarded(id)) m.merge(id, Math.max(0, memory.shulkerStock(ch, id) - memory.enchantedIn(ch, id, true)), Integer::sum); return; }
                if (freshSkip(k) || guarded(k)) return; // wither roses: dan kiest het recept ink sac (gezien 25-12: black dye bleef weg)
                if (!k.contains("#") && !k.contains(":leeg")) m.merge(k, Math.max(0, v - memory.enchantedIn(ch, k, false)), Integer::sum); }); // jouw items met enchants zijn geen voorraad
        }
        return m;
    }

    /** Ver van je base (base1/base/basis) maar binnen 1000 blokken: eerst daarheen, dan pas beginnen. Gezien 25-12: een opdracht die
     * in een veld begon zette de shulker daar neer. */
    private Skills.Task homeTrip; private boolean homed, stopHome, clearedAtStart; private String stopWhy;
    private BlockPos home() {
        var p = memory.home(dim);
        return p == null ? null : new BlockPos(p.x(), p.y(), p.z());
    }
    public Skills.Status tick(Minecraft c, Hands h) {
        boolean here = c.level.dimension().identifier().toString().equals(dim);
        if (recipes == null && !homed && here) {
            homed = true;
            var hm = home(); var me = c.player.blockPosition();
            if (hm != null && c.level.dimension().identifier().toString().equals(dim)) {
                double d = Math.sqrt(hm.distSqr(me));
                if (d > 64 && d < 1000) { homeTrip = new Skills.Go(hm, "je base"); Log.d("GATHER", "eerst naar je base (" + (int) d + " blokken)"); say.accept("Eerst ga ik naar je base, daar zet ik de spullen neer."); }
            }
        }
        if (homeTrip != null) {
            var hs = homeTrip.tick(c, h);
            if (hs.state() == Skills.State.BEZIG || hs.state() == Skills.State.OPSLAG_NODIG) return hs;
            homeTrip = null;
        }
        if (stopWhy != null) { var w = stopWhy; stopWhy = null; return stop(w); }
        if (recipes == null && here) start(c); // in de nether begonnen: eerst terug, pas daar beginnen (base, kisten)
        // In een andere wereld dan de opdracht (bv. na een mislukte netherreis): eerst terug door het portaal, nergens
        // anders heen (gezien: hij vloog in de nether naar de plek van een kist uit de overworld).
        if (batch == null && !c.level.dimension().identifier().toString().equals(dim)) {
            var back = Resources.Nether.back(c);
            if (back == null) return stop("ik sta in een andere wereld en ken geen portaal terug");
            Log.d("GATHER", "in de verkeerde wereld, eerst terug door het portaal");
            batch = back; batchItem = null; fetching = false; return Skills.Status.BUSY;
        }
        if (batch != null) {
            Skills.Status s;
            // Een fout in een stap kost alleen dit item, niet de hele lijst (gezien 25-12: een NullPointerException bij concrete stopte alles).
            long trips = Resources.Nether.ticks;
            try { s = stuck != null ? Skills.Status.fail(stuck) : batch.tick(c, h); }
            catch (RuntimeException ex) { Log.d("GATHER", "fout in een stap (" + batch.titel() + "): " + ex); Skills.Walk.stop(c, h); h.releaseAll(c); s = Skills.Status.fail("fout in de mod: " + ex.getClass().getSimpleName()); }
            if (stuck != null) { Skills.Walk.stop(c, h); Hands.closeScreen(c); stuck = null; }
            // Een stap voor de overworld terwijl ik in de nether sta (30-12: 5 minuten birch zoeken, 2850 blokken van het portaal): na 2 s
            // stoppen; daarna gaat hij hierboven eerst terug. Een netherreis zelf telt niet, ook niet in een Seq of Optional.
            astray = s.state() != Skills.State.BEZIG && s.state() != Skills.State.OPSLAG_NODIG ? 0 : astray(astray, !c.level.dimension().identifier().toString().equals(dim), Resources.Nether.ticks != trips);
            if (astray > 40) {
                astray = 0; String why = "ik sta in een andere wereld dan waar deze stap hoort"; Log.d("GATHER", why + ": " + batch.titel());
                Skills.Walk.stop(c, h); Hands.closeScreen(c); h.releaseAll(c);
                // De stap zelf deed niets fout: opnieuw plannen, geen kist of item overslaan. Na drie keer wel, dan ligt het aan de stap.
                if (++strays > 3) stuck = why; else { batch = null; batchItem = null; fetching = false; craftingShulker = false; obtainBefore = -1; }
                return Skills.Status.BUSY;
            }
            if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
            batch = null;
            // "Ik kom niet door de gang" kost alleen dit item, niet de hele lijst (gezien 26-12: loom mislukte en de andere zes begon hij niet).
            if (s.state() == Skills.State.MISLUKT && s.info() != null && s.info().startsWith("Ik stop:") && !s.info().contains("gang")) {
                String why = s.info().substring(8).strip().replaceAll("[.]$", "");
                if (!wrapping) { problems.remove(why); return stop(why); } // ook met niets geleverd: via stop(), dan eerst naar huis
                problems.add(why);
                if (total() <= 0) { finished = true; return Skills.Status.fail(s.info()); }
                say.accept(s.info()); return Skills.Status.done(summary());
            }
            if (craftingShulker) { craftingShulker = false; if (s.state() == Skills.State.KLAAR) { shulkerCraftFails = 0; shulkerFail = null; } if (s.state() == Skills.State.MISLUKT) { shulkerFail = s.info(); shulkerCraftFails++; Log.d("GATHER", "shulker maken mislukt (" + shulkerCraftFails + "x): " + s.info()); } }
            if (obtainBefore >= 0) {
                // De reis leverde iets op: dan mag een volgende (bv. omdat mijn inventaris vol was).
                // Lava/water buckets: een lege bucket wordt een volle, het totaal blijft gelijk (gezien 25-12: na 2 lava buckets werd
                // lava_bucket daarna meteen overgeslagen). Dus ook per gehaald item kijken.
                var inv = inventory(c); boolean gained = false;
                for (var e : obtainCounts.entrySet()) if (inv.getOrDefault(e.getKey(), 0) > e.getValue()) { gained = true; obtainTries.remove(e.getKey()); }
                // Niet stapelbaar (buckets): 481 stuks vraagt tientallen reizen, die tellen niet mee voor de grens.
                boolean single = batchItem == null && idx < items.size() && stackSize(items.get(idx).getKey()) == 1 && inv.getOrDefault(items.get(idx).getKey(), 0) > obtainCounts.getOrDefault(items.get(idx).getKey(), 0);
                int meer = invTotal(c) - obtainBefore; for (var e : obtainCounts.entrySet()) { int er = draag(c, e.getKey()) - e.getValue(); if (er > 0) { gained = true; obtainTries.remove(e.getKey()); } meer = Math.max(meer, er); }
                if (single || goedeReis(meer)) obtainTries.clear();
                else if ((invTotal(c) > obtainBefore + 8 || gained) && ++obtainTrips < 12) obtainTries.clear();
                obtainBefore = -1; obtainCounts.clear();
            }
            if (batchItem == null) return Skills.Status.BUSY; // kist bekeken
            if (filling != null && filling.deferred) {
                // Gevuld: tijdens het smelten ander werk vlak bij de smelter, en op tijd terug (zie kanBij).
                smeltNa = new ArrayList<>(); smeltNa.add(Stations.MachineSmelt.collect(filling)); smeltNa.addAll(smeltRest); smeltKlaar = System.currentTimeMillis() + Stations.MachineSmelt.duur(filling.want());
                filling = null; smeltIdx = idx; bijFout.clear(); bij = bijZaak(c); if (bij >= 0) idx = bij;
                Log.d("GATHER", "item " + batchItem + " zit in de smelter, ongeveer " + (smeltKlaar - System.currentTimeMillis()) / 1000 + " s; intussen " + (bij < 0 ? "niets te doen vlakbij" : items.get(bij).getKey()));
                noProgress = 0; makeFails = 0; fetchFails = 0; return Skills.Status.BUSY;
            }
            // Toch bij de smelter gebleven (eerst een proefje): dan nu de rest van de reeks.
            if (filling != null && s.state() == Skills.State.KLAAR && !smeltRest.isEmpty()) { var l = smeltRest; filling = null; batch = metSmelter(c, l); return Skills.Status.BUSY; }
            filling = null;
            if (fetching) {
                // Ophalen: kwam er echt iets bij? Twee keer niets: dit item lukt niet, door naar het volgende.
                boolean gained = invTotal(c) > invBefore;
                if (s.state() == Skills.State.MISLUKT) problems.add(batchItem.replace("minecraft:", "") + " ophalen: " + s.info());
                fetchFails = gained ? 0 : fetchFails + 1;
                // Niets gekregen: de kisten van deze ophaalronde deze sessie overslaan, dan rekent hij opnieuw (craften uit wat er wel
                // dichtbij ligt). Gezien 25-12: steeds weer naar dezelfde verre kist voor sticks, waar hij niet bij kwam.
                // Ook als er uit een andere kist wel iets bijkwam: een verre kist waar ik niet bij kwam overslaan (gezien 25-12: twee keer
                // dezelfde vlucht naar een kist achter een blokkade voor item frames).
                // Vastgelopen onderweg: alleen de kist waar ik nu het dichtst bij ben kan de oorzaak zijn (29-12: een goede kist 1000 blokken verderop 3 dagen overgeslagen).
                BlockPos nearest = null; for (var q : fetchFrom) if (nearest == null || q.distSqr(c.player.blockPosition()) < nearest.distSqr(c.player.blockPosition())) nearest = q;
                // Noemt de fout een plek vlak bij een van de kisten, dan ligt het aan die kist en niet aan de andere (30-12: de verkeerde 3 dagen overgeslagen).
                var plek = s.info() == null ? null : plekIn(s.info()); BlockPos schuld = null;
                if (plek != null) for (var q : fetchFrom) if (bijPlek(plek, q.getX(), q.getY(), q.getZ())) schuld = q;
                if (s.state() == Skills.State.MISLUKT) for (var q : fetchFrom) {
                    if (schuld != null && !q.equals(schuld)) continue;
                    if (s.info() != null && s.info().contains("heen en weer") && !q.equals(nearest)) continue;
                    double dd = q.distSqr(c.player.blockPosition());
                    if (gained && dd <= 32 * 32) continue;
                    // Een volle tas of een kist die dichtging ligt niet aan de kist (26-12: de uitvoerkist van de smelter en de hoofdopslag 3 dagen overgeslagen).
                    if (s.info() != null && (s.info().contains("overgeslagen door jou") /* 2-1: timon sloeg de soort over, niet de kist */ || s.info().contains("ging dicht") || s.info().toLowerCase(Locale.ROOT).contains("vol"))) continue;
                    boolean named = s.info() != null && s.info().contains(q.toShortString());
                    // Na een herstart alleen onthouden als de fout echt over deze kist ging (gezien 26-12: een gewone opslagkist kwam mee op
                    // de lijst, omdat ik er net uit gepakt had toen een andere kist mislukte).
                    if (named) farOff(dim, q, true);
                    if (dd > 6 * 6 || named) { Skills.Open.UNREACHABLE.add(q); if (named) Skills.Open.FAILS.merge(q, 2, Math::max); Log.d("GATHER", "kist " + q.toShortString() + " sla ik over (" + (named ? "ook na een herstart, 3 dagen" : "tot het spel herstart") + "): " + s.info()); }
                }
                fetchFrom.clear();
                if (fetchFails >= 2) {
                    FAILED.put(batchItem, System.currentTimeMillis()); missing.put(batchItem, Math.max(0, want(batchItem) - delivered.getOrDefault(batchItem, 0)));
                    say.accept("Ik kon de spullen voor " + batchItem.replace("minecraft:", "") + " niet uit de kisten halen. Ik ga door met het volgende item.");
                    Log.d("GATHER", "item " + batchItem + " overgeslagen: ophalen lukte 2x niet");
                    idx++; fetchFails = 0; noProgress = 0;
                }
                return Skills.Status.BUSY;
            }
            if (s.state() == Skills.State.MISLUKT) {
                Hands.closeScreen(c);
                // Lukte het neerzetten van de nieuwe shulker of kist niet: die plek vergeten en de volgende keer een andere kiezen.
                // Losse shulkers: de kist was vol, de volgende keer een andere.
                if (batchItem != null && batchItem.endsWith("shulker_box") && outChest.get(batchItem) != null) { Skills.Chest.FULL.put(outChest.get(batchItem).immutable(), System.currentTimeMillis()); outChest.remove(batchItem); }
                String k2 = fill() ? "*" : batchItem; var spotNow = outChest.get(k2);
                // Alleen als ik die plek echt kan zien: van ver weg (niet geladen) lijkt elke shulker weg (gezien 25-12: shulker 270
                // vergeten terwijl hij bij bamboo in een jungle was, en vier shulkers voor één lijst).
                if (spotNow != null && World.has(c.level, spotNow) && c.player.blockPosition().distSqr(spotNow) < 48 * 48 && !(c.level.getBlockEntity(spotNow) instanceof Container)) {
                    Log.d("GATHER", "plek " + spotNow.toShortString() + " lukte niet, ik kies een andere");
                    outChest.remove(k2); ours.remove(spotNow); placed.remove(spotNow); returnTo.remove(spotNow); badSpots.add(spotNow.immutable());
                }
                Log.d("GATHER", "item " + batchItem + ": maken/wegleggen mislukt (" + (makeFails + 1) + "x): " + s.info());
                // Lag het aan één kist (die slaat hij nu over), dan niet de hele soort doorschuiven (2-1: 41.423 polished deepslate naar later na
                // twee keer een kist die niet openging). Hooguit 4 keer per soort zonder dat er iets bij kwam.
                if (kistSchuld(s.info()) && kistFouten.merge(batchItem, 1, Integer::sum) <= 4) { Log.d("GATHER", "ligt aan één kist, " + batchItem + " gaat door met een andere"); return Skills.Status.BUSY; }
                // Eén keer opnieuw (met wat er nu is); de tweede keer door naar het volgende item.
                if (++makeFails < 2) { say.accept("Bij " + batchItem.replace("minecraft:", "") + " ging iets mis (" + s.info() + "). Ik probeer het nog een keer."); return Skills.Status.BUSY; }
                // Eén laatste poging aan het eind (dan sta ik ergens anders en is er misschien meer voorraad).
                if (retried.add(batchItem)) {
                    say.accept("Bij " + batchItem.replace("minecraft:", "") + " ging het twee keer mis (" + s.info() + "). Ik probeer het aan het eind nog een keer.");
                    if (!revisit.contains(batchItem)) revisit.add(batchItem);
                    idx++; noProgress = 0; makeFails = 0; return Skills.Status.BUSY;
                }
                problems.add(batchItem.replace("minecraft:", "") + ": " + s.info());
                FAILED.put(batchItem, System.currentTimeMillis()); missing.put(batchItem, Math.max(0, want(batchItem) - delivered.getOrDefault(batchItem, 0)));
                say.accept("Bij " + batchItem.replace("minecraft:", "") + " ging het twee keer mis (" + s.info() + "). " + delivered.getOrDefault(batchItem, 0) + " van " + want(batchItem) + " weggelegd. Ik ga door met het volgende item.");
                idx++; noProgress = 0; makeFails = 0; return Skills.Status.BUSY;
            }
            makeFails = 0; if (delivered.getOrDefault(batchItem, 0) > deliveredBefore) kistFouten.remove(batchItem);
            noProgress = delivered.getOrDefault(batchItem, 0) > deliveredBefore ? 0 : noProgress + 1;
            Log.d("GATHER", "item " + batchItem + ": " + delivered.getOrDefault(batchItem, 0) + " van " + want(batchItem) + " weggelegd" + (noProgress > 0 ? " (geen voortgang " + noProgress + "x)" : ""));
            return Skills.Status.BUSY;
        }
        // Eerst: kisten in de buurt die ik nog niet ken, één keer openen om te zien wat erin ligt.
        if (!toPeek.isEmpty() && items.stream().allMatch(e -> Skills.count(c, Skills.item(e.getKey().replace("minecraft:", ""))) + delivered.getOrDefault(e.getKey(), 0) >= e.getValue())) {
            Log.d("GATHER", "alles al bij me, ik sla " + toPeek.size() + " onbekende kisten over"); toPeek.clear();
        }
        if (!toPeek.isEmpty()) {
            var p = toPeek.poll();
            if (memory.chestAt(dim, p.getX(), p.getY(), p.getZ()) == null && c.level.getBlockEntity(p) instanceof Container) { batch = new Peek(p); batchItem = null; fetching = false; }
            return Skills.Status.BUSY;
        }
        // Een doelkist zonder bord: er een bord bij met de naam (timon 26-12: hij ziet de labels van de mod niet op zijn main).
        if (!storeIn.isEmpty() && !signed) {
            BlockPos lc = null; double bd = Double.MAX_VALUE;
            for (var ch : memory.chests()) {
                if (!ch.dim().equals(dim) || ch.type().endsWith("shulker_box")) continue;
                var lb = memory.label(dim, ch.x(), ch.y(), ch.z());
                if (lb == null || !lb.strip().equalsIgnoreCase(storeIn.strip())) continue;
                var q = new BlockPos(ch.x(), ch.y(), ch.z()); double d = q.distSqr(c.player.blockPosition());
                if (d < bd && World.has(c.level, q)) { bd = d; lc = q; }
            }
            if (lc == null && ++signLooks == 200) Log.d("GATHER", "bord: geen kist \"" + storeIn + "\" in het geheugen gevonden");
            if (lc != null) { signed = true;
                boolean has = false;
                for (var q : BlockPos.betweenClosed(lc.offset(-2, -1, -2), lc.offset(2, 1, 2))) if (World.id(c.level.getBlockState(q)).endsWith("_sign")) { has = true; break; }
                if (has) Log.d("GATHER", "kist " + storeIn + " heeft al een bord");
                if (!has) for (var d : new net.minecraft.core.Direction[] { net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.WEST, net.minecraft.core.Direction.EAST }) {
                    var f = lc.relative(d);
                    if (c.level.getBlockState(f).isAir() && c.level.getBlockState(f.below()).isFaceSturdy(c.level, f.below(), net.minecraft.core.Direction.UP)) {
                        Log.d("GATHER", "kist " + storeIn + " heeft geen bord: ik zet er een bij op " + f.toShortString());
                        batch = new Skills.Optional(new Skills.Sign(f, storeIn), "Bord bij de kist"); batchItem = null; fetching = false; return Skills.Status.BUSY;
                    }
                }
            }
        }
        if (!told) {
            told = true; overview(c);
            // Eerst ruimte: een volle inventaris uit een vorige opdracht (gezien 26-12: 40 stacks grotspullen, cobwebs liepen vast).
            // Na het wegleggen nog steeds (bijna) vol (26-12: ver van huis, niets in de buurt): de algemene opslag laten werken,
            // die vliegt naar huis en terug.
            // Alleen lijstspullen bij me (26-12: de mijn met een tas vol deepslate, 8 min "eerst wegleggen" in een kringetje): niets op te ruimen.
            boolean junk = false; for (var st : c.player.getInventory().getNonEquipmentItems()) if (!st.isEmpty() && !Skills.tool(st) && !Skills.food(st) && !Skills.shulker(st) && !orig.containsKey(Workbench.id(st))) { junk = true; break; }
            if (!junk) clearedAtStart = true;
            else if (clearedAtStart && Skills.free(c) < 3) { told = false; return new Skills.Status(Skills.State.OPSLAG_NODIG, "Inventaris vol."); }
            if (!clearedAtStart && Skills.free(c) < 12 && clearInv != null) {
                Log.d("GATHER", "begin met " + Skills.free(c) + " vrije vakken: eerst wegleggen"); say.accept("Mijn inventaris is bijna vol. Eerst leg ik weg wat ik niet nodig heb.");
                told = false; clearedAtStart = true; batch = clearInv.get(); batchItem = null; fetching = false; return Skills.Status.BUSY;
            }
            // De doelkist meteen neerzetten als die er niet is (timon: "plaats de kist zelf ergens"), nu craften nog lukt en
            // er nog plek is; niet pas aan het eind.
            // Eerst enkele doelkisten dubbel maken, pas dan een nieuwe kist.
            // timon 23-12: "maak de materials kist een dubbel kist". Een enkele doelkist: er een kist naast zetten.
            if (!storeIn.isEmpty()) { var t = makeDouble(c); if (t != null) { batch = t; batchItem = null; fetching = false; return Skills.Status.BUSY; } }
            if (!storeIn.isEmpty() && labelChestWithRoom(c, base) == null) {
                var t = newChest(c, new ArrayList<>());
                if (t != null) { batch = new Skills.Seq(t); batchItem = null; fetching = false; return Skills.Status.BUSY; }
            }
        }
        // Midden in de lijst vol met spullen die er niet op staan: eerst weg, anders mislukt elk volgend item en slaat hij het over.
        if (!storing && Skills.free(c) == 0) {
            if (System.currentTimeMillis() - fullT > 600_000) fulls = 0;
            boolean other = false; for (var st : c.player.getInventory().getNonEquipmentItems()) if (!Skills.tool(st) && !Skills.food(st) && !Skills.shulker(st) && !wanted(Workbench.id(st))) { other = true; break; }
            if (other && fulls < 3) { fulls++; fullT = System.currentTimeMillis(); Log.d("GATHER", "tas vol midden in de lijst: eerst wegleggen"); return new Skills.Status(Skills.State.OPSLAG_NODIG, "Inventaris vol."); }
        }
        // Een gevulde doelshulker die uit een kist kwam: eerst terugleggen.
        if (!toReturn.isEmpty()) { var at = toReturn.poll(); batch = putBack(c, at); batchItem = null; fetching = false; return Skills.Status.BUSY; }
        // Shulkers die ik onderweg vulde: thuis in een opslagkist, dan telt de inhoud mee als voorraad.
        if (veldWeg != null && !storing && System.currentTimeMillis() - veldT > 300_000 && Skills.count(c, Gather::veld) > 0) {
            veldT = System.currentTimeMillis(); var hm = home(); var l = new ArrayList<Skills.Task>();
            Log.d("GATHER", Skills.count(c, Gather::veld) + " shulkers met grondstoffen van onderweg: eerst thuis wegleggen");
            if (hm != null && hm.distSqr(c.player.blockPosition()) > 64 * 64) l.add(new Skills.Optional(Skills.travel(c, hm, "naar huis met de shulkers"), "Naar huis"));
            l.add(new Skills.Later("Shulkers van onderweg wegleggen", veldWeg));
            batch = new Skills.Optional(new Skills.Seq(l), "Shulkers van onderweg wegleggen"); batchItem = null; fetching = false; return Skills.Status.BUSY;
        }
        // Aan het eind nog één ronde over wat overgeslagen is, met verse zoekpogingen (gezien: dirt en blue_ice na één
        // mislukte zoektocht meteen overgeslagen, terwijl ze elders wel te halen waren).
        // timon 26-12: "zorg dat mijn ai alles fixt, ik wil jou niet meer nodig hebben": niet na één ronde opgeven, maar tot drie
        // rondes, met telkens verse zoekpogingen (andere plekken, verder weg), zoals Claude ze anders met de hand opnieuw gaf.
        if (idx >= items.size() && revisit.isEmpty() && passes < 3 && !missing.isEmpty()) {
            lastPass = true; passes++; obtainTries.clear(); obtainTrips = 0;
            for (var k : new ArrayList<>(missing.keySet())) if (!skip.contains(k) && indexOf(k) >= 0) { revisit.add(k); missing.remove(k); problems.removeIf(x -> x.startsWith(k.replace("minecraft:", "") + ":")); }
            if (!revisit.isEmpty()) { Log.d("GATHER", "ronde " + passes + " voor overgeslagen items: " + revisit); say.accept("Nog een ronde (" + passes + " van 3) voor wat niet lukte: " + String.join(", ", revisit.stream().map(x -> x.replace("minecraft:", "")).toList()) + "."); }
        }
        if (smeltNa != null) {
            long nu = System.currentTimeMillis();
            if (bij >= 0 && (idx != bij || !kanBij(c, bij))) { if (want(items.get(bij).getKey()) - delivered.getOrDefault(items.get(bij).getKey(), 0) > 0) bijFout.add(items.get(bij).getKey()); bij = nu < smeltKlaar ? bijZaak(c) : -1; if (bij >= 0) { idx = bij; noProgress = 0; makeFails = 0; fetchFails = 0; Log.d("GATHER", "tijdens het smelten: " + items.get(bij).getKey()); } }
            if (bij < 0 || nu >= smeltKlaar) {
                idx = smeltIdx; bij = -1; var l = smeltNa; smeltNa = null; noProgress = 0; makeFails = 0; fetchFails = 0;
                String it = items.get(idx).getKey(); Log.d("GATHER", "terug naar de smelter voor " + it);
                batch = metSmelter(c, l); batchItem = it; deliveredBefore = delivered.getOrDefault(it, 0); fetching = false; return Skills.Status.BUSY;
            }
        }
        if (idx >= items.size() && !revisit.isEmpty()) { int i = indexOf(revisit.poll()); if (i >= 0) { idx = i; noProgress = 0; fetchFails = 0; makeFails = 0; } return Skills.Status.BUSY; }
        if (idx >= items.size() && silkFrom != null && !silkReturned) {
            // Klaar: geleende Silk Touch pickaxe terug in de kist waar hij uit kwam.
            silkReturned = true;
            if (Skills.count(c, Skills::lendSilk) > 0) {
                Log.d("GATHER", "Silk Touch pickaxe terug naar " + silkFrom.toShortString());
                batch = new Skills.Chest(silkFrom, false, Skills::lendSilk, 1, "Silk Touch pickaxe terugleggen"); batchItem = null; fetching = false;
                return Skills.Status.BUSY;
            }
        }
        if (idx >= items.size() && !returning) {
            // Klaar: alle doelshulkers die uit een kist kwamen terug in die kist.
            returning = true;
            for (var at : returnTo.keySet()) if (!toReturn.contains(at)) toReturn.add(at);
            if (!toReturn.isEmpty()) return Skills.Status.BUSY;
        }
        // De doelkist is er nog steeds niet (gezien 25-12: neerzetten mislukte één keer, "niet goed aanklikken", en de shulker bleef
        // los staan): op een andere plek opnieuw, tot 3 keer.
        // Aan het eind ver van de base (gezien 25-12: 1000 blokken weg, "geen plek voor een nieuwe kist test11" terwijl die al stond):
        // eerst terug, dan pas de doelkist zoeken.
        if (idx >= items.size() && !storeIn.isEmpty() && !storing && !homeAtEnd && base != null && c.player.blockPosition().distSqr(base) > 64 * 64) {
            homeAtEnd = true; Log.d("GATHER", "klaar met de lijst, eerst terug naar de base"); batch = Skills.travel(c, base, "terug naar de base"); batchItem = null; fetching = false; return Skills.Status.BUSY;
        }
        if (idx >= items.size() && !storeIn.isEmpty() && !storing && chestRetries < 3 && labelChestWithRoom(c, base) == null) {
            chestRetries++;
            var t = newChest(c, new ArrayList<>());
            if (t != null) {
                Log.d("GATHER", "doelkist " + storeIn + " opnieuw neerzetten (poging " + chestRetries + ")");
                final var seq = new Skills.Seq(t);
                batch = new Skills.Task() {
                    public String titel() { return seq.titel(); }
                    public void reset() { seq.reset(); }
                    public Skills.Status tick(Minecraft c2, Hands h2) {
                        var st = seq.tick(c2, h2);
                        if (st.state() == Skills.State.MISLUKT) { Log.d("GATHER", "doelkist lukte niet: " + st.info()); if (chestRetries >= 3) { problems.add("kist " + storeIn + " neerzetten lukte niet: " + st.info()); say.accept("De kist \"" + storeIn + "\" kon ik niet neerzetten; de shulkers blijven los staan."); } if (!newChestSpots.isEmpty()) { badSpots.add(newChestSpots.getLast()); ours.remove(newChestSpots.getLast()); } return Skills.Status.done(""); }
                        return st;
                    }
                };
                batchItem = null; fetching = false; return Skills.Status.BUSY;
            }
        }
        if (idx >= items.size() && !storeIn.isEmpty() && !storing) {
            // Klaar: alleen de shulkers van deze opdracht (die ik neerzette en vulde) in de kist met jouw label.
            storing = true;
            var tasks = new ArrayList<Skills.Task>();
            for (var at : new ArrayList<>(ours)) {
                if (!c.level.getBlockState(at).getBlock().getClass().getSimpleName().contains("ShulkerBox")) continue;
                var t = putAway(c, at);
                if (t != null) tasks.add(t);
            }
            // Pakketten van een eerdere poging die in een andere kist liggen (gezien: 106 en 107 in "ai test", de rest in
            // "materials"): ook naar de kist met jouw label.
            if (shulkers && label.isEmpty()) for (var r : memory.packetsFor(name)) {
                if (!r.dim().equals(dim) || r.plek().equals("neergezet") || r.plek().equals("inventaris") || r.plek().equals("onbekend")) continue;
                var from = new BlockPos(r.x(), r.y(), r.z());
                String flb = memory.label(dim, r.x(), r.y(), r.z());
                if (Memory.labelIn(flb, storeIn) || from.distSqr(base) > 64 * 64) continue;
                if (flb != null && !flb.isBlank() && memory.targets().contains(flb.strip().toLowerCase(java.util.Locale.ROOT))) continue; // doelkist van een andere opdracht
                var to = labelChestWithRoom(c, from);
                if (to == null) continue;
                planned.merge(to, 1, Integer::sum);
                final String pr = r.print(), sid = r.id();
                java.util.function.Predicate<ItemStack> mine = st -> Skills.shulker(st) && Skills.shulkerPrint(st).equals(pr);
                Log.d("GATHER", "pakket " + sid + " van " + from.toShortString() + " naar kist " + storeIn);
                tasks.add(new Skills.Seq(List.of(new Skills.Chest(from, true, mine, 1, "Shulker " + sid + " uit de kist").strict(),
                    new Skills.Chest(to, false, mine, 1, "Shulker " + sid + " in kist " + storeIn).strict(),
                    new Skills.Later("", () -> { stored.add(sid); return new Skills.Wait(0); }))));
            }
            if (!tasks.isEmpty()) { batch = new Skills.Seq(tasks); batchItem = null; fetching = false; return Skills.Status.BUSY; }
        }
        // Bleven er shulkers staan omdat het wegleggen mislukte: nog hooguit twee rondes, nu vanaf een andere plek.
        if (idx >= items.size() && storing && storeFails > 0 && storeRounds < 2) {
            storeRounds++; Log.d("GATHER", storeFails + " shulkers niet weggelegd: nog een ronde (" + storeRounds + " van 2)");
            problems.removeIf(x -> x.startsWith("shulker ") && x.contains(" niet in kist ")); storeFails = 0; storing = false; return Skills.Status.BUSY;
        }
        // Eigen werkbanken weer opruimen (timon wil zijn basis zoals hij was).
        if (idx >= items.size() && !cleaned) {
            cleaned = true; var me = c.player.blockPosition(); var tasks = new ArrayList<Skills.Task>();
            for (var t : new ArrayList<>(Workbench.Craft.OWN)) {
                if (t.distSqr(me) > 96 * 96 || !World.id(c.level.getBlockState(t)).equals("minecraft:crafting_table")) { if (c.level.isLoaded(t)) Workbench.Craft.OWN.remove(t); continue; }
                Workbench.Craft.OWN.remove(t);
                Log.d("GATHER", "eigen werkbank op " + t.toShortString() + " opruimen");
                tasks.add(new Skills.Mine(List.of(t), st -> World.id(st).equals("minecraft:crafting_table"), "Eigen werkbank opruimen", new net.minecraft.world.phys.AABB(t).inflate(1)));
            }
            // Shulkers waar ik klaar mee ben, gaan altijd in een kist, ook lege (timon 25-12: "dat hij shulker ook altijd in kisten
            // stopt als hij er klaar mee is"). Niet in de doelkist van een andere opdracht.
            int emptyBoxes = 0; for (var st : c.player.getInventory().getNonEquipmentItems()) if (Skills.shulker(st) && empty(st)) emptyBoxes++;
            if (emptyBoxes > 0) {
                Log.d("GATHER", emptyBoxes + " lege shulker" + (emptyBoxes == 1 ? "" : "s") + " in een kist leggen");
                var stb = new Skills.Store(st -> Skills.shulker(st) && empty(st), 200, pos -> { var ch = memory.chestAt(dim, pos.getX(), pos.getY(), pos.getZ()); return ch == null ? null : ch.items(); },
                    () -> Skills.failing("Geen kist met plek voor de lege shulkers."));
                stb.labelOf = pos -> { String l = memory.label(dim, pos.getX(), pos.getY(), pos.getZ());
                    if (l != null && !l.isBlank() && memory.targets().contains(l.strip().toLowerCase(java.util.Locale.ROOT))) return "niet aanraken";
                    return l == null || l.isBlank() ? "opslag" : Memory.role(l); };
                tasks.add(new Skills.Optional(stb, "Lege shulkers wegleggen"));
            }
            if (!tasks.isEmpty()) { batch = new Skills.Seq(tasks); batchItem = null; fetching = false; return Skills.Status.BUSY; }
        }
        if (idx >= items.size()) { var t = recount(c); if (t != null) { batch = t; batchItem = null; fetching = false; return Skills.Status.BUSY; } }
        if (idx >= items.size()) { finished = true; return Skills.Status.done(summary()); }
        var e = items.get(idx);
        String item = e.getKey();
        if (skip.contains(item)) { Log.d("GATHER", "item " + item + " overgeslagen (door jou)"); idx++; return Skills.Status.BUSY; }
        int rest = e.getValue() - delivered.getOrDefault(item, 0);
        if (rest <= 0 || noProgress >= 3) {
            if (rest > 0) { FAILED.put(item, System.currentTimeMillis()); missing.put(item, rest); say.accept("Van " + item.replace("minecraft:", "") + " kwam er 3 keer niets bij (" + delivered.getOrDefault(item, 0) + " van " + e.getValue() + "). Ik ga door met het volgende item."); }
            Log.d("GATHER", "item " + item + " " + (rest <= 0 ? "compleet: " + delivered.getOrDefault(item, 0) : "gestopt, mist " + rest));
            idx++; makeFails = 0; noProgress = 0; fetchFails = 0; return Skills.Status.BUSY; }
        // Eerst alleen wat hier ligt: kan ik het daarmee maken, dan niet naar de nether (gezien: 46 cobblestone slabs uit je
        // netherkisten, terwijl er duizenden keien bij je basis lagen).
        var have = available(c, false);
        Resources.stoneHeel = Resources.silkPick();
        var nearMiss = Crafting.plan(Map.of(item, rest), have, recipes).missing();
        if (!nearMiss.isEmpty()) {
            // Alleen wat hier echt ontbreekt van ver halen (gezien: 1100 blokken vliegen voor 1 stick met 18 planks bij me,
            // omdat voor de comparator iets anders ontbrak en toen alles van ver mocht).
            var all = available(c, true); var mix = new HashMap<>(have);
            for (var k : nearMiss.keySet()) { int extra = all.getOrDefault(k, 0) - have.getOrDefault(k, 0); if (extra > 0) mix.merge(k, extra, Integer::sum); }
            int mixMiss = Crafting.plan(Map.of(item, rest), mix, recipes).missing().values().stream().mapToInt(Integer::intValue).sum();
            int allMiss = Crafting.plan(Map.of(item, rest), all, recipes).missing().values().stream().mapToInt(Integer::intValue).sum();
            have = mixMiss <= allMiss ? mix : all;
        }
        String key = fill() ? "*" : item;
        // Een shulker als materiaal past niet in een shulker (dat staat Minecraft niet toe): los in de kist met jouw label.
        // De kist voor losse shulkers is vol (27-12: 22 van 48 white_shulker_box, daarna 3 keer geen voortgang bij een volle kist): een andere kiezen.
        if (fill() && item.endsWith("shulker_box") && outChest.containsKey(item)) {
            var q = outChest.get(item); var ch = memory.chestAt(dim, q.getX(), q.getY(), q.getZ());
            if (Skills.Chest.seenFull(q) || ch != null && freeSlots(c, q, ch) <= 0) { outChest.remove(item); Log.d("GATHER", item + ": kist " + q.toShortString() + " is vol, ik kies een andere"); }
        }
        if (fill() && item.endsWith("shulker_box") && !outChest.containsKey(item)) {
            var loose = looseChest(c);
            if (loose != null) { outChest.put(item, loose); Log.d("GATHER", item + " past niet in een shulker: los in de kist op " + loose.toShortString()); }
            else if (!lastPass) {
                // Nog geen kist om hem los in te leggen: achteraan, dan staat de doelkist er wel. Nooit in een shulker proberen.
                Log.d("GATHER", item + ": nog geen kist om hem los in te leggen, later");
                if (!revisit.contains(item)) revisit.add(item); idx++; return Skills.Status.BUSY;
            } else { missing.put(item, rest); problems.add(item.replace("minecraft:", "") + ": geen kist om hem los in te leggen"); idx++; return Skills.Status.BUSY; }
        }
        if (outChest.containsKey(item) && item.endsWith("shulker_box")) key = item;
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
        int n = rest, hoog = rest; Crafting.Result plan = null;
        while (n > 0) {
            plan = planFor(c, item, n, needChest, have);
            if (plan.missing().isEmpty() && past(c, plan, item, n, free, needShulker)) break;
            hoog = n; n = plan.missing().isEmpty() ? n / 2 : n - Math.max(1, n / 4);
        }
        // Halveren schiet door (21.302 smooth stone werd 665 per keer, terwijl er ruim 1.700 in de tas passen): opzoeken hoeveel er echt past.
        for (int i = 0, top = Math.min(hoog, n + 27 * stackSize(item)); i < 6 && n > 0 && top - n > Math.max(1, n / 16); i++) {
            int m = (n + top) / 2; var pm = planFor(c, item, m, needChest, have);
            if (pm.missing().isEmpty() && past(c, pm, item, m, free, needShulker)) { n = m; plan = pm; } else top = m;
        }
        // Past alleen een klein deel omdat er iets ontbreekt dat ik zelf kan halen (hout voor sticks): eerst dat halen, dan de
        // rest in één keer (gezien 25-12: item frames per stuk, met voor elke frame een netherreis voor 1 leather).
        // De tas zit vol met het item zelf: eerst dat inpakken, anders volgen er ritten van 64 (30-12: 1117 van 6003 cobblestone bij me, ruimte 64).
        int alBij = Math.min(rest, Skills.count(c, Skills.item(item))); boolean inpakken = false;
        if (volMetZelf(alBij, free) && free >= (needShulker ? 2 : 1)) {
            var eigen = planFor(c, item, alBij, needChest, have);
            if (eigen.missing().isEmpty()) { inpakken = true; n = alBij; plan = eigen; Log.d("GATHER", "tas vol met " + item + ": eerst " + n + " inpakken (vrij " + free + ")"); }
        }
        // Tussendoor-werk: nooit iets verzamelen, en niet meer dan er in de shulker past (de tas moet straks leeg zijn voor de smelter).
        if (bij >= 0) {
            if (shulkers) { int vol = 27 * stackSize(item), in = out == null ? 0 : delivered.getOrDefault(item, 0) % vol; if (n > vol - in) { n = vol - in; plan = planFor(c, item, n, needChest, have); } }
            if (n <= 0 || plan == null || !plan.missing().isEmpty()) { bijFout.add(item); return Skills.Status.BUSY; }
        }
        int fitN = n; var fitPlan = plan;
        // Niet stapelbaar (lava buckets): dan toch eerst wegleggen wat er is, anders blijft de tas vol (27-12: 17 buckets bij me, 2 vrij).
        if (!inpakken && bij < 0 && !(free < 8 && n >= 128) && n > 0 && n < rest && n <= Math.max(1, rest / 2) && stackSize(item) > 1) {
            var full = planFor(c, item, rest, needChest, have);
            if (!full.missing().isEmpty() && toObtain(full, obtainTries.keySet()).keySet().stream().anyMatch(k -> obtainTries.getOrDefault(k, 0) == 0)) {
                Log.d("GATHER", "item " + item + ": portie " + n + " van " + rest + " is te klein, eerst zelf halen: " + Log.items(full.missing()));
                n = 0;
            }
        }
        portion:
        if (n <= 0 || plan == null) {
            // Bookshelves mag hij kopen bij de librarians (timon 26-12: "Je mag traden voor book shelfs en books"); dat is veel sneller
            // dan sugar cane en leather zoeken. Alleen als er iets ontbreekt; eerst emeralds uit een kist als ik er te weinig heb.
            if (item.equals("minecraft:bookshelf") && obtainTries.getOrDefault("trade:bookshelf", 0) < 2) {
                BlockPos hall0 = null;
                for (var pe : memory.places().entrySet()) { String nm = pe.getKey().toLowerCase(Locale.ROOT); if (pe.getValue().dim().equals(dim) && (nm.contains("villager") || nm.contains("trading") || nm.contains("handel") || nm.contains("librarian"))) { hall0 = new BlockPos(pe.getValue().x(), pe.getValue().y(), pe.getValue().z()); break; } }
                if (hall0 != null) {
                    obtainTries.merge("trade:bookshelf", 1, Integer::sum);
                    int em0 = Skills.count(c, Skills.item("minecraft:emerald")), need0 = rest * 9;
                    say.accept("Voor " + rest + " bookshelves koop ik ze bij de librarians.");
                    Log.d("GATHER", "bookshelf: " + rest + " kopen (emeralds bij me " + em0 + ")");
                    var trade0 = Stations.Trade.item("minecraft:bookshelf", rest, hall0);
                    var fetchEm0 = em0 < need0 && Stations.Strip.fetchN != null ? Stations.Strip.fetchN.apply("emerald", need0 - em0 + 4) : null;
                    batch = fetchEm0 != null ? new Skills.Seq(List.of(new Skills.Optional(fetchEm0, "Emeralds voor bookshelves"), trade0)) : trade0; batchItem = null; fetching = false;
                    return Skills.Status.BUSY;
                }
            }
            if (item.equals("minecraft:packed_ice") && rest >= 64 && zoekPacked(c)) return Skills.Status.BUSY;
            var p = Crafting.plan(Map.of(item, rest), have, item.matches("minecraft:(dispenser|bow|crossbow)") ? noWebString(noBambooSticks(recipes, Map.of())) : noBambooSticks(recipes, Map.of()));
            // Wat niet in je kisten ligt en niet te maken is, maar wel zelf te halen: hout hakken, steen afgraven.
            var get = new ArrayList<Skills.Task>(); var bases = baseSpots();
            int room = Math.max(1, free - 2) * 64;
            // Eerst ruimte maken, dan pas zelf halen (gezien 24-12: "zelf halen: 5x spruce_log" met een volle inventory, en
            // "oak_planks kwam niet in mijn inventaris" tientallen keren bij de hoppers).
            if (clearsOud(item)) { clearsFor = item; clears = 0; } // drie keer per item, niet per opdracht
            if (free < 4 && clearInv != null && clears < 3) {
                clears++; clearsT = System.currentTimeMillis();
                say.accept("Mijn inventaris is bijna vol. Eerst leg ik wat ik hiervoor niet nodig heb in een kist.");
                Log.d("GATHER", "inventaris bijna vol voor zelf halen bij " + item + " (vrij " + free + "): wegleggen");
                // De tweede keer ook steen weggooien, ook als de lijst er wat van nodig heeft (gezien 26-12: 105 cobblestone, 79 cobbled
                // deepslate en 22 tuff bij me, en de jukeboxes overgeslagen met "past niet").
                java.util.function.Predicate<net.minecraft.world.item.ItemStack> stone = st -> !wants(Workbench.id(st)) && Resources.Dig.stone(st);
                batch = clears >= 2 ? new Skills.Seq(List.of(new Skills.Optional(clearInv.get(), "Wegleggen"), roomFor(item, p), new Skills.Optional(new Resources.Toss(Math.max(6, 12 - free), stone), "Steen weggooien"))) : clearInv.get(); batchItem = null; fetching = false;
                return Skills.Status.BUSY;
            }
            // Zelf halen mag (instelling), of alleen binnen je MiniHUD-box als die er is (timon 23-12: "mag in de minihud
            // select box in de overworld hakken").
            var box = dim.equals("minecraft:overworld") ? ClientMods.minihudBoxes().stream().findFirst().orElse(null) : null;
            boolean mayObtain = AiSpeler.digAllowed() || box != null;
            for (var m : toObtain(p, obtainTries.keySet()).entrySet()) {
                // Bamboo nooit zelf halen, behalve als het zelf op de lijst staat: jungles zijn hier 2000+ blokken weg (gezien 25-12:
                // 374 bamboo voor sticks, terwijl oak logs dichtbij stonden).
                if (m.getKey().equals("minecraft:bamboo") && items.stream().noneMatch(en0 -> en0.getKey().contains("bamboo"))) continue;
                if (stockOnly) continue;
                if (!mayObtain && !Resources.deep(m.getKey())) continue; // diamonds en lapis: ver van de base, dat mag altijd
                int tries = obtainTries.getOrDefault(m.getKey(), 0);
                if (tries >= 1 || room <= 0) continue; // niets gevonden: nog eens zoeken op dezelfde plek helpt niet
                // Een vol bucket stapelt niet: een vak is er dan één, geen 64 (29-12: "448 water buckets in één keer" met 7 vrije vakken).
                int per = stackSize(m.getKey()), fitsNow = Math.max(1, room / 64 * per);
                int amount = Math.min(m.getValue(), fitsNow); int nodig = m.getValue();
                // Uit de nether (quartz): in één reis voor alle items die het nog nodig hebben, niet per item (gezien: een
                // netherreis voor 36 quartz voor alleen de smooth quartz slabs, terwijl er ~880 nodig waren).
                var nb = Resources.blockFor(m.getKey());
                // Ook in de overworld (sand, dirt): één keer erheen voor de hele lijst.
                if (nb != null) {
                    var remain = new LinkedHashMap<String, Integer>();
                    for (var en : items) { int r = en.getValue() - delivered.getOrDefault(en.getKey(), 0); if (r > 0) remain.merge(en.getKey(), r, Integer::sum); }
                    var all = Crafting.plan(remain, have, noBambooSticks(recipes, Map.of()));
                    // Dezelfde sleutels als toObtain (quartz, niet nether_quartz_ore; ice, niet packed_ice): anders was het
                    // totaal 0 en vloog hij voor 9 quartz, waarna obtainTries de tweede reis (368 observers) blokkeerde.
                    int tot = totalFor(all, m.getKey());
                    // Hout: alle soorten logs in het plan samen in één keer (gezien 25-12: drie houttochten, 16, 23 en 5, terwijl het
                    // plan al 20 oak en 24 dark oak noemde; elke soort log is goed voor planks en sticks).
                    if (m.getKey().endsWith("_log")) { int logs = 0; for (var en1 : toObtain(all).entrySet()) if (en1.getKey().endsWith("_log") && !en1.getKey().contains("stripped")) logs += en1.getValue(); tot = Math.max(tot, logs); }
                    Log.d("GATHER", "totaal zelf halen " + m.getKey() + ": " + tot + " (dit item " + m.getValue() + ", ruimte " + room + ")");
                    nodig = Math.max(nodig, tot);
                    // Eerst de tas leeg als de rit anders te klein wordt (2-1: 96 clay balls per rit, met 5 shulkers, 4 diamond pickaxes en 111 cobblestone bij me).
                    boolean thuis = dim.equals("minecraft:overworld") && base != null && c.player.blockPosition().distSqr(base) < 96 * 96;
                    if (thuis && nodig > fitsNow && free < 26 && clearInv != null && kanWeg != null && !(leegVoor.equals(item) && System.currentTimeMillis() - leegT < 600_000) && kanWeg.getAsInt() >= 2) {
                        leegT = System.currentTimeMillis(); leegVoor = item;
                        Log.d("GATHER", "voor een grote haalrit (" + nodig + "x " + m.getKey() + ", vrij " + free + "): eerst " + kanWeg.getAsInt() + " stapels wegleggen");
                        batch = new Skills.Optional(clearInv.get(), "Tas legen voor de reis"); batchItem = null; fetching = false; return Skills.Status.BUSY;
                    }
                    boolean nether = Resources.NETHER.contains(nb), compact = m.getKey().equals("minecraft:ice") && wants("minecraft:packed_ice");
                    if (!nether && per >= 16 && !compact && legeShulkers != null && thuis && !shulkersItem.equals(item + m.getKey())) {
                        int mee = shulkersMee(nodig, free - 2, per, legeBijMe(c));
                        if (mee > 0) {
                            shulkersItem = item + m.getKey(); var ls = legeShulkers.apply(mee);
                            if (ls != null) { Log.d("GATHER", "lege shulkers mee voor " + nodig + "x " + m.getKey() + ": " + mee); batch = new Skills.Optional(ls, "Lege shulkers meenemen"); batchItem = null; fetching = false; return Skills.Status.BUSY; }
                        }
                    }
                    if (!nether && !Resources.DEEP.contains(nb)) fitsNow = Math.max(fitsNow, ritRuimte(room / 64, per, legeBijMe(c), compact));
                    if (tot > amount) { amount = Math.min(tot, fitsNow); Log.d("GATHER", "zelf halen: " + amount + "x " + m.getKey() + " in één keer (voor alle items samen " + tot + ")"); }
                }
                // Silk Touch nodig (ice, grass) en geen bij me: eerst een Silk Touch tool uit een kist halen (gezien: "ik mis 9x
                // ice" terwijl de pickaxe in een kist bij de base lag).
                var nbk = Resources.blockFor(m.getKey());
                if (nbk != null && !Resources.hasPickaxe() && Resources.pickaxe != null && pickaxes++ < 2) {
                    var mk = Resources.pickaxe.get();
                    if (mk != null) { Log.d("GATHER", "geen pickaxe die ik mag gebruiken: ik maak een iron pickaxe"); say.accept("Ik heb geen pickaxe die ik mag gebruiken, dus ik maak eerst een iron pickaxe."); get.add(new Skills.Optional(mk, "Iron pickaxe maken")); continue; }
                }
                // Clay, sand, gravel en dirt: eerst een shovel (zie Resources.noShovel). Lukt het niet, dan gaat hij toch graven.
                if (nbk != null && System.currentTimeMillis() - shovelT > 600_000 && Resources.noShovel(c, nbk)) {
                    int ns = Resources.shovels(amount / Resources.per(m.getKey()));
                    var ms = ns > 0 ? Resources.makeShovels(ns, false) : null;
                    if (ms != null) { shovelT = schepT = System.currentTimeMillis(); Log.d("GEREEDSCHAP", "geen shovel voor " + nbk + ": ik maak er eerst " + ns); get.add(new Skills.Optional(ms, "Shovel maken")); }
                }
                if (nbk != null && Resources.needsSilk(m.getKey()) && !Resources.hasSilk()) {
                    var sb = silkChest(c);
                    if (sb != null && silkFetches++ < 2) {
                        Log.d("GATHER", "Silk Touch nodig voor " + m.getKey() + ": eerst de pickaxe uit de kist bij " + sb.toShortString());
                        say.accept("Voor " + m.getKey().replace("minecraft:", "") + " heb ik Silk Touch nodig: ik pak de pickaxe uit de kist.");
                        get.add(new Skills.Chest(sb, true, Skills::lendSilk, 1, "Silk Touch pickaxe pakken").enchantedToo());
                        silkFrom = sb;
                        continue;
                    }
                    if (sb == null) say.accept("Voor " + m.getKey().replace("minecraft:", "") + " mis ik een Silk Touch pickaxe (niet bij me en in geen kist die ik ken).");
                }
                var t = Resources.obtain(m.getKey(), amount, bases, AiSpeler.digAllowed() ? null : box);
                if (t == null) continue;
                obtainTries.merge(m.getKey(), 1, Integer::sum);
                room -= amount * (64 / Math.max(1, per)); get.add(t);
                Log.d("GATHER", "zelf halen voor " + item + ": " + amount + "x " + m.getKey() + " (poging " + (tries + 1) + ")");
            }
            // Geen string voor de bows van een dispenser: bows kopen bij de fletcher (er is geen spider farm).
            // Wheat (bv. voor hay bales en targets) en geen voorraad: zelf verbouwen (timon 26-12: "ik heb geen farms ervoor").
            if ((p.missing().containsKey("minecraft:wheat") || item.equals("minecraft:wheat")) && obtainTries.getOrDefault("minecraft:wheat", 0) < 2 && Resources.supply != null) {
                obtainTries.merge("minecraft:wheat", 1, Integer::sum);
                int nW = item.equals("minecraft:wheat") ? rest : p.missing().get("minecraft:wheat");
                say.accept("Ik heb geen " + nW + " wheat. Die verbouw ik zelf, met seeds en bone meal.");
                Log.d("GATHER", "wheat verbouwen: " + nW);
                var l = new ArrayList<Skills.Task>();
                if (Skills.count(c, st -> Workbench.id(st).endsWith("_hoe")) == 0) l.add(new Skills.Optional(Resources.supply.apply("stone_hoe", 2), "Hoe maken"));
                if (Skills.count(c, Skills.item("minecraft:wheat_seeds")) < 9 && Stations.Strip.fetchN != null) l.add(new Skills.Optional(Stations.Strip.fetchN.apply("wheat_seeds", 32), "Wheat seeds halen"));
                if (Skills.count(c, Skills.item("minecraft:bone_meal")) < 27) l.add(new Skills.Optional(Resources.supply.apply("bone_meal", WheatPlot.meer(nW)), "Bone meal maken"));
                l.add(new WheatPlot(nW));
                batch = new Skills.Seq(l); batchItem = null; fetching = false; return Skills.Status.BUSY;
            }
            if (item.equals("minecraft:dispenser") && (p.missing().containsKey("minecraft:string") || p.missing().containsKey("minecraft:bow")) && obtainTries.getOrDefault("minecraft:bow", 0) < 2) {
                BlockPos hall = null;
                for (var pe : memory.places().entrySet()) { String nm = pe.getKey().toLowerCase(Locale.ROOT); if (pe.getValue().dim().equals(dim) && (nm.contains("villager") || nm.contains("trading") || nm.contains("handel") || nm.contains("librarian"))) { hall = new BlockPos(pe.getValue().x(), pe.getValue().y(), pe.getValue().z()); break; } }
                int bows = Math.max(1, rest - Skills.count(c, st -> st.is(net.minecraft.world.item.Items.BOW) && !st.isEnchanted())); // mijn eigen (betoverde) bow telt niet
                int em = Skills.count(c, Skills.item("minecraft:emerald"));
                if (hall != null) {
                    obtainTries.merge("minecraft:bow", 1, Integer::sum);
                    say.accept("Voor " + rest + " dispensers koop ik " + bows + " bows bij de villagers.");
                    var trade = Stations.Trade.item("minecraft:bow", bows, hall);
                    // Geen emeralds bij me (gezien 25-12: op aan Mending, en toen de dispensers stil overgeslagen): eerst uit een kist.
                    var fetchEm = em < bows * 2 && Stations.Strip.fetchN != null ? Stations.Strip.fetchN.apply("emerald", bows * 2 - em + 2) : null;
                    // Nog te weinig emeralds (26-12: geen kist met emeralds): zelf verdienen met iron bij de villagers (timon 25-12:
                    // "pak iron voor traden"), zoals MendTools dat doet.
                    final var hall0 = hall; final int needEm = bows * 2;
                    var earn = new Skills.Later("emeralds verdienen", () -> {
                        var mc = Minecraft.getInstance(); int shortEm = needEm - Skills.count(mc, Skills.item("minecraft:emerald"));
                        if (shortEm <= 0) return new Skills.Wait(0);
                        Log.d("GATHER", "nog " + shortEm + " emeralds tekort voor bows: ik verkoop iron aan de villagers");
                        say.accept("Ik mis " + shortEm + " emeralds. Die verdien ik met iron bij de villagers.");
                        var l = new ArrayList<Skills.Task>();
                        int iron = shortEm * 4 + 8 - Skills.count(mc, Skills.item("minecraft:iron_ingot"));
                        // Via de gewone weg (kist, of craften uit iron blocks, ook in shulkers; timon 25-12: "craft iron block in ingots").
                        if (iron > 0 && Resources.supply != null) l.add(new Skills.Optional(Resources.supply.apply("iron_ingot", iron), "Iron voor emeralds"));
                        else if (iron > 0 && Stations.Strip.fetchN != null) l.add(new Skills.Optional(Stations.Strip.fetchN.apply("iron_ingot", iron), "Iron voor emeralds"));
                        l.add(new Skills.Later("genoeg iron?", () -> Skills.count(Minecraft.getInstance(), Skills.item("minecraft:iron_ingot")) >= 4 ? new Skills.Wait(0) : new Skills.Fail("Geen iron om emeralds mee te verdienen.")));
                        l.add(new Skills.Optional(new Stations.Sell("minecraft:iron_ingot", shortEm, hall0), "Iron verkopen"));
                        return new Skills.Seq(l); });
                    var pre = new ArrayList<Skills.Task>();
                    if (fetchEm != null) pre.add(new Skills.Optional(fetchEm, "Emeralds voor bows"));
                    pre.add(new Skills.Optional(earn, "Emeralds verdienen")); pre.add(trade);
                    batch = new Skills.Seq(pre); batchItem = null; fetching = false;
                    return Skills.Status.BUSY;
                }
                Log.d("GATHER", "bows nodig maar ik ken geen villagers (zeg \"onthoud villagers\" bij de hall)");
            }
            if (!get.isEmpty() && foodAlong != null && dim.equals("minecraft:overworld") && base != null && c.player.blockPosition().distSqr(base) < 96 * 96) {
                var t = foodAlong.get(); if (t != null) { Log.d("GATHER", "te weinig eten bij me: eerst bijvullen"); get.addFirst(new Skills.Optional(t, "Eten meenemen")); }
            }
            if (!get.isEmpty() && (!stashed || System.currentTimeMillis() - stashT > 10 * 60_000 && spares(c).size() >= 3) && stashTools != null && dim.equals("minecraft:overworld") && base != null && c.player.blockPosition().distSqr(base) < 96 * 96) {
                stashed = true; stashT = System.currentTimeMillis(); var t = stashTools.get();
                if (t != null) { Log.d("GATHER", "dubbel gereedschap wegleggen voor de reis"); get.addFirst(new Skills.Optional(t, "Dubbel gereedschap wegleggen")); }
            }
            if (!get.isEmpty()) {
                say.accept("Voor " + item.replace("minecraft:", "") + " mis ik " + Log.items(p.missing()) + ". Dat ga ik zelf halen.");
                batch = new Skills.Seq(get); obtainBefore = invTotal(c); batchItem = null; fetching = false;
                obtainCounts.clear(); for (var k : obtainTries.keySet()) obtainCounts.put(k, draag(c, k));
                return Skills.Status.BUSY;
            }
            if (fitN > 0 && fitPlan != null && fitPlan.missing().isEmpty()) { n = fitN; plan = fitPlan; break portion; } // niets te halen: dan toch de kleine portie
            // Geen plek in mijn inventaris: eerst wegleggen wat niet voor deze opdracht is (in een opslagkist).
            // Per item opnieuw tellen (gezien 25-12: na drie keer eerder op de dag "past niet" met 9 vrije vakken).
            if (clearsOud(item)) { clearsFor = item; clears = 0; }
            if (p.missing().isEmpty() && clearInv != null && clears < 3) {
                clears++; clearsT = System.currentTimeMillis();
                say.accept("Mijn inventaris is te vol. Eerst leg ik wat ik hiervoor niet nodig heb in een kist.");
                Log.d("GATHER", "inventaris vol bij " + item + " (vrij " + free + "): wegleggen");
                // Legt dat niets weg (alles lijkt nodig), dan de tweede keer ook puin en rommel weggooien (gezien 25-12: twee keer
                // "wegleggen" in 0,1 s, daarna dispensers overgeslagen).
                java.util.function.Predicate<net.minecraft.world.item.ItemStack> junk = st -> !wants(Workbench.id(st)) && (Resources.Dig.stone(st) || st.is(net.minecraft.world.item.Items.ROTTEN_FLESH) || st.is(net.minecraft.world.item.Items.DIRT) || st.is(net.minecraft.world.item.Items.GRAVEL) || st.is(net.minecraft.world.item.Items.NETHERRACK));
                batch = clears >= 2 ? new Skills.Seq(List.of(new Skills.Optional(clearInv.get(), "Wegleggen"), roomFor(item, p), new Skills.Optional(new Resources.Toss(free + 9, junk), "Puin weggooien"))) : clearInv.get(); batchItem = null; fetching = false;
                return Skills.Status.BUSY;
            }
            String why = p.missing().isEmpty() ? "past niet in mijn inventaris" : "ik mis " + String.join(", ", p.missing().entrySet().stream().map(m -> m.getValue() + "x " + m.getKey().replace("minecraft:", "")).toList());
            FAILED.put(item, System.currentTimeMillis()); missing.put(item, rest);
            problems.add(item.replace("minecraft:", "") + ": " + why);
            Log.d("GATHER", "item " + item + " overgeslagen, nog " + rest + " nodig: " + why);
            say.accept("Van " + item.replace("minecraft:", "") + " heb ik er " + delivered.getOrDefault(item, 0) + " van " + want(item) + " weggelegd. De rest lukt niet: " + why + ". Ik ga door met het volgende item.");
            idx++; return Skills.Status.BUSY;
        }
        // 1. Ophalen wat nog niet in de inventaris zit (kisten, shulkers in kisten, een shulker om te vullen).
        var inv = inventory(c);
        var tasks = new ArrayList<Skills.Task>();
        var raw = new LinkedHashMap<>(plan.raw());
        var mach = machine(c);
        if (mach != null) for (var st : plan.steps())
            if (st.recipe().kind().equals(Recipes.SMELT) && mach.smelts(st.chosen().getFirst())) {
                String i = st.chosen().getFirst();
                // Marge voor de smelter, alleen als die er is (uit de kisten).
                int extra = Math.min(Stations.margin(st.crafts()), Math.max(0, have.getOrDefault(i, 0) - raw.getOrDefault(i, 0)));
                if (extra > 0) raw.merge(i, extra, Integer::sum);
            }
        Log.d("GATHER", "item " + item + ": nog " + rest + ", portie " + n + " → grondstoffen " + Log.items(raw) + " | stappen "
            + String.join(", ", plan.steps().stream().map(st -> st.crafts() + "x " + st.recipe().kind() + " " + st.recipe().result().replace("minecraft:", "")).toList())
            + " | in inventaris " + Log.items(inv.entrySet().stream().filter(x -> raw.containsKey(x.getKey())).collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue))));
        fetchFrom.clear();
        for (var r : raw.entrySet()) {
            int need = r.getValue() - inv.getOrDefault(r.getKey(), 0);
            if (need > 0) fetch(c, r.getKey(), need, tasks);
        }
        if (needShulker && !hasUsableShulker(c)) {
            var from = memory.chests().stream().filter(ch -> (label.isEmpty() ? emptySource(ch) : source(ch))
                    && ch.items().entrySet().stream().anyMatch(en -> (label.isEmpty() ? en.getKey().equals("shulker:leeg") : en.getKey().startsWith("shulker#") && Memory.labelIn(en.getKey().substring(8), label)) && en.getValue() > 0))
                .min(Comparator.comparingDouble(ch -> c.player.blockPosition().distSqr(new BlockPos(ch.x(), ch.y(), ch.z())))).orElse(null);
            // Ze liggen er wel, maar die kist ging een keer niet open (test 2-1: de hele lijst stopte met 4 lege shulkers op 10 blokken): nog een keer proberen.
            if (from == null && label.isEmpty() && System.currentTimeMillis() - opnieuwT > 600_000) {
                opnieuwT = System.currentTimeMillis(); int weer = 0;
                for (var ch : memory.chests()) { var q = new BlockPos(ch.x(), ch.y(), ch.z()); if (ch.dim().equals(dim) && ch.items().getOrDefault("shulker:leeg", 0) > 0 && Skills.Open.FAILS.getOrDefault(q, 0) < 6 && Skills.Open.UNREACHABLE.remove(q)) { if (emptySource(ch)) weer++; else Skills.Open.UNREACHABLE.add(q); } }
                if (weer > 0) { Log.d("GATHER", weer + " kisten met lege shulkers gingen eerder niet open: nog een keer proberen"); return Skills.Status.BUSY; }
            }
            if (from == null && label.isEmpty() && shulkerCrafts < 200 && shulkerCraftFails < 4) {
                // Geen lege shulker meer: maken als dat kan (shulker shells en een kist).
                // Eerst uit de grot en naar huis: daar liggen de shells (1-1: in een grot geen route naar die kisten, en de hele lijst stopte).
                if (base != null && dim.equals("minecraft:overworld") && !shulkerThuis && (DigOut.deep(c) || base.distSqr(c.player.blockPosition()) > 64 * 64)) {
                    shulkerThuis = true; Log.d("GATHER", "geen lege shulker meer: eerst naar huis om er te maken"); var weg = new ArrayList<Skills.Task>();
                    if (DigOut.deep(c)) weg.add(new Skills.Optional(DigOut.toSurface(), "Uit de grot"));
                    weg.add(new Skills.Optional(Skills.travel(c, base, "terug naar de base"), "Naar huis")); batch = new Skills.Seq(weg); batchItem = null; fetching = false; return Skills.Status.BUSY;
                }
                shulkerThuis = false;
                infra = true;
                var noBoxes = new HashMap<>(available(c, false)); noBoxes.keySet().removeIf(k -> k.endsWith("shulker_box"));
                // Met genoeg plek meteen een paar op voorraad, na een mislukte keer gewoon een.
                int stuks = shulkerCraftFails == 0 && Skills.free(c) >= 10 ? 4 : 1;
                // Ook een crafting table als er hier geen staat en ik er geen bij me heb (gezien in de test: 4 keer mislukt en gestopt).
                var doel = new LinkedHashMap<String, Integer>(); doel.put("minecraft:shulker_box", stuks);
                if (Workbench.Craft.findTable(c, 24) == null && Skills.count(c, Skills.item("crafting_table")) == 0) doel.put("minecraft:crafting_table", 1);
                var sp = Crafting.plan(doel, noBoxes, recipes);
                if (stuks > 1 && !sp.missing().isEmpty()) { doel.put("minecraft:shulker_box", 1); sp = Crafting.plan(doel, noBoxes, recipes); }
                infra = false;
                var wood = sp.missing().isEmpty() ? null : woodFor(c, sp.missing());
                if (wood != null) { batch = wood; batchItem = null; fetching = false; return Skills.Status.BUSY; }
                if (sp.missing().isEmpty() && !sp.steps().isEmpty()) {
                    infra = true;
                    shulkerCrafts++;
                    Log.d("GATHER", "geen lege shulker meer: ik craft er een");
                    say.accept("Ik heb geen lege shulkerbox meer, dus ik maak er een.");
                    var inv2 = inventory(c);
                    for (var r : sp.raw().entrySet()) { int nd = r.getValue() - inv2.getOrDefault(r.getKey(), 0); if (nd > 0) fetch(c, r.getKey(), nd, tasks); }
                    infra = false;
                    for (var st : sp.steps()) tasks.add(Stations.step(st));
                    batch = new Skills.Seq(tasks); batchItem = null; fetching = false; craftingShulker = true;
                    return Skills.Status.BUSY;
                }
            }
            if (from == null && label.isEmpty() && shulkerFail != null && shulkerCraftFails < 4) {
                // Eén mislukte poging (bv. een portaal dat niet werkte) stopt niet de hele opdracht: dit item later nog eens.
                Log.d("GATHER", "shulker maken mislukte (" + shulkerFail + "), " + item + " schuift naar achteren");
                shulkerFail = null; FAILED.put(item, System.currentTimeMillis());
                if (!revisit.contains(item)) revisit.add(item);
                idx++; return Skills.Status.BUSY;
            }
            if (from == null && label.isEmpty() && shulkerFail != null) return stop("ik kon geen nieuwe shulkerbox maken: " + shulkerFail.replaceAll("[.]$", ""));
            if (from == null) return stop(label.isEmpty() ? "geen lege shulkerbox meer (niet bij me en niet in een kist die ik ken, en ik kan er geen maken). Er moet nog ongeveer "
                    + shulkersNeeded() + " shulker" + (shulkersNeeded() == 1 ? "" : "s") + " vol"
                : "geen shulker \"" + label + "\" met ruimte (niet neergezet, niet bij me en niet in een kist die ik ken)");
            tasks.add(new Skills.Chest(new BlockPos(from.x(), from.y(), from.z()), true, label.isEmpty() ? st -> usable(st) && mayFill(from, st) : this::usable, 1, label.isEmpty() ? "Lege shulkerbox ophalen" : "Shulker \"" + label + "\" ophalen"));
            pendingOrigin = new BlockPos(from.x(), from.y(), from.z()); // na het vullen terug in deze kist
        }
        if (!tasks.isEmpty()) {
            batch = new Skills.Seq(tasks); batchItem = item; fetching = true; invBefore = invTotal(c);
            return Skills.Status.BUSY;
        }
        // 2. Alles is er: craften / smelten / zagen, dan wegleggen.
        for (var st : plan.steps())
            tasks.add(mach != null && st.recipe().kind().equals(Recipes.SMELT) && mach.smelts(st.chosen().getFirst()) && !Stations.MachineSmelt.slow(mach, st.chosen().getFirst()) ? new Stations.MachineSmelt(st, mach) : Stations.step(st));
        if (out == null) {
            // Ver van het beginpunt (de wereld daar is dan niet geladen bij mij): eerst terug, dan een plek kiezen.
            if (base.distSqr(c.player.blockPosition()) > 40 * 40) {
                batch = new Skills.Go(base, "het beginpunt"); batchItem = null; fetching = false;
                return Skills.Status.BUSY;
            }
            if (!shulkers && !OwnChests.mayAdd(1)) return stop("ik zette vandaag al " + OwnChests.DAG + " chests bij, meer doe ik niet");
            out = spot(c);
            if (out == null) return stop("geen plek meer voor een nieuwe " + (shulkers ? "shulkerbox" : "kist") + " bij " + base.toShortString());
            outChest.put(key, out); ours.add(out); placed.add(out.immutable()); final BlockPos fout = out;
            if (shulkers && pendingOrigin != null) { if (storeIn.isEmpty()) returnTo.put(out.immutable(), pendingOrigin); pendingOrigin = null; }
            tasks.add(new Skills.Go(out.offset(0, 0, -2), "het beginpunt"));
            tasks.add(shulkers ? new Skills.Later("shulkerbox neerzetten", () -> hasUsableShulker(Minecraft.getInstance()) ? new Skills.PlaceAt(fout, this::usable, label.isEmpty() ? "shulkerbox voor de materialen" : "shulker " + label)
                    : new Skills.Fail("Ik stop: ik vond geen " + (label.isEmpty() ? "lege shulkerbox" : "shulker \"" + label + "\" met ruimte") + "."))
                : new Skills.PlaceAt(out, Skills.item("chest"), "kist voor " + item.replace("minecraft:", "")));
        }
        tasks.add(new Deposit(item, out));
        batch = metSmelter(c, tasks); batchItem = item; fetching = false; deliveredBefore = delivered.getOrDefault(item, 0);
        return Skills.Status.BUSY;
    }
    /** Zo ver mag hij van de smelter af terwijl die bezig is (timon 25-12: "als hij spullen erin doet moet hij in de buurt blijven anders dan breken de dupers"). */
    private static final int BIJ = 64;
    /** Duurt het smelten lang en is er vlakbij ander werk, dan stopt deze reeks na het vullen; de rest volgt na dat werk (2-1: 47.000 items smelten is uren stilstaan). */
    private Skills.Seq metSmelter(Minecraft c, List<Skills.Task> tasks) {
        filling = null; smeltRest = List.of();
        for (int i = 0; i < tasks.size(); i++) if (tasks.get(i) instanceof Stations.MachineSmelt t && !t.collects()) {
            if (t.want() < 256 || bij >= 0 || bijZaak(c) < 0) continue;
            t.defer = true; filling = t; smeltRest = new ArrayList<>(tasks.subList(i + 1, tasks.size())); return new Skills.Seq(tasks.subList(0, i + 1));
        }
        return new Skills.Seq(tasks);
    }
    private int bijZaak(Minecraft c) { for (int i = 0; i < items.size(); i++) if (i != (smeltNa == null ? idx : smeltIdx) && kanBij(c, i)) return i; return -1; }
    /** Kan dit tijdens het smelten: alleen craften of zagen, met alles (ook een plek om het in te doen) binnen 64 blokken van de smelter. */
    private boolean kanBij(Minecraft c, int i) {
        String id = items.get(i).getKey(); int rest = items.get(i).getValue() - delivered.getOrDefault(id, 0); var mach = machine(c);
        if (rest <= 0 || mach == null || base == null || base.distSqr(mach.in()) > BIJ * BIJ || skip.contains(id) || missing.containsKey(id) || bijFout.contains(id) || id.endsWith("shulker_box") || Skills.free(c) < 12) return false;
        dichtbij = mach.in();
        try {
            if (shulkers && !outChest.containsKey(fill() ? "*" : id) && !hasUsableShulker(c) && memory.chests().stream().noneMatch(ch -> ch.items().getOrDefault("shulker:leeg", 0) > 0 && emptySource(ch))) return false;
            var p = planFor(c, id, Math.min(rest, 64), false, available(c, false));
            return p.missing().isEmpty() && p.steps().stream().allMatch(s -> s.recipe().kind().equals(Recipes.CRAFT) || s.recipe().kind().equals(Recipes.CUT));
        } finally { dichtbij = null; }
    }
    /** Alleen kisten hier vlakbij tellen mee (tijdens het smelten). */
    private BlockPos dichtbij;
    private boolean teVer(BlockPos p) { var d = dichtbij != null ? dichtbij : bij >= 0 && machine != null ? machine.in() : null; return d != null && d.distSqr(p) > BIJ * BIJ; }
    /** Bows nooit zelf maken: altijd ruilen bij de fletcher (timon 25-12: "als hij string nodig heeft voor bows moet hij gewoon traden"). */
    static Map<String, List<Crafting.Recipe>> noBow(Map<String, List<Crafting.Recipe>> recipes) {
        if (!recipes.containsKey("minecraft:bow")) return recipes;
        var copy = new HashMap<>(recipes); copy.put("minecraft:bow", List.of()); return copy;
    }
    /** Sticks niet van bamboo als er geen bamboo bij me of dichtbij ligt: bamboo groeit alleen in jungles, ver weg (gezien 25-12: 2100
     * blokken vliegen voor 156 bamboo, terwijl 10 oak logs genoeg waren). */
    static Map<String, List<Crafting.Recipe>> noBambooSticks(Map<String, List<Crafting.Recipe>> recipes, Map<String, Integer> have) {
        var l = recipes.get("minecraft:stick");
        if (l == null || have.getOrDefault("minecraft:bamboo", 0) >= 16) return recipes;
        var keep = l.stream().filter(r -> r.cells().stream().flatMap(List::stream).noneMatch(x -> x != null && x.contains("bamboo"))).toList();
        if (keep.isEmpty() || keep.size() == l.size()) return recipes;
        var copy = new HashMap<>(recipes); copy.put("minecraft:stick", keep); return copy;
    }
    static Map<String, List<Crafting.Recipe>> noWebString(Map<String, List<Crafting.Recipe>> recipes) {
        var l = recipes.get("minecraft:string");
        if (l == null || l.stream().noneMatch(r -> r.kind().equals(Recipes.STRIP))) return recipes;
        var copy = new HashMap<>(recipes); copy.put("minecraft:string", l.stream().filter(r -> !r.kind().equals(Recipes.STRIP)).toList());
        return copy;
    }
    /** Volgorde binnen "kan meteen": wat gesmolten moet worden eerst, dan draait de smelter terwijl hij de rest doet. */
    static int order(boolean failed, boolean easy, boolean smelts) { return failed ? 3 : !easy ? 2 : smelts ? 0 : 1; }
    /** Wat ik zelf ga halen als er iets ontbreekt: kan een tussenproduct zelf afgegraven worden (andesiet in plaats van
     * keien plus kwarts om het te craften), dan dat; anders de ontbrekende grondstoffen die te halen zijn. */
    static Map<String, Integer> toObtain(Crafting.Result p) { return toObtain(p, Set.of()); }
    /** Tried: tussenproducten die ik al probeerde af te graven. Lukte dat niet (gezien: "geen vrijliggend blue_ice"), dan de
     *  ontbrekende grondstof zelf (323 ice) in plaats van het tussenproduct opnieuw. */
    static Map<String, Integer> toObtain(Crafting.Result p, Set<String> tried) {
        var out = new LinkedHashMap<String, Integer>();
        if (p.missing().isEmpty()) return out;
        var steps = p.steps();
        for (int i = steps.size() - 1; i >= 0; i--) {
            var st = steps.get(i); String r = st.recipe().result();
            if (Resources.blockFor(r) != null && !Resources.log(r) && (!RARE.contains(r) || heel(r, st.crafts() * st.recipe().count())) && !tried.contains(r)) { out.put(r, st.crafts() * st.recipe().count()); return out; }
        }
        // Quartz al geprobeerd: niet nog een reis voor hetzelfde ore, maar dan met Silk Touch. Alleen als het blok zelf op de lijst staat.
        p.missing().forEach((k, v) -> { if (Resources.blockFor(k) != null && !(k.endsWith("nether_quartz_ore") && tried.contains("minecraft:quartz"))) out.put(k, v); });
        return out;
    }
    /** Hoeveel van dit item ik voor de hele lijst zelf moet halen: als ontbrekende grondstof of als tussenproduct dat ik
     * afgraaf. toObtain geeft maar één item terug (gezien: "totaal 0" voor moss_block en blue_ice). */
    /** Komt in de wereld te weinig vrijliggend voor om op te rekenen: altijd uit de grondstof craften. */
    // terracotta: gezien 24-12, 163 s zoekvlucht naar badlands voor cyan terracotta terwijl clay bij de base ligt.
    static final Set<String> RARE = Set.of("minecraft:blue_ice", "minecraft:packed_ice", "minecraft:terracotta");
    /** Packed ice heel hakken waar het volgens de seed gewoon aan de oppervlakte ligt (ice spikes, frozen peaks): 9 keer minder blokken dan ice. */
    static java.util.concurrent.CompletableFuture<Biomes.Spot> packed; private static long packedT;
    static boolean heel(String id, int n) {
        if (!id.equals("minecraft:packed_ice") || n < 64 || packed == null || !packed.isDone()) return false;
        try { return packed.getNow(null) != null; } catch (RuntimeException e) { return false; }
    }
    /** Nog aan het opzoeken of er packed ice in de wereld te vinden is: hooguit 15 s wachten. */
    private boolean zoekPacked(Minecraft c) {
        if (!wants("minecraft:packed_ice") || !dim.equals("minecraft:overworld") || !Biomes.ready()) return false;
        if (packed == null || packed.isDone() && System.currentTimeMillis() - packedT > 1_800_000) { var me = c.player.blockPosition(); packedT = System.currentTimeMillis(); packed = Biomes.find("packed_ice", false, me.getX(), me.getZ(), List.of()); }
        return !packed.isDone() && System.currentTimeMillis() - packedT < 15_000;
    }
    static int totalFor(Crafting.Result all, String key) {
        int n = all.missing().getOrDefault(key, 0);
        int made = 0;
        for (var st : all.steps()) if (st.recipe().result().equals(key)) made += st.crafts() * st.recipe().count();
        return Math.max(n, Math.max(made, toObtain(all).getOrDefault(key, 0)));
    }
    /** Neergezette doelshulker oppakken en terugleggen in de kist waar hij uit kwam. Is daar geen plek (volgens wat ik
     * van die kist weet), dan laat ik hem staan en zeg ik waar. */
    private Skills.Task putBack(Minecraft c, BlockPos at) {
        var origin = returnTo.remove(at);
        var rec = memory.shulkerAt(dim, at.getX(), at.getY(), at.getZ());
        String id = rec == null ? "" : rec.id();
        if (origin == null || !c.level.getBlockState(at).getBlock().getClass().getSimpleName().contains("ShulkerBox")) return new Skills.Wait(0);
        var ch = memory.chestAt(dim, origin.getX(), origin.getY(), origin.getZ());
        if (ch != null && freeSlots(c, origin, ch) <= 0) {
            say.accept("Shulker " + (id.isEmpty() ? "" : id + " ") + "laat ik staan op " + at.toShortString() + ": in de kist waar hij uit kwam (" + origin.toShortString() + ") is geen plek meer.");
            Log.d("GATHER", "shulker " + id + " niet teruggelegd, kist " + origin.toShortString() + " vol");
            return new Skills.Wait(0);
        }
        if (!id.isEmpty()) returned.add(id);
        Log.d("GATHER", "shulker " + id + " terug van " + at.toShortString() + " naar kist " + origin.toShortString());
        ours.remove(at);
        return new Skills.Seq(List.of(
            Skills.pickUpShulker(at, "Shulker " + id + " oppakken"),
            // Strikt: "Niets weggelegd" telt als mislukt (gezien 24-12: timons shulker met 90 wither roses bleef bij de bot, want
            // na het oprapen kende hij het label niet meer). Dan een shulker zonder ander label, met spullen erin.
            new Skills.Later("Shulker terug in de kist", () -> new Skills.Else(new Skills.Chest(origin, false,
                st -> Skills.shulker(st) && (id.isEmpty() || id.equals(Skills.shulkerLabel(st, memory))), 1, "Shulker " + id + " terug in de kist").strict(),
                () -> new Skills.Chest(origin, false, st -> Skills.shulker(st) && !empty(st) && (Skills.shulkerLabel(st, memory).isEmpty() || id.equals(Skills.shulkerLabel(st, memory))), 1, "Shulker " + id + " terug in de kist").strict()))));
    }
    /** Hoeveel shulkers de rest van de lijst nog ongeveer vult (27 vakken per shulker). */
    private int shulkersNeeded() {
        int slots = 0;
        for (int i = idx; i < items.size(); i++) {
            var e = items.get(i); if (skip.contains(e.getKey())) continue;
            int rest = Math.max(0, e.getValue() - delivered.getOrDefault(e.getKey(), 0));
            int st = stackSize(e.getKey()); slots += (rest + st - 1) / st;
        }
        return (slots + 26) / 27;
    }
    /** Gevulde shulker van deze opdracht oppakken en in de dichtstbijzijnde kist met het label storeIn met plek leggen;
     * is die vol, dan de volgende met hetzelfde label. Geen plek: laten staan en zeggen waar. */
    /** Een kist met jouw label (of anders een opslagkist) met plek, voor wat niet in een shulker mag. */
    /** De andere helft van dezelfde dubbele kist is vol: dan is deze het ook (27-12: na -2985 vol koos hij -2986, dezelfde kist). */
    private static boolean halfFull(Minecraft c, BlockPos q) {
        if (!World.has(c.level, q)) return false;
        var bs = c.level.getBlockState(q);
        if (!(bs.getBlock() instanceof net.minecraft.world.level.block.ChestBlock) || bs.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) == net.minecraft.world.level.block.state.properties.ChestType.SINGLE) return false;
        return Skills.Chest.seenFull(net.minecraft.world.level.block.ChestBlock.getConnectedBlockPos(q, bs));
    }
    private final Map<String, Integer> kistFouten = new HashMap<>();
    /** Ging het mis bij één kist (ging niet open, niet in het vizier, geen weg erheen)? Dan ligt het niet aan het item. */
    static boolean kistSchuld(String info) { return info != null && (info.contains("Kist ging niet open") || info.contains("niet in het vizier") || info.contains("Geen weg naar de kist")); }
    private BlockPos looseChest(Minecraft c) {
        BlockPos best = null; double bd = Double.MAX_VALUE; var me = c.player.blockPosition();
        String want = storeIn.isEmpty() ? "opslag" : storeIn;
        for (var ch : memory.chests()) {
            if (!ch.dim().equals(dim) || ch.type().endsWith("shulker_box")) continue;
            var q = new BlockPos(ch.x(), ch.y(), ch.z());
            if (ours.contains(q) || Skills.Chest.seenFull(q) || halfFull(c, q) || !Memory.labelIn(memory.label(dim, ch.x(), ch.y(), ch.z()), want)) continue;
            if (freeSlots(c, q, ch) - planned.getOrDefault(q, 0) <= 1) continue;
            double d = q.distSqr(me) + (Skills.Open.UNREACHABLE.contains(q) ? 1e12 : 0); // ging niet open: liever een andere met dit label
            if (d < bd) { bd = d; best = q; }
        }
        // Net zelf neergezet en nog niet geopend (gezien 25-12: kist test5 stond er al, maar was nog niet in het geheugen; de lege
        // shulker_box ging toen in een shulker, "gevraagd 2, geklikt 0", 6x).
        if (best == null && !storeIn.isEmpty()) for (var q : newChestSpots) if (World.id(c.level.getBlockState(q)).endsWith("chest") && planned.getOrDefault(q, 0) < 26) { best = q; break; }
        if (best == null && !storeIn.isEmpty() && base != null) best = labelChestWithRoom(c, base);
        return best;
    }
    /** Kist met het doellabel en nog plek, dichtst bij at. */
    private BlockPos labelChestWithRoom(Minecraft c, BlockPos at) {
        BlockPos best = null; double bd = Double.MAX_VALUE;
        for (var ch : memory.chests()) {
            if (!ch.dim().equals(dim)) continue;
            var q = new BlockPos(ch.x(), ch.y(), ch.z());
            if (ours.contains(q) || Skills.Chest.seenFull(q) || halfFull(c, q) || ch.type().endsWith("shulker_box") || !Memory.labelIn(memory.label(dim, ch.x(), ch.y(), ch.z()), storeIn)) continue;
            if (freeSlots(c, q, ch) - planned.getOrDefault(q, 0) <= 0) continue;
            double d = q.distSqr(at) + (Skills.Open.UNREACHABLE.contains(q) ? 1e12 : 0);
            if (d < bd) { bd = d; best = q; }
        }
        // Een kist met dit label die ik nog nooit opende (26-12: na elke ronde een nieuwe kist "deepslate", 3 stuks): leeg, dus plek.
        if (best == null) for (var xyz : memory.labelledAt(dim, storeIn)) {
            var q = new BlockPos(xyz[0], xyz[1], xyz[2]);
            if (memory.chestAt(dim, q.getX(), q.getY(), q.getZ()) != null || ours.contains(q) || planned.getOrDefault(q, 0) >= 26) continue;
            if (World.has(c.level, q) && !World.id(c.level.getBlockState(q)).endsWith("chest")) continue;
            double d = q.distSqr(at); if (d < bd) { bd = d; best = q; }
        }
        // Net zelf neergezet en nog niet geopend: die telt ook.
        for (var q : newChestSpots) if (best == null && (!World.has(c.level, q) || World.id(c.level.getBlockState(q)).endsWith("chest")) && planned.getOrDefault(q, 0) < 26) best = q; // van ver weg niet te zien: dan staat hij er nog
        return best;
    }
    private final List<BlockPos> newChestSpots = new ArrayList<>();
    /** Een enkele kist met het doellabel dubbel maken: een kist ernaast, met dezelfde kant naar voren. */
    private Skills.Task makeDouble(Minecraft c) {
        if (!OwnChests.mayAdd(1)) return null;
        for (var ch : memory.chests()) {
            if (!ch.dim().equals(dim) || !Memory.labelIn(memory.label(dim, ch.x(), ch.y(), ch.z()), storeIn)) continue;
            var p = new BlockPos(ch.x(), ch.y(), ch.z()); var st = c.level.getBlockState(p);
            if (!c.level.isLoaded(p) || !st.hasProperty(net.minecraft.world.level.block.ChestBlock.TYPE)) continue;
            if (st.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE) continue; // al dubbel: de volgende (27-12: na één dubbele kist werd de enkele ernaast nooit dubbel)
            var facing = st.getValue(net.minecraft.world.level.block.ChestBlock.FACING);
            for (var side : new net.minecraft.core.Direction[] { facing.getClockWise(), facing.getCounterClockWise() }) {
                var q = p.relative(side);
                if (!c.level.getBlockState(q).canBeReplaced() || !c.level.getBlockState(q).getFluidState().isEmpty()) continue;
                if (c.level.getBlockState(q.below()).getCollisionShape(c.level, q.below()).isEmpty()) continue;
                // Andere kist aan de andere kant van q: dan zou hij daaraan vastgroeien.
                var beyond = q.relative(side);
                if (c.level.getBlockEntity(beyond) != null) continue;
                var get = new ArrayList<Skills.Task>();
                if (Skills.count(c, Skills.item("chest")) == 0) fetch(c, "minecraft:chest", 1, get);
                if (Skills.count(c, Skills.item("chest")) == 0 && get.isEmpty()) {
                    // Geen kist te halen: er zelf een maken (27-12: hij wachtte tot er een in zijn tas zat).
                    var cp = Crafting.plan(Map.of("minecraft:chest", 1), available(c, false), recipes);
                    if (!cp.missing().isEmpty() || cp.steps().isEmpty()) { Log.d("GATHER", "geen kist om \"" + storeIn + "\" dubbel te maken"); return null; }
                    var inv = inventory(c);
                    for (var r : cp.raw().entrySet()) { int nd = r.getValue() - inv.getOrDefault(r.getKey(), 0); if (nd > 0) fetch(c, r.getKey(), nd, get); }
                    for (var st0 : cp.steps()) get.add(Stations.step(st0));
                }
                Log.d("GATHER", "kist \"" + storeIn + "\" op " + p.toShortString() + " dubbel maken: nieuwe kist op " + q.toShortString());
                say.accept("Ik maak de kist \"" + storeIn + "\" dubbel.");
                // Voor de kist staan (aan de voorkant), dan kijkt de nieuwe kist dezelfde kant op en groeien ze samen.
                // Mag ook een blok ernaast of zwevend (26-12: "geen pad naar voor de kist" terwijl hij er een blok vandaan stond; dan werd hij nooit dubbel).
                final var front = q.relative(facing, 2); final var qq = q; final var fc = facing;
                get.add(new Skills.Later("voor de kist", () -> {
                    var me0 = Minecraft.getInstance().player.blockPosition();
                    boolean inFront = me0.distSqr(front) <= 2 * 2 && Integer.signum(me0.get(fc.getAxis()) - qq.get(fc.getAxis())) == fc.getAxisDirection().getStep();
                    return inFront ? new Skills.Wait(0) : new Skills.Optional(new Skills.Walk(front, 1.6, "voor de kist"), "voor de kist");
                }));
                get.add(new Skills.PlaceAt(q, Skills.item("chest"), "tweede helft van \"" + storeIn + "\"").facing(facing)); // zelfde kant op, anders groeien ze niet samen
                final var pq = q; final var pp = p;
                get.add(new Skills.Later("", () -> {
                    var s2 = Minecraft.getInstance().level.getBlockState(pq);
                    boolean ok = s2.hasProperty(net.minecraft.world.level.block.ChestBlock.TYPE) && s2.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE;
                    Log.d("GATHER", "dubbele kist: " + (ok ? "gelukt" : "niet samengegroeid"));
                    memory.label(dim, pq.getX(), pq.getY(), pq.getZ(), storeIn);
                    return new Skills.Wait(0);
                }));
                return new Skills.Seq(get);
            }
        }
        return null;
    }
    /** Stappen om zelf een kist met het doellabel neer te zetten (in get), of null als dat niet kan. */
    private boolean signed; private int signLooks;
    private List<Skills.Task> newChest(Minecraft c, List<Skills.Task> get) {
        if (newChests >= 8) return null;
        if (!OwnChests.mayAdd(1)) {
            Log.d("GATHER", "geen nieuwe kist \"" + storeIn + "\": ik zette er vandaag al " + OwnChests.DAG + " bij");
            if (!capTold) { capTold = true; say.accept("De kist \"" + storeIn + "\" is vol of er niet, maar ik heb vandaag al " + OwnChests.DAG + " chests bijgezet. Ik zet er geen meer bij."); }
            return null;
        }
        infra = true;
        try { return newChest0(c, get); } finally { infra = false; }
    }
    private List<Skills.Task> newChest0(Minecraft c, List<Skills.Task> get) {
        var spot = spot(c);
        if (spot == null) { Log.d("GATHER", "geen plek voor een nieuwe kist \"" + storeIn + "\""); return null; }
        if (Skills.count(c, Skills.item("chest")) == 0) fetch(c, "minecraft:chest", 1, get);
        if (Skills.count(c, Skills.item("chest")) == 0 && get.isEmpty()) {
            // Geen kist te halen: er een maken (planken uit stammen als het moet).
            var cp = Crafting.plan(Map.of("minecraft:chest", 1), available(c, false), recipes);
            if (!cp.missing().isEmpty() || cp.steps().isEmpty()) {
                var wood = woodFor(c, cp.missing());
                if (wood != null) {
                    // Eerst hout hakken, dan opnieuw rekenen (pas daarna weet ik welke logs ik heb).
                    get.add(wood);
                    get.add(new Skills.Later("kist maken", () -> {
                        var cp2 = Crafting.plan(Map.of("minecraft:chest", 1), available(c, false), recipes);
                        if (!cp2.missing().isEmpty()) return new Skills.Fail("Nog steeds geen hout voor een kist.");
                        var l = new ArrayList<Skills.Task>(); for (var st : cp2.steps()) l.add(Stations.step(st)); return new Skills.Seq(l); }));
                } else { Log.d("GATHER", "geen kist voor \"" + storeIn + "\": niet te halen of te maken (mist " + Log.items(cp.missing()) + ")"); return null; }
            } else {
            var inv = inventory(c);
            for (var r : cp.raw().entrySet()) { int nd = r.getValue() - inv.getOrDefault(r.getKey(), 0); if (nd > 0) fetch(c, r.getKey(), nd, get); }
            for (var st : cp.steps()) get.add(Stations.step(st));
            }
        }
        newChests++; ours.add(spot); badSpots.add(spot); newChestSpots.add(spot);
        say.accept("Ik ken geen kist \"" + storeIn + "\" met plek, dus ik zet er zelf een neer op " + spot.toShortString() + ".");
        Log.d("GATHER", "nieuwe kist " + storeIn + " op " + spot.toShortString());
        get.add(new Skills.Go(spot.offset(0, 0, -2), "de plek voor de kist"));
        get.add(new Skills.PlaceAt(spot, Skills.item("chest"), "kist \"" + storeIn + "\""));
        final var sp = spot;
        // Het label pas als de kist er staat: een label op een lege plek ruimt het geheugen na 2 s weer op (gezien: "materials"
        // stond daarna zonder label in het geheugen).
        // Kwam de kist een blok verderop ("elders", gezien 26-12: -2987 in plaats van -2988), dan die het label geven.
        get.add(new Skills.Later("klaar", () -> {
            ours.remove(sp); var lvl = Minecraft.getInstance().level; BlockPos at = sp;
            if (!(lvl.getBlockEntity(sp) instanceof Container)) for (var q : BlockPos.betweenClosed(sp.offset(-2, -1, -2), sp.offset(2, 1, 2))) {
                var lb = memory.label(dim, q.getX(), q.getY(), q.getZ());
                if (World.id(lvl.getBlockState(q)).equals("minecraft:chest") && (lb == null || lb.isBlank()) && memory.chestAt(dim, q.getX(), q.getY(), q.getZ()) == null) { at = q.immutable(); Log.d("GATHER", "kist kwam op " + at.toShortString() + " in plaats van " + sp.toShortString()); break; }
            }
            memory.label(dim, at.getX(), at.getY(), at.getZ(), storeIn);
            // Een echt bord ervoor met de naam (timon ziet de labels van de mod niet). Op de grond aan de kant waar ik stond.
            var front = at.north(); var lv = Minecraft.getInstance().level;
            if (lv.getBlockState(front).canBeReplaced() && lv.getBlockState(front.below()).isFaceSturdy(lv, front.below(), net.minecraft.core.Direction.UP))
                return new Skills.Optional(new Skills.Sign(front, storeIn), "Bord bij de kist");
            return new Skills.Wait(0); }));
        return get;
    }
    private Skills.Task putAway(Minecraft c, BlockPos at) {
        var rec = memory.shulkerAt(dim, at.getX(), at.getY(), at.getZ());
        String id = rec == null ? "" : rec.id();
        // Een lege shulker die ik neerzette (geen nummer, er ging niets in): alleen oppakken, niet in de kist (gezien 25-12: 5x
        // "kreeg ik niet in de kist", terwijl ze gewoon in mijn inventaris zaten).
        if (rec == null)
            return Skills.pickUpShulker(at, "Lege shulker oppakken");
        // Kisten met dat label met plek (ook een die ik net zelf neerzette).
        BlockPos best = labelChestWithRoom(c, at);
        // Geen kist met dat label (of allemaal vol): zelf een kist neerzetten en hem dat label geven (timon 23-12: "alle items
        // van die schematic in een kist die materials heet, plaats de kist zelf ergens").
        if (best == null) {
            var get = newChest(c, new ArrayList<>());
            if (get != null) {
                final var spot = newChestSpots.getLast();
                get.add(Skills.pickUpShulker(at, "Shulker " + id + " oppakken"));
                get.add(new Skills.Later("Shulker in kist " + storeIn, () -> new Skills.Chest(spot, false,
                    st -> Skills.shulker(st) && !empty(st) && !mineAtStart.contains(Skills.shulkerPrint(st)), 1, "Shulker " + id + " in kist " + storeIn).strict()));
                planned.merge(spot, 1, Integer::sum);
                final var seq = new Skills.Seq(get);
                return new Skills.Task() {
                    public String titel() { return seq.titel(); }
                    public void reset() { seq.reset(); }
                    public Skills.Status tick(Minecraft c2, Hands h2) {
                        var s = seq.tick(c2, h2);
                        if (s.state() == Skills.State.KLAAR) { ours.remove(at); ours.remove(spot); if (!id.isEmpty()) stored.add(id); }
                        if (s.state() == Skills.State.MISLUKT) { ours.remove(spot); problems.add("nieuwe kist " + storeIn + ": " + s.info()); say.accept("De nieuwe kist \"" + storeIn + "\" lukte niet: " + s.info()); return Skills.Status.done(""); }
                        return s;
                    }
                };
            }
        }
        if (best == null) {
            say.accept("Shulker " + id + " laat ik staan op " + at.toShortString() + ": ik ken geen kist \"" + storeIn + "\" met plek meer"
                + " (open hem een keer als hij er wel is, dan weet ik wat erin zit).");
            Log.d("GATHER", "shulker " + id + " niet in kist " + storeIn + ": geen plek");
            return null;
        }
        planned.merge(best, 1, Integer::sum);
        final BlockPos to = best;
        Log.d("GATHER", "shulker " + id + " naar kist " + storeIn + " op " + to.toShortString());
        // Pas "gelegd" melden als het echt lukte; mislukt het, dan zeggen waar hij nu is en doorgaan met de volgende
        // (gezien: shulker 94 lag als item op de grond terwijl de melding zei dat hij in de kist lag).
        var inner = new Skills.Seq(List.of(
            Skills.pickUpShulker(at, "Shulker " + id + " oppakken"),
            new Skills.Later("Shulker in kist " + storeIn, () -> new Skills.Chest(to, false,
                st -> Skills.shulker(st) && !empty(st) && !mineAtStart.contains(Skills.shulkerPrint(st)), 1, "Shulker " + id + " in kist " + storeIn).strict())));
        return new Skills.Task() {
            private int stucks; private String vast;
            public String titel() { return inner.titel(); }
            public String doing() { return inner.doing(); }
            public void reset() { inner.reset(); }
            /** Vast bij één shulker: die laten staan en door met de volgende (30-12: 26 van de 41 bleven staan door één muurtje). */
            @Override public boolean unstick(String why) { if (++stucks > 2 || !inner.unstick(why)) vast = why; return true; }
            public Skills.Status tick(Minecraft c2, Hands h2) {
                if (vast != null) { Skills.Walk.stop(c2, h2); Skills.Fly.stop(c2, h2); Hands.closeScreen(c2); h2.releaseAll(c2); }
                var s = vast != null ? Skills.Status.fail("vastgelopen (" + vast + ").") : inner.tick(c2, h2);
                if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
                // Pas van de lijst als hij echt in de kist ligt: anders telt het natellen hem niet mee en haalt hij alles opnieuw.
                if (s.state() == Skills.State.KLAAR) { ours.remove(at); if (!id.isEmpty()) stored.add(id); return s; }
                planned.merge(to, -1, Integer::sum); storeFails++;
                boolean onGround = c2.level.getBlockState(at).getBlock().getClass().getSimpleName().contains("ShulkerBox");
                boolean inInv = false; for (var q : c2.player.getInventory().getNonEquipmentItems()) inInv |= Skills.shulker(q) && !empty(q) && !mineAtStart.contains(Skills.shulkerPrint(q));
                String waar = onGround ? "staat nog op " + at.toShortString() : inInv ? "zit in mijn inventaris" : "ligt mogelijk als item bij " + at.toShortString() + " (raap hem binnen 5 minuten op!)";
                problems.add("shulker " + id + " niet in kist " + storeIn + ": " + s.info());
                say.accept("Shulker " + (id.isEmpty() ? "" : id + " ") + "kreeg ik niet in de kist \"" + storeIn + "\": " + s.info() + " Hij " + waar + ".");
                Log.d("GATHER", "shulker " + id + " niet weggelegd (" + s.info() + "), " + waar);
                if (onGround) ours.add(at); else ours.remove(at);
                return Skills.Status.done("");
            }
        };
    }
    /** Vrije vakken in een kist, uit wat ik ervan weet (enkele kist 27, dubbele 54). */
    private static int freeSlots(Minecraft c, BlockPos pos, Memory.Chest ch) {
        var st = c.level.getBlockState(pos);
        boolean dbl = st.hasProperty(net.minecraft.world.level.block.ChestBlock.TYPE) && st.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE;
        int used = 0;
        for (var e : ch.items().entrySet()) {
            String k = e.getKey();
            if (k.contains("@") || k.contains("#") || k.contains(":leeg")) continue;
            int stack = k.endsWith("shulker_box") ? 1 : stackSize(k);
            used += (e.getValue() + stack - 1) / stack;
        }
        return (dbl ? 54 : 27) - used;
    }
    /** Plekken die bij je basis horen (kisten en labels die ik ken, en waar je de opdracht gaf): daar graaf ik niet. */
    private List<BlockPos> baseSpots() {
        var out = new ArrayList<BlockPos>(); out.add(base);
        var own = OwnChests.plekken(dim);
        for (var ch : memory.chests()) if (ch.dim().equals(dim) && !OwnChests.eigen(own, ch.x(), ch.y(), ch.z())) out.add(new BlockPos(ch.x(), ch.y(), ch.z()));
        for (var xyz : memory.labelledSpots(dim)) out.add(new BlockPos(xyz[0], xyz[1], xyz[2]));
        return out;
    }
    private int want(String item) { for (var e : items) if (e.getKey().equals(item)) return e.getValue(); return 0; }
    int total() { return delivered.values().stream().mapToInt(Integer::intValue).sum(); }
    private boolean wrapping;
    private int newChests; private boolean cleaned, capTold;
    private boolean craftingShulker; private int shulkerCraftFails; private String shulkerFail;
    private Skills.Status stop(String why) {
        if (!problems.contains(why)) problems.add(why);
        // Wat al gevuld is niet laten staan: eerst nog terugleggen of in de kist met jouw label (gezien: shulker 94 met
        // 1416 items bleef op de grond staan na "Ik stop").
        if (!wrapping && (!storeIn.isEmpty() || !returnTo.isEmpty()) && ours.stream().anyMatch(q -> Minecraft.getInstance().level.getBlockState(q).getBlock().getClass().getSimpleName().contains("ShulkerBox"))) {
            wrapping = true;
            for (int i = idx; i < items.size(); i++) { var e = items.get(i); int r = e.getValue() - delivered.getOrDefault(e.getKey(), 0); if (r > 0 && !skip.contains(e.getKey())) missing.merge(e.getKey(), r, Math::max); }
            idx = items.size(); revisit.clear();
            say.accept("Ik stop met verzamelen: " + why + ". Wat al in shulkers zit, leg ik nog weg.");
            return Skills.Status.BUSY;
        }
        // Ook bij stoppen eerst terug naar de base (gezien 25-12: na "geen lege shulkerbox" bleef hij 950 blokken weg staan, net na
        // twee skeletons).
        var mc = Minecraft.getInstance();
        if (!stopHome && base != null && mc.player != null && mc.level.dimension().identifier().toString().equals(dim) && mc.player.blockPosition().distSqr(base) > 64 * 64) {
            stopHome = true; stopWhy = why; homeTrip = Skills.travel(mc, base, "terug naar de base");
            Log.d("GATHER", "ik stop (" + why + "), eerst terug naar de base"); return Skills.Status.BUSY;
        }
        if (total() <= 0) { finished = true; return Skills.Status.fail("Ik stop: " + why + "."); }
        say.accept("Ik stop: " + why + "."); return Skills.Status.done(summary());
    }

    /** Het craftplan voor n stuks, met brandstof en een oven of steenzaag erbij als die nodig zijn en er geen is. */
    private long tafelT; private boolean tafel; private BlockPos tafelAt;
    private boolean tafel(Minecraft c) { long nu = System.currentTimeMillis(); var me = c.player.blockPosition(); if (nu - tafelT > 1000 || !me.equals(tafelAt)) { tafel = Workbench.Craft.findTable(c, 24) != null; tafelT = System.currentTimeMillis(); tafelAt = me; } return tafel; }
    private Crafting.Result planFor(Minecraft c, String item, int n, boolean needChest, Map<String, Integer> have) {
        boolean tableNear = Skills.count(c, Skills.item("crafting_table")) > 0 || tafel(c);
        boolean furnaceNear = Stations.findKort(c, "minecraft:furnace", 24) != null || Skills.count(c, Skills.item("furnace")) > 0 || machine(c) != null;
        boolean cutterNear = Stations.findKort(c, "minecraft:stonecutter", 24) != null || Skills.count(c, Skills.item("stonecutter")) > 0;
        return planWith(item, n, needChest, have, recipes, tableNear, furnaceNear, cutterNear, machine(c) != null);
    }
    /** Jouw smeltmachine: kisten met labels als "smelter invoer" en "smelter uitvoer", anders een die ik zag dat jij
     * gebruikte. De dichtstbijzijnde binnen 256 blokken. */
    private Stations.Machine machine(Minecraft c) {
        if (Brain.geenSmelter || Brain.smelterUit) return null; // hij wil een gewone furnace, of de smelter doet het niet
        if (machineLooked) return machine;
        machineLooked = true;
        var me = c.player.blockPosition(); double bd = 256.0 * 256;
        for (var m : memory.labelledMachines(dim)) {
            var in = new BlockPos(m[0], m[1], m[2]); var out = new BlockPos(m[3], m[4], m[5]);
            String name = Memory.machineName(memory.label(dim, m[0], m[1], m[2]));
            String kind = kindNear(c, in, out, name);
            if (kind == null || in.distSqr(me) >= bd) continue;
            bd = in.distSqr(me); machine = new Stations.Machine(in, out, kind, name);
        }
        if (machine == null) for (var l : memory.machines()) {
            if (!l.dim().equals(dim) || l.soort().equals("machine")) continue;
            var in = new BlockPos(l.ix(), l.iy(), l.iz());
            if (in.distSqr(me) >= bd) continue;
            bd = in.distSqr(me); machine = new Stations.Machine(in, new BlockPos(l.ox(), l.oy(), l.oz()), l.soort(), "");
        }
        Log.d("SMELTER", machine == null ? "geen smeltmachine bekend" : "smeltmachine " + machine);
        if (machine != null) say.accept("Smelten doe ik met jouw " + (machine.naam().isEmpty() ? machine.soort() : machine.naam()) + ": invoer in de invoerkist (met een beetje extra), resultaat uit de uitvoerkist.");
        return machine;
    }
    /** Wat voor machine staat er tussen de invoer- en uitvoerkist? Ovens in de buurt: smelter. Niet geladen: aan de naam. */
    private static String kindNear(Minecraft c, BlockPos in, BlockPos out, String name) {
        if (c.level.isLoaded(in) && c.level.isLoaded(out)) {
            var blocks = new ArrayList<String>();
            int x0 = Math.min(in.getX(), out.getX()) - 8, x1 = Math.max(in.getX(), out.getX()) + 8, y0 = Math.min(in.getY(), out.getY()) - 4, y1 = Math.max(in.getY(), out.getY()) + 4,
                z0 = Math.min(in.getZ(), out.getZ()) - 8, z1 = Math.max(in.getZ(), out.getZ()) + 8;
            var mp = new BlockPos.MutableBlockPos();
            for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) {
                String id = World.id(c.level.getBlockState(mp.set(x, y, z)));
                if (id.endsWith("furnace") || id.endsWith("smoker")) blocks.add(id);
            }
            String k = Machines.kind(blocks);
            if (!k.equals("machine")) {
                // Ovens én hoogovens: dan smelt hij alles (de ovens).
                if (blocks.stream().anyMatch(b -> b.equals("minecraft:furnace"))) return "smelter";
                return k;
            }
            return null;
        }
        String n = name.toLowerCase(Locale.ROOT);
        return n.contains("smelt") || n.contains("oven") || n.contains("furnace") ? "smelter" : null;
    }
    /** Het rekenwerk van planFor, zonder Minecraft (te testen). */
    static Crafting.Result planWith(String item, int n, boolean needChest, Map<String, Integer> have, Map<String, List<Crafting.Recipe>> recipes,
                                    boolean tableNear, boolean furnaceNear, boolean cutterNear) {
        return planWith(item, n, needChest, have, recipes, tableNear, furnaceNear, cutterNear, false);
    }
    /** smelter = jouw smeltmachine doet het smelten (die stookt zelf): dan geen brandstof erbij. */
    static Crafting.Result planWith(String item, int n, boolean needChest, Map<String, Integer> have, Map<String, List<Crafting.Recipe>> recipes,
                                    boolean tableNear, boolean furnaceNear, boolean cutterNear, boolean smelter) {
        // String uit cobwebs alleen als string zelf op de lijst staat (timon 25-12: "alleen als hij losse string nodig heeft moet hij
        // cobwebs farmen; als hij string nodig heeft voor bows moet hij gewoon traden"). Voor al het andere blijft string "missend",
        // dan koopt hij bows bij de fletcher.
        // Alleen voor bows (dispensers) is trading de weg; voor een loom, fishing rod e.d. mag string uit cobwebs (gezien 26-12: 3 looms
        // overgeslagen met "ik mis 5x string").
        if (item.matches("minecraft:(dispenser|bow|crossbow)")) recipes = noWebString(recipes);
        if (!item.equals("minecraft:bow")) recipes = noBow(recipes);
        recipes = noBambooSticks(recipes, have);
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
            if (smelts > 0 && !smelter) {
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
    private record Src(Memory.Chest ch, boolean sh, double cost) {}
    private void fetch(Minecraft c, String id, int need, List<Skills.Task> tasks) {
        if (freshSkip(id)) return;
        // Dichtbij eerst, los én in shulkers samen; een shulker kost wat meer werk (telt als 24 blokken verder).
        // Eerder kwamen eerst alle losse items, ook 300 blokken ver, terwijl er een shulker vol lag op 10 blokken.
        var me = c.player.blockPosition();
        var srcs = new ArrayList<Src>();
        var nether = new ArrayList<Src>();
        for (var ch : memory.chests()) {
            if (onlyFrom != null && wants(id) && !onlyFrom.contains(new BlockPos(ch.x(), ch.y(), ch.z()))) continue; // opruimen: alleen uit de testkisten
            if (onlyFrom != null && wants(id) && onlyFrom.contains(new BlockPos(ch.x(), ch.y(), ch.z())) && ch.dim().equals(dim)) { if (ch.items().getOrDefault(id, 0) > 0) srcs.add(new Src(ch, false, me.distSqr(new BlockPos(ch.x(), ch.y(), ch.z())))); continue; }
            if (!source(ch)) continue;
            if (netherSource(ch)) {
                if (ch.items().getOrDefault(id, 0) > 0) nether.add(new Src(ch, false, 0));
                if (memory.shulkerStock(ch, id) > 0) nether.add(new Src(ch, true, 24));
                continue;
            }
            double d = Math.sqrt(me.distSqr(new BlockPos(ch.x(), ch.y(), ch.z()))) + (far(ch) ? 100_000 : 0); // ver weg pas als laatste
            if (ch.items().getOrDefault(id, 0) > 0) srcs.add(new Src(ch, false, d));
            if (memory.shulkerStock(ch, id) > 0 && !guarded(id)) srcs.add(new Src(ch, true, d + 24));
        }
        srcs.sort(Comparator.comparingDouble(Src::cost));
        for (var s : srcs) {
            if (need <= 0) return;
            var at = new BlockPos(s.ch().x(), s.ch().y(), s.ch().z());
            int stock = s.sh() ? memory.shulkerStock(s.ch(), id) : s.ch().items().get(id);
            int take = Math.min(need, stock);
            if (far(s.ch())) {
                // Ver weg (je tree farm): in één keer genoeg voor de rest van de lijst (gezien 25-12: vier vluchten voor 6, 6, 6 en
                // 1 logs, zes van de elf minuten).
                int all = Math.max(need, restRaw(c, id));
                int fits = Math.max(0, Skills.free(c) - 10) * stackSize(id); // minstens 10 vakken vrij houden (26-12: 13 vakken logs, tas vol)
                int more = Math.min(stock, Math.min(all, fits));
                if (more > take) { Log.d("GATHER", "kist op afstand: " + more + "x " + id + " in één keer (nu " + need + " nodig)"); take = more; }
                tasks.add(Resources.cruise(at, "je kist op afstand"));
            }
            fetchFrom.add(at.immutable());
            tasks.add(s.sh() ? Skills.fromShulker(at, id, take) : new Skills.Chest(at, true, Skills.item(id), take, "Ophalen: " + take + "x " + id.replace("minecraft:", "")));
            need -= take;
        }
        // Wat hier niet ligt maar wel in je kisten in de nether: één reis door het portaal, daar ophalen, terug.
        // Kisten op het netherdak en eronder: elk via een eigen portaal (door het bedrock kan ik niet).
        for (boolean roof : new boolean[] { false, true }) {
            if (need <= 0) break;
            var part = nether.stream().filter(s -> (s.ch().y() >= 128) == roof).toList();
            if (part.isEmpty() || Resources.portal(c, roof) == null) continue;
            // Voor de rest van de lijst in één reis (gezien 25-12: 5 netherreizen voor 88 leather: 36, 9, 3, 32 en 8).
            int all = Math.max(need, restRaw(c, id)), fits = Math.max(0, Skills.free(c) - 3) * stackSize(id);
            int ask = Math.max(need, Math.min(all, fits));
            if (ask > need) Log.d("GATHER", "nether: " + ask + "x " + id + " in één reis (nu " + need + " nodig)");
            int left = netherTrip(id, ask, new ArrayList<>(part), roof, tasks);
            need = Math.max(0, need - (ask - left));
        }
    }
    /** Ontbreekt er alleen hout (logs) voor een kist of shulker: hakken, genoeg voor een paar kisten tegelijk. Anders null.
     * Gezien 25-12: "geen kist: mist 2x dark_oak_log" en meteen "geen lege shulkerbox meer, ik kan er geen maken". */
    private int woodTrips;
    private Skills.Task woodFor(Minecraft c, Map<String, Integer> missing) {
        if (missing.isEmpty() || woodTrips >= 3 || !missing.keySet().stream().allMatch(k -> Resources.log(k) || k.endsWith("_planks"))) return null;
        // Eerst logs uit een kist (je tree farm), ook bij "vers"; pas als er nergens logs liggen zelf hakken (gezien 25-12: hij
        // hakte kleine oaks vlak bij je base en naast je smelter).
        infra = true;
        try {
            // Eerst dichtbij (binnen het bereik van je base), pas dan van ver (gezien 25-12: 4 min heen en weer naar kisten
            // 700 blokken weg voor één shulker, terwijl er oak logs bij de base lagen).
            for (boolean farOk : new boolean[] { false, true }) {
            var av = available(c, farOk);
            for (var lg : List.of("minecraft:oak_log", "minecraft:spruce_log", "minecraft:birch_log", "minecraft:dark_oak_log", "minecraft:jungle_log", "minecraft:acacia_log", "minecraft:cherry_log", "minecraft:mangrove_log", "minecraft:pale_oak_log")) {
                int inv = inventory(c).getOrDefault(lg, 0);
                if (av.getOrDefault(lg, 0) - inv < 4) continue;
                var tasks = new ArrayList<Skills.Task>();
                fetch(c, lg, Math.min(16, av.get(lg) - inv), tasks);
                if (!tasks.isEmpty()) { woodTrips++; Log.d("GATHER", "geen hout voor kist of shulker: " + lg + " uit een kist" + (farOk ? " (ver weg)" : "")); return new Skills.Seq(tasks); }
            }
            }
        } finally { infra = false; }
        var box = dim.equals("minecraft:overworld") ? ClientMods.minihudBoxes().stream().findFirst().orElse(null) : null;
        if (!AiSpeler.digAllowed() && box == null) return null;
        var t = Resources.obtain("minecraft:oak_log", 16, baseSpots(), AiSpeler.digAllowed() ? null : box);
        if (t != null) { woodTrips++; Log.d("GATHER", "geen hout voor kist of shulker (" + Log.items(missing) + "): 16 logs hakken"); say.accept("Ik heb geen hout voor een kist. Ik hak eerst wat logs."); }
        return t;
    }
    /** Hoeveel van deze grondstof de rest van de lijst nog nodig heeft (wat er niet al ligt). */
    private int restRaw(Minecraft c, String id) {
        try {
            var remain = new LinkedHashMap<String, Integer>();
            for (var en : items) { if (skip.contains(en.getKey())) continue; int r = en.getValue() - delivered.getOrDefault(en.getKey(), 0); if (r > 0) remain.merge(en.getKey(), r, Integer::sum); }
            if (remain.isEmpty()) return 0;
            // raw() telt alleen wat uit voorraad komt: met id weggehaald was het altijd 0 (gezien 25-12: 4 losse vluchten voor oak logs).
            var inv = inventory(c); inv.put(id, 1 << 30);
            return Crafting.plan(remain, inv, recipes).raw().getOrDefault(id, 0);
        } catch (RuntimeException e) { return 0; }
    }
    /** Spullen die jij in je eigen shulkers bewaart (wither roses) gebruik ik niet als grondstof, alleen als ze zelf op de lijst
     * staan (gezien 24-12: twee keer 7 wither roses uit timons shulker gehaald voor black dye). */
    static final Set<String> GUARDED = Set.of("minecraft:wither_rose");
    private boolean guarded(String id) { return GUARDED.contains(id) && items.stream().noneMatch(e -> e.getKey().equals(id)); }
    private int netherTrip(String id, int need, List<Src> nether, boolean roof, List<Skills.Task> tasks) {
        {
            nether.sort(Comparator.comparingDouble(Src::cost));
            var there = new ArrayList<Skills.Task>(); int got = 0;
            for (var s : nether) {
                if (need <= 0) break;
                var at = new BlockPos(s.ch().x(), s.ch().y(), s.ch().z());
                int take = Math.min(need, s.sh() ? memory.shulkerStock(s.ch(), id) : s.ch().items().get(id));
                there.add(Resources.cruise(at, "je kist in de nether"));
                there.add(s.sh() ? Skills.fromShulker(at, id, take) : new Skills.Chest(at, true, Skills.item(id), take, "Ophalen in de nether: " + take + "x " + id.replace("minecraft:", "")));
                need -= take; got += take;
            }
            Log.d("GATHER", "uit de nether: " + got + "x " + id + " uit " + there.size() / 2 + " kist(en)");
            var trip = Resources.Nether.doing(id, got + "x " + id.replace("minecraft:", "") + " uit je kisten" + (roof ? " op het dak" : ""), () -> new Skills.Seq(there));
            trip.roof = roof; flintFirst(tasks); tasks.add(trip);
        }
        return need;
    }
    /** Een flint and steel mee voor de reis door een portaal, voor als dat uitgevallen is (timon 23-12: dan opnieuw
     * aansteken). Uit een kist die ik ken, of craften van iron ingot en flint. Lukt dat niet, dan gewoon zonder. */
    private void flintFirst(List<Skills.Task> tasks) {
        var c = Minecraft.getInstance();
        if (Skills.count(c, s -> s.is(net.minecraft.world.item.Items.FLINT_AND_STEEL)) > 0) return;
        for (var t : tasks) if (t.titel().contains("flint_and_steel")) return;
        var have = available(c, false);
        var p = Crafting.plan(Map.of("minecraft:flint_and_steel", 1), have, recipes);
        if (!p.missing().isEmpty()) { Log.d("GATHER", "geen flint and steel te krijgen: " + p.missing()); return; }
        var inv = inventory(c); var sub = new ArrayList<Skills.Task>();
        for (var r : p.raw().entrySet()) { int nd = r.getValue() - inv.getOrDefault(r.getKey(), 0); if (nd > 0) fetch(c, r.getKey(), nd, sub); }
        for (var st : p.steps()) sub.add(Stations.step(st));
        Log.d("GATHER", "flint and steel mee voor het portaal (" + sub.size() + " stappen)");
        tasks.add(new Skills.Optional(new Skills.Seq(sub), "flint_and_steel halen"));
    }
    /** Neergezette kist of shulker met jouw label (ook een reeks zoals "sh1 tot sh5"), dichtstbijzijnde eerst. */
    private BlockPos labelledTarget(Minecraft c) {
        var me = c.player.blockPosition(); BlockPos best = null; double bd = Double.MAX_VALUE;
        for (var xyz : memory.labelledSpots(dim)) {
            var q = new BlockPos(xyz[0], xyz[1], xyz[2]);
            if (full.contains(q) || q.distSqr(me) > 160 * 160) continue;
            if (!Memory.labelIn(memory.label(dim, xyz[0], xyz[1], xyz[2]), label)) continue;
            var shr = memory.shulkerAt(dim, xyz[0], xyz[1], xyz[2]);
            if (shr != null && memory.shulkerOff(shr.id())) continue; // jij zette deze op niet aanraken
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
        if (shulkers && label.isEmpty()) {
            int empties = 0;
            for (var st : c.player.getInventory().getNonEquipmentItems()) if (!st.isEmpty() && usable(st)) empties += st.getCount();
            for (var ch : memory.chests()) if (emptySource(ch)) empties += ownTarget(ch) ? spareEmpty(ch.items(), overEmpty()) : ch.items().getOrDefault("shulker:leeg", 0);
            int need = shulkersNeeded();
            say.accept("Daar zijn ongeveer " + need + " shulkers voor nodig. Ik ken er " + empties + " lege" + (empties < need ? "; de rest maak ik als het kan, anders zeg ik hoeveel er nog missen." : "."));
        }
        say.accept("Al klaar: " + (inv + sh) + " items" + (sh > 0 ? " (" + sh + " in shulkers bij je of van een eerdere poging, die laat ik met rust)" : "") + ". In de " + known
            + " kisten die ik ken: " + chests + ". Nog te craften, smelten of zagen (of niet gevonden): " + todo + ".");
    }
    private void start(Minecraft c) {
        recipes = Recipes.all(c); if (items.stream().noneMatch(e -> e.getKey().equals("minecraft:bow"))) recipes = noBow(recipes); base = c.player.blockPosition();
        // Altijd vanaf huis plannen, waar je de opdracht ook geeft (27-12: opnieuw gestart 3000 blokken weg, toen telde hij geen enkele kist van de base mee).
        { var hm = memory.home(dim); if (hm != null) base = new BlockPos(hm.x(), hm.y(), hm.z()); }
        Skills.Open.forget();
        // Wat al in shulkers in je inventaris zit (bv. wither roses), telt als binnen: die shulkers laat hij met rust.
        var have = new HashMap<String, Integer>();
        // Farmen (noRecount): een halfvolle shulker die ik meenam om aan te vullen telt niet als klaar (27-12: 424 "al klaar", lading bleef liggen).
        for (var st : c.player.getInventory().getNonEquipmentItems()) if (Skills.shulker(st) && !(noRecount && partial(st, orig.keySet()))) mineAtStart.add(Skills.shulkerPrint(st));
        if (!noRecount) for (var st : c.player.getInventory().getNonEquipmentItems()) {
            var cont = Skills.shulker(st) ? st.get(net.minecraft.core.component.DataComponents.CONTAINER) : null;
            if (cont != null) cont.nonEmptyItemCopyStream().forEach(x -> have.merge(Workbench.id(x), x.getCount(), Integer::sum));
        }
        for (int i = 0; i < items.size(); i++) {
            var e = items.get(i); int got = Math.min(e.getValue(), have.getOrDefault(e.getKey(), 0));
            if (got <= 0) continue;
            already.put(e.getKey(), got);
            items.set(i, Map.entry(e.getKey(), e.getValue() - got));
        }
        // Hervatten: shulkers die ik eerder voor deze schematic vulde, tellen als al gedaan (gezien: na een stop begon hij
        // helemaal opnieuw, terwijl shulker 94 al 1416 items had). Staat er een neergezet, dan gaat die straks mee in de kist.
        // Farmen (noRecount): elke ronde staat op zichzelf; wat al in de kist ligt telt niet (26-12: shulker 284 van de vorige
        // ronde "dekte" de nieuwe lading, en die ging daarna als "niet nodig" in gewone kisten).
        if (shulkers && label.isEmpty() && !noRecount) {
            var prev = new HashMap<String, Integer>(); var ids0 = new ArrayList<String>();
            for (var r : memory.packetsFor(name)) {
                if (!r.dim().equals(dim)) continue;
                // Staat het pakket volgens het geheugen in een kist, maar zag ik die kist daarna zonder shulkers? Dan is het weg
                // (gezien: timon haalde de hele pumpkin-set eruit; de bot telde 12061 items als klaar).
                if (!r.plek().equals("neergezet") && !r.plek().equals("inventaris") && !r.plek().equals("onbekend")) {
                    // Al afgeleverd in de kist van een andere opdracht (gezien 25-12: een nieuwe lijst naar test5 telde test4 mee en
                    // ging die leeghalen): die blijft daar en telt niet mee.
                    String plb = memory.label(r.dim(), r.x(), r.y(), r.z());
                    if (plb != null && !plb.isBlank() && (storeIn.isEmpty() || !Memory.labelIn(plb, storeIn)) && memory.targets().contains(plb.strip().toLowerCase(java.util.Locale.ROOT))) {
                        Log.d("GATHER", "pakket " + r.id() + " ligt al in kist \"" + plb + "\": hoort bij die opdracht, telt niet mee"); continue;
                    }
                    var ch = memory.chestAt(r.dim(), r.x(), r.y(), r.z());
                    if (ch != null && ch.items().keySet().stream().noneMatch(k -> k.startsWith("shulker") || k.endsWith("@shulker") || k.endsWith("shulker_box"))) {
                        Log.d("GATHER", "pakket " + r.id() + " staat niet meer in de kist bij " + r.x() + " " + r.y() + " " + r.z() + ": telt niet mee");
                        continue;
                    }
                }
                Memory.contents(r.print()).forEach((k, v) -> prev.merge(k, v, Integer::sum)); ids0.add(r.id());
                if (r.plek().equals("neergezet") && !storeIn.isEmpty()) {
                    var at = new BlockPos(r.x(), r.y(), r.z()); ours.add(at); placed.add(at);
                    // Nog ruimte? Dan eerst die aanvullen in plaats van een nieuwe te maken (gezien: 104 had nog plek, 105 kwam erbij).
                    int stacks = 0; for (var e : Memory.contents(r.print()).entrySet()) stacks += (e.getValue() + stackSize(e.getKey()) - 1) / stackSize(e.getKey());
                    if (stacks < 26 && !outChest.containsKey("*")) outChest.put("*", at); else full.add(at);
                }
            }
            for (int i = 0; i < items.size(); i++) {
                var e = items.get(i); int got = Math.min(e.getValue(), prev.getOrDefault(e.getKey(), 0));
                if (got <= 0) continue;
                already.merge(e.getKey(), got, Integer::sum);
                items.set(i, Map.entry(e.getKey(), e.getValue() - got));
            }
            if (!ids0.isEmpty()) say.accept("Van een eerdere poging ligt al klaar in shulker " + String.join(", ", ids0) + ". Dat doe ik niet opnieuw.");
        }
        // Shulkers in de doelkist die niet als pakket van deze opdracht bekend zijn (gezien: een shulker met 1728 nether
        // bricks die met de hand in "materials" ging): wat erin zit telt ook als binnen, anders haalt hij het opnieuw.
        if (!storeIn.isEmpty() && !noRecount) {
            var inChest = new HashMap<String, Integer>();
            for (var ch : memory.chests()) if (ch.dim().equals(dim) && Memory.labelIn(memory.label(ch.dim(), ch.x(), ch.y(), ch.z()), storeIn))
                ch.items().forEach((k, v) -> { if (k.endsWith("@shulker")) inChest.merge(k.substring(0, k.length() - 8), v, Integer::sum); });
            // Pakket-shulkers (met ID) staan niet als @shulker in de kist: hun inhoud uit het shulkergeheugen (gezien: #180 met
            // 1728 nether bricks telde als 13).
            var fromRecs = new HashMap<String, Integer>();
            for (var r : memory.shulkers().values()) {
                if (!r.dim().equals(dim) || r.plek().equals("neergezet") || r.plek().equals("inventaris") || r.plek().equals("onbekend")) continue;
                if (!Memory.labelIn(memory.label(r.dim(), r.x(), r.y(), r.z()), storeIn)) continue;
                Memory.contents(r.print()).forEach((k, v) -> fromRecs.merge(k, v, Integer::sum));
            }
            fromRecs.forEach((k, v) -> inChest.merge(k, v, Math::max));
            for (int i = 0; i < items.size(); i++) {
                var e = items.get(i);
                int extra = inChest.getOrDefault(e.getKey(), 0) - already.getOrDefault(e.getKey(), 0);
                int got = Math.min(e.getValue(), extra);
                if (got <= 0) continue;
                already.merge(e.getKey(), got, Integer::sum); items.set(i, Map.entry(e.getKey(), e.getValue() - got));
                Log.d("GATHER", got + "x " + e.getKey() + " ligt al in shulkers in de doelkist");
            }
        }
        // Losse lege shulker boxes die al in de doelkist liggen (een shulker_box als materiaal gaat los in die kist):
        // meetellen, anders maakt hij er bij elke start weer bij (gezien: 4 te veel).
        if (!storeIn.isEmpty()) {
            for (int i = 0; i < items.size(); i++) {
                var e = items.get(i); if (!e.getKey().endsWith("shulker_box")) continue;
                // Elke kleur (30-12: white_shulker_box telde nooit mee); de gewone uit een oude blik in de kist zoals altijd: alle lege.
                int loose = 0;
                for (var ch : memory.chests()) if (ownTarget(ch)) loose += e.getKey().equals("minecraft:shulker_box") && ch.items().keySet().stream().noneMatch(k -> k.endsWith("@leeg")) ? ch.items().getOrDefault("shulker:leeg", 0) : sureEmpty(ch.items(), e.getKey());
                int got = Math.min(e.getValue(), loose); if (got <= 0) continue;
                already.merge(e.getKey(), got, Integer::sum); items.set(i, Map.entry(e.getKey(), e.getValue() - got));
                Log.d("GATHER", got + "x " + e.getKey() + " (leeg) ligt al in de doelkist");
            }
        }
        items.removeIf(e -> e.getValue() <= 0);
        // Eerst alles wat met de voorraad hier (binnen 300 blokken) kan, dan pas wat een reis vraagt (nether, verre kisten,
        // zelf graven of hakken). Gezien: hij ging eerst op reis en craftte pas daarna wat in seconden uit de kisten kon.
        // Wat kort geleden mislukte blijft achteraan.
        try {
            var local = available(c, false); var easy = new HashSet<String>(); var smelts = new HashSet<String>();
            for (var e : items) {
                var pl = Crafting.plan(Map.of(e.getKey(), e.getValue()), local, recipes);
                if (pl.missing().isEmpty()) easy.add(e.getKey());
                if (pl.steps().stream().anyMatch(st -> st.recipe().kind().equals(Recipes.SMELT))) smelts.add(e.getKey());
            }
            long now = System.currentTimeMillis();
            items.sort(Comparator.comparingInt((Map.Entry<String, Integer> e) -> order(now - FAILED.getOrDefault(e.getKey(), 0L) < 30 * 60_000, easy.contains(e.getKey()), smelts.contains(e.getKey()))));
            var wants = new LinkedHashMap<String, Integer>(); for (var e : items) wants.merge(e.getKey(), e.getValue(), Integer::sum);
            var miss = Crafting.plan(wants, available(c, true), recipes).missing();
            say.accept("Plan: " + easy.size() + " van de " + items.size() + " items kan ik meteen maken" + (smelts.isEmpty() ? "" : ", " + smelts.size() + " gaan door de smelter (intussen werk ik door)")
                + (miss.isEmpty() ? ". Alles ligt al in je kisten." : ". Daarna zelf halen: " + Log.items(miss) + "."));
            Log.d("GATHER", easy.size() + " van " + items.size() + " items kan ik meteen uit de voorraad hier; die eerst");
        } catch (RuntimeException ex) { Log.d("GATHER", "volgorde bepalen lukte niet: " + ex); }
        // Kisten, vaten en shulkers binnen 32 blokken die ik nog niet ken: eerst even in kijken (dichtstbij eerst, als een route).
        var found = unknownChests(c, memory, dim, base, 32, label);
        // Volgorde: steeds de dichtstbijzijnde vanaf de vorige.
        var at = base;
        while (!found.isEmpty() && toPeek.size() < 48) {
            final var from = at;
            var next = found.stream().min(Comparator.comparingDouble(q -> q.distSqr(from))).get();
            found.remove(next); toPeek.add(next); at = next;
        }
        if (!toPeek.isEmpty()) say.accept("Ik kijk eerst even in " + toPeek.size() + (toPeek.size() == 1 ? " kist" : " kisten") + " in de buurt die ik nog niet ken.");
    }
    /** Kisten, vaten en shulkers binnen r blokken van base die ik nog niet ken (niet "niet aanraken", geen invoer, niet mijn doel). */
    static ArrayList<BlockPos> unknownChests(Minecraft c, Memory memory, String dim, BlockPos base, int r, String label) {
        var found = new ArrayList<BlockPos>();
        int cx = base.getX() >> 4, cz = base.getZ() >> 4, cr = (r >> 4) + 1;
        for (int dx = -cr; dx <= cr; dx++) for (int dz = -cr; dz <= cr; dz++) {
            if (!World.has(c.level, cx + dx, cz + dz)) continue;
            for (var be : c.level.getChunk(cx + dx, cz + dz).getBlockEntities().values()) {
                if (!(be instanceof Container)) continue;
                var p = be.getBlockPos();
                String id = World.id(be.getBlockState());
                if (!(id.endsWith("chest") || id.endsWith("barrel") || id.endsWith("shulker_box")) || id.endsWith("ender_chest")) continue;
                if (p.distSqr(base) > (double) r * r || Skills.Open.UNREACHABLE.contains(p) || memory.chestAt(dim, p.getX(), p.getY(), p.getZ()) != null) continue;
                String l = memory.label(dim, p.getX(), p.getY(), p.getZ());
                if (Memory.role(l).equals("niet aanraken") || Memory.role(l).equals("invoer") || !label.isEmpty() && Memory.labelIn(l, label)) continue;
                // Dubbele kist: één helft is genoeg.
                var st = be.getBlockState();
                if (st.hasProperty(net.minecraft.world.level.block.ChestBlock.TYPE) && st.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE) {
                    var other = p.relative(net.minecraft.world.level.block.ChestBlock.getConnectedDirection(st));
                    if (found.contains(other) || memory.chestAt(dim, other.getX(), other.getY(), other.getZ()) != null) continue;
                }
                found.add(p.immutable());
            }
        }
        return found;
    }
    /** Een kist openen, wachten tot de inhoud binnen is (dan onthoudt de mod hem), en weer dicht. */
    static final class Peek implements Skills.Task {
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
        final String item; BlockPos at; Skills.Chest inner; final int asked; int before = -1;
        Deposit(String item, BlockPos at) { this.item = item; this.at = at; asked = Math.max(1, want(item) - delivered.getOrDefault(item, 0)); inner = new Skills.Chest(at, false, Skills.item(item), asked, "In de kist: " + item.replace("minecraft:", "")); } // niet meer dan gevraagd (82 glas waar 64 gevraagd was)
        public String titel() { return inner.titel(); }
        public void reset() { inner.reset(); }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (before < 0) {
                before = Skills.count(c, Skills.item(item));
                // De shulker kwam ergens anders terecht dan bedoeld: daar verder (en die plek onthouden als de mijne).
                var moved = Skills.PlaceAt.MOVED.remove(at);
                if (moved != null) {
                    Log.d("GATHER", "shulker staat op " + moved.toShortString() + " in plaats van " + at.toShortString() + ", ik gebruik die");
                    for (var e : outChest.entrySet()) if (e.getValue().equals(at)) e.setValue(moved);
                    ours.remove(at); ours.add(moved); placed.remove(at); placed.add(moved);
                    var origin = returnTo.remove(at); if (origin != null) returnTo.put(moved, origin);
                    at = moved; inner = new Skills.Chest(at, false, Skills.item(item), asked, "In de kist: " + item.replace("minecraft:", ""));
                }
            }
            var s = inner.tick(c, h);
            if (s.state() == Skills.State.BEZIG) return s;
            int after = Skills.count(c, Skills.item(item));
            delivered.merge(item, before - after, Integer::sum);
            // Meteen als pakket van deze schematic onthouden, niet pas aan het eind: na een stop van buitenaf maakte hij alles
            // opnieuw in een nieuwe shulker (gezien: 102 had al 198 items, 103 kreeg ze nog eens).
            if (shulkers && label.isEmpty() && before - after > 0) { var r = memory.shulkerAt(dim, at.getX(), at.getY(), at.getZ()); if (r != null) memory.packetOf(r.id(), name); }
            // Vol is hij alleen als er minder in ging dan gevraagd (5 zwart glas over na 3 gevraagd is geen volle shulker).
            if (after > 0 && before - after < asked) { outChest.remove(fill() ? "*" : item); full.add(at); if (returnTo.containsKey(at)) toReturn.add(at); }
            return s.state() == Skills.State.MISLUKT ? s : Skills.Status.done("");
        }
    }
    /** Een shulker die ik mag vullen: met jouw label (in het shulkermenu gegeven, of de naam uit een aambeeld) en nog ruimte,
     * of zonder label een lege. */
    boolean usable(ItemStack s) {
        if (!Skills.shulker(s)) return false;
        String sl = Skills.shulkerLabel(s, memory);
        if (!sl.isBlank() && memory.shulkerOff(sl)) return false;
        if (label.isEmpty()) return empty(s) || noRecount && partial(s, orig.keySet());
        return Skills.shulkerRoom(s) > 0 && Memory.labelIn(Skills.shulkerLabel(s, memory), label);
    }
    /** Een shulker met alleen deze items en nog ruimte (farmen: eerst de halfvolle aanvullen, 27-12: 336-338 elk een derde vol). */
    static boolean partial(ItemStack s, Set<String> ids) {
        if (!Skills.shulker(s) || Skills.shulkerRoom(s) < 4) return false;
        var cont = s.get(net.minecraft.core.component.DataComponents.CONTAINER);
        return cont != null && cont.nonEmptyItemCopyStream().findAny().isPresent() && cont.nonEmptyItemCopyStream().allMatch(x -> ids.contains(Workbench.id(x)));
    }
    /** Grondstof voor de lijst die zelf niet op de lijst staat: die mag onderweg in een shulker. */
    static boolean bulk(String id) { var g = current; return g != null && !g.finished && !g.wants(id) && (g.ingredient(id) || Resources.log(id) && g.ingredients.stream().anyMatch(Resources::log)); } // elke soort log is goed voor planks
    /** Een shulker die ik onderweg met grondstoffen vulde (geen eigen naam, hooguit een volgnummer, en minstens één soort die niet zelf op de lijst staat). */
    static boolean veld(ItemStack s) {
        if (!Skills.shulker(s) || empty(s) || !Skills.shulkerLabel(s, Memory.current).matches("\\s*|\\d+") || Memory.current != null && Memory.current.shulkerOff(Skills.shulkerLabel(s, Memory.current))) return false; // een volgnummer geeft hij er zelf aan
        var in = s.get(net.minecraft.core.component.DataComponents.CONTAINER).nonEmptyItemCopyStream().map(Workbench::id).toList();
        return in.stream().allMatch(i -> wanted(i) || bulk(i)) && in.stream().anyMatch(Gather::bulk);
    }
    /** Een shulker waar onderweg nog grondstoffen in mogen. */
    static boolean veldRuimte(ItemStack s) { return Skills.shulker(s) && Skills.shulkerRoom(s) >= 4 && (empty(s) && Skills.shulkerLabel(s, Memory.current).isBlank() && !(current != null && current.wants(Workbench.id(s))) || veld(s)); }
    static int legeBijMe(Minecraft c) { return Skills.count(c, s -> veldRuimte(s) && empty(s)); }
    /** Zoveel van dit item heb ik bij me, ook in shulkers in mijn tas en als packed ice (9 ice). */
    static int draag(Minecraft c, String item) {
        String id = item.contains(":") ? item : "minecraft:" + item; int n = Skills.count(c, Skills.item(id));
        for (var s : c.player.getInventory().getNonEquipmentItems()) if (Skills.shulker(s) && !empty(s))
            n += s.get(net.minecraft.core.component.DataComponents.CONTAINER).nonEmptyItemCopyStream().filter(x -> Workbench.id(x).equals(id)).mapToInt(ItemStack::getCount).sum();
        if (id.equals("minecraft:ice") && listed("minecraft:packed_ice")) n += 9 * Skills.count(c, Skills.item("minecraft:packed_ice"));
        return n;
    }
    /** Hoeveel er op een haalrit mee terug kan: vrije vakken, lege shulkers bij me, en ice dat onderweg packed ice wordt. */
    static int ritRuimte(int vrijeVakken, int stapel, int legeShulkers, boolean compact) { return Math.max(1, vrijeVakken) * stapel * (compact ? 7 : 1) + (compact || stapel < 16 ? 0 : legeShulkers * 26 * stapel); }
    /** Zoveel lege shulkers meenemen: genoeg voor wat niet in de tas past, hooguit 4. */
    static int shulkersMee(int nodig, int vrijeVakken, int stapel, int alBijMe) {
        if (stapel < 16 || nodig <= vrijeVakken * stapel) return 0;
        int over = nodig - Math.max(1, vrijeVakken - 4) * stapel; return Math.max(0, Math.min(4, (over + 27 * stapel - 1) / (27 * stapel)) - alBijMe);
    }
    /** Lege shulkers uit een kist (gezet door Brain), de stapels die thuis kunnen blijven, en gevulde shulkers van onderweg wegleggen. */
    java.util.function.IntFunction<Skills.Task> legeShulkers; java.util.function.IntSupplier kanWeg; java.util.function.Supplier<Skills.Task> veldWeg;
    private long opnieuwT, leegT, veldT; private String leegVoor = ""; private String shulkersItem = "";
    static boolean empty(ItemStack s) {
        var cont = s.get(net.minecraft.core.component.DataComponents.CONTAINER);
        return cont == null || cont.nonEmptyItemCopyStream().findAny().isEmpty();
    }
    private boolean hasUsableShulker(Minecraft c) {
        for (var s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty() && usable(s)) return true;
        return false;
    }
    /** Vakken die deze items nu al innemen (die komen niet bovenop de vrije vakken). */
    private boolean past(Minecraft c, Crafting.Result plan, String item, int n, int free, boolean needShulker) {
        var hold = new HashMap<>(plan.raw()); hold.merge(item, 0, Integer::sum);
        return piek(plan, Gather::stackSize) <= free + slotsOf(c, hold) - (needShulker ? 3 : 2);
    }
    /** Zoveel vakken zijn er tegelijk nodig: grondstoffen en resultaat liggen niet samen in de tas, want elke stap verbruikt het ene en
     *  geeft het andere. Bij smelten telt de marge mee. */
    static int piek(Crafting.Result plan, java.util.function.ToIntFunction<String> stack) {
        var h = new HashMap<>(plan.raw());
        for (var st : plan.steps()) if (st.recipe().kind().equals(Recipes.SMELT)) h.computeIfPresent(st.chosen().getFirst(), (k, v) -> v + Stations.margin(st.crafts()));
        int top = Crafting.slots(h, stack);
        for (var st : plan.steps()) {
            for (var in : st.chosen()) if (in != null && !in.isEmpty()) h.computeIfPresent(in, (k, v) -> v <= st.crafts() ? null : v - st.crafts());
            h.merge(st.recipe().result(), st.crafts() * st.recipe().count(), Integer::sum);
            top = Math.max(top, Crafting.slots(h, stack));
        }
        return top;
    }
    private int slotsOf(Minecraft c, Map<String, Integer> items) {
        int n = 0;
        for (var s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty() && items.containsKey(Workbench.id(s))) n++;
        return n;
    }
    /** De volgende plek in een rij kisten naast het beginpunt: om de twee blokken (zodat ze geen dubbele kist worden). */
    /** Vaste plek voor alles wat ik neerzet (timon 25-12: "zorg ervoor dat hij alle kisten netjes op een rij maakt en niet zo
     * random"): een plek "kistenrij" als je die noemde, anders je base1 (als die binnen 100 blokken van het begin ligt), anders
     * het beginpunt. Elke opdracht vult dezelfde rijen verder, in één richting. */
    private BlockPos rowOrigin() {
        var p = memory.row(dim); if (p != null) return new BlockPos(p.x(), p.y(), p.z());
        var h = home();
        if (h != null && base != null && h.distSqr(base) < 100 * 100) { var o = Tidy.origin(memory, dim, h); if (o != null) return o; }
        return base;
    }
    private BlockPos spot(Minecraft c) {
        var lvl = c.level; var origin = rowOrigin();
        for (int row = 0; row < 8; row++)
            for (int k = 0; k < 16; k++) {
                int dx = k * 2; // netjes op een rij, steeds één blok ertussen
                for (int dy : new int[] { 0, 1, -1 }) {
                    var p = origin.offset(dx, dy, row * 3);
                    if (ours.contains(p) || badSpots.contains(p)) continue;
                    var st = lvl.getBlockState(p);
                    if (!st.canBeReplaced() || !st.getFluidState().isEmpty() || !lvl.getBlockState(p.above()).isAir()) continue;
                    if (lvl.getBlockState(p.below()).getCollisionShape(lvl, p.below()).isEmpty()) continue;
                    if (lvl.getBlockEntity(p.below()) != null || World.usable(lvl.getBlockState(p.below()))) continue; // niet op een kist, hopper of werkbank
                    boolean usableNext = false; // en niet naast een werkbank of kist (die sta je dan in de weg, en mikken opent hem)
                    for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) { var q = p.relative(d); usableNext |= lvl.getBlockEntity(q) != null && !ours.contains(q) || World.usable(lvl.getBlockState(q)); }
                    if (usableNext) continue;
                    if (c.player.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(p))) continue; // niet waar ik zelf sta
                    boolean chestNext = false;
                    if (!shulkers) for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) chestNext |= World.id(lvl.getBlockState(p.relative(d))).endsWith("chest");
                    if (!chestNext) return p;
                }
            }
        return null;
    }
    private String summary() {
        finished = true;
        int types = 0, total = 0;
        for (var v : delivered.values()) if (v > 0) { types++; total += v; }
        String where = !label.isEmpty() ? (shulkers ? " shulkers" : " bakken") + " met label \"" + label + "\"" : shulkers ? " shulkerboxen bij " + (placed.size() == 1 ? placed.iterator().next() : base).toShortString() : " nieuwe kisten bij " + base.toShortString();
        int short_ = 0; for (var e : items) if (delivered.getOrDefault(e.getKey(), 0) + already.getOrDefault(e.getKey(), 0) < e.getValue()) short_++;
        var sb = new StringBuilder((short_ > 0 ? "Deels gelukt, " + short_ + " soorten ontbreken nog. " : "") + "Materialen voor " + name + ": " + total + " items van " + types + " soorten in " + Math.max(placed.size(), ours.size()) + where + ".");
        // Welke shulkers het werden (nummers die ze kregen toen er iets in ging).
        var ids = new ArrayList<String>();
        for (var q : ours) { var r = memory.shulkerAt(dim, q.getX(), q.getY(), q.getZ()); if (r != null) ids.add(r.id()); }
        for (var q : returned) if (!ids.contains(q)) ids.add(q);
        if (!stored.isEmpty()) sb.append(" Shulker").append(stored.size() == 1 ? " " : "s ").append(String.join(", ", stored)).append(" in kist \"").append(storeIn).append("\" gelegd.");
        // Zelf gevulde shulkers (geen doel-label van jou) zijn een pakket: niet als voorraad voor een volgende opdracht gebruiken
        // (gezien: de comparators voor de auto crafter kwamen uit het pakket van de vorige keer).
        if (shulkers && label.isEmpty()) { for (var id : ids) memory.packetOf(id, name); for (var id : stored) memory.packetOf(id, name); }
        ids.removeAll(stored);
        if (shulkers && !ids.isEmpty()) sb.append(" In shulker").append(ids.size() == 1 ? " " : "s ").append(String.join(", ", ids)).append('.');
        if (!already.isEmpty()) sb.append(" Was al klaar (in shulkers bij je of van een eerdere poging): ").append(String.join(", ", already.entrySet().stream().limit(8).map(m -> m.getValue() + "x " + m.getKey().replace("minecraft:", "")).toList())).append('.');
        sb.append(recounted);
        if (!missing.isEmpty()) sb.append(" Niet gelukt: ").append(String.join(", ", missing.entrySet().stream().limit(12).map(m -> m.getValue() + "x " + m.getKey().replace("minecraft:", "")).toList())).append('.');
        if (!problems.isEmpty()) sb.append(" (").append(String.join("; ", problems.stream().limit(5).toList())).append(')');
        return sb.toString();
    }
}
