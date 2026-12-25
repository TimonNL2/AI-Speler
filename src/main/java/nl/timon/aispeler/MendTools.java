package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.*;

/** "zet mending op je tools" (timon 25-12: eerst zijn tools repareren bij de xp farm, en alleen met wat hij zelf mined, maakt of
 * koopt). Hij mined raw iron, smelt en verkoopt het, koopt Mending books bij de librarian, zet ze op zijn eigen tools en repareert
 * daarna alles bij de xp farm. Zolang dit loopt telt geen enkele kist als voorraad (zie Brain.takeOk). "repareer" doet alleen
 * het laatste deel. */
final class MendTools implements Skills.Task {
    private static final String IRON = "minecraft:iron_ingot", RAW = "minecraft:raw_iron", EM = "minecraft:emerald", BOOK = "minecraft:book";
    /** Hoeveel iron ingots een armorer, toolsmith of weaponsmith voor 1 emerald vraagt. */
    static final int IRON_PRICE = 4;
    private static volatile long beat;
    /** Loopt het maken nu? Dan komt er niets uit jouw kisten. Een bijzaak (eten halen) telt na 5 s niet meer mee. */
    /** Wat hij voor deze opdracht wel uit jouw kisten mag pakken: om te ruilen. */
    static final Set<String> TRADE = Set.of("minecraft:emerald", "minecraft:iron_ingot", "minecraft:iron_block", "minecraft:raw_iron", "minecraft:book", "minecraft:lapis_lazuli");
    static boolean ownOnly() { return System.currentTimeMillis() - beat < 5000; }

    private final Brain b; private final boolean onlyRepair;
    private Skills.Task sub; private String key = ""; private RepairAll repair;
    private final Map<String, Integer> fails = new HashMap<>(); private final Set<String> skip = new HashSet<>(); private final List<String> done = new ArrayList<>();
    private int before; private boolean poor;
    MendTools(Brain b, boolean onlyRepair) { this.b = b; this.onlyRepair = onlyRepair; }
    public String titel() { return onlyRepair ? repair == null ? "Repareren in de xp-farm" : repair.titel() : "Mending op mijn tools" + (sub != null ? ": " + sub.titel() : repair != null ? ": " + repair.titel() : ""); }
    public String doing() { return sub != null ? sub.doing() : repair != null ? repair.doing() : "volgende stap kiezen"; }
    public void reset() { if (sub != null) sub.reset(); if (repair != null) repair.reset(); }
    @Override public boolean unstick(String why) { return sub != null ? sub.unstick(why) : repair != null && repair.unstick(why); }
    @Override public int gained(Minecraft c) { return sub == null ? -1 : sub.gained(c); }

