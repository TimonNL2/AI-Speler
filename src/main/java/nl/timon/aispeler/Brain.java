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
    private int defendWait, sleepCheck; private long lastSleep, foodFetch;
    private boolean paused;
    private String info = "";
    private Memory memory;
    private String dim = "";
    private int idle; private double menuMuis;

    Brain(Consumer<String> say) { this.say = s -> { Log.d("ZEGT", s); say.accept(s); }; }

    /** Laat het taalmodel meedenken als een stap mislukt: krijgt de stap en de reden, true als het gaat nadenken. */
    java.util.function.BiPredicate<String, String> helper;
    /** Meekijken: zie Coach. Het taalmodel wordt op de achtergrond gevraagd; de bot werkt intussen door. */
    final Coach coach = new Coach(); private final Coach.Watch watch = new Coach.Watch();
    java.util.function.Function<String, java.util.concurrent.CompletableFuture<String>> adviser; java.util.function.Supplier<String> describe; java.nio.file.Path coachFile;
    private java.util.concurrent.CompletableFuture<String> advising; private Set<Coach.Act> adviseFrom = Set.of();
    private BlockPos goodAt; private String goodDim = ""; private int goodCount = -1, coachInv = -1; private net.minecraft.world.phys.Vec3 coachFrom;
    private boolean waitingHelp; private int rethinks, recovering; private String failedMsg;
    boolean waitingHelp() { return waitingHelp; }
    /** Het taalmodel had een oplossing: die stappen eerst, daarna de rest van het plan na de mislukte stap. */
    void helped(Plan p) {
        if (plan == null || !waitingHelp) return;
        waitingHelp = false;
        var steps = new ArrayList<>(p.steps());
        // Geen vragen tijdens een opdracht (timon wil dat hij doorloopt): een vraag uit de nieuwe aanpak laat ik weg.
        steps.removeIf(st -> st instanceof Plan.Vraag);
        // Een nieuwe aanpak helpt de mislukte stap, maar maakt de opdracht nooit groter (24-12: een shovel werd een hele gear set).
        var asked = plan.steps(); if (steps.removeIf(st -> Plan.enlarges(st, asked))) Log.d("MEEKIJKEN", "stap uit de nieuwe aanpak weggelaten: die maakt de opdracht groter");
        // Een verre reis begint nooit vanzelf (gezien 25-12: "ga naar" een witch hut op 63.000 blokken voor string).
        var pl = Minecraft.getInstance().player;
        if (pl != null && steps.removeIf(st -> st instanceof Plan.GaNaar g && !asked.contains(g) && tooFar(g, pl.getX(), pl.getZ()))) Log.d("MEEKIJKEN", "stap uit de nieuwe aanpak weggelaten: te ver weg");
        if (steps.isEmpty()) { waitingHelp = true; unhelped(""); return; }
        // De mislukte stap daarna opnieuw: anders zei hij "Klaar" terwijl het eigenlijke werk nooit gebeurde.
        steps.addAll(plan.steps().subList(Math.min(step, plan.steps().size()), plan.steps().size()));
        var extraSteps = steps.subList(0, steps.size() - (plan.steps().size() - Math.min(step, plan.steps().size()))).stream().map(Plan.Step::titel).toList();
        recovering = extraSteps.size(); coachReset();
        plan = new Plan(steps, plan.uitleg(), null); step = 0; task = null; extra.clear(); hands.settle();
        say.accept("Nieuwe aanpak: " + String.join(" → ", extraSteps)
            + (p.uitleg() == null || p.uitleg().isBlank() ? "" : " (" + p.uitleg() + ")"));
    }
    private boolean tooFar(Plan.GaNaar g, double x, double z) {
        if (g.doel() != null) return tooFar(g.doel().x() - x, g.doel().z() - z);
        var at = g.plek() == null || memory == null ? null : memory.place(g.plek());
        return at != null && tooFar(at.x() - x, at.z() - z);
    }
    static boolean tooFar(double dx, double dz) { return Math.hypot(dx, dz) > 3000; }
    /** Geen oplossing: pauzeren zoals vroeger, met de reden. */
    void unhelped(String extraInfo) {
        if (!waitingHelp) return;
        waitingHelp = false;
        // Niet pauzeren maar doorgaan (timon 23-12): deze stap overslaan, de rest van het plan wel doen.
        partial = true; task = null; extra.clear(); step++; stepRetries = 0; coachReset(); hands.settle();
        say.accept(failedMsg.replaceAll(" Zeg \".*$", "") + (extraInfo == null || extraInfo.isBlank() ? "" : " " + extraInfo) + (plan != null && step < plan.steps().size() ? " Ik ga door met de volgende stap." : ""));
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

    // Verbinding weggevallen midden in een opdracht: onthouden, zodat "verder" (of F10) na opnieuw verbinden doorgaat.
    private Plan lostPlan; private Skills.Task lostTask; private int lostStep; private String lostWhere = ""; private long lostAt;
    void interrupted(String where) {
        if (plan == null) return;
        lostPlan = plan; lostTask = task; lostStep = step; lostWhere = where; lostAt = System.currentTimeMillis();
    }
    /** De opdracht die wegviel op deze server/wereld (binnen een uur), of null. */
    String lost(String where) {
        if (lostPlan == null || !where.equals(lostWhere) || System.currentTimeMillis() - lostAt > 3_600_000L) return null;
        return lostTask != null ? lostTask.titel() : lostPlan.steps().isEmpty() ? "opdracht" : lostPlan.steps().get(Math.min(lostStep, lostPlan.steps().size() - 1)).titel();
    }
    boolean resumeLost(String where, Memory m) {
        if (lost(where) == null || plan != null) return false;
        plan = lostPlan; step = lostStep; task = lostTask; memory = m; paused = false; idle = 0; extra.clear(); hands.settle();
        if (task instanceof Gather g) g.reconnected(m); else if (task != null) task.reset();
        lostPlan = null; lostTask = null;
        say.accept("Ik ga verder waar ik was voordat de verbinding wegviel.");
        return true;
    }
    /** Half werk dat even opzij gaat voor iets anders. */
    record Rest(Plan plan, int step, Skills.Task task, long ms, boolean oven) {
        String titel() { return task != null ? task.titel() : plan.steps().get(Math.min(step, plan.steps().size() - 1)).titel(); }
    }
    Rest opzij() {
        if (plan == null) return null;
        var r = new Rest(plan, step, task, bezigMs(), geenSmelter); stopQuiet(Minecraft.getInstance()); return r;
    }
    void hervat(Rest r, Memory m) {
        start(new Plan(r.plan().steps(), r.plan().uitleg(), null), m, true);
        step = r.step(); task = r.task(); orderT -= r.ms(); geenSmelter = r.oven();
        if (task instanceof Gather g) { g.reconnected(m); Gather.current = g; } else if (task != null) task.reset();
        say.accept("Ik ga verder met: " + r.titel() + ".");
    }
    private boolean klaar;
    /** Is er net een opdracht op een gewone manier afgelopen? Eén keer waar, zodat de volgende uit de wachtrij kan beginnen. */
    boolean netKlaar() { boolean k = klaar; klaar = false; return k; }
    long bezigMs() { return plan == null ? 0 : System.currentTimeMillis() - orderT; }
    /** "Met een gewone furnace, niet met mijn smelter": geldt voor de opdracht die nu loopt. */
    static volatile boolean geenSmelter;
    /** Blijvend: de grote smelter doet het niet ("@ai smelter uit"), tot "@ai smelter aan". */
    static volatile boolean smelterUit;
    private Plan.Aanpassen aanpassen;
    void start(Plan p, Memory m) { start(p, m, false); }
    private void start(Plan p, Memory m, boolean stil) {
        klaar = false; aanpassen = null;
        stopQuiet(Minecraft.getInstance());
        lostPlan = null; lostTask = null;
        workDim = Minecraft.getInstance().level == null ? "" : Minecraft.getInstance().level.dimension().identifier().toString(); undone = 0; homed = false; orderAt = Minecraft.getInstance().player == null ? null : Minecraft.getInstance().player.blockPosition(); orderDim = Minecraft.getInstance().level == null ? "" : Minecraft.getInstance().level.dimension().identifier().toString();
        geenSmelter = false; orderTicks = orderStill = 0; orderT = System.currentTimeMillis(); orderName = p.steps().isEmpty() ? "" : p.steps().getFirst().titel();
        plan = p; step = 0; partial = false; stepRetries = 0; task = null; paused = false; memory = m; info = ""; hands.settle();
        if (!stil) say.accept("Ik begin: " + p.steps().stream().map(Plan.Step::titel).reduce((a, b) -> a + " → " + b).orElse(""));
    }
    void pause(String why) {
        if (plan == null || paused) return;
        paused = true; release();
        say.accept(why);
    }
    void resume() {
        if (plan == null) { say.accept("Er is geen taak om te hervatten."); return; }
        paused = false; idle = 0; hands.settle(); workDim = dim;
        if (task != null) task.reset();
        for (var t : extra) t.reset();
        say.accept("Ik ga verder.");
    }
    void skip() {
        if (plan == null) return;
        extra.clear(); task = null; step++; paused = false; hands.settle();
        say.accept("Stap overgeslagen.");
    }
    private boolean rescuing; private long rescueT;
    /** Houdt de springtoets vast zolang je onder water bent met minder dan driekwart lucht; laat hem los zodra je boven bent. */
    private long lavaSince;
    /** Uit de lava: naar de dichtstbijzijnde droge plek kijken, springen en vooruit (in lava zwem je zo omhoog en eruit).
     * Gaat voor alles, ook zonder opdracht en ook als de opdracht net stopte (gezien: noodstop in lava, daarna weigerde
     * alles en bleef hij erin staan). Niet als je zelf een looptoets indrukt. */
    private Skills.Task escape;
    private BlockPos lastSafe; private String lastSafeDim = "";
    private static String dimKey(Minecraft c) { return c.level.dimension().toString(); }
    /** Onthoud waar ik het laatst veilig op de grond stond (om bij lava naartoe te vliegen). */
    private void markSafe(Minecraft c) {
        var p = c.player;
        if (p == null || !p.onGround() || p.isInLava() || p.isOnFire() || p.isInWater() || nearLava(c)) return;
        lastSafe = p.blockPosition(); lastSafeDim = dimKey(c);
    }
    private List<BlockPos> shore = List.of(); private int shoreI, out; private long shoreT; private BlockPos escapeTo; private boolean strictLand;
    private boolean lavaEscape(Minecraft c) {
        var p = c.player;
        markSafe(c);
        if (p == null || !p.isAlive() || Hands.physicalMoveKey(c) || !p.isInLava() && lavaSince == 0 && !burningAbove(c)) {
            if (lavaSince != 0) { lavaSince = 0; escape = null; hands.releaseAll(c); Log.d("VEILIG", "ontsnappen uit lava gestopt: " + (p == null || !p.isAlive() ? "niet meer in leven" : "je stuurt zelf")); }
            return false;
        }
        if (lavaSince == 0) {
            lavaSince = System.currentTimeMillis(); escape = null; shore = List.of(); shoreT = 0; out = 0; strictLand = false; hands.releaseAll(c);
            Log.d("VEILIG", (p.isInLava() ? "in de lava" : "in brand in de lucht") + hazard(c) + " op " + p.blockPosition().toShortString() + (Skills.Fly.flying(c) ? ", vliegend" : ", niet vliegend") + ": alles afbreken, naar het dichtstbijzijnde land");
        }
        // Pas klaar als ik echt op land sta (niet al zodra ik boven de lava hang: dan ging de opdracht weer door en viel hij terug).
        if (!p.isInLava() && p.onGround()) {
            // Op land vlak naast lava of vuur blijf ik branden (gezien 24-12: op één blok soul sand in een lavameer): dan door naar echt
            // veilig land.
            if (++out > 5 && !strictLand && Skills.landGrade(c, p.blockPosition()) != 2) {
                strictLand = true; out = 0; var far = findShore(c, true);
                if (!far.isEmpty()) { shore = far; shoreI = 0; shoreT = System.currentTimeMillis(); return true; }
                out = 6;
            }
            if (out > 5 && !(strictLand && !shore.isEmpty() && Skills.landGrade(c, p.blockPosition()) != 2 && System.currentTimeMillis() - lavaSince < 15_000)) { Log.d("VEILIG", "uit de lava, op land bij " + p.blockPosition().toShortString() + " na " + (System.currentTimeMillis() - lavaSince) / 100 / 10.0 + " s"); lavaSince = 0; escape = null; hands.releaseAll(c); return false; }
        } else out = 0;
        if (c.gui.screen() != null) Hands.closeScreen(c);
        long now = System.currentTimeMillis();
        if (shoreT == 0 || now - shoreT > 1500) { shoreT = now; shore = findShore(c, strictLand); if (shore.isEmpty() && strictLand) shore = findShore(c, false); shoreI = 0; }
        // Het verste punt van de weg dat ik met mijn echte hitbox in één rechte lijn haal.
        int best = shoreI;
        for (int i = shore.size() - 1; i > shoreI; i--) if (Skills.FlyRoute.bodyFree(c, net.minecraft.world.phys.Vec3.atBottomCenterOf(shore.get(i)), 48)) { best = i; break; }
        shoreI = best;
        var me = p.blockPosition();
        var to = !shore.isEmpty() ? shore.get(shoreI) : lastSafe != null && lastSafe.distSqr(me) < 64 * 64 && lastSafeDim.equals(dimKey(c)) ? lastSafe : me.above(8);
        var at = net.minecraft.world.phys.Vec3.atBottomCenterOf(to);
        double hd = Math.hypot(at.x - p.getX(), at.z - p.getZ());
        boolean fly = Skills.Fly.canFly(c), flying = Skills.Fly.flying(c);
        if (hd < .4 && Math.abs(at.y - p.getY()) < 1.2 && shoreI < shore.size() - 1) { shoreI++; return true; }
        // Ik ben boven het land en vlieg niet meer: laten zakken. Anders zette hij het vliegen steeds weer aan en stond hij nooit (clienttest 30-12: eindeloos in een lage gang).
        if (!flying && !p.isInLava() && !shore.isEmpty() && shoreI == shore.size() - 1 && hd < .7 && Math.abs(at.y - p.getY()) < 1.5) { escape = null; hands.releaseAll(c); return true; }
        if (fly) {
            // Een nieuw doel pas als vliegen aanstaat: een nieuwe Fly drukt de vliegtoets opnieuw in en zet het dan juist weer uit.
            if (escape == null || flying && !to.equals(escapeTo)) { escapeTo = to; var f = Skills.Fly.to(c, to.getX(), to.getY(), to.getZ(), "Uit de lava vliegen").precise(.3); f.escaping = true; escape = f; }
            if (escape.tick(c, hands).state() != Skills.State.BEZIG) escape = null;
            // Boven het land: zakken tot ik sta.
            if (flying && !p.isInLava() && shoreI == shore.size() - 1 && hd < .5) { hands.hold(c, Hands.Key.SPRING, false); hands.hold(c, Hands.Key.SNEAK, true); return true; }
        }
        // Zolang vliegen nog niet aanstaat ook al zwemmen. En in lava zak je elke tik: omhoog vasthouden zolang het doel niet lager ligt.
        if (!flying) {
            Skills.look(c, at.add(0, 1, 0), 8);
            hands.hold(c, Hands.Key.VOORUIT, hd > .3); hands.hold(c, Hands.Key.SPRINT, hd > 2);
        }
        if ((p.isInLava() || p.isOnFire()) && at.y > p.getY() - .5 && (flying || !p.getAbilities().mayfly)) { hands.hold(c, Hands.Key.SNEAK, false); hands.hold(c, Hands.Key.SPRING, true); }
        return true;
    }
    /** In brand terwijl ik niet op de grond sta en er lava onder of naast mij is: brandend zak je, dus ook dan meteen naar land en
     * niet stilhangen (gezien 24-12: "geen veilige plek, ik blijf staan" en daarna een noodstop, en zo zakte hij in de lava). */
    /** Brandend in de lucht: alleen naar land als er echt lava is. In de nether vliegend altijd, daar komt brand van lava of vuur en kan
     * de lava net buiten beeld liggen. In de overworld was het een brandende zombie (25-12: 9 keer achter elkaar "uit de lava"). */
    static boolean lavaDanger(boolean lava, boolean flying, boolean nether) { return lava || flying && nether; }
    /** Ik brand, maar er is geen lava of vuur in de buurt (een brandende zombie sloeg mij): dat gaat vanzelf uit. */
    private static boolean onlyBurning(Minecraft c) { return c.player.isOnFire() && hazardAt(c) == null && !nearLava(c) && lavaBelow(c) >= 99; }
    private static boolean burningAbove(Minecraft c) {
        var p = c.player;
        if (p.isOnFire() && p.onGround() && !p.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE) && nearLava(c)) return true; // op een randje naast lava
        return p.isOnFire() && !p.onGround() && !p.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE) && lavaDanger(lavaBelow(c) < 99 || nearLava(c), Skills.Fly.flying(c), c.level.dimension().equals(net.minecraft.world.level.Level.NETHER));
    }
    private static List<BlockPos> findShore(Minecraft c, boolean strict) {
        long t = System.nanoTime(); var path = Skills.shore(c, 40, strict);
        Log.d("VEILIG", path.isEmpty() ? "geen " + (strict ? "veilig " : "") + "land binnen 40 blokken gevonden" : "land bij " + path.getLast().toShortString() + ", " + (path.size() - 1) + " blokken weg (" + (System.nanoTime() - t) / 1_000_000 + " ms)");
        return path;
    }
    private static final List<Hands.Key> MOVE = List.of(Hands.Key.VOORUIT, Hands.Key.ACHTERUIT, Hands.Key.LINKS, Hands.Key.RECHTS);
    private boolean moving() { return MOVE.stream().anyMatch(hands::holding) || hands.holding(Hands.Key.SNEAK); }
    /** De laatste controle, voor elke beweging van elke taak (timon 24-12): waar brengen de toetsen die nu ingedrukt zijn mij heen?
     * Komt mijn lichaam binnen de remweg in lava, of stap ik van een rand waar lava onder ligt, dan gaan ze los. */
    private void safeMove(Minecraft c) {
        var p = c.player;
        if (p == null || p.isInLava() || lavaSince != 0 || Hands.physicalMoveKey(c)) return;
        int f = (hands.holding(Hands.Key.VOORUIT) ? 1 : 0) - (hands.holding(Hands.Key.ACHTERUIT) ? 1 : 0), r = (hands.holding(Hands.Key.RECHTS) ? 1 : 0) - (hands.holding(Hands.Key.LINKS) ? 1 : 0);
        if (f == 0 && r == 0) return;
        double yr = Math.toRadians(p.getYRot()), n = Math.hypot(f, r), dx = (-Math.sin(yr) * f - Math.cos(yr) * r) / n, dz = (Math.cos(yr) * f - Math.sin(yr) * r) / n;
        var v = p.getDeltaMovement(); double speed = Math.hypot(v.x, v.z); boolean fly = Skills.Fly.flying(c);
        double reach = fly ? Skills.Fly.brakeDistance(speed, Skills.Fly.glide) + 2 * speed + 1 : 1 + 4 * speed;
        var box = p.getBoundingBox().deflate(.02); boolean inPortal = portalIn(c, box);
        for (double k = .25; k <= reach; k += .25) {
            var b = box.move(dx * k, 0, dz * k);
            if (!c.level.noCollision(p, p.onGround() ? b.move(0, 1.05, 0) : b)) return; // een muur: daar kom ik niet voorbij
            // Niet per ongeluk een portaal in.
            if (k <= 2 && !inPortal && !Resources.Nether.expecting() && portalIn(c, b)) {
                for (var key : MOVE) hands.hold(c, key, false);
                if (System.currentTimeMillis() - moveT > 2000) { moveT = System.currentTimeMillis(); Log.d("VEILIG", "deze stap gaat een portaal in: stop"); }
                return;
            }
            boolean hot = false; double m = fly ? .3 : 0;
            for (var q : BlockPos.betweenClosed(BlockPos.containing(b.minX - m, b.minY, b.minZ - m), BlockPos.containing(b.maxX + m, b.maxY, b.maxZ + m))) if (c.level.getFluidState(q).is(net.minecraft.tags.FluidTags.LAVA)) { hot = true; break; }
            if (!hot && !fly && k <= 1.25) hot = dropsInLava(c, p.getX() + dx * k, p.getY(), p.getZ() + dz * k);
            if (!hot) continue;
            for (var key : MOVE) hands.hold(c, key, false);
            hands.hold(c, Hands.Key.SPRINT, false);
            if (System.currentTimeMillis() - moveT > 2000) { moveT = System.currentTimeMillis(); Log.d("VEILIG", "deze stap eindigt in lava (" + String.format(java.util.Locale.ROOT, "%.1f", k) + " blokken voor me bij " + p.blockPosition().toShortString() + "): niet doen" + (plan == null ? "" : " · " + status())); }
            return;
        }
    }
    private long moveT;
    /** Een andere wereld dan waar deze stap hoort: eerst terug, voordat er ook maar iets anders beweegt (gezien 24-12: tijdens
     * het wegleggen per ongeluk door het portaal, en toen 3000 blokken door de nether naar de coördinaten van een kist thuis). */
    private String workDim = ""; private int undone; private long undoneT;
    private BlockPos lastAt;
    private void dimChanged(Minecraft c, String now) {
        if (now.equals("minecraft:the_nether")) Resources.Nether.arrived(lastAt);
        if (c.player != null) { Resources.Nether.cameAt = c.player.blockPosition(); Resources.Nether.cameDim = now; }
        if (Resources.Nether.expecting() || workDim.isEmpty() || plan == null || step < plan.steps().size() && plan.steps().get(step) instanceof Plan.GaNaar) workDim = now;
    }
    /** True als ik in de verkeerde wereld ben en daar nu iets aan doe. */
    private boolean wrongWorld(Minecraft c) {
        if (workDim.isEmpty() || workDim.equals(dim)) return false;
        if (Resources.Nether.expecting()) { workDim = dim; return false; }
        if (extra.stream().anyMatch(t -> t instanceof Resources.Nether)) return false; // al onderweg terug
        hands.releaseAll(c); extra.clear();
        long t = System.currentTimeMillis(); if (t - undoneT > 10 * 60_000) undone = 0; undoneT = t;
        var back = ++undone <= 3 ? undone == 1 ? Resources.Nether.undo(c) : Resources.Nether.back(c) : null;
        Log.d("VEILIG", "per ongeluk in een andere wereld (" + dim + " in plaats van " + workDim + "): " + (back == null ? "ik stop" : "meteen terug door het portaal"));
        note("Per ongeluk door een portaal; terug. " + (task == null ? "" : task.titel()));
        if (back == null) { stop("Ik ben per ongeluk door een portaal gegaan en kom niet terug. Ik sta stil bij het portaal."); return true; }
        if (task != null) task.reset();
        extra.push(back); return true;
    }
    private static boolean portalIn(Minecraft c, net.minecraft.world.phys.AABB b) {
        for (var q : BlockPos.betweenClosed(BlockPos.containing(b.minX, b.minY, b.minZ), BlockPos.containing(b.maxX, b.maxY, b.maxZ))) if (World.id(c.level.getBlockState(q)).endsWith("nether_portal")) return true;
        return false;
    }
    private static boolean dropsInLava(Minecraft c, double x, double y, double z) {
        var q = BlockPos.containing(x, y + .1, z);
        for (int d = 0; d <= 40; d++) {
            var b = q.below(d);
            if (c.level.getFluidState(b).is(net.minecraft.tags.FluidTags.LAVA)) return true;
            if (!c.level.getBlockState(b).getCollisionShape(c.level, b).isEmpty() || !c.level.getFluidState(b).isEmpty()) return false;
        }
        return false;
    }
    private long guardT; private boolean guardUp;
    /** Na elke stap van een taak: nooit zakken naar lava zonder vloer ertussen, en te laag erboven weer omhoog. Welke taak er ook
     * loopt (gezien: landen of zakken met sneak boven lava). */
    private void lavaFloor(Minecraft c) {
        var p = c.player;
        if (guardUp && p != null && p.onGround()) { guardUp = false; hands.hold(c, Hands.Key.SPRING, false); }
        if (p == null || p.onGround() || p.isInLava() || lavaSince != 0 || !Skills.Fly.flying(c) || Hands.physicalMoveKey(c)) return;
        int gap = lavaBelow(c);
        if (guardUp && gap >= 3) { guardUp = false; hands.hold(c, Hands.Key.SPRING, false); }
        if (gap >= WorldMap.ABOVE_LAVA) return;
        boolean sneak = hands.holding(Hands.Key.SNEAK);
        if (sneak) hands.hold(c, Hands.Key.SNEAK, false);
        if (gap < 3) { guardUp = true; hands.hold(c, Hands.Key.SPRING, true); }
        if ((sneak || gap < 3) && System.currentTimeMillis() - guardT > 2000) { guardT = System.currentTimeMillis(); Log.d("VEILIG", "maar " + gap + " blokken boven lava bij " + p.blockPosition().toShortString() + ": niet lager"); }
    }
    /** Lucht tussen mijn voeten en lava eronder, voor de hele breedte van mijn lichaam; groot als er een vloer of geen lava is. */
    private static int lavaBelow(Minecraft c) {
        var p = c.player; var l = c.level; int best = 99;
        for (double ox : new double[] { -.3, .3 }) for (double oz : new double[] { -.3, .3 }) {
            var q = BlockPos.containing(p.getX() + ox, p.getY(), p.getZ() + oz);
            for (int dy = 1; dy <= 40; dy++) {
                var b = q.below(dy);
                if (l.getFluidState(b).is(net.minecraft.tags.FluidTags.LAVA)) { best = Math.min(best, dy - 1); break; }
                if (!l.getBlockState(b).getCollisionShape(l, b).isEmpty()) break;
            }
        }
        return best;
    }
    private static boolean nearLava(Minecraft c) {
        var b = c.player.blockPosition();
        for (var q : BlockPos.betweenClosed(b.offset(-1, -1, -1), b.offset(1, 1, 1))) if (c.level.getFluidState(q).is(net.minecraft.tags.FluidTags.LAVA)) return true;
        return false;
    }
    private int fallKey, farmRetries;
    /** De doelkist van de lopende opdracht (alleen daar mag iets in van de doelkisten). */
    private volatile String activeTarget = "";
    /** Ik val diep (niet vliegend, geen elytra): meteen vliegen aanzetten met de vliegtoets. */
    private boolean fallCatch(Minecraft c) {
        var p = c.player; String key = ClientMods.flightKey();
        if (p == null || key == null) return false;
        if (fallKey > 0) { if (++fallKey == 3) Hands.pressRaw(c, key, false); if (fallKey > 6) fallKey = 0; return true; }
        // Boven lava zonder vloer: meteen, niet pas na een lange val (vliegen viel uit).
        if (p.getDeltaMovement().y < -.15 && !p.onGround() && !Skills.Fly.flying(c) && !p.isFallFlying() && lavaBelow(c) < 99) { Log.d("VEILIG", "ik val boven lava bij " + p.blockPosition().toShortString() + ": vliegen aan"); hands.releaseAll(c); Hands.pressRaw(c, key, true); fallKey = 1; return true; }
        if (p.getDeltaMovement().y < -.8 && !Skills.Fly.flying(c) && !p.isFallFlying() && !p.isInWater()) {
            int air = 0; var q = p.blockPosition().mutable();
            while (air < 8 && c.level.getBlockState(q.move(0, -1, 0)).getCollisionShape(c.level, q).isEmpty() && c.level.getFluidState(q).isEmpty()) air++;
            if (air > 6) { Log.d("VEILIG", "ik val (" + String.format(java.util.Locale.ROOT, "%.1f", p.getDeltaMovement().y) + "): vliegen aan"); hands.releaseAll(c); Hands.pressRaw(c, key, true); fallKey = 1; return true; }
        }
        return false;
    }
    /** Moet ik naar boven? Zonder Respiration al bij een beetje minder lucht; met Respiration mag ik onder water werken tot 40%
     * lucht of 5 hartjes (timon 24-12: voor clay mag hij het water in). Eenmaal onderweg: tot de lucht weer vol is. */
    static boolean needAir(int air, int max, float health, boolean rescuing, boolean diver) {
        if (rescuing) return air < max - 10;
        return diver ? air < max / 2 || health <= 14 && air < max - 40 : air < max * 3 / 4; // 27-12: verdronken met 2/5 als grens en 9 levens
    }
    private boolean lifeguard(Minecraft c) {
        var p = c.player;
        boolean need = p != null && p.isAlive() && c.gui.screen() == null && p.isUnderWater()
            && needAir(p.getAirSupply(), p.getMaxAirSupply(), p.getHealth(), rescuing, false) && !Hands.physicalMoveKey(c);
        if (need) {
            if (!rescuing) { rescuing = true; Log.d("VEILIG", "onder water met weinig lucht (" + p.getAirSupply() + "): ik zwem omhoog"); }
            hands.hold(c, Hands.Key.SPRING, true);
            return true;
        }
        if (rescuing) { rescuing = false; hands.hold(c, Hands.Key.SPRING, false); Log.d("VEILIG", "weer lucht (" + (p == null ? "?" : p.getAirSupply()) + ")"); }
        return false;
    }
    void stop(String why) { if (plan != null) { stopQuiet(Minecraft.getInstance()); say.accept(why); } }
    /** Zonder melding stoppen (de AI die zelf speelt kiest zelf wat hij nu doet). */
    void abandon() { stopQuiet(Minecraft.getInstance()); }
    private int orderTicks, orderStill; private long orderT; private String orderName = "";
    private void stopQuiet(Minecraft c) {
        // Tijd per opdracht en hoeveel daarvan ik stilstond.
        if (plan != null && orderTicks > 0) Log.d("TIJD", "opdracht \"" + orderName + "\": " + (System.currentTimeMillis() - orderT) / 1000 + " s, bezig " + orderTicks / 20 + " s, stil " + orderStill / 20 + " s"
            + (step >= plan.steps().size() ? "" : " (gestopt bij stap " + (step + 1) + " van " + plan.steps().size() + ")"));
        orderTicks = orderStill = 0;
        plan = null; task = null; extra.clear(); paused = false; waitingHelp = false; rethinks = 0; recovering = 0; coachReset(); release();
    }
    void release() {
        var c = Minecraft.getInstance();
        hands.releaseAll(c);
        playing = false; Recorder.botActive = false;
    }

    private boolean pauseFocusOff;
    private net.minecraft.world.phys.Vec3 lastPos; private int lastInv = -1, stillTicks; private String lastTitle = "", stillDoing = "", stillTitle = "";
    private long stillStart;
    /** Pauzelogboek: elke stilstand van 1 seconde of langer tijdens een taak (tijd, duur, plek, taak, waar hij op wachtte). */
    static final java.util.Deque<String> pauses = new java.util.ArrayDeque<>();
    /** Meet voortgang (bewegen, inventaris, taaktitel met tellers, menu). Geeft true als hij nu stilstaat. */
    private Float lastYaw; private double spinYaw; private int spinTicks; private net.minecraft.world.phys.Vec3 spinFrom;
    private net.minecraft.world.phys.Vec3 anchor; private long anchorT; private int anchorInv; private String anchorTitle;
    private BlockPos lastStuckAt; private long lastStuckT;
    /** Al 10 s binnen 2 blokken van hetzelfde punt, zonder iets erbij in de inventaris en zonder voortgang in de titel. */
    /** Taken waarbij ik juist stil hoor te staan (xp-farm, enchanten, anvil, ruilen), ook als ze in een grotere taak zitten
     * (gezien 23-12: in de xp-farm tilde "loskomen" hem elke 10 s 4 blokken omhoog, weg van de mobs). */
    static boolean stationary(Skills.Task run) {
        if (run instanceof Creepers.Away) return true;
        String t = run.titel();
        return t.contains("xp-farm") || t.contains("Enchanten") || t.contains("Anvil") || t.contains("Ruilen") || t.contains("Smithing") || t.contains("Grindstone") || t.contains("Op de plek gaan staan");
    }
    private long lastMoveKeyT;
    private final Yield yield = new Yield();
    /** Levert het werk iets op? Let op de inventaris, de tellers in de titel en of ik echt ergens heen ga. */
    static final class Yield {
        private long last, hitMs; private double x, y, z, gx, gy, gz; private int inv = -1; private String title = "";
        private long moveSpent, gainSpent;
        /** Even iets anders (wachten, menu, eten): die tijd telt niet mee. */
        String pause(long now) { last = now; return ""; }
        String check(long now, double px, double py, double pz, int count, String t, boolean moving, boolean hitting) {
            long dt = last == 0 ? 0 : Math.min(200, Math.max(0, now - last)); last = now;
            double d = Math.sqrt((px - x) * (px - x) + (py - y) * (py - y) + (pz - z) * (pz - z));
            double far = Math.sqrt((px - gx) * (px - gx) + (py - gy) * (py - gy) + (pz - gz) * (pz - gz));
            if (count != inv || !t.equals(title) || d > 12) { x = px; y = py; z = pz; title = t; moveSpent = 0; }
            // Ver weg gevlogen: een nieuwe plek, dus de teller voor "niets erbij" ook opnieuw.
            if (count != inv || far > 32) { gx = px; gy = py; gz = pz; gainSpent = 0; hitMs = 0; }
            inv = count;
            if (moving || hitting) moveSpent += dt;
            gainSpent += dt; if (hitting) hitMs += dt;
            if (moveSpent > 40_000) { moveSpent = 0; return "Al 40 seconden bezig op dezelfde plek zonder voortgang"; }
            if (gainSpent > 90_000 && hitMs > 25_000) { gainSpent = 0; hitMs = 0; return "Al 90 seconden aan het hakken en er komt niets bij"; }
            return "";
        }
    }
    private final Muur.Wacht wacht = new Muur.Wacht();
    /** Vastgelopen tegen een muur (timon 28-12: binnen 5 seconden eromheen). Let niet op de titel van de taak: die verandert bij elke
     * nieuwe route, en daardoor begon het tellen steeds opnieuw. Geeft null als ik er al iets aan doe. */
    private Skills.Status muur(Minecraft c, Skills.Task run, Skills.Status s) {
        var p = c.player; long now = System.currentTimeMillis();
        var r = Muur.reis(now);
        // Werk waarbij ik stil hoor te staan (xp farm, repareren, ruilen) telt alleen als ik ook echt op mijn plek ben: onderweg erheen
        // of eruit let ik wel op (28-12: 4,5 minuut vast bij de uitgang van de farm).
        boolean opPlek = r == null && (run instanceof Skills.Wait || run instanceof Skills.UseSpot || run instanceof Skills.Repair || run.doing().contains("wacht") || stationary(run));
        boolean bezig = opPlek || run instanceof Skills.Terug || run.titel().equals("Weg van de muur") || run.titel().equals("Landen") || run instanceof Skills.Unstuck || run instanceof DigOut || DigOut.busy() || run instanceof Creepers.Away
            || run instanceof Skills.Eat || run instanceof Skills.Defend || run instanceof Skills.Flee || run instanceof Skills.Sleep || c.gui.screen() != null
            || c.gameMode != null && c.gameMode.isDestroying();
        int inv = 0; for (var st : p.getInventory().getNonEquipmentItems()) inv += st.getCount();
        String why = wacht.kijk(now, p.getX(), p.getY(), p.getZ(), inv, hands.moving(), p.horizontalCollision || p.verticalCollision && !p.onGround(), bezig, r);
        if (why.isEmpty()) return s;
        wacht.opnieuw();
        // Zonder reis weet ik alleen welke kant ik op kijk.
        double yr = Math.toRadians(p.getYRot()); var kant = r != null ? Muur.kant() : new double[] { -Math.sin(yr), 0, Math.cos(yr) };
        int fout = WorldMap.natrekken(c, 8), keer = Muur.vast(c.level.dimension().identifier().toString(), p.getX(), p.getY(), p.getZ(), kant, now);
        var raak = new java.util.TreeSet<String>();
        var box = p.getBoundingBox().inflate(.1);
        for (var q : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ)))
            if (!c.level.getBlockState(q).getCollisionShape(c.level, q).isEmpty()) raak.add(World.id(c.level.getBlockState(q)).replace("minecraft:", ""));
        Log.d("MUUR", why + " bij " + p.blockPosition().toShortString() + (r == null ? "" : String.format(java.util.Locale.ROOT, ", op weg naar %.0f %.0f %.0f", r.x(), r.y(), r.z())) + ", tegen " + raak + ", keer " + keer + ", " + fout + " blokken klopten niet op de kaart: " + run.titel() + " (" + run.doing() + ")");
        hands.releaseAll(c); anchor = null;
        if (keer > 3) {
            String info = "Ik kom hier niet langs (" + why + ")";
            return run.unstick(info + ".") ? null : Skills.Status.fail(info + ".");
        }
        var weg = Skills.Terug.of(c, keer);
        // Pas uitgraven als de taak zelf geen andere plek of route weet.
        if (weg instanceof DigOut && run.unstick(why + ".")) return null;
        run.reset(); extra.push(weg); return null;
    }
    private boolean boxed(Minecraft c, Skills.Task run) {
        var p = c.player; int inv = 0; for (var st : p.getInventory().getNonEquipmentItems()) inv += st.getCount();
        String t = run.titel() + "|" + run.doing();
        long now = System.currentTimeMillis();
        // Alleen "vast" als ik ook echt probeer te bewegen. Gezien: een toets indrukken op de xp-farm-plek (1 block ruimte)
        // gaf na 10 s "Los komen" en een omgedraaide camera.
        if (hands.moving()) lastMoveKeyT = now;
        if (now - lastMoveKeyT > 2000) { anchor = null; return false; }
        if (anchor == null || p.position().distanceToSqr(anchor) > 2 * 2 || inv != anchorInv || !t.equals(anchorTitle)) {
            anchor = p.position(); anchorT = now; anchorInv = inv; anchorTitle = t; return false;
        }
        return now - anchorT > 6_000;
    }
    private BlockPos breakAt; private int breakT;
    /** Ben ik echt een blok aan het breken? Dat is werk, geen stilstand. Langer dan 10 s op hetzelfde blok telt niet meer. */
    private boolean breaking(Minecraft c) {
        if (c.gameMode == null || !c.gameMode.isDestroying() || !(c.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)) return false;
        if (!hit.getBlockPos().equals(breakAt)) { breakAt = hit.getBlockPos().immutable(); breakT = 0; }
        return ++breakT <= 200;
    }
    /** Net 10 s rondgedraaid zonder dat er iets bijkwam. */
    private boolean spinning; private int spinInv = -1; private long lastSpinT;
    private boolean progress(Minecraft c, Skills.Task run) {
        var p = c.player;
        int inv = 0; for (var st : p.getInventory().getNonEquipmentItems()) inv += st.getCount();
        String title = run.titel() + "|" + (c.gui.screen() == null ? "" : c.gui.screen().getClass().getSimpleName());
        boolean moved = lastPos == null || p.position().distanceToSqr(lastPos) > .0025 || inv != lastInv || !title.equals(lastTitle) || breaking(c);
        // Rondjes draaien zonder op te schieten (gezien in een test): melden met wat hij toen deed.
        if (lastYaw != null) spinYaw += Math.abs(net.minecraft.util.Mth.wrapDegrees(p.getYRot() - lastYaw));
        lastYaw = p.getYRot();
        if (spinFrom == null) spinFrom = p.position();
        if (++spinTicks >= 200) {
            if (spinYaw > 720 && p.position().distanceTo(spinFrom) < 3 && inv == spinInv) { spinning = true; note("Draait rondjes zonder op te schieten (" + (int) spinYaw + " graden in 10 s): " + run.titel() + (run.doing().isEmpty() ? "" : " / " + run.doing())); }
            spinInv = inv; spinTicks = 0; spinYaw = 0; spinFrom = p.position();
        }
        lastPos = p.position(); lastInv = inv; lastTitle = title;
        if (moved) {
            if (stillTicks >= 20) logPause(c, stillTicks);
            stillTicks = 0; return false;
        }
        if (stillTicks == 0) { stillStart = System.currentTimeMillis(); stillTitle = run.titel(); }
        if (stillTicks == 10) stillDoing = run.doing();
        stillTicks++;
        return true;
    }
    /** Een losse melding in het pauzelogboek (webinterface en aispeler/pauzes.log), voor dingen die stil mislukken. */
    static void note(String text) {
        String line = java.time.LocalTime.now().withNano(0) + "  MELDING  " + text;
        synchronized (pauses) { pauses.addLast(line); while (pauses.size() > 200) pauses.removeFirst(); }
        AiSpeler.LOG.info("Melding: {}", text);
        Log.d("MELDING", text);
        writeLog(line);
    }
    private static void writeLog(String line) {
        try {
            var f = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("aispeler").resolve("pauzes.log");
            java.nio.file.Files.createDirectories(f.getParent());
            java.nio.file.Files.writeString(f, java.time.LocalDate.now() + " " + line + System.lineSeparator(), java.nio.charset.StandardCharsets.UTF_8,
                java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (java.io.IOException | RuntimeException e) { }
    }
    private void logPause(Minecraft c, int ticks) {
        var b = c.player.blockPosition();
        String line = java.time.LocalTime.ofInstant(java.time.Instant.ofEpochMilli(stillStart), java.time.ZoneId.systemDefault()).withNano(0)
            + "  " + String.format(java.util.Locale.ROOT, "%.1f s", ticks / 20.0) + "  " + b.getX() + " " + b.getY() + " " + b.getZ()
            + "  " + stillTitle + (stillDoing.isEmpty() ? "" : "  — " + stillDoing);
        synchronized (pauses) { pauses.addLast(line); while (pauses.size() > 200) pauses.removeFirst(); }
        AiSpeler.LOG.info("Pauze: {}", line);
        Log.d("PAUZE", line);
        // Ook in een vast bestand: <instance>/minecraft/aispeler/pauzes.log (nieuwste onderaan).
        try {
            var f = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("aispeler").resolve("pauzes.log");
            java.nio.file.Files.createDirectories(f.getParent());
            java.nio.file.Files.writeString(f, java.time.LocalDate.now() + " " + line + System.lineSeparator(), java.nio.charset.StandardCharsets.UTF_8,
                java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (java.io.IOException | RuntimeException e) { }
    }
    /** Mag ik hieruit pakken: jouw regels, en geen lava of vuur vlakbij. */
    private boolean takeOk(Memory.Chest ch) { return takeOk(ch, null); }
    private boolean takeOk(Memory.Chest ch, String item) {
        // Mending op zijn eigen tools: alleen met wat hij zelf mined of koopt, behalve emeralds, iron en books om te ruilen
        // (timon 25-12: "ja tuurlijk en pak iron voor traden enzo").
        if (MendTools.ownOnly() && (item == null || !MendTools.TRADE.contains(item.replace("@shulker", "")))) return false;
        if (!memory.mayTake(ch)) return false;
        var lvl = Minecraft.getInstance().level; var at = new BlockPos(ch.x(), ch.y(), ch.z());
        // Alleen te zien als dat stuk wereld geladen is; daarna onthouden (gezien: hij vloog er van 800 blocks ver weer heen).
        if (ch.dim().equals(dim) && lvl != null && World.has(lvl, at)) memory.hot(ch, LavaOk.hot(lvl, at));
        return !memory.hot(ch);
    }
    /** Iron om te ruilen voor emeralds: ook uit shulkers, en uit een oude testkist die nog als doelkist staat (timon 25-12: die shulker met
     * iron blocks mag ik gebruiken en blijft waar hij is). Alleen als er nu geen lijst loopt die daar inlegt. */
    private boolean tradeIron(Memory.Chest ch) {
        String lb = memory.label(ch.dim(), ch.x(), ch.y(), ch.z());
        if (!botTest(lb) || Gather.current != null && !(plan != null && task instanceof GearSet)) return false;
        return !memory.forbidden(ch.dim(), ch.x(), ch.y(), ch.z()) && !memory.hot(ch);
    }
    /** Hoeveel iron blocks ik tegelijk kwijt kan, ook als ze ingots zijn: 9 ingots per block, 2 vakken vrij houden, hooguit 64. */
    static int blocksFit(int free) { return Math.max(0, Math.min(64, (free - 3) * 64 / 9)); }
    /** Kan ik emeralds verdienen: iron voor minstens 40 emeralds en een villagerplek. */
    boolean canEarn(Minecraft c) { return placeLike("villager", "librarian", "trading", "handel") != null && knownIron(c, "minecraft:iron_ingot") + 9 * knownIron(c, "minecraft:iron_block") >= 160; }
    private List<Source> ironSources(Minecraft c, String id) { return sources(c, id, 3000, ch -> takeOk(ch, id) || tradeIron(ch)); }
    private int knownIron(Minecraft c, String id) { int n = 0; for (var s : ironSources(c, id)) n += s.getValue(); return n; }
    private long burnSince; private float burnHealth;
    /** Het dichtstbijzijnde vuur-, lava- of magmablok binnen 3 blokken, of null. */
    static BlockPos hazardAt(Minecraft c) {
        var me = c.player.blockPosition(); BlockPos best = null; double bd = Double.MAX_VALUE;
        for (var q : BlockPos.betweenClosed(me.offset(-3, -2, -3), me.offset(3, 2, 3))) {
            String id = World.id(c.level.getBlockState(q));
            if (!(id.endsWith("fire") || id.endsWith("lava") || id.endsWith("magma_block") || id.endsWith("campfire"))) continue;
            double d = q.distSqr(me); if (d < bd) { bd = d; best = q.immutable(); }
        }
        return best;
    }
    /** Voor de melding: welk blok en waar. */
    static String hazard(Minecraft c) {
        var q = hazardAt(c);
        return q == null ? " (geen vuur of lava gezien binnen 3 blokken)" : " (" + World.id(c.level.getBlockState(q)).replace("minecraft:", "") + " bij " + q.toShortString() + ")";
    }
    private boolean buried;
    /** Stikken in een block (gezien: gravel viel in de gang op zijn hoofd, van 19 naar 6 levens zonder dat er iets
     * gebeurde): altijd eerst, ook zonder opdracht. Schep in de hand voor gravel en zand, aanval vasthouden tot hoofd en
     * voeten vrij zijn; de kolom erboven valt na, dus gewoon doorgaan. */
    private boolean unbury(Minecraft c) {
        var p = c.player;
        if (p == null || !p.isAlive() || c.gui.screen() != null) { if (buried) { hands.hold(c, Hands.Key.AANVAL, false); buried = false; } return false; }
        if (!p.isInWall()) { if (buried) { hands.hold(c, Hands.Key.AANVAL, false); buried = false; Log.d("VEILIG", "weer vrij"); } return false; }
        var head = BlockPos.containing(p.getEyePosition());
        var target = !c.level.getBlockState(head).isAir() ? head : p.blockPosition();
        var st = c.level.getBlockState(target);
        if (!buried) { buried = true; Log.d("VEILIG", "ik stik in " + World.id(st).replace("minecraft:", "") + " bij " + target.toShortString() + ": weghakken"); }
        int tool = Skills.bestTool(c, st, true);
        if (tool >= 0 && tool < 9 && p.getInventory().getSelectedSlot() != tool) hands.hotbar(c, tool);
        Skills.look(c, net.minecraft.world.phys.Vec3.atCenterOf(target), 30);
        hands.hold(c, Hands.Key.AANVAL, true);
        return true;
    }
    // ------------------------------------------------------------------ op mezelf passen zonder opdracht
    /** Mag de AI op deze server spelen (gezet door AiSpeler)? */
    boolean mag;
    /** Wat ik doe om heel te blijven terwijl er geen opdracht loopt (25-12: van 20 naar 3 levens naast twee zombies, want zonder
     * opdracht stond alle verdediging uit). */
    private Skills.Task guardTask; private long joinT, botT, keyT, guardFood; private Object session; private int guardNo;
    boolean guarding() { return guardTask != null; }
    String guardText() { return guardTask == null ? "" : guardTask.titel(); }
    /** Wie bestuurt de speler nu? Een bewegingstoets van jou geeft hem aan jou, een opdracht of besturing van buiten aan mij. */
    private void watchKeys(Minecraft c, boolean order) {
        long now = System.currentTimeMillis();
        if (c.getConnection() != session) { session = c.getConnection(); joinT = now; botT = keyT = 0; }
        if (order || AiSpeler.external()) botT = now;
        if (c.isWindowActive() && Hands.physicalMoveKey(c)) keyT = now;
        if (Hands.physicalMouse(c)) Hands.mouseT = now;
    }
    /** Pas ik nu zelf op de speler? Ja als ik de laatste was die hem bestuurde, of als er sinds het inloggen niemand aan de toetsen
     * zat. Speel jij, dan niet; ben je al een minuut weg, dan alleen als je bijna doodgaat. */
    static boolean charge(long now, long join, long bot, long key, long mouse, float hp, boolean hurt) {
        long quiet = now - Math.max(key, mouse);
        if (quiet < 5000) return false;
        if (bot > key || key < join && mouse < join && now - join > 30_000) return true;
        return quiet > 60_000 && now - join > 60_000 && hp <= 12 && hurt;
    }
    /** Mobs waar ik nu tegen moet vechten. Vliegend ben ik ze zo kwijt; in een farm staan altijd mobs, daar alleen als ik geraakt word.
     * Net gevochten: 5 s doorwerken (gezien 25-12: 3 keer onderbroken in 15 s), maar niet met een mob binnen 3 blokken. */
    private List<net.minecraft.world.entity.LivingEntity> fight(Minecraft c, boolean farm, double r) {
        var p = c.player; long now = System.currentTimeMillis(); boolean hit = p.hurtTime > 0;
        if (Skills.Fly.flying(c) && !p.onGround() && p.getLastDamageSource() == null || farm && !hit || now < Skills.Defend.quiet && !hit) return List.of();
        // Geraakt door een skeleton verderop: ook die telt (2-1: van 15 naar 12 levens terwijl hij doorgroef).
        if (hit && !farm && p.getLastDamageSource() != null && p.getLastDamageSource().getEntity() instanceof net.minecraft.world.entity.monster.RangedAttackMob) r = Math.max(r, 14);
        return Skills.threats(c, now - Skills.Defend.ended < 5000 && !hit ? 3 : r);
    }
    /** Een open kist of ander menu dicht voordat ik vecht of vlucht; de taak opent het straks zelf weer. */
    private void shut(Minecraft c) {
        if (!(c.gui.screen() instanceof AbstractContainerScreen<?>)) return;
        Hands.closeScreen(c); var was = extra.peek() != null ? extra.peek() : task; if (was != null) was.reset();
    }
    private void guardEnd() { if (guardTask != null) { guardTask = null; release(); } }
    /** Zonder opdracht, gepauzeerd of van buiten bestuurd: vluchten bij weinig levens, terugslaan en eten. True als ik iets doe. */
    private boolean guard(Minecraft c) {
        var p = c.player; long now = System.currentTimeMillis();
        if (p == null || !p.isAlive() || p.isSleeping() || p.isCreative() || p.isSpectator() || !mag
            || !charge(now, joinT, botT, keyT, Hands.mouseT, p.getHealth(), p.hurtTime > 0 || p.getLastDamageSource() != null || guardTask != null)) { guardEnd(); return false; }
        var screen = c.gui.screen();
        // De chat of een ander venster van jou laat ik staan zolang je in het spel bezig bent.
        if (screen != null && !(screen instanceof AbstractContainerScreen<?>) && c.isWindowActive() && !(screen instanceof net.minecraft.client.gui.screens.PauseScreen)) { guardEnd(); return false; }
        if (guardTask == null || ++guardNo % 5 == 0) {
            boolean flee = guardTask instanceof Skills.Flee, lure = guardTask instanceof Creepers.Away;
            var near = Skills.threats(c, 10);
            boolean hiss = near.stream().anyMatch(e -> e instanceof net.minecraft.world.entity.monster.Creeper cr && cr.getSwellDir() > 0 && e.distanceTo(p) < 5);
            Skills.Task next = null; String why = "";
            if (Skills.witch(c, 10) != null && !hiss && !p.isUnderWater()) { if (!(guardTask instanceof Skills.Defend)) { next = new Skills.Defend(); why = "een witch"; } }
            else if (!flee && !p.isUnderWater() && Skills.Flee.again(false) && Schuil.moet(c)) { next = new Skills.Flee(); why = "schuilen voor phantoms"; }
            else if (!flee && (!lure || ((Creepers.Away) guardTask).fighting()) && Skills.Flee.again(hiss) && !p.isUnderWater() && Skills.mustFlee(p.getHealth(), near.size(), hiss)
                && (hiss || !near.isEmpty() || p.getHealth() > 6 || Skills.count(c, Skills::food) > 0 && p.getFoodData().getFoodLevel() < 20) // zonder mobs en eten helpt vluchten niet (30-12: elke 35 s opnieuw)
                && (Skills.openUp(c) || Skills.binnenWeg(p.getHealth(), near.size(), Skills.weapon(c, 36) >= 0) || near.isEmpty() && Skills.count(c, Skills::food) > 0 && p.getFoodData().getFoodLevel() < 20)) { next = new Skills.Flee(); why = "weg van de mobs"; } // < 8: ook binnen (27-12: 2,7 levens tussen de guardians van de xp farm)
            else if (!flee && !lure) {
                var cr = dim.equals("minecraft:overworld") && !p.isUnderWater() && !DigOut.deep(c) && Skills.Fly.canFly(c) && now - Creepers.Away.ended > 5000 && !mobFarm(p) ? Creepers.danger(c) : null;
                if (cr != null) { next = new Creepers.Away(cr); why = "creeper bij iets gebouwds"; }
                else if (!(guardTask instanceof Skills.Defend)) {
                    boolean farm = memory != null && memory.places().entrySet().stream().anyMatch(e -> e.getValue().dim().equals(dim) && e.getKey().toLowerCase(Locale.ROOT).contains("farm") && p.blockPosition().distSqr(new BlockPos(e.getValue().x(), e.getValue().y(), e.getValue().z())) < 32 * 32);
                    var a = fight(c, farm, 5); int food = p.getFoodData().getFoodLevel();
                    if (!a.isEmpty()) { next = new Skills.Defend(); why = "aangevallen door " + a.get(0).getType().getDescription().getString(); }
                    else if (guardTask == null && (food <= 14 || p.getHealth() < 18 && food < 20) && now - guardFood > 5000 && Skills.count(c, Skills::food) > 0) { guardFood = now; next = new Skills.Eat(); why = "eten"; }
                }
            }
            if (next != null) {
                Log.d("VEILIG", "zonder opdracht: " + why + " (" + (int) p.getHealth() + " levens, " + near.size() + " mobs dichtbij)");
                if (screen instanceof AbstractContainerScreen<?>) Hands.closeScreen(c);
                hands.releaseAll(c); guardTask = next;
            }
        }
        if (guardTask == null) return false;
        if (c.gui.screen() != null && !(c.gui.screen() instanceof AbstractContainerScreen<?>)) Hands.closeScreen(c); // pauzemenu omdat het venster niet actief is
        playing = true; Recorder.botActive = true; Hands.fallback(c);
        if (guardTask.tick(c, hands).state() != Skills.State.BEZIG) { if (guardTask instanceof Skills.Eat) guardFood = now; guardEnd(); }
        return true;
    }
    void tick(Minecraft c, Memory m, String dimension) { step(c, m, dimension); if (plan != null && !paused && !waitingHelp || guardTask != null || moving()) { safeMove(c); lavaFloor(c); } }
    /** Dood: zelf op Respawn klikken (met de muis in het scherm) en daarna eerst mijn spullen ophalen (27-12: verdronken, daarna
     * "de speler is er niet meer" en niemand die op Respawn klikte). */
    private long deadT; private BlockPos deadAt; private String deadDim; private final ArrayList<Long> doden = new ArrayList<>();
    /** Dit plan eerst, en wat nu loopt daarna verder (de wachtrij van de mod). */
    java.util.function.Consumer<Plan> eerst;
    private boolean respawn(Minecraft c) {
        var p = c.player;
        if (!mag) return false; // alleen op toegestane servers
        if (!(c.gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen ds)) {
            if (deadAt != null && p != null && p.isAlive() && deadT > 0 && System.currentTimeMillis() - deadT > 1500) {
                var at = deadAt; var d = deadDim; deadAt = null; deadT = 0;
                if (d.equals(dim)) {
                    Log.d("DOOD", "terug naar mijn spullen bij " + at.toShortString());
                    say.accept("Ik ben weer terug. Eerst haal ik mijn spullen op bij " + at.toShortString() + ".");
                    var halen = new Plan(List.of(new Plan.Terughalen(new Plan.Pos(at.getX(), at.getY(), at.getZ()))), "", null);
                    // De opdracht gaat even opzij en komt daarna terug (1-1: na een witch stond hij stil). Gaat het drie keer in een half uur mis, dan niet.
                    long nu = System.currentTimeMillis(); doden.add(nu); doden.removeIf(x -> nu - x > 30 * 60_000);
                    boolean alBezig = plan != null && step < plan.steps().size() && plan.steps().get(step) instanceof Plan.Terughalen;
                    if (plan != null && !alBezig && eerst != null && doden.size() < 3) { paused = false; eerst.accept(halen); }
                    else { if (plan != null && !alBezig) say.accept("Ik ging nu " + doden.size() + " keer dood in een half uur. Ik stop met de opdracht en haal alleen mijn spullen op."); start(halen, memory); }
                }
            }
            // Ingelogd met een lege tas vlak bij mijn doodsplek (27-12: spel dicht en weer open, de spullen liggen er nog): meteen ophalen.
            if (!lootChecked && p != null && p.isAlive() && plan == null && p.tickCount > 40) {
                lootChecked = true;
                boolean bare = true; for (var st : p.getInventory().getNonEquipmentItems()) if (!st.isEmpty()) { bare = false; break; }
                for (var sl : net.minecraft.world.entity.EquipmentSlot.values()) if (sl.getType() == net.minecraft.world.entity.EquipmentSlot.Type.HUMANOID_ARMOR && !p.getItemBySlot(sl).isEmpty()) bare = false;
                var gp = p.getLastDeathLocation();
                if (bare && gp.isPresent() && gp.get().dimension().equals(c.level.dimension()) && gp.get().pos().distSqr(p.blockPosition()) < 96 * 96) {
                    var q = gp.get().pos(); Log.d("DOOD", "lege tas vlak bij mijn doodsplek " + q.toShortString() + ": spullen ophalen");
                    start(new Plan(List.of(new Plan.Terughalen(new Plan.Pos(q.getX(), q.getY(), q.getZ()))), "", null), memory);
                }
            }
            return false;
        }
        long now = System.currentTimeMillis();
        if (deadT == 0) { deadT = now; if (p != null) { deadAt = p.blockPosition().immutable(); deadDim = dim; } Log.d("DOOD", "dood bij " + (deadAt == null ? "?" : deadAt.toShortString())); hands.releaseAll(c); return true; }
        if (now - deadT < 3000) return true;
        for (var w : net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(ds)) {
            if (w instanceof net.minecraft.client.gui.components.Button b && b.active && b.getMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc && tc.getKey().equals("deathScreen.respawn")) {
                if ((now / 1000) % 3 == 0 && now - lastRespawnClick > 2500) { lastRespawnClick = now; Log.d("DOOD", "Respawn klikken"); Hands.clickScreen(c, b.getX() + b.getWidth() / 2.0, b.getY() + b.getHeight() / 2.0); }
            }
        }
        return true;
    }
    private long lastRespawnClick; private boolean lootChecked; private int doodTicks, heksNo;
    private void step(Minecraft c, Memory m, String dimension) {
        memory = m; if (!dimension.equals(dim)) dimChanged(c, dimension); dim = dimension;
        if (c.player != null) lastAt = c.player.blockPosition();
        if (respawn(c)) return;
        if (Stations.MachineSmelt.clearOut == null) Stations.MachineSmelt.clearOut = (pos, want) -> {
            if (memory == null) return null;
            var ch = memory.chestAt(dim, pos.getX(), pos.getY(), pos.getZ());
            if (ch == null) return null;
            int other = 0; for (var e : ch.items().entrySet()) if (!e.getKey().equals(want) && !e.getKey().contains("@")) other += e.getValue();
            if (other < 1500) return null;
            var mc = Minecraft.getInstance();
            // Alleen wegleggen wat uit die kist kwam, nooit mijn eigen grondstof (gezien 25-12: 107 sand weggelegd vlak voor het
            // smelten, daarna "Ik heb geen sand om te smelten", twee van twee keer).
            var fromChest = new HashSet<>(ch.items().keySet());
            java.util.function.Predicate<net.minecraft.world.item.ItemStack> outOnly = st -> { String id = itemId(st); return fromChest.contains(id) && !id.equals(want) && !Gather.wanted(id); };
            return new Skills.Seq(List.of(new Skills.Chest(pos, true, st -> !itemId(st).equals(want), Math.min(other, 20 * 64), "Uitvoerkist leeghalen"),
                storeTask(mc, outOnly)));
        };
        if (Stations.Strip.fetchItem == null) Stations.Strip.fetchItem = id -> make(Minecraft.getInstance(), new Plan.Pak(id, 1, null));
        if (Stations.Strip.fetchN == null) Stations.Strip.fetchN = (id, n) -> make(Minecraft.getInstance(), new Plan.Pak(id, n, null));
        if (Skills.Chest.putGuard == null) Skills.Chest.putGuard = (pos, st) -> {
            if (memory == null || st.isEmpty()) return true;
            String l = label(Minecraft.getInstance(), pos);
            // Beschermde kisten (26-12: een zelfbedacht plan legde 60 cod in "materials"): een doelkist van een andere opdracht,
            // een kist waar ik af moet blijven of een "niet aanraken"-plek krijgt nooit iets.
            String ll = l == null ? "" : l.strip().toLowerCase(java.util.Locale.ROOT);
            if (!ll.isEmpty() && (memory.targets().contains(ll) && !ll.equals(activeTarget) || memory.blijfAf().contains(ll))) { Log.d("KIST", "niet in beschermde kist \"" + l + "\" bij " + pos.toShortString()); return false; }
            if (memory.forbidden(dim, pos.getX(), pos.getY(), pos.getZ())) { Log.d("KIST", "niet in een kist bij een niet-aanraken-plek: " + pos.toShortString()); return false; }
            // Tijdens het mijnen gaat de opbrengst (deepslate, diamonds, lapis) alleen in de doelkist, langs welke route ook
            // (26-12: "Eerst ruimte" legde 1000 deepslate in gewone kisten tussen timons spullen).
            boolean shulkerBlock = World.id(Minecraft.getInstance().level.getBlockState(pos)).endsWith("shulker_box"); // mijn eigen pakshulker, net neergezet
            if (Quarry.active() && !shulkerBlock && itemId(st).equals("minecraft:cobbled_deepslate") && !ll.equals(activeTarget) && !Skills.shulker(st)) { Log.d("KIST", "mijnopbrengst niet in " + (l == null ? "een kist" : "\"" + l + "\"") + " bij " + pos.toShortString()); return false; }
            if (!Memory.role(l).equals("invoer")) return true;
            boolean ok = Owned.plain(st) && Recipes.smeltable(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).toString());
            if (!ok) Log.d("SMELTER", "niet in de invoer: " + st.getItem() + " smelt niet");
            return ok;
        };
        // Doorspelen als je naar een ander programma gaat: zolang ik bezig ben opent Minecraft dan geen pauzemenu.
        boolean order = plan != null && !paused && !waitingHelp, busy = order || guardTask != null;
        watchKeys(c, order);
        if (busy && c.options.pauseOnLostFocus) { c.options.pauseOnLostFocus = false; pauseFocusOff = true; }
        else if (!busy && pauseFocusOff) { c.options.pauseOnLostFocus = true; pauseFocusOff = false; }
        if (busy && !c.isWindowActive() && c.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen) Hands.closeScreen(c);
        // Redder in nood, ook zonder opdracht: onder water en weinig lucht → springtoets vasthouden (omhoog zwemmen).
        // Gezien (23-12): het personage stond stil onder water terwijl de client openstond, en verdronk bijna.
        if (lavaEscape(c)) {
            if (plan != null && System.currentTimeMillis() - lavaSince > 20_000) stop("Noodstop: ik kom al 20 seconden niet uit de lava" + hazard(c) + ". Neem het over.");
            return;
        }
        if (unbury(c)) return;
        if ((plan != null && !paused || guardTask != null || fallKey > 0) && fallCatch(c)) return;
        if ((plan == null || paused || waitingHelp) && lifeguard(c)) return;
        // Met een opdracht die niets met water te maken heeft: meteen omhoog zwemmen (gezien: zakte tot 89 lucht).
        // Al 4 s omhoog zwemmen zonder lucht: er zit een plafond boven mij (gezien 24-12: 2 minuten tegen het dak van een grot geduwd).
        // Dan hakken: de redder laat de weg naar boven zijn gang gaan.
        boolean surfacing = extra.peek() instanceof DigOut o && o.surfacing();
        if (dives == null) dives = new java.util.ArrayDeque<>();
        if (rescuing && !surfacing && plan != null && !paused && !waitingHelp && c.player != null && c.player.isUnderWater() && System.currentTimeMillis() - rescueT > 4000
            && !DigOut.hopeless(c.player.blockPosition()) && Skills.Unstuck.headroom(c, c.player.blockPosition()) < 6 && c.level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)
            && !openWaterAbove(c, c.player.blockPosition())) {
            Log.d("UITGANG", "geen lucht boven mij, ik hak naar boven"); rescuing = false; hands.releaseAll(c); extra.push(DigOut.toSurface()); surfacing = true;
        }
        // Spullen ophalen na verdrinken: pas boven bij weinig lucht (27-12: 85 keer omhoog met 245 van 300 lucht, nooit bij de spullen).
        // Ook squids jagen gebeurt onder water (27-12: 607 keer omhoog met 234-256 van 300 lucht, 16 minuten, 0 ink sacs).
        String curT = plan != null && !paused && current(c) != null ? current(c).titel().toLowerCase(java.util.Locale.ROOT) : "";
        boolean squidHunt = curT.contains("squid"), fetchLoot = squidHunt || curT.contains("spullen");
        if (fetchLoot && !surfacing && c.player != null && c.player.isUnderWater() && plan != null && !paused && !waitingHelp) {
            // Squids: eerder omhoog (150), want de weg naar boven kost ook lucht (27-12: tot -5 lucht, van 20 naar 13 levens).
            // Hoe dieper, hoe eerder; en eerst alle toetsen los, anders houdt sneak of vooruit van de vorige stap mij onder water (28-12: lucht tot 50-55).
            if (c.player.getAirSupply() < Squids.airNeeded(Squids.depth(c, c.player.blockPosition()), squidHunt) || rescuing && c.player.getAirSupply() < c.player.getMaxAirSupply() - 10) {
                if (!rescuing) { rescuing = true; hands.releaseAll(c); Log.d("VEILIG", "naar boven voor lucht (" + c.player.getAirSupply() + ")"); }
                hands.hold(c, Hands.Key.SPRING, true); return;
            }
        } else
        // Net boven: met mijn hoofd in de lucht blijven tot de lucht weer bijna vol is, pas dan weer naar beneden
        // (27-12: na "buiten" binnen een seconde weer onder water, zonder adem te halen).
        if (fetchLoot && rescuing && !surfacing && c.player != null && c.player.isInWater() && c.player.getAirSupply() < c.player.getMaxAirSupply() - 20 && plan != null && !paused && !waitingHelp) {
            hands.hold(c, Hands.Key.SPRING, true); return;
        } else
        if (!surfacing && plan != null && !paused && !waitingHelp && current(c) != null && !current(c).titel().toLowerCase(java.util.Locale.ROOT).contains("water")
            && c.player != null && !c.player.isInLava() && (Skills.diver(c)
                ? (c.player.isUnderWater() || rescuing) && needAir(c.player.getAirSupply(), c.player.getMaxAirSupply(), c.player.getHealth(), rescuing, true)
                : c.player.isUnderWater() && c.player.getAirSupply() < c.player.getMaxAirSupply() - 40)) {
            boolean was = rescuing; rescuing = true; if (!was) rescueT = System.currentTimeMillis();
            // Steeds weer onder water (op en neer): deze stap opgeven in plaats van eindeloos door te gaan (27-12: 607 keer in 16 minuten).
            if (!was) { long nw = System.currentTimeMillis(); dives.addLast(nw); while (!dives.isEmpty() && nw - dives.peekFirst() > 60_000) dives.pollFirst();
                if (dives.size() >= 10) { dives.clear(); var cur = current(c); Log.d("VEILIG", "10 keer onder water in een minuut: deze stap laat ik" + (cur == null ? "" : " (" + cur.titel() + ")")); if (cur != null) cur.unstick("steeds onder water"); } }
            if (!was) hands.releaseAll(c);
            // Met mijn hoofd boven water en vliegend: daar blijven hangen tot de lucht vol is.
            if (!c.player.isUnderWater() && Skills.Fly.flying(c)) { hands.hold(c, Hands.Key.SPRING, false); return; } if (!was) Log.d("VEILIG", "onder water tijdens een taak: ik zwem omhoog");
            hands.hold(c, Hands.Key.SPRING, true); return;
        }
        if (rescuing && plan != null && !paused && !waitingHelp) { rescuing = false; hands.hold(c, Hands.Key.SPRING, false); Log.d("VEILIG", "weer lucht"); }
        if (plan == null || paused || waitingHelp) { if (!guard(c) && playing) release(); return; }
        if (guardTask != null) { extra.push(guardTask); guardTask = null; } // de opdracht begint terwijl ik mij nog verdedig: dat eerst afmaken
        var p = c.player;
        // Een titelscherm bovenop een wereld waar ik gewoon in zit (gezien na een popup van een mod: 65 s stil): weg ermee.
        if (p != null && c.gui.screen() instanceof net.minecraft.client.gui.screens.TitleScreen) { c.gui.setScreen(null); return; }
        if (mag && p != null && !p.isAlive() && ++doodTicks < 20 * 30) { hands.releaseAll(c); return; } // het doodsscherm komt zo; de opdracht blijft bewaard
        if (p != null && p.isAlive()) doodTicks = 0;
        if (p == null || !p.isAlive()) { stop("Ik ben gestopt: de speler is er niet meer."); return; }
        // Veiligheid eerst.
        // Weinig levens of een creeper: weg van de mobs, eten en daarna verder. Alleen stoppen als dat net niet hielp.
        boolean fleeing = extra.peek() instanceof Skills.Flee;
        // Een witch: meteen doodslaan, ook tijdens het vluchten, eten of herstellen. Ernaast blijven staan is dodelijk.
        if (!(extra.peek() instanceof Skills.Defend) && !(extra.peek() instanceof Creepers.Away) && p.isAlive() && !p.isInLava() && !p.isUnderWater() && ++heksNo % 5 == 0 && Skills.witch(c, 10) != null && (c.gui.screen() == null || c.gui.screen() instanceof AbstractContainerScreen<?>)) {
            Log.d("VEILIG", "een witch: eerst doodslaan (" + (int) p.getHealth() + " levens)"); hands.releaseAll(c); shut(c);
            if (fleeing) { extra.pop(); fleeing = false; }
            extra.push(new Skills.Defend());
        }
        if (p.hurtTime > 0 && gevaarNo++ % 5 == 0 && dim.endsWith("the_nether")) for (var mob : Skills.threats(c, 16)) Gevaar.meld(dim, mob.getBlockX(), mob.getBlockY(), mob.getBlockZ());
        // Een creeper bij iets gebouwds: niet afwachten maar hem er weglokken (25-12: de helft van je smelter opgeblazen). Ook als ik daar
        // hang te wachten, met een kist open of al aan het vechten ben.
        boolean luring = extra.peek() instanceof Creepers.Away;
        if (!fleeing && !luring && tickNo++ % 5 == 0 && dim.equals("minecraft:overworld") && !p.isSleeping() && !p.isInLava() && !p.isUnderWater() && !DigOut.deep(c)
            && Skills.Fly.canFly(c) && System.currentTimeMillis() - Creepers.Away.ended > 5000 && !mobFarm(p)) {
            var cr = Creepers.danger(c);
            if (cr != null) {
                Log.d("VEILIG", "creeper op " + (int) cr.distanceTo(p) + " blokken bij iets gebouwds: ik lok hem weg"); hands.releaseAll(c);
                if (extra.peek() instanceof Skills.Defend) extra.pop();
                // Kist dicht: straks opent hij hem zelf weer en gaat verder.
                if (c.gui.screen() instanceof AbstractContainerScreen<?>) { Hands.closeScreen(c); var was = extra.peek() != null ? extra.peek() : task; if (was != null) was.reset(); }
                extra.push(new Creepers.Away(cr)); luring = true;
            }
        }
        if ((!luring || extra.peek() instanceof Creepers.Away aw && aw.fighting()) && !fleeing && !p.isInLava() && (!p.isOnFire() || onlyBurning(c)) && !p.isUnderWater() && (c.gui.screen() == null || c.gui.screen() instanceof AbstractContainerScreen<?>)) {
            var near = Skills.threats(c, 10); boolean creeper = near.stream().anyMatch(e -> e instanceof net.minecraft.world.entity.monster.Creeper cr && cr.getSwellDir() > 0 && e.distanceTo(p) < 5);
            boolean heks = !creeper && Skills.witch(c, 12) != null;
            if (!heks && Skills.Flee.again(creeper) && Schuil.moet(c) || !heks && Skills.Flee.again(creeper) && Skills.mustFlee(p.getHealth(), near.size(), creeper) && (creeper || !near.isEmpty() || p.getHealth() > 6) && (Skills.openUp(c) || Skills.binnenWeg(p.getHealth(), near.size(), Skills.weapon(c, 36) >= 0) || near.isEmpty() && Skills.count(c, Skills::food) > 0)) {
                Log.d("VEILIG", "weg van de mobs: " + (int) p.getHealth() + " levens, " + near.size() + " mobs dichtbij" + (creeper ? ", creeper" : "")); hands.releaseAll(c); shut(c); extra.push(new Skills.Flee()); fleeing = true;
            }
        }
        if (!fleeing && !p.isInLava() && !p.isOnFire() && !p.isUnderWater() && !extra.contains(herstel) && !(extra.peek() instanceof Herstel) && !(extra.peek() instanceof Skills.Defend) && !(extra.peek() instanceof DigOut)
            && System.currentTimeMillis() - herstelT > 60_000 && eerstHerstel(p.getHealth(), System.currentTimeMillis() - Skills.Flee.ended, !Skills.threats(c, 8).isEmpty())) {
            herstelT = System.currentTimeMillis(); Log.d("VEILIG", "gevlucht met " + (int) p.getHealth() + " levens: eerst herstellen, dan pas weer aan het werk");
            hands.releaseAll(c); shut(c); herstel = new Skills.Optional(new Herstel(), "Eerst herstellen"); extra.push(herstel);
        }
        // Weinig levens: niet de opdracht afbreken en blijven hangen (30-12: 1,6 levens boven de lava in de nether, zonder eten), maar naar huis en eten.
        var top = extra.peek();
        boolean vecht = top instanceof Skills.Defend && Skills.witch(c, 14) != null;
        if (!fleeing && !vecht && !(top instanceof Herstel) && !(top instanceof DigOut) && p.getHealth() <= 6 && (p.getHealth() <= 2 || Skills.threats(c, 8).isEmpty()) && rescues < 3) {
            if (System.currentTimeMillis() - rescueAt > 20 * 60_000) rescues = 0;
            rescues++; rescueAt = System.currentTimeMillis(); hands.releaseAll(c); shut(c); extra.clear();
            Log.d("VEILIG", "weinig levens (" + (int) p.getHealth() + "): eerst in veiligheid en eten, poging " + rescues); say.accept("Ik heb weinig levens. Eerst breng ik mezelf in veiligheid en eet ik."); extra.push(new Herstel()); return;
        }
        if (!fleeing && !vecht && !(top instanceof Herstel) && p.getHealth() <= 6 && (p.getHealth() <= 2 || Skills.threats(c, 8).isEmpty())) { stop("Noodstop: weinig levens (" + (int) p.getHealth() + "). Neem het over."); return; }

        // Mijn eigen netherite in de tas terwijl ik diamond draag: aantrekken, zodra het even rustig is.
        if (!fleeing && !luring && extra.isEmpty() && !(task instanceof GearSet) && c.gui.screen() == null && p.onGround() && !p.isOnFire() && !p.isInLava() && !p.isInWater()
            && System.currentTimeMillis() - wearT > 60_000 && Skills.free(c) > 0 && Skills.threats(c, 16).isEmpty()) {
            wearT = System.currentTimeMillis();
            var up = Gear.upgrade(c, s -> true);
            if (!up.isEmpty()) { Log.d("GEAR", "beter armor in de tas: " + Owned.text(up)); wearT += 9 * 60_000; hands.releaseAll(c); if (task != null) task.reset(); extra.push(new Skills.Optional(new Gear.Wear(), "Armor aantrekken")); return; }
        }

        // In brand (niet in lava): weg van het vuur en daarna gewoon door, niet meteen alles stoppen (gezien op Stonehaven:
        // de hele opdracht stopte zonder levensverlies). Duurt het langer dan 10 s of zakken de levens, dan toch de noodstop.
        if (p.isOnFire() && !p.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE)) {
            long now = System.currentTimeMillis();
            if (burnSince == 0) {
                burnSince = now; burnHealth = p.getHealth();
                var hz = hazardAt(c); Log.d("VEILIG", "in brand" + hazard(c) + (hz == null ? ", dat gaat vanzelf uit: ik ga door" : ", ik ga er weg"));
                if (hz != null) {
                    // Een veilige plek kiezen: vaste grond, geen lava binnen 3, zo ver mogelijk van het vuur. Geen? Dan blijven
                    // staan (gezien: "weg van het vuur" liep zo de lava in).
                    var me = p.blockPosition(); BlockPos best = null; double bd = -1;
                    for (int dx = -4; dx <= 4; dx += 2) for (int dz = -4; dz <= 4; dz += 2) for (int dy = -1; dy <= 1; dy++) {
                        var q = me.offset(dx, dy, dz);
                        if (!c.level.getBlockState(q).isAir() || !c.level.getBlockState(q.above()).isAir() || c.level.getBlockState(q.below()).isAir()) continue;
                        if (Resources.Dig.hotNear(c.level, q, 3) || Resources.Dig.fireNear(c.level, q, 1)) continue;
                        double d = q.distSqr(hz); if (d > bd) { bd = d; best = q; }
                    }
                    if (best != null) extra.push(new Skills.Walk(best, 1.0, "weg van het vuur"));
                    else Log.d("VEILIG", "geen veilige plek om heen te gaan, ik blijf staan");
                }
            } else if (onlyBurning(c) && now - burnSince < 30_000) burnHealth = p.getHealth(); // geen reden om te stoppen; bij weinig levens vlucht ik al
            else if (now - burnSince > 10_000 || p.getHealth() < burnHealth - 4) { burnSince = 0; stop("Noodstop: ik blijf branden" + hazard(c) + "."); return; }
        } else if (burnSince != 0 && System.currentTimeMillis() - burnSince > 1500) { Log.d("VEILIG", "brand is uit, ik ga door"); burnSince = 0; }
        // Bijna geen lucht: niet stoppen (dan hangt hij stil en verdrinkt, 27-12), maar zwemmen of naar boven hakken.
        if (p.isUnderWater() && p.getAirSupply() < 60) {
            if (!(extra.peek() instanceof DigOut o && o.surfacing()) && !openWaterAbove(c, p.blockPosition()) && Skills.Unstuck.headroom(c, p.blockPosition()) < 6 && c.level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) { Log.d("VEILIG", "bijna geen lucht: naar boven hakken"); hands.releaseAll(c); extra.push(DigOut.toSurface()); }
            else if (!(extra.peek() instanceof DigOut)) hands.hold(c, Hands.Key.SPRING, true);
        }
        var screen = c.gui.screen();
        // Alleen zonder open menu: anders telt typen in de chat als overnemen.
        if (screen != null) hands.settle();
        if (screen == null && hands.humanInput(c)) { pause("Je nam het over (" + hands.reason + "), dus ik pauzeer. Zeg \"" + AiSpeler.prefix() + " verder\" om door te gaan."); return; }
        boolean ownScreen = screen instanceof AbstractContainerScreen<?>;
        // In bed (de chat staat dan open): het slapen gewoon laten doorlopen tot het ochtend is.
        if (screen instanceof net.minecraft.client.gui.screens.InBedChatScreen && extra.peek() instanceof Skills.Sleep sl) {
            var st = sl.tick(c, hands);
            if (st.state() != Skills.State.BEZIG) { extra.pop(); hands.releaseAll(c); }
            return;
        }
        // Een bord dat ik net neerzette: de tekst typen (het bordscherm telt niet als mijn eigen scherm, dus de taak tikt dan niet).
        if (screen instanceof net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen sc && Skills.Sign.pending != null && System.currentTimeMillis() - Skills.Sign.pendingT < 30_000) {
            String tx = Skills.Sign.pending; Skills.Sign.pending = null; Skills.Sign.typed = true;
            for (int i = 0; i < tx.length(); i++) sc.charTyped(new net.minecraft.client.input.CharacterEvent(tx.charAt(i)));
            sc.onClose(); Log.d("BORD", "tekst \"" + tx + "\" getypt"); return;
        }
        if (screen != null && !ownScreen) {
            // Chat of pauzemenu open: niets doen tot het weer dicht is.
            hands.releaseAll(c); playing = false; Recorder.botActive = false;
            if (screen instanceof ChatScreen) return;
            // Een menu van een andere mod dat vanzelf openging (2-1: Essential, alles stond stil): na 5 s zonder muisbeweging dicht. Een gewoon menu na een minuut.
            double mx = c.mouseHandler.xpos() + c.mouseHandler.ypos(); boolean vreemd = !screen.getClass().getName().startsWith("net.minecraft."); if (vreemd && mx != menuMuis) idle = 0; menuMuis = mx;
            if (++idle > 20 * (vreemd ? 5 : 60)) { Hands.closeScreen(c); idle = 0; Log.d("BRAIN", "menu " + screen.getClass().getSimpleName() + " stond open, ik sluit het en ga door"); }
            return;
        }
        idle = 0;
        playing = true; Recorder.botActive = true;
        Hands.fallback(c);

        // Bijzaken: mobs die mij aanvallen eerst verjagen (timon 23-12: hij werd aangevallen en deed niets terug).
        if (!(extra.peek() instanceof Skills.Defend) && !(extra.peek() instanceof Skills.Flee) && !(extra.peek() instanceof Creepers.Away) && (p.getHealth() >= 10 || !Skills.Flee.again(false)) && defendWait-- <= 0) {
            defendWait = 5;
            // Vlak bij lava eerder reageren: een klap duwt mij er zo in. Dan eerst een stuk van de lava af en daar vechten.
            boolean edge = p.onGround() && World.hot(c.level, p.blockPosition());
            var doing = extra.peek() != null ? extra.peek() : task;
            boolean farm = (doing instanceof Skills.UseSpot || doing instanceof Skills.Repair || doing != null && doing.titel().contains("farm")
                || memory != null && memory.places().entrySet().stream().anyMatch(e -> e.getValue().dim().equals(dim) && e.getKey().toLowerCase(Locale.ROOT).contains("farm") && p.blockPosition().distSqr(new BlockPos(e.getValue().x(), e.getValue().y(), e.getValue().z())) < 32 * 32));
            boolean farmwerk = Skills.Repair.work(doing instanceof Skills.Repair || doing instanceof MendTools.RepairAll, p.getHealth()) || System.currentTimeMillis() < Skills.Defend.tired && p.getHealth() >= 12;
            var a = farmwerk ? List.<net.minecraft.world.entity.LivingEntity>of() : fight(c, farm, edge ? 8 : 5);
            if (!a.isEmpty()) { Log.d("VEILIG", "aangevallen door " + a.get(0).getType().getDescription().getString() + ", ik verdedig me"); hands.releaseAll(c); shut(c); extra.push(new Skills.Defend());
                if (edge) { var away = Wide.arrive(c, p.blockPosition()); if (away != null) { Log.d("VEILIG", "eerst van de lava af"); var w = new Skills.Walk(away, .8, "een plek zonder lava"); w.quick = true; extra.push(new Skills.Optional(w, "Van de lava af")); } } }
        }
        // Bijzaken: 's nachts eerst slapen als er een bed bij je kisten in de buurt is (timon 23-12), hooguit eens per 3 minuten.
        // Niet met een kist open (gezien 25-12: naar bed met de kist nog open, daarna "Kist ging dicht voordat ik klaar was").
        if (extra.isEmpty() && ++sleepCheck % 100 == 0 && c.gui.screen() == null && Skills.night(c) && System.currentTimeMillis() - lastSleep > 180_000 && memory != null) {
            var b = Skills.bed(c, 48, q -> !Skills.Sleep.skip(q) && memory.chests().stream().anyMatch(ch -> ch.dim().equals(dim) && Math.abs(ch.x() - q.getX()) <= 12 && Math.abs(ch.y() - q.getY()) <= 6 && Math.abs(ch.z() - q.getZ()) <= 12));
            if (b != null) { lastSleep = System.currentTimeMillis(); Log.d("SLAPEN", "het is nacht, eerst slapen in het bed bij " + b.toShortString()); hands.releaseAll(c);
                // Daarna te voet terug naar waar ik buiten stond (gezien: na het slapen vliegen aan in het huisje en tegen
                // het plafond duwen tot alles mislukte).
                var out = p.blockPosition().mutable(); for (int k = 0; k < 40 && c.level.getBlockState(out.below()).getCollisionShape(c.level, out.below()).isEmpty(); k++) out.move(0, -1, 0);
                // Verder dan 12 blokken: Go loopt eerst de deur uit en vliegt dan.
                extra.push(Skills.Fly.canFly(c) && out.distSqr(b) > 12 * 12 ? new Skills.Go(out.immutable(), "waar ik voor het slapen stond") : new Skills.Walk(out.immutable(), 2, "waar ik voor het slapen stond"));
                extra.push(new Skills.Sleep(b)); }
        }
        // Bijzaken: eten.
        int food = p.getFoodData().getFoodLevel();
        // timon 23-12: "zorg dat hij blijft eten als de hunger low is". Bij 14 of minder (7 drumsticks) eten, steeds weer tot
        // het weer vol genoeg is; bij 6 of minder ook midden in een bijzaak.
        boolean hungry = food <= 14 || p.getHealth() < 18 && food < 20;
        // Helemaal geen eten bij me: halen voordat het nodig is.
        if (!hungry && extra.isEmpty() && ++etenNo % 100 == 0 && dim.equals("minecraft:overworld") && c.gui.screen() == null && System.currentTimeMillis() - foodFetch > 600_000 && Skills.count(c, Skills::food) == 0) {
            foodFetch = System.currentTimeMillis(); var t = fetchFood(c, 600); if (t != null) extra.push(new Skills.Optional(t, "Eten meenemen"));
        }
        boolean eatPause = System.currentTimeMillis() - Skills.Eat.failT < (food <= 6 ? 10_000 : 60_000);
        if (hungry && !eatPause && (extra.isEmpty() || food <= 6 && !(extra.peek() instanceof Skills.Eat)) && !(task instanceof Skills.Eat)) {
            if (Skills.count(c, Skills::food) > 0) extra.push(new Skills.Eat());
            else if (memory != null && System.currentTimeMillis() - foodFetch > 120_000) {
                // Geen eten bij me: uit de dichtstbijzijnde kist die ik ken met eten erin.
                foodFetch = System.currentTimeMillis();
                var best = foodChest(c, food <= 10 ? 1500 : 600); // ver van huis zonder eten: wel terug, anders genees ik niet meer (30-12)
                if (best != null) {
                    Log.d("ETEN", "honger en geen eten bij me: eten halen uit de kist bij " + best.x() + " " + best.y() + " " + best.z());
                    extra.push(new Skills.Chest(new BlockPos(best.x(), best.y(), best.z()), true, Skills::food, 32, "Eten ophalen"));
                } else if (food <= 6) say.accept("Ik heb honger en geen eten bij me, en ik ken geen kist met eten.");
            }
        }

        // Bijzaken: gereedschap bijna op en er is een xp-farm bekend: eerst repareren, daarna terug en verder.
        if (extra.isEmpty() && repairWait-- <= 0) { repairWait = 100; repair(c, false); }

        if (wrongWorld(c)) return;
        Skills.Task run = !extra.isEmpty() ? extra.peek() : current(c);
        if (run == null) return;
        if (++logTick % 10 == 0) {
            var v = p.getDeltaMovement();
            Log.d("BEWEGING", String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f  v %.2f %.2f %.2f  kijk %.0f/%.0f  toetsen %s%s%s%s  | %s | %s",
                p.getX(), p.getY(), p.getZ(), v.x, v.y, v.z, p.getYRot(), p.getXRot(), hands.heldKeys(),
                p.onGround() ? " grond" : "", Skills.Fly.flying(c) ? " vliegt" : "", p.horizontalCollision ? " muur" : "",
                run.titel(), run.doing()));
        }
        Skills.Status s;
        try { s = run.tick(c, hands); }
        catch (RuntimeException e) { AiSpeler.LOG.error("Vaardigheid mislukt", e); stop("Er ging iets mis: " + e.getClass().getSimpleName() + ". Zie logs/latest.log."); return; }
        // Voortgang bijhouden: stilstand van een seconde of langer gaat in het pauzelogboek, en na 25 seconden zonder
        // voortgang zegt hij dat hij vastzit en probeert hij iets anders (in plaats van eindeloos te blijven staan).
        orderTicks++;
        if (s.state() == Skills.State.BEZIG) { s = muur(c, run, s); if (s == null) return; }
        if (s.state() == Skills.State.BEZIG && progress(c, run)) {
            orderStill++;
            boolean exempt = run instanceof Skills.Wait || run instanceof Skills.UseSpot || run instanceof Skills.Repair || run instanceof Skills.Eat || run instanceof Skills.Defend || run instanceof Skills.Flee || run instanceof Skills.Sleep || stationary(run);
            if (!exempt && stillTicks > 20 * 25) {
                String why = run.doing();
                stillTicks = 0;
                if (run.unstick("Ik kom al 25 seconden niet verder" + (why.isEmpty() ? "" : " (" + why + ")") + ".")) { hands.releaseAll(c); return; }
                s = Skills.Status.fail("Ik kom al 25 seconden niet verder" + (why.isEmpty() ? "" : " (" + why + ")") + ".");
            }
        }
        // Rondjes draaien (gezien 24-12: 700 tot 1300 graden in 10 s, en alleen een melding): bij hakken meteen een andere plek,
        // anders loskomen en opnieuw; nog eens binnen 90 s, dan een andere route of opgeven.
        if (spinning) {
            spinning = false;
            boolean exempt = run instanceof Skills.Unstuck || run instanceof DigOut || DigOut.busy() || run instanceof Skills.Wait || run instanceof Skills.UseSpot || run instanceof Skills.Repair || run instanceof Skills.Eat
                || run instanceof Skills.Defend || run instanceof Skills.Flee || run instanceof Skills.Sleep || run.doing().contains("wacht") || c.gui.screen() != null || stationary(run);
            if (s.state() == Skills.State.BEZIG && !exempt) {
                long now = System.currentTimeMillis(); boolean again = now - lastSpinT < 90_000; lastSpinT = now;
                String why = "Ik draai rondjes zonder op te schieten" + (run.doing().isEmpty() ? "" : " (" + run.doing() + ")") + ".";
                if ((again || run.gained(c) >= 0) && run.unstick(why)) { Log.d("MEEKIJKEN", "rondjes: andere plek of route. " + run.titel()); hands.releaseAll(c); return; }
                if (!again) { Log.d("MEEKIJKEN", "rondjes: loskomen en opnieuw. " + run.titel()); hands.releaseAll(c); run.reset(); extra.push(new Skills.Unstuck()); return; }
                s = Skills.Status.fail(why);
            }
        }
        // Vast op één plek (binnen 2 blokken, niets erbij, de taak meldt geen voortgang) terwijl ik wel beweeg: heen en weer,
        // tegen een plafond, tegen een wandje springen. Na 10 s: los komen en dan opnieuw. Nog eens op dezelfde plek binnen
        // 90 s: dan pas opgeven (zoals na 25 s stilstand).
        if (s.state() == Skills.State.BEZIG && !(run instanceof Skills.Unstuck) && !(run instanceof DigOut) && !DigOut.busy() && boxed(c, run)) {
            boolean exempt = run instanceof Skills.Wait || run instanceof Skills.UseSpot || run instanceof Skills.Repair || run instanceof Skills.Eat
                || run instanceof Skills.Defend || run instanceof Skills.Flee || run instanceof Skills.Sleep || run.doing().contains("wacht") || c.gui.screen() != null || stationary(run);
            if (!exempt) {
                var here = c.player.blockPosition();
                boolean again = lastStuckAt != null && lastStuckAt.distSqr(here) < 4 * 4 && System.currentTimeMillis() - lastStuckT < 90_000;
                lastStuckAt = here; lastStuckT = System.currentTimeMillis(); anchor = null;
                String why = "Ik hang al 6 seconden op dezelfde plek" + (run.doing().isEmpty() ? "" : " (" + run.doing() + ")") + ".";
                note(why + " " + run.titel());
                // Met opzet diep onder de grond (cobwebs): eerst de gang opnieuw rekenen, niet naar boven (dat kostte 25-12 elke keer 9 minuten).
                boolean below = Wide.Webs.below(c);
                if (below && run.unstick(why)) { hands.releaseAll(c); return; }
                if (!again) { hands.releaseAll(c); run.reset();
                    // Weinig ruimte boven mij: dan zit ik in een gat; zelf een weg naar buiten zoeken of hakken.
                    boolean pit = !below && Skills.Fly.canFly(c) && !DigOut.hopeless(here) && Skills.Unstuck.headroom(c, here) < 6;
                    if (pit) Log.d("UITGANG", why);
                    extra.push(pit ? DigOut.best(c) : new Skills.Unstuck()); return; }
                if (run.unstick(why)) { hands.releaseAll(c); return; }
                s = Skills.Status.fail(why);
            }
        }
        // Druk bezig zonder dat het iets oplevert (timon 24-12: hij bleef boven het water naar clay hakken, en timon moest dat zelf
        // zien): zelf een andere aanpak kiezen.
        if (DigOut.busy()) anchor = null;
        if (s.state() == Skills.State.BEZIG && !(run instanceof Skills.Unstuck)) {
            boolean exempt = DigOut.busy() || run instanceof Skills.Wait || run instanceof Skills.UseSpot || run instanceof Skills.Repair || run instanceof Skills.Eat
                || run instanceof Skills.Defend || run instanceof Skills.Flee || run instanceof Skills.Sleep || run.doing().contains("wacht") || c.gui.screen() != null || stationary(run);
            int inv = 0; for (var st : p.getInventory().getNonEquipmentItems()) inv += st.getCount();
            String why = exempt ? yield.pause(System.currentTimeMillis()) : yield.check(System.currentTimeMillis(), p.getX(), p.getY(), p.getZ(), inv, run.titel(), hands.moving(), hands.holding(Hands.Key.AANVAL));
            if (!why.isEmpty()) {
                Log.d("VOORTGANG", why + ": " + run.titel() + " (" + run.doing() + "), ik kies een andere aanpak");
                note(why + ". " + run.titel());
                if (run.unstick(why + ".")) { hands.releaseAll(c); return; }
                // Alleen als er echt niets gebeurt opgeven; breekt hij wel blocks maar raapt hij niets op, dan mag dat doorgaan.
                if (!why.contains("hakken")) s = Skills.Status.fail(why + ".");
            }
        } else yield.pause(System.currentTimeMillis());
        if (s.state() == Skills.State.BEZIG) {
            var gave = coachTick(c, run);
            if (gave == null) return;
            if (!gave.isEmpty()) s = Skills.Status.fail(gave);
        }
        if (s.state() == Skills.State.KLAAR && s.info() != null && (s.info().startsWith("Deels") || s.info().contains("Ik stop"))) partial = true;
        if (s.state() != Skills.State.BEZIG) Log.d("TAAK", s.state() + " " + run.titel() + (s.info() == null || s.info().isEmpty() ? "" : ": " + s.info()));
        switch (s.state()) {
            case BEZIG -> {}
            case KLAAR -> {
                hands.releaseAll(c);
                if (!extra.isEmpty()) extra.pop();
                else { if (!s.info().isEmpty()) say.accept(s.info()); coachSolved(); coachReset(); task = null; step++; stepRetries = 0; if (recovering > 0) recovering--; else rethinks = 0; }
            }
            case MISLUKT -> {
                hands.releaseAll(c);
                if (!extra.isEmpty()) { extra.pop(); if (!s.info().isEmpty()) say.accept(s.info()); }
                else if (Skills.free(c) == 0 && fullInfo(s.info()) && fullFail(c)) {
                    // Mislukt doordat de tas vol is: eerst legen en dan dezelfde stap opnieuw, niet overslaan.
                    task = null; partial = true;
                } else {
                    failedMsg = "Dit lukte niet: " + s.info() + " Zeg \"" + AiSpeler.prefix() + " verder\" om het opnieuw te proberen, \""
                        + AiSpeler.prefix() + " overslaan\" voor de volgende stap of \"" + AiSpeler.prefix() + " stop\".";
                    // Eerst meteen nog een keer (zonder stil te staan), pas daarna nadenken (taalmodel, met jouw eigen oplossingen als voorbeeld); intussen staat hij stil.
                    // Niet in de nether (gezien: het taalmodel stuurde hem naar een fortress en daarna naar het lavameer).
                    boolean nether = c.level.dimension().equals(net.minecraft.world.level.Level.NETHER);
                    // Een farmopdracht (mijnen, farmen): nooit een zelfbedacht plan (26-12: "cod naar iron blocks" in de kist "materials"),
                    // maar dezelfde opdracht opnieuw, tot 20 keer, met eerst een halve minuut pauze.
                    if (run instanceof Quarry || run instanceof FarmLoop || Quarry.active()) {
                        if (++farmRetries <= 20) { task = null; partial = true; extra.push(new Skills.Wait(30)); say.accept("Dat lukte niet (" + s.info() + "). Ik probeer dezelfde opdracht over een halve minuut opnieuw (" + farmRetries + "/20)."); return; }
                        // Twintig keer niet: naar huis, vijf minuten wachten en dan opnieuw (niet zonder plan in de mijn blijven hangen).
                        farmRetries = 0; task = null; partial = true;
                        var hs = homeSpot();
                        extra.push(new Skills.Wait(300));
                        if (hs != null) extra.push(Skills.travel(c, hs, "naar huis"));
                        say.accept("Het mijnen lukt al twintig keer niet (" + s.info() + "). Ik ga naar huis en probeer het over vijf minuten opnieuw."); return;
                    }
                    if (!s.info().startsWith("Ik stop:") && !s.info().startsWith(GAVE_UP) && coachFailed(c, run, s.info(), nether)) { partial = true; return; }
                    if (!nether && stepRetries >= 1 && !s.info().startsWith("Ik stop:") && rethinks < 2 && helper != null && helper.test(run.titel(), s.info())) {
                        rethinks++; waitingHelp = true; release();
                        say.accept("Dat lukte niet (" + s.info() + "). Ik bedenk een andere aanpak…");
                    } else if (stepRetries < 1 && !s.info().startsWith("Ik stop:")) {
                        // Niet pauzeren (timon 23-12: "zorg dat hij doorloopt en niet stopt, het maakt niet uit hoe lang hij
                        // erover doet"): eerst dezelfde stap nog een keer, opnieuw opgebouwd vanaf waar ik nu sta.
                        stepRetries++; task = null; partial = true;
                        say.accept("Dat lukte niet (" + s.info() + "). Ik probeer het nog een keer.");
                    } else if (step + 1 < plan.steps().size()) {
                        coachReset(); stepRetries = 0; task = null; step++; partial = true;
                        say.accept("Dit lukte niet: " + s.info() + " Ik sla deze stap over en ga door met de volgende.");
                    } else {
                        partial = true; task = null; step++;
                        say.accept("Dit lukte niet: " + s.info());
                    }
                }
            }
            case OPSLAG_NODIG -> storage(c);
        }
    }

    // ------------------------------------------------------------------ meekijken (zie Coach)
    private static final String GAVE_UP = "Ik probeerde alles";
    private void coachReset() { coach.clear(); watch.reset(); advising = null; goodAt = null; goodCount = -1; coachInv = -1; coachFrom = null; }
    private void coachSolved() {
        var a = coach.solved();
        if (a == null) return;
        advising = null; Log.d("MEEKIJKEN", "opgelost met " + a.id); coach.save(coachFile);
    }
    private static int items(Minecraft c) { int n = 0; for (var st : c.player.getInventory().getNonEquipmentItems()) n += st.getCount(); return n; }
    private static boolean unsafe(Minecraft c) { return c.player.isInLava() || c.player.isOnFire() || c.player.isUnderWater() && !Skills.diver(c); }
    private Set<Coach.Act> actsFor(Minecraft c, boolean failed) {
        var out = EnumSet.of(Coach.Act.LOSKOMEN, Coach.Act.OPNIEUW);
        if (!failed) out.add(Coach.Act.ANDERE_PLEK);
        if (Skills.Fly.canFly(c) && !DigOut.hopeless(c.player.blockPosition()) && !Wide.Webs.below(c)) out.add(Coach.Act.OPEN_RUIMTE);
        if (goodAt != null && goodDim.equals(dim) && goodAt.distSqr(c.player.blockPosition()) > 8 * 8) out.add(Coach.Act.TERUG);
        // Bij een lijst nooit de hele lijst opnieuw opbouwen, maar als laatste alleen dit item laten zitten (die kwam eerst nooit aan de beurt).
        if (!failed && task instanceof Gather) { out.add(Coach.Act.OVERSLAAN); out.remove(Coach.Act.OPNIEUW); }
        // Mijnen: niet de mijn uit voor één vast blok (26-12: "lava/water dichtmaken" 6 s vast, toen 135 stappen naar boven en terug).
        if (Quarry.active()) { out.remove(Coach.Act.OPEN_RUIMTE); out.remove(Coach.Act.TERUG); out.remove(Coach.Act.ANDERE_PLEK); }
        return out;
    }
    /** Elke tick tijdens een taak. Geeft "" als alles goed gaat, null als ik net ingreep, of een reden om deze stap op te geven. */
    private long lifeT; private int lifeInv, lifeGot; private net.minecraft.world.phys.Vec3 lifePos; private boolean lifeLogged;
    private String coachTick(Minecraft c, Skills.Task run) {
        long now = System.currentTimeMillis(); collectAdvice();
        boolean skip = !extra.isEmpty() || unsafe(c) || Stations.MachineSmelt.active() || Skills.Wait.active() || run instanceof Skills.Wait || run instanceof Skills.UseSpot || run instanceof Skills.Repair || run instanceof Skills.Eat
            || run instanceof Skills.Defend || run instanceof Skills.Flee || run instanceof Skills.Sleep || (run.doing().contains("wacht") || stationary(run)) && !Stations.Smelt.stalled(); // een vastgelopen oven: wel meekijken
        // Algemene waakhond (timon 26-12: "hij staat weer lang stil zorg ervoor dat mijn ai dat oplost"): verandert er 3 minuten
        // niets aan tas, plek of opbrengst, dan kijk ik toch mee, ook bij ovens, wachten of een open scherm. Veiligheid gaat voor.
        { var pp = c.player; int iv = items(c), gn = run.gained(c);
          if (lifeT == 0 || iv != lifeInv || gn != lifeGot || lifePos == null || pp.position().distanceToSqr(lifePos) > 4) { lifeT = now; lifeInv = iv; lifeGot = gn; lifePos = pp.position(); }
          if (skip && extra.isEmpty() && !unsafe(c) && !(run instanceof Skills.Defend) && !(run instanceof Skills.Flee) && !(run instanceof Skills.Eat) && !(run instanceof Skills.Sleep) && now - lifeT > 180_000) {
              if (!lifeLogged) { lifeLogged = true; Log.d("MEEKIJKEN", "3 min niets veranderd bij " + run.titel() + " (" + run.doing() + "): ik kijk toch mee"); }
              skip = false;
          } else if (now - lifeT < 180_000) lifeLogged = false; }
        if (skip) { watch.pause(now); coachFrom = null; return ""; }
        var p = c.player; int inv = items(c), got = run.gained(c);
        // Weer resultaat? Telt pas vanaf het moment dat de gekozen actie klaar is en de taak zelf weer loopt.
        if (coachFrom == null) { coachFrom = p.position(); coachInv = inv; }
        boolean gain = got >= 0 ? goodCount >= 0 && got > goodCount : inv != coachInv || p.position().distanceToSqr(coachFrom) > 24 * 24;
        if (got >= 0 && (goodCount < 0 || got != goodCount)) goodCount = got;
        if (got < 0) goodCount = -1;
        if (gain) { goodAt = p.blockPosition(); goodDim = dim; coachSolved(); coachFrom = p.position(); coachInv = inv; }
        String why = watch.check(now, p.getX(), p.getY(), p.getZ(), inv, got, coach.open());
        if (why.isEmpty()) return "";
        var allowed = actsFor(c, false); String key = Coach.key(dim, run.titel(), why);
        for (int i = 0; i < Coach.Act.values().length; i++) {
            var a = coach.next(key, allowed, why.startsWith("op dezelfde"));
            if (a == null) break;
            if (!act(c, run, a, why)) { coach.impossible(); continue; }
            Log.d("MEEKIJKEN", why + ": " + run.titel() + " (" + run.doing() + "), ik kies " + a.id); note("Meekijken: " + why + ", ik kies " + a.id + ". " + run.titel());
            coach.save(coachFile); ask(c, run, why, allowed);
            return null;
        }
        coach.unsolved(key); coach.save(coachFile); Log.d("MEEKIJKEN", "niet opgelost: " + key);
        return GAVE_UP + ", maar " + why + ".";
    }
    /** Een stap mislukte. Eerst wat bij dit probleem eerder hielp; in de nether ook de andere vaste acties en de keuze van het
     * taalmodel (een vrij plan van het taalmodel mag daar niet: dat stuurde hem een keer naar het lavameer). */
    private boolean coachFailed(Minecraft c, Skills.Task run, String why, boolean nether) {
        // Het ligt hier niet: vrijkomen of opnieuw proberen op dezelfde plek helpt dan niet (dat zoekt Resources.Find ergens anders).
        if (notHere(why)) return false;
        if (unsafe(c)) return false;
        collectAdvice();
        var allowed = actsFor(c, true); String key = Coach.key(dim, run.titel(), why);
        if (coach.known(key, allowed) == null && (!nether || stepRetries < 1)) { if (nether) ask(c, run, why, allowed); return false; }
        var a = coach.next(key, allowed, true);
        if (a == null) { coach.save(coachFile); return false; }
        if (!act(c, run, a, why)) { coach.impossible(); return false; }
        Log.d("MEEKIJKEN", "mislukt (" + why + "): " + run.titel() + ", ik kies " + a.id); coach.save(coachFile);
        say.accept("Dat lukte niet (" + why + "). Ik probeer: " + a.uitleg + ".");
        task = null; ask(c, run, why, allowed);
        return true;
    }
    /** De speler grijpt zelf in via de chat. */
    boolean teach(Minecraft c, Coach.Act a) {
        if (task == null || !extra.isEmpty() || waitingHelp || c.player == null || c.level == null || unsafe(c) || !actsFor(c, false).contains(a)) return false;
        var run = task; String why = c.player.position().distanceTo(coachFrom == null ? c.player.position() : coachFrom) < 5 ? "op dezelfde plek zonder voortgang" : "er komt niets bij";
        String key = Coach.key(dim, run.titel(), why);
        if (!act(c, run, a, "De speler vroeg het")) return false;
        coach.taught(key, a); watch.reset(); Log.d("MEEKIJKEN", "van de speler: " + a.id + " bij " + key);
        return true;
    }
    private int tickNo;
    /** In een mob farm horen creepers erbij: daar niet weglokken. */
    private boolean mobFarm(net.minecraft.world.entity.player.Player p) {
        var doing = extra.peek() != null ? extra.peek() : task;
        return doing instanceof Skills.UseSpot || doing instanceof Skills.Repair || memory != null && memory.places().entrySet().stream().anyMatch(e -> e.getValue().dim().equals(dim)
            && e.getKey().toLowerCase(Locale.ROOT).matches(".*(xp|mob|creeper).*") && p.blockPosition().distSqr(new BlockPos(e.getValue().x(), e.getValue().y(), e.getValue().z())) < 32 * 32);
    }
    static boolean notHere(String why) { return why.matches("(?i)(in de nether niets gevonden: )?geen (vrijliggend |powder snow |[a-z_ ]*boom ).*"); }
    private boolean act(Minecraft c, Skills.Task run, Coach.Act a, String why) {
        switch (a) {
            case ANDERE_PLEK -> { if (!run.unstick(why)) return false; hands.releaseAll(c); }
            case OVERSLAAN -> { Wide.Webs.skipCurrent(); if (!run.defer(why)) return false; hands.releaseAll(c); }
            case OPNIEUW -> { hands.releaseAll(c); task = null; }
            case OPEN_RUIMTE -> { hands.releaseAll(c); run.reset(); extra.push(DigOut.best(c)); }
            case LOSKOMEN -> { hands.releaseAll(c); run.reset(); extra.push(new Skills.Unstuck()); }
            case TERUG -> { hands.releaseAll(c); run.reset(); extra.push(new Skills.Go(goodAt, "de plek waar het wel lukte")); }
        }
        coachFrom = null; return true;
    }
    /** Vraag het taalmodel alvast wat het zou kiezen als dit niet helpt. De bot wacht er niet op. */
    private void ask(Minecraft c, Skills.Task run, String why, Set<Coach.Act> allowed) {
        if (adviser == null || describe == null || advising != null || coach.advice != null) return;
        try {
            adviseFrom = EnumSet.copyOf(allowed); adviseFrom.removeAll(coach.tried());
            if (adviseFrom.isEmpty()) return;
            advising = adviser.apply(Coach.prompt(run.titel(), run.doing(), why, describe.get(), Log.recent(), coach.tried(), adviseFrom));
        } catch (RuntimeException e) { advising = null; Log.d("MEEKIJKEN", "vragen lukte niet: " + e); }
    }
    private void collectAdvice() {
        if (advising == null || !advising.isDone()) return;
        var f = advising; advising = null;
        try {
            String answer = f.getNow(null); coach.advice = Coach.parse(answer, adviseFrom);
            Log.d("MEEKIJKEN", "taalmodel: " + (coach.advice == null ? "geen bruikbare keuze" : coach.advice.id) + " | " + (answer == null ? "" : answer.substring(0, Math.min(200, answer.length()))));
        } catch (RuntimeException e) { Log.d("MEEKIJKEN", "taalmodel antwoordt niet (" + e.getClass().getSimpleName() + "), ik ga door met de vaste acties"); }
    }

    private int repairWait, logTick;
    private final Set<String> warnedWorn = new HashSet<>();
    /** Versleten gereedschap met Mending en een bekende xp-farm: erheen, mobs slaan tot het weer heel is, terug.
     * Met asked=true (opdracht "repareer") ook zonder dat het bijna op is, en met uitleg als het niet kan. */
    boolean repair(Minecraft c, boolean asked) {
        if (memory == null) return false;
        if (!asked && Skills.Repair.dry()) return false;
        if (asked && Skills.Repair.dry()) { say.accept("De xp farm gaf net twee keer geen mobs. Staat hij aan? Ik probeer het over " + Math.max(1, (Skills.Repair.dryUntil - System.currentTimeMillis()) / 60_000) + " minuten weer."); return false; }
        var inv = c.player.getInventory();
        net.minecraft.world.item.ItemStack worst = null;
        for (int i = 0; i < 36; i++) {
            var s = inv.getItem(i);
            if (s.isEmpty() || !s.isDamageableItem() || s.getDamageValue() == 0) continue;
            boolean need = asked ? !Skills.repaired(s.getMaxDamage(), s.getDamageValue()) : Skills.worn(s.getMaxDamage(), s.getDamageValue());
            if (!need) continue;
            if (!Skills.mending(s)) {
                if (!asked && dim.equals("minecraft:overworld") && Opknappen.nodig(s)) {
                    hands.releaseAll(c); if (!Quarry.active()) extra.push(Skills.travel(c, c.player.blockPosition(), "terug naar het werk"));
                    extra.push(new Skills.Optional(new Opknappen(this), "Silk touch pickaxe repareren"));
                    say.accept("Mijn silk touch pickaxe is bijna op. Ik maak hem heel met diamonds en ga daarna verder."); return true;
                }
                if (!asked && dim.equals("minecraft:overworld") && NieuwePick.nodig(c)) {
                    hands.releaseAll(c); if (!Quarry.active()) extra.push(Skills.travel(c, c.player.blockPosition(), "terug naar het werk"));
                    extra.push(new Skills.Optional(new NieuwePick(this, Plan.pieceOrder(NieuwePick.OPDRACHT)), "Nieuwe silk touch pickaxe maken"));
                    say.accept("Mijn silk touch pickaxe kan niet meer op het anvil. Ik maak eerst een nieuwe en ga daarna verder."); return true;
                }
                if (Opknappen.teDuur(s)) { if (!Opknappen.heel(c) && warnedWorn.add("silk " + s.getDamageValue() / 200)) say.accept("Mijn silk touch pickaxe kan niet meer op het anvil. Ik heb een nieuwe nodig."); continue; }
                if (warnedWorn.add(itemId(s))) say.accept(s.getHoverName().getString() + " is bijna kapot en heeft geen Mending; dat kan ik in de xp-farm niet repareren.");
                continue;
            }
            if (worst == null || (double) s.getDamageValue() / s.getMaxDamage() > (double) worst.getDamageValue() / worst.getMaxDamage()) worst = s;
        }
        // Ook je armor (timon 23-12: "mijn armor was low"). Mending verdeelt de xp over wat je draagt en vasthoudt.
        net.minecraft.world.entity.EquipmentSlot worstArmor = null;
        for (var slot : new net.minecraft.world.entity.EquipmentSlot[] { net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET }) {
            var s = c.player.getItemBySlot(slot);
            if (s.isEmpty() || !s.isDamageableItem() || s.getDamageValue() == 0) continue;
            boolean need = asked ? !Skills.repaired(s.getMaxDamage(), s.getDamageValue()) : Skills.worn(s.getMaxDamage(), s.getDamageValue());
            if (!need) continue;
            if (!Skills.mending(s)) { if (warnedWorn.add(itemId(s))) say.accept(s.getHoverName().getString() + " is bijna kapot en heeft geen Mending; dat kan ik in de xp-farm niet repareren."); continue; }
            if (worstArmor == null || (double) s.getDamageValue() / s.getMaxDamage() > (double) c.player.getItemBySlot(worstArmor).getDamageValue() / c.player.getItemBySlot(worstArmor).getMaxDamage()) worstArmor = slot;
        }
        if (worst == null && worstArmor != null) worst = c.player.getItemBySlot(worstArmor);
        if (worst == null) { if (asked) say.accept("Niets te repareren: geen beschadigd gereedschap of armor met Mending."); return false; }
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
        if (!asked && !Quarry.active()) extra.push(Skills.travel(c, back, "terug naar het werk")); // mijnen: zelf terug door de schacht
        var spot = memory.spot(farmName);
        // In dezelfde reis ook de andere tools die al een flink stuk op zijn: scheelt straks weer een reis.
        var more = new LinkedHashSet<net.minecraft.world.item.Item>();
        for (int i = 0; i < 36; i++) { var s = inv.getItem(i); if (!s.isEmpty() && s.isDamageableItem() && !s.is(worst.getItem()) && Skills.mending(s) && !Skills.mine(s) && s.getDamageValue() > s.getMaxDamage() * .4) more.add(s.getItem()); }
        for (var it : more) extra.push(new Skills.Repair(it, spot));
        extra.push(worstArmor != null && c.player.getItemBySlot(worstArmor) == worst ? new Skills.Repair(worstArmor, spot) : new Skills.Repair(worst.getItem(), spot));
        if (spot != null && spot.dim().equals(dim)) extra.push(new Skills.Assume(spot));
        extra.push(Skills.travel(c, new BlockPos(farm.x(), farm.y(), farm.z()), farmName));
        say.accept(worst.getHoverName().getString() + " is bijna op. Ik ga naar " + farmName + " om te repareren" + (asked ? "." : " en kom daarna terug."));
        return true;
    }

    /** Inventaris vol: alles gesorteerd wegbrengen (elk item naar een kist waar het al in zit, de rest naar "opslag")
     * en terugkeren. */
    private long lastStorage; private int storageRepeats, homeTrips, compactTries;
    /** 9 van het eerste worden 1 van het tweede (vanilla 3x3-recepten). */
    private static final String[][] COMPACT = { {"minecraft:ice", "minecraft:packed_ice"}, {"minecraft:packed_ice", "minecraft:blue_ice"}, {"minecraft:iron_ingot", "minecraft:iron_block"}, {"minecraft:gold_ingot", "minecraft:gold_block"}, {"minecraft:redstone", "minecraft:redstone_block"}, {"minecraft:lapis_lazuli", "minecraft:lapis_block"}, {"minecraft:diamond", "minecraft:diamond_block"}, {"minecraft:emerald", "minecraft:emerald_block"}, {"minecraft:coal", "minecraft:coal_block"}, {"minecraft:slime_ball", "minecraft:slime_block"}, {"minecraft:copper_ingot", "minecraft:copper_block"}, {"minecraft:wheat", "minecraft:hay_block"}, {"minecraft:bone_meal", "minecraft:bone_block"} }; private long lastHomeTrip;
    /** Boven mij alleen water tot aan de lucht (open water): dan gewoon recht omhoog zwemmen, niet hakken of langs een omweg. */
    static boolean openWaterAbove(Minecraft c, net.minecraft.core.BlockPos p) {
        for (int d = 1; d <= 24; d++) {
            var q = p.above(d); var st = c.level.getBlockState(q);
            if (st.isAir()) return true;
            if (st.getFluidState().is(net.minecraft.tags.FluidTags.WATER) && st.getCollisionShape(c.level, q).isEmpty()) continue;
            // Iets dat geen heel blok is (lily pad, kelp-top): daar kom ik doorheen of langs (27-12: "geen lucht boven mij" terwijl recht omhoog vrij was).
            return !st.isCollisionShapeFullBlock(c.level, q);
        }
        return false;
    }
    private int tossN; private long tossT;
    private java.util.ArrayDeque<Long> dives;
    private int rescues, gevaarNo, etenNo; private long rescueAt;
    /** De dichtstbijzijnde kist met eten in deze wereld waar ik uit mag pakken, of null. */
    /** Een kist met maar een paar stuks eten telt als 150 blokken verder (30-12: twee carrots gepakt met 5 levens). */
    static double foodCost(double dist, int n) { return n < 8 ? dist + 1000 : n < 16 ? dist + 150 : dist; } // 2-1: één carrot in de mijn in plaats van de porkchop thuis
    private Memory.Chest foodChest(Minecraft c, double max) {
        if (memory == null) return null;
        String here = c.level.dimension().identifier().toString(); Memory.Chest best = null; double bd = 1e18; var me = c.player.blockPosition();
        for (var ch : memory.chests()) {
            var q = new BlockPos(ch.x(), ch.y(), ch.z());
            if (!ch.dim().equals(here) || !memory.mayTake(ch) || Skills.Open.UNREACHABLE.contains(q) || ch.items().entrySet().stream().noneMatch(e -> e.getValue() > 0 && Skills.foodId(e.getKey()))) continue;
            int n = ch.items().entrySet().stream().filter(e -> Skills.foodId(e.getKey())).mapToInt(Map.Entry::getValue).sum();
            double d = Math.sqrt(me.distSqr(q)); if (d > max) continue;
            d = foodCost(d, n); if (d < bd) { bd = d; best = ch; }
        }
        return best;
    }
    /** Mag deze stapel thuisblijven als ik naar de nether ga? same = stapels van dezelfde soort die ik al houd, fillers = stapels bouwblokken
     * die ik al houd. Wat de lijst nodig heeft blijft, behalve goedkoop spul boven twee stapels. Eén stapel bouwblokken gaat altijd mee. */
    static boolean netherJunk(String id, boolean wanted, int same, int fillers) {
        if (id.matches("minecraft:(.*bucket|torch|crafting_table|flint_and_steel|firework_rocket|ender_pearl|.*arrow|totem_of_undying|obsidian)")) return false;
        if (wanted) return cheap(id) && same >= 2;
        return !Skills.FILLERS.contains(id) || fillers >= 1;
    }
    private Skills.Task netherBag(Minecraft c, String item, String block) {
        java.util.function.Predicate<net.minecraft.world.item.ItemStack> what = st -> {
            if (st.isEmpty()) return false;
            String id = itemId(st);
            if (id.equals(item) || id.equals(block)) return false;
            if (Gear.armorTier(id) >= 0) return !Gather.wanted(id) && surplus(Minecraft.getInstance()).test(st);
            if (!goods(st)) return false;
            int same = 0, fillers = 0;
            for (var x : Minecraft.getInstance().player.getInventory().getNonEquipmentItems()) {
                if (x == st) break;
                if (x.isEmpty()) continue;
                if (itemId(x).equals(id)) same++;
                if (Skills.FILLERS.contains(itemId(x))) fillers++;
            }
            return netherJunk(id, Gather.wanted(id), same, fillers);
        };
        int n = Resources.Toss.stacks(c, what); var hm = home();
        if (n < 3 || hm == null) return null;
        double far = c.player.blockPosition().distSqr(hm);
        if (far > 1500.0 * 1500) return null;
        Log.d("OPSLAG", "voor de nether: " + n + " stapels rommel thuis laten, vrij " + Skills.free(c));
        var seq = new ArrayList<Skills.Task>();
        if (far > 48 * 48) seq.add(Skills.travel(c, hm, "naar huis om rommel weg te leggen"));
        seq.add(new Skills.Later("Rommel wegleggen", () -> storeIn(Minecraft.getInstance(), what, () -> stashTask(Minecraft.getInstance(), what, true))));
        return new Skills.Optional(new Skills.Seq(seq), "Rommel wegleggen voor de nether");
    }
    private Skills.Task fetchFood(Minecraft c, double max) {
        var ch = foodChest(c, max); if (ch == null) return null;
        Log.d("ETEN", "eten halen uit de kist bij " + ch.x() + " " + ch.y() + " " + ch.z());
        return new Skills.Chest(new BlockPos(ch.x(), ch.y(), ch.z()), true, Skills::food, 32, "Eten ophalen");
    }
    private long etenMee; private Skills.Task herstel; private long herstelT;
    /** Thuis voor een reis: minder dan 16 stuks eten bij me, dan eerst bijvullen (2-1: zonder eten in een grot, 6,9 levens). Hooguit eens per 10 minuten. */
    private Skills.Task foodAlong(Minecraft c) {
        if (Skills.count(c, Skills::food) >= 16 || System.currentTimeMillis() - etenMee < 600_000) return null;
        etenMee = System.currentTimeMillis(); return fetchFood(c, 300);
    }
    /** Net gevlucht en nog gewond: eerst herstellen, niet terug naar dezelfde mobs (2-1). */
    static boolean eerstHerstel(float hp, long sindsVlucht, boolean mobs) { return hp < 12 && sindsVlucht < 120_000 && !mobs; }
    /** Weinig levens: uit de nether, eten halen als ik niets heb, eten en bijkomen. Daarna gaat de opdracht gewoon verder. */
    private final class Herstel implements Skills.Task {
        private Skills.Task sub; private int t, foods, backs, rest;
        public String titel() { return "In veiligheid en eten" + (sub == null ? "" : " · " + sub.titel()); }
        public String doing() { return sub == null ? "bijkomen" : sub.doing(); }
        public void reset() { if (sub != null) sub.reset(); }
        @Override public boolean unstick(String why) { return sub != null && sub.unstick(why); }
        public Skills.Status tick(Minecraft c, Hands h) {
            var p = c.player;
            if (++t > 20 * 60 * 8) return Skills.Status.fail("Ik kreeg mijn levens niet terug.");
            if (sub != null) { var s = sub.tick(c, h); if (s.state() == Skills.State.BEZIG) return s; sub = null; Skills.Walk.stop(c, h); return Skills.Status.BUSY; }
            boolean food = Skills.count(c, Skills::food) > 0; int level = p.getFoodData().getFoodLevel();
            if (p.getHealth() >= 16) return Skills.Status.done("");
            if (food && level < 20) { sub = new Skills.Eat(); return Skills.Status.BUSY; }
            // Vol genoeg om vanzelf te genezen: stil blijven.
            if (level >= 18) { rest++; return Skills.Status.BUSY; }
            if (c.level.dimension().equals(net.minecraft.world.level.Level.NETHER)) {
                if (backs++ >= 3) return Skills.Status.fail("Ik kom niet terug uit de nether.");
                sub = Resources.Nether.back(c); return sub == null ? Skills.Status.fail("Ik ken geen portaal terug.") : Skills.Status.BUSY;
            }
            if (foods++ >= 4) return Skills.Status.fail("Ik kan geen eten vinden.");
            sub = fetchFood(c, 1500);
            return sub == null ? Skills.Status.fail("Ik ken geen kist met eten.") : Skills.Status.BUSY;
        }
    }
    private long wearT;
    private int falseFull; private long falseFullT;
    /** Wat er in de tas zit, voor de log: bij een volle tas was dat achteraf niet te zien (29-12). */
    private static String bag(Minecraft c) {
        var m = new java.util.TreeMap<String, Integer>();
        for (var s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty()) m.merge(itemId(s).replace("minecraft:", "") + (Skills.shulker(s) ? Gather.empty(s) ? " (leeg)" : " (gevuld)" : ""), s.getCount(), Integer::sum);
        return Skills.free(c) + " vrij, " + m;
    }
    /** Een stap zegt "vol" terwijl er plek genoeg is: dan zit die stap vast, niet de tas. */
    static boolean falseAlarm(int free) { return free >= 3; }
    private void storage(Minecraft c) {
        hands.releaseAll(c);
        // Eerst gewoon verder; blijft hij het zeggen, dan alleen deze stap opgeven en niet naar huis vliegen (29-12: 10 uur heen en weer).
        if (falseAlarm(Skills.free(c))) {
            long t = System.currentTimeMillis(); if (t - falseFullT > 60_000) falseFull = 0; falseFullT = t;
            if (++falseFull < 3) return;
            falseFull = 0; var run = !extra.isEmpty() ? extra.peek() : task;
            Log.d("OPSLAG", "vol gemeld met plek in de tas (" + bag(c) + "): deze stap opnieuw" + (run == null ? "" : ": " + run.titel()));
            if (run == null) return;
            if (!extra.isEmpty()) extra.pop(); else if (!run.unstick("vol gemeld met plek in de tas")) { task = null; partial = true; }
            return;
        }
        // Kort na elkaar weer vol en niets weg te leggen (gezien 25-12: "Geen kist met ruimte binnen 200 blokken" 10x per seconde,
        // 1016 regels): puin weggooien dat niet voor de opdracht is (netherrack, cobblestone, dirt, gravel...).
        long now = System.currentTimeMillis();
        storageRepeats = now - lastStorage < 15_000 ? storageRepeats + 1 : 0; lastStorage = now;
        if (storageRepeats == 0 && now - lastHomeTrip > 120_000) compactTries = 0;
        if (now - lastHomeTrip > 30 * 60_000) homeTrips = 0; // eerder alleen als thuis wegleggen lukte: anders vliegt hij vol heen en weer
        // Ver van huis: niet in vreemde kisten daar (27-12: 7 keer weggelegd in kisten tot 1500 blokken van huis, vlak bij een wither),
        // maar meteen naar huis (zie storeLabel).
        var hm0 = home(); boolean far = hm0 != null && c.player.blockPosition().distSqr(hm0) > 150 * 150 && homeTrips < 3;
        if (storageRepeats >= 2 || far) {
            java.util.function.Predicate<net.minecraft.world.item.ItemStack> junk = st -> {
                String id = itemId(st);
                if (Gather.listed(id)) return false;
                return Resources.Toss.rubble(st) || id.matches("minecraft:(cobblestone|cobbled_deepslate|dirt|gravel|netherrack|andesite|diorite|granite|tuff|stone|deepslate|calcite|smooth_basalt|dripstone_block|pointed_dripstone|rotten_flesh|spider_eye|poisonous_potato|cobblestone_slab|oak_fence|rail)");
            };
            // Hooguit 3 keer per 2 minuten (27-12: 5263 keer "geen ruimte om iets weg te gooien" in 9 minuten); daarna naar huis.
            if (now - tossT > 120_000) tossN = 0;
            if (Resources.Toss.stacks(c, junk) > 1 && storageRepeats >= 2 && tossN < 3) { tossN++; tossT = now; Log.d("OPSLAG", "geen plek en steeds vol: puin weggooien"); say.accept("Ik vind geen kist met plek. Ik gooi puin weg dat ik niet nodig heb."); extra.push(new Resources.Toss(6, junk)); return; }
            // Eerst compacter maken als de lijst dat wil (timon 26-12: "als hij de items alvast kan compacten dan moet hij dat doen"):
            // 9 stuks worden 1 blok, bv. ice → packed_ice → blue_ice. Alleen als het grotere blok zelf op de lijst staat.
            for (var pr : COMPACT) {
                int have = Skills.count(c, Skills.item(pr[0].replace("minecraft:", "")));
                if (have >= 18 && Gather.listed(pr[1]) && Resources.supply != null && compactTries++ < 6) {
                    int n = have / 9; Log.d("OPSLAG", "vol: " + have + "x " + pr[0] + " compact maken tot " + n + "x " + pr[1]);
                    say.accept("Mijn tas is vol. Ik maak eerst " + n + " " + pr[1].replace("minecraft:", "").replace('_', ' ') + " van mijn " + pr[0].replace("minecraft:", "").replace('_', ' ') + ".");
                    storageRepeats = 0; lastStorage = 0;
                    extra.push(new Skills.Optional(Resources.supply.apply(pr[1].replace("minecraft:", ""), n), "Compact maken")); return;
                }
            }
            // Lege shulkers bij me: hier vullen en doorwerken, in plaats van naar huis te vliegen.
            var veld = far && veldFails < 3 && !dim.equals("minecraft:the_nether") ? veldShulker(c) : null;
            if (veld != null) { storageRepeats = 0; lastStorage = 0; extra.push(veld); return; }
            // Ver van huis en hier nergens plek (26-12: ice hakken 3000 blokken van base1, lijst gestopt): naar huis, daar
            // wegleggen en terug naar het werk, in plaats van op te geven.
            var hm = home();
            if ((storageRepeats >= 3 || far) && hm != null && c.player.blockPosition().distSqr(hm) > 48 * 48 && homeTrips++ < 3) { lastHomeTrip = now;
                var work = c.player.blockPosition();
                Log.d("OPSLAG", "vol en ver van huis: naar huis om weg te leggen, dan terug naar " + work.toShortString());
                say.accept("Mijn tas is vol en hier is geen kist met plek. Ik vlieg naar huis om weg te leggen en kom terug.");
                storageRepeats = 0; lastStorage = 0;
                extra.push(Skills.travel(c, work, "terug naar het werk"));
                // Lege shulkers meenemen (timon 26-12: "neem shulker boxes mee"), dan vult hij die de volgende keer ter plekke.
                if (Resources.supply != null && Skills.count(c, Skills::shulker) < 2) extra.push(new Skills.Optional(new Skills.Later("lege shulkers meenemen", () -> emptyShulkers(Minecraft.getInstance(), 2)), "Lege shulkers meenemen"));
                // Thuis ook echt wegleggen (28-12: hij vloog naar huis, legde niets weg en ging vol weer terug).
                extra.push(new Skills.Optional(new Skills.Later("Thuis wegleggen", () -> new Skills.Seq(List.of(
                    // Nog niet thuis (30-12: geen vrije weg uit een grot, daarna "thuis wegleggen" op 1700 blokken van huis): eerst naar buiten en dan alsnog.
                    new Skills.Later("Naar huis", () -> { var mc = Minecraft.getInstance(); if (mc.player.blockPosition().distSqr(hm) <= 64 * 64) return new Skills.Wait(0);
                        Log.d("OPSLAG", "nog niet thuis: eerst naar buiten en dan opnieuw naar huis");
                        return new Skills.Seq(List.of(new Skills.Optional(DigOut.toSurface(), "Naar boven"), Skills.travel(mc, hm, "naar huis om weg te leggen"))); }),
                    new Skills.Later("Wegleggen", () -> emptyBag(Minecraft.getInstance(), true)), new Skills.Later("Verder", () -> { if (Skills.free(Minecraft.getInstance()) >= 3) homeTrips = 0; return new Skills.Wait(0); })))), "Thuis wegleggen"));
                if (DigOut.deep(c)) { extra.push(Skills.travel(c, hm, "naar huis om weg te leggen")); extra.push(new Skills.Optional(DigOut.toSurface(), "Naar boven")); }
                else extra.push(Skills.travel(c, hm, "naar huis om weg te leggen"));
                return;
            }
            if (storageRepeats >= 4) { fullBag(c, "ik vind geen kist met plek"); return; }
        }
        var back = c.player.blockPosition();
        // Kisten binnen 200 blokken: eerst waar het al in zit, dan lege of onbekende, dan met ruimte. Anders shulker of nieuwe kist.
        if (!sortAway(c, back, true)) { fullBag(c, "er is niets dat ik zomaar weg kan leggen"); return; }
        say.accept("Inventaris vol. Ik leg alles weg in kisten in de buurt (binnen 200 blokken) en kom terug.");
    }
    private int veldFails;
    /** De grondstoffen uit mijn tas in een shulker die ik bij me heb: neerzetten, vullen en weer oppakken. Null als dat niet kan. */
    private Skills.Task veldShulker(Minecraft c) {
        java.util.function.Predicate<net.minecraft.world.item.ItemStack> what = s -> goods(s) && Gather.bulk(itemId(s));
        int n = Resources.Toss.stacks(c, what); if (n < 6 || Skills.count(c, Gather::veldRuimte) == 0) return null;
        // Eerst vaste grond: in de lucht of in het water kan er niets neer.
        int[] vrij = { Skills.free(c) };
        Log.d("OPSLAG", "vol en ver van huis: " + n + " stapels in een shulker die ik bij me heb");
        return new Skills.OnFail(new Skills.Seq(List.of(new Skills.Later("Naar de kant", () -> {
            // Boven of in het water: eerst naar land.
            var mc = Minecraft.getInstance(); if (!mc.player.isInWater() && Skills.freeSpot(mc, Set.of(), 16) != null) return new Skills.Wait(0);
            var land = Skills.shore(mc, 40, true); return land.isEmpty() ? new Skills.Wait(0) : new Skills.Optional(Skills.travel(mc, land.getLast(), "de kant"), "Naar de kant");
        }), new Skills.Later("Shulker vullen", () -> {
            var mc = Minecraft.getInstance(); var spot = Skills.freeSpot(mc, Set.of(), 16);
            if (spot == null) return Skills.failing("Hier kan ik geen shulker neerzetten.");
            return new Skills.Seq(List.of(new Skills.PlaceAt(spot, Gather::veldRuimte, "shulker voor onderweg"), new Skills.Chest(spot, false, what, ALL, "In de shulker leggen"), Skills.pickUpShulker(spot, "Shulker weer oppakken")));
        }), new Skills.Later("Verder", () -> { var mc = Minecraft.getInstance(); if (Skills.free(mc) > vrij[0] + 3) veldFails = 0; else veldFails++;
            Log.d("OPSLAG", "verder met " + Skills.free(mc) + " vrije vakken; shulkers van onderweg bij me: " + Skills.count(mc, Gather::veld) + " van " + Skills.count(mc, Skills::shulker)); for (var st : mc.player.getInventory().getNonEquipmentItems()) if (Skills.shulker(st) && !Gather.veld(st)) Log.d("OPSLAG", "  niet van onderweg: leeg " + Gather.empty(st) + ", label '" + Skills.shulkerLabel(st, memory) + "', " + Skills.shulkerPrint(st)); return new Skills.Wait(0); }))),
            () -> { veldFails++; Log.d("OPSLAG", "shulker vullen onderweg lukte niet (" + veldFails + "x)"); return new Skills.Wait(0); });
    }
    /** Lege shulkers uit een kist die ik daarvoor mag gebruiken, elke kleur; pas als die er niet is zelf craften (29-12: "mis ik 2x chest"
     * terwijl er tientallen lege klaarlagen). */
    private Skills.Task emptyShulkers(Minecraft c, int n) {
        var g = Gather.current; var me = c.player.blockPosition(); BlockPos best = null; Memory.Chest from = null; double bd = 200 * 200;
        if (g != null && !g.isFinished()) for (var ch : memory.chests()) {
            if (!ch.dim().equals(dim) || ch.items().getOrDefault("shulker:leeg", 0) <= 0 || !g.emptySource(ch)) continue;
            var q = new BlockPos(ch.x(), ch.y(), ch.z()); double d = q.distSqr(me); if (d < bd) { bd = d; best = q; from = ch; }
        }
        final var src = from;
        return best != null ? new Skills.Chest(best, true, st -> Skills.shulker(st) && Gather.empty(st) && g.mayFill(src, st), n, "Lege shulkers pakken") : Resources.supply.apply("shulker_box", n);
    }
    private int fullFails; private long fullFailT;
    static boolean fullInfo(String s) { return s != null && s.toLowerCase(Locale.ROOT).matches("(?s).*((inventaris|inventory|tas) is (te )?vol|inventaris vol|te weinig plek in mijn inventaris).*"); }
    /** Een stap mislukte met een volle tas: de tas legen, hooguit 3 keer per 10 minuten. */
    private boolean fullFail(Minecraft c) {
        long now = System.currentTimeMillis();
        if (now - fullFailT > 600_000) fullFails = 0;
        if (fullFails++ >= 3) return false;
        fullFailT = now; Log.d("OPSLAG", "stap mislukt door een volle tas: eerst legen, dan opnieuw"); storage(c); return true;
    }
    private int fullWaits; private long fullT;
    /** Vol en nergens plek: nooit stil blijven staan tot iemand helpt (28-12: 6 uur gepauzeerd). Zelf een kist bijzetten, en lukt dat
     * niet, na een korte wachttijd (steeds langer, hooguit 5 minuten) alles opnieuw proberen. */
    private void fullBag(Minecraft c, String why) {
        long now = System.currentTimeMillis();
        if (now - fullT > 30 * 60_000) fullWaits = 0;
        fullT = now; storageRepeats = 0; lastStorage = 0; homeTrips = 0; tossN = 0; compactTries = 0;
        int sec = waitFull(fullWaits++);
        Log.d("OPSLAG", "vol, " + why + ": zelf een kist bijzetten, poging " + fullWaits + ", daarna " + sec + " s wachten; tas: " + bag(c));
        if (fullWaits == 1) say.accept("Mijn tas is vol en " + why + ". Ik zet zelf een kist bij.");
        if (fullWaits == 4) say.accept("Het lukt me nog niet om plek te maken. Ik blijf het proberen; een lege kist of een paar chests helpt.");
        var hm = home(); var work = c.player.blockPosition();
        boolean trip = hm != null && work.distSqr(hm) > 48 * 48;
        if (trip && !Quarry.active()) extra.push(Skills.travel(c, work, "terug naar het werk"));
        // Alleen wachten als het niet lukte; met plek in de tas meteen verder.
        extra.push(new Skills.Later("Verder", () -> { if (Skills.free(Minecraft.getInstance()) < 3) return new Skills.Wait(sec); fullWaits = 0; return new Skills.Wait(0); }));
        extra.push(new Skills.Optional(new Skills.Later("Zelf een kist bijzetten", () -> Skills.free(Minecraft.getInstance()) >= 3 ? new Skills.Wait(0) : emptyBag(Minecraft.getInstance(), false)), "Kist bijzetten"));
        // Eerst in de kisten die er al staan (29-12: 8 keer een kist willen craften zonder vrij vak, met honderden bekende kisten thuis).
        extra.push(new Skills.Optional(new Skills.Later("Wegleggen in een bestaande kist", () -> { var mc = Minecraft.getInstance(); return Skills.free(mc) >= 3 ? new Skills.Wait(0) : emptyBag(mc, true); }), "Wegleggen"));
        // Zonder leeg vak kan ik geen kist halen of craften: vanaf de tweede poging de kleinste stapel goedkoop spul weg.
        if (fullWaits >= 2) extra.push(new Skills.Optional(new Skills.Later("Eén vak vrijmaken", () -> dropCheap(Minecraft.getInstance())), "Eén vak vrijmaken"));
        if (trip) extra.push(new Skills.Optional(Skills.travel(c, hm, "naar huis om een kist bij te zetten"), "Naar huis"));
    }
    /** De tas legen op de plek waar ik nu ben: eerst bestaande kisten (als chests), anders een nieuwe kist. Zit hij alleen vol met
     * gereedschap, eten en lege shulkers, dan gaat daarvan weg wat dubbel is. */
    private Skills.Task emptyBag(Minecraft c, boolean chests) {
        java.util.function.Predicate<net.minecraft.world.item.ItemStack> goodsOnly = this::goods;
        int n = Resources.Toss.stacks(c, goodsOnly); boolean goods = n > 0;
        // Leveren de gewone spullen te weinig vakken op, dan ook wat dubbel is.
        var what = n >= 4 ? goodsOnly : goodsOnly.or(surplus(c));
        if (!goods && Resources.Toss.stacks(c, what) == 0) return Skills.failing("Alles in mijn tas is gereedschap, eten of een shulker die ik nodig heb.");
        if (!chests) { var t = stashTask(c, what, true); return t == null ? Skills.failing("Hier kan ik geen kist neerzetten.") : t; }
        var list = (java.util.function.Predicate<net.minecraft.world.item.ItemStack>) st -> !Gather.wanted(itemId(st));
        var first = goods && Resources.Toss.stacks(c, what.and(list)) > 0 ? what.and(list) : what;
        return new Skills.Seq(List.of(storeIn(c, first, () -> stashTask(Minecraft.getInstance(), first, true)), reserveChests()));
    }
    /** Alles naar de opslag wat voor het huidige item niet nodig is; levert dat te weinig op, dan ook wat dubbel is. */
    private Skills.Task forceRoom(Minecraft c, java.util.function.Predicate<String> keep) {
        java.util.function.Predicate<net.minecraft.world.item.ItemStack> some = st -> !st.isEmpty() && goods(st) && !keep.test(itemId(st));
        int n = Resources.Toss.stacks(c, some); var extraToo = surplus(c);
        var what = n >= 6 ? some : some.or(st -> !keep.test(itemId(st)) && extraToo.test(st));
        Log.d("OPSLAG", "ruimte maken: " + n + " stapels weg te leggen; tas: " + bag(c));
        return storeIn(c, what, () -> stashTask(Minecraft.getInstance(), what, true));
    }
    /** Spullen die in een opslagkist mogen: geen gereedschap, eten, shulkers of mijn reservekisten. */
    private boolean goods(net.minecraft.world.item.ItemStack s) {
        if (dim.equals("minecraft:the_nether") && itemId(s).matches("minecraft:(ancient_debris|netherite_.*)")) return false; // nooit achterlaten in de nether
        return !Skills.tool(s) && !Skills.food(s) && !Skills.shulker(s) && !reserve(itemId(s), s.getCount()) && !Gather.voorShulker(itemId(s));
    }
    /** Een paar chests blijven altijd bij me: daarmee kan ik overal een volle tas legen. */
    static boolean reserve(String id, int count) { return id.equals("minecraft:chest") && count <= 4; }
    /** Wat van gereedschap, eten en lege shulkers dubbel is: gewoon dubbel gereedschap, eten boven de twee grootste stapels, en (zonder lijst) lege
     * shulkers boven de twee. Op identiteit, dus steeds opnieuw bepaald. */
    private java.util.function.Predicate<net.minecraft.world.item.ItemStack> surplus(Minecraft c) {
        return st -> {
            if (st.isEmpty()) return false;
            var inv = Minecraft.getInstance().player.getInventory().getNonEquipmentItems();
            if (!st.isEnchanted() && Gather.spares(Minecraft.getInstance()).contains(st)) return true;
            // Oud armor dat minder is dan wat ik draag.
            int tier = Gear.armorTier(itemId(st));
            if (tier >= 0) { var on = Minecraft.getInstance().player.getItemBySlot(Minecraft.getInstance().player.getEquipmentSlotForItem(st)); return !on.isEmpty() && Gear.armorTier(itemId(on)) > tier; }
            if (Skills.food(st)) { int more = 0; boolean seen = false; for (var x : inv) { if (x == st) seen = true; else if (Skills.food(x) && (x.getCount() > st.getCount() || !seen && x.getCount() == st.getCount())) more++; } return more >= 2; }
            if (Gather.current == null && Skills.shulker(st) && Gather.empty(st)) { int before = 0; for (var x : inv) { if (x == st) break; if (Skills.shulker(x) && Gather.empty(x)) before++; } return before >= 2; }
            return false;
        };
    }
    /** Goedkoop spul dat overal te halen is; daarvan mag in uiterste nood één stapel weg. Nooit iets wat de lijst nodig heeft. */
    static boolean cheap(String id) {
        return id.matches("minecraft:(dirt|coarse_dirt|rooted_dirt|cobblestone|cobbled_deepslate|stone|deepslate|tuff|granite|diorite|andesite|calcite|gravel|sand|red_sand|netherrack|basalt|smooth_basalt|blackstone|soul_sand|soul_soil|flint|pointed_dripstone|dripstone_block|stick|kelp|seagrass|short_grass|fern|raw_copper|rotten_flesh|spider_eye|poisonous_potato|bone|string|feather|prismarine_shard|wheat_seeds|.*_sapling|.*_leaves)");
    }
    private Skills.Task dropCheap(Minecraft c) {
        if (Skills.free(c) > 0) return new Skills.Wait(0);
        net.minecraft.world.item.ItemStack small = null;
        for (var st : c.player.getInventory().getNonEquipmentItems()) if (!st.isEmpty() && cheap(itemId(st)) && !Gather.wanted(itemId(st)) && !Gather.listed(itemId(st)) && (small == null || st.getCount() < small.getCount())) small = st;
        if (small == null) return new Skills.Wait(0);
        String id = itemId(small); int n = small.getCount();
        Log.d("OPSLAG", "geen vak vrij voor een kist: " + n + "x " + id + " weggooien");
        var toss = new Resources.Toss(1, st -> itemId(st).equals(id) && st.getCount() == n); toss.keep = 0;
        return toss;
    }
    private long reserveT;
    /** Twee chests bij me houden, als ze voor het pakken liggen of ik het hout heb. Hooguit eens per 10 minuten. */
    private Skills.Task reserveChests() {
        return new Skills.Optional(new Skills.Later("Reservekisten", () -> {
            var mc = Minecraft.getInstance(); int n = 2 - Skills.count(mc, Skills.item("minecraft:chest"));
            if (n <= 0 || Skills.free(mc) < 4 || System.currentTimeMillis() - reserveT < 600_000) return new Skills.Wait(0);
            reserveT = System.currentTimeMillis();
            var get = fetchTask(mc, "minecraft:chest", n, 100);
            if (get != null) return get;
            // Niet voor een reservekist bomen gaan hakken.
            int planks = Skills.count(mc, st -> itemId(st).endsWith("_planks") && !Gather.wanted(itemId(st)));
            return planks >= 16 ? make(mc, new Plan.Maak("chest", n)) : new Skills.Wait(0);
        }), "Reservekisten");
    }
    static int waitFull(int n) { return Math.min(300, 10 << Math.min(n, 5)); }
    /** Eén vak vrijmaken om een kist te kunnen halen of craften: de kleinste stapel puin weg. Null als dat niet hoeft of niet kan. */
    private Skills.Task oneSlot(Minecraft c, int want) {
        if (Skills.free(c) >= want) return null;
        java.util.function.Predicate<net.minecraft.world.item.ItemStack> junk = st -> !Gather.listed(itemId(st)) && (Resources.Toss.rubble(st) || Resources.Dig.waste(st));
        return Resources.Toss.stacks(c, junk) == 0 ? null : new Skills.Optional(new Resources.Toss(want, junk), "Plek maken voor een kist");
    }
    /** Geen kist in de buurt: een shulker met ruimte neerzetten, vullen en weer oppakken, of een kist uit je inventaris
     * neerzetten en vullen (die onthoudt hij dan). */
    boolean stashHere(Minecraft c, boolean returnAfter) {
        var back = c.player.blockPosition();
        var t = stashTask(c);
        if (t == null) return false;
        if (returnAfter && !Quarry.active()) extra.push(Skills.travel(c, back, "terug naar het werk"));
        extra.push(t);
        return true;
    }
    /** De taken voor "shulker of nieuwe kist hier neerzetten en vullen", in volgorde, of null als het niet kan. */
    Skills.Task stashTask(Minecraft c) { return stashTask(c, this::goods, false); }
    /** Met build mag hij ook buiten je basis zelf kisten maken: beter een kist in het veld dan stilstaan. */
    private Skills.Task stashTask(Minecraft c, java.util.function.Predicate<net.minecraft.world.item.ItemStack> keep, boolean build) { return stashTask(c, keep, build, false); }
    /** Alles wat "keep" kiest, ook dubbel gereedschap en eten: met Integer.MAX_VALUE laat Skills.Chest die zitten, en dan bleef de nieuwe
     * chest leeg en de tas vol. */
    private static final int ALL = Integer.MAX_VALUE - 1; private long capT;
    private Skills.Task stashTask(Minecraft c, java.util.function.Predicate<net.minecraft.world.item.ItemStack> keep, boolean build, boolean fetched) {
        var p = c.player; var inv = p.getInventory();
        var spot = Skills.freeSpot(c, Set.of(), 16);
        if (spot == null) return null;
        boolean hasShulker = false, hasChest = false, packed = false;
        for (int i = 0; i < 36; i++) {
            var s = inv.getItem(i);
            if (s.isEmpty()) continue;
            if (Skills.shulker(s) && Skills.shulkerRoom(s) > 0) hasShulker = true;
            if (Skills.shulker(s) && keep.test(s)) packed = true;
            if (itemId(s).equals("minecraft:chest") || itemId(s).equals("minecraft:barrel")) hasChest = true;
        }
        if (packed) hasShulker = false; // een shulker past niet in een shulker
        // Eerst een chest die ik eerder bijzette, en nooit eindeloos nieuwe (29-12: 395 plekken in één nacht).
        if (!hasShulker && !fetched) {
            var old = OwnChests.withRoom(c, dim, q -> label(c, q).equals("opslag"));
            if (old != null) { Log.d("KIST", "geen nieuwe kist: ik gebruik die van mij op " + old.toShortString()); return new Skills.Chest(old, false, keep, ALL, "In mijn eerdere kist leggen"); }
            if (!OwnChests.mayAdd(1)) {
                Log.d("KIST", "geen nieuwe kist: ik zette er vandaag al " + OwnChests.DAG + " bij");
                if (System.currentTimeMillis() - capT > 3_600_000) { capT = System.currentTimeMillis(); say.accept("Mijn tas is vol, maar ik heb vandaag al genoeg chests bijgezet. Maak plek in een kist, dan ga ik verder."); }
                return null;
            }
        }
        // Bij je basis zonder ruimte (timon: dan mag hij extra dubbelkisten bijbouwen bij de base): een dubbelkist zetten,
        // en zelf de kisten maken als ik er geen twee heb.
        if (!hasShulker && (build || Resources.nearBases(p.blockPosition(), 64))) {
            var side = OwnChests.mayAdd(2) ? doubleSide(c, spot) : null;
            if (side != null && !(fetched && !hasChest) || !hasChest && !fetched) {
                int chests = 0;
                for (int i = 0; i < 36; i++) if (itemId(inv.getItem(i)).equals("minecraft:chest")) chests += inv.getItem(i).getCount();
                var tasks = new ArrayList<Skills.Task>();
                if (chests < 2 && !fetched) {
                    // Met een volle tas lukt halen of craften niet: eerst vakken vrij. Liggen er kisten klaar, dan die halen in plaats van hout zoeken.
                    var room = oneSlot(c, 3); if (room != null) tasks.add(room);
                    int miss = 2 - chests; var get = known("minecraft:chest") >= miss ? fetchTask(c, "minecraft:chest", miss, 200) : null;
                    if (get != null) tasks.add(new Skills.Later("Kisten halen", () -> Skills.free(Minecraft.getInstance()) == 0 ? new Skills.Wait(0) : new Skills.Optional(get, "Kisten halen")));
                    // Lukt het maken niet, dan toch verder met de ene kist die ik wel heb.
                    tasks.add(new Skills.Optional(new Skills.Later("Kisten maken", () -> { var mc = Minecraft.getInstance(); int n = 2 - Skills.count(mc, Skills.item("minecraft:chest")); return n <= 0 ? new Skills.Wait(0) : Skills.free(mc) == 0 ? Skills.failing("geen vak vrij om te craften") : make(mc, new Plan.Maak("chest", n)); }), "Kisten maken"));
                    // Het halen of maken bracht me ergens anders heen: de plek pas daarna kiezen (29-12: 134x "de plek voor de kist is te ver").
                    tasks.add(new Skills.Later("Kist neerzetten", () -> { var t = stashTask(Minecraft.getInstance(), keep, build, true); return t == null ? Skills.failing("Ik heb geen kist om neer te zetten.") : t; }));
                    return new Skills.Seq(tasks);
                }
                var isChest = (java.util.function.Predicate<net.minecraft.world.item.ItemStack>) st -> itemId(st).equals("minecraft:chest");
                tasks.add(new Skills.PlaceAt(spot, isChest, "kist"));
                if (side != null) tasks.add(new Skills.Optional(new Skills.PlaceAt(side, isChest, "tweede kist (dubbelkist)"), "Tweede kist"));
                tasks.add(new Skills.Chest(spot, false, keep, ALL, "In de nieuwe dubbelkist leggen"));
                say.accept("Geen kist met ruimte in de buurt: ik zet een " + (side == null ? "kist" : "dubbelkist") + " neer bij " + spot.toShortString() + ".");
                Log.d("KIST", "nieuwe kist: " + spot.toShortString() + (side == null ? "" : " + " + side.toShortString()));
                return new Skills.Seq(tasks);
            }
        }
        if (!hasShulker && !hasChest) return null;
        if (hasShulker) {
            say.accept("Geen kist met ruimte in de buurt: ik stop alles in een shulker en neem hem weer mee.");
            return new Skills.Seq(List.of(new Skills.PlaceAt(spot, s -> Skills.shulker(s) && Skills.shulkerRoom(s) > 0, "shulker"),
                new Skills.Chest(spot, false, keep, ALL, "In de shulker leggen"),
                // Weer oppakken: kapotmaken en het item oprapen.
                Skills.pickUpShulker(spot, "Shulker weer oppakken")));
        }
        say.accept("Geen kist met ruimte in de buurt: ik zet er een neer bij " + spot.toShortString() + " en leg alles erin.");
        return new Skills.Seq(List.of(new Skills.PlaceAt(spot, s -> itemId(s).equals("minecraft:chest") || itemId(s).equals("minecraft:barrel"), "kist"),
            new Skills.Chest(spot, false, keep, ALL, "In de nieuwe kist leggen")));
    }
    /** Een vrij buurvak voor de tweede helft van een dubbelkist (zelfde hoogte, vaste grond, geen andere kist ernaast). */
    private BlockPos doubleSide(Minecraft c, BlockPos spot) {
        var lvl = c.level;
        for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var q = spot.relative(d);
            if (!lvl.getBlockState(q).canBeReplaced() || !lvl.getBlockState(q).getFluidState().isEmpty() || !lvl.getBlockState(q.above()).isAir()) continue;
            if (lvl.getBlockState(q.below()).getCollisionShape(lvl, q.below()).isEmpty() || lvl.getBlockEntity(q.below()) != null) continue;
            boolean nextTo = false;
            for (var e : net.minecraft.core.Direction.Plane.HORIZONTAL) if (!q.relative(e).equals(spot)) nextTo |= lvl.getBlockEntity(q.relative(e)) != null;
            if (!nextTo && c.player.blockPosition() != null && !q.equals(c.player.blockPosition()) && !q.equals(c.player.blockPosition().above())) return q;
        }
        return null;
    }
    /** Een verzamelopdracht die bij een volle inventaris eerst kan wegleggen wat niet voor de opdracht is. */
    /** Bijna lege shulkers (hooguit maxStacks stapels) in kisten bij de base leegmaken: de inhoud naar de opslag, de lege shulker terug
     * in zijn kist, zodat een lijst hem kan vullen (timon 26-12: "gebruik oude shulkers die niet vol zitten en maak die leeg"). Nooit:
     * shulkers op niet aanraken, met wither roses, in een doelkist of verboden kist. Wat waar heen ging: log VERPLAATST en
     * aispeler/verplaatst.txt. Null als er geen is. */
    /** De inhoud van een shulkerafdruk, zonder de kleur ervoor ("gray_shulker_box|dispenser=1" → "dispenser=1"). */
    /** Mijn eigen testkisten (test..., t8, ai test): restjes van testlijsten; de bijna lege shulkers daarin mag ik leegmaken (26-12). */
    static boolean botTest(String label) { return label != null && label.strip().toLowerCase(Locale.ROOT).matches("test.*|t\\d+|ai test"); }
    static String inside(String print) { int i = print.indexOf('|'); return i < 0 ? print : print.substring(i + 1); }
    /** Kan deze shulker leeg: echte inhoud hoogstens maxStacks stacks, geen wither roses, iron blocks of shulkers erin. */
    static boolean smallShulker(net.minecraft.world.item.ItemStack st, int maxStacks) {
        if (!Skills.shulker(st) || Gather.empty(st)) return false;
        var cont = st.get(net.minecraft.core.component.DataComponents.CONTAINER); if (cont == null) return false;
        int[] stacks = {0}; boolean[] no = {false};
        cont.nonEmptyItemCopyStream().forEach(x -> { stacks[0]++; String id = itemId(x); if (id.contains("wither_rose") || id.contains("iron_block") || id.contains("shulker_box")) no[0] = true; });
        return !no[0] && stacks[0] <= maxStacks;
    }
    private final Set<BlockPos> deadChests = new HashSet<>();
    private Skills.Task emptyOne(BlockPos chest, int maxStacks, boolean ownTest) {
        String[] print = new String[1]; BlockPos[] spot = new BlockPos[1]; var got = new LinkedHashMap<String, Integer>();
        // Mislukt er iets nadat hij stond (26-12: inventaris vol, de shulker bleef op de grond staan): weer oppakken.
        java.util.function.Supplier<Skills.Task> tidy = () -> {
            var mc = Minecraft.getInstance();
            if (spot[0] != null && World.id(mc.level.getBlockState(spot[0])).endsWith("shulker_box")) return new Skills.Optional(Skills.pickUpShulker(spot[0], "Shulker weer oppakken"), "Shulker weer oppakken");
            return new Skills.Wait(0);
        };
        return new Skills.OnFail(new Skills.Seq(List.of(
            new Skills.Later("Eerst ruimte", () -> Skills.free(Minecraft.getInstance()) >= 4 ? new Skills.Wait(0) : java.util.Objects.requireNonNullElse(storeTask(Minecraft.getInstance(), st -> !Skills.tool(st) && !Skills.shulker(st) && !Skills.food(st) && !Quarry.KEEP.contains(itemId(st))), new Skills.Wait(0))),
            new Skills.Later("Shulker uit de kist pakken", () -> {
                print[0] = null;
                if (deadChests.contains(chest)) return new Skills.Fail("Kist " + chest.toShortString() + " had geen bijna lege shulker.");
                deadChests.add(chest); // weer weg zodra ik er een kreeg; anders de volgende keer meteen de volgende kist
                // Ook mijn eigen pakketten (restjes van testlijsten, 26-12: 186 en 257 werden daarom steeds overgeslagen); sets van
                // timon staan in kisten met een label en vallen al eerder af.
                return new Skills.Chest(chest, true, st -> smallShulker(st, maxStacks), 1, "Bijna lege shulker uit de kist pakken").strict();
            }),
            new Skills.Later("Shulker neerzetten", () -> {
                var mc = Minecraft.getInstance();
                for (var st : mc.player.getInventory().getNonEquipmentItems()) if (smallShulker(st, maxStacks)) { print[0] = Skills.shulkerPrint(st); break; }
                if (print[0] == null) return new Skills.Fail("Geen bijna lege shulker gekregen uit " + chest.toShortString() + ".");
                deadChests.remove(chest);
                spot[0] = Skills.freeSpot(mc); if (spot[0] == null) return new Skills.Fail("Geen plek om de shulker neer te zetten.");
                return new Skills.PlaceAt(spot[0], st -> Skills.shulker(st) && Skills.shulkerPrint(st).equals(print[0]), "shulker");
            }),
            new Skills.Later("Leeghalen", () -> {
                if (spot[0] != null && Skills.PlaceAt.MOVED.containsKey(spot[0])) spot[0] = Skills.PlaceAt.MOVED.remove(spot[0]);
                return new Skills.Chest(spot[0], true, st -> !st.isEmpty(), Integer.MAX_VALUE - 1, "Shulker leeghalen");
            }),
            new Skills.Later("Lege shulker oppakken", () -> {
                got.clear(); for (var part : inside(print[0]).split("\\|")) { int k = part.indexOf('='); if (k > 0) try { got.put("minecraft:" + part.substring(0, k), Integer.parseInt(part.substring(k + 1))); } catch (NumberFormatException ignored) {} }
                return Skills.pickUpShulker(spot[0], "Lege shulker oppakken");
            }),
            new Skills.Later("Inhoud naar de opslag", () -> {
                var t = storeTask(Minecraft.getInstance(), st -> got.containsKey(itemId(st)));
                return t == null ? new Skills.Wait(0) : t;
            }),
            new Skills.Later("Opschrijven", () -> {
                var mc = Minecraft.getInstance(); var left = new ArrayList<String>();
                for (var id : got.keySet()) { int k = Skills.count(mc, st -> itemId(st).equals(id)); if (k > 0) left.add(id.replace("minecraft:", "") + "=" + k + " nog bij mij"); }
                String to = Skills.Chest.lastPut == null ? "de opslag" : "kist " + Skills.Chest.lastPut.getX() + " " + Skills.Chest.lastPut.getY() + " " + Skills.Chest.lastPut.getZ();
                String line = java.time.LocalDateTime.now().withNano(0) + " shulker uit kist " + chest.getX() + " " + chest.getY() + " " + chest.getZ() + " leeggemaakt (" + print[0] + "); inhoud naar " + to + (left.isEmpty() ? "" : " (" + String.join(", ", left) + ")");
                Log.d("VERPLAATST", line);
                try { var f = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("aispeler").resolve("verplaatst.txt"); java.nio.file.Files.createDirectories(f.getParent());
                    java.nio.file.Files.writeString(f, line + "\n", java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND); } catch (Exception ignored) {}
                return new Skills.Wait(0);
            }))), tidy);
    }
    Skills.Task emptyShulkers(Minecraft c, int want, int maxStacks) {
        var base = home(); if (base == null || memory == null) { Log.d("LEEGMAKEN", "geen base bekend"); return null; }
        var picks = new ArrayList<Shulkers.Rec>(); var why = new TreeMap<String, Integer>();
        for (var r : memory.shulkers().values()) {
            String no = null;
            var pos = new BlockPos(r.x(), r.y(), r.z());
            var ch = memory.chestAt(r.dim(), r.x(), r.y(), r.z());
            String lb = memory.label(r.dim(), r.x(), r.y(), r.z());
            int stacks = 0; for (var part : r.print().split("\\|")) { int i = part.indexOf('='); if (i > 0) try { stacks += (Integer.parseInt(part.substring(i + 1)) + 63) / 64; } catch (NumberFormatException e0) {} }
            if (!r.plek().equals("kist")) no = "plek " + r.plek();
            else if (!r.dim().equals(homeDim(c))) no = "andere dimensie";
            else if (Shulkers.empty(r.print())) no = "al leeg";
            else if (memory.shulkerOff(r.id())) no = "niet aanraken (shulker)";
            else if (inside(r.print()).contains("wither_rose") || inside(r.print()).contains("shulker_box")) no = "wither rose/shulker erin";
            else if (inside(r.print()).contains("iron_block")) no = "iron blocks (blijft)";
            else if (lb != null && !lb.isBlank() && !lb.equalsIgnoreCase("opslag") && !botTest(lb)) no = "kist met label (" + lb + ")"; // alleen oude shulkers in gewone kisten en mijn eigen testkisten, nooit in sets als "slime farm" of "materials"
            else if (pos.distSqr(base) > 64 * 64) no = "verder dan 64 van de base";
            else if (ch == null) no = "kist onbekend";
            else if (botTest(lb) ? lb.strip().equalsIgnoreCase(activeTarget) : !memory.mayTake(ch)) no = "kist mag niet (label " + lb + ")";
            else if (memory.forbidden(r.dim(), r.x(), r.y(), r.z()) || storeLabel(c, pos).equals("niet aanraken")) no = "niet-aanraken-plek";
            else if (lb != null && !lb.isBlank() && !botTest(lb) && memory.targets().contains(lb.strip().toLowerCase(Locale.ROOT))) no = "doelkist";
            else if (stacks > maxStacks) no = "meer dan " + maxStacks + " stacks";
            if (no != null) { why.merge(no, 1, Integer::sum); if (stacks <= maxStacks && !no.equals("al leeg")) Log.d("LEEGMAKEN", "shulker " + r.id() + " (" + r.print() + ") niet: " + no); continue; }
            picks.add(r);
        }
        Log.d("LEEGMAKEN", picks.size() + " kandidaten van " + memory.shulkers().size() + " shulkers; afgewezen: " + why);
        picks.sort(Comparator.comparingDouble(r -> base.distSqr(new BlockPos(r.x(), r.y(), r.z()))));
        if (picks.isEmpty()) return null;
        // Per kist (niet per item uit het geheugen, dat kan oud zijn: 26-12 "Er lag niets om te pakken", 0 klikken): de kist openen,
        // een shulker pakken waarvan de ECHTE inhoud klein is, neerzetten, leeghalen, de lege shulker houden, de inhoud wegleggen,
        // en pas daarna in verplaatst.txt schrijven wat waarheen ging.
        var tasks = new ArrayList<Skills.Task>(); var chests = new LinkedHashMap<BlockPos, Boolean>();
        for (var r : picks) { var cp = new BlockPos(r.x(), r.y(), r.z()); chests.putIfAbsent(cp, botTest(memory.label(r.dim(), r.x(), r.y(), r.z()))); }
        int n = 0;
        for (var e : chests.entrySet()) { if (n >= want) break; for (int k = 0; k < want - n; k++) tasks.add(new Skills.Optional(emptyOne(e.getKey(), maxStacks, e.getValue()), "Shulker leegmaken")); n += Math.min(want - n, (int) picks.stream().filter(r -> new BlockPos(r.x(), r.y(), r.z()).equals(e.getKey())).count()); }
        say.accept("Ik maak bijna lege shulkers leeg (tot " + want + "); de inhoud gaat naar de opslag (lijst in aispeler/verplaatst.txt).");
        return new Skills.Seq(tasks);
    }
    /** Rondes van 1728 (een halve dubbele kist) tot het totaal er is; drie mislukte rondes op rij: stoppen. */
    final class FarmLoop implements Skills.Task {
        final Plan.Farm f; int done, fails, round; Gather cur; Skills.Task prep; boolean emptied; final long start = System.currentTimeMillis();
        FarmLoop(Minecraft c, Plan.Farm f) { this.f = f; }
        public String titel() { return "Farm " + f.item().replace('_', ' ') + " (" + done + "/" + f.total() + ")"; }
        public String doing() { return cur != null ? cur.doing() : ""; }
        public void reset() { if (cur != null) cur.reset(); }
        @Override public boolean unstick(String why) { return cur != null && cur.unstick(why); }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (done >= f.total()) return Skills.Status.done("Klaar: " + done + " " + f.item() + " gefarmd.");
            if (cur == null) {
                int n = Math.min(1728, f.total() - done); if (prep == null && !emptied) round++;
                var want = new LinkedHashMap<String, Integer>(); want.put("minecraft:" + f.item(), n);
                // In shulkers (timon 26-12), die in dubbele kisten met het label. Geen lege shulker bekend: eerst een bijna lege leegmaken.
                if (!emptied && !hasEmptyShulker(c)) { emptied = true; var e = emptyShulkers(c, 2, 3); if (e != null) { prep = e; } }
                if (prep != null) { var ps = prep.tick(c, h); if (ps.state() == Skills.State.BEZIG || ps.state() == Skills.State.OPSLAG_NODIG) return ps; prep = null; }
                emptied = false;
                cur = withStore(c, new Gather("farm " + f.kist(), want, memory, homeDim(c), say, true, "", f.kist()));
                cur.fresh = true;
                Log.d("FARM", "ronde " + round + ": " + n + "x " + f.item() + " (al " + done + ")");
            }
            var s = cur.tick(c, h);
            if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
            int got = cur.total(); cur = null; done += got;
            double hours = Math.max(1e-3, (System.currentTimeMillis() - start) / 3_600_000.0);
            Log.d("FARM", "ronde " + round + " klaar: " + got + " erbij, totaal " + done + ", " + (int) (done / hours) + " per uur");
            say.accept("Farm: " + done + " van " + f.total() + " " + f.item().replace('_', ' ') + " (" + (int) (done / hours) + " per uur).");
            if (got <= 0) { if (++fails >= 3) return Skills.Status.fail("Ik stop met farmen: drie rondes op rij niets erbij (" + s.info() + ")."); } else fails = 0;
            return Skills.Status.BUSY;
        }
    }
    /** Een lege shulker bij me of in een kist die ik ken (bij de base). */
    boolean hasEmptyShulker(Minecraft c) {
        for (var st : c.player.getInventory().getNonEquipmentItems()) if (Skills.shulker(st) && Skills.shulkerRoom(st) >= 27) return true;
        var base = home();
        if (memory != null && base != null) for (var ch : memory.chests()) if (ch.items().getOrDefault("shulker:leeg", 0) > 0 && new BlockPos(ch.x(), ch.y(), ch.z()).distSqr(base) < 64 * 64 && memory.mayTake(ch)) return true;
        return false;
    }
    Gather withStore(Minecraft c, Gather g) {
        Resources.buckets = n -> { var t = fetchTask(c, "minecraft:bucket", n); return t != null ? t : make(c, new Plan.Maak("bucket", n)); };
        Wide.shears = () -> { boolean worn = Skills.count(c, Skills.item("minecraft:shears")) > 0; var t = worn ? null : fetchTask(c, "minecraft:shears", 1); return t != null ? t : make(c, new Plan.Maak("shears", 1)); };
        Wide.waterBucket = () -> fetchTask(c, "minecraft:water_bucket", 1);
        // Geen pickaxe die ik mag gebruiken: zelf een iron pickaxe maken (niet uit zijn kisten lenen).
        Resources.pickaxe = () -> make(c, new Plan.Maak("iron_pickaxe", 1));
        g.stashTools = () -> Gather.spares(c).isEmpty() ? null : toolStore(c);
        g.foodAlong = () -> foodAlong(Minecraft.getInstance());
        g.clearMore = keep -> forceRoom(Minecraft.getInstance(), keep);
        g.legeShulkers = n -> memory.chests().stream().anyMatch(ch -> ch.dim().equals(dim) && ch.items().getOrDefault("shulker:leeg", 0) > 0 && g.emptySource(ch)) ? emptyShulkers(Minecraft.getInstance(), n) : null;
        g.kanWeg = () -> { var mc = Minecraft.getInstance(); var sp = Gather.spares(mc); return Resources.Toss.stacks(mc, s -> goods(s) && (!g.wants(itemId(s)) || g.doneItem(itemId(s)) || g.skipped(itemId(s))) && !g.ingredient(itemId(s)) || sp.contains(s) && !itemId(s).contains("netherite")); };
        g.veldWeg = () -> { var st = new Skills.Store(Gather::veld, 200, pos -> { var ch = memory.chestAt(dim, pos.getX(), pos.getY(), pos.getZ()); return ch == null ? null : ch.items(); }, () -> Skills.failing("Geen kist met plek voor de shulkers van onderweg.")); st.labelOf = pos -> storeLabel(Minecraft.getInstance(), pos); return st; };
        g.clearInv = () -> new Skills.Seq(List.of(new Skills.Later("dubbel gereedschap", () -> Gather.spares(Minecraft.getInstance()).isEmpty() ? null : new Skills.Optional(toolStore(Minecraft.getInstance()), "Dubbel gereedschap wegleggen")), storeTask(c, s -> (!g.wants(itemId(s)) || g.doneItem(itemId(s)) || g.skipped(itemId(s))) && !g.ingredient(itemId(s)) && !itemId(s).matches("minecraft:(wheat_seeds|bone_meal|.*_hoe)")), reserveChests()));
        return g;
    }
    /** Wegleggen in kisten binnen 200 blokken (zie Skills.Store), met de shulker of een nieuwe kist als reserve. */
    Skills.Task storeTask(Minecraft c) { return storeTask(c, s -> true); }
    Skills.Task storeTask(Minecraft c, java.util.function.Predicate<net.minecraft.world.item.ItemStack> also) {
        return storeIn(c, s -> goods(s) && !(OwnStore.book(s) && Owned.made(Owned.sig(s)) > 0) && also.test(s), () -> stashTask(c));
    }
    private Skills.Store storeIn(Minecraft c, java.util.function.Predicate<net.minecraft.world.item.ItemStack> what, java.util.function.Supplier<Skills.Task> fallback) {
        var st = new Skills.Store(what, 200, pos -> {
            if (memory == null) return null;
            for (var ch : memory.chests()) if (ch.dim().equals(dim) && ch.x() == pos.getX() && ch.y() == pos.getY() && ch.z() == pos.getZ()) return ch.items();
            return null;
        }, fallback);
        // Alleen in kisten met het label "opslag" (de standaard); bij een dubbele kist telt het label van beide helften.
        st.labelOf = pos -> memory == null ? "opslag" : storeLabel(c, pos);
        return st;
    }
    String label(Minecraft c, BlockPos pos) {
        String l = memory.label(dim, pos.getX(), pos.getY(), pos.getZ());
        if (!l.equals("opslag")) return l;
        BlockPos o = null;
        var bs = c.level.getBlockState(pos);
        if (bs.getBlock() instanceof net.minecraft.world.level.block.ChestBlock && bs.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE) {
            o = net.minecraft.world.level.block.ChestBlock.getConnectedBlockPos(pos, bs);
            l = memory.label(dim, o.getX(), o.getY(), o.getZ());
            if (!l.equals("opslag")) return l;
        }
        // Kisten van een (afgeleide) machine zijn nooit gewone opslag: daar leg ik niets zomaar in.
        String m = machineRole(pos); if (m == null && o != null) m = machineRole(o);
        return m != null ? m : l;
    }

    /** "invoer"/"uitvoer" als dit een kist van een bekende machine is, anders null. */
    String machineRole(BlockPos p) {
        for (var k : memory.machines()) {
            if (!k.dim().equals(dim)) continue;
            if (k.ix() == p.getX() && k.iy() == p.getY() && k.iz() == p.getZ()) return "invoer";
            if (k.ox() == p.getX() && k.oy() == p.getY() && k.oz() == p.getZ()) return "uitvoer";
        }
        return null;
    }
    /** Zet taken klaar om de inventaris gesorteerd in kisten te leggen. Gereedschap en eten blijven bij je. */
    /** Een lijst hoort thuis in de overworld: begint hij in de nether, dan eerst door het portaal terug (gezien 25-12: na een mislukte
     * quartz-stap begon de hele lijst opnieuw IN de nether, met een nieuwe kist daar en hout hakken). */
    private String homeDim(Minecraft c) {
        if (dim.equals("minecraft:the_nether") && Resources.Nether.back(c) != null) { Log.d("GATHER", "lijst begint in de nether: eerst terug naar de overworld"); return "minecraft:overworld"; }
        return dim;
    }
    /** De soort die de meeste vakken vult (minstens 4), of null. Volle buckets niet: die brengt de lijst zelf weg. */
    static String bulk(Minecraft c) {
        var slots = new HashMap<String, Integer>();
        for (var st : c.player.getInventory().getNonEquipmentItems()) if (!st.isEmpty() && !Skills.tool(st) && !Skills.food(st) && !Skills.shulker(st)) slots.merge(itemId(st), 1, Integer::sum);
        return slots.entrySet().stream().filter(e -> e.getValue() >= 4 && !e.getKey().endsWith("_bucket")).max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }
    boolean sortAway(Minecraft c, BlockPos back, boolean returnAfter) {
        // Wat de lopende lijst nodig heeft blijft bij mij (gezien 25-12: volle water buckets weggelegd, de teller sprong terug naar
        // "nog 85", eindeloos).
        java.util.function.Predicate<net.minecraft.world.item.ItemStack> notList = st -> !Gather.wanted(itemId(st)) && !itemId(st).equals("minecraft:bucket"); // lege buckets had hij net gepakt om te scheppen (29-12: weggelegd en meteen weer gehaald, eindeloos)
        boolean any = false;
        for (var st : c.player.getInventory().getNonEquipmentItems()) if (!st.isEmpty() && goods(st) && notList.test(st)) { any = true; break; }
        if (!any) {
            // Alleen lijstspullen: dan de grootste bulk terug (26-12: 832 oak logs in één keer, tas vol, lijst stil). Gather haalt
            // daarna opnieuw wat nu echt nodig is.
            var big = bulk(c);
            if (big == null) return false;
            Log.d("OPSLAG", "tas vol met lijstspullen: alle vakken " + big + " terug in een kist");
            if (returnAfter && !Quarry.active()) extra.push(Skills.travel(c, back, "terug naar het werk"));
            extra.push(storeTask(c, st -> itemId(st).equals(big)));
            return true;
        }
        if (returnAfter && !Quarry.active()) extra.push(Skills.travel(c, back, "terug naar het werk"));
        extra.push(reserveChests());
        extra.push(storeTask(c, notList));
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
        if (placeName != null && !placeName.equals("opslag")) {
            var lab = memory.labelled(dim, placeName).stream().min(Comparator.comparingDouble(ch -> c.player.blockPosition().distSqr(new BlockPos(ch.x(), ch.y(), ch.z())))).orElse(null);
            if (lab != null) return new BlockPos(lab.x(), lab.y(), lab.z());
        }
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
    // ------------------------------------------------------------------ hulp voor Gear (timon 23-12: nieuwe gear)
    void sayGear(String m) { say.accept(m); }
    /** Zorgt dat ik n emeralds bij me heb: eerst uit kisten, en wat er dan nog mist door iron te verkopen aan de villagers.
     * Null als dat niet kan. */
    Skills.Task emeraldsTask(Minecraft c, int n) {
        String em = "minecraft:emerald", iron = "minecraft:iron_ingot";
        int have = Skills.count(c, Skills.item(em)), stock = known(em);
        if (have >= n) return null;
        var tasks = new ArrayList<Skills.Task>();
        var get = fetchTask(c, em, n - have);
        if (get != null) tasks.add(new Skills.Optional(get, "Emeralds halen"));
        int miss = n - have - stock;
        var hall = placeLike("villager", "librarian", "trading", "handel");
        if (miss > 0 && hall != null) {
            // Een armorer, toolsmith of weaponsmith geeft 1 emerald voor ongeveer 4 iron ingots. Eerst verkopen wat ik al bij me heb: met een tas vol
            // iron lukt halen niet, en dan werd er nooit meer verkocht (28-12: 1024 iron bij me, een uur lang 0 emeralds).
            if (Skills.count(c, Skills.item(iron)) >= 64) tasks.add(new Skills.Later("Iron verkopen dat ik bij me heb", () -> {
                var mc = Minecraft.getInstance(); int now = Skills.count(mc, Skills.item(em));
                return now >= n ? new Skills.Wait(0) : new Skills.Optional(new Stations.Sell(iron, n - now, hall), "Iron verkopen dat ik bij me heb");
            }));
            var fe = fetchFrom(ironSources(c, iron), iron, Math.min(64 * Math.max(0, Math.min(9, Skills.free(c) - 2)), miss * 4 + 16) - Math.min(miss * 4, Skills.count(c, Skills.item(iron))));
            if (fe != null) tasks.add(new Skills.Optional(fe, "Iron halen om te verkopen"));
            // Te weinig ingots, wel iron blocks: die uit elkaar halen. Pas tellen na het halen: een kist kan intussen leeg zijn
            // (24-12: hij ging met te weinig iron naar de villager en moest daarna nog blocks halen).
            boolean blocks = Skills.count(c, Skills.item("minecraft:iron_block")) + knownIron(c, "minecraft:iron_block") > 0;
            Log.d("EMERALDS", "nog " + miss + " emeralds te verdienen; ik ken " + knownIron(c, iron) + " iron_ingot en " + knownIron(c, "minecraft:iron_block") + " iron_block");
            if (blocks) tasks.add(new Skills.Later("Iron blocks", () -> {
                var mc = Minecraft.getInstance(); int short9 = ((n - Skills.count(mc, Skills.item(em))) * 4 - Skills.count(mc, Skills.item(iron)) + 8) / 9;
                var fb = short9 > 0 ? fetchFrom(ironSources(mc, "minecraft:iron_block"), "minecraft:iron_block", Math.min(short9, blocksFit(Skills.free(mc)))) : null;
                if (fb == null) { if (short9 <= 0 || Skills.count(mc, Skills.item("minecraft:iron_block")) == 0) return new Skills.Wait(0); fb = new Skills.Wait(0); }
                return new Skills.Optional(new Skills.Seq(List.of(fb, new Skills.Later("Iron blocks uit elkaar", () -> {
                    int nb = Skills.count(Minecraft.getInstance(), Skills.item("minecraft:iron_block"));
                    return nb == 0 ? new Skills.Wait(0) : Skills.craft(Minecraft.getInstance(), iron, nb * 9);
                }))), "Iron blocks");
            }));
            if (blocks || fe != null || Skills.count(c, Skills.item(iron)) > 0)
                tasks.add(new Skills.Later("Iron verkopen", () -> {
                    int now = Skills.count(Minecraft.getInstance(), Skills.item(em));
                    int fer = Skills.count(Minecraft.getInstance(), Skills.item(iron)); Log.d("EMERALDS", "nog " + (n - now) + " emeralds nodig, " + fer + " iron_ingot bij me");
                    return now >= n || fer < 4 ? new Skills.Wait(0) : new Skills.Optional(new Stations.Sell(iron, n - now, hall), "Iron verkopen");
                }));
        }
        return tasks.isEmpty() ? null : new Skills.Seq(tasks);
    }
    /** Gear wegleggen in kisten met het label opslag (of "armor sets" als er zo een is); die sla ik bij gewoon opruimen over. */
    Skills.Task gearStore(Minecraft c, java.util.function.Predicate<net.minecraft.world.item.ItemStack> what) {
        var st = new Skills.Store(what, 200, pos -> {
            if (memory == null) return null;
            for (var ch : memory.chests()) if (ch.dim().equals(dim) && ch.x() == pos.getX() && ch.y() == pos.getY() && ch.z() == pos.getZ()) return ch.items();
            return null;
        }, () -> stashTask(c));
        boolean own = memory != null && !memory.labelled(dim, "armor sets").isEmpty();
        st.labelOf = pos -> { String l = memory == null ? "opslag" : label(c, pos); return own ? l.equalsIgnoreCase("armor sets") ? "opslag" : "niet aanraken" : l; };
        return st;
    }
    /** Mijn eigen neergezette shulkers bij base1 (pakketten die ik vulde) oppakken en in een kist leggen, en daarna de lege die ik
     * bij me heb. Shulkers van jou (geen pakket van mij) laat ik staan en noem ik. Kisten verplaats ik niet. */
    /** Testkisten opruimen (timon 26-12: "laat hem eerst de test spullen opruimen"): de losse spullen uit mijn testkisten (test..., t<n>,
     * ai test; niet test9 met timons iron shulker en niet "test spullen" zelf) in shulkers in kist "test spullen". Daarna elke testkist
     * nog eens openen en leeghalen; alleen als hij dan echt leeg is breek ik hem en vergeet ik hem. */
    private Skills.Task tidyTests(Minecraft c) {
        if (memory == null) return Skills.failing("Ik ken deze wereld nog niet.");
        final String TARGET = "test spullen";
        if (memory.labelled(dim, TARGET).isEmpty()) return Skills.failing("Ik ken geen kist \"" + TARGET + "\". Open hem een keer.");
        var center = home() != null ? home() : c.player.blockPosition();
        var from = new LinkedHashSet<BlockPos>(); var want = new LinkedHashMap<String, Integer>();
        for (var ch : memory.chests()) {
            if (!ch.dim().equals(dim) || ch.type().endsWith("shulker_box")) continue;
            var at = new BlockPos(ch.x(), ch.y(), ch.z());
            if (at.distSqr(center) > 128 * 128) continue;
            String lb = memory.label(dim, ch.x(), ch.y(), ch.z()); String ll = lb == null ? "" : lb.strip().toLowerCase(Locale.ROOT);
            if (!botTest(ll) || ll.equals("test9") || ll.startsWith(TARGET)) continue; // ook "test spullen 2"
            from.add(at);
            ch.items().forEach((k, n) -> { if (k.startsWith("minecraft:") && !k.contains("@") && !k.contains("#") && n > 0) want.merge(k, n, Integer::sum); });
        }
        if (from.isEmpty()) return Skills.failing("Ik ken geen testkisten om op te ruimen.");
        Log.d("OPRUIMEN", from.size() + " testkisten, " + want.size() + " soorten los: " + from);
        say.accept("Ik ruim " + from.size() + " testkisten op: " + want.size() + " soorten losse spullen gaan in shulkers in kist \"" + TARGET + "\". Lege testkisten breek ik af.");
        activeTarget = TARGET;
        var tasks = new ArrayList<Skills.Task>();
        if (!want.isEmpty()) {
            var g = withStore(c, new Gather("test opruimen", want, memory, dim, say, true, "", TARGET));
            g.onlyFrom = from; g.stockOnly = true; g.noRecount = true;
            tasks.add(new Skills.Optional(g, "Losse spullen in shulkers"));
        }
        for (var at : from) {
            tasks.add(new Skills.Optional(new Skills.Seq(List.of(
                new Skills.Later("Testkist " + at.toShortString() + " nakijken", () -> {
                    var mc = Minecraft.getInstance();
                    if (Skills.free(mc) < 8) return new Skills.Fail("Te weinig plek in mijn tas om kist " + at.toShortString() + " na te kijken.");
                    return new Skills.Optional(new Skills.Chest(at, true, st -> !st.isEmpty() && !Skills.shulker(st) || Skills.shulker(st) && Gather.empty(st), Integer.MAX_VALUE - 1, "Restjes uit testkist " + at.toShortString()), "Restjes pakken");
                }),
                new Skills.Later("Lege testkist afbreken", () -> {
                    var ch = memory.chestAt(dim, at.getX(), at.getY(), at.getZ());
                    if (ch == null || !ch.items().isEmpty()) { Log.d("OPRUIMEN", "kist " + at.toShortString() + " niet leeg: " + (ch == null ? "onbekend" : ch.items().keySet())); return new Skills.Fail("Kist " + at.toShortString() + " is niet leeg, die laat ik staan."); }
                    Log.d("OPRUIMEN", "lege testkist " + at.toShortString() + " afbreken");
                    return new Skills.Seq(List.of(Skills.area(at, at, bs -> World.id(bs).endsWith("chest") || World.id(bs).equals("minecraft:barrel"), "Testkist afbreken"),
                        new Skills.Optional(new Skills.PickUp(at), "Oprapen"),
                        new Skills.Later("Vergeten", () -> { memory.forgetAt(dim, at.getX(), at.getY(), at.getZ()); return new Skills.Wait(0); })));
                }))), "Testkist " + at.toShortString()));
        }
        // Restjes die ik net uit de kisten haalde ook in shulkers in "test spullen".
        tasks.add(new Skills.Later("Restjes inpakken", () -> {
            var mc = Minecraft.getInstance(); var rest = new LinkedHashMap<String, Integer>();
            for (var st : mc.player.getInventory().getNonEquipmentItems()) if (!st.isEmpty() && !Skills.tool(st) && !Skills.food(st) && !Skills.shulker(st)) rest.merge(itemId(st), st.getCount(), Integer::sum);
            if (rest.isEmpty()) return new Skills.Wait(0);
            var g = withStore(mc, new Gather("test restjes", rest, memory, dim, say, true, "", TARGET));
            g.onlyFrom = Set.of(); g.stockOnly = true; g.noRecount = true;
            return new Skills.Optional(g, "Restjes in shulkers");
        }));
        return new Skills.Seq(tasks);
    }
    private Skills.Task tidyBase(Minecraft c, List<String> only) {
        if (memory == null) return Skills.failing("Ik ken deze wereld nog niet.");
        var home = home(); var me = c.player.blockPosition(); var center = home != null ? home : me;
        var tasks = new ArrayList<Skills.Task>(); var ids = new ArrayList<String>();
        for (var r : memory.placedPackets(dim)) {
            var at = new BlockPos(r.x(), r.y(), r.z());
            if (at.distSqr(center) > 64 * 64) continue;
            if (!World.id(c.level.getBlockState(at)).endsWith("shulker_box")) continue;
            // Wither roses (timons, voor zijn schematic) en "niet aanraken"-shulkers blijven staan (gezien 25-12: 194 en 195).
            var inside = Memory.contents(r.print());
            if (memory.shulkerOff(r.id()) || Gather.GUARDED.stream().anyMatch(inside::containsKey)) continue;
            if (!only.isEmpty() && !only.contains(r.id())) continue; // alleen de shulkers die je noemde
            ids.add(r.id());
            final String pr = r.print();
            tasks.add(Skills.pickUpShulker(at, "Shulker " + r.id() + " oppakken"));
            var st = new Skills.Store(s -> Skills.shulker(s) && Skills.shulkerPrint(s).equals(pr), 200, pos -> { var ch = memory.chestAt(dim, pos.getX(), pos.getY(), pos.getZ()); return ch == null ? null : ch.items(); },
                () -> Skills.failing("Geen kist met plek voor shulker " + r.id() + "."));
            st.labelOf = pos -> tidyLabel(c, pos, center);
            tasks.add(new Skills.Optional(st, "Shulker " + r.id() + " in een kist"));
        }
        // Mijn eigen losse testkisten (test3, t12 ...) naar de kistenrij. Kisten van timon
        // (slime farm, pumpkin, materials en alles zonder testlabel) blijven staan.
        if (home != null) {
            var origin = Tidy.origin(memory, dim, home); var taken = new HashSet<BlockPos>();
            for (var ch : memory.chests()) {
                if (!ch.dim().equals(dim) || ch.type().endsWith("shulker_box")) continue;
                String l = memory.label(dim, ch.x(), ch.y(), ch.z());
                if (l == null || !l.strip().toLowerCase(java.util.Locale.ROOT).matches("test ?\\d+|t\\d+|ai test")) continue;
                var from = new BlockPos(ch.x(), ch.y(), ch.z());
                if (from.distSqr(home) > 64 * 64 || origin != null && from.getZ() >= origin.getZ() && from.getZ() <= origin.getZ() + 24 && from.getX() >= origin.getX() && from.getX() <= origin.getX() + 32) continue; // al in de rij
                var bs = c.level.getBlockState(from);
                if (!(bs.getBlock() instanceof net.minecraft.world.level.block.ChestBlock) || bs.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE) continue; // dubbele kist laat ik staan
                var to = origin == null ? null : Tidy.spot(c, origin, taken);
                if (to == null) break;
                taken.add(to);
                tasks.add(new Skills.Optional(new Tidy.MoveChest(from, to, l, dim), "Kist " + l + " verplaatsen"));
            }
        }
        // Ook de lege shulkers die ik bij me heb.
        var empties = new Skills.Store(s -> Skills.shulker(s) && Gather.empty(s), 200, pos -> { var ch = memory.chestAt(dim, pos.getX(), pos.getY(), pos.getZ()); return ch == null ? null : ch.items(); },
            () -> Skills.failing("Geen kist met plek voor de lege shulkers."));
        empties.labelOf = pos -> tidyLabel(c, pos, center);
        tasks.add(new Skills.Optional(empties, "Lege shulkers in een kist"));
        // Wat er verder als shulker op de grond staat en niet van mij is: noemen, niet aanraken.
        var others = new ArrayList<String>();
        for (var q : BlockPos.betweenClosed(center.offset(-40, -6, -40), center.offset(40, 10, 40))) {
            if (!World.id(c.level.getBlockState(q)).endsWith("shulker_box")) continue;
            var rec = memory.shulkerAt(dim, q.getX(), q.getY(), q.getZ());
            if (rec != null && ids.contains(rec.id())) continue;
            if (others.size() < 30) others.add(q.toShortString() + (rec == null ? "" : " (" + rec.id() + ")"));
        }
        Log.d("OPRUIMEN", "mijn shulkers: " + ids + " | niet van mij (blijven staan): " + others);
        say.accept("Ik ruim " + ids.size() + " shulker" + (ids.size() == 1 ? "" : "s") + " van mij op" + (others.isEmpty() ? "." : ". Deze laat ik staan, ik weet niet of ze van mij zijn: " + String.join("; ", others) + "."));
        return new Skills.Seq(tasks);
    }
    /** Label voor wegleggen: een doelkist van een opdracht (zoals "materials") of een kist om af te blijven telt als "niet aanraken"
     * (gezien 25-12: sand, buckets en netherrack uit test2 in timon's "materials" gelegd). */
    private String storeLabel(Minecraft c, BlockPos pos) {
        String l = label(c, pos), k = l.strip().toLowerCase(java.util.Locale.ROOT);
        if (!k.isEmpty() && (memory.targets().contains(k) || memory.forbidden(dim, pos.getX(), pos.getY(), pos.getZ()))) return "niet aanraken";
        // Alleen kisten bij huis: verder weg zijn ze van anderen of van een farm (27-12: weggelegd vlak bij een wither).
        var hm = home(); if (hm != null && pos.distSqr(hm) > 64 * 64) return "niet aanraken";
        return l;
    }
    /** Waar opgeruimde shulkers in mogen: niet in de doelkist van een opdracht, niet bij de smelter (gezien 25-12: shulker 263 in een
     * kist naast de grote smelter) en niet verder dan 48 blokken van base1. */
    private String tidyLabel(Minecraft c, BlockPos pos, BlockPos center) {
        String l = storeLabel(c, pos);
        if (pos.distSqr(center) > 48 * 48) return "niet aanraken";
        for (var ch : memory.chests()) {
            if (!ch.dim().equals(dim)) continue;
            String r = Memory.role(memory.label(dim, ch.x(), ch.y(), ch.z()));
            if ((r.equals("invoer") || r.equals("uitvoer")) && pos.distSqr(new BlockPos(ch.x(), ch.y(), ch.z())) < 12 * 12) return "niet aanraken";
        }
        return l;
    }
    /** Dubbel gereedschap in een opslagkist, voor een lange reis. */
    private Skills.Task toolStore(Minecraft c) {
        var st = new Skills.Store(s -> (!Owned.blijft(s) || !itemId(s).contains("netherite")) && Gather.spares(Minecraft.getInstance()).contains(s), 200, pos -> {
            if (memory == null) return null;
            for (var ch : memory.chests()) if (ch.dim().equals(dim) && ch.x() == pos.getX() && ch.y() == pos.getY() && ch.z() == pos.getZ()) return ch.items();
            return null;
        }, () -> Skills.failing("Geen kist met ruimte voor los gereedschap."));
        st.labelOf = pos -> memory == null ? "opslag" : storeLabel(c, pos);
        return st;
    }
    /** De base in deze wereld: de base die je koos ("dit is mijn nieuwe base"), anders een plek die zo heet. */
    void say(String s) { say.accept(s); }
    BlockPos homeSpot() { return home(); }
    Memory memory() { return memory; }
    BlockPos home() { var p = memory == null ? null : memory.home(dim); return p == null ? null : new BlockPos(p.x(), p.y(), p.z()); }
    String dim() { return dim; }
    /** Enchanted books in timons kisten bij de base (dichtbij eerst), dus niet in mijn eigen opslag. */
    List<BlockPos> hisBooks(Minecraft c) {
        var out = new ArrayList<BlockPos>(); var base = home(); if (memory == null || base == null) return out;
        for (var ch : memory.chests()) {
            var at = new BlockPos(ch.x(), ch.y(), ch.z());
            if (ch.dim().equals(dim) && ch.items().getOrDefault("minecraft:enchanted_book", 0) > 0 && takeOk(ch) && at.distSqr(base) < 200 * 200 && !Memory.sameLabel(memory.label(ch.dim(), ch.x(), ch.y(), ch.z()), OwnStore.LABEL)) out.add(at);
        }
        out.sort(Comparator.comparingDouble(q -> q.distSqr(c.player.blockPosition()))); return out;
    }
    /** Diamonds of lapis zelf minen, ver van alles wat ik ken; null als dat hier niet kan. */
    Skills.Task mineTask(String item, int n) { return n <= 0 || !Resources.deep(item) ? null : Resources.obtain(item, n, baseSpots()); }
    Skills.Task makeTask(Minecraft c, Plan.Step st) { return make(c, st); }
    /** Haalt n van dit item uit de dichtstbijzijnde kist(en) die ik ken; null als ik geen kist ken. */
    Skills.Task fetchTask(Minecraft c, String id, int n) { return fetchTask(c, id, n, 3000); }
    Skills.Task fetchTask(Minecraft c, String id, int n, int within) { return fetchFrom(sources(c, id, within), id, n); }
    private Skills.Task fetchFrom(List<Source> from, String id, int n) {
        var tasks = new ArrayList<Skills.Task>(); int left = n;
        for (var src : from) {
            if (left <= 0) break;
            int take = Math.min(left, src.getValue());
            tasks.add(src.shulker() ? Skills.fromShulker(src.getKey(), id, take) : new Skills.Chest(src.getKey(), true, Skills.item(id), take, "Haal " + take + "x " + id.replace("minecraft:", "") + " uit een kist"));
            left -= take;
        }
        return tasks.isEmpty() ? null : new Skills.Seq(tasks);
    }
    /** Voorraad waarvan het aantal niet precies hoeft (lapis): ligt minstens een kwart dichtbij, dan niet ver weg voor de rest. */
    Skills.Task stockTask(Minecraft c, String id, int n) {
        int near = 0; for (var s : sources(c, id, Gather.RANGE)) near += s.getValue();
        return enoughNear(near, n) ? fetchTask(c, id, n, Gather.RANGE) : fetchTask(c, id, n);
    }
    static boolean enoughNear(int near, int n) { return near > 0 && near * 4 >= n; }
    /** Naar de xp-farm en daar slaan tot ik dit level heb; null als ik geen xp-farm ken. */
    Skills.Task levelsTask(Minecraft c, int lv) {
        var tasks = farmStand(c); if (tasks == null) return null;
        tasks.add(Skills.Repair.levels(lv, farmSpot()));
        return new Skills.Seq(tasks);
    }
    /** De opgenomen houding in de xp-farm in deze dimensie, of null. */
    Memory.Spot farmSpot() {
        for (var e : memory.places().entrySet()) if (Skills.xpFarm(e.getKey()) && e.getValue().dim().equals(dim)) { var s = memory.spot(e.getKey()); return s != null && s.dim().equals(dim) ? s : null; }
        return null;
    }
    /** Waar ik in de xp-farm hoor te staan. */
    net.minecraft.world.phys.Vec3 farmPoint() { var s = farmSpot(); return s != null ? new net.minecraft.world.phys.Vec3(s.x(), s.y(), s.z()) : net.minecraft.world.phys.Vec3.atBottomCenterOf(xpFarm()); }
    /** De stappen om in de xp-farm op de goede plek te komen; null als ik geen xp-farm ken. */
    List<Skills.Task> farmStand(Minecraft c) {
        Memory.Place farm = null; String farmName = null;
        for (var e : memory.places().entrySet()) if (Skills.xpFarm(e.getKey()) && e.getValue().dim().equals(dim)) { farm = e.getValue(); farmName = e.getKey(); break; }
        if (farm == null) return null;
        var spot = memory.spot(farmName);
        var tasks = new ArrayList<Skills.Task>();
        // De ingang (bv. "onthoud farm ingang op x y z"): eerst daarheen, dan naar binnen (gezien: anders onder de vloer
        // of achter het trapdoor). Op de ingang aankomen van boven: eerst erboven, dan omlaag.
        // De ingang ("farm ingang", "farm ingang 2" ...) regelt Go zelf (Skills.chainFor).
        var farmPos = new BlockPos(farm.x(), farm.y(), farm.z());
        tasks.add(Skills.travel(c, farmPos, farmName));
        if (spot != null && spot.dim().equals(dim)) {
            // Eerst (via de ingang) naar de plek van de houding, dan pas precies gaan staan.
            var sp = BlockPos.containing(spot.x(), spot.y(), spot.z());
            tasks.add(new Skills.Later("Naar de plek", () -> { var mc = Minecraft.getInstance(); return mc.player.blockPosition().distSqr(sp) <= 1 ? new Skills.Wait(0) : Skills.travel(mc, sp, "de plek in de farm"); }));
            tasks.add(new Skills.Assume(spot));
        }
        else { // geen opgenomen houding: dan precies op de plek zelf (gezien: hij hing 0,6 blok ernaast en sloeg niets)
            Log.d("GEAR", "geen houding voor " + farmName + " bekend; ik ga precies op de plek staan");
            tasks.add(new Skills.Later("Op de plek", () -> Skills.Fly.to(Minecraft.getInstance(), farmPos.getX(), farmPos.getY(), farmPos.getZ(), "Op de plek in de xp farm").precise(.2)));
        }
        return tasks;
    }
    /** De dichtstbijzijnde kist die ik ken binnen r blokken waar ik in mag (om rommel in te leggen). */
    BlockPos chestNear(Minecraft c, int r) { return chestNear(c, r, Set.of()); }
    BlockPos chestNear(Minecraft c, int r, Set<BlockPos> not) {
        var me = c.player.blockPosition(); BlockPos best = null; double bd = (double) r * r;
        for (var ch : memory.chests()) {
            if (!ch.dim().equals(dim) || !memory.mayTake(ch)) continue;
            var q = new BlockPos(ch.x(), ch.y(), ch.z()); double d = q.distSqr(me);
            if (d >= bd) continue;
            if (not.contains(q) || World.hot(c.level, q)) continue; // nooit een kist naast lava of vuur
            String bid = World.id(c.level.getBlockState(q)); // geen hopper (gezien: een volle hopper als "kist")
            if (World.has(c.level, q) && !(bid.endsWith("chest") && !bid.endsWith("ender_chest") || bid.endsWith("barrel"))) continue;
            bd = d; best = q;
        }
        return best;
    }
    /** Hoeveel ik van dit item ken in mijn kisten (deze dimensie of niet). */
    /** Kisten in deze dimensie waar ik bij mag en waar dit in ligt, dichtbij eerst. */
    List<BlockPos> chestsWith(Minecraft c, String id, int within) {
        var out = new ArrayList<BlockPos>();
        for (var s : sources(c, id, within)) if (!s.shulker()) out.add(s.getKey());
        return out;
    }
    /** Hoeveel hiervan in kisten ligt waar ik bij mag, alleen in de overworld: van daar haal ik mijn voorraad
     * (gezien: een oude chestplate in een nether-kist telde mee, waardoor hij 12 diamonds te weinig ging minen). */
    int known(String id) {
        int n = 0;
        if (memory != null) for (var ch : memory.chests()) if (ch.dim().equals("minecraft:overworld") && takeOk(ch)) n += Math.max(0, ch.items().getOrDefault(id, 0) - memory.enchantedIn(ch, id, false));
        return n;
    }
    /** Templates thuis (binnen 500 blokken van huis). Eén ver weg telt niet: die telde als reserve terwijl thuis de laatste opging (30-12). */
    int templatesHome() {
        int n = 0; var hm = home(); if (memory == null) return 0;
        for (var ch : memory.chests()) if (ch.dim().equals("minecraft:overworld") && takeOk(ch) && (hm == null || hm.distSqr(new BlockPos(ch.x(), ch.y(), ch.z())) < 500 * 500)) n += ch.items().getOrDefault(GearSet.TEMPLATE, 0);
        return n;
    }
    BlockPos xpFarm() {
        for (var e : memory.places().entrySet()) if (Skills.xpFarm(e.getKey()) && e.getValue().dim().equals(dim)) return new BlockPos(e.getValue().x(), e.getValue().y(), e.getValue().z());
        return null;
    }
    /** Een plek uit het geheugen waarvan de naam een van deze woorden bevat (bv. "villagers"). */
    /** Hoort dit doel bij de overworld: een plek met die naam daar, of een kist of plek daar vlakbij en niets hier? */
    private boolean overworldOnly(Plan.GaNaar g) {
        if (memory == null || g.getypt()) return false;
        if (g.plek() != null) { var pl = memory.place(g.plek()); if (pl != null) return pl.dim().equals("minecraft:overworld") && !pl.dim().equals(dim); }
        int x = g.doel().x(), y = g.doel().y(), z = g.doel().z(); boolean ow = false, here = false;
        for (var ch : memory.chests()) {
            if (Math.abs(ch.x() - x) > 16 || Math.abs(ch.z() - z) > 16 || Math.abs(ch.y() - y) > 16) continue;
            if (ch.dim().equals(dim)) here = true; else if (ch.dim().equals("minecraft:overworld")) ow = true;
        }
        for (var pl : memory.places().values()) {
            if (Math.abs(pl.x() - x) > 16 || Math.abs(pl.z() - z) > 16) continue;
            if (pl.dim().equals(dim)) here = true; else if (pl.dim().equals("minecraft:overworld")) ow = true;
        }
        return ow && !here;
    }
    BlockPos placeLike(String... words) {
        // Bij een zelf gekozen base de plek die daar het dichtst bij ligt (de handelshal van de nieuwe base, niet die van de oude).
        var near = memory.homeSet(dim) ? home() : null; BlockPos best = null;
        for (var e : memory.places().entrySet()) {
            String n = e.getKey().toLowerCase(Locale.ROOT);
            if (!e.getValue().dim().equals(dim)) continue;
            for (var w : words) if (n.contains(w)) {
                var at = new BlockPos(e.getValue().x(), e.getValue().y(), e.getValue().z());
                if (near == null) return at;
                if (best == null || at.distSqr(near) < best.distSqr(near)) best = at;
            }
        }
        return best;
    }
    record Source(BlockPos getKey, int getValue, boolean shulker) {}
    /** Kisten (en shulkers in kisten) met dit item, dichtstbijzijnde eerst. Losse items vóór die in een shulker. */
    private List<Source> sources(Minecraft c, String item, int within) { return sources(c, item, within, this::takeOk); }
    private List<Source> sources(Minecraft c, String item, int within, java.util.function.Predicate<Memory.Chest> may) {
        var me = c.player.blockPosition(); var out = new ArrayList<Source>();
        for (boolean sh : new boolean[]{false, true}) {
            var here = new ArrayList<Source>();
            for (var ch : memory.chests()) {
                if (!ch.dim().equals(dim) || !may.test(ch)) continue;
                int n = (sh ? memory.shulkerStock(ch, item) : ch.items().getOrDefault(item, 0)) - memory.enchantedIn(ch, item, sh); // jouw items met enchants zijn geen voorraad
                var at = new BlockPos(ch.x(), ch.y(), ch.z());
                if (n > 0 && at.distSqr(me) <= (double) within * within) here.add(new Source(at, n, sh));
            }
            // Een kist waar ik eerder niet bij kon komt achteraan.
            here.sort(Comparator.<Source>comparingInt(s -> Skills.Open.UNREACHABLE.contains(s.getKey()) ? 1 : 0).thenComparingDouble(s -> s.getKey().distSqr(me)));
            out.addAll(here);
        }
        // Dubbele kist: beide helften kunnen nog in het geheugen staan. Alleen de eerste nemen (anders telt hij dubbel).
        var seen = new HashSet<BlockPos>(); var dedup = new ArrayList<Source>();
        for (var src : out) {
            var st = c.level.getBlockState(src.getKey());
            if (st.getBlock() instanceof net.minecraft.world.level.block.ChestBlock && st.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE
                && seen.contains(src.getKey().relative(net.minecraft.world.level.block.ChestBlock.getConnectedDirection(st))) && !src.shulker()) continue;
            seen.add(src.getKey()); dedup.add(src);
        }
        return dedup;
    }
    private BlockPos nearest(int x, int z, int within, String item) {
        Memory.Chest best = null; long bd = (long) within * within;
        for (var ch : memory.chests()) {
            if (!ch.dim().equals(dim)) continue;
            if (item != null && ch.items().getOrDefault(item, 0) <= 0) continue;
            if (item != null ? !takeOk(ch, item) : !memory.label(ch.dim(), ch.x(), ch.y(), ch.z()).equals("opslag") || memory.hot(ch) || !memory.mayTake(ch)) continue;
            // Een hopper of iets anders dan een kist, vat of shulker is geen opslag (gezien 25-12: de hopper bij de lava van de iron farm).
            var lvl0 = Minecraft.getInstance().level; var at0 = new BlockPos(ch.x(), ch.y(), ch.z());
            if (lvl0 != null && World.has(lvl0, at0)) { String bid = World.id(lvl0.getBlockState(at0)); if (bid.endsWith("hopper") || bid.endsWith("dropper") || bid.endsWith("dispenser") || bid.endsWith("furnace") || LavaOk.hot(lvl0, at0)) continue; }
            long d = (long) (ch.x() - x) * (ch.x() - x) + (long) (ch.z() - z) * (ch.z() - z);
            if (d <= bd) { bd = d; best = ch; }
        }
        return best == null ? null : new BlockPos(best.x(), best.y(), best.z());
    }

    /** Dimensie (leesbaar) van een bekende kist met dit item buiten de huidige dimensie, of null. */
    private String otherDim(String item) {
        for (var ch : memory.chests()) {
            if (ch.dim().equals(dim)) continue;
            if (ch.items().getOrDefault("minecraft:" + item, 0) + ch.items().getOrDefault("minecraft:" + item + "@shulker", 0) <= 0) continue;
            return ch.dim().contains("nether") ? "de nether" : ch.dim().contains("end") ? "het end" : "de overworld";
        }
        return null;
    }

    /** Plekken waar ik niet zelf graaf: je kisten en gelabelde plekken. */
    private List<BlockPos> baseSpots() {
        var out = new ArrayList<BlockPos>();
        if (memory == null) return out;
        for (var ch : memory.chests()) if (ch.dim().equals(dim)) out.add(new BlockPos(ch.x(), ch.y(), ch.z()));
        for (var xyz : memory.labelledSpots(dim)) out.add(new BlockPos(xyz[0], xyz[1], xyz[2]));
        return out;
    }
    private boolean partial; private int stepRetries;
    private boolean homed; private BlockPos orderAt; private String orderDim = "";
    /** Na een lange verzamelklus niet ergens ver weg of in de nether blijven staan: terug naar waar de opdracht begon. */
    private boolean goHome(Minecraft c) {
        if (homed || plan.steps().isEmpty() || orderAt == null || c.player == null || !Skills.Fly.canFly(c)) return false;
        var l = plan.steps().getLast();
        if (!(l instanceof Plan.Materialen || l instanceof Plan.Wegleggen || l instanceof Plan.GearSet || l instanceof Plan.Mijn || l instanceof Plan.Maak || l instanceof Plan.Netherite)) return false;
        homed = true;
        String here = c.level.dimension().identifier().toString(); var at = orderAt;
        if (here.equals(orderDim)) { if (at.distSqr(c.player.blockPosition()) < 64 * 64) return false; task = new Skills.Go(at, "waar ik begon"); }
        else if (here.endsWith("the_nether") && orderDim.endsWith("overworld")) {
            var back = Resources.Nether.back(c); if (back == null) return false;
            task = new Skills.Seq(List.of(back, new Skills.Later("Terug naar waar ik begon", () -> new Skills.Go(at, "waar ik begon"))));
        } else return false;
        Log.d("PLAN", "klaar, terug naar waar ik begon"); return true;
    }
    private Skills.Task current(Minecraft c) {
        while (task == null) {
            if (plan == null) return null;
            if (step >= plan.steps().size()) {
                if (goHome(c)) return task;
                String u = plan.uitleg();
                stopQuiet(c);
                // Na "Deels gelukt" of "Ik stop" geen los "Klaar." erachter (dat leek alsof alles gelukt was).
                if (!partial) say.accept("Klaar." + (u == null || u.isBlank() ? "" : " (" + u + ")"));
                else say.accept("Klaar, maar niet alles lukte (zie hierboven).");
                partial = false; klaar = true;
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
        Resources.storeHome = item -> {
            var mc = Minecraft.getInstance(); var hm = home(); var seq = new ArrayList<Skills.Task>();
            if (hm != null && mc.player.blockPosition().distSqr(hm) > 48 * 48) seq.add(Skills.travel(mc, hm, "naar huis om weg te leggen"));
            java.util.function.Predicate<net.minecraft.world.item.ItemStack> what = x -> goods(x) && GearSet.bulky(x) && !itemId(x).equals(item) && !Gather.wanted(itemId(x));
            seq.add(new Skills.Later("Tas legen", () -> storeIn(Minecraft.getInstance(), what, () -> stashTask(Minecraft.getInstance(), what, true))));
            return new Skills.Optional(new Skills.Seq(seq), "Tas legen voor het minen");
        };
        Resources.netherBag = (item, block) -> netherBag(Minecraft.getInstance(), item, block);
        Resources.food = () -> fetchFood(Minecraft.getInstance(), 1500);
        Resources.supply = (id, n) -> make(Minecraft.getInstance(), new Plan.Maak(id, n));
        if (st instanceof Plan.Maak) return new Skills.Replan(() -> build(Minecraft.getInstance(), st), 3);
        var t = build(c, st);
        if (aanpassen != null && t != null && (st instanceof Plan.Materialen || st instanceof Plan.Lijst) && Gather.current != null) {
            var g = Gather.current; var a = aanpassen; aanpassen = null;
            a.aantallen().forEach((k, n) -> g.setWant("minecraft:" + k, n));
            a.vervang().forEach(g::vervang);
            a.overslaan().forEach(k -> g.passend(k, null).keySet().forEach(i -> g.setSkip(i, true)));
        }
        return t;
    }
    private Skills.Task build(Minecraft c, Plan.Step st) {
        return switch (st) {
            // Verplaatsen gaat vliegend (zoals jij), als vliegen kan; anders lopen. Dichtbij op de grond gewoon lopen.
            case Plan.GaNaar g when !dim.equals("minecraft:overworld") && overworldOnly(g) ->
                // Gezien: in de nether "ga naar" met de coördinaten van base1, en hij vloog 1300 blocks de nether in.
                Skills.failing("Die plek ligt in de overworld en ik ben in " + (dim.endsWith("nether") ? "de nether" : dim) + ". Eerst terug door het portaal.");
            case Plan.GaNaar g -> {
                // Vliegend aankomen bleef soms 27 blokken boven de plek hangen: dan nog omlaag vliegen en pas landen vlak boven de grond.
                var stand = Skills.standNear(c, new BlockPos(g.doel().x(), g.doel().y(), g.doel().z()));
                yield new Skills.Seq(List.of(new Skills.Go(stand, g.plek()), new Skills.Later("Omlaag naar " + (g.plek() == null ? "de plek" : g.plek()), () -> {
                    var mc = Minecraft.getInstance();
                    if (!Skills.Fly.flying(mc) || mc.player.getY() - stand.getY() < 3) return Skills.Land.groundBelow(mc) ? new Skills.Land() : new Skills.Wait(0);
                    return new Skills.Seq(List.of(Skills.Fly.to(mc, stand.getX(), stand.getY() + 1, stand.getZ(), "Omlaag"),
                        new Skills.Later("Landen", () -> Skills.Land.groundBelow(Minecraft.getInstance()) ? new Skills.Land() : new Skills.Wait(0))));
                })));
            }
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
            case Plan.Hak h -> {
                // Eerst kijken wat er al is: hout bij me of in een kist of shulker die ik ken (elke houtsoort). Pas hakken als het er niet is.
                int have = Skills.count(c, q -> q.is(net.minecraft.tags.ItemTags.LOGS));
                if (have >= h.aantal()) { say.accept("Ik heb al " + have + " stammen bij me, dus ik hak niet."); Log.d("HAK", "overgeslagen: " + have + " bij me"); yield new Skills.Wait(0); }
                int need = h.aantal() - have;
                var tasks = new ArrayList<Skills.Task>();
                var me = c.player.blockPosition();
                var srcs = new ArrayList<Memory.Chest>(memory.chests());
                srcs.sort(Comparator.comparingDouble(ch -> me.distSqr(new BlockPos(ch.x(), ch.y(), ch.z()))));
                for (var ch : srcs) {
                    if (need <= 0) break;
                    if (!ch.dim().equals(dim) || !takeOk(ch) || me.distSqr(new BlockPos(ch.x(), ch.y(), ch.z())) > 256 * 256) continue;
                    for (var e : ch.items().entrySet()) {
                        if (need <= 0) break;
                        String k = e.getKey(); boolean inSh = k.endsWith("@shulker"); String id = inSh ? k.substring(0, k.length() - 8) : k;
                        if (!Resources.log(id) || e.getValue() <= 0) continue;
                        int take = Math.min(need, e.getValue()); var at = new BlockPos(ch.x(), ch.y(), ch.z());
                        tasks.add(inSh ? Skills.fromShulker(at, id, take) : new Skills.Chest(at, true, Skills.item(id.replace("minecraft:", "")), take, "Haal " + take + "x " + id.replace("minecraft:", "") + " uit een kist"));
                        need -= take;
                    }
                }
                Log.d("HAK", h.aantal() + " stammen: " + have + " bij me, " + (h.aantal() - have - Math.max(0, need)) + " uit kisten, " + Math.max(0, need) + " hakken");
                if (!tasks.isEmpty()) say.accept("Ik haal het hout uit je kisten" + (need > 0 ? " en hak de rest (" + need + ")." : " in plaats van te hakken."));
                if (need > 0) tasks.add(new Skills.Chop(h.aantal(), h.straal()));
                yield tasks.size() == 1 ? tasks.get(0) : new Skills.Seq(tasks);
            }
            case Plan.Pak p when Skills.mineId(p.item()) && !AiSpeler.netheriteAllowed() -> Skills.failing("Je netherite tools pak ik niet. Mag het wel, zeg dan \"" + AiSpeler.prefix() + " netherite lenen aan\".");
            case Plan.Pak p when p.plek() != null -> {
                // Een vaste kist (coördinaten of naam): precies daar pakken, niet de dichtstbijzijnde (gezien: stone uit een
                // opslagkist gepakt in plaats van uit de uitvoerkist van de smelter).
                var pc = Plan.coords(p.plek());
                var box = pc != null ? new BlockPos(pc.x(), pc.y(), pc.z()) : chestNear(c, p.plek());
                if (box == null) yield Skills.failing("Ik vind geen kist bij " + p.plek() + ".");
                // Ook met coördinaten nooit uit een doelkist of een kist die niet aangeraakt mag worden (gezien 25-12: 64 iron ingots uit
                // timon's "materials", via coördinaten die het taalmodel zelf koos).
                var known = memory.chestAt(dim, box.getX(), box.getY(), box.getZ());
                String lb = memory.label(dim, box.getX(), box.getY(), box.getZ());
                if (known != null && !memory.mayTake(known) || memory.forbidden(dim, box.getX(), box.getY(), box.getZ())
                    || lb != null && !lb.isBlank() && (memory.targets().contains(lb.strip().toLowerCase(Locale.ROOT)) || Memory.role(lb).equals("niet aanraken")))
                    yield Skills.failing("Uit die kist (" + (lb == null || lb.isBlank() ? box.toShortString() : lb) + ") pak ik niets: die is van een opdracht of mag ik niet aanraken.");
                var t = new Skills.Chest(box, true, Skills.item(p.item()), p.aantal(), p.titel()).enchantedToo();
                yield box.distSqr(c.player.blockPosition()) > 64 * 64 ? new Skills.Seq(List.of(new Skills.Go(box, p.plek()), t)) : t;
            }
            case Plan.Pak p -> {
                int px = c.player.getBlockX(), pz = c.player.getBlockZ();
                var box = nearest(px, pz, 256, "minecraft:" + p.item());
                var inShulker = box == null ? nearest(px, pz, 256, "minecraft:" + p.item() + "@shulker") : null;
                if (box == null && inShulker == null) {
                    // Ver weg (tot 4000 blokken) in deze dimensie: eerst erheen, dan pakken.
                    box = nearest(px, pz, 4000, "minecraft:" + p.item());
                    inShulker = box == null ? nearest(px, pz, 4000, "minecraft:" + p.item() + "@shulker") : null;
                    var far = box != null ? box : inShulker;
                    if (far != null) {
                        Log.d("KIST", "ver weg: " + p.item() + " op " + (int) Math.sqrt(far.distSqr(c.player.blockPosition())) + " blokken");
                        Skills.Task take = box != null ? new Skills.Chest(box, true, Skills.item(p.item()), p.aantal(), p.titel()).enchantedToo() : Skills.fromShulker(inShulker, "minecraft:" + p.item(), p.aantal(), true);
                        yield new Skills.Seq(List.of(new Skills.Go(far, p.item() + "-kist"), take));
                    }
                    String other = otherDim(p.item());
                    if (other != null) yield Skills.failing("Mijn kist met " + p.item() + " staat in " + other + ". Ga eerst door een portaal daarheen, dan haal ik het.");
                }
                if (inShulker != null) yield Skills.fromShulker(inShulker, "minecraft:" + p.item(), p.aantal(), true);
                if (box == null) {
                    // Geen kist, wel een farm die dit oplevert (zelf ontdekt of meegekeken)? Dan daar halen.
                    String farm = memory.spotFor("item:minecraft:" + p.item(), dim);
                    if (farm != null) {
                        var spot = memory.spot(farm);
                        say.accept("Geen kist met " + p.item() + ", maar " + farm + " levert het op. Ik ga het daar halen.");
                        yield new Skills.Seq(List.of(new Skills.Go(BlockPos.containing(spot.x(), spot.y(), spot.z()), farm), new Skills.Assume(spot), new Skills.UseSpot(spot, farm, 5 * 60)));
                    }
                    yield Skills.failing("Ik weet geen kist met " + p.item() + ". Open je kisten een keer, dan onthoud ik wat erin zit.");
                }
                yield new Skills.Chest(box, true, Skills.item(p.item()), p.aantal(), p.titel()).enchantedToo();
            }
            case Plan.Leg l when l.item() == null && l.plek() == null -> {
                // "In de dichtstbijzijnde kist": gesorteerd in kisten binnen 48 blokken, anders een shulker of nieuwe kist hier.
                var here = c.player.blockPosition();
                yield storeTask(c);
            }
            case Plan.Leg l when l.item() != null && l.plek() != null && memory.shulkers().values().stream().anyMatch(r -> Memory.labelIn(r.id(), l.plek())) -> {
                // "leg de chests in shulker sh1": de shulker met dat ID (ook als hij in een kist zit).
                String id = l.item().contains(":") ? l.item() : "minecraft:" + l.item();
                int n = 0;
                for (var q : c.player.getInventory().getNonEquipmentItems()) if (!q.isEmpty() && Workbench.id(q).equals(id)) n += q.getCount();
                if (n == 0) yield Skills.failing("Ik heb geen " + l.item() + " bij me om in shulker " + l.plek() + " te doen.");
                yield withStore(c, new Gather("opdracht", Map.of(id, n), memory, dim, say, true, l.plek()));
            }
            case Plan.Leg l when l.item() != null && l.item().startsWith("shulker#") -> {
                // Eén shulker op ID terug in een kist: de kist met coördinaten, anders de kist waar hij het laatst lag, anders opslag.
                String sid = l.item().substring(8);
                var pos = l.plek() == null ? null : Plan.coords(l.plek());
                // Jij noemt de kist: die mag dan, ook als het een doelkist is (27-12: "niet in beschermde kist stone farm").
                if (l.plek() != null && pos == null) activeTarget = l.plek().strip().toLowerCase(java.util.Locale.ROOT);
                BlockPos box = pos != null ? new BlockPos(pos.x(), pos.y(), pos.z()) : l.plek() != null ? chestNear(c, l.plek()) : null; // ook een kist op naam (test11)
                var recNow = memory.shulkers().get(sid);
                // Ligt hij in een andere kist en heb ik hem niet bij me: eerst daar uit halen (gezien 25-12: 9 keer met lege handen proberen).
                boolean have = false;
                for (var q : c.player.getInventory().getNonEquipmentItems()) have |= Skills.shulker(q) && Memory.labelIn(Skills.shulkerLabel(q, memory), sid);
                if (box != null && !have && recNow != null && recNow.plek().equals("kist") && recNow.dim().equals(dim) && !new BlockPos(recNow.x(), recNow.y(), recNow.z()).equals(box)) {
                    var from = new BlockPos(recNow.x(), recNow.y(), recNow.z()); final var to = box;
                    var take = new Skills.Chest(from, true, s -> Skills.shulker(s) && Memory.labelIn(Skills.shulkerLabel(s, memory), sid), 1, "Shulker " + sid + " uit de kist bij " + from.toShortString()).strict();
                    yield new Skills.Seq(List.of(take, new Skills.Chest(to, false, s -> Skills.shulker(s) && Memory.labelIn(Skills.shulkerLabel(s, memory), sid), 1, "Shulker " + sid + " in de kist bij " + to.toShortString()).strict()));
                }
                if (box == null) {
                    var rec = memory.shulkers().get(sid);
                    if (rec != null && rec.plek().equals("kist") && rec.dim().equals(dim)) box = new BlockPos(rec.x(), rec.y(), rec.z());
                }
                if (box == null) box = chestNear(c, "opslag");
                if (box == null) yield Skills.failing("Ik weet geen kist voor shulker " + sid + ".");
                var put = new Skills.Chest(box, false, s -> Skills.shulker(s) && Memory.labelIn(Skills.shulkerLabel(s, memory), sid), 1, "Shulker " + sid + " in de kist bij " + box.toShortString()).strict();
                // Staat hij neergezet en heb ik hem niet bij me: eerst oppakken (gezien: "Ik had niets om weg te leggen" bij shulker 94).
                var rec = memory.shulkers().get(sid);
                boolean carrying = false;
                for (var q : c.player.getInventory().getNonEquipmentItems()) carrying |= Skills.shulker(q) && Memory.labelIn(Skills.shulkerLabel(q, memory), sid);
                if (!carrying && rec != null && rec.plek().equals("neergezet") && rec.dim().equals(dim)) {
                    var at = new BlockPos(rec.x(), rec.y(), rec.z());
                    yield new Skills.Seq(List.of(Skills.pickUpShulker(at, "Shulker " + sid + " oppakken"), new Skills.Later("Shulker in de kist", () -> put)));
                }
                yield put;
            }
            case Plan.Leg l -> {
                var pos0 = l.plek() == null ? null : Plan.coords(l.plek());
                var box = pos0 != null ? new BlockPos(pos0.x(), pos0.y(), pos0.z()) : l.plek() != null ? chestNear(c, l.plek()) : chestNear(c, "opslag");
                if (box == null) yield Skills.failing("Ik weet geen kist om dit in te leggen. Open de kist een keer zodat ik hem ken.");
                // Jij noemt de kist zelf: dan mag het erin, ook als het de doelkist van een opdracht is (26-12: 72x "beschermde kist deepslate").
                if (l.plek() != null && pos0 == null) activeTarget = l.plek().strip().toLowerCase(java.util.Locale.ROOT);
                java.util.function.Predicate<net.minecraft.world.item.ItemStack> what = (l.item() == null ? (java.util.function.Predicate<net.minecraft.world.item.ItemStack>) s -> true : Skills.item(l.item())).and(s -> !Owned.blijft(s));
                final int[] had = { -1 };
                var put = new Skills.Chest(box, false, what, l.item() == null ? Integer.MAX_VALUE : l.aantal() > 0 ? l.aantal() : 2304, l.titel());
                if (l.aantal() > 0) yield put.strict();
                final var put0 = put;
                // 0 weggelegd is niet klaar.
                var check = new Skills.Later("Tellen", () -> { had[0] = Skills.count(Minecraft.getInstance(), s -> what.test(s) && !Skills.tool(s) && !Skills.food(s) && !Skills.shulker(s)); return new Skills.Wait(0); });
                // Kist vol (gezien 24-12: "Niets weggelegd" en klaar): wat er over is in een andere opslagkist met ruimte.
                yield new Skills.Seq(List.of(check, put0, new Skills.Later("Rest wegleggen", () -> {
                    var mc = Minecraft.getInstance();
                    int left = Skills.count(mc, s -> what.test(s) && !Skills.tool(s) && !Skills.food(s) && !Skills.shulker(s));
                    if (left > 0 && left >= had[0] && !box.equals(Skills.Chest.lastFull)) return new Skills.Fail("Ik kreeg niets in de kist bij " + box.toShortString() + ".");
                    if (left == 0 || !box.equals(Skills.Chest.lastFull)) return new Skills.Wait(0);
                    say.accept("De kist bij " + box.toShortString() + " is vol. Ik leg de rest (" + left + ") in een andere kist.");
                    return storeTask(mc, what);
                })));
            }
            case Plan.Aanpassen a -> { if (a.oven()) geenSmelter = true; if (!a.overslaan().isEmpty() || !a.vervang().isEmpty() || !a.aantallen().isEmpty()) aanpassen = a; yield new Skills.Wait(0); }
            case Plan.Bij b -> {
                var at = new BlockPos(b.pos().x(), b.pos().y(), b.pos().z());
                // Pas ter plekke kijken welk blok of welke kist het is; van ver weg zijn de chunks niet geladen.
                var doen = new Skills.Later(b.titel(), () -> {
                    var mc = Minecraft.getInstance();
                    if (b.doe().equals("klik")) return Dichtbij.klik(mc, b);
                    if (b.doe().equals("koop")) return Stations.Trade.item(b.wat(), Math.max(1, b.aantal()), at);
                    var box = Dichtbij.kist(mc, b);
                    if (box == null) return Skills.failing("Ik zie geen kist bij " + b.pos() + ".");
                    if (b.doe().equals("pak") && memory.forbidden(dim, box.getX(), box.getY(), box.getZ())) return Skills.failing("Van de kist bij " + box.toShortString() + " moest ik afblijven.");
                    return b.doe().equals("pak") ? new Skills.Chest(box, true, Skills.item(b.wat()), b.aantal(), b.titel())
                        : new Skills.Chest(box, false, b.wat().equals("alles") ? s -> true : Skills.item(b.wat()), b.wat().equals("alles") ? Integer.MAX_VALUE : b.aantal() > 0 ? b.aantal() : 2304, b.titel());
                });
                yield c.player.blockPosition().distSqr(at) > 6 * 6 ? new Skills.Seq(List.of(new Skills.Go(Skills.standNear(c, at), null), doen)) : doen;
            }
            case Plan.Eet e -> new Skills.Eat();
            case Plan.Breek b -> { var at = new BlockPos(b.pos().x(), b.pos().y(), b.pos().z()); yield new Skills.Seq(List.of(Skills.area(at, at, bs -> !bs.isAir() && bs.getFluidState().isEmpty(), b.titel()), new Skills.Optional(new Skills.PickUp(at), "Oprapen"))); }
            case Plan.Plaats pl -> {
                var at = new BlockPos(pl.pos().x(), pl.pos().y(), pl.pos().z());
                var place = new Skills.PlaceAt(at, Skills.item(pl.item()), pl.item().replace('_', ' '));
                yield c.player.getEyePosition().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(at)) < Skills.REACH - .5 ? place : new Skills.Seq(List.of(new Skills.Walk(at, 3.0, null), place));
            }
            case Plan.Maak mk when Resources.NETHER.contains("minecraft:nether_" + mk.item() + "_ore") || mk.item().equals("quartz") -> {
                // Grondstof uit de wereld (quartz): verzamelen zoals bij een schematic, met de netherreis als het moet.
                yield withStore(c, new Gather("opdracht", Map.of("minecraft:" + mk.item(), mk.aantal()), memory, dim, say, false, ""));
            }
            // Een template bijmaken heeft een template nodig: het gewone craften zag die in de tas niet als grondstof en vloog weg voor een tweede (30-12).
            case Plan.Maak mk when mk.item().equals("netherite_upgrade_smithing_template") -> new GearSet.DupTemplate(this);
            case Plan.Maak mk -> {
                // Eerst wat ontbreekt uit de kisten halen die ik ken, dan craften (met de werkbank in de buurt of in je inventaris).
                String id = "minecraft:" + mk.item();
                var tasks = new ArrayList<Skills.Task>(); var lacking = new ArrayList<String>();
                // Plannen met wat ik bij me heb plus wat in de kisten ligt die ik ken: dan pakt hij planken uit een kist in plaats
                // van stammen die er niet zijn ("craft 4 chests" vroeg om 8 oak_log terwijl er planken in een kist lagen).
                var inv = new HashMap<String, Integer>();
                for (var s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty()) inv.merge(itemId(s), s.getCount(), Integer::sum);
                inv.remove(id);
                var me0 = c.player.blockPosition();
                // Eerst alleen kisten dichtbij (Gather.RANGE): lukt het daarmee, dan geen verre reis (gezien: 1100 blokken naar de
                // xp-farm voor 2 oak planks, terwijl er bij de basis ander hout lag). Pas als dat niet genoeg is tot 2000 blokken.
                int reach = 2000; HashMap<String, Integer> all = null; Crafting.Result pl = null;
                for (int r : new int[] { Gather.RANGE, 2000 }) {
                    all = new HashMap<>(inv);
                    for (var ch : memory.chests()) {
                        if (!ch.dim().equals(dim) || !takeOk(ch) || new BlockPos(ch.x(), ch.y(), ch.z()).distSqr(me0) > (double) r * r) continue; // ook je tree farm (750 blokken; gezien: sticks van bamboo)
                        for (var it : ch.items().entrySet()) { String k = it.getKey().endsWith("@shulker") ? it.getKey().substring(0, it.getKey().length() - 8) : it.getKey(); if (k.contains(":") && !k.contains("@") && !k.contains("#") && !k.equals(id)) all.merge(k, it.getValue(), Integer::sum); }
                    }
                    pl = Crafting.plan(Map.of(id, mk.aantal()), all, Recipes.all(c)); reach = r;
                    if (pl.missing().isEmpty()) break;
                }
                // Liever alles uit één kist dan van overal wat (24-12: 16 planks bij de xp-farm en daarna 44 logs bij de tree farm). Moet er een
                // crafting table bij gemaakt worden, dan telt die mee (4 planks te kort).
                boolean table = !mk.item().equals("crafting_table") && pl.steps().stream().anyMatch(s -> s.recipe().kind().equals(Recipes.CRAFT) && !s.recipe().small())
                    && inv.getOrDefault("minecraft:crafting_table", 0) == 0 && Workbench.Craft.findTable(c, 24) == null;
                var goal = new LinkedHashMap<String, Integer>(); goal.put(id, mk.aantal()); if (table) goal.put("minecraft:crafting_table", 1);
                if (table && pl.missing().isEmpty()) { var p2 = Crafting.plan(goal, all, Recipes.all(c)); if (p2.missing().isEmpty()) pl = p2; }
                BlockPos single = null;
                if (pl.missing().isEmpty() && pl.raw().entrySet().stream().filter(r -> r.getValue() > inv.getOrDefault(r.getKey(), 0)).count() > 1) {
                    final int within = reach; int tries = 0;
                    var near = new ArrayList<>(memory.chests()); near.removeIf(ch -> !ch.dim().equals(dim) || new BlockPos(ch.x(), ch.y(), ch.z()).distSqr(me0) > (double) within * within || !takeOk(ch));
                    near.sort(Comparator.comparingDouble(ch -> new BlockPos(ch.x(), ch.y(), ch.z()).distSqr(me0)));
                    for (var ch : near) {
                        if (++tries > 60) break;
                        var one = new HashMap<>(inv);
                        for (var it : ch.items().entrySet()) if (it.getKey().contains(":") && !it.getKey().contains("#") && !it.getKey().contains("@") && !it.getKey().equals(id)) one.merge(it.getKey(), it.getValue(), Integer::sum);
                        var p1 = Crafting.plan(goal, one, Recipes.all(c));
                        if (p1.missing().isEmpty()) { pl = p1; single = new BlockPos(ch.x(), ch.y(), ch.z()); Log.d("MAAK", mk.item() + ": alles uit één kist bij " + single.toShortString()); break; }
                    }
                }
                var fetch = new LinkedHashMap<String, Integer>();
                for (var r : pl.raw().entrySet()) { int need = r.getValue() - inv.getOrDefault(r.getKey(), 0); if (need > 0) fetch.put(r.getKey(), need); }
                pl.missing().forEach((k, v) -> fetch.merge(k, v, Integer::sum));
                for (var e : fetch.entrySet()) {
                    // Ligt er in één kist te weinig, dan de rest uit de volgende (gezien: 65 van 80 cobblestone, toch craften).
                    String it = e.getKey().replace("minecraft:", "");
                    int left = e.getValue();
                    var srcs = new ArrayList<>(sources(c, e.getKey(), reach));
                    if (single != null) { final var sp = single; srcs.sort(Comparator.comparingInt(s -> s.getKey().equals(sp) ? 0 : 1)); }
                    // Eén kist (of shulker) waar genoeg in zit en die niet veel verder is: die eerst (niet 1 plank uit 4 kisten).
                    if (!srcs.isEmpty() && single == null) {
                        double near = Math.sqrt(srcs.getFirst().getKey().distSqr(c.player.blockPosition()));
                        for (int i = 0; i < srcs.size(); i++) if (srcs.get(i).getValue() >= left && Math.sqrt(srcs.get(i).getKey().distSqr(c.player.blockPosition())) <= near + 16) { srcs.addFirst(srcs.remove(i)); break; }
                    }
                    for (var src : srcs) {
                        if (left <= 0) break;
                        int take = Math.min(left, src.getValue());
                        var at = src.getKey();
                        if (src.shulker()) tasks.add(Skills.fromShulker(at, e.getKey(), take));
                        else tasks.add(new Skills.Chest(at, true, Skills.item(it), take, "Haal " + take + "x " + it + " uit een kist").strict());
                        left -= take;
                    }
                    if (left > 0) {
                        // Zelf halen (hout hakken, steen): als dat mag, of binnen je MiniHUD-box (timon 23-12).
                        var box = dim.equals("minecraft:overworld") ? ClientMods.minihudBoxes().stream().findFirst().orElse(null) : null;
                        Skills.Task get = AiSpeler.digAllowed() || box != null || Resources.own(e.getKey()) ? Resources.obtain(e.getKey(), left, baseSpots(), AiSpeler.digAllowed() ? null : box) : null;
                        if (get != null) {
                            say.accept("Ik mis " + left + "x " + it + "; dat haal ik zelf" + (AiSpeler.digAllowed() ? "" : Resources.own(e.getKey()) ? " (ver van je base)" : " in je MiniHUD-box (" + box.text() + ")") + ".");
                            Log.d("MAAK", "zelf halen: " + left + "x " + it + (box != null && !AiSpeler.digAllowed() && !Resources.own(e.getKey()) ? " in box " + box.text() : ""));
                            tasks.add(get);
                        } else lacking.add(left + "x " + it);
                    }
                }
                if (!lacking.isEmpty()) {
                    // Niet pauzeren: als mislukte stap melden, dan gaat het plan door (en slaat deze stap over).
                    yield Skills.failing("Om " + mk.aantal() + "x " + mk.item() + " te craften mis ik " + String.join(", ", lacking) + ", en ik ken geen kist waar dat in zit.");
                }
                // Niets te craften (clay_ball, sand): met ophalen of zelf halen is het klaar.
                if (pl.steps().isEmpty() && !tasks.isEmpty()) yield tasks.size() == 1 ? tasks.get(0) : new Skills.Seq(tasks);
                tasks.add(new Skills.Later(mk.titel(), () -> Skills.craft(c, id, mk.aantal())));
                // Na het craften nakijken of ze er echt bij zijn gekomen; zo niet, één keer de rest craften.
                int start = Skills.count(c, Skills.item(mk.item())), target = start + mk.aantal();
                tasks.add(new Skills.Later("Nakijken: " + mk.aantal() + "x " + mk.item(), () -> {
                    int have = Skills.count(c, Skills.item(mk.item()));
                    Log.d("MAAK", mk.item() + ": " + (have - start) + " van " + mk.aantal() + " erbij (nu " + have + ")");
                    if (have >= target) return new Skills.Wait(0);
                    say.accept("Ik heb er pas " + (have - start) + " van de " + mk.aantal() + " " + mk.item() + " bij; ik craft de rest nog een keer.");
                    return new Skills.Seq(List.of(Skills.craft(c, id, target - have), new Skills.Later("Nakijken", () -> {
                        int h2 = Skills.count(c, Skills.item(mk.item()));
                        return h2 >= target ? new Skills.Wait(0) : Skills.failing("Na craften heb ik er " + (h2 - start) + " van de " + mk.aantal() + " " + mk.item() + " bij.");
                    })));
                }));
                yield tasks.size() == 1 ? tasks.get(0) : new Skills.Seq(tasks);
            }
            case Plan.GebruikBlok gb -> new Skills.UseBlock(new BlockPos(gb.pos().x(), gb.pos().y(), gb.pos().z()));
            case Plan.Verplaats v -> {
                activeTarget = v.kist().strip().toLowerCase(java.util.Locale.ROOT);
                String id = "minecraft:" + v.item(); var from = new BlockPos(v.van().x(), v.van().y(), v.van().z());
                say.accept("Ik haal " + v.aantal() + " " + v.item().replace('_', ' ') + " uit de kist op " + from.toShortString() + " en leg ze in kist \"" + v.kist() + "\".");
                yield new Skills.Seq(List.of(
                    new Skills.Chest(from, true, x0 -> itemId(x0).equals(id), v.aantal(), v.aantal() + "x " + v.item() + " uit de kist halen").strict(),
                    new Skills.Later("in kist " + v.kist(), () -> {
                        var want = new LinkedHashMap<String, Integer>(); want.put(id, Math.max(1, Skills.count(Minecraft.getInstance(), x0 -> itemId(x0).equals(id))));
                        var g = withStore(Minecraft.getInstance(), new Gather("verplaats " + v.kist(), want, memory, homeDim(Minecraft.getInstance()), say, false, v.kist(), v.kist()));
                        g.fresh = true; g.noRecount = true; return g;
                    })));
            }
            case Plan.Farm f -> {
                memory.target(f.kist()); activeTarget = f.kist().strip().toLowerCase(java.util.Locale.ROOT);
                say.accept("Ik farm " + f.total() + " " + f.item().replace('_', ' ') + ", vers uit de wereld, los in kisten \"" + f.kist() + "\" (een dubbele kist per ronde).");
                // Cobbled deepslate: per chunk uitmijnen (timon 26-12), anders rondes van een lijst.
                yield f.item().equals("cobbled_deepslate") ? new Quarry(this, "minecraft:cobbled_deepslate", f.total(), f.kist()) : new FarmLoop(c, f);
            }
            case Plan.Lijst l -> {
                memory.target(l.kist()); activeTarget = l.kist().strip().toLowerCase(java.util.Locale.ROOT);
                var want = new LinkedHashMap<String, Integer>();
                l.items().forEach((k, v) -> want.put("minecraft:" + k, v));
                say.accept("Lijst: " + want.size() + " soorten" + (l.vers() ? ", alles vers uit de wereld (niets uit je voorraad)" : "") + (l.los() ? ", los in de kist \"" : ", in shulkers in de kist \"") + l.kist() + "\".");
                var g = l.los() ? new Gather("lijst " + l.kist(), want, memory, homeDim(c), say, false, l.kist(), l.kist()) : new Gather("lijst " + l.kist(), want, memory, homeDim(c), say, true, "", l.kist());
                g.fresh = l.vers();
                yield withStore(c, g);
            }
            case Plan.Materialen m -> {
                if (m.kist() != null && !m.kist().isBlank()) { memory.target(m.kist()); activeTarget = m.kist().strip().toLowerCase(java.util.Locale.ROOT); }
                var list = ClientMods.litematicaMaterials(m.naam());
                if (list == null && !m.naam().isEmpty()) yield Skills.failing("Ik vind geen schematic die \"" + m.naam() + "\" heet, niet bij je Litematica-plaatsingen en niet in de map schematics. Klopt de naam? Zeg het opnieuw met de goede naam.");
                if (list == null) yield Skills.failing("Ik zie geen Litematica-schematic. Selecteer de plaatsing in Litematica (of open de materialenlijst) en zeg dan \"" + AiSpeler.prefix() + " verder\".");
                if (list.counting()) yield Skills.failing("De materialenlijst van " + list.name() + " is leeg: ik vind geen blokken in die schematic. Selecteer de goede plaatsing en zeg \"" + AiSpeler.prefix() + " verder\".");
                var items = new LinkedHashMap<String, Integer>(list.items());
                if (m.keer() > 1) items.replaceAll((k, v) -> v * m.keer());
                var real = new LinkedHashMap<String, Integer>(items); real.keySet().removeIf(Gather::notMaterial);
                int total = real.values().stream().mapToInt(Integer::intValue).sum();
                say.accept("Materialen van " + (m.keer() > 1 ? m.keer() + "x " : "") + list.name() + ": " + real.size() + " soorten, " + total + " items. Ik haal ze uit je kisten (ook uit shulkers daarin), craft, smelt of zaag wat ontbreekt en "
                    + (!m.shulkerLabel().isEmpty() ? "doe ze in je " + (m.shulkers() ? "shulkers" : "kisten") + " met label \"" + m.shulkerLabel() + "\" (vol = de volgende)."
                       : m.shulkers() ? "doe ze in shulkerboxen die ik hier in de buurt neerzet (vol = de volgende)." : "zet elk item in een eigen kist hier in de buurt.")
                    + (m.kist().isEmpty() ? "" : " Daarna leg ik de gevulde shulkers in de kist \"" + m.kist() + "\"."));
                yield withStore(c, new Gather(m.keer() > 1 ? m.keer() + "x " + list.name() : list.name(), items, memory, homeDim(c), say, m.shulkers(), m.shulkerLabel(), m.kist()));
            }
            case Plan.Wegleggen w -> {
                if (w.kist() != null && !w.kist().isBlank()) memory.target(w.kist());
                var want = new LinkedHashMap<String, Integer>();
                w.items().forEach((k, v) -> want.merge(k.contains(":") ? k : "minecraft:" + k, v, Integer::sum));
                say.accept("Nu leg ik " + String.join(", ", w.items().entrySet().stream().map(e -> e.getValue() + "x " + e.getKey()).toList()) + " in "
                    + (w.label().isEmpty() ? "shulkerboxen hier in de buurt" : (w.shulkers() ? "shulker " : "kist ") + w.label()) + ".");
                yield withStore(c, new Gather("opdracht", want, memory, dim, say, w.shulkers(), w.label(), w.kist()));
            }
            case Plan.GebruikFarm g -> {
                var spot = memory.spot(g.naam());
                if (spot == null || !spot.dim().equals(dim)) yield Skills.failing("Ik ken geen farm \"" + g.naam() + "\" in deze dimensie. Ga er staan en zeg \"" + AiSpeler.prefix() + " onthoud " + g.naam() + "\".");
                yield new Skills.Seq(List.of(new Skills.Go(BlockPos.containing(spot.x(), spot.y(), spot.z()), g.naam()), new Skills.Assume(spot), new Skills.UseSpot(spot, g.naam(), g.minuten() * 60)));
            }
            case Plan.Verwerk v when (geenSmelter || smelterUit) && Plan.SMELT.containsKey(v.item().replace("minecraft:", "")) -> build(c, new Plan.Maak(Plan.SMELT.get(v.item().replace("minecraft:", "")), v.aantal()));
            case Plan.Verwerk v -> {
                var link = Machines.forItem(memory.machines(), dim, v.item());
                // Kent geen machine dit recept, dan eerst jouw kisten met label "smelter invoer"/"smelter uitvoer" (de dichtstbijzijnde).
                String vid = v.item().contains(":") ? v.item() : "minecraft:" + v.item();
                if (link == null || !link.recepten().containsKey(vid)) {
                    var me = c.player.blockPosition(); double bd = 256.0 * 256;
                    for (var mm : memory.labelledMachines(dim)) {
                        var in = new BlockPos(mm[0], mm[1], mm[2]);
                        if (in.distSqr(me) >= bd) continue;
                        bd = in.distSqr(me);
                        link = new Machines.Link(dim, mm[0], mm[1], mm[2], mm[3], mm[4], mm[5], Memory.machineName(memory.label(dim, mm[0], mm[1], mm[2])), Map.of(), 0, 0);
                    }
                }
                if (link == null) yield Skills.failing("Ik ken nog geen machine voor " + v.item() + ". Stop het een keer zelf in de invoerkist en haal het resultaat uit de uitvoerkist, dan leg ik het verband.");
                String id = "minecraft:" + v.item();
                String product = link.recepten().get(id);
                if (product == null && Plan.SMELT.containsKey(v.item().replace("minecraft:", ""))) product = "minecraft:" + Plan.SMELT.get(v.item().replace("minecraft:", ""));
                var products = product != null ? Set.of(product) : new HashSet<>(link.recepten().values());
                int wait = Math.max(10, Math.min(120, (int) (v.aantal() * 1.5)));
                say.accept("Ik gebruik " + link.soort() + " (" + link.text() + ").");
                // Eerst ophalen wat ik niet bij me heb ("smelt 16 sand" haalde geen zand en meldde toch "Klaar").
                var vt = new ArrayList<Skills.Task>();
                int vleft = v.aantal() - Skills.count(c, s -> itemId(s).equals(id));
                for (var src : vleft > 0 ? sources(c, id, 256) : List.<Source>of()) {
                    if (vleft <= 0) break;
                    int take = Math.min(vleft, src.getValue());
                    vt.add(src.shulker() ? Skills.fromShulker(src.getKey(), id, take) : new Skills.Chest(src.getKey(), true, s -> itemId(s).equals(id), take, "Haal " + take + "x " + v.item() + " uit een kist").strict());
                    vleft -= take;
                }
                if (vleft > 0) yield Skills.failing("Om " + v.aantal() + "x " + v.item() + " te smelten mis ik er " + vleft + ", en ik ken geen kist waar het in ligt.");
                String outName = products.isEmpty() ? "het resultaat" : String.join(", ", products.stream().map(x -> x.replace("minecraft:", "")).toList());
                if (product != null) {
                    // Zoals bij schematics: erin, wachten tot het eruit komt (bijvullen als het tegenvalt), ophalen.
                    var rec = new Crafting.Recipe(product, 1, 1, 1, List.of(List.of(id)), Recipes.SMELT);
                    vt.add(new Stations.MachineSmelt(new Crafting.Step(rec, v.aantal(), List.of(id)), new Stations.Machine(new BlockPos(link.ix(), link.iy(), link.iz()), new BlockPos(link.ox(), link.oy(), link.oz()), link.soort(), link.soort())));
                    yield new Skills.Seq(vt);
                }
                vt.add(new Skills.Chest(new BlockPos(link.ix(), link.iy(), link.iz()), false, s -> itemId(s).equals(id), v.aantal(), "In de invoer: " + v.aantal() + "x " + v.item()).strict());
                vt.add(new Skills.Wait(wait));
                vt.add(products.isEmpty() ? new Skills.Chest(new BlockPos(link.ox(), link.oy(), link.oz()), true, s -> !s.isEmpty(), v.aantal(), "Uit de uitvoer: " + outName).strict()
                    : new Skills.Chest(new BlockPos(link.ox(), link.oy(), link.oz()), true, s -> products.contains(itemId(s)), v.aantal(), "Uit de uitvoer: " + outName).strict());
                yield new Skills.Seq(vt);
            }
            case Plan.Repareer r when r.diamonds() -> new Opknappen(this);
            case Plan.Repareer r -> new MendTools(this, true);
            case Plan.MendingOp m -> new MendTools(this, false);
            case Plan.Uitrusting u -> new GearSet(this, new Plan.GearSet(1, true, true, false, false, true));
            case Plan.EigenGear eg when eg.uit() != null -> {
                var kist = new BlockPos(eg.uit().x(), eg.uit().y(), eg.uit().z()); var known = memory == null ? null : memory.chestAt(dim, kist.getX(), kist.getY(), kist.getZ());
                if (known == null || !memory.mayTake(known)) yield Skills.failing("Uit die kist pak ik niets: die ken ik niet of mag ik niet aanraken.");
                yield new Skills.Seq(List.of(new Skills.Go(kist, "de kist met mijn gear"), new Skills.Chest(kist, true, gs -> gs.isDamageableItem() && Owned.terug(gs), 1, "Eigen gear terugpakken").eigen().strict()));
            }
            case Plan.EigenGear eg -> new Skills.Later(eg.titel(), () -> {
                var mc = Minecraft.getInstance(); if (memory == null) return Skills.failing("Ik heb hier nog geen geheugen.");
                var own = Owned.gear(mc); memory.ownGear(Owned.player(mc), Owned.merge(own, memory.ownGear(Owned.player(mc))));
                say.accept(own.isEmpty() ? "Ik heb geen diamond gear bij me." : "Onthouden: deze " + own.values().stream().mapToInt(x -> x).sum() + " stukken diamond gear zijn van mij. Ik tel ze mee in een volgende opdracht."); return new Skills.Wait(0);
            });
            case Plan.EigenOpslag eo -> new OwnStore(this, eo.aantal(), eo.kijk(), eo.plek() == null ? null : new BlockPos(eo.plek().x(), eo.plek().y(), eo.plek().z()));
            case Plan.Netherite u -> new Gear.Netherite(this);
            case Plan.Mijn mj -> { var t = mineTask(mj.item(), mj.aantal()); yield t != null ? t : Skills.failing("Ores minen kan alleen in de overworld."); }
            case Plan.GearSet gs when gs.stuk() != null && gs.wens() != null && !gs.extra() -> new NieuwePick(this, gs);
            case Plan.GearSet gs -> new GearSet(this, gs);
            case Plan.Boeken bk -> new Gear.Books(this, bk.alleenOpZetten());
            case Plan.Verkoop vk -> new Stations.Sell(vk.item(), vk.emeralds(), placeLike("villager", "librarian", "trading", "handel"));
            case Plan.Koop kp when kp.level() <= 0 -> Stations.Trade.item(kp.enchant(), kp.aantal(), placeLike("villager", "librarian", "trading", "handel"));
            case Plan.Koop kp -> new Stations.Trade("minecraft:" + kp.enchant(), kp.level(), kp.aantal(), placeLike("villager", "librarian", "trading", "handel"));
            case Plan.Gang g -> new Resources.TunnelTo(new BlockPos(g.x(), g.y(), g.z()));
            case Plan.Opruimen o -> storeTask(c);
            // Eerst naar base1: van ver weg ziet hij daar geen shulkers of vlakke grond (gezien 25-12 vanaf de xp farm: "0 shulkers").
            case Plan.BaseOpruimen o when home() != null && c.player.blockPosition().distSqr(home()) > 48 * 48 ->
                new Skills.Seq(List.of(Skills.travel(c, home(), "je base"), new Skills.Later("Base opruimen", () -> tidyBase(Minecraft.getInstance(), o.ids()))));
            case Plan.BaseOpruimen o -> tidyBase(c, o.ids());
            case Plan.TestOpruimen o -> tidyTests(c);
            case Plan.KistenOpruimen o -> new OwnChests.Sweep(dim, q -> label(c, q).equals("opslag") && !memory.forbidden(dim, q.getX(), q.getY(), q.getZ()), what -> storeIn(c, what, () -> null), say, home());
            case Plan.Terughalen t -> { var at = new BlockPos(t.plek().x(), t.plek().y(), t.plek().z());
                // Ze vallen: niet zoeken waar ik doodging maar op de grond eronder (30-12: 30 blokken te hoog gezocht, 5 minuten later waren ze weg).
                var steps = new ArrayList<Skills.Task>(); steps.add(new Skills.Optional(Skills.travel(c, Raap.onder(c, at).above(), "naar mijn spullen"), "Naar mijn spullen"));
                steps.add(new Raap(at));
                steps.add(new Skills.Optional(new Gear.Wear(), "Armor aantrekken")); // daarna meteen weer aan (27-12: het model maakte "druk op 1, 2, 3, 4")
                yield new Skills.Seq(steps); }
            case Plan.Aantrekken a -> new Gear.Wear();
            case Plan.Wacht w -> new Skills.Wait(w.seconden());
            case Plan.Toets t -> new Skills.Press(t.toets());
            case Plan.Beweeg m -> m.vliegen() ? new Skills.Fly(m.oost(), dry(c, m.oost(), m.omhoog(), m.zuid()), m.zuid(), m.titel())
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

    /** "vlieg 6 omlaag" boven een rivier: stoppen boven het water (gezien: hij vloog erin en botste 5 keer). */
    private static int dry(Minecraft c, int oost, int omhoog, int zuid) {
        if (omhoog >= 0) return omhoog;
        var me = c.player.blockPosition();
        for (int dy = 0; dy > omhoog; dy--) if (!c.level.getFluidState(me.offset(oost, dy - 1, zuid)).isEmpty() && c.level.getFluidState(me.offset(oost, dy, zuid)).isEmpty()) {
            Log.d("VLIEGEN", "vloeistof onder mij: ik ga " + -dy + " omlaag in plaats van " + -omhoog); return dy;
        }
        return omhoog;
    }
    static String itemId(net.minecraft.world.item.ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).toString(); }
    static boolean container(Minecraft c) {
        return c.gui.screen() instanceof AbstractContainerScreen<?> s && !(s.getMenu() instanceof InventoryMenu);
    }
}
