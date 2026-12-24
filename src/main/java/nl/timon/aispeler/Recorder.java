package nl.timon.aispeler;

import com.google.gson.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import java.nio.file.Path;
import java.util.*;

/** Neemt op de achtergrond op wat de speler doet. Alleen lezen: de opname stuurt nooit iets naar de server.
 * Zie docs/OPNAMEFORMAAT.md voor de regels in de bestanden. */
public final class Recorder {
    static final int VERSION = 1, RADIUS = 4, CUBE_EVERY = 5, STATUS_EVERY = 20;
    private static final Gson JSON = new GsonBuilder().disableHtmlEscaping().serializeSpecialFloatingPointValues().create();
    private static Recorder active;

    private final Sink sink;
    private final Labeler labeler = new Labeler();
    private final long t0 = System.nanoTime();
    private final ArrayList<double[]> mouse = new ArrayList<>();
    private long tick;
    private double lastMx = Double.NaN, lastMy;
    private String lastTarget = "", lastScreen = "";
    private int lastInv, lastBox, lastDim;
    private Labeler.Act lastAct;
    private long labelStart;
    private static final class Pending {
        final BlockPos pos, other; final String before, otherBefore, item; int due;
        Pending(BlockPos pos, String before, BlockPos other, String otherBefore, String item, int due) {
            this.pos = pos; this.before = before; this.other = other; this.otherBefore = otherBefore; this.item = item; this.due = due;
        }
    }
    private final ArrayDeque<Pending> pending = new ArrayDeque<>();
    private final Map<String, Long> counts = new TreeMap<>();
    /** Wordt door de AI gezet terwijl hij zelf speelt, zodat die ticks niet als jouw speelstijl tellen. */
    static volatile boolean botActive;

    private Recorder(Sink sink) { this.sink = sink; }

    static boolean recording() { return active != null; }
    static Recorder current() { return active; }
    Path dir() { return sink.dir(); }
    Labeler.Act label() { return labeler.current(); }
    Map<String, Long> counts() { return counts; }
    long bytes() { return sink.written(); }

    static Recorder start(Minecraft c, Path serverDir, String server, String kind, long maxBytes) throws java.io.IOException {
        stop("nieuwe sessie");
        var head = new LinkedHashMap<String, Object>();
        head.put("t", "kop"); head.put("versie", VERSION); head.put("server", server); head.put("soort", kind);
        head.put("mod", AiSpeler.VERSION); head.put("start", java.time.Instant.now().toString());
        var r = new Recorder(new Sink(serverDir, JSON.toJson(head), maxBytes));
        active = r;
        r.write(r.settings(c));
        return r;
    }
    static void stop(String why) {
        var r = active;
        if (r == null) return;
        active = null;
        r.closeLabel();
        r.write(Map.of("t", "einde", "ns", r.ns(), "reden", why));
        r.sink.close();
    }
    java.util.concurrent.CompletableFuture<Integer> discard(int minutes) { return sink.discard(minutes); }

    private long ns() { return System.nanoTime() - t0; }
    private void write(Object o) {
        if (o instanceof Map<?, ?> m && m.get("t") instanceof String t) counts.merge(t, 1L, Long::sum);
        sink.add(JSON.toJson(o));
    }

    private Map<String, Object> settings(Minecraft c) {
        var o = c.options;
        var m = new LinkedHashMap<String, Object>();
        m.put("t", "instellingen"); m.put("ns", ns());
        m.put("gevoeligheid", o.sensitivity().get()); m.put("fov", o.fov().get());
        m.put("fovEffect", o.fovEffectScale().get());
        m.put("muisXOmgekeerd", o.invertMouseX().get()); m.put("muisYOmgekeerd", o.invertMouseY().get());
        m.put("sneakWissel", o.toggleCrouch().get()); m.put("sprintWissel", o.toggleSprint().get());
        m.put("autoSprong", o.autoJump().get()); m.put("vloeiendeCamera", o.smoothCamera);
        var keys = new TreeMap<String, String>();
        for (KeyMapping k : o.keyMappings) keys.put(k.getName(), k.saveString());
        m.put("toetsen", keys);
        m.put("venster", List.of(c.getWindow().getWidth(), c.getWindow().getHeight()));
        m.put("mods", net.fabricmc.loader.api.FabricLoader.getInstance().getAllMods().stream().map(x -> x.getMetadata().getId())
            .filter(id -> !id.startsWith("fabric") && !id.equals("java") && !id.equals("minecraft") && !id.equals("mixinextras")).sorted().toList());
        m.put("modulesActief", List.copyOf(ClientMods.active()));
        return m;
    }