    /** Eén tool, los van Minecraft (voor de keuze en de controles). */
    record Tool(String id, Map<String, Integer> enchants, int left, int penalty) {
        boolean mending() { return enchants.containsKey(Gear.MENDING); }
        /** Silk Touch en Fortune zijn twee verschillende tools: die krijgen allebei Mending. */
        String soort() {
            String k = id.substring(id.lastIndexOf('_') + 1).replace("minecraft:", "");
            return k.equals("pickaxe") ? k + (enchants.containsKey("minecraft:silk_touch") ? " silk" : "") : k;
        }
        int waarde() { int v = id.contains("diamond_") ? 100 : 0; for (int x : enchants.values()) v += x; return v; }
    }
    /** Welke tools Mending krijgen: van elke soort de beste diamond (of de bow), als er van die soort nog geen met Mending is.
     * Netherite is van jou; Infinity gaat niet samen met Mending; een te vaak bewerkt stuk is te duur op het anvil. */
    static List<Integer> pick(List<Tool> tools) {
        var best = new LinkedHashMap<String, Integer>(); var ok = new HashSet<String>();
        for (int i = 0; i < tools.size(); i++) {
            var t = tools.get(i);
            if (!t.id().matches("minecraft:(diamond_(pickaxe|axe|shovel|sword)|bow)")) continue;
            if (t.mending()) { ok.add(t.soort()); continue; }
            if (t.enchants().containsKey("minecraft:infinity") || t.penalty() > 36) continue;
            var o = best.get(t.soort());
            if (o == null || t.waarde() > tools.get(o).waarde() || t.waarde() == tools.get(o).waarde() && t.left() > tools.get(o).left()) best.put(t.soort(), i);
        }
        best.keySet().removeAll(ok);
        var order = List.of("pickaxe", "pickaxe silk", "sword", "axe", "shovel", "bow"); var out = new ArrayList<String>(best.keySet());
        out.sort(Comparator.comparingInt(order::indexOf));
        return out.stream().map(best::get).toList();
    }
    /** Emeralds voor n Mending books: per book de prijs, plus bookshelves (3 gewone books per stuk) voor wat ik aan books mis. */
    static int cost(int n, int plain, int price) { return n * price + (Math.max(0, n - plain) + 2) / 3 * Gear.SHELF_PRICE; }
    /** Hoeveel Mending books ik nu al met deze emeralds kan betalen. */
    static int afford(int n, int plain, int price, int em) { while (n > 0 && cost(n, plain, price) > em) n--; return n; }

    private static Tool tool(ItemStack s) { return new Tool(Gear.id(s), Stations.enchantsOf(s), s.getMaxDamage() - s.getDamageValue(), s.getOrDefault(net.minecraft.core.component.DataComponents.REPAIR_COST, 0)); }
    private List<ItemStack> todo(Minecraft c) {
        var all = new ArrayList<ItemStack>();
        for (var s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty() && s.isDamageableItem() && !Skills.mine(s) && !skip.contains(Owned.sig(s))) all.add(s);
        return pick(all.stream().map(MendTools::tool).toList()).stream().map(all::get).toList();
    }
    /** Een taak die pas gemaakt wordt als hij aan de beurt is (dan telt de inventaris van dat moment). */
    private static final class Later implements Skills.Task {
        private final java.util.function.Supplier<Skills.Task> make; private Skills.Task t; private boolean made;
        Later(java.util.function.Supplier<Skills.Task> make) { this.make = make; }
        public String titel() { return t != null ? t.titel() : "Verder"; }
        public Skills.Status tick(Minecraft c, Hands h) { if (!made) { made = true; t = make.get(); } return t == null ? Skills.Status.done("") : t.tick(c, h); }
    }
    private static boolean mendBook(ItemStack s) { return s.is(Items.ENCHANTED_BOOK) && Stations.level(s, Gear.MENDING) > 0; }
    private static int count(Minecraft c, String id) { return Skills.count(c, Skills.item(id)); }
    private int f(String k) { return fails.getOrDefault(k, 0); }
    private void start(String k, Skills.Task t) { key = k; sub = t; Log.d("MENDING", k); }

