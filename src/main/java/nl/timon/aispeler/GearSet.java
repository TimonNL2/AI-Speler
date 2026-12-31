package nl.timon.aispeler;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Eén opdracht, hele sets netherite gear (timon 24-12: "ik wil het niet aan jou hoeven vragen maar aan mijn bot", binnen
 * 2 uur per set). Per set: templates bijmaken, ancient debris halen, diamond stukken maken en enchanten, naar netherite, en
 * afleveren in een kist (extra set) of aantrekken (mijn eigen set). Elke stap mag een paar keer mislukken; daarna gaat hij
 * door met wat wel kan en meldt hij aan het eind wat er mist. De stand staat op schijf, zodat "verder" ook na opnieuw
 * opstarten werkt. Hij meet hoe lang elke stap duurt. */
final class GearSet implements Skills.Task {
    static final String TEMPLATE = "minecraft:netherite_upgrade_smithing_template", DEBRIS = "minecraft:ancient_debris", SCRAP = "minecraft:netherite_scrap",
        INGOT = "minecraft:netherite_ingot", DIAMOND = "minecraft:diamond", GOLD = "minecraft:gold_ingot";
    /** Doel per set; daarna sla ik de extra enchants over en maak ik af wat er is. */
    static final long MAX_MS = 2 * 60 * 60_000L;
    static final int MAX_ROUNDS = 3;
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    /** Welke server en welke map; gezet bij het inloggen. */
    static volatile String where = ""; static volatile Path dir;

    /** De stand van een opdracht, zoals op schijf. */
    static final class State {
        String server = ""; int aantal, klaar, ronde; boolean armor, tools, extra, afleveren, diamond; long begin, setBegin, gewijzigd;
        /** Mijn eigen gear in de inventaris bij het begin (soort + enchants → aantal): die telt niet voor een extra set. */
        Map<String, Integer> eigen = new HashMap<>();
        /** Wat ik in deze opdracht zelf maakte (Owned): alleen dat mag ik bewerken. */
        Map<String, Integer> gemaakt = new TreeMap<>();
        /** Eén stuk met enchants naar keuze (null = een set), en waar het heen moet. */
        String stuk, plek; Map<String, Integer> wens; boolean geplaatst;
        Map<String, Long> tijd = new LinkedHashMap<>();
        List<String> sets = new ArrayList<>();
        /** Mijn eigen gear ligt thuis tijdens de nether-reis, in deze kisten (x y z). */
        /** De stukken van de set waar ik mee bezig ben (soort + enchants), om ze na een onderbreking uit een kist terug te vinden. */
        List<String> stukken = new ArrayList<>();
        boolean thuis, reisKlaar; List<int[]> thuisKisten = new ArrayList<>();
    }
    private static Path file() { return dir == null ? null : dir.resolve("gearorder.json"); }
    static State load() {
        try {
            var f = file(); if (f == null || !Files.exists(f)) return null;
            var s = JSON.fromJson(Files.readString(f), State.class);
            return s == null || !where.equals(s.server) || s.klaar >= s.aantal || System.currentTimeMillis() - s.gewijzigd > 48 * 3_600_000L ? null : s;
        } catch (Exception e) { Log.d("GEARSET", "stand lezen lukte niet: " + e); return null; }
    }
    /** Deze opdracht niet meer hervatten na opnieuw starten. */
    void vergeet() { var f = file(); try { if (f != null) Files.deleteIfExists(f); } catch (Exception ignored) { } }
    private void save() {
        try {
            var f = file(); if (f == null || st == null) return;
            st.gewijzigd = System.currentTimeMillis(); st.gemaakt = Owned.all(); remember();
            var mc = Minecraft.getInstance(); if (own() && st.klaar < st.aantal && mc.player != null && !st.gemaakt.isEmpty()) Memory.current.ownGear(Owned.player(mc), Owned.merge(st.gemaakt, Map.of()));
            Files.createDirectories(f.getParent());
            var tmp = f.resolveSibling("gearorder.json.tmp");
            Files.write(tmp, JSON.toJson(st).getBytes(StandardCharsets.UTF_8));
            Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) { Log.d("GEARSET", "stand bewaren lukte niet: " + e); }
    }
    /** De opdracht die nog niet af is op deze server, om verder te gaan; null als er geen is. */
    static Plan.GearSet open(String server) {
        where = server;
        var s = load();
        return s == null ? null : new Plan.GearSet(s.aantal, s.armor, s.tools, s.extra, true, s.diamond, s.stuk, s.wens, s.plek);
    }

    private final Brain b; private final Plan.GearSet order; private State st;
    private Skills.Task sub; private String key = ""; private long phaseStart; private final Map<String, Integer> fails = new HashMap<>();
    private boolean gearDone, netheriteDone; private int noGain, restocks, bestScore = -1; private boolean redo;
    private final List<String> problems = new ArrayList<>();
    GearSet(Brain b, Plan.GearSet order) { this.b = b; this.order = order; }
    public String titel() { return (st == null ? order.titel() : "Set " + (st.klaar + 1) + "/" + st.aantal + " (" + minutes(System.currentTimeMillis() - st.setBegin) + ")") + (sub != null ? ": " + sub.titel() : ""); }
    public String doing() { return sub != null ? sub.doing() : "volgende stap kiezen"; }
    public void reset() { if (sub != null) sub.reset(); }
    @Override public boolean unstick(String why) { return sub != null && sub.unstick(why); }
    @Override public int gained(Minecraft c) { return sub == null ? -1 : sub.gained(c); }