    // ---- haken vanuit mixins en events (spelthread) ----
    public static void mouse(double dx, double dy) {
        var r = active;
        if (r != null && r.mouse.size() < 64) r.mouse.add(new double[]{r.ns(), dx, dy});
    }
    public static void digStart(BlockPos pos, Direction face) {
        var r = active; var c = Minecraft.getInstance();
        if (r == null || c.level == null || c.player == null) return;
        r.write(Map.of("t", "slaan", "ns", r.ns(), "n", r.tick, "pos", pos(pos), "kant", face.getName(),
            "blok", block(c.level.getBlockState(pos)), "item", item(c.player.getMainHandItem()), "ai", botActive));
    }
    static void broke(BlockPos pos, BlockState state) {
        var r = active; var c = Minecraft.getInstance();
        if (c.player != null) AiSpeler.observeBreak(pos, block(state), item(c.player.getMainHandItem()));
        if (r == null || c.player == null) return;
        String id = block(state);
        r.labeler.broke(Labeler.isLog(id));
        r.write(Map.of("t", "breek", "ns", r.ns(), "n", r.tick, "pos", pos(pos), "blok", id,
            "item", item(c.player.getMainHandItem()), "ai", botActive));
    }
    public static void usedOn(InteractionHand hand, BlockHitResult hit, boolean ok) {
        AiSpeler.usedBlock(hit.getBlockPos());
        var r = active; var c = Minecraft.getInstance();
        if (c.level != null && c.player != null) AiSpeler.observeUse(c, hit.getBlockPos(), hit.getBlockPos().relative(hit.getDirection()), item(c.player.getItemInHand(hand)));
        if (r == null || c.level == null || c.player == null) return;
        BlockPos p = hit.getBlockPos(), q = p.relative(hit.getDirection());
        String held = item(c.player.getItemInHand(hand));
        r.write(Map.of("t", "gebruik", "ns", r.ns(), "n", r.tick, "pos", pos(p), "kant", hit.getDirection().getName(),
            "hand", hand.name(), "item", held, "blok", block(c.level.getBlockState(p)), "gelukt", ok, "ai", botActive));
        r.pending.add(new Pending(p, block(c.level.getBlockState(p)), q, block(c.level.getBlockState(q)), held, 3));
    }
    /** Tellers voor oorzaak en gevolg (ook zonder opname). */
    static volatile int attacks, uses;
    public static void used(InteractionHand hand, boolean ok) {
        uses++;
        var r = active; var c = Minecraft.getInstance();
        if (r == null || c.player == null) return;
        r.write(Map.of("t", "gebruik_item", "ns", r.ns(), "n", r.tick, "hand", hand.name(),
            "item", item(c.player.getItemInHand(hand)), "gelukt", ok, "ai", botActive));
    }
    public static void attacked(Entity e) {
        attacks++;
        var r = active;
        if (r == null) return;
        r.labeler.hit();
        // Alleen het soort, nooit de naam van een andere speler.
        r.write(Map.of("t", "aanval", "ns", r.ns(), "n", r.tick, "doel", BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString(),
            "pos", List.of(e.getX(), e.getY(), e.getZ()), "ai", botActive));
    }
    public static void clicked(int container, int slot, int button, String input) {
        var r = active;
        if (r == null) return;
        var c = Minecraft.getInstance();
        String item = "";
        if (c.player != null && slot >= 0 && slot < c.player.containerMenu.slots.size()) item = item(c.player.containerMenu.slots.get(slot).getItem());
        r.write(Map.of("t", "klik", "ns", r.ns(), "n", r.tick, "menu", container, "slot", slot, "knop", button, "soort", input, "item", item, "ai", botActive));
    }
    static void command(String text, String source) {
        var r = active;
        if (r != null) r.write(Map.of("t", "opdracht", "ns", r.ns(), "n", r.tick, "tekst", text, "via", source));
    }
    static void event(String type, Map<String, Object> data) {
        var r = active;
        if (r == null) return;
        var m = new LinkedHashMap<String, Object>(); m.put("t", type); m.put("ns", r.ns()); m.put("n", r.tick); m.putAll(data);
        r.write(m);
    }