    public Skills.Status tick(Minecraft c, Hands h) {
        if (repair != null) return finish(repair.tick(c, h));
        if (onlyRepair) { repair = new RepairAll(b); return Skills.Status.BUSY; }
        beat = System.currentTimeMillis();
        if (sub != null) {
            var s = sub.tick(c, h);
            if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
            sub = null;
            if (s.state() == Skills.State.MISLUKT) { fails.merge(key, 1, Integer::sum); Log.d("MENDING", key + " lukte niet: " + s.info()); }
            after(c); return Skills.Status.BUSY;
        }
        var todo = todo(c);
        if (todo.isEmpty() || poor) { repair = new RepairAll(b); return Skills.Status.BUSY; }
        var hall = b.placeLike("villager", "librarian", "trading", "handel");
        // 1. Een gekocht Mending book meteen op een tool: valt het spel uit, dan ben ik hooguit een paar books kwijt.
        if (Skills.count(c, s -> mendBook(s) && Owned.owns(c, s)) > 0) return anvil(c, todo.getFirst());
        if (hall == null) { b.sayGear("Ik weet niet waar de villagers zijn, dus ik kan geen Mending books kopen. Zeg daar \"" + AiSpeler.prefix() + " onthoud villagers\"."); poor = true; return Skills.Status.BUSY; }
        if (Resources.Toss.free(c) < 14 && f("ruimte") == 0) {
            fails.put("ruimte", 1); start("ruimte maken", new Skills.Seq(List.of(new Skills.Optional(new OwnStore(b, s -> GearSet.needless(s) && !s.is(Items.IRON_ORE) && !s.is(Items.DEEPSLATE_IRON_ORE) && !s.is(Items.RAW_IRON) && !s.is(Items.IRON_INGOT) && !s.is(Items.EMERALD)), "Overbodige spullen in mijn eigen opslag"), new Skills.Optional(new Resources.Toss(14, Resources.Dig::stone), "Puin weggooien"))));
            return Skills.Status.BUSY;
        }
        // 2. Kopen: alles in één keer, of wat er nu te betalen is als er niets meer bij komt.
        int n = todo.size(), plain = count(c, BOOK), em = count(c, EM), price = Gear.price(Gear.MENDING, 1);
        int miss = cost(n, plain, price) - em, now = afford(n, plain, price, em);
        // timon 25-12: "ja tuurlijk en pak iron voor traden enzo". Eerst emeralds en daarna iron uit de kisten die ik ken, pas dan zelf minen.
        if (miss > 0 && f("emeralds pakken") < 5) {
            fails.merge("emeralds pakken", 1, Integer::sum); before = em; // per kist een keer, door tot er niets meer bij komt
            start("emeralds pakken", new Skills.Optional(b.makeTask(c, new Plan.Pak("emerald", Math.min(miss, 27 * 64), null)), "Emeralds uit de kisten pakken")); return Skills.Status.BUSY;
        }
        // Geen kist bekend met emeralds of iron: de kisten bij base1 die ik nog niet ken eerst openen (zo leert de mod wat erin zit),
        // daarna nog een keer pakken (gezien 25-12: "Ik weet geen kist met emerald" en meteen 560 iron gaan minen).
        if (miss > 0 && f("kisten bekijken") == 0 && count(c, EM) <= before && b.home() != null) {
            var home = b.home();
            // Eerst naar de base: van ver weg zie ik zijn kisten niet (gezien 25-12: "ik kijk in 0 kisten" vanuit een mijngang).
            if (c.player.blockPosition().distSqr(home) > 32 * 32 && f("naar de kisten") < 2) { fails.merge("naar de kisten", 1, Integer::sum); start("naar de kisten", Skills.travel(c, home, "je base")); return Skills.Status.BUSY; }
            fails.put("kisten bekijken", 1); var mem = Memory.current; String dm = c.level.dimension().identifier().toString();
            var list = mem == null ? List.<net.minecraft.core.BlockPos>of() : Gather.unknownChests(c, mem, dm, home, 48, "");
            if (!list.isEmpty() || c.player.blockPosition().distSqr(home) > 48 * 48) {
                var seq = new ArrayList<Skills.Task>();
                if (c.player.blockPosition().distSqr(home) > 48 * 48) seq.add(Skills.travel(c, home, "je base"));
                var at = home; var left = new ArrayList<>(list);
                while (!left.isEmpty() && seq.size() < 60) { final var from = at; var nx = left.stream().min(java.util.Comparator.comparingDouble(q -> q.distSqr(from))).get(); left.remove(nx); seq.add(new Skills.Optional(new Gather.Peek(nx), "In een kist kijken")); at = nx; }
                fails.remove("emeralds pakken"); fails.remove("iron pakken");
                b.sayGear("Ik ken geen kist met emeralds of iron. Ik kijk eerst in " + list.size() + " kisten bij je base.");
                start("kisten bekijken", new Skills.Seq(seq)); return Skills.Status.BUSY;
            }
        }
        if (miss > 0 && f("iron pakken") < 5) {
            int ironNeed = miss * IRON_PRICE + 8 - count(c, IRON);
            if (ironNeed > 0) { fails.merge("iron pakken", 1, Integer::sum); before = count(c, IRON); start("iron pakken", new Skills.Optional(b.makeTask(c, new Plan.Pak("iron_ingot", Math.min(ironNeed, 27 * 64), null)), "Iron uit de kisten pakken")); return Skills.Status.BUSY; }
        }
        // timon 25-12: "craft iron block in ingots". Nog te weinig iron: iron blocks uit de kisten pakken en er ingots van maken.
        if (miss > 0 && f("iron blocks") < 4) {
            int ironNeed = miss * IRON_PRICE + 8 - count(c, IRON);
            if (ironNeed > 0) {
                fails.merge("iron blocks", 1, Integer::sum); before = count(c, IRON); int blocks = Math.min((ironNeed + 8) / 9, 64);
                Log.d("MENDING", "nog " + ironNeed + " iron nodig: " + blocks + " iron blocks pakken en uit elkaar craften");
                start("iron blocks", new Skills.Seq(List.of(new Skills.Optional(b.makeTask(c, new Plan.Pak("iron_block", blocks, null)), "Iron blocks uit de kisten pakken"),
                    new Skills.Optional(new Later(() -> count(c, "minecraft:iron_block") > 0 ? b.makeTask(c, new Plan.Maak("iron_ingot", count(c, "minecraft:iron_block") * 9)) : null), "Iron blocks tot ingots craften"))));
                return Skills.Status.BUSY;
            }
        }
        boolean dry = f("minen") >= 2 && count(c, RAW) + count(c, IRON) < IRON_PRICE || f("verkopen") >= 4 || f("smelten") >= 3 && count(c, IRON) < IRON_PRICE;
        boolean chestsDone = f("iron pakken") >= 5 && f("iron blocks") >= 4;
        // Emeralds of books bij me en de kisten zijn op: eerst kopen voor zoveel tools als het kan, de pickaxes eerst (gezien 25-12: met
        // 77 emeralds en 3 books toch eerst gaan minen).
        if (now > 0 && (now == n || dry || f("verkopen") > 0 || chestsDone) && f("kopen") < 3) {
            if (plain < now) {
                if (f("bookshelves") < 2) { before = plain; start("bookshelves kopen", Gear.shelves(b, c, (now - plain + 2) / 3)); return Skills.Status.BUSY; }
                now = Math.min(now, plain);
            }
            if (now > 0) { before = Skills.count(c, MendTools::mendBook); start("kopen", new Stations.Trade(Gear.MENDING, 1, now, hall)); return Skills.Status.BUSY; }
        }
        if (dry || f("kopen") >= 3 || miss <= 0) {
            b.sayGear("Ik kan nu geen Mending meer kopen (" + em + " emeralds, nog " + n + " tools zonder Mending). Zeg later nog eens \"" + AiSpeler.prefix() + " zet mending op je tools\".");
            poor = true; return Skills.Status.BUSY;
        }
        // Kisten leeg: eerst verkopen wat ik heb en Mending kopen voor wat dat oplevert (de pickaxes eerst), die tools dan in de xp farm
        // repareren, en pas dan minen (gezien 25-12: minen met een silk touch pickaxe die het niet zou halen).
        if (chestsDone && count(c, IRON) >= IRON_PRICE && f("eerst verkopen") == 0) {
            fails.put("eerst verkopen", 1); before = em; key = "verkopen";
            start("verkopen", new Stations.Sell(IRON, miss, hall)); return Skills.Status.BUSY;
        }
        if (chestsDone && f("tussendoor repareren") == 0) {
            boolean worn = false;
            for (var s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty() && s.isDamageableItem() && Skills.mending(s) && !Skills.mine(s) && Skills.worn(s.getMaxDamage(), s.getDamageValue())) worn = true;
            if (worn) { fails.put("tussendoor repareren", 1); start("tussendoor repareren", new RepairAll(b)); return Skills.Status.BUSY; }
        }
        // Iron ore of raw iron bij me: eerst smelten en verkopen, dan pas minen.
        int rawNow = count(c, RAW) + count(c, "minecraft:iron_ore") + count(c, "minecraft:deepslate_iron_ore");
        if (chestsDone && rawNow >= 16 && f("eerst smelten") == 0) {
            fails.put("eerst smelten", 1); fails.remove("eerst verkopen"); before = count(c, IRON); key = "smelten";
            start("smelten", b.makeTask(c, count(c, RAW) > 0 ? new Plan.Verwerk("raw_iron", count(c, RAW)) : new Plan.Verwerk("iron_ore", rawNow))); return Skills.Status.BUSY;
        }
        // 3. Emeralds verdienen met mijn eigen iron.
        int need = miss * IRON_PRICE + 8, iron = count(c, IRON), raw = count(c, RAW) + count(c, "minecraft:iron_ore") + count(c, "minecraft:deepslate_iron_ore");
        if (iron + raw < need && f("minen") < 2 && f("reizen") < 5) {
            fails.merge("reizen", 1, Integer::sum);
            // Eerst de brandstof: die ligt hoger dan het iron en zonder coal smelt mijn eigen furnace niets.
            int coal = Math.min(64, (need - iron) / 8 + 4) - count(c, "minecraft:coal"), want = need - iron - raw;
            if (coal > 0 && f("coal") == 0 && (Brain.geenSmelter || Brain.smelterUit)) { /* met de grote smelter (eigen brandstof) geen coal nodig */ fails.put("coal", 1); var t = b.mineTask("minecraft:coal", coal); if (t != null) { start("coal minen", new Skills.Optional(t, "Coal minen")); return Skills.Status.BUSY; } }
            var t = b.mineTask(RAW, want); before = raw;
            if (t == null) { fails.put("minen", 2); return Skills.Status.BUSY; }
            b.sayGear("Voor Mending op " + n + " tools mis ik " + miss + " emeralds. Ik mine zelf " + want + " raw iron en verkoop dat aan de villagers.");
            start("iron minen", new Skills.Optional(t, "Iron minen")); return Skills.Status.BUSY;
        }
        if (raw > 0 && iron < need && f("smelten") < 3) {
            var home = b.home();
            if (home != null && c.player.blockPosition().distSqr(home) > 48 * 48 && f("naar de base") < 3) { fails.merge("naar de base", 1, Integer::sum); start("naar je base", Skills.travel(c, home, "je base")); return Skills.Status.BUSY; }
            fails.remove("naar de base"); before = iron;
            // De smelter als die er is; lukte dat niet, dan in stukken van 64 in mijn eigen furnace.
            start("smelten", f("smelten") == 0 ? b.makeTask(c, count(c, RAW) > 0 ? new Plan.Verwerk("raw_iron", count(c, RAW)) : new Plan.Verwerk("iron_ore", raw)) : b.makeTask(c, new Plan.Maak("iron_ingot", Math.min(64, raw)))); return Skills.Status.BUSY;
        }
        if (iron >= IRON_PRICE) {
            before = em;
            var sell = new Stations.Sell(IRON, miss, hall);
            // Uitverkocht: villagers vullen hun voorraad na een paar minuten weer aan.
            start("verkopen", f("verkopen") == 0 ? sell : new Skills.Seq(List.of(new Skills.Optional(new Skills.Wait(120), "Ruilen: wachten tot de villagers weer iron kopen"), sell))); return Skills.Status.BUSY;
        }
        poor = true; return Skills.Status.BUSY;
    }
    /** Telt een stap ook echt? Niets erbij is mislukt. */
    private void after(Minecraft c) {
        switch (key) {
            case "emeralds pakken" -> { if (count(c, EM) <= before) fails.put(key, 9); }
            case "iron pakken", "iron blocks" -> { if (count(c, IRON) <= before) fails.put(key, 9); }
            case "iron minen" -> { if (count(c, RAW) <= before) fails.merge("minen", 1, Integer::sum); }
            case "smelten" -> { if (count(c, IRON) <= before && f("smelten") == 0) fails.put("smelten", 1); }
            case "verkopen" -> { if (count(c, EM) > before) fails.put("verkopen", Math.min(1, f("verkopen") + 1)); else fails.merge("verkopen", 1, Integer::sum); }
            case "bookshelves kopen" -> { if (count(c, BOOK) > before) fails.remove("bookshelves"); else fails.merge("bookshelves", 1, Integer::sum); }
            case "kopen" -> { if (Skills.count(c, MendTools::mendBook) > before) fails.remove("kopen"); else if (f("kopen") == 0) fails.put("kopen", 1); }
            default -> { }
        }
    }
    private Skills.Status anvil(Minecraft c, ItemStack s) {
        final String sig = Owned.sig(s), nice = Gear.nice(Gear.id(s)); String k = "anvil " + sig;
        if (f(k) >= 3) { skip.add(sig); Log.d("MENDING", "ik sla over: " + sig); return Skills.Status.BUSY; }
        int lv = Math.min(39, s.getOrDefault(net.minecraft.core.component.DataComponents.REPAIR_COST, 0) + 4);
        if (c.player.experienceLevel < lv) {
            if (f("levels") >= 4) { poor = true; b.sayGear("Ik krijg geen levels genoeg voor het anvil; de Mending books heb ik nog bij me."); return Skills.Status.BUSY; }
            fails.merge("levels", 1, Integer::sum);
            var t = b.levelsTask(c, Math.max(20, lv)); start("levels halen", t != null ? t : Skills.failing("Ik ken geen xp farm.")); return Skills.Status.BUSY;
        }
        var farm = b.xpFarm(); boolean near = Stations.find(c, "minecraft:anvil", 24) != null || Stations.find(c, "minecraft:chipped_anvil", 24) != null || Stations.find(c, "minecraft:damaged_anvil", 24) != null;
        if (!near && farm != null && c.player.blockPosition().distSqr(farm) > 32 * 32) { fails.merge(k, 1, Integer::sum); start("naar het anvil", Skills.travel(c, farm, "de xp farm")); return Skills.Status.BUSY; }
        var a = new Stations.Anvil(x -> Owned.sig(x).equals(sig), MendTools::mendBook, nice + " + Mending"); a.yourGear = true; // het zijn de tools die hij bij zich heeft
        start(k, new Skills.Seq(List.of(a, new Skills.Later("Onthouden", () -> {
            var mc = Minecraft.getInstance(); done.add(nice);
            for (var x : mc.player.getInventory().getNonEquipmentItems()) if (Gear.id(x).equals(Gear.id(s)) && Skills.mending(x) && Gear.PIECES.contains(Gear.id(x))) {
                var own = new TreeMap<>(Memory.current.ownGear(Owned.player(mc))); own.remove(sig); own.merge(Owned.sig(x), 1, Math::max); Memory.current.ownGear(Owned.player(mc), own);
            }
            return new Skills.Wait(0);
        }))));
        return Skills.Status.BUSY;
    }
    private Skills.Status finish(Skills.Status s) {
        if (s.state() == Skills.State.BEZIG || onlyRepair) return s;
        var c = Minecraft.getInstance(); int left = todo(c).size() + skip.size();
        String text = (done.isEmpty() ? "" : "Mending zit nu op: " + String.join(", ", done) + ". ") + (left > 0 ? "Nog zonder Mending: " + left + ". " : "") + (s.info() == null ? "" : s.info());
        return s.state() == Skills.State.MISLUKT || left > 0 ? Skills.Status.fail(text) : Skills.Status.done(text);
    }

