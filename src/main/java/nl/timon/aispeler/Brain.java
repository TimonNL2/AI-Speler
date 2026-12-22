package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.InventoryMenu;
import java.util.*;
import java.util.function.Consumer;

/** Voert een gecontroleerd plan uit, stap voor stap, en regelt zelf de bijzaken: eten bij honger, een volle
 * inventaris wegbrengen en weer verdergaan. De veiligheid wint altijd: bij gevaar stopt hij, bij jouw invoer pauzeert hij. */
public final class Brain {
    private static volatile boolean playing;
    /** True zolang de AI het spel bedient. Dan pauzeert Minecraft niet bij focusverlies. */
    public static boolean playing() { return playing || AiSpeler.external(); }

    final Hands hands = new Hands();
    private final Consumer<String> say;
    private Plan plan;
    private int step;
    private Skills.Task task;
    private final Deque<Skills.Task> extra = new ArrayDeque<>();
    private boolean paused;
    private String info = "";
    private Memory memory;
    private String dim = "";
    private int idle;

    Brain(Consumer<String> say) { this.say = say; }

    /** Laat het taalmodel meedenken als een stap mislukt: krijgt de stap en de reden, true als het gaat nadenken. */
    java.util.function.BiPredicate<String, String> helper;
    private boolean waitingHelp; private int rethinks; private String failedMsg;
    boolean waitingHelp() { return waitingHelp; }
    /** Het taalmodel had een oplossing: die stappen eerst, daarna de rest van het plan na de mislukte stap. */
    void helped(Plan p) {
        if (plan == null || !waitingHelp) return;
        waitingHelp = false;
        var steps = new ArrayList<>(p.steps());
        steps.addAll(plan.steps().subList(Math.min(step + 1, plan.steps().size()), plan.steps().size()));
        plan = new Plan(steps, plan.uitleg(), null); step = 0; task = null; extra.clear(); hands.settle();
        say.accept("Nieuwe aanpak: " + p.steps().stream().map(Plan.Step::titel).reduce((a, b) -> a + " → " + b).orElse("")
            + (p.uitleg() == null || p.uitleg().isBlank() ? "" : " (" + p.uitleg() + ")"));
    }
    /** Geen oplossing: pauzeren zoals vroeger, met de reden. */
    void unhelped(String extraInfo) {
        if (!waitingHelp) return;
        waitingHelp = false;
        pause(failedMsg + (extraInfo == null || extraInfo.isBlank() ? "" : " " + extraInfo));
    }

    boolean active() { return plan != null; }
    boolean paused() { return paused; }
    String status() {
        if (plan == null) return "";
        String t = !extra.isEmpty() ? extra.peek().titel() : task != null ? task.titel() : "";
        return (paused ? "gepauzeerd • " : waitingHelp ? "denkt na • " : "") + "stap " + Math.min(step + 1, plan.steps().size()) + "/" + plan.steps().size() + (t.isEmpty() ? "" : " • " + t);
    }
    String info() { return info; }
    Plan plan() { return plan; }
    int step() { return step; }

    void start(Plan p, Memory m) {
        stopQuiet(Minecraft.getInstance());
        plan = p; step = 0; task = null; paused = false; memory = m; info = ""; hands.settle();
        say.accept("Ik begin: " + p.steps().stream().map(Plan.Step::titel).reduce((a, b) -> a + " → " + b).orElse(""));
    }
    void pause(String why) {
        if (plan == null || paused) return;
        paused = true; release();
        say.accept(why);
    }
    void resume() {
        if (plan == null) { say.accept("Er is geen taak om te hervatten."); return; }
        paused = false; idle = 0; hands.settle();
        if (task != null) task.reset();
        for (var t : extra) t.reset();
        say.accept("Ik ga verder.");
    }
    void skip() {
        if (plan == null) return;
        extra.clear(); task = null; step++; paused = false; hands.settle();
        say.accept("Stap overgeslagen.");
    }
    void stop(String why) { if (plan != null) { stopQuiet(Minecraft.getInstance()); say.accept(why); } }
    /** Zonder melding stoppen (de AI die zelf speelt kiest zelf wat hij nu doet). */
    void abandon() { stopQuiet(Minecraft.getInstance()); }
    private void stopQuiet(Minecraft c) {
        plan = null; task = null; extra.clear(); paused = false; waitingHelp = false; rethinks = 0; release();
    }
    void release() {
        var c = Minecraft.getInstance();
        hands.releaseAll(c);
        playing = false; Recorder.botActive = false;
    }