    static String minutes(long ms) { long m = Math.max(0, Math.round(ms / 60_000.0)); return m < 60 ? m + " min" : m / 60 + " uur" + (m % 60 == 0 ? "" : " " + m % 60 + " min"); }
    /** De stukken van één set, met de belangrijkste eerst. */
    static List<String> pieces(boolean armor, boolean tools) {
        var out = new ArrayList<String>();
        for (var p : Gear.PIECES) if (Gear.armor(p) ? armor : tools) out.add(p);
        return out;
    }
    /** Hoeveel diamonds deze stukken kosten om te craften. */
    static int diamonds(String piece) {
        return switch (piece.replace("minecraft:diamond_", "")) { case "helmet" -> 5; case "chestplate" -> 8; case "leggings" -> 7; case "boots" -> 4; case "sword" -> 2; case "pickaxe", "axe" -> 3; case "shovel" -> 1; default -> 0; };
    }
    static String sig(ItemStack s) { return Gear.id(s) + " " + Stations.enchants(s); }
    static boolean gearItem(ItemStack s) { return Gear.PIECES.contains(Gear.base(Gear.id(s))); }
    static boolean valuable(ItemStack s) { return s.isDamageableItem() && (s.isEnchanted() || Gear.id(s).contains("netherite") || Gear.id(s).equals("minecraft:elytra")); }
    /** Hoort dit stuk bij de set? Alleen als ik het in deze opdracht zelf maakte (24-12: "alles wat ik nog niet had" was fout,
     * toen telde timons shovel uit een kist mee). */
    private boolean ofSet(ItemStack s) {
        if (!gearItem(s)) return false;
        return Owned.owns(Minecraft.getInstance(), s);
    }
    /** Mijn eigen gear (en elytra), dus niet van de set. */
    private boolean own(ItemStack s) { return s.isDamageableItem() && st.eigen.containsKey(sig(s)) && !(gearItem(s) && ofSet(s)); }
    private java.util.function.Predicate<ItemStack> only() { return this::ofSet; }
    private boolean foreign(ItemStack s) { return (s.is(net.minecraft.world.item.Items.ENCHANTED_BOOK) || pcs().contains(Gear.id(s)) && !s.isEnchanted()) && !Owned.owns(Minecraft.getInstance(), s); }
    private int have(Minecraft c, String id) { return Skills.count(c, Skills.item(id)); }
    private int stock(Minecraft c, String id) { return have(c, id) + (id.equals(TEMPLATE) ? b.templatesHome() : b.known(id)); }
    private int f(String k) { return fails.getOrDefault(k, 0); }
    private void start(String k, Skills.Task t) { key = k; sub = t; phaseStart = System.currentTimeMillis(); Log.d("GEARSET", "set " + (st.klaar + 1) + ": " + k); }

    /** Alleen een Fortune en een Silk Touch pickaxe voor mezelf: geen reserve, geen table, geen Mending. */
    private boolean picks() { return st.stuk != null && st.wens == null; }
    private List<String> pcs() { return picks() ? List.of(st.stuk, st.stuk) : st.stuk != null ? List.of(st.stuk) : pieces(st.armor, st.tools); }
    /** Is deze opdracht voor de bot zelf (en niet om af te leveren)? */
    private boolean own() { return !st.extra && (st.stuk == null || picks()) && Memory.current != null; }
    private void begin(Minecraft c) {
        var old = load();
        boolean same = old != null && old.armor == order.armor() && old.tools == order.tools() && old.extra == order.extra() && old.diamond == order.diamond()
            && Objects.equals(old.stuk, order.stuk()) && Objects.equals(old.wens, order.wens()) && Objects.equals(old.plek, order.plek());
        if (order.verder() && old != null) {
            st = old;
            // De tijd dat het stil lag telt niet mee.
            long idle = Math.max(0, System.currentTimeMillis() - st.gewijzigd); st.begin += idle; st.setBegin += idle;
            b.sayGear("Ik ga verder met set " + (st.klaar + 1) + " van " + st.aantal + "."); }
        else {
            st = new State(); st.server = where; st.aantal = order.aantal(); st.armor = order.armor(); st.tools = order.tools(); st.extra = order.extra(); st.diamond = order.diamond();
            st.stuk = order.stuk(); st.wens = order.wens(); st.plek = order.plek();
            st.begin = st.setBegin = System.currentTimeMillis();
            var got = Gear.assign(c, pcs(), null);
            // Heb ik zelf al een hele set netherite, dan is "maak een netherite set" er een extra.
            if (!st.extra && !st.diamond && Arrays.stream(got).allMatch(s -> s != null && Gear.id(s).contains("netherite") && s.isEnchanted())) { st.extra = true; b.sayGear("Je hebt zelf al een hele set, dus ik maak er een extra voor in een kist."); }
            // Dezelfde opdracht opnieuw gegeven: halve stukken van de vorige keer horen bij de set, niet bij mij.
            if (same) { st.eigen = old.eigen; st.gemaakt = old.gemaakt; }
            else for (var s : Gear.all(c)) if (valuable(s)) st.eigen.merge(sig(s), 1, Integer::sum);
        }
        // Gear die ik eerder voor mezelf maakte telt mee; een set of stuk voor jou begint altijd nieuw.
        var before = own() ? Owned.carried(Memory.current.ownGear(Owned.player(c)), Owned.gearAll(c)) : Map.<String, Integer>of();
        if (!before.isEmpty()) { Log.d("GEARSET", "zelf gemaakt en nog bij me: " + before); for (var k : before.keySet()) st.eigen.remove(k); }
        Owned.start(Owned.merge(order.verder() && old != null || same ? st.gemaakt : null, before)); Owned.changed = this::save;
        one = st.stuk != null && !picks(); deliver = one || st.extra ? Set.copyOf(pcs()) : Set.of();
        // Wat er in de kisten ligt, zodat je meteen weet waar het op vastloopt.
        var pcs = pcs(); int left = st.aantal - st.klaar, n = pcs.size() * left;
        int dia = 0; for (var p : pcs) dia += left * diamonds(p);
        if (left == 1) { // wat ik al heb telt mee
            n = todo(c); dia = 0; var got = Gear.assign(c, pcs, only()); for (int k = 0; k < got.length; k++) if (got[k] == null) dia += diamonds(pcs.get(k));
        }
        if (st.diamond) n = 0; // geen netherite: geen templates, scrap of gold nodig
        int scrap = scrapAll(c), tmpl = stock(c, TEMPLATE);
        int dup = tmpl > 0 && n > 0 ? Math.max(0, n + 1 - tmpl) : 0;
        Log.d("GEARSET", "nodig: " + (dia + 7 * dup) + " diamonds (" + stock(c, DIAMOND) + "), " + n + " templates (" + tmpl + "), " + 4 * n + " scrap (" + scrap + "), " + 4 * n + " gold (" + stock(c, GOLD) + ")");
        var miss = new ArrayList<String>();
        if (stock(c, DIAMOND) < dia + 7 * dup) miss.add((dia + 7 * dup - stock(c, DIAMOND)) + " diamonds");
        if (tmpl == 0 && n > 0) miss.add(n + " netherite upgrade templates (ik heb er minstens 1 nodig om er meer van te maken)");
        if (stock(c, GOLD) < 4 * n) miss.add((4 * n - stock(c, GOLD)) + " gold ingots");
        if (scrap < 4 * n) b.sayGear("Voor " + left + " set" + (left == 1 ? "" : "s") + " haal ik nog " + (4 * n - scrap) + " ancient debris uit de nether.");
        if (!miss.isEmpty()) b.sayGear("Ik mis nog: " + String.join(", ", miss) + ". Ik begin alvast en maak wat kan.");
        save();
    }
    /** Netherite scrap in wat voor vorm dan ook, in mijn inventaris en in kisten. */
    private int scrapAll(Minecraft c) { return stock(c, SCRAP) + stock(c, DEBRIS) + 4 * stock(c, INGOT); }
    /** Stukken van deze set die nog geen netherite zijn. */
    private int todo(Minecraft c) { if (st.diamond) return 0; int n = 0; for (var s : Gear.assign(c, pcs(), only())) if (s == null || !Gear.id(s).contains("netherite")) n++; return n; }