    // ---- ruwe invoer, commando's en modules ----
    private record Input(long tick, String how) {}
    private Input lastInput = new Input(-1000, "");
    private Set<String> modules = Set.of();
    private boolean moduleFlight;

    private static boolean typing(Minecraft c) {
        var s = c.gui.screen();
        return s instanceof net.minecraft.client.gui.screens.ChatScreen
            || s instanceof net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen
            || s instanceof net.minecraft.client.gui.screens.inventory.BookEditScreen;
    }
    private static String screenName(Minecraft c) {
        var s = c.gui.screen();
        return s == null ? "" : s.getClass().getName().replace("net.minecraft.client.gui.screens.", "");
    }
    public static void rawKey(int key, int action, int mods) {
        var r = active; var c = Minecraft.getInstance();
        if (action == 2 || typing(c)) return; // 2 = herhalen bij vasthouden
        String name = com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD.getOrCreate(key).getName();
        if (action == 1 && screenName(c).isEmpty()) { lastKey = name.replace("key.keyboard.", ""); lastKeyAt = System.currentTimeMillis(); }
        if (r == null) {
            if (action == 1) {
                var functions = keyFunctions(c, name);
                for (var f : functions) if (!f.get("mod").equals("minecraft")) modAction(f.get("mod"), "toets " + name.replace("key.keyboard.", "").toUpperCase(Locale.ROOT) + " → " + f.get("label") + where(c));
                watchInput = new Input(0, (screenName(c).isEmpty() ? "sneltoets " : "toets ") + name.replace("key.keyboard.", "").toUpperCase(Locale.ROOT)
                    + (functions.isEmpty() ? "" : " (" + functions.get(0).get("label") + ")"));
                watchInputAt = System.currentTimeMillis();
            }
            return;
        }
        String screen = screenName(c);
        var m = new LinkedHashMap<String, Object>();
        m.put("t", "toets"); m.put("ns", r.ns()); m.put("n", r.tick); m.put("toets", name); m.put("code", key);
        m.put("actie", action == 1 ? "in" : "uit"); m.put("mods", mods); m.put("scherm", screen); m.put("ai", botActive);
        var functions = action == 1 ? keyFunctions(c, name) : List.<Map<String, String>>of();
        if (!functions.isEmpty()) m.put("functies", functions);
        r.write(m);
        if (action == 1) {
            String what = functions.isEmpty() ? name : name + " (" + functions.get(0).get("mod") + ": " + functions.get(0).get("label") + ")";
            r.lastInput = new Input(r.tick, screen.isEmpty() ? "sneltoets " + what : "toets " + what + " in " + screen);
            for (var f : functions) if (!f.get("mod").equals("minecraft")) modAction(f.get("mod"), "toets " + name.replace("key.keyboard.", "").toUpperCase(Locale.ROOT) + " → " + f.get("label") + where(c));
        }
    }
    /** " in <scherm>" als er een menu open is, zodat je ziet in welk menu een toets die functie heeft. */
    private static String where(Minecraft c) {
        var s = c.gui.screen();
        return s == null ? "" : " (in " + s.getClass().getSimpleName() + ")";
    }
    static volatile String lastKey = ""; static volatile long lastKeyAt;
    /** Een vliegmodule ging aan of uit: kwam dat vlak na een toets, dan is dat jouw vliegtoets (die gebruikt de AI ook). */
    static void flightChanged(Set<String> before, Set<String> now) {
        if (ClientMods.flying(before) != ClientMods.flying(now) && System.currentTimeMillis() - lastKeyAt < 700 && !lastKey.isEmpty())
            ClientMods.learnedFlightKey = lastKey;
    }
    /** De toetsfuncties die op deze toets echt reageren, met de mod waar ze bij horen. Veel mods delen toetsen, dus:
     * debugfuncties (F3 + toets) alleen als F3 vastzit, en zonder open menu geen modfunctie die op een gewone
     * speltoets van Minecraft zit (zoals Shift voor "Transfer on Hover", dat alleen in een inventaris werkt).
     * In een menu juist geen speltoetsen. */
    static List<Map<String, String>> keyFunctions(Minecraft c, String keyName) {
        var all = new ArrayList<String[]>();
        try {
            for (KeyMapping k : c.options.keyMappings) {
                if (!k.saveString().equals(keyName)) continue;
                String ns = null;
                try { ns = k.getCategory().id().getNamespace(); } catch (RuntimeException e) { }
                String label;
                try { label = net.minecraft.network.chat.Component.translatable(k.getName()).getString(); } catch (RuntimeException e) { label = k.getName(); }
                all.add(new String[] { k.getName(), label, ClientMods.keyOwner(k.getName(), ns) });
            }
        } catch (RuntimeException e) { }
        boolean f3 = false;
        try { f3 = com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_F3); } catch (RuntimeException | LinkageError e) { }
        var out = new ArrayList<Map<String, String>>();
        var s = c.gui.screen();
        String owner = s == null ? null : ClientMods.owner(s.getClass());
        for (String[] f : ClientMods.inMenu(ClientMods.reacting(all, s != null, f3), owner)) out.add(Map.of("naam", f[0], "label", f[1], "mod", f[2]));
        return out;
    }
    public static void rawButton(int button, int action, int mods) {
        var r = active; var c = Minecraft.getInstance();
        if (r == null) {
            Map<String, String> w = action == 1 ? widgetAt(c) : null;
            if (w != null && !w.get("mod").equals("minecraft") && !w.get("mod").equals("?"))
                modAction(w.get("mod"), "klik op " + (w.get("tekst").isEmpty() ? w.get("soort") : "\"" + w.get("tekst") + "\""));
            if (action == 1 && !screenName(c).isEmpty()) { watchInput = new Input(0, w != null && !w.get("tekst").isEmpty() ? "klik op \"" + w.get("tekst") + "\"" : "klik in " + screenName(c)); watchInputAt = System.currentTimeMillis(); }
            return;
        }
        String screen = screenName(c);
        var m = new LinkedHashMap<String, Object>();
        m.put("t", "muisknop"); m.put("ns", r.ns()); m.put("n", r.tick); m.put("knop", button); m.put("actie", action == 1 ? "in" : "uit");
        m.put("mods", mods); m.put("scherm", screen); m.put("cursor", List.of(c.mouseHandler.xpos(), c.mouseHandler.ypos())); m.put("ai", botActive);
        Map<String, String> widget = action == 1 ? widgetAt(c) : null;
        if (widget != null) m.put("element", widget);
        r.write(m);
        if (action == 1 && !screen.isEmpty()) r.lastInput = new Input(r.tick, widget != null && !widget.get("tekst").isEmpty()
            ? "klik op \"" + widget.get("tekst") + "\" in " + screen : "klik in " + screen);
        if (widget != null && !widget.get("mod").equals("minecraft") && !widget.get("mod").equals("?"))
            modAction(widget.get("mod"), "klik op " + (widget.get("tekst").isEmpty() ? widget.get("soort") : "\"" + widget.get("tekst") + "\""));
    }
    /** Het element (knop, schuif, lijst) onder de muis in een geopend scherm, van Minecraft of van een mod. */
    private static Map<String, String> widgetAt(Minecraft c) {
        var s = c.gui.screen();
        if (s == null) return null;
        try {
            var w = c.getWindow();
            double x = c.mouseHandler.xpos() * w.getGuiScaledWidth() / Math.max(1, w.getScreenWidth());
            double y = c.mouseHandler.ypos() * w.getGuiScaledHeight() / Math.max(1, w.getScreenHeight());
            var child = s.getChildAt(x, y).orElse(null);
            if (child == null) return null;
            String text = child instanceof net.minecraft.client.gui.components.AbstractWidget aw ? aw.getMessage().getString().strip() : "";
            if (text.length() > 60) text = text.substring(0, 60);
            return Map.of("soort", child.getClass().getSimpleName(), "tekst", text, "mod", ClientMods.owner(child.getClass()));
        } catch (RuntimeException | LinkageError e) { return null; }
    }
    /** Alleen je eigen commando's: "/"-commando's zonder argumenten (die kunnen privéberichten bevatten),
     * client-commando's zoals ".toggle flight" volledig. Gewone chat nooit. */
    public static void chatInput(String text) {
        var r = active;
        if (r == null || text == null) return;
        String t = text.strip();
        String rec;
        if (ClientMods.clientCommand(t)) rec = t.length() > 100 ? t.substring(0, 100) : t;
        else if (t.startsWith("/")) rec = t.split("\\s+", 2)[0];
        else return;
        r.write(Map.of("t", "commando", "ns", r.ns(), "n", r.tick, "tekst", rec));
        if (ClientMods.clientCommand(t)) modAction(t.startsWith(".") ? "meteor-client" : "client", "commando " + rec);
        r.lastInput = new Input(r.tick, "commando " + rec);
    }
    private void modules() {
        var now = ClientMods.active();
        if (now.equals(modules)) return;
        String how = tick - lastInput.tick() <= 20 ? lastInput.how() : "onbekend (zelf of door de mod)";
        for (String m : now) if (!modules.contains(m)) { write(Map.of("t", "module", "ns", ns(), "n", tick, "naam", m, "aan", true, "hoe", how, "ai", botActive)); modAction("meteor-client", m + " aan (" + how + ")"); }
        for (String m : modules) if (!now.contains(m)) { write(Map.of("t", "module", "ns", ns(), "n", tick, "naam", m, "aan", false, "hoe", how, "ai", botActive)); modAction("meteor-client", m + " uit (" + how + ")"); }
        flightChanged(modules, now);
        modules = now;
        moduleFlight = ClientMods.flying(now);
    }
    Set<String> activeModules() { return modules; }

    // ---- recente acties met mods, voor de webinterface ----
    record ModAction(long tijd, String mod, String tekst) {}
    /** Ook zonder opname bijgehouden, zodat de webinterface altijd laat zien wat je met mods doet. */
    private static final ArrayDeque<ModAction> modActions = new ArrayDeque<>();
    static void modAction(String mod, String text) {
        synchronized (modActions) {
            modActions.addLast(new ModAction(System.currentTimeMillis(), mod, text));
            while (modActions.size() > 30) modActions.removeFirst();
        }
    }
    static List<ModAction> modActions() { synchronized (modActions) { return List.copyOf(modActions); } }

    // ---- zonder opname: modules en schermen van mods toch bijhouden voor de webinterface ----
    private static Input watchInput = new Input(0, "");
    private static long watchInputAt;
    private static Set<String> watchModules = null;
    private static String watchScreen = "";
    private static int watchTick;
    static void watch(Minecraft c) {
        if (++watchTick % 5 == 0) {
            var now = ClientMods.active();
            if (watchModules != null && !now.equals(watchModules)) {
                String how = System.currentTimeMillis() - watchInputAt < 1500 ? watchInput.how() : "zelf of door de mod";
                for (String m : now) if (!watchModules.contains(m)) modAction("meteor-client", m + " aan (" + how + ")");
                for (String m : watchModules) if (!now.contains(m)) modAction("meteor-client", m + " uit (" + how + ")");
                flightChanged(watchModules, now);
            }
            watchModules = now;
        }
        var s = c.gui.screen();
        String name = s == null ? "" : s.getClass().getName();
        if (!name.equals(watchScreen)) {
            watchScreen = name;
            if (s != null) { String mod = ClientMods.owner(s.getClass()); if (!mod.equals("minecraft")) modAction(mod, "scherm " + s.getClass().getSimpleName() + " geopend"); }
        }
    }

    // ---- instellingen van andere mods ----
    private Map<String, Long> configFiles;
    /** Ziet welke instellingenbestanden in de configmap veranderen, zodat ook een wijziging in de instellingen van een
     * willekeurige mod (Litematica, MiniHUD, Meteor, ...) in de opname staat, met hoe je dat waarschijnlijk deed.
     * Alleen bestandsnamen, nooit de inhoud. */
    private void configChanges() {
        Path root;
        try { root = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir(); } catch (RuntimeException | LinkageError e) { return; }
        var now = scanConfig(root);
        if (now == null) return;
        if (configFiles != null) {
            String how = tick - lastInput.tick() <= 200 ? lastInput.how() : "onbekend (zelf of door de mod)";
            for (var e : now.entrySet()) {
                Long before = configFiles.get(e.getKey());
                if (before == null || !before.equals(e.getValue()))
                    write(Map.of("t", "modinstelling", "ns", ns(), "n", tick, "bestand", e.getKey(), "mod", ClientMods.configOwner(e.getKey()),
                        "nieuw", before == null, "hoe", how, "ai", botActive));
                if (before == null || !before.equals(e.getValue())) modAction(ClientMods.configOwner(e.getKey()), "instellingen opgeslagen (" + e.getKey() + ")");
            }
        }
        configFiles = now;
    }
    static Map<String, Long> scanConfig(Path root) {
        var out = new HashMap<String, Long>();
        try (var files = java.nio.file.Files.walk(root, 3)) {
            for (var it = files.iterator(); it.hasNext() && out.size() < 3000; ) {
                Path f = it.next();
                String rel = root.relativize(f).toString().replace('\\', '/');
                if (rel.startsWith("timon-aispeler") || !java.nio.file.Files.isRegularFile(f)) continue;
                out.put(rel, java.nio.file.Files.getLastModifiedTime(f).toMillis());
            }
        } catch (java.io.IOException | java.io.UncheckedIOException | SecurityException e) { return null; }
        return out;
    }

    // ---- per tick ----
    void tick(Minecraft c) {
        var p = c.player; var level = c.level;
        if (p == null || level == null) return;
        tick++;
        var o = c.options;
        int keys = bit(o.keyUp, 0) | bit(o.keyDown, 1) | bit(o.keyLeft, 2) | bit(o.keyRight, 3) | bit(o.keyJump, 4)
            | bit(o.keyShift, 5) | bit(o.keySprint, 6) | bit(o.keyAttack, 7) | bit(o.keyUse, 8) | bit(o.keyPickItem, 9)
            | bit(o.keyDrop, 10) | bit(o.keySwapOffhand, 11) | bit(o.keyInventory, 12);
        double mx = c.mouseHandler.xpos(), my = c.mouseHandler.ypos();
        double dx = Double.isNaN(lastMx) ? 0 : mx - lastMx, dy = Double.isNaN(lastMx) ? 0 : my - lastMy;
        lastMx = mx; lastMy = my;
        Vec3 v = p.getDeltaMovement();
        int flags = (p.onGround() ? 1 : 0) | (p.isFallFlying() ? 2 : 0) | (p.getAbilities().flying ? 4 : 0) | (p.isSprinting() ? 8 : 0)
            | (p.isShiftKeyDown() ? 16 : 0) | (p.isInWater() ? 32 : 0) | (p.isInLava() ? 64 : 0) | (p.isUsingItem() ? 128 : 0)
            | (p.isSwimming() ? 256 : 0) | (c.gui.screen() != null ? 512 : 0) | (c.mouseHandler.isMouseGrabbed() ? 1024 : 0)
            | (botActive ? 2048 : 0) | (moduleFlight ? 4096 : 0);
        var m = new LinkedHashMap<String, Object>();
        m.put("t", "tik"); m.put("n", tick); m.put("ns", ns()); m.put("k", keys);
        m.put("mx", dx); m.put("my", dy);
        if (!mouse.isEmpty()) { m.put("ms", List.copyOf(mouse)); mouse.clear(); }
        m.put("yaw", p.getYRot()); m.put("pitch", p.getXRot());
        m.put("pos", List.of(p.getX(), p.getY(), p.getZ()));
        m.put("v", List.of(v.x, v.y, v.z));
        m.put("slot", p.getInventory().getSelectedSlot()); m.put("f", flags);
        String target = target(c);
        if (!target.equals(lastTarget)) { m.put("doel", target); lastTarget = target; }
        write(m);

        if (tick % 5 == 1) modules();
        if (tick % 100 == 50) configChanges();
        int dim = level.dimension().identifier().hashCode();
        if (dim != lastDim) { if (lastDim != 0) event("dimensie", Map.of("naar", level.dimension().identifier().toString())); lastDim = dim; }
        if (tick % CUBE_EVERY == 0) cube(c);
        if (tick % STATUS_EVERY == 0) status(c);
        inventory(c);
        screen(c);
        placements(c);
        var stack = p.getUseItem();
        boolean eating = p.isUsingItem() && stack.has(net.minecraft.core.component.DataComponents.FOOD);
        boolean box = c.gui.screen() instanceof AbstractContainerScreen<?> s && !(s.getMenu() instanceof InventoryMenu);
        var act = labeler.update(new Labeler.Tick(p.isFallFlying(), p.getAbilities().flying || moduleFlight, box, eating, Math.hypot(v.x, v.z)));
        if (act != lastAct) {
            closeLabel();
            lastAct = act; labelStart = tick;
        }
    }
    private final Map<String, Long> labelTicks = new TreeMap<>();
    /** Ticks per activiteit in deze sessie, inclusief het lopende stuk. */
    Map<String, Long> labelTicks() {
        var m = new TreeMap<>(labelTicks);
        if (lastAct != null) m.merge(lastAct.name().toLowerCase(Locale.ROOT), tick - labelStart, Long::sum);
        return m;
    }
    long ticks() { return tick; }
    private void closeLabel() {
        if (lastAct != null && tick > labelStart) labelTicks.merge(lastAct.name().toLowerCase(Locale.ROOT), tick - labelStart, Long::sum);
        if (lastAct != null && tick > labelStart)
            write(Map.of("t", "label", "van", labelStart, "tot", tick, "activiteit", lastAct.name().toLowerCase(Locale.ROOT), "bron", "regels", "vliegend", labeler.flyingShare() >= .5));
    }
    private static int bit(KeyMapping k, int b) { return k.isDown() ? 1 << b : 0; }

    private static String target(Minecraft c) {
        HitResult h = c.hitResult;
        if (h instanceof BlockHitResult b && h.getType() == HitResult.Type.BLOCK) {
            var p = b.getBlockPos();
            return "b " + p.getX() + " " + p.getY() + " " + p.getZ() + " " + b.getDirection().getName() + " " + block(c.level.getBlockState(p));
        }
        if (h instanceof EntityHitResult e) return "e " + BuiltInRegistries.ENTITY_TYPE.getKey(e.getEntity().getType());
        return "";
    }

    private void cube(Minecraft c) {
        var feet = c.player.blockPosition();
        int side = 2 * RADIUS + 1;
        String[] ids = new String[side * side * side];
        int lava = 0, water = 0;
        var mp = new BlockPos.MutableBlockPos();
        for (int y = -RADIUS; y <= RADIUS; y++)
            for (int z = -RADIUS; z <= RADIUS; z++)
                for (int x = -RADIUS; x <= RADIUS; x++) {
                    mp.set(feet.getX() + x, feet.getY() + y, feet.getZ() + z);
                    String id = World.has(c.level, mp) ? block(c.level.getBlockState(mp)) : "?";
                    if (id.equals("minecraft:lava")) lava++;
                    else if (id.equals("minecraft:water")) water++;
                    ids[Cube.index(x, y, z, RADIUS)] = id;
                }
        var cube = Cube.encode(ids);
        write(Map.of("t", "kubus", "n", tick, "ns", ns(), "o", pos(feet), "r", RADIUS, "p", cube.palette(), "d", cube.base64(), "lava", lava, "water", water));
    }

    private void status(Minecraft c) {
        var p = c.player;
        var m = new LinkedHashMap<String, Object>();
        m.put("t", "status"); m.put("n", tick); m.put("ns", ns());
        m.put("leven", p.getHealth()); m.put("honger", p.getFoodData().getFoodLevel()); m.put("verzadiging", p.getFoodData().getSaturationLevel());
        m.put("lucht", p.getAirSupply()); m.put("xp", p.experienceLevel); m.put("pantser", p.getArmorValue());
        var chest = p.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.is(Items.ELYTRA)) m.put("elytra", chest.getMaxDamage() - chest.getDamageValue());
        m.put("vliegt", p.isFallFlying() || p.getAbilities().flying);
        m.put("vijanden", c.level.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(16)).size());
        int fall = 0;
        var mp = p.blockPosition().mutable();
        while (fall < 32 && c.level.getBlockState(mp.move(Direction.DOWN)).isAir()) fall++;
        m.put("valhoogte", fall);
        m.put("dimensie", c.level.dimension().identifier().toString());
        m.put("label", labeler.current().name().toLowerCase(Locale.ROOT));
        if (!modules.isEmpty()) m.put("modules", List.copyOf(modules));
        write(m);
    }

    private void inventory(Minecraft c) {
        var inv = c.player.getInventory();
        int h = 1;
        for (int i = 0; i < inv.getContainerSize(); i++) { var s = inv.getItem(i); h = h * 31 + (s.isEmpty() ? 0 : Objects.hash(item(s), s.getCount(), s.getDamageValue())); }
        if (h == lastInv) return;
        lastInv = h;
        var slots = new ArrayList<List<Object>>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            var s = inv.getItem(i);
            if (!s.isEmpty()) slots.add(List.of(i, item(s), s.getCount(), s.getDamageValue()));
        }
        write(Map.of("t", "inventaris", "n", tick, "ns", ns(), "slots", slots));
    }

    private void screen(Minecraft c) {
        var s = c.gui.screen();
        String name = s == null ? "" : s.getClass().getName().replace("net.minecraft.client.gui.screens.", "");
        if (!name.equals(lastScreen)) {
            lastScreen = name; lastBox = 0;
            var data = new LinkedHashMap<String, Object>();
            data.put("naam", name);
            if (s != null) {
                data.put("mod", ClientMods.owner(s.getClass()));
                if (!data.get("mod").equals("minecraft")) modAction((String) data.get("mod"), "scherm " + s.getClass().getSimpleName() + " geopend");
                try { String title = s.getTitle().getString(); data.put("titel", title.length() > 60 ? title.substring(0, 60) : title); } catch (RuntimeException e) { }
            }
            event("scherm", data);
        }
        if (s instanceof AbstractContainerScreen<?> cs && !(cs.getMenu() instanceof InventoryMenu)) {
            var menu = cs.getMenu();
            int h = 1;
            var content = new ArrayList<List<Object>>();
            for (var slot : menu.slots) {
                if (slot.container == c.player.getInventory()) continue;
                var st = slot.getItem();
                h = h * 31 + (st.isEmpty() ? 0 : Objects.hash(item(st), st.getCount()));
                if (!st.isEmpty()) content.add(List.of(slot.index, item(st), st.getCount()));
            }
            if (h != lastBox) {
                lastBox = h;
                String type;
                try { type = String.valueOf(BuiltInRegistries.MENU.getKey(menu.getType())); } catch (RuntimeException e) { type = "?"; }
                event("menu", Map.of("menu", menu.containerId, "soort", type, "inhoud", content));
            }
        }
    }

    private void placements(Minecraft c) {
        for (var it = pending.iterator(); it.hasNext(); ) {
            var pd = it.next();
            if (--pd.due > 0) continue;
            it.remove();
            String a = block(c.level.getBlockState(pd.pos)), b = block(c.level.getBlockState(pd.other));
            BlockPos at = null; String now = null;
            if (!b.equals(pd.otherBefore)) { at = pd.other; now = b; }
            else if (!a.equals(pd.before)) { at = pd.pos; now = a; }
            if (at != null && !now.equals("minecraft:air")) {
                labeler.placed();
                event("plaats", Map.of("pos", pos(at), "blok", now, "item", pd.item, "ai", botActive));
            }
        }
    }

    static List<Integer> pos(BlockPos p) { return List.of(p.getX(), p.getY(), p.getZ()); }
    static String block(BlockState s) { return BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(); }
    static String item(ItemStack s) { return s.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(s.getItem()).toString(); }
    static boolean isPlayer(Entity e) { return e instanceof Player; }
}