    private boolean pauseFocusOff;
    void tick(Minecraft c, Memory m, String dimension) {
        memory = m; dim = dimension;
        // Doorspelen als je naar een ander programma gaat: zolang ik bezig ben opent Minecraft dan geen pauzemenu.
        boolean busy = plan != null && !paused && !waitingHelp;
        if (busy && c.options.pauseOnLostFocus) { c.options.pauseOnLostFocus = false; pauseFocusOff = true; }
        else if (!busy && pauseFocusOff) { c.options.pauseOnLostFocus = true; pauseFocusOff = false; }
        if (busy && !c.isWindowActive() && c.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen) Hands.closeScreen(c);
        if (plan == null || paused || waitingHelp) { if (playing) release(); return; }
        var p = c.player;
        if (p == null || !p.isAlive()) { stop("Ik ben gestopt: de speler is er niet meer."); return; }
        // Veiligheid eerst.
        if (p.getHealth() <= 6) { stop("Noodstop: weinig levens (" + (int) p.getHealth() + "). Neem het over."); return; }
        if (p.isInLava() || p.isOnFire() && !p.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE)) { stop("Noodstop: vuur of lava."); return; }
        if (p.isUnderWater() && p.getAirSupply() < 90) { stop("Noodstop: bijna geen lucht meer."); return; }
        var screen = c.gui.screen();
        // Alleen zonder open menu: anders telt typen in de chat als overnemen.
        if (screen != null) hands.settle();
        if (screen == null && hands.humanInput(c)) { pause("Je nam het over (" + hands.reason + "), dus ik pauzeer. Zeg \"" + AiSpeler.prefix() + " verder\" om door te gaan."); return; }
        boolean ownScreen = screen instanceof AbstractContainerScreen<?>;
        if (screen != null && !ownScreen) {
            // Chat of pauzemenu open: niets doen tot het weer dicht is.
            hands.releaseAll(c); playing = false; Recorder.botActive = false;
            if (screen instanceof ChatScreen) return;
            if (++idle > 20 * 60) pause("Er staat al een minuut een menu open. Ik pauzeer.");
            return;
        }
        idle = 0;
        playing = true; Recorder.botActive = true;
        Hands.fallback(c);

        // Bijzaken: eten.
        int food = p.getFoodData().getFoodLevel();
        if (extra.isEmpty() && (food <= 6 || food <= 14 && p.getHealth() < 14) && Skills.count(c, Skills::food) > 0 && !(task instanceof Skills.Eat))
            extra.push(new Skills.Eat());

        // Bijzaken: gereedschap bijna op en er is een xp-farm bekend: eerst repareren, daarna terug en verder.
        if (extra.isEmpty() && repairWait-- <= 0) { repairWait = 100; repair(c, false); }

