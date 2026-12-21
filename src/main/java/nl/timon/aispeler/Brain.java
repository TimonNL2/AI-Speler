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

    boolean active() { return plan != null; }
    boolean paused() { return paused; }
    String status() {
        if (plan == null) return "";
        String t = !extra.isEmpty() ? extra.peek().titel() : task != null ? task.titel() : "";
        return (paused ? "gepauzeerd • " : "") + "stap " + Math.min(step + 1, plan.steps().size()) + "/" + plan.steps().size() + (t.isEmpty() ? "" : " • " + t);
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
    private void stopQuiet(Minecraft c) {
        plan = null; task = null; extra.clear(); paused = false; release();
    }
    void release() {
        var c = Minecraft.getInstance();
        hands.releaseAll(c);
        playing = false; Recorder.botActive = false;
    }

    void tick(Minecraft c, Memory m, String dimension) {
        memory = m; dim = dimension;
        if (plan == null || paused) { if (playing) release(); return; }
        var p = c.player;
        if (p == null || !p.isAlive()) { stop("Ik ben gestopt: de speler is er niet meer."); return; }
        // Veiligheid eerst.
        if (p.getHealth() <= 6) { stop("Noodstop: weinig levens (" + (int) p.getHealth() + "). Neem het over."); return; }
        if (p.isInLava() || p.isOnFire() && !p.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE)) { stop("Noodstop: vuur of lava."); return; }
        if (p.isUnderWater() && p.getAirSupply() < 90) { stop("Noodstop: bijna geen lucht meer."); return; }
        var screen = c.gui.screen();
        // Alleen zonder open menu: anders telt typen in de chat als overnemen.
        if (screen != null) hands.settle();
        if (screen == null && hands.humanInput(c)) { pause("Je nam het over, dus ik pauzeer. Zeg \"" + AiSpeler.prefix() + " verder\" om door te gaan."); return; }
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
                else { if (!s.info().isEmpty()) say.accept(s.info()); task = null; step++; }
            }
            case MISLUKT -> {
                hands.releaseAll(c);
                if (!extra.isEmpty()) { extra.pop(); if (!s.info().isEmpty()) say.accept(s.info()); }
                else pause("Dit lukte niet: " + s.info() + " Zeg \"" + AiSpeler.prefix() + " verder\" om het opnieuw te proberen, \""
                    + AiSpeler.prefix() + " overslaan\" voor de volgende stap of \"" + AiSpeler.prefix() + " stop\".");
            }
            case OPSLAG_NODIG -> storage(c);
        }
    }

    /** Inventaris vol: wegbrengen naar de kist bij "opslag" (of de dichtstbijzijnde bekende kist) en terugkeren. */
    private void storage(Minecraft c) {
        hands.releaseAll(c);
        BlockPos box = chestNear(c, "opslag");
        if (box == null) { pause("Mijn inventaris is vol. Zeg \"" + AiSpeler.prefix() + " onthoud opslag\" bij je kist en open hem een keer, dan breng ik spullen daar voortaan zelf heen."); return; }
        var back = c.player.blockPosition();
        extra.push(new Skills.Walk(back, 1, "terug naar het werk"));
        extra.push(new Skills.Chest(box, false, s -> true, Integer.MAX_VALUE, "Spullen wegbrengen"));
        say.accept("Inventaris vol. Ik breng spullen weg en kom terug.");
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
            case Plan.GaNaar g -> Skills.Fly.flying(c) || Skills.Fly.canFly(c) && c.player.blockPosition().distManhattan(new net.minecraft.core.Vec3i(g.doel().x(), g.doel().y(), g.doel().z())) > 8
                ? Skills.Fly.to(c, g.doel().x(), g.doel().y(), g.doel().z(), "Vlieg naar " + (g.plek() != null ? g.plek() : g.doel().toString()))
                : new Skills.Walk(new BlockPos(g.doel().x(), g.doel().y(), g.doel().z()), 1.5, g.plek());
            case Plan.Graaf g -> Skills.area(new BlockPos(g.van().x(), g.van().y(), g.van().z()), new BlockPos(g.tot().x(), g.tot().y(), g.tot().z()),
                g.blok().equals("alles") ? s -> !s.isAir() && s.getFluidState().isEmpty() : s -> World.id(s).equals("minecraft:" + g.blok()), g.titel());
            case Plan.Hak h -> new Skills.Chop(h.aantal(), h.straal());
            case Plan.Pak p -> {
                var box = nearest(c.player.getBlockX(), c.player.getBlockZ(), 256, "minecraft:" + p.item());
                if (box == null) { pause("Ik weet geen kist met " + p.item() + ". Open je kisten een keer, dan onthoud ik wat erin zit."); yield null; }
                yield new Skills.Chest(box, true, Skills.item(p.item()), p.aantal(), p.titel());
            }
            case Plan.Leg l -> {
                var box = l.plek() != null ? chestNear(c, l.plek()) : chestNear(c, "opslag");
                if (box == null) { pause("Ik weet geen kist om dit in te leggen. Open de kist een keer zodat ik hem ken."); yield null; }
                yield new Skills.Chest(box, false, l.item() == null ? s -> true : Skills.item(l.item()), l.item() == null ? Integer.MAX_VALUE : 2304, l.titel());
            }
            case Plan.Eet e -> new Skills.Eat();
            case Plan.Wacht w -> new Skills.Wait(w.seconden());
            case Plan.Toets t -> new Skills.Press(t.toets());
            case Plan.Beweeg m -> m.vliegen() || Skills.Fly.canFly(c) ? new Skills.Fly(m.oost(), m.omhoog(), m.zuid(), m.titel())
                : new Skills.Walk(c.player.blockPosition().offset(m.oost(), m.omhoog(), m.zuid()), 1, null);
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
