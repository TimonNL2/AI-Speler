package nl.timon.aispeler;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

/** Chests die ik zelf neerzette (aispeler/eigen-kisten.txt: "x y z tijd dimensie waarvoor"). Timon 31-12: "wat is dit voor een kisten
 * explosie": in één nacht 395 plekken, want met een tas vol dubbel gereedschap ging er niets in de nieuwe chest en zette hij er weer een
 * bij. Daarom: eerst een eigen chest met plek gebruiken, hooguit DAG chests per etmaal, en alleen deze lijst mag ik opruimen. */
final class OwnChests {
    private OwnChests() { }
    /** Zoveel losse chests (twee per dubbele) mag ik per etmaal uit mezelf bijzetten, waarvoor dan ook. */
    static final int DAG = 8;
    /** Afgeleid (een losse helft naast een chest van mij, niet zelf gelogd): alleen weg als hij meteen leeg is, anders gebruikt iemand hem. */
    static final String LEEG = "alleen-leeg";
    static final String VOL = "kist", VOL2 = "tweede kist (dubbelkist)";
    record Own(int x, int y, int z, LocalDateTime tijd, String dim, String why) {
        BlockPos at() { return new BlockPos(x, y, z); }
        String line() { return x + " " + y + " " + z + " " + tijd + " " + dim + " " + why; }
        /** Neergezet omdat de tas vol was (niet voor een lijst of mijn eigen opslag). */
        boolean overflow() { return why.equals(VOL) || why.equals(VOL2); }
    }
    static Own parse(String line) {
        var p = line.strip().split("\\s+", 6); if (p.length < 5) return null;
        try { return new Own(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), LocalDateTime.parse(p[3]), p[4], p.length > 5 ? p[5] : ""); } catch (RuntimeException e) { return null; }
    }
    /** Telt mee voor de daggrens: alles wat ik uit mezelf bijzet, ook doelkisten van een lijst, hun tweede helft en een kist per soort (2-1: die
     * telden niet mee). Niet: mijn eigen opslag en "plaats een chest" (naam "chest"), en een bestaande kist die ik alleen verplaats. */
    static boolean counts(String why) { return !why.equals("chest") && !why.endsWith("verplaatst") && !why.endsWith("terug"); }
    static boolean mayAdd(Collection<Own> all, LocalDateTime now) { return mayAdd(all, now, 1); }
    static boolean mayAdd(Collection<Own> all, LocalDateTime now, int n) {
        return all.stream().filter(o -> counts(o.why()) && o.tijd().isAfter(now.minusHours(24))).count() + n <= DAG;
    }
    /** Mag ik er nu n bijzetten? Is de lijst er wel maar niet te lezen, dan niet: anders telt hij vanaf nul. */
    static synchronized boolean mayAdd(int n) { var l = all(); return !unreadable && mayAdd(l, LocalDateTime.now(), n); }
    private static boolean unreadable;
    private static Path file() { try { return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("aispeler").resolve("eigen-kisten.txt"); } catch (Throwable t) { return null; } }
    static synchronized List<Own> all() {
        var out = new ArrayList<Own>(); var f = file(); unreadable = false;
        try { if (f != null && Files.exists(f)) for (var l : Files.readAllLines(f)) { var o = parse(l); if (o != null) out.add(o); } } catch (Exception e) { unreadable = true; Log.d("EIGENKIST", "lijst niet te lezen: " + e); }
        return out;
    }
    private static synchronized void write(List<Own> l) {
        var f = file(); if (f == null) return; var sb = new StringBuilder(); for (var o : l) sb.append(o.line()).append('\n');
        try { Files.createDirectories(f.getParent()); var t = f.resolveSibling("eigen-kisten.tmp"); Files.writeString(t, sb.toString()); Files.move(t, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING); } catch (Exception e) { Log.d("EIGENKIST", "lijst niet te schrijven: " + e); }
    }
    static synchronized void add(BlockPos p, String dim, String why) {
        var l = all(); if (unreadable) return; l.removeIf(o -> o.at().equals(p) && o.dim().equals(dim)); l.add(new Own(p.getX(), p.getY(), p.getZ(), LocalDateTime.now().withNano(0), dim, why)); write(l);
    }
    static synchronized void remove(BlockPos p, String dim) { var l = all(); if (!unreadable && l.removeIf(o -> o.at().equals(p) && o.dim().equals(dim))) write(l); }

    /** Mijn eigen chest in het veld (of de andere helft ervan): die beschermt geen 80 blokken om zich heen (1-1: zijn eigen chest in de mijn hield al het
     * deepslate eromheen tegen). Bij een base staan er altijd andere chests, labels of plekken die dat wel doen. */
    static boolean eigen(Collection<int[]> own, int x, int y, int z) { for (var o : own) if (o[1] == y && Math.abs(o[0] - x) + Math.abs(o[2] - z) <= 1) return true; return false; }
    private static List<int[]> plekken = List.of(); private static String plekkenDim = ""; private static long plekkenT;
    static synchronized List<int[]> plekken(String dim) { // hooguit eens per 10 s het bestand lezen
        long nu = System.currentTimeMillis(); if (nu - plekkenT > 10_000 || !dim.equals(plekkenDim)) { plekken = lees(dim); plekkenDim = dim; plekkenT = nu; } return plekken;
    }
    private static List<int[]> lees(String dim) { return all().stream().filter(o -> o.dim().equals(dim)).map(o -> new int[] { o.at().getX(), o.at().getY(), o.at().getZ() }).toList(); }
    static boolean chest(Minecraft c, BlockPos p) { return World.id(c.level.getBlockState(p)).equals("minecraft:chest"); }
    /** De andere helft van een dubbele chest, of null. */
    static BlockPos half(Minecraft c, BlockPos p) {
        var st = c.level.getBlockState(p);
        if (!(st.getBlock() instanceof net.minecraft.world.level.block.ChestBlock) || st.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) == net.minecraft.world.level.block.state.properties.ChestType.SINGLE) return null;
        return net.minecraft.world.level.block.ChestBlock.getConnectedBlockPos(p, st);
    }

    private static final Map<BlockPos, Long> USED = new HashMap<>();
    /** Een chest die ik eerder bijzette en waar nog plek in is. Dezelfde hooguit eens per 10 minuten: lukt het daar niet, dan niet eindeloos. */
    static BlockPos withRoom(Minecraft c, String dim, Predicate<BlockPos> storage) {
        BlockPos best = null; double bd = 64 * 64; long now = System.currentTimeMillis();
        for (var o : all()) {
            var p = o.at(); double d = p.distSqr(c.player.blockPosition());
            if (!o.overflow() || !o.dim().equals(dim) || d >= bd || !World.has(c.level, p) || !chest(c, p) || !storage.test(p)) continue;
            var q = half(c, p); if (q != null && (Skills.Chest.seenFull(q) || now - USED.getOrDefault(q, 0L) < 600_000)) continue;
            if (Skills.Chest.seenFull(p) || Skills.Open.UNREACHABLE.contains(p) || World.hot(c.level, p) || now - USED.getOrDefault(p, 0L) < 600_000) continue;
            bd = d; best = p;
        }
        if (best != null) USED.put(best, now);
        return best;
    }

    /** "ruim je kisten op": elke chest uit de lijst openen, de inhoud naar een andere opslagkist, nog eens kijken, en pas als hij echt leeg is
     * breken. Chests met een eigen label (een lijst, mijn eigen opslag) en alles wat niet in de lijst staat blijven staan. De lijst staat op
     * schijf, dus na een onderbreking gaat hij verder waar hij was. */
    static final class Sweep implements Skills.Task {
        private final String dim; private final Predicate<BlockPos> storage; private final java.util.function.Function<Predicate<ItemStack>, Skills.Store> store; private final Consumer<String> say; private final BlockPos home; private int far;
        private final Set<BlockPos> onlyEmpty = new HashSet<>(), listed = new HashSet<>(), skipped = new LinkedHashSet<>(), later = new LinkedHashSet<>(); private final Set<String> own = new HashSet<>(); private final List<ItemStack> boxes = new ArrayList<>();
        private Skills.Task sub; private String step = ""; private BlockPos at, other; private boolean read, empty, wasFull; private int tries, broken, stores, begin = -1, rounds;
        Sweep(String dim, Predicate<BlockPos> storage, java.util.function.Function<Predicate<ItemStack>, Skills.Store> store, Consumer<String> say, BlockPos home) { this.home = home; this.dim = dim; this.storage = storage; this.store = store; this.say = say; }
        public String titel() { return "Mijn chests opruimen (" + broken + " weg)" + (sub == null ? "" : ": " + sub.titel()); }
        public String doing() { return sub == null ? "volgende chest kiezen" : sub.doing(); }
        public void reset() { if (sub != null) sub.reset(); }
        @Override public boolean unstick(String why) { if (sub == null || at == null) return false; Log.d("KISTENWEG", "vast bij " + at.toShortString() + " (" + why + ")"); retry("vast"); return true; }
        /** Wat ik bij het begin al bij me had (gereedschap, eten, shulkers) blijft bij me; de rest komt uit de chests. */
        private boolean loot(ItemStack s) {
            if (s.isEmpty()) return false;
            if (Skills.shulker(s)) return boxes.stream().noneMatch(b -> ItemStack.isSameItemSameComponents(b, s));
            // Dubbel gereedschap zonder enchants mag wel weg: anders is er met een volle tas nooit plek.
            return !own.contains(Workbench.id(s)) || !s.isEnchanted() && Skills.tool(s) && Gather.spares(Minecraft.getInstance()).contains(s);
        }
        private void go(String k, Skills.Task t) { step = k; sub = t; }
        /** Nu niet te doen: aan het eind nog een keer, vanaf een andere plek (hooguit twee extra rondes). */
        private void retry(String why) { var a = at; skip(why); if (rounds < 2) later.add(a); }
        private void skip(String why) { Log.d("KISTENWEG", "chest " + at.toShortString() + " blijft staan: " + why); skipped.add(at); if (other != null) skipped.add(other); at = other = null; sub = null; step = ""; }
        private Skills.Task look() { read = empty = false; return new Skills.Chest(at, true, st -> !st.isEmpty(), Integer.MAX_VALUE - 1, "Chest " + at.toShortString() + " leeghalen"); }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (begin < 0) {
                var l = all(); var mid = home != null ? home : c.player.blockPosition();
                // Ver van de base is geen opslag voor de inhoud: die laat ik staan en noem ik.
                for (var o : l) if (o.dim().equals(dim)) { if (Math.hypot(o.x() - mid.getX(), o.z() - mid.getZ()) <= 200) { listed.add(o.at()); if (o.why().equals(LEEG)) onlyEmpty.add(o.at()); } else far++; }
                begin = listed.size(); if (begin == 0) return Skills.Status.done("Ik heb geen chests op mijn lijst om op te ruimen.");
                for (var s : c.player.getInventory().getNonEquipmentItems()) { if (Skills.shulker(s)) boxes.add(s.copy()); else if (Skills.tool(s) || Skills.food(s)) own.add(Workbench.id(s)); }
                say.accept("Ik ruim de chests op die ik zelf neerzette (" + begin + " op mijn lijst). De inhoud gaat eerst naar andere kisten.");
            }
            if (sub != null) {
                // Zelf in het menu kijken: het geheugen gelooft "leeg" pas na 2 seconden.
                if (step.equals("kijken") && c.gui.screen() instanceof AbstractContainerScreen<?> s && s.getMenu() instanceof net.minecraft.world.inventory.ChestMenu m && m.getStateId() > 0) {
                    read = true; empty = m.slots.stream().allMatch(q -> q.container == c.player.getInventory() || q.getItem().isEmpty()); if (!empty) wasFull = true;
                }
                // Voor er iets uit gaat: een afgeleide chest met spullen erin laat ik staan zoals hij is.
                if (step.equals("kijken") && read && !empty && (onlyEmpty.contains(at) || other != null && onlyEmpty.contains(other))) { Hands.closeScreen(c); skip("er zit iets in en het is niet zeker mijn chest"); return Skills.Status.BUSY; }
                // Tas bijna vol: dicht en eerst wegleggen, in plaats van 100 keer klikken op wat niet past.
                if (step.equals("kijken") && read && !empty && Skills.free(c) <= 1 && Resources.Toss.stacks(c, this::loot) > 0) { Hands.closeScreen(c); sub = null; return Skills.Status.BUSY; }
                var r = sub.tick(c, h);
                if (r.state() == Skills.State.BEZIG) return r;
                sub = null; boolean fail = r.state() == Skills.State.MISLUKT;
                switch (step) {
                    case "kijken" -> {
                        if (r.state() == Skills.State.OPSLAG_NODIG) { }
                        else if (fail || !read) { if (++tries >= 3) retry("ging niet open: " + r.info()); }
                        else if (!empty) { if (++tries >= 6) skip("niet leeg te krijgen"); }
                        // Er zat net nog iets in: nog een keer openen en kijken voordat ik hem breek.
                        else if (wasFull) wasFull = false;
                        else {
                            Log.d("KISTENWEG", "leeg: " + at.toShortString() + (other == null ? "" : " + " + other.toShortString()) + ", breken");
                            var list = new ArrayList<Skills.Task>();
                            for (var q : other == null ? List.of(at) : List.of(at, other)) { list.add(Skills.area(q, q, bs -> World.id(bs).equals("minecraft:chest"), "Lege chest breken")); list.add(new Skills.Optional(new Skills.PickUp(q), "Oprapen")); }
                            go("breken", new Skills.Seq(list));
                        }
                    }
                    case "breken" -> {
                        boolean weg = true;
                        for (var q : other == null ? List.of(at) : List.of(at, other)) if (chest(c, q)) weg = false; else { broken++; gone(q); }
                        if (weg) { at = other = null; if (broken % 100 < 2 && broken >= 100) Log.d("KISTENWEG", broken + " chests weg"); }
                        else if (++tries >= 4) retry("breken lukte niet: " + r.info());
                    }
                    case "wegleggen" -> { if (fail || Skills.free(c) < 6 && ++stores >= 3) return Skills.Status.fail("Ik kan de inhoud van mijn chests nergens meer kwijt (" + r.info() + "). " + broken + " chests zijn weg, de rest staat er nog."); if (Skills.free(c) >= 6) { stores = 0; tries = 0; } }
                    default -> { if (fail && ++tries >= 3) retry("ik kom er niet: " + r.info()); }
                }
                return Skills.Status.BUSY;
            }
            if (c.gui.screen() != null) { Hands.closeScreen(c); return Skills.Status.BUSY; }
            boolean carry = Resources.Toss.stacks(c, this::loot) > 0;
            if (at == null) {
                at = next(c); other = null; tries = 0; wasFull = false;
                if (at == null && !later.isEmpty()) { rounds++; Log.d("KISTENWEG", later.size() + " chests nog een keer proberen"); skipped.removeAll(later); for (var q : later) { var o = half(c, q); if (o != null) skipped.remove(o); } later.clear(); return Skills.Status.BUSY; }
                if (at == null) {
                    if (carry && stores < 3) { stores++; put(); return Skills.Status.BUSY; }
                    return Skills.Status.done(broken + " chests die ik zelf had neergezet zijn weg." + (skipped.isEmpty() ? "" : " " + skipped.size() + " laat ik staan (niet te openen, niet leeg te krijgen of met een eigen label).") + (far == 0 ? "" : " Nog " + far + " staan ver van de base."));
                }
            }
            if (Skills.free(c) < 8 && carry) { put(); return Skills.Status.BUSY; }
            if (!World.has(c.level, at) || c.player.blockPosition().distSqr(at) > 64 * 64) { go("reis", Skills.travel(c, at.above(2), "mijn chest")); return Skills.Status.BUSY; }
            if (!chest(c, at)) { gone(at); at = null; return Skills.Status.BUSY; }
            // Naast een chest zet ik nooit een nieuwe, behalve de tweede helft ervan: de andere helft is dus ook van mij.
            other = half(c, at);
            if (!storage.test(at) || other != null && !storage.test(other)) { skip("heeft een eigen label of hoort bij een machine of mijn eigen opslag"); return Skills.Status.BUSY; }
            go("kijken", look()); return Skills.Status.BUSY;
        }
        private void put() {
            var s = store.apply(this::loot); s.skip = q -> listed.contains(q) || half(Minecraft.getInstance(), q) instanceof BlockPos o && listed.contains(o);
            go("wegleggen", s);
        }
        private void gone(BlockPos q) { remove(q, dim); listed.remove(q); if (Memory.current != null) Memory.current.forgetAt(dim, q.getX(), q.getY(), q.getZ()); }
        private BlockPos next(Minecraft c) { var me = c.player.blockPosition(); return listed.stream().filter(q -> !skipped.contains(q)).min(Comparator.comparingDouble(q -> q.distSqr(me))).orElse(null); }
    }
}