        Skills.Task run = !extra.isEmpty() ? extra.peek() : current(c);
        if (run == null) return;
        Skills.Status s;
        try { s = run.tick(c, hands); }
        catch (RuntimeException e) { AiSpeler.LOG.error("Vaardigheid mislukt", e); stop("Er ging iets mis: " + e.getClass().getSimpleName() + ". Zie logs/latest.log."); return; }
        switch (s.state()) {
            case BEZIG -> {}
            case KLAAR -> {
                hands.releaseAll(c);
                if (!extra.isEmpty()) extra.pop();
                else { if (!s.info().isEmpty()) say.accept(s.info()); task = null; step++; rethinks = 0; }
            }
            case MISLUKT -> {
                hands.releaseAll(c);
                if (!extra.isEmpty()) { extra.pop(); if (!s.info().isEmpty()) say.accept(s.info()); }
                else {
                    failedMsg = "Dit lukte niet: " + s.info() + " Zeg \"" + AiSpeler.prefix() + " verder\" om het opnieuw te proberen, \""
                        + AiSpeler.prefix() + " overslaan\" voor de volgende stap of \"" + AiSpeler.prefix() + " stop\".";
                    // Eerst zelf nadenken (taalmodel, met jouw eigen oplossingen als voorbeeld); intussen staat hij stil.
                    if (rethinks < 2 && helper != null && helper.test(run.titel(), s.info())) {
                        rethinks++; waitingHelp = true; release();
                        say.accept("Dat lukte niet (" + s.info() + "). Ik bedenk een andere aanpak…");
                    } else pause(failedMsg);
                }
            }
            case OPSLAG_NODIG -> storage(c);
        }
    }

    private int repairWait;
    private final Set<String> warnedWorn = new HashSet<>();
    /** Versleten gereedschap met Mending en een bekende xp-farm: erheen, mobs slaan tot het weer heel is, terug.
     * Met asked=true (opdracht "repareer") ook zonder dat het bijna op is, en met uitleg als het niet kan. */
    boolean repair(Minecraft c, boolean asked) {
        if (memory == null) return false;
        var inv = c.player.getInventory();
        net.minecraft.world.item.ItemStack worst = null;
        for (int i = 0; i < 36; i++) {
            var s = inv.getItem(i);
            if (s.isEmpty() || !s.isDamageableItem() || s.getDamageValue() == 0) continue;
            boolean need = asked ? !Skills.repaired(s.getMaxDamage(), s.getDamageValue()) : Skills.worn(s.getMaxDamage(), s.getDamageValue());
            if (!need) continue;
            if (!Skills.mending(s)) {
                if (warnedWorn.add(itemId(s))) say.accept(s.getHoverName().getString() + " is bijna kapot en heeft geen Mending; dat kan ik in de xp-farm niet repareren.");
                continue;
            }
            if (worst == null || (double) s.getDamageValue() / s.getMaxDamage() > (double) worst.getDamageValue() / worst.getMaxDamage()) worst = s;
        }
        if (worst == null) { if (asked) say.accept("Niets te repareren: geen beschadigd gereedschap met Mending."); return false; }
        Memory.Place farm = null; String farmName = null;
        for (var e : memory.places().entrySet())
            if (Skills.xpFarm(e.getKey()) && e.getValue().dim().equals(dim)) { farm = e.getValue(); farmName = e.getKey(); break; }
        if (farm == null) { // een plek waar je xp krijgt (zelf ontdekt of meegekeken), ook als hij anders heet
            String n = memory.spotFor("xp", dim);
            if (n != null && memory.place(n) != null) { farm = memory.place(n); farmName = n; }
        }
        if (farm == null) {
            if (asked || warnedWorn.add("farm")) say.accept(worst.getHoverName().getString() + " is bijna op. Ga in je xp-farm staan en zeg \"" + AiSpeler.prefix() + " onthoud xp farm\", dan ga ik daar voortaan zelf repareren.");
            return false;
        }
        hands.releaseAll(c);
        var back = c.player.blockPosition();
        if (!asked) extra.push(Skills.travel(c, back, "terug naar het werk"));
        var spot = memory.spot(farmName);
        extra.push(new Skills.Repair(worst.getItem(), spot));
        if (spot != null && spot.dim().equals(dim)) extra.push(new Skills.Assume(spot));
        extra.push(Skills.travel(c, new BlockPos(farm.x(), farm.y(), farm.z()), farmName));
        say.accept(worst.getHoverName().getString() + " is bijna op. Ik ga naar " + farmName + " om te repareren" + (asked ? "." : " en kom daarna terug."));
        return true;
    }

    /** Inventaris vol: alles gesorteerd wegbrengen (elk item naar een kist waar het al in zit, de rest naar "opslag")
     * en terugkeren. */
    private void storage(Minecraft c) {
        hands.releaseAll(c);
        var back = c.player.blockPosition();
        // Dichtstbijzijnde kisten (48 blokken). Zijn die er niet: een shulker uit je inventaris of een nieuwe kist neerzetten.
        if (nearest(back.getX(), back.getZ(), 48, null) == null && stashHere(c, true)) return;
        if (!sortAway(c, back, true)) { pause("Mijn inventaris is vol. Zeg \"" + AiSpeler.prefix() + " onthoud opslag\" bij je kist en open hem een keer, dan breng ik spullen daar voortaan zelf heen."); return; }
        say.accept("Inventaris vol. Ik breng alles gesorteerd naar de kisten en kom terug.");
    }
    /** Geen kist in de buurt: een shulker met ruimte neerzetten, vullen en weer oppakken, of een kist uit je inventaris
     * neerzetten en vullen (die onthoudt hij dan). */
    boolean stashHere(Minecraft c, boolean returnAfter) {
        var p = c.player; var inv = p.getInventory();
        var spot = Skills.freeSpot(c);
        if (spot == null) return false;
        var keep = (java.util.function.Predicate<net.minecraft.world.item.ItemStack>) s -> !Skills.tool(s) && !Skills.food(s) && !Skills.shulker(s);
        boolean hasShulker = false, hasChest = false;
        for (int i = 0; i < 36; i++) {
            var s = inv.getItem(i);
            if (s.isEmpty()) continue;
            if (Skills.shulker(s) && Skills.shulkerRoom(s) > 0) hasShulker = true;
            if (itemId(s).equals("minecraft:chest") || itemId(s).equals("minecraft:barrel")) hasChest = true;
        }
        if (!hasShulker && !hasChest) return false;
        var back = p.blockPosition();
        if (returnAfter) extra.push(Skills.travel(c, back, "terug naar het werk"));
        if (hasShulker) {
            // Weer oppakken: kapotmaken en het item oprapen.
            extra.push(Skills.area(spot, spot, s -> BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().endsWith("shulker_box"), "Shulker weer oppakken"));
            extra.push(new Skills.Chest(spot, false, keep, Integer.MAX_VALUE, "In de shulker leggen"));
            extra.push(new Skills.PlaceAt(spot, s -> Skills.shulker(s) && Skills.shulkerRoom(s) > 0, "shulker"));
            say.accept("Geen kist in de buurt: ik stop alles in een shulker en neem hem weer mee.");
        } else {
            extra.push(new Skills.Chest(spot, false, keep, Integer.MAX_VALUE, "In de nieuwe kist leggen"));
            extra.push(new Skills.PlaceAt(spot, s -> itemId(s).equals("minecraft:chest") || itemId(s).equals("minecraft:barrel"), "kist"));
            say.accept("Geen kist in de buurt: ik zet er een neer bij " + spot.toShortString() + " en leg alles erin.");
        }
        return true;
    }
    /** Zet taken klaar om de inventaris gesorteerd in kisten te leggen. Gereedschap en eten blijven bij je. */
    boolean sortAway(Minecraft c, BlockPos back, boolean returnAfter) {
        var p = c.player;
        var items = new ArrayList<String>();
        for (var s : p.getInventory().getNonEquipmentItems())
            if (!s.isEmpty() && !Skills.tool(s) && !Skills.food(s) && !items.contains(itemId(s))) items.add(itemId(s));
        if (items.isEmpty()) return false;
        BlockPos fallback = chestNear(c, "opslag");
        var plan = sortPlan(items, id -> nearest(p.getBlockX(), p.getBlockZ(), 256, id), fallback);
        if (plan.isEmpty()) return false;
        if (returnAfter) extra.push(Skills.travel(c, back, "terug naar het werk"));
        var boxes = new ArrayList<>(plan.keySet());
        // Dichtstbijzijnde kist eerst (laatst op de stapel).
        boxes.sort(Comparator.comparingDouble((BlockPos b) -> b.distSqr(back)).reversed());
        for (var box : boxes) {
            var ids = plan.get(box);
            extra.push(new Skills.Chest(box, false, s -> ids.contains(itemId(s)), Integer.MAX_VALUE,
                "Wegleggen bij " + box.getX() + " " + box.getY() + " " + box.getZ() + ": " + String.join(", ", ids.stream().map(i -> i.replace("minecraft:", "")).limit(4).toList()) + (ids.size() > 4 ? ", ..." : "")));
        }
        return true;
    }
    /** Per kist welke items erin gaan: naar een kist waar dat item al in zit, anders naar de opslagkist (als die er is). */
    static <K> Map<K, Set<String>> sortPlan(List<String> items, java.util.function.Function<String, K> chestWith, K fallback) {
        var out = new LinkedHashMap<K, Set<String>>();
        for (String id : items) {
            K box = chestWith.apply(id);
            if (box == null) box = fallback;
            if (box != null) out.computeIfAbsent(box, k -> new LinkedHashSet<>()).add(id);
        }
        return out;
    }

    BlockPos chestNear(Minecraft c, String placeName) {
        if (memory == null) return null;
        var place = placeName == null ? null : memory.place(placeName);
        int x, z;
        if (place != null && place.dim().equals(dim)) { x = place.x(); z = place.z(); }
        else if (placeName != null && place == null && placeName.equals("opslag")) {
            x = c.player.getBlockX(); z = c.player.getBlockZ();
            // zonder plek "opslag" alleen een kist in de buurt
            var best = nearest(x, z, 32, null);
            return best;
        } else { x = c.player.getBlockX(); z = c.player.getBlockZ(); }
        return nearest(x, z, place != null ? 16 : 64, null);
    }
    private BlockPos nearest(int x, int z, int within, String item) {
        Memory.Chest best = null; long bd = (long) within * within;
        for (var ch : memory.chests()) {
            if (!ch.dim().equals(dim)) continue;
            if (item != null && ch.items().getOrDefault(item, 0) <= 0) continue;
            long d = (long) (ch.x() - x) * (ch.x() - x) + (long) (ch.z() - z) * (ch.z() - z);
            if (d <= bd) { bd = d; best = ch; }
        }
        return best == null ? null : new BlockPos(best.x(), best.y(), best.z());
    }

    private Skills.Task current(Minecraft c) {
        while (task == null) {
            if (step >= plan.steps().size()) {
                String u = plan.uitleg();
                stopQuiet(c);
                say.accept("Klaar." + (u == null || u.isBlank() ? "" : " (" + u + ")"));
                return null;
            }
            var st = plan.steps().get(step);
            task = make(c, st);
            if (task == null && plan != null && !paused) step++;
            if (plan == null || paused) return null;
        }
        return task;
    }

    private Skills.Task make(Minecraft c, Plan.Step st) {
        return switch (st) {
            // Verplaatsen gaat vliegend (zoals jij), als vliegen kan; anders lopen. Dichtbij op de grond gewoon lopen.
            case Plan.GaNaar g -> new Skills.Go(new BlockPos(g.doel().x(), g.doel().y(), g.doel().z()), g.plek());
            case Plan.Graaf g -> {
                var a = new BlockPos(g.van().x(), g.van().y(), g.van().z()); var b = new BlockPos(g.tot().x(), g.tot().y(), g.tot().z());
                if (g.blok().equals("water") || g.blok().equals("lava")) {
                    var how = memory.approach(g.blok() + " weghalen");
                    if (how != null) say.accept("Zoals jij het doet: " + how.text() + ".");
                    var drain = new Skills.Drain(a, b, g.blok().equals("lava"), Approach.mostPlaced(how));
                    var top = new BlockPos((a.getX() + b.getX()) / 2, Math.max(a.getY(), b.getY()) + 2, (a.getZ() + b.getZ()) / 2);
                    yield c.player.blockPosition().distSqr(top) > 64 ? new Skills.Seq(List.of(new Skills.Go(top, "het water"), drain)) : drain;
                }
                { var how0 = memory.approach("minen"); Skills.layer = how0 == null ? 0 : how0.laag(); }
                if (Skills.big(a, b)) {
                    var big = new Skills.BigMine(a, b, g.blok().equals("alles") ? bs -> !bs.isAir() && bs.getFluidState().isEmpty() : bs -> World.id(bs).equals("minecraft:" + g.blok()), g.titel(), say);
                    say.accept("Groot gebied: ik deel het op in " + big.count() + " stukken van hooguit 32 bij 32 en 16 hoog, van boven naar beneden, en doe ze een voor een.");
                    var how = memory.approach("minen");
                    if (how != null && how.keer() > 0) say.accept("Jouw aanpak bij minen: " + how.text() + ".");
                    yield big;
                }
                var mine = Skills.area(a, b, g.blok().equals("alles") ? s -> !s.isAir() && s.getFluidState().isEmpty() : s -> World.id(s).equals("minecraft:" + g.blok()), g.titel());
                // Eerst het terrein bekijken en naar de beste beginplek gaan (vliegend of lopend), dan van boven naar beneden.
                var r = Terrain.survey(c, a, b);
                say.accept(r.text());
                var how = memory.approach("minen");
                if (how != null && how.keer() > 0) say.accept("Jouw aanpak bij minen: " + how.text() + ".");
                yield c.player.blockPosition().distSqr(r.stand()) > 9 ? new Skills.Seq(List.of(new Skills.Go(r.stand(), "de beginplek"), mine)) : mine;
            }
            case Plan.Hak h -> new Skills.Chop(h.aantal(), h.straal());
            case Plan.Pak p -> {
                var box = nearest(c.player.getBlockX(), c.player.getBlockZ(), 256, "minecraft:" + p.item());
                if (box == null) {
                    // Geen kist, wel een farm die dit oplevert (zelf ontdekt of meegekeken)? Dan daar halen.
                    String farm = memory.spotFor("item:minecraft:" + p.item(), dim);
                    if (farm != null) {
                        var spot = memory.spot(farm);
                        say.accept("Geen kist met " + p.item() + ", maar " + farm + " levert het op. Ik ga het daar halen.");
                        yield new Skills.Seq(List.of(new Skills.Go(BlockPos.containing(spot.x(), spot.y(), spot.z()), farm), new Skills.Assume(spot), new Skills.UseSpot(spot, farm, 5 * 60)));
                    }
                    pause("Ik weet geen kist met " + p.item() + ". Open je kisten een keer, dan onthoud ik wat erin zit."); yield null;
                }
                yield new Skills.Chest(box, true, Skills.item(p.item()), p.aantal(), p.titel());
            }
            case Plan.Leg l when l.item() == null && l.plek() == null -> {
                // "In de dichtstbijzijnde kist": gesorteerd in kisten binnen 48 blokken, anders een shulker of nieuwe kist hier.
                var here = c.player.blockPosition();
                if (nearest(here.getX(), here.getZ(), 48, null) != null && sortAway(c, here, false)) yield new Skills.Wait(0);
                if (stashHere(c, false)) yield new Skills.Wait(0);
                pause("Er staat geen kist in de buurt (48 blokken) en ik heb geen shulker of kist bij me om neer te zetten."); yield null;
            }
            case Plan.Leg l -> {
                var box = l.plek() != null ? chestNear(c, l.plek()) : chestNear(c, "opslag");
                if (box == null) { pause("Ik weet geen kist om dit in te leggen. Open de kist een keer zodat ik hem ken."); yield null; }
                yield new Skills.Chest(box, false, l.item() == null ? s -> true : Skills.item(l.item()), l.item() == null ? Integer.MAX_VALUE : 2304, l.titel());
            }
            case Plan.Eet e -> new Skills.Eat();
            case Plan.Breek b -> { var at = new BlockPos(b.pos().x(), b.pos().y(), b.pos().z()); yield Skills.area(at, at, bs -> !bs.isAir() && bs.getFluidState().isEmpty(), b.titel()); }
            case Plan.Plaats pl -> {
                var at = new BlockPos(pl.pos().x(), pl.pos().y(), pl.pos().z());
                var place = new Skills.PlaceAt(at, Skills.item(pl.item()), pl.item().replace('_', ' '));
                yield c.player.getEyePosition().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(at)) < Skills.REACH - .5 ? place : new Skills.Seq(List.of(new Skills.Walk(at, 3.0, null), place));
            }
            case Plan.Maak mk -> {
                // Eerst wat ontbreekt uit de kisten halen die ik ken, dan craften (met de werkbank in de buurt of in je inventaris).
                String id = "minecraft:" + mk.item();
                var tasks = new ArrayList<Skills.Task>(); var lacking = new ArrayList<String>();
                for (var e : Skills.missing(c, id, mk.aantal()).entrySet()) {
                    String it = e.getKey().replace("minecraft:", "");
                    var box = nearest(c.player.getBlockX(), c.player.getBlockZ(), 256, e.getKey());
                    if (box == null) lacking.add(e.getValue() + "x " + it);
                    else tasks.add(new Skills.Chest(box, true, Skills.item(it), e.getValue(), "Haal " + e.getValue() + "x " + it + " uit een kist"));
                }
                if (!lacking.isEmpty()) {
                    pause("Om " + mk.aantal() + "x " + mk.item() + " te craften mis ik " + String.join(", ", lacking) + ", en ik ken geen kist waar dat in zit. Open je kisten een keer, dan onthoud ik wat erin zit.");
                    yield null;
                }
                tasks.add(new Skills.Later(mk.titel(), () -> Skills.craft(c, id, mk.aantal())));
                yield tasks.size() == 1 ? tasks.get(0) : new Skills.Seq(tasks);
            }
            case Plan.GebruikBlok gb -> new Skills.UseBlock(new BlockPos(gb.pos().x(), gb.pos().y(), gb.pos().z()));
            case Plan.Materialen m -> {
                var list = ClientMods.litematicaMaterials();
                if (list == null) { pause("Ik zie geen Litematica-schematic. Selecteer de plaatsing in Litematica (of open de materialenlijst) en zeg dan \"" + AiSpeler.prefix() + " verder\"."); yield null; }
                if (list.counting()) { pause("Litematica telt de materialen van " + list.name() + " nog. Zeg zo \"" + AiSpeler.prefix() + " verder\"."); yield null; }
                int total = list.items().values().stream().mapToInt(Integer::intValue).sum();
                say.accept("Materialen van " + list.name() + ": " + list.items().size() + " soorten, " + total + " items. Ik haal ze uit je kisten, craft wat ontbreekt en zet elk item in een eigen kist hier in de buurt.");
                yield new Gather(list.name(), list.items(), memory, dim, say);
            }
            case Plan.GebruikFarm g -> {
                var spot = memory.spot(g.naam());
                if (spot == null || !spot.dim().equals(dim)) { pause("Ik ken geen farm \"" + g.naam() + "\" in deze dimensie. Ga er staan en zeg \"" + AiSpeler.prefix() + " onthoud " + g.naam() + "\"."); yield null; }
                yield new Skills.Seq(List.of(new Skills.Go(BlockPos.containing(spot.x(), spot.y(), spot.z()), g.naam()), new Skills.Assume(spot), new Skills.UseSpot(spot, g.naam(), g.minuten() * 60)));
            }
            case Plan.Verwerk v -> {
                var link = Machines.forItem(memory.machines(), dim, v.item());
                if (link == null) { pause("Ik ken nog geen machine voor " + v.item() + ". Stop het een keer zelf in de invoerkist en haal het resultaat uit de uitvoerkist, dan leg ik het verband."); yield null; }
                String id = "minecraft:" + v.item();
                String product = link.recepten().get(id);
                var products = product != null ? Set.of(product) : new HashSet<>(link.recepten().values());
                int wait = Math.max(10, Math.min(120, (int) (v.aantal() * 1.5)));
                say.accept("Ik gebruik " + link.soort() + " (" + link.text() + ").");
                yield new Skills.Seq(List.of(
                    new Skills.Chest(new BlockPos(link.ix(), link.iy(), link.iz()), false, s -> itemId(s).equals(id), v.aantal(), "In de invoer: " + v.aantal() + "x " + v.item()),
                    new Skills.Wait(wait),
                    new Skills.Chest(new BlockPos(link.ox(), link.oy(), link.oz()), true, s -> products.contains(itemId(s)), v.aantal(), "Uit de uitvoer: " + String.join(", ", products.stream().map(x -> x.replace("minecraft:", "")).toList()))));
            }
            case Plan.Repareer r -> { repair(c, true); yield new Skills.Wait(0); }
            case Plan.Opruimen o -> { if (!sortAway(c, c.player.blockPosition(), false)) say.accept("Niets op te ruimen, of ik ken nog geen kisten. Open je kisten een keer zodat ik weet wat erin zit."); yield new Skills.Wait(0); }
            case Plan.Wacht w -> new Skills.Wait(w.seconden());
            case Plan.Toets t -> new Skills.Press(t.toets());
            case Plan.Beweeg m -> m.vliegen() ? new Skills.Fly(m.oost(), m.omhoog(), m.zuid(), m.titel())
                : new Skills.Go(c.player.blockPosition().offset(m.oost(), m.omhoog(), m.zuid()), null);
            case Plan.Onthoud o -> {
                var p = c.player.blockPosition();
                try { memory.remember(o.naam(), dim, p.getX(), p.getY(), p.getZ(), System.currentTimeMillis()); say.accept("Onthouden: " + o.naam() + "."); }
                catch (IllegalArgumentException ex) { say.accept(ex.getMessage()); }
                yield null;
            }
            case Plan.Vraag v -> {
                AiSpeler.question(v.vraag());
                pause("Vraag: " + v.vraag() + " (antwoord met \"" + AiSpeler.prefix() + " <antwoord>\")");
                step++;
                yield null;
            }
        };
    }

    static String itemId(net.minecraft.world.item.ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).toString(); }
    static boolean container(Minecraft c) {
        return c.gui.screen() instanceof AbstractContainerScreen<?> s && !(s.getMenu() instanceof InventoryMenu);
    }
}