    /** Per stuk van de set wat er nog aan gevraagde enchants mist (met Mending); leeg = alles zit erop. */
    private List<String> missing(Minecraft c) {
        var out = new ArrayList<String>(); var pcs = pcs(); var got = Gear.assign(c, pcs, only());
        for (int k = 0; k < got.length; k++) {
            String n = Gear.nice(pcs.get(k));
            if (got[k] == null) { out.add(n + " (nog maken)"); continue; }
            if (Gear.id(got[k]).contains("netherite") || picks()) continue; // al afgemaakt, of alleen Fortune en Silk Touch gevraagd
            var l = Gear.lacks(got[k]); if (!Gear.mendingOk(got[k])) l.add("mending");
            if (!l.isEmpty()) out.add(n + ": " + String.join(", ", l));
        }
        // Twee pickaxes: één met Fortune 3, één met Silk Touch.
        var picks = Arrays.stream(got).filter(s -> s != null && Gear.id(s).endsWith("_pickaxe")).toList();
        if (picks.size() >= 2) {
            if (picks.stream().noneMatch(s -> Stations.level(s, "minecraft:fortune") >= 3)) out.add("pickaxe: fortune 3");
            if (picks.stream().noneMatch(s -> Stations.level(s, "minecraft:silk_touch") > 0)) out.add("pickaxe: silk touch");
        }
        return out;
    }
    private boolean part; private int bestNeth;
    /** Alle gevraagde enchants en Mending, nog geen netherite. */
    private static boolean complete(ItemStack s) { return Gear.id(s).contains("netherite") || Gear.lacks(s).isEmpty() && Gear.mendingOk(s); }
    /** Hoeveel diamond stukken van de set al alles hebben. */
    private int ready(Minecraft c) { int n = 0; for (var s : Gear.assign(c, pcs(), only())) if (s != null && !Gear.id(s).contains("netherite") && complete(s)) n++; return n; }
    /** Na een ronde zonder winst alvast door met wat klaar is; nooit bij een set voor jou, die blijft heel. */
    static boolean partial(int noGain, boolean whole, int ready) { return noGain >= 1 && !whole && ready > 0; }
    private int score(Minecraft c) {
        int v = 0;
        for (var s : Gear.assign(c, pcs(), only())) if (s != null) v += 1 + Gear.value(Gear.kind(s), Stations.enchantsOf(s)) + (Skills.mending(s) ? 5 : 0);
        return v;
    }
    public Skills.Status tick(Minecraft c, Hands h) {
        Owned.busy();
        if (st == null) { Gear.wish(order.stuk(), order.wens()); begin(c); return Skills.Status.BUSY; }
        Gear.wish(st.stuk, st.wens);
        Resources.Kit.diamondPick = !gearDone && pcs().contains("minecraft:diamond_pickaxe");
        if (sub != null) {
            var s = sub.tick(c, h);
            if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
            long ms = System.currentTimeMillis() - phaseStart;
            sub = null;
            st.tijd.merge(key, ms, Long::sum);
            boolean ok = s.state() == Skills.State.KLAAR;
            Log.d("TIJD", "set " + (st.klaar + 1) + ", " + key + ": " + ms / 1000 + " s" + (ok ? "" : " (lukte niet: " + s.info() + ")"));
            if (!ok) { fails.merge(key, 1, Integer::sum); if (f(key) == 2) problems.add(key + ": " + s.info()); }
            else if (key.equals("enchanten")) {
                // timon 24-12: altijd alle gevraagde enchants. Een stuk is pas klaar met alles en Mending; eerder geen netherite
                // en geen nether. Zolang een ronde iets oplevert ga ik door; vier rondes zonder winst: melden wat er mist.
                var miss = missing(c); int now = score(c);
                if (!miss.isEmpty()) {
                    if (now > bestScore) { bestScore = now; noGain = 0; } else noGain++;
                    // De villagers waren uitverkocht maar ik heb nog iron: op het bijvullen wachten en dan verder kopen, niet opgeven.
                    // Alleen als ik echt emeralds tekortkwam: een book dat niemand verkoopt komt er met wachten niet (28-12: 41 min gewacht op feather falling).
                    if (noGain >= 2 && restocks < 12 && Gear.tooPoor && b.canEarn(c)) { restocks++; noGain = 0; redo = true; Log.d("GEARSET", "geen winst meer, wel iron over: 10 min wachten tot de villagers weer inkopen (" + restocks + "/12)"); save(); start("wachten op de villagers", new Skills.Wait(600)); return Skills.Status.BUSY; }
                    // Voor mezelf: wat alles al heeft gaat alvast naar netherite; het stuk dat nog iets mist blijft diamond en komt in de volgende ronde weer
                    // aan de beurt (28-12: 8 van de 9 stukken klaar, uren vast op de boots).
                    if (partial(noGain, st.extra || st.diamond || picks(), ready(c))) {
                        part = gearDone = true; noGain = 0; netheriteDone = false; fails.remove("netherite");
                        Log.d("GEARSET", "alvast " + ready(c) + " stukken naar netherite; nog niet: " + String.join("; ", miss));
                        b.sayGear("Wat alle enchants heeft, maak ik alvast van netherite. Dit komt daarna: " + String.join("; ", miss) + ".");
                        save(); return Skills.Status.BUSY;
                    }
                    if (noGain >= 4) { save(); return Skills.Status.fail("Set " + (st.klaar + 1) + " heeft nog niet alle enchants, dus " + (st.diamond ? "hij is nog niet af" : "ik maak er nog geen netherite van") + ". Er mist: " + String.join("; ", miss) + ". Zeg \"" + AiSpeler.prefix() + " verder\" om door te gaan."); }
                    redo = true; fails.remove("diamonds"); fails.remove("ruimte voor minen"); fails.remove("tas legen voor minen"); fails.remove("tas legen");
                    Log.d("GEARSET", "nog niet alle enchants (" + String.join("; ", miss) + "): nog een ronde" + (noGain > 0 ? ", " + noGain + "x zonder winst" : ""));
                    save(); return Skills.Status.BUSY;
                }
                gearDone = true;
            }
            else if (key.equals("netherite")) netheriteDone = true;
            else if (key.equals(PLEK)) st.geplaatst = put = true;
            save();
            return Skills.Status.BUSY;
        }
        if (c.gui.screen() != null && !(c.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)) { Hands.closeScreen(c); return Skills.Status.BUSY; }
        var pcs = pcs();
        // Begin ik (opnieuw) in de nether, dan eerst naar huis: kisten, furnace en smithing table zijn daar (28-12: 6 minuten "tas legen" bij kisten op
        // het netherdak). Met mijn eigen gear nog thuis regelt ownBack dit.
        if (!st.thuis && b.dim().endsWith("the_nether")) {
            var bk = f("uit de nether") < 4 ? Resources.Nether.back(c) : null;
            if (bk == null) return Skills.Status.fail("Ik kom niet terug uit de nether, dus ik kan niet verder met mijn set. Zeg \"" + AiSpeler.prefix() + " verder\" om het nog eens te proberen.");
            fails.merge("uit de nether", 1, Integer::sum); start("terug naar de overworld", bk); return Skills.Status.BUSY;
        }
        fails.remove("uit de nether");
        boolean late = System.currentTimeMillis() - st.setBegin > MAX_MS;
        // Tussen twee stappen nooit onder de grond blijven: craften en enchanten doe ik boven (24-12: reservestuk op y -55 zonder werkbank).
        if (DigOut.deep(c) && f("naar boven") < 3) { fails.merge("naar boven", 1, Integer::sum); start("naar boven", new Skills.Optional(DigOut.toSurface(), "Eerst naar boven")); return Skills.Status.BUSY; }
        if (!DigOut.deep(c)) fails.remove("naar boven");
        if (st.afleveren) return deliver(c, pcs);

        // Met een volle tas mislukt elke stap (28-12: 6 uur stil): eerst legen, ook aan het begin.
        if (!st.thuis && Resources.Toss.free(c) < 12 && count(c, GearSet::needless) > 0 && f("tas legen") < 2) { fails.merge("tas legen", 1, Integer::sum); start("tas legen", new Skills.Optional(b.storeTask(c, GearSet::needless), "Tas legen")); return Skills.Status.BUSY; }
        if (!st.thuis && Resources.Toss.free(c) == 0 && f("tas vol") < 4) { fails.merge("tas vol", 1, Integer::sum); return new Skills.Status(Skills.State.OPSLAG_NODIG, "Inventaris vol."); }
        if (Resources.Toss.free(c) > 5) fails.remove("tas vol");
        if (order.verder() && !fetched) { fetched = true; var t = fetchSet(c, pcs); if (t != null) { start("stukken van de set ophalen", t); return Skills.Status.BUSY; } }
        int todo = todo(c);
        // Terug van de nether: eerst mijn eigen gear weer aan.
        if (st.thuis && (st.reisKlaar || !gearDone || scrapAll(c) >= 4 * todo || f("debris") >= 3)) return ownBack(c);
        // Ancient debris voor een extra set: pas als de diamond stukken klaar zijn. Mijn eigen gear blijft thuis en ik ga in
        // de nieuwe diamond set: sterf ik in de nether, dan ben ik hooguit die kwijt.
        if (st.extra && gearDone && todo > 0 && scrapAll(c) < 4 * todo && f("debris") < 3 && !st.reisKlaar) {
            if (!st.thuis || !ready) { var r = prepareTrip(c, pcs); if (r != null) return r; }
            var t = Gear.Netherite.debrisTrip(b, c, 4 * todo - scrapAll(c), true);
            if (t != null) {
                // Een reis die niets opleverde telt als mislukt.
                int before = scrapAll(c);
                fails.merge("debris", 1, Integer::sum);
                start("ancient debris halen", new Skills.Seq(List.of(new Skills.Optional(t, "Ancient debris"), new Skills.Later("Debris tellen", () -> {
                    int now = scrapAll(Minecraft.getInstance());
                    if (now > before) fails.remove("debris");
                    Log.d("GEARSET", "debris: " + (now - before) + " erbij");
                    return new Skills.Wait(0);
                }))));
                return Skills.Status.BUSY;
            }
        }
        // Losse gear of books van een ander in de inventaris: eerst in een kist, anders weet ik straks niet welk stuk van mij is.
        if (!gearDone && !st.thuis && count(c, this::foreign) > 0 && f("andere gear wegleggen") < 2) { fails.merge("andere gear wegleggen", 1, Integer::sum); start("andere gear wegleggen", new Skills.Optional(new OwnStore(b, this::foreign), "Losse gear en books in mijn eigen opslag")); return Skills.Status.BUSY; }
        // Eerst iets om mee te hakken en te slaan (een vers account heeft niets, en timons netherite mag niet).
        if (!gearDone && !st.thuis && !Resources.hasPickaxe() && f("pickaxe maken") < 2) { fails.merge("pickaxe maken", 1, Integer::sum); start("pickaxe maken", new Skills.Optional(b.makeTask(c, new Plan.Maak("iron_pickaxe", 1)), "Iron pickaxe maken")); return Skills.Status.BUSY; }
        if (!gearDone && !st.thuis && count(c, s -> Gear.id(s).endsWith("_sword") && !Skills.mine(s)) == 0 && f("zwaard maken") < 2) { fails.merge("zwaard maken", 1, Integer::sum); start("zwaard maken", new Skills.Optional(b.makeTask(c, new Plan.Maak("iron_sword", 1)), "Iron sword maken")); return Skills.Status.BUSY; }
        // 1. Templates bijmaken (7 diamonds, 1 netherrack en 1 template worden 2 templates), alleen met diamonds die over zijn.
        int need = 0; for (var s : Gear.assign(c, pcs, only())) if (s == null) need++;
        int diaNeed = 0; { var got = Gear.assign(c, pcs, only()); for (int k = 0; k < got.length; k++) if (got[k] == null) diaNeed += diamonds(pcs.get(k)); }
        int tmpl = stock(c, TEMPLATE);
        // Diamonds op: zelf minen, meteen ook voor de templates. Een reis die niets opleverde telt als mislukt.
        // Ook voor een reservestuk van elke soort, om te enchanten en te combineren (timon 24-12).
        int spare = 0; if (!picks() && f("diamonds") == 0 && st.ronde == 0) {
            // Al begonnen met enchanten (verder na een onderbreking): de reserve is er dan geweest, niet nog eens minen.
            boolean busy = false; for (var s : Gear.assign(c, pcs, only())) if (s != null && s.isEnchanted()) busy = true;
            if (!busy) for (var p : pcs) if (Skills.count(c, s -> Gear.id(s).equals(p) && only().test(s)) < 2) spare += diamonds(p);
        }
        // Een volgende enchant-ronde: voor wat nog niet af is een nieuw reservestuk om mee te rerollen en te combineren.
        // Kan ik books kopen, dan eerst zo'n ronde zonder te minen (28-12: 10 mijnrondes voor reservestukken in plaats van books).
        if (redo && !picks() && f("diamonds") == 0 && !(noGain == 0 && b.canEarn(c))) {
            spare = 0;
            for (var s : Gear.assign(c, pcs, only())) if (s != null && s.isEnchanted() && Gear.id(s).startsWith("minecraft:diamond_") && !Gear.lacks(s).isEmpty()) {
                String p = Gear.id(s); long same = Gear.mine(c, only()).stream().filter(x -> Gear.id(x).equals(p)).count(), mains = pcs.stream().filter(p::equals).count();
                if (same <= mains) spare += diamonds(p);
            }
        }
        // Altijd 1 template overhouden om de volgende keer weer bij te maken (timon 27-12).
        int diaMiss = diaNeed + spare + (tmpl > 0 && !st.diamond ? 7 * Math.max(0, todo + 1 - tmpl) : 0) - stock(c, DIAMOND);
        if (!st.thuis && !gearDone && diaMiss > 0 && f("diamonds") < 2) {
            // Niet met een volle inventory gaan minen (gezien: na 9 diamonds vol): prismarine in een kist, het puin gaat weg.
            // Eten boven één stapel en alles wat de opdracht niet gebruikt gaat in mijn eigen opslag (24-12: 8 stapels porkchop mee).
            int over = count(c, GearSet::needless);
            if (f("ruimte voor minen") < 2 && (over > 2 && Resources.Toss.free(c) < 24 || Resources.Toss.free(c) < 12 && Resources.Toss.stacks(c, Resources.Dig::stone) > 1)) {
                fails.merge("ruimte voor minen", 1, Integer::sum);
                var seq = new ArrayList<Skills.Task>();
                if (over > 0) seq.add(new Skills.Optional(new OwnStore(b, GearSet::needless), "Overbodige spullen in mijn eigen opslag"));
                seq.add(new Skills.Optional(new Resources.Toss(24, Resources.Dig::stone), "Puin weggooien"));
                start("ruimte voor minen", new Skills.Seq(seq)); return Skills.Status.BUSY;
            }
            // Nog steeds te vol: gewoon in de opslag (daar komt zo nodig een kist bij). Zonder plek heeft minen geen zin (28-12: 10 reizen, allemaal
            // "mijn inventaris is vol; 0x diamond").
            if (Resources.Toss.free(c) < 12 && f("tas legen voor minen") < 2) { fails.merge("tas legen voor minen", 1, Integer::sum); start("tas legen voor minen", new Skills.Optional(b.storeTask(c, GearSet::bulky), "Tas legen voor het minen")); return Skills.Status.BUSY; }
            var t = Resources.Toss.free(c) < 4 ? null : b.mineTask(DIAMOND, diaMiss);
            if (t == null) Log.d("GEARSET", "niet gaan minen: " + Resources.Toss.free(c) + " vrije vakken");
            fails.merge("diamonds", 1, Integer::sum);
            if (t != null) { b.sayGear("Ik mis " + diaMiss + " diamonds; die ga ik zelf minen, ver van je base."); start("diamonds minen", new Skills.Optional(t, "Diamonds minen")); return Skills.Status.BUSY; }
        }
        if (tmpl > 0 && tmpl < todo + 1 && !st.diamond && todo > 0 && stock(c, DIAMOND) >= diaNeed + 7 && f("template bijmaken") < 3) { start("template bijmaken", new DupTemplate(b)); return Skills.Status.BUSY; }
        // 2. Diamond stukken maken en enchanten. Met een volle tas lukt craften, ruilen en books halen niet: eerst leegmaken.
        if (!gearDone && !st.thuis && f("enchanten") < 2 && Resources.Toss.free(c) < 10 && count(c, GearSet::bulky) > 0 && f("tas legen") < 1) { fails.merge("tas legen", 1, Integer::sum); start("tas legen", new Skills.Optional(b.storeTask(c, GearSet::bulky), "Tas legen voor het enchanten")); return Skills.Status.BUSY; }
        if (!gearDone && f("enchanten") < 2) { var g = new Gear(b, pcs, only(), !st.extra, Long.MAX_VALUE); g.picks = picks(); start("enchanten", g); return Skills.Status.BUSY; }
        if (!gearDone) return Skills.Status.fail("Het enchanten van set " + (st.klaar + 1) + " lukte niet" + (st.diamond ? ". " : ", dus ik maak er geen netherite van. ") + String.join("; ", missing(c)) + ". Zeg \"" + AiSpeler.prefix() + " verder\" om het nog eens te proberen.");
        // 3. Naar netherite.
        if (!st.diamond && !netheriteDone && f("netherite") < 2) { start("netherite", new Gear.Netherite(b, pcs, part ? s -> ofSet(s) && complete(s) : only(), !st.extra)); return Skills.Status.BUSY; }
        // Nog niet alles? Een nieuwe ronde lost vaak op wat eerst door een toeval mislukte.
        int gedaan = pcs.size() - todo; boolean winst = gedaan > bestNeth; bestNeth = Math.max(bestNeth, gedaan);
        if (todo > 0 && part && (st.ronde + 1 < MAX_ROUNDS || winst)) {
            part = false; redo = true; st.ronde++; gearDone = netheriteDone = false; bestScore = -1; noGain = 0; fails.clear(); save();
            Log.d("GEARSET", "nog " + todo + " stukken niet af: weer enchanten, ronde " + (st.ronde + 1));
            return Skills.Status.BUSY;
        }
        if (todo > 0 && !st.reisKlaar && st.ronde + 1 < MAX_ROUNDS && !late && (stock(c, TEMPLATE) > 0 && scrapAll(c) >= 4 || need > 0 && stock(c, DIAMOND) >= diaNeed && diaNeed > 0)) {
            st.ronde++; gearDone = netheriteDone = false; fails.clear(); save();
            Log.d("GEARSET", "nog " + todo + " stukken niet af: ronde " + (st.ronde + 1));
            return Skills.Status.BUSY;
        }
        // Mijn eigen set is pas klaar als alles netherite is (28-12: "klaar" met 9 stukken diamond, en toen door met iets anders).
        if (!st.extra && !st.diamond && !picks() && todo > 0) { save(); return Skills.Status.fail("Mijn netherite set is nog niet af: " + gedaan + " van de " + pcs.size() + " stukken zijn netherite. " + String.join("; ", problems) + ". Zeg \"" + AiSpeler.prefix() + " verder\" om door te gaan."); }
        // Wat staat er nu? Pas vastleggen vóór het afleveren.
        var sb = new StringBuilder(); int neth = 0, any = 0;
        for (var s : Gear.assign(c, pcs, only())) if (s != null) { any++; if (Gear.id(s).contains("netherite")) neth++; sb.append(sb.isEmpty() ? "" : ", ").append(Gear.id(s).replace("minecraft:", "").replace('_', ' ')).append(" [").append(Stations.enchants(s)).append("]"); }
        if (any == 0) return Skills.Status.fail("Van set " + (st.klaar + 1) + " is niets gelukt. " + String.join("; ", problems) + ". Zeg \"" + AiSpeler.prefix() + " verder\" om het nog eens te proberen.");
        st.sets.add((st.diamond ? any : neth) + " van " + pcs.size() + (st.diamond ? " diamond: " : " netherite: ") + sb);
        Log.d("GEARSET", "set " + (st.klaar + 1) + " klaar: " + st.sets.getLast());
        st.afleveren = true; fails.clear(); save();
        return Skills.Status.BUSY;
    }
    private boolean fetched;
    private void remember() {
        var c = Minecraft.getInstance(); if (c.player == null || st.afleveren) return;
        var now = new ArrayList<String>();
        for (var s : Gear.assign(c, pcs(), only())) if (s != null && s.isEnchanted()) now.add(sig(s));
        // Alleen als ik er minstens evenveel zie: liggen ze even in een kist, dan blijft staan wat ik zoek.
        if (st.stukken == null || now.size() >= st.stukken.size()) st.stukken = now;
    }
    /** Hoort dit stuk uit een kist bij de set? Alleen precies wat ik opschreef en zelf maakte, en niet als timon er zo een had. */
    static boolean belongs(List<String> known, String sig, int made, int own) { return known != null && known.contains(sig) && made > 0 && own == 0; }
    /** Verder na een onderbreking: liggen de stukken van de set in een kist bij de base (opgeborgen voor een andere klus), dan
     * eerst die pakken. Anders begon hij opnieuw met minen en craften. */
    private Skills.Task fetchSet(Minecraft c, List<String> pcs) {
        if (!st.extra || st.thuis || b.home() == null || st.stukken == null || st.stukken.isEmpty()) return null;
        var got = Gear.assign(c, pcs, only()); var miss = new ArrayList<String>();
        for (int k = 0; k < got.length; k++) if (got[k] == null) miss.add(pcs.get(k));
        if (miss.isEmpty()) return null;
        var boxes = new LinkedHashMap<BlockPos, Integer>();
        for (var id : new LinkedHashSet<>(miss)) for (var at : b.chestsWith(c, id, 3000)) if (at.distSqr(b.home()) < 100 * 100) boxes.merge(at, 1, Integer::sum);
        var order = new ArrayList<>(boxes.keySet()); order.sort(Comparator.comparingInt(at -> -boxes.get(at)));
        var seq = new ArrayList<Skills.Task>(); var want = List.copyOf(st.stukken == null ? List.of() : st.stukken);
        for (var at : order.stream().limit(6).toList()) seq.add(new Skills.Later("Stukken van de set ophalen", () -> {
            var mc = Minecraft.getInstance(); var have = Gear.assign(mc, pcs, only()); var left = new ArrayList<String>();
            for (int k = 0; k < have.length; k++) if (have[k] == null) left.add(pcs.get(k));
            if (left.isEmpty()) return new Skills.Wait(0);
            return new Skills.Optional(new Skills.Chest(at, true, s -> left.contains(Gear.id(s)) && s.isEnchanted()
                && belongs(want, sig(s), Owned.made(Owned.sig(s)), st.eigen.getOrDefault(sig(s), 0)), left.size(), "Stukken van de set pakken").enchantedToo(), "Stukken van de set");
        }));
        Log.d("GEARSET", "van de set mis ik " + miss.size() + " stukken; ik kijk in " + seq.size() + " kisten");
        return seq.isEmpty() ? null : new Skills.Seq(seq);
    }
    private boolean ready; private BlockPos putBox; private int putBefore;
    private static int count(Minecraft c, java.util.function.Predicate<ItemStack> p) { int n = 0; for (var s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty() && p.test(s)) n++; return n; }
    private static ItemStack wornAt(Minecraft c, net.minecraft.world.entity.EquipmentSlot sl) { return c.player.getItemBySlot(sl); }
    /** Vóór de nether: mijn eigen gear in een kist bij de base, de nieuwe diamond set aan, en een losse diamond pickaxe mee.
     * Null = klaar om te gaan. Lukt het niet, dan gaat de reis niet door en krijg ik mijn eigen gear terug. */
    private Skills.Status prepareTrip(Minecraft c, List<String> pcs) {
        if (f("eigen gear uittrekken") >= 3 || f("eigen gear wegleggen") >= 6 || f("werk-pickaxe") >= 2) return cancelTrip("ik kreeg mijn eigen gear niet veilig in een kist of had geen losse pickaxe");
        if (putBox != null) { // telde het? Pas dan onthoud ik de kist.
            if (count(c, this::own) < putBefore) { if (st.thuisKisten.stream().noneMatch(k -> k[0] == putBox.getX() && k[1] == putBox.getY() && k[2] == putBox.getZ())) st.thuisKisten.add(new int[] { putBox.getX(), putBox.getY(), putBox.getZ() }); }
            else { fullBoxes.add(putBox); fails.merge("eigen gear wegleggen", 1, Integer::sum); }
            putBox = null; save(); return Skills.Status.BUSY;
        }
        var home = b.home();
        if (home != null && c.player.blockPosition().distSqr(home) > 32 * 32 && f("naar de base") < 3) { fails.merge("naar de base", 1, Integer::sum); start("naar de base", Skills.travel(c, home, "de base")); return Skills.Status.BUSY; }
        // De hele nieuwe armor moet er zijn, anders sta ik daar zonder bescherming.
        if (st.armor) for (var p : pcs) if (Gear.armor(p) && Gear.all(c).stream().noneMatch(s -> ofSet(s) && Gear.base(Gear.id(s)).equals(p))) return cancelTrip("de diamond armor voor de reis is niet compleet");
        if (!st.tools && count(c, s -> gearItem(s) && ofSet(s) && Gear.id(s).equals("minecraft:diamond_pickaxe")) == 0) {
            fails.merge("werk-pickaxe", 1, Integer::sum);
            start("losse pickaxe maken", b.makeTask(c, new Plan.Maak("diamond_pickaxe", 1))); return Skills.Status.BUSY;
        }
        if (Resources.Toss.free(c) < 5 && Resources.Toss.stacks(c, Gear::junk) > 1 && f("ruimte maken") < 3) { fails.merge("ruimte maken", 1, Integer::sum); start("ruimte maken", new Resources.Toss(6, Gear::junk)); return Skills.Status.BUSY; }
        if (st.armor) for (var sl : net.minecraft.world.entity.EquipmentSlot.values()) if (sl.isArmor() && !wornAt(c, sl).isEmpty() && own(wornAt(c, sl))) { start("eigen gear uittrekken", new Gear.Unwear(sl)); return Skills.Status.BUSY; }
        int mine = count(c, this::own);
        if (mine > 0) {
            putBox = b.chestNear(c, 32, fullBoxes);
            if (putBox == null) return cancelTrip("ik vind bij de base geen kist met ruimte voor je gear");
            // Eerst vastleggen, dan pas neerleggen: valt het spel uit, dan weet ik waar ik moet zoeken.
            st.thuis = true; st.reisKlaar = false; putBefore = mine;
            final var bx = putBox; if (st.thuisKisten.stream().noneMatch(k -> k[0] == bx.getX() && k[1] == bx.getY() && k[2] == bx.getZ())) st.thuisKisten.add(new int[] { bx.getX(), bx.getY(), bx.getZ() });
            save();
            b.sayGear("Ik leg je eigen gear in de kist op " + putBox.toShortString() + " en ga in de nieuwe diamond set naar de nether. Daarna trek ik je eigen gear weer aan.");
            start("eigen gear thuislaten", new Skills.Optional(new Skills.Chest(putBox, false, this::own, 64, "Eigen gear in de kist"), "Eigen gear thuislaten"));
            return Skills.Status.BUSY;
        }
        if (st.armor && c.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty()) { if (fails.merge("set aantrekken", 1, Integer::sum) > 3) return cancelTrip("ik kreeg de diamond armor niet aan"); start("set aantrekken", new Gear.Wear()); return Skills.Status.BUSY; }
        st.thuis = true; ready = true; save();
        return null;
    }
    /** Hier hak ik niet mee zolang de opdracht loopt: het stuk dat jij krijgt (en jouw stuk van dezelfde soort). Een pickaxe blokkeer ik
     * alleen als ik hem zelf voor jou maakte, want zonder pickaxe kan ik niet minen. */
    static volatile Set<String> deliver = Set.of(); static volatile boolean one;
    static boolean reserved(Minecraft c, ItemStack s) {
        return Owned.active() && s.isDamageableItem() && deliver.contains(Gear.id(s)) && (one && !Gear.id(s).endsWith("_pickaxe") || Owned.enchanted(s) && Owned.owns(c, s));
    }
    /** Wat een mijnreis alleen maar vol maakt: eten boven de grootste stapel, en wat de opdracht niet gebruikt. */
    static boolean bulky(ItemStack s) { return needless(s) || Resources.Dig.waste(s) || bulk(Gear.id(s)); }
    /** Handelsvoorraad die ik zo weer uit een kist haal (28-12: 13 stacks iron_ingot, 36 mijnreizen met een volle tas). */
    static boolean bulk(String id) { return id.matches("minecraft:(iron_ingot|iron_block|raw_iron|gold_ingot|.*_planks|.*_log|coal|charcoal|paper|leather|bookshelf)"); }
    static boolean needless(ItemStack s) {
        if (s.isEmpty() || s.isDamageableItem() || Skills.shulker(s) || Owned.enchanted(s) || Resources.Dig.stone(s)) return false;
        if (!Skills.food(s)) return !needed(Gear.id(s));
        ItemStack best = null; var p = Minecraft.getInstance().player; if (p == null) return false;
        for (var x : p.getInventory().getNonEquipmentItems()) if (!x.isEmpty() && Skills.food(x) && (best == null || x.getCount() > best.getCount())) best = x;
        return s != best;
    }
    static boolean needed(String id) {
        return id.matches("minecraft:(diamond|lapis_lazuli|emerald|book|bookshelf|.*_ingot|raw_iron|iron_block|netherite_.*|ancient_debris|coal|charcoal|crafting_table|furnace|blast_furnace|flint_and_steel|stick|torch|chest|.*_planks|.*_log|.*bucket|totem_of_undying|ender_pearl|paper|leather)");
    }
    private final Set<BlockPos> fullBoxes = new HashSet<>();
    private Skills.Status cancelTrip(String why) { problems.add("geen nether-reis: " + why); Log.d("GEARSET", "nether-reis gaat niet door: " + why); st.reisKlaar = true; save(); return Skills.Status.BUSY; }
    /** De set weer uit, mijn eigen gear uit de kist en aan. */
    private Skills.Status ownBack(Minecraft c) {
        // Na een onderbreking nog in de nether: eerst terug.
        if (b.dim().endsWith("the_nether") && f("terug uit de nether") < 3) { var bk = Resources.Nether.back(c); if (bk != null) { fails.merge("terug uit de nether", 1, Integer::sum); start("terug naar de overworld", bk); return Skills.Status.BUSY; } }
        var home = b.home();
        if (st.thuisKisten.isEmpty()) { st.thuis = false; st.reisKlaar = gearDone; save(); return Skills.Status.BUSY; }
        var box = st.thuisKisten.getFirst(); var at = new BlockPos(box[0], box[1], box[2]);
        if (home == null || f("eigen gear ophalen") >= 4) return Skills.Status.fail("Ik kreeg je eigen gear niet terug. Hij ligt in de kist op " + at.toShortString() + ". Zeg \"" + AiSpeler.prefix() + " verder\" om het nog eens te proberen.");
        if (Resources.Toss.free(c) < 10 && Resources.Toss.stacks(c, Books) > 1 && f("ruimte terug") < 3) { fails.merge("ruimte terug", 1, Integer::sum); start("ruimte maken", new Resources.Toss(14, Books)); return Skills.Status.BUSY; }
        if (st.armor && f("set uittrekken") < 3) for (var sl : net.minecraft.world.entity.EquipmentSlot.values()) if (sl.isArmor() && !wornAt(c, sl).isEmpty() && !own(wornAt(c, sl))) { start("set uittrekken", new Gear.Unwear(sl)); return Skills.Status.BUSY; }
        int have = 0, want = 0;
        for (var e : st.eigen.entrySet()) { want += e.getValue(); have += Math.min(e.getValue(), (int) Gear.all(c).stream().filter(s -> s.isDamageableItem() && sig(s).equals(e.getKey())).count()); }
        if (have < want) {
            int k = f("eigen gear ophalen"); fails.merge("kist", 1, Integer::sum);
            if (f("kist") > st.thuisKisten.size()) { fails.remove("kist"); fails.merge("eigen gear ophalen", 1, Integer::sum); }
            var q = st.thuisKisten.get(Math.floorMod(f("kist") + k, st.thuisKisten.size())); var qp = new BlockPos(q[0], q[1], q[2]);
            Log.d("GEARSET", "eigen gear terug: " + have + " van " + want + ", kist " + qp.toShortString());
            start("eigen gear terugpakken", new Skills.Optional(new Skills.Chest(qp, true, s -> s.isDamageableItem() && st.eigen.containsKey(sig(s)), want - have, "Eigen gear terugpakken").enchantedToo(), "Eigen gear terugpakken"));
            return Skills.Status.BUSY;
        }
        var wear = new Gear.Wear(); wear.what = this::own;
        st.thuis = false; st.reisKlaar = gearDone; st.thuisKisten.clear(); ready = false; save();
        start("eigen gear aantrekken", wear);
        return Skills.Status.BUSY;
    }
    private static final java.util.function.Predicate<ItemStack> Books = Gear.Books::drop;
    private boolean put;
    private static final String PLEK = "in de gevraagde kist leggen";
    private boolean rest;
    private Skills.Status deliver(Minecraft c, List<String> pcs) {
        // Mijn books en reservestukken in mijn eigen opslag, niet bij de set en niet in timons kisten.
        if (!rest && !picks()) {
            rest = true; var main = new HashSet<String>();
            for (var s : Gear.assign(c, pcs, only())) if (s != null) main.add(Owned.sig(s));
            java.util.function.Predicate<ItemStack> over = s -> (OwnStore.book(s) || gearItem(s)) && Owned.made(Owned.sig(s)) > 0 && !main.contains(Owned.sig(s));
            if (!st.geplaatst && count(c, over) > 0) { start("rest in mijn eigen opslag", new Skills.Optional(new OwnStore(b, over), "Books en reservestukken opbergen")); return Skills.Status.BUSY; }
        }
        // Eén stuk voor een vaste kist of shulker: precies daarin. De reservestukken gaan daarna in gewone opslag.
        if (st.stuk != null && st.plek != null && !st.geplaatst && f(PLEK) < 3) {
            var main = Gear.assign(c, pcs, only())[0]; var pc = Plan.coords(st.plek);
            var box = pc != null ? new BlockPos(pc.x(), pc.y(), pc.z()) : b.chestNear(c, st.plek);
            if (main != null && box != null) {
                if (c.player.blockPosition().distSqr(box) > 48 * 48 && f("naar de kist") < 3) { fails.merge("naar de kist", 1, Integer::sum); start("naar de kist", Skills.travel(c, box, "de kist")); return Skills.Status.BUSY; }
                String k = Owned.sig(main);
                start(PLEK, new Skills.Chest(box, false, s -> Owned.sig(s).equals(k) && ofSet(s), 1, "De " + Gear.nice(st.stuk) + " in de kist").strict()); return Skills.Status.BUSY;
            }
            fails.put(PLEK, 3); problems.add("ik kon niet bij de kist (" + st.plek + "), dus hij gaat in gewone opslag");
        }
        if (st.extra) {
            int left = Gear.mine(c, this::ofSet).size();
            if (left > 0 && f("afleveren") < 4) {
                var home = b.home();
                if (home != null && c.player.blockPosition().distSqr(home) > 48 * 48 && f("naar de base") < 3) { start("naar de base", Skills.travel(c, home, "de base")); return Skills.Status.BUSY; }
                fails.merge("afleveren", 1, Integer::sum);
                start("in een kist leggen", new Skills.Optional(b.gearStore(c, this::ofSet), "Set afleveren"));
                return Skills.Status.BUSY;
            }
            if (left > 0) problems.add(left + " stukken kreeg ik niet in een kist; die heb ik nog bij me");
        }
        rest = false; st.geplaatst = false; st.klaar++; Owned.start(null); // afgeleverd: vanaf nu van timon
        b.sayGear("Set " + st.klaar + " van " + st.aantal + " is klaar in " + minutes(System.currentTimeMillis() - st.setBegin) + (st.extra ? "; hij ligt in de kist." : ".")
            + (st.stuk != null && put ? " De " + Gear.nice(st.stuk) + " ligt in de kist bij " + st.plek + "." : "") + (problems.isEmpty() ? "" : " Niet gelukt: " + String.join("; ", problems) + "."));
        Log.d("TIJD", "set " + st.klaar + " totaal: " + (System.currentTimeMillis() - st.setBegin) / 1000 + " s");
        st.afleveren = false; st.ronde = 0; st.setBegin = System.currentTimeMillis(); st.stukken = new ArrayList<>(); st.reisKlaar = false; ready = false; gearDone = netheriteDone = false; noGain = 0; bestScore = -1; redo = false; fails.clear(); problems.clear();
        save();
        if (st.klaar < st.aantal) return Skills.Status.BUSY;
        Owned.changed = null; Gear.wish = null; Resources.Kit.diamondPick = false;
        vergeet();
        var times = new ArrayList<String>(); st.tijd.forEach((k, v) -> { if (v >= 30_000) times.add(k + " " + minutes(v)); });
        for (var s : st.sets) Log.d("GEARSET", s);
        return Skills.Status.done(st.aantal + (st.aantal == 1 ? " set" : " sets") + " gemaakt in " + minutes(System.currentTimeMillis() - st.begin) + (times.isEmpty() ? "" : " (" + String.join(", ", times) + ")") + ".");
    }