    /** Alles met Mending repareren in één bezoek aan de xp farm: de tool in de offhand, het sword in de hand. Zo gaat het ook met een
     * bow of shovel snel. Aan het eind ligt alles weer op zijn plek. */
    static final class RepairAll implements Skills.Task {
        private final Brain b; private Skills.Task sub; private Skills.ToHotbar fetch; private final Map<String, Integer> tries = new HashMap<>();
        private int stands, swapT, fixed; private boolean dryTold; private String now = ""; private int nowLeft; private boolean hitting;
        RepairAll(Brain b) { this.b = b; }
        public String titel() { return "Repareren in de xp-farm" + (now.isEmpty() ? "" : " (" + now + ")"); }
        public String doing() { return sub != null ? sub.doing() : "tools repareren"; }
        public void reset() { fetch = null; if (sub != null) sub.reset(); }
        @Override public boolean unstick(String why) { return sub != null && !hitting && sub.unstick(why); }
        private static boolean needs(ItemStack s) { return !s.isEmpty() && s.isDamageableItem() && !Skills.mine(s) && Skills.mending(s) && !Skills.repaired(s.getMaxDamage(), s.getDamageValue()); }
        private static double wear(ItemStack s) { return (double) s.getDamageValue() / s.getMaxDamage(); }
        private boolean may(ItemStack s) { return needs(s) && tries.getOrDefault(Owned.sig(s), 0) < 3; }
        public Skills.Status tick(Minecraft c, Hands h) {
            var p = c.player; var inv = p.getInventory(); var off = p.getItemBySlot(EquipmentSlot.OFFHAND);
            if (fetch != null) { var s = fetch.tick(c, h); if (s.state() == Skills.State.BEZIG) return s; fetch = null; return Skills.Status.BUSY; }
            if (sub != null) {
                var s = sub.tick(c, h); if (s.state() == Skills.State.BEZIG) return s;
                sub = null; h.hold(c, Hands.Key.AANVAL, false);
                if (s.state() == Skills.State.MISLUKT) Log.d("REPAREREN", now + ": " + s.info());
                if (!hitting) return Skills.Status.BUSY;
                hitting = false; if (s.state() == Skills.State.MISLUKT) stands++; // niet op de plek of te weinig levens: opnieuw gaan staan
                return Skills.Status.BUSY;
            }
            if (Skills.Repair.dry()) {
                // Eerst de tool uit de offhand terug (gezien 25-12: de Fortune pickaxe bleef in de offhand), dan eerlijk melden.
                if (!dryTold) { dryTold = true; b.sayGear("De xp farm geeft nu geen mobs (twee keer een minuut niets). Waarschijnlijk is er iemand in de nether, dan despawnen ze. Ik probeer het over 10 minuten weer."); }
                var e = end(c, h, off); if (e.state() == Skills.State.BEZIG) return e;
                return Skills.Status.fail("Niet gerepareerd: de xp farm gaf geen mobs.");
            }
            // Wat is het slechtst? De offhand eerst afmaken, armor als laatste (die krijgt intussen al xp mee).
            ItemStack best = may(off) ? off : null; int slot = -1;
            if (best == null) for (int i = 0; i < 36; i++) { var s = inv.getItem(i); if (may(s) && (best == null || wear(s) > wear(best))) { best = s; slot = i; } }
            EquipmentSlot armor = null;
            if (best == null) for (var e : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET }) { var s = p.getItemBySlot(e); if (may(s) && (best == null || wear(s) > wear(best))) { best = s; armor = e; } }
            if (best == null || stands > 5) return end(c, h, off);
            var at = b.farmStand(c);
            if (at == null) return Skills.Status.fail("Ik ken geen xp farm in deze dimensie. Ga erin staan en zeg \"" + AiSpeler.prefix() + " onthoud xp farm\".");
            if (p.getHealth() <= 12) { now = "even bijkomen"; sub = new Skills.Wait(15); if (++stands > 5) return end(c, h, off); return Skills.Status.BUSY; }
            if (p.position().distanceTo(b.farmPoint()) > 1.4) { if (++stands > 5) return end(c, h, off); now = ""; sub = new Skills.Seq(at); return Skills.Status.BUSY; }
            now = Gear.nice(Gear.id(best));
            boolean sword = Gear.id(best).endsWith("_sword"), other = false;
            for (int i = 0; i < 36; i++) if (Gear.id(inv.getItem(i)).endsWith("_sword") && !Skills.mine(inv.getItem(i))) other = true;
            // In de offhand, behalve het sword zelf (en als ik geen sword heb: dan sla ik met de tool).
            if (slot >= 0 && !sword && other) {
                if (slot >= 9) { fetch = new Skills.ToHotbar(slot); return Skills.Status.BUSY; }
                if (inv.getSelectedSlot() != slot) { h.hotbar(c, slot); swapT = 0; return Skills.Status.BUSY; }
                if (swapT++ % 20 == 2) h.tap(c, Hands.Key.WISSEL_HAND);
                if (swapT > 70) { swapT = 0; tries.put(Owned.sig(best), 3); Log.d("REPAREREN", now + " kwam niet in mijn offhand"); }
                return Skills.Status.BUSY;
            }
            swapT = 0;
            // Elke beurt is hooguit zes minuten; kwam er niets bij, dan telt dat als een mislukte poging.
            int left = best.getMaxDamage() - best.getDamageValue(); String sig = Owned.sig(best);
            tries.merge(sig, nowLeft == left ? 2 : 1, Integer::sum); nowLeft = left; hitting = true; fixed++;
            Log.d("REPAREREN", now + ": " + left + " van " + best.getMaxDamage() + (best == off ? " (offhand)" : ""));
            sub = best == off ? new Skills.Repair(EquipmentSlot.OFFHAND, b.farmSpot()) : armor != null ? new Skills.Repair(armor, b.farmSpot()) : new Skills.Repair(best.getItem(), b.farmSpot());
            return Skills.Status.BUSY;
        }
        /** De tool uit de offhand weer in de inventaris, anders vind ik hem straks niet terug. */
        private Skills.Status end(Minecraft c, Hands h, ItemStack off) {
            if (c.player.getInventory().getSelectedSlot() >= 0 && !off.isEmpty() && off.isDamageableItem() && !Gear.id(off).endsWith("shield") && swapT++ < 80) {
                now = "opruimen"; int to = home(c); if (c.player.getInventory().getSelectedSlot() != to) { h.hotbar(c, to); return Skills.Status.BUSY; }
                if (swapT % 20 == 5) h.tap(c, Hands.Key.WISSEL_HAND);
                return Skills.Status.BUSY;
            }
            var left = new ArrayList<String>(); for (var s : Gear.all(c)) if (needs(s)) left.add(Gear.nice(Gear.id(s)));
            if (fixed == 0 && left.isEmpty()) return Skills.Status.done("Niets te repareren: geen beschadigd gereedschap of armor met Mending.");
            return left.isEmpty() ? Skills.Status.done("Alles met Mending is weer heel.") : Skills.Status.fail("Nog niet heel: " + String.join(", ", left) + ".");
        }
        /** Een hotbar-vak voor de tool: leeg, anders iets dat geen tool is (dat komt dan in de offhand). */
        private static int home(Minecraft c) {
            var inv = c.player.getInventory(); int alt = 0;
            for (int i = 0; i < 9; i++) { var s = inv.getItem(i); if (s.isEmpty()) return i; if (!s.isDamageableItem()) alt = i; }
            return alt;
        }
    }
}