    /** Eén template erbij: 7 diamonds, 1 netherrack en 1 template. */
    static final class DupTemplate implements Skills.Task {
        private final Brain b; private Skills.Task sub; private int start = -1; private final Set<String> got = new HashSet<>(); private boolean crafted;
        DupTemplate(Brain b) { this.b = b; }
        public String titel() { return "Netherite upgrade template bijmaken" + (sub != null ? ": " + sub.titel() : ""); }
        public void reset() { if (sub != null) sub.reset(); }
        /** Het recept met zichzelf erin (dat verdubbelt), of null. */
        static Crafting.Recipe recipe(List<Crafting.Recipe> all) {
            if (all != null) for (var r : all) if (r.cells().stream().anyMatch(cell -> cell.contains(TEMPLATE)) && r.cells().stream().anyMatch(cell -> cell.contains(DIAMOND))) return r;
            return null;
        }
        static List<String> chosen(Crafting.Recipe r) {
            var out = new ArrayList<String>();
            for (var cell : r.cells()) out.add(cell.isEmpty() ? "" : cell.contains(TEMPLATE) ? TEMPLATE : cell.contains(DIAMOND) ? DIAMOND : cell.getFirst());
            return out;
        }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (start < 0) start = Skills.count(c, Skills.item(TEMPLATE));
            if (sub != null) {
                var s = sub.tick(c, h);
                if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
                sub = null;
                if (s.state() == Skills.State.MISLUKT) return s;
                if (crafted) return Skills.Status.done("");
                return Skills.Status.BUSY;
            }
            var r = recipe(Recipes.all(c).get(TEMPLATE));
            if (r == null) return Skills.Status.fail("Ik ken het recept voor de netherite upgrade template niet.");
            var ch = chosen(r); var need = new LinkedHashMap<String, Integer>();
            for (var id : ch) if (!id.isEmpty()) need.merge(id, 1, Integer::sum);
            for (var e : need.entrySet()) {
                int miss = e.getValue() - Skills.count(c, Skills.item(e.getKey()));
                if (miss <= 0) continue;
                if (!got.add(e.getKey())) return Skills.Status.fail("Ik mis " + miss + "x " + e.getKey().replace("minecraft:", "") + " voor een template.");
                var t = b.fetchTask(c, e.getKey(), miss, e.getKey().equals(TEMPLATE) ? 500 : 3000);
                if (t == null) return Skills.Status.fail("Ik ken geen kist met " + e.getKey().replace("minecraft:", "") + " (nodig voor een template).");
                sub = t; return Skills.Status.BUSY;
            }
            crafted = true;
            sub = new Workbench.Craft(new Crafting.Step(r, 1, ch));
            return Skills.Status.BUSY;
        }
    }
}
