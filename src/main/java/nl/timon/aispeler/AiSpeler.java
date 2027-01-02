package nl.timon.aispeler;

import com.google.gson.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.slf4j.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Files;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;

/** Ingang van de mod: opname, geheugen, opdrachten in de chat, de virtuele handen en de lokale koppeling. */
public final class AiSpeler implements ClientModInitializer {
    static final Logger LOG = LoggerFactory.getLogger("AI-speler");
    static final String VERSION = "0.15.65.210";
    static boolean litematica, minihud;
    private static AiSpeler self;

    private Config cfg;
    private Path configDir, dataDir;
    private Brain brain;
    private final Planner planner = new Planner();
    private Bridge bridge;
    private KeyMapping recordKey, stopKey, cornerKey;
    private final ExecutorService saver = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("AiSpeler-opslaan").factory());

    // per wereld
    private Object level, player, connection;
    private String server = "", kind = "", dim = "";
    /** Waypoints uit Xaero's Minimap, en voor welke server of wereld ze gelezen worden. */
    private volatile List<Xaero.Waypoint> waypoints = List.of();
    private String xaeroHint;
    private Memory memory;
    private boolean recordWanted = true, warnedServer;
    private long tick;
    private Plan pendingPlan;
    private CompletableFuture<String> thinking;
    private String thinkingFor;
    private int retries;
    private static String lastQuestion;
    private BlockPos lastUsed;
    private int containerTicks;
    private BlockPos cornerA, cornerB;
    private final ArrayDeque<Long> scanQueue = new ArrayDeque<>();
    private final Set<Long> scanned = new HashSet<>();
    private BlockPos lastPos; private String lastDim;
    private int externalLeft;
    private final Map<String, Boolean> externalKeys = new HashMap<>();

    static boolean netheriteAllowed() { return self != null && self.cfg.netheriteLenen; }
    static boolean digAllowed() { return self != null && self.cfg.zelfGraven; }
    static String prefix() { return self == null ? "@ai" : self.cfg.voorvoegsel; }
    static void question(String q) { lastQuestion = q; }
    /** Meekijken bij klussen: elk blok dat jij breekt of neerzet (ook zonder opname). */
    static void observeBreak(BlockPos p, String block, String tool) {
        var s = self;
        if (s == null || s.brain.active()) return;
        long now = System.currentTimeMillis();
        if (s.job != null) s.job.broke(p.getX(), p.getY(), p.getZ(), block, tool, now);
        if (s.escortJob != null) s.escortJob.broke(p.getX(), p.getY(), p.getZ(), block, tool, now);
        if (s.autoJob != null) s.autoJob.broke(p.getX(), p.getY(), p.getZ(), block, tool, now);
    }
    private record Use(BlockPos a, String beforeA, BlockPos b, String beforeB, boolean fluidB, long due) {}
    private final List<Use> uses = new ArrayList<>();
    static void observeUse(Minecraft c, BlockPos a, BlockPos b, String held) {
        var s = self;
        if (s == null || s.brain.active() || s.uses.size() > 32) return;
        var sb = c.level.getBlockState(b);
        s.uses.add(new Use(a, Recorder.block(c.level.getBlockState(a)), b, Recorder.block(sb), !sb.getFluidState().isEmpty(), s.tick + 3));
    }
    private void placements(Minecraft c) {
        for (var it = uses.iterator(); it.hasNext(); ) {
            var u = it.next();
            if (u.due() > tick) continue;
            it.remove();
            String a = Recorder.block(c.level.getBlockState(u.a())), b = Recorder.block(c.level.getBlockState(u.b()));
            BlockPos at = null; String now = null; boolean fluid = false;
            if (!b.equals(u.beforeB())) { at = u.b(); now = b; fluid = u.fluidB(); }
            else if (!a.equals(u.beforeA())) { at = u.a(); now = a; }
            if (at == null) { // niets neergezet: een rechtsklik op het blok (deur, oven, knop...)
                long t = System.currentTimeMillis();
                if (job != null) job.used(u.a().getX(), u.a().getY(), u.a().getZ(), a, t);
                if (escortJob != null) escortJob.used(u.a().getX(), u.a().getY(), u.a().getZ(), a, t);
                continue;
            }
            if (now.equals("minecraft:air") || !c.level.getBlockState(at).getFluidState().isEmpty()) continue;
            // Het item waarmee je het neerzette (wandfakkel → fakkel, enz.).
            var asItem = c.level.getBlockState(at).getBlock().asItem();
            if (asItem != net.minecraft.world.item.Items.AIR) now = BuiltInRegistries.ITEM.getKey(asItem).toString();
            long t = System.currentTimeMillis();
            if (job != null) job.placed(at.getX(), at.getY(), at.getZ(), now, fluid, t);
            if (escortJob != null) escortJob.placed(at.getX(), at.getY(), at.getZ(), now, fluid, t);
            if (autoJob != null) autoJob.placed(at.getX(), at.getY(), at.getZ(), now, fluid, t);
        }
    }
    // Klus met aankondiging ("ik ga ... kijk je mee") en altijd meekijken zonder aankondiging.
    private Approach job, autoJob;
    private String lastYield = "";
    private Map<String, Integer> jobInv0 = Map.of(); private int jobXp0;
    private static Map<String, Integer> inventoryCounts(Minecraft c) {
        var m = new HashMap<String, Integer>();
        for (var s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty()) m.merge(BuiltInRegistries.ITEM.getKey(s.getItem()).toString(), s.getCount(), Integer::sum);
        return m;
    }
    /** Wat een klus opleverde: items die erbij kwamen en xp. Leeg als er niets bij kwam. */
    static String yields(Map<String, Integer> before, Map<String, Integer> after, int xp) {
        var gains = new ArrayList<Map.Entry<String, Integer>>();
        for (var e : after.entrySet()) { int g = e.getValue() - before.getOrDefault(e.getKey(), 0); if (g > 0) gains.add(Map.entry(e.getKey(), g)); }
        gains.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
        var parts = new ArrayList<String>();
        for (var e : gains.subList(0, Math.min(4, gains.size()))) parts.add(e.getValue() + "x " + e.getKey().replace("minecraft:", ""));
        if (xp >= 5) parts.add(xp + " xp");
        return String.join(", ", parts);
    }
    /** Kijkt hij nu alleen mee (aangekondigd)? Dan doet hij zelf niets tot je "klaar" zegt of een opdracht geeft. */
    private boolean watchOnly() { return escort != null || job != null && job.intent != null; }
    private void quietForWatch(Minecraft c) {
        if (brain.active() || pendingPlan != null || thinking != null || agent != null) stopAll(c, "Ik stop wat ik deed en kijk alleen mee.");
    }
    private void endWatch() {
        if (job != null && job.intent != null) finishJob(true);
        if (escort != null) { var r = escort.finish(); if (r != null) saveEscort(r); else escort = null; }
    }
    private void startJob(Minecraft c, Approach.Intent in) {
        int[] box = null;
        if (!in.selectie().isEmpty()) try { var m = context(c).area(in.selectie()); box = new int[] { Math.min(m[0].x(), m[1].x()), Math.min(m[0].y(), m[1].y()), Math.min(m[0].z(), m[1].z()),
            Math.max(m[0].x(), m[1].x()), Math.max(m[0].y(), m[1].y()), Math.max(m[0].z(), m[1].z()) }; } catch (IllegalArgumentException e) { }
        if (job != null) finishJob(false);
        job = new Approach(in, box, System.currentTimeMillis());
        jobInv0 = inventoryCounts(c); jobXp0 = c.player.totalExperience;
        autoJob = null;
        var old = memory.approach(in.soort());
        tell("Ik kijk mee hoe je " + in.klus() + (box != null ? " (in " + (in.selectie().equals("minihud") ? "de MiniHUD-box" : in.selectie().equals("litematica") ? "de Litematica-selectie" : "de markering") + ")" : "")
            + ". Ik let op waar je begint, in welke volgorde je werkt, of je vliegt en welke blokken en welk gereedschap je gebruikt"
            + (old != null ? " (dit is keer " + (old.keer() + 1) + " voor " + in.soort() + ")" : "") + ". Ik doe zelf niets tot je \"" + prefix() + " klaar\" zegt of me een opdracht geeft.");
    }
    private void finishJob(boolean say) {
        var j = job; job = null;
        if (j == null) return;
        String soort = j.classify();
        if (soort == null) { if (say) tell("Klaar met meekijken, maar ik kon niet zien wat voor klus het was. Niets opgeslagen."); return; }
        var a = j.finish(memory.approach(soort), System.currentTimeMillis());
        if (a == null || j.actions() < 3) { if (say) tell("Klaar met meekijken, maar ik zag je bijna niets doen. Niets opgeslagen."); return; }
        memory.approach(soort, a);
        // Voorgedaan: wat je deed wordt een vaardigheid die de AI zelf kan uitvoeren (en kan aanpassen aan een nieuwe plek).
        var demo = j.demo();
        var mc = Minecraft.getInstance();
        String gave = mc.player == null ? "" : yields(jobInv0, inventoryCounts(mc), mc.player.totalExperience - jobXp0);
        lastYield = gave;
        if (j.intent != null && !demo.isEmpty()) {
            String sk = Agent.skillName(j.intent.klus());
            var old = memory.skill(sk);
            memory.skill(sk, new Memory.Skill("voorgedaan door jou: " + j.intent.klus() + (gave.isEmpty() ? "" : " — levert op: " + gave) + " (" + a.text() + ")", demo.toString(), old == null ? 1 : old.gelukt() + 1, old == null ? 0 : old.mislukt(), System.currentTimeMillis()));
        }
        saveMemory(false);
        if (say) tell("Geleerd hoe jij " + soort + " doet: " + a.text() + "." + switch (soort) {
            case "water weghalen", "lava weghalen" -> " Zeg \"" + prefix() + " haal het " + soort.split(" ")[0] + " weg in de minihud box\" en ik doe het zo.";
            case "minen" -> " Bij \"" + prefix() + " mine de minihud box uit\" houd ik hier rekening mee.";
            default -> "";
        } + (lastYield.isEmpty() ? "" : " Het leverde op: " + lastYield + ".") + (j.intent != null && !j.demo().isEmpty() ? " Wat je voordeed is nu een vaardigheid (\"" + Agent.skillName(j.intent.klus()) + "\", " + j.demo().size() + " stappen); vraag me hetzelfde en ik doe het zo." : ""));
    }
    private void watchJobs(Minecraft c) {
        long now = System.currentTimeMillis();
        boolean fly = c.player.getAbilities().flying || ClientMods.flying(ClientMods.active());
        if (job != null) { job.sample(fly); if (job.idle(now)) { tell("Je deed een paar minuten niets meer, dus ik rond het meekijken af."); finishJob(true); } return; }
        if (brain.active()) { autoJob = null; return; }
        if (autoJob == null) { autoJob = new Approach(null, null, now); return; }
        autoJob.sample(fly);
        if (autoJob.idle(now) || now - autoJob.started > 30 * 60_000L) {
            var j = autoJob; autoJob = null;
            String soort = j.classify();
            if (soort == null) return;
            var old = memory.approach(soort);
            memory.approach(soort, j.finish(old, now));
            if (old == null) tell("Ik keek mee terwijl je aan het " + soort + " was en weet nu hoe jij dat aanpakt: " + memory.approach(soort).text() + ".");
        }
    }

    /** Een bord aan of op de kist (timon zet op zijn main zonder mod borden op zijn kisten): de tekst wordt het label, als de kist
     * nog gewoon "opslag" is. Een label dat jij in het menu typte, blijft. */
    static void signLabel(Minecraft c, String d, BlockPos pos) {
        var m = Memory.current; if (m == null || c.level == null) return;
        String cur = m.label(d, pos.getX(), pos.getY(), pos.getZ());
        if (cur != null && !cur.isBlank() && !cur.equals("opslag")) return;
        for (var q : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 1, 1))) {
            if (!(c.level.getBlockEntity(q) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sg)) continue;
            // Alleen een bord dat aan deze kist hangt, of er recht bovenop staat (niet het bord van de buurkist).
            var bs = c.level.getBlockState(q);
            boolean on = bs.getBlock() instanceof net.minecraft.world.level.block.WallSignBlock ? q.relative(bs.getValue(net.minecraft.world.level.block.WallSignBlock.FACING).getOpposite()).equals(pos) : q.equals(pos.above());
            if (!on) continue;
            var sb = new StringBuilder();
            for (var line : sg.getText(net.minecraft.world.level.block.entity.SignTextSlot.FRONT).getMessages(false)) { String l = line.getString().strip(); if (!l.isEmpty()) sb.append(sb.isEmpty() ? "" : " ").append(l); }
            String v = sb.toString().strip().toLowerCase(Locale.ROOT);
            if (v.isEmpty() || v.length() > 40) continue;
            m.label(d, pos.getX(), pos.getY(), pos.getZ(), v);
            Log.d("LABEL", "bord bij kist " + pos.toShortString() + ": \"" + v + "\"");
            return;
        }
    }
    /** Knop boven een kistmenu (kist, vat, shulker...): waarvoor deze kist is. Klikken wisselt opslag → invoer → uitvoer → niet aanraken. */
    private void labelButton(Minecraft c, net.minecraft.client.gui.screens.Screen screen) {
        if (!(screen instanceof AbstractContainerScreen<?> s) || s.getMenu() instanceof InventoryMenu || memory == null || lastUsed == null || c.level == null) return;
        if (!(c.level.getBlockEntity(lastUsed) instanceof Container)) return;
        var pos = lastUsed.immutable();
        String d = c.level.dimension().identifier().toString();
        int x = screen.width / 2 + 88 - 110, y = Math.max(2, Access.top(s) - 22);
        if (World.id(c.level.getBlockState(pos)).endsWith("shulker_box")) { shulkerButton(c, screen, pos, d, x, y); return; }
        var b = net.minecraft.client.gui.components.Button.builder(labelText(memory.label(d, pos.getX(), pos.getY(), pos.getZ())), btn -> {
            var list = Memory.LABELS;
            String now = memory.label(d, pos.getX(), pos.getY(), pos.getZ());
            String next = list.get((list.indexOf(now) + 1) % list.size()); // een eigen label → terug naar opslag (index -1 + 1)
            memory.label(d, pos.getX(), pos.getY(), pos.getZ(), next);
            if (labelBoxNow != null) labelBoxNow.setValue("");
            btn.setMessage(labelText(next));
            btn.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(Memory.labelUitleg(next) + ". Klik om te wisselen.")));
        }).bounds(x, y, 110, 20).build();
        b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(Memory.labelUitleg(memory.label(d, pos.getX(), pos.getY(), pos.getZ())) + ". Klik om te wisselen.")));
        net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(screen).add(b);
        // Eigen label typen ("iron storage") in een tekstvak links van de knop; Enter of erbuiten klikken bewaart.
        LabelBox[] box = new LabelBox[1];
        box[0] = new LabelBox(net.fabricmc.fabric.api.client.screen.v1.Screens.getFont(screen), x - 134, y, 130, 20, () -> {
            String v = box[0].getValue().strip().toLowerCase(Locale.ROOT);
            if (v.isEmpty()) v = "opslag";
            if (v.equals(memory.label(d, pos.getX(), pos.getY(), pos.getZ()))) return;
            memory.label(d, pos.getX(), pos.getY(), pos.getZ(), v);
            b.setMessage(labelText(v));
            b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(Memory.labelUitleg(v) + ". Klik om te wisselen.")));
            if (World.id(c.level.getBlockState(pos)).endsWith("shulker_box")) tell("Shulker gelabeld als \"" + v + "\". Het label gaat mee als je hem oppakt. Zeg bijvoorbeeld \"doe het in de shulkers met label " + v + "\".");
            else tell("Kist gelabeld als \"" + v + "\"." + (Memory.preset(v) || Memory.labelWords(v).isEmpty() ? "" : " Hier horen spullen met " + String.join(", ", Memory.labelWords(v)) + " in de naam."));
        });
        box[0].setMaxLength(40);
        box[0].setHint(Component.literal("eigen label..."));
        String cur = memory.label(d, pos.getX(), pos.getY(), pos.getZ());
        if (!Memory.preset(cur)) box[0].setValue(cur);
        box[0].setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Typ waarvoor deze kist is (bv. iron storage) en druk Enter. Leeg = opslag.")));
        net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(screen).add(box[0]);
        labelBoxNow = box[0];
    }
    /** Shulkermenu: links het ID van deze ene shulker (uniek, zelf te veranderen), rechts een knop "gebruiken" / "niet
     * aanraken". Een label voor een groep is er bij shulkers niet meer: het ID is zijn naam. */
    private void shulkerButton(Minecraft c, net.minecraft.client.gui.screens.Screen screen, BlockPos pos, String d, int x, int y) {
        java.util.function.Supplier<Shulkers.Rec> rec = () -> memory.shulkerAt(d, pos.getX(), pos.getY(), pos.getZ());
        java.util.function.Function<Boolean, Component> txt = off -> Component.literal(off ? "AI: niet aanraken" : "AI: gebruiken");
        var r0 = rec.get();
        var b = net.minecraft.client.gui.components.Button.builder(txt.apply(r0 != null && memory.shulkerOff(r0.id())), btn -> {
            var r = rec.get();
            if (r == null) { tell("Deze shulker heeft nog geen ID (hij is leeg en nooit gebruikt). Geef hem eerst een naam in het vak, of doe er iets in."); return; }
            boolean off = !memory.shulkerOff(r.id());
            memory.shulkerOff(r.id(), off);
            btn.setMessage(txt.apply(off));
        }).bounds(x, y, 110, 20).build();
        b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Gebruiken: de AI mag hier spullen in doen en uit halen. Niet aanraken: hij blijft eraf. Klik om te wisselen.")));
        net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(screen).add(b);
        LabelBox[] box = new LabelBox[1];
        box[0] = new LabelBox(net.fabricmc.fabric.api.client.screen.v1.Screens.getFont(screen), x - 134, y, 130, 20, () -> {
            var r = rec.get();
            String v = box[0].getValue().strip();
            if (r == null) {
                // Een lege shulker heeft nog geen ID: alleen deze ene krijgt de naam die je typt.
                if (v.isEmpty()) return;
                var ch = memory.chestAt(d, pos.getX(), pos.getY(), pos.getZ());
                String print = Memory.shulkerPrint(World.id(c.level.getBlockState(pos)), ch == null ? Map.of() : ch.items());
                try { memory.nameShulkerAt(d, pos.getX(), pos.getY(), pos.getZ(), print, v); tell("Deze shulker heet nu \"" + v + "\"."); }
                catch (IllegalArgumentException e) { tell(e.getMessage()); box[0].setValue(""); }
                return;
            }
            if (v.isEmpty() || v.equals(r.id())) { box[0].setValue(r.id()); return; }
            try { memory.renameShulker(r.id(), v); tell("Deze shulker heet nu \"" + v + "\" (was " + r.id() + "). Zeg bijvoorbeeld \"doe het in de shulkers " + v + "\"."); }
            catch (IllegalArgumentException e) { tell(e.getMessage() + " Ik laat hem " + r.id() + " heten."); box[0].setValue(r.id()); }
        });
        box[0].setMaxLength(40);
        box[0].setHint(Component.literal("geen ID (leeg)"));
        if (r0 != null) box[0].setValue(r0.id());
        box[0].setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Het ID van deze ene shulker (uniek). Typ een andere naam en druk Enter. Kisten hebben labels voor een groep; een shulker heeft een eigen ID.")));
        net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(screen).add(box[0]);
        labelBoxNow = box[0];
    }
    private LabelBox labelBoxNow; private String lastPrint; private int goneTicks;
    private BlockPos labelFor; private String labelDim;
    /** "@ai label iron storage": eigen label voor de kist die je net open had. */
    private boolean labelCommand(Minecraft c, String text) {
        var m = java.util.regex.Pattern.compile("(?i)^\\s*label(?:\\s+(?:deze|die|de)\\s+kist)?(?:\\s+als)?\\s*(.*)$").matcher(text);
        if (!m.matches() || memory == null) return false;
        var pos = labelFor != null ? labelFor : lastUsed;
        String d = labelDim != null ? labelDim : dim;
        if (pos == null) { tell("Open eerst de kist die je wilt labelen."); return true; }
        String l = m.group(1).strip().replaceAll("^[\"']|[\"']$", "");
        if (l.isEmpty()) { tell("Deze kist heeft het label \"" + memory.label(d, pos.getX(), pos.getY(), pos.getZ()) + "\". Zeg \"" + prefix() + " label <naam>\" om het te veranderen."); return true; }
        if (l.length() > 40) l = l.substring(0, 40);
        memory.label(d, pos.getX(), pos.getY(), pos.getZ(), l.toLowerCase(Locale.ROOT));
        var words = Memory.labelWords(l);
        tell("Kist gelabeld als \"" + l + "\"." + (Memory.preset(l.toLowerCase(Locale.ROOT)) ? "" : words.isEmpty() ? " Ik leg er alleen in wat er al in ligt." : " Ik leg er spullen in met " + String.join(", ", words) + " in de naam, en wat er al in ligt."));
        labelFor = null; labelDim = null;
        return true;
    }
    private static Component labelText(String l) { return Component.literal("AI: " + l); }
    static void usedBlock(BlockPos p) { if (self != null) { self.lastUsed = p; self.containerTicks = 0; } }

    @Override public void onInitializeClient() {
        self = this;
        configDir = FabricLoader.getInstance().getConfigDir().resolve("timon-aispeler");
        dataDir = FabricLoader.getInstance().getGameDir().resolve("aispeler");
        cfg = Config.read(configDir.resolve("instellingen.json")); Brain.smelterUit = cfg.smelterUit;
        recordWanted = cfg.opnameStandaardAan;
        litematica = FabricLoader.getInstance().isModLoaded("litematica");
        minihud = FabricLoader.getInstance().isModLoaded("minihud");
        brain = new Brain(this::tell); brain.eerst = x -> begin(Minecraft.getInstance(), x);
        brain.coachFile = dataDir.resolve("meekijken.json"); brain.coach.load(brain.coachFile);
        brain.adviser = q -> planner.once(cfg, Coach.SYSTEM, q);
        brain.describe = () -> situation(Minecraft.getInstance());
        brain.helper = (step, why) -> {
            var mc = Minecraft.getInstance();
            // Speelt de AI zelf, dan kiest hij zelf wat hij na een mislukte stap doet.
            if (agent != null && agent.running && mc.player != null) { agent.outcome(false, step + ": " + why); askAgent(mc); return true; }
            if (thinking != null || !allowed() || mc.player == null) return false;
            recovering = true; thinkingFor = null; retries = 0;
            thinking = planner.ask(cfg, situation(mc), "Je voert een taak uit en de stap \"" + step + "\" mislukte: " + why
                + " Bedenk wat de speler zelf in deze situatie zou doen (zie 'Jouw oplossingen' hierboven) en maak een kort plan met bouwstenen"
                + " dat het probleem oplost en de stap afmaakt. De rest van de taak gaat daarna vanzelf verder. Kan het niet veilig, stel dan een vraag.");
            return true;
        };
        testModel(); // meteen zien of Ollama draait en welk model de AI gebruikt
        Style.use(Style.read(dataDir.resolve("stijl.json")));
        learnStyle(false); // leert opnieuw als er nieuwe opnames zijn

        var cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("aispeler", "controls"));
        recordKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aispeler.record", InputConstants.KEY_F6, cat));
        stopKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aispeler.stop", InputConstants.KEY_F10, cat));
        cornerKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aispeler.corner", InputConstants.UNKNOWN.getValue(), cat));
        webKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aispeler.web", InputConstants.KEY_F12, cat));
        labelsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aispeler.labels", InputConstants.UNKNOWN.getValue(), cat));
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("aispeler", "kistlabels"),
            (g, dt) -> ChestLabels.draw(g, dt, memory, cfg.kistlabelsTonen));

        ClientLifecycleEvents.CLIENT_STARTED.register(c -> {
            try { bridge = new Bridge(configDir, cfg.webThuisnetwerk ? cfg.webSleutel : ""); if (cfg.webThuisnetwerk) bridge.thuisnetwerk(true, cfg.webSleutel); LOG.info("Lokale koppeling op {}", bridge.address()); }
            catch (Exception | LinkageError e) { LOG.error("Lokale koppeling kon niet starten", e); }
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> { leave("afsluiten"); WorldMap.snel(); /* hier echt op wachten: de achtergrondtaak werd halverwege afgebroken */ if (bridge != null) bridge.close(); saver.shutdown(); });
        ClientTickEvents.END_CLIENT_TICK.register(c -> { try { tick(c); } finally { Blik.tik(c.player); } });
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((c, screen, w, h) -> labelButton(c, screen));
        // Bij een shulker met een AI-label staat dat label in de tooltip (ook als hij in je inventaris zit).
        net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
            if (memory == null || !Skills.shulker(stack) || !Skills.customName(stack).isBlank()) return;
            String print = Skills.shulkerPrint(stack), l = memory.shulkerLabel(print);
            if (l == null) return;
            var r = memory.shulkers().get(l);
            long same = memory.shulkers().values().stream().filter(x -> x.print().equals(print)).count();
            lines.add(1, Component.literal("ID: " + l + (r != null && !r.zeker() || same > 1 ? " (onzeker: er is een gelijke shulker)" : "") + (r != null && memory.shulkerOff(r.id()) ? " · niet aanraken" : ""))
                .withStyle(net.minecraft.ChatFormatting.AQUA));
        });
        ClientPlayerBlockBreakEvents.AFTER.register((lvl, p, pos, state) -> Recorder.broke(pos, state));
        ClientSendMessageEvents.ALLOW_CHAT.register(msg -> {
            String t = msg.strip();
            String pre = cfg.voorvoegsel;
            if (!t.regionMatches(true, 0, pre, 0, pre.length()) || t.length() > pre.length() && !Character.isWhitespace(t.charAt(pre.length()))) return true;
            String rest = t.substring(pre.length()).strip();
            try { command(Minecraft.getInstance(), rest, "chat"); }
            catch (RuntimeException e) { LOG.error("Opdracht mislukt", e); tell("Dat lukte niet: " + e.getMessage()); }
            return false; // nooit naar de server
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("aispeler", "status"), (g, dt) -> {
            var c = Minecraft.getInstance();
            if (c.player == null) return;
            int y = 4; // de opname zie en bedien je in de webinterface (F12)
            String s = brain.status();
            if (!s.isEmpty()) { g.text(c.font, "AI: " + s, 4, y, 0xFF7FDBFF, true); y += 11; }
            if (externalLeft > 0) g.text(c.font, "AI: extern programma bestuurt", 4, y, 0xFF7FDBFF, true);
            else if (thinking != null) g.text(c.font, "AI denkt na…", 4, y, 0xFF7FDBFF, true);
        });
        LOG.info("AI-speler {} geladen{}{}", VERSION, litematica ? " • Litematica gevonden" : "", minihud ? " • MiniHUD gevonden" : "");
    }

    /** Gesprek met de AI voor de webinterface: jouw opdrachten en zijn antwoorden. */
    record Line(long tijd, String wie, String tekst) {}
    private final ArrayDeque<Line> log = new ArrayDeque<>();
    private void addLog(String who, String text) {
        synchronized (log) { log.addLast(new Line(System.currentTimeMillis(), who, text)); while (log.size() > 200) log.removeFirst(); }
    }
    private volatile List<Map<String, Object>> sessions = List.of();
    private volatile Object modelTest = Map.of();
    private KeyMapping webKey, labelsKey;
    private void toggleLabels(Boolean on) {
        cfg.kistlabelsTonen = on != null ? on : !cfg.kistlabelsTonen;
        Config.write(configDir.resolve("instellingen.json"), cfg);
        tell("Kistlabels in de wereld staan " + (cfg.kistlabelsTonen ? "aan" : "uit") + ".");
    }
    private long offlineTicks;

    /** Alleen in de webinterface (en het logboek), niet in de chat van het spel. */
    void note(String s) { addLog("ai", s); LOG.info("{}", s); }
    void tell(String s) {
        addLog("ai", s);
        if (agent != null) agent.note(s);
        var p = Minecraft.getInstance().player;
        if (p != null) p.sendSystemMessage(Component.literal("§b[AI]§r " + s));
        LOG.info("{}", s);
    }

    // ------------------------------------------------------------------ wereld wisselen
    private void join(Minecraft c) {
        String sp = c.hasSingleplayerServer() ? c.getSingleplayerServer().getWorldData().getLevelName() : null;
        if (sp != null) { kind = "singleplayer"; server = "wereld-" + UUID.nameUUIDFromBytes((c.player.getUUID() + "|" + sp).getBytes(StandardCharsets.UTF_8)); }
        else if (c.getCurrentServer() != null) {
            kind = c.getCurrentServer().isRealm() ? "realms" : "multiplayer";
            String ip = c.getCurrentServer().ip;
            server = "server-" + UUID.nameUUIDFromBytes(("|" + ip).getBytes(StandardCharsets.UTF_8));
            adoptMemory(dataDir.resolve("geheugen"), server, "server-" + UUID.nameUUIDFromBytes((c.player.getUUID() + "|" + ip).getBytes(StandardCharsets.UTF_8)), ip);
        } else { kind = "onbekend"; server = "onbekend"; }
        xaeroHint = sp != null ? sp : c.getCurrentServer() != null ? c.getCurrentServer().ip : null;
        loadWaypoints();
        memory = Memory.read(dataDir.resolve("geheugen").resolve(server + ".json"));
        GearSet.where = server; GearSet.dir = dataDir;
        if (!server.equals(rijVan)) { rijVan = server; try { rij = Files.isRegularFile(rijBestand()) ? Wachtrij.fromJson(Files.readString(rijBestand())) : new Wachtrij(); } catch (IOException e) { rij = new Wachtrij(); } }
        Memory.current = memory; Biomes.use(memory.seed());
        { var routeFile = dataDir.resolve("geheugen").resolve(server + "-routes.json.gz"); Thread.ofVirtual().start(() -> Routes.use(Routes.read(routeFile))); }
        { var g = dataDir.resolve("geheugen"); var srv = server; Thread.ofVirtual().start(() -> WorldMap.use(g, srv)); }
        recordWanted = cfg.opnameStandaardAan;
        scanned.clear(); scanQueue.clear(); warnedServer = false; lastPos = null; lastDim = null; cornerA = cornerB = null;
        if (recordWanted) startRecording(c);
        terug.joined(kind.equals("multiplayer") ? c.getCurrentServer() : null);
        String lostTask = brain.lost(server);
        if (lostTask == null && !rij.leeg() && allowed()) tell("Ik was nog bezig met: " + String.join(", ", rij.alles().stream().map(Wachtrij.Taak::naam).toList()) + ". Zeg \"" + prefix() + " verder\" of druk op F10, dan ga ik verder.");
        if (lostTask != null && allowed()) tell("De verbinding viel weg tijdens: " + lostTask + ". Zeg \"" + prefix() + " verder\" of druk op F10 om verder te gaan.");
        if (!allowed()) tell("Onbekende server: AI-opdrachten staan hier uit. Bots zijn op veel servers verboden. Is het hier toegestaan, zeg dan \"" + prefix() + " server toestaan\". De opname loopt wel gewoon (alleen lokaal).");
    }
    /** Geheugen hoort bij de server, niet bij het account: een alt op dezelfde server kent dezelfde kisten, plekken en kaart.
     *  Bestaat het servergeheugen nog niet, dan neem ik het oude geheugen per account over (zelfde account, of een ander
     *  account met hetzelfde serveradres in het .ip-bestand, of anders het enige servergeheugen dat er is). Kopie, het oude blijft. */
    static void adoptMemory(java.nio.file.Path dir, String name, String oldName, String ip) {
        try {
            java.nio.file.Files.createDirectories(dir);
            var ipFile = dir.resolve(name + ".ip");
            if (!java.nio.file.Files.exists(ipFile)) java.nio.file.Files.writeString(ipFile, ip);
            if (java.nio.file.Files.exists(dir.resolve(name + ".json"))) return;
            String from = java.nio.file.Files.exists(dir.resolve(oldName + ".json")) ? oldName : null;
            var others = new ArrayList<String>();
            try (var list = java.nio.file.Files.list(dir)) {
                for (var f : (Iterable<java.nio.file.Path>) list::iterator) {
                    String fn = f.getFileName().toString();
                    if (!fn.startsWith("server-") || !fn.endsWith(".json") || fn.equals(name + ".json")) continue;
                    String n = fn.substring(0, fn.length() - 5);
                    var ipf = dir.resolve(n + ".ip");
                    if (from == null && java.nio.file.Files.exists(ipf) && java.nio.file.Files.readString(ipf).trim().equalsIgnoreCase(ip)) from = n;
                    if (!java.nio.file.Files.exists(ipf)) others.add(n);
                }
            }
            if (from == null && others.size() == 1) from = others.get(0);
            if (from == null) return;
            try (var list = java.nio.file.Files.list(dir)) {
                for (var f : (Iterable<java.nio.file.Path>) list::iterator) {
                    String fn = f.getFileName().toString();
                    if (!fn.startsWith(from) || fn.endsWith(".ip") || fn.contains(".tmp")) continue;
                    var to = dir.resolve(name + fn.substring(from.length()));
                    if (!java.nio.file.Files.exists(to)) java.nio.file.Files.copy(f, to);
                }
            }
            java.nio.file.Files.writeString(dir.resolve(from + ".ip"), ip);
            java.nio.file.Files.writeString(dir.resolve(name + ".van"), from);
            LOG.info("Geheugen van {} overgenomen als {}", from, name);
        } catch (Exception e) { LOG.warn("Geheugen overnemen mislukt: {}", e.toString()); }
    }
    private final Reconnect terug = new Reconnect();
    private void leave(String why) {
        terug.left(null, allowed() && brain.active() && !brain.paused());
        Thread.ofVirtual().start(WorldMap::save);
        brain.interrupted(server);
        brain.stop("Gestopt: " + why + ".");
        brain.release();
        endExternal(Minecraft.getInstance());
        Recorder.stop(why);
        learnStyle(false);
        saveMemory(true);
        pendingPlan = null; thinking = null; pratend = false; nogTeDoen.clear(); rijOpslaan();
    }
    private boolean allowed() { return kind.equals("singleplayer") || cfg.toegestaneServers.contains(server); }
    Path recordingsDir() { return cfg.recordings(dataDir.resolve("opnames")); }
    private void startRecording(Minecraft c) {
        Path dir = recordingsDir();
        try { Recorder.start(c, dir.resolve(server), server, kind, (long) cfg.maxOpnameMbPerServer << 20); }
        catch (Exception e) {
            LOG.error("Opname kon niet starten in {}", dir, e);
            Path fallback = dataDir.resolve("opnames");
            if (!dir.equals(fallback)) {
                note("Opnamemap " + dir + " is niet bruikbaar (" + e.getMessage() + "). Ik neem op in de standaardmap.");
                try { Recorder.start(c, fallback.resolve(server), server, kind, (long) cfg.maxOpnameMbPerServer << 20); return; }
                catch (Exception e2) { LOG.error("Ook de standaardmap werkt niet", e2); }
            }
            note("Opname kon niet starten: " + e.getMessage());
        }
    }
    private void saveMemory(boolean now) {
        if (memory == null || !memory.dirty()) return;
        String json = memory.toJson();
        Path file = dataDir.resolve("geheugen").resolve(server + ".json");
        if (now) Memory.write(file, json); else saver.execute(() -> Memory.write(file, json));
    }

    // ------------------------------------------------------------------ tick
    private void tick(Minecraft c) {
        if (c.level != level || c.player != player) {
            // Door een portaal of na respawn: dezelfde verbinding, alleen een nieuwe wereld of speler. Dan gaat alles door.
            boolean sameSession = level != null && c.level != null && c.player != null && c.getConnection() != null && c.getConnection() == connection;
            if (!sameSession) {
                if (level != null) leave("wereld verlaten");
                connection = c.getConnection();
                level = c.level; player = c.player;
                if (c.level != null && c.player != null) join(c);
            } else { level = c.level; player = c.player; }
            if (c.level == null) { level = null; player = null; connection = null; escort = null; escortJob = null; job = null; autoJob = null; uses.clear(); }
        }
        if (c.player == null || c.level == null) { if (c.level == null) terug.tick(c); handleBridge(c, false); return; }
        if (terug.resumeNow() && allowed() && !brain.active()) brain.resumeLost(server, memory);
        tick++;
        dim = c.level.dimension().identifier().toString();
        keys(c);
        var r = Recorder.current();
        if (r != null) r.tick(c); else Recorder.watch(c);
        remember(c);
        try { WorldMap.tick(c); } catch (RuntimeException e) { Log.d("KAART", "fout: " + e); }
        try { Senses.tick(c); } catch (RuntimeException e) { Log.d("OMGEVING", "fout: " + e); }
        if (thinking != null && thinking.isDone()) finishThinking(c);
        Crumbs.tick(c);
        brain.mag = allowed();
        brain.tick(c, memory, dim);
        if (thinking == null && !nogTeDoen.isEmpty()) { var n = nogTeDoen.pollFirst(); plan(c, n[0], n[1]); }
        if (!brain.active() && brain.netKlaar()) { lopend = null; if (agent == null && !rij.leeg()) volgende(c); else rijOpslaan(); }
        if (agent != null && agent.running && !brain.active() && thinking == null && pendingPlan == null) {
            agent.outcome(true, "");
            if (agent.finishAfter) completeAgent(c, true, null); else askAgent(c);
        }
        external(c);
        handleBridge(c, true);
        if (tick % 1200 == 0) saveMemory(false);
        if (escort != null) escort.step(dim, c.player.getBlockX(), c.player.getBlockY(), c.player.getBlockZ(), c.player.getAbilities().flying);
        if (memory != null && Routes.current() != trailsIn) { trailsIn = Routes.current(); for (var t : memory.trails().values()) trailsIn.addTrail(t.dim(), t.stappen()); }
        if (tick % 20 == 7 && c.player != null && memory != null) { if (escort != null) watchEscort(c); else if (cfg.zelfVerbanden) watchEffects(c); }
        if (!uses.isEmpty()) placements(c);
        if (tick % 20 == 11 && memory != null) watchJobs(c);
        if (tick % 1200 == 600) loadWaypoints();
        if (tick % 36000 == 18000) learnStyle(false); // elk half uur: stijl bijwerken met nieuwe opnames
    }

    private void loadWaypoints() {
        String hint = xaeroHint;
        Thread.ofVirtual().start(() -> {
            try { waypoints = List.copyOf(Xaero.read(FabricLoader.getInstance().getGameDir(), hint)); }
            catch (RuntimeException e) { LOG.warn("Xaero-waypoints lezen mislukt", e); }
        });
    }
    /** Alles stoppen: de taak, het nadenken, de AI die zelf speelt, en meekijken. Eén knop (F10), "@ai stop" of de webinterface. */
    void stopAll(Minecraft c, String why) {
        terug.cancel();
        boolean any = brain.active() || externalLeft > 0 || thinking != null || agent != null || pendingPlan != null;
        // Een kist of mijn inventaris met planken in het craftveld bleef open staan (gezien 25-12): dicht, dan komt alles terug.
        if (c.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) Hands.closeScreen(c);
        brain.stop(why); endExternal(c); thinking = null; pratend = false; nogTeDoen.clear(); pendingPlan = null; straks = null; lopend = null; agent = null; agentThinking = false; lastQuestion = null; rijOpslaan();
        if (!any) tell(why + " (er liep niets).");
    }
    /** F10: bezig → pauzeren; gepauzeerd → verder; wacht een plan op "ja" → beginnen. Shift+F10 stopt alles helemaal. */
    private void f10(Minecraft c) {
        if (c.hasShiftDown()) { rij.wis(); stopAll(c, "Alles gestopt (Shift+F10)."); return; }
        if (pendingPlan != null && !watchOnly()) { command(c, "ja", "toets"); return; }
        if (brain.active()) {
            if (brain.paused()) brain.resume();
            else brain.pause("Gepauzeerd met F10. Druk nog eens op F10 om verder te gaan (Shift+F10 stopt helemaal).");
            return;
        }
        if (thinking != null || agent != null) { stopAll(c, "Gestopt."); return; }
        if (brain.resumeLost(server, memory)) return;
        if (!rij.leeg()) { rij.vrij(); volgende(c); return; }
        tell("Er loopt geen taak. Geef een opdracht met \"" + prefix() + " ...\"; daarna start en pauzeer je hem met F10.");
    }
    private void keys(Minecraft c) {
        while (stopKey.consumeClick()) f10(c);
        while (labelsKey.consumeClick()) toggleLabels(null);
        while (recordKey.consumeClick()) {
            if (c.hasShiftDown()) discard(5);
            else toggleRecording(c, !Recorder.recording());
        }
        while (cornerKey.consumeClick()) corner(c);
        while (webKey.consumeClick()) openWeb(c);
    }
    private void openWeb(Minecraft c) {
        if (bridge == null) { tell("De webinterface kon niet starten. Zie logs/latest.log."); return; }
        if (c.hasShiftDown()) { c.keyboardHandler.setClipboard(bridge.link().toString()); tell("Link naar de webinterface gekopieerd. Houd hem privé."); return; }
        try { com.mojang.blaze3d.Blaze3D.openUri(bridge.link()); tell("Webinterface geopend in je browser."); }
        catch (Exception e) { c.keyboardHandler.setClipboard(bridge.link().toString()); tell("Geen browser gevonden; de link staat op je klembord."); }
    }
    private void toggleRecording(Minecraft c, boolean on) {
        recordWanted = on;
        if (on && !Recorder.recording()) { startRecording(c); if (Recorder.recording()) note("Opname aan. Opslag: " + Recorder.current().dir()); }
        else if (!on && Recorder.recording()) { Recorder.stop("uitgezet"); note("Opname uit."); learnStyle(false); }
    }
    private void discard(int minutes) {
        var r = Recorder.current();
        if (r == null) { tell("Er loopt geen opname."); return; }
        r.discard(minutes).thenAccept(n -> Minecraft.getInstance().execute(() -> tell("Laatste " + minutes + " minuten opname weggegooid (" + n + " delen).")));
    }
    private void corner(Minecraft c) {
        if (!(c.hitResult instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK) { tell("Kijk naar een blok om een hoek aan te wijzen."); return; }
        if (cornerA == null || cornerB != null) { cornerA = b.getBlockPos(); cornerB = null; tell("Hoek A: " + cornerA.toShortString()); }
        else { cornerB = b.getBlockPos(); tell("Hoek B: " + cornerB.toShortString() + ". Zeg nu bijvoorbeeld \"" + prefix() + " graaf de markering uit\"."); }
    }

    // ------------------------------------------------------------------ geheugen bijhouden
    /** Vlak voor de AI een menu sluit: de inhoud nu nog onthouden (anders mist het geheugen wat hij er net in deed). */
    static boolean snapshotNow;
    static void beforeClose(Minecraft c) {
        if (self == null || !(c.gui.screen() instanceof AbstractContainerScreen<?>)) return;
        snapshotNow = true; self.containerTicks = Math.max(self.containerTicks, 4); self.remember(c);
    }
    private void remember(Minecraft c) {
        var p = c.player; boolean snap = snapshotNow;
        if (!snapshotNow && memory.visit(dim, p.getBlockX(), p.getBlockZ()) && !brain.active()) {
            memory.suggested(dim, p.getBlockX(), p.getBlockZ());
            if (cfg.zelfVerbanden) tell("Je bent hier vaak. Wil je deze plek een naam geven? Zeg \"" + prefix() + " onthoud <naam>\".");
        }
        // Portalen tussen overworld en nether.
        if (!snapshotNow && lastDim != null && !lastDim.equals(dim) && lastPos != null && (lastDim.endsWith("nether") || dim.endsWith("nether"))) {
            var q = p.blockPosition();
            memory.portal(new Memory.Portal(lastDim, lastPos.getX(), lastPos.getY(), lastPos.getZ(), dim, q.getX(), q.getY(), q.getZ(), System.currentTimeMillis()));
            Recorder.event("portaal", Map.of("van", lastDim, "naar", dim));
        }
        lastDim = dim; lastPos = p.blockPosition();
        // Kisten: inhoud bijwerken zolang het menu openstaat.
        if (c.gui.screen() instanceof AbstractContainerScreen<?> s && !(s.getMenu() instanceof InventoryMenu) && lastUsed != null) {
            // Pas onthouden als de server de inhoud stuurde (stateId > 0); anders zou een volle kist als leeg worden onthouden.
            if (++containerTicks >= 4 && (containerTicks % 10 == 4 || snapshotNow) && s.getMenu().getStateId() != 0) {
                snapshotNow = false;
                var be = c.level.getBlockEntity(lastUsed);
                // Alleen als dit menu echt bij die kist hoort (gezien: het menu van het anvil of een villager werd als
                // inhoud van de kist ernaast onthouden, en zo werden volle kisten "leeg").
                var menu = s.getMenu(); int own = 0; for (var sl : menu.slots) if (sl.container != p.getInventory()) own++;
                boolean fits = be instanceof Container ct && (menu instanceof net.minecraft.world.inventory.ChestMenu || menu instanceof net.minecraft.world.inventory.ShulkerBoxMenu
                    || menu instanceof net.minecraft.world.inventory.HopperMenu || menu instanceof net.minecraft.world.inventory.DispenserMenu) && (own == ct.getContainerSize() || own == 2 * ct.getContainerSize());
                if (fits) {
                    var items = new TreeMap<String, Integer>(); var ench = new java.util.ArrayList<String>();
                    for (var slot : s.getMenu().slots) {
                        if (slot.container == p.getInventory() || slot.getItem().isEmpty()) continue;
                        items.merge(BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()).toString(), slot.getItem().getCount(), Integer::sum);
                        // Welke enchants erop zitten, zodat altijd terug te vinden is wat hier lag.
                        if (Owned.enchanted(slot.getItem())) ench.add(Owned.text(slot.getItem()));
                        // Wat er in een shulker in de kist zit, ziet hij ook.
                        var cont = slot.getItem().get(net.minecraft.core.component.DataComponents.CONTAINER);
                        if (cont != null) cont.nonEmptyItemCopyStream().forEach(x -> { if (Owned.enchanted(x)) ench.add("@" + Owned.text(x)); });
                        if (cont != null && !Memory.packetItem(slot.getItem())) cont.nonEmptyItemCopyStream().forEach(x -> items.merge(BuiltInRegistries.ITEM.getKey(x.getItem()).toString() + "@shulker", x.getCount(), Integer::sum));
                        // Shulkers met een eigen naam (aambeeld) zijn jouw labels: "shulker#pumpkin".
                        if (Skills.shulker(slot.getItem()) && Gather.empty(slot.getItem())) { items.merge("shulker:leeg", 1, Integer::sum); items.merge(BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()) + "@leeg", 1, Integer::sum); }
                        if (Skills.lendSilk(slot.getItem())) items.merge("tool:silk_touch", 1, Integer::sum); // voor ice/grass: zelf ophalen
                        if (Skills.shulker(slot.getItem()) && !Skills.shulkerLabel(slot.getItem(), memory).isBlank()) items.merge("shulker#" + Skills.shulkerLabel(slot.getItem(), memory), 1, Integer::sum);
                    }
                    String type = BuiltInRegistries.BLOCK.getKey(c.level.getBlockState(lastUsed).getBlock()).toString();
                    // Leeg na volle kennis: pas geloven als het na 2 s nog steeds leeg is (de inhoud kan nog onderweg zijn).
                    var before = memory.chestAt(dim, lastUsed.getX(), lastUsed.getY(), lastUsed.getZ());
                    if (items.isEmpty() && before != null && !before.items().isEmpty() && containerTicks < 10) items.putAll(before.items());
                    memory.chest(dim, lastUsed.getX(), lastUsed.getY(), lastUsed.getZ(), type, items, System.currentTimeMillis());
                    if (!items.isEmpty() || containerTicks >= 40) memory.enchanted(dim, lastUsed.getX(), lastUsed.getY(), lastUsed.getZ(), ench);
                    // Dubbele kist: de hele inhoud staat nu bij deze helft. Een oude momentopname van de andere helft
                    // weghalen, anders telt hij spullen dubbel of zoekt hij iets wat er niet meer ligt (gezien bij de uitvoerkist van een smelter).
                    var bs = c.level.getBlockState(lastUsed);
                    if (bs.getBlock() instanceof net.minecraft.world.level.block.ChestBlock && bs.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE) {
                        var other = lastUsed.relative(net.minecraft.world.level.block.ChestBlock.getConnectedDirection(bs));
                        memory.chestGone(dim, other.getX(), other.getY(), other.getZ());
                    }
                    // Shulkers met ID: welke liggen hier (of: welke shulker staat hier neergezet).
                    if (type.endsWith("shulker_box")) {
                        var here = memory.observeShulkers("neergezet", dim, lastUsed.getX(), lastUsed.getY(), lastUsed.getZ(), List.of(Memory.shulkerPrint(type, items)));
                        // Het ID in het vak van het shulkermenu (als je er niet net in typt).
                        if (!here.isEmpty() && labelBoxNow != null && !labelBoxNow.isFocused() && !labelBoxNow.getValue().equals(here.getFirst().id())) labelBoxNow.setValue(here.getFirst().id());
                    } else {
                        var prints = new ArrayList<String>();
                        for (var slot : s.getMenu().slots) if (slot.container != p.getInventory() && Skills.shulker(slot.getItem())) prints.add(Skills.shulkerPrint(slot.getItem()));
                        memory.observeShulkers("kist", dim, lastUsed.getX(), lastUsed.getY(), lastUsed.getZ(), prints);
                    }
                    var mine = new TreeMap<String, Integer>();
                    for (var st : p.getInventory().getNonEquipmentItems()) if (!st.isEmpty()) mine.merge(BuiltInRegistries.ITEM.getKey(st.getItem()).toString(), st.getCount(), Integer::sum);
                    if (!lastUsed.equals(openPos)) { closeContainer(c); openPos = lastUsed.immutable(); openC0 = items; openP0 = mine; }
                    lastC = items; lastP = mine;
                }
            }
        } else { lastPrint = null; if (openPos != null) closeContainer(c); }
        if (snap) { snapshotNow = false; return; }
        // Shulkers in je inventaris (alleen zonder open menu: daarin schuif je ze heen en weer).
        if (c.gui.screen() == null && tick % 20 == 7) {
            var prints = new ArrayList<String>();
            for (var st : p.getInventory().getNonEquipmentItems()) if (Skills.shulker(st)) prints.add(Skills.shulkerPrint(st));
            memory.observeShulkers("inventaris", dim, 0, 0, 0, prints);
        }
        // Een kist of shulker die weg is (kapotgeslagen of opgepakt): inhoud en plaatslabel vergeten, dan blijft er geen
        // los bordje hangen en loopt de AI er niet meer heen. Het label van een opgepakte shulker gaat mee (shulkerLabels).
        if (++goneTicks % 40 == 0) {
            var me = p.blockPosition();
            var gone = new ArrayList<BlockPos>();
            for (var ch : memory.chests()) if (ch.dim().equals(dim)) gone.add(new BlockPos(ch.x(), ch.y(), ch.z()));
            for (var xyz : memory.labelledSpots(dim)) gone.add(new BlockPos(xyz[0], xyz[1], xyz[2]));
            for (var q : gone) {
                if (q.distSqr(me) > 48 * 48 || !c.level.isLoaded(q)) continue;
                if (!(c.level.getBlockEntity(q) instanceof Container)) memory.forgetAt(dim, q.getX(), q.getY(), q.getZ());
            }
        }
        // Verkend terrein: één chunk per tick samenvatten.
        if (tick % 20 == 0) {
            int cx = p.getBlockX() >> 4, cz = p.getBlockZ() >> 4;
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                long k = (((long) (cx + dx)) << 32) ^ ((cz + dz) & 0xffffffffL);
                if (scanned.add(k ^ dim.hashCode())) scanQueue.add(k);
            }
        }
        Long k = scanQueue.poll();
        if (k != null) scanChunk(c, (int) (k >> 32), (int) (long) k);
    }
    // ------------------------------------------------------------------ farms ontdekken
    private final Effects effects = new Effects();
    /** Waar je nu precies staat, hoe, en waar je naar kijkt. */
    static Memory.Spot spotNow(Minecraft c, String actie, String effect) {
        var p = c.player;
        return new Memory.Spot(c.level.dimension().identifier().toString(), p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot(), pose(p), actie, effect, 1, System.currentTimeMillis());
    }
    static String pose(net.minecraft.world.entity.player.Player p) {
        if (p.isPassenger() && p.getVehicle() != null) return "in " + BuiltInRegistries.ENTITY_TYPE.getKey(p.getVehicle().getType()).getPath();
        if (p.isSleeping()) return "liggen";
        if (p.isShiftKeyDown()) return "sneaken";
        if (p.isVisuallyCrawling()) return "kruipen";
        return "staan";
    }
    private Effects.Sample sample(Minecraft c) {
        var p = c.player;
        var items = new HashMap<String, Integer>();
        for (var s : p.getInventory().getNonEquipmentItems()) if (!s.isEmpty() && !s.isDamageableItem()) items.merge(BuiltInRegistries.ITEM.getKey(s.getItem()).toString(), s.getCount(), Integer::sum);
        return new Effects.Sample(dim, p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot(), pose(p), p.totalExperience, items,
            Recorder.attacks, Recorder.uses, c.gui.screen() != null);
    }
    private void watchEffects(Minecraft c) {
        if (brain.active()) { effects.clear(); return; }
        var f = effects.add(sample(c), System.currentTimeMillis());
        if (f == null) return;
        // Al bekend (zelfde plek)? Dan sterker maken; anders een nieuwe farm onder een vrije naam.
        String name = null;
        for (var e : memory.spots().entrySet()) {
            var s = e.getValue();
            if (s.dim().equals(f.dim()) && Math.hypot(Math.hypot(s.x() - f.x(), s.y() - f.y()), s.z() - f.z()) < 2.5) { name = e.getKey(); break; }
        }
        var old = name == null ? null : memory.spot(name);
        if (name == null) { name = f.name(); for (int i = 2; memory.spot(name) != null; i++) name = f.name() + " " + i; }
        memory.spot(name, new Memory.Spot(f.dim(), f.x(), f.y(), f.z(), f.yaw(), f.pitch(), f.pose(), f.actie(), f.effect(), old == null ? 1 : old.gezien() + 1, System.currentTimeMillis()));
        if (memory.place(name) == null) try { memory.remember(name, f.dim(), (int) Math.floor(f.x()), (int) Math.floor(f.y()), (int) Math.floor(f.z()), System.currentTimeMillis()); } catch (IllegalArgumentException e) { }
        if (old == null || old.effect().isEmpty()) {
            String what = f.effect().equals("xp") ? "veel xp" : "veel " + f.effect().substring(5).replace("minecraft:", "").replace('_', ' ');
            String how = switch (f.actie()) { case "aanvallen" -> "door te slaan"; case "gebruiken" -> "door te rechtsklikken"; default -> "door stil te staan"; };
            tell("Ik zie dat je hier " + what + " krijgt " + how + ". Onthouden als \"" + name + "\" met je plek, houding (" + f.pose() + ") en kijkrichting. Zeg \""
                + prefix() + " gebruik " + name + "\" en ik doe het net zo.");
        }
    }

    // ------------------------------------------------------------------ meekijken ("ik ga naar de xp farm, kijk je mee?")
    private Escort escort;
    private Approach escortJob;
    private Routes trailsIn;
    private void startEscort(Minecraft c, Escort.Intent in) {
        escort = new Escort(in, dim, c.player.getX(), c.player.getZ(), System.currentTimeMillis());
        effects.clear();
        var known = memory.place(in.name());
        tell("Ik kijk mee" + (known != null ? " (ik kende " + in.name() + " al, ik werk het bij)" : "") + ". Ik onthoud de weg die je neemt"
            + (in.doel().isEmpty() ? "" : " en dat je er heen gaat voor " + in.doel()) + ". Blijf er even staan als je er bent, dan zie ik dat vanzelf (of zeg \"" + prefix() + " hier\").");
    }
    private void watchEscort(Minecraft c) {
        long now = System.currentTimeMillis();
        if (escort.expired(now)) { tell("Ik keek 20 minuten mee maar zag je nergens blijven staan. Zeg het nog eens als je gaat."); escort = null; return; }
        var before = escort.phase();
        var r = escort.add(sample(c), now);
        if (before == Escort.Phase.ONDERWEG && escort.phase() == Escort.Phase.ER) {
            // Wat je daar met blokken doet (knop, hendel, rechtsklikken), om het later net zo te doen.
            var b = c.player.blockPosition();
            escortJob = new Approach(null, new int[] { b.getX() - 6, b.getY() - 4, b.getZ() - 6, b.getX() + 6, b.getY() + 4, b.getZ() + 6 }, now);
        }
        if (before == Escort.Phase.ONDERWEG && escort.phase() == Escort.Phase.ER)
            tell("Je bent er, zie ik. Ik kijk nog even wat je hier doet (zeg \"" + prefix() + " klaar\" als je klaar bent).");
        if (r != null) saveEscort(r);
    }
    private void saveEscort(Escort.Result r) {
        escort = null;
        String n = r.name();
        try { memory.remember(n, r.dim(), (int) Math.floor(r.x()), (int) Math.floor(r.y()), (int) Math.floor(r.z()), System.currentTimeMillis()); }
        catch (IllegalArgumentException e) { tell(e.getMessage()); return; }
        var old = memory.spot(n);
        memory.spot(n, new Memory.Spot(r.dim(), r.x(), r.y(), r.z(), r.yaw(), r.pitch(), r.pose(), r.actie(),
            r.effect().isEmpty() && old != null ? old.effect() : r.effect(), old == null ? 1 : old.gezien() + 1, System.currentTimeMillis()));
        memory.purpose(n, r.doel());
        // De weg erheen: per stuk in één dimensie bewaren en meteen aan je routes toevoegen.
        int steps = 0;
        for (var e : r.trail().entrySet()) {
            if (e.getValue().size() < 2) continue;
            String d = e.getKey().substring(0, e.getKey().indexOf('#'));
            memory.trail(n + "|" + e.getKey(), new Memory.Trail(d, e.getValue()));
            Routes.current().addTrail(d, e.getValue());
            steps += e.getValue().size();
        }
        // Ook als vaardigheid: erheen en doen wat jij daar deed, met wat het oplevert. Dan zet de AI hem zelf in als hij dat nodig heeft.
        String gives = r.effect().equals("xp") ? "xp" + (r.doel().isEmpty() ? "" : " (" + r.doel() + ")") : r.effect().startsWith("item:") ? r.effect().substring(5).replace("minecraft:", "").replace('_', ' ') : r.doel();
        var skSteps = new com.google.gson.JsonArray();
        var g1 = new com.google.gson.JsonObject(); g1.addProperty("actie", "ga_naar"); g1.addProperty("plek", n); skSteps.add(g1);
        if (escortJob != null) { for (var e : escortJob.demo()) if (!e.getAsJsonObject().get("actie").getAsString().equals("ga_naar")) skSteps.add(e); escortJob = null; }
        if (!r.actie().equals("staan") || !r.effect().isEmpty()) { var g2 = new com.google.gson.JsonObject(); g2.addProperty("actie", "gebruik_farm"); g2.addProperty("naam", n); g2.addProperty("minuten", 3); skSteps.add(g2); }
        String sk = Agent.skillName(n + " gebruiken");
        var oldSk = memory.skill(sk);
        memory.skill(sk, new Memory.Skill("naar " + n + " en " + switch (r.actie()) { case "aanvallen" -> "slaan"; case "gebruiken" -> "rechtsklikken"; default -> "blijven staan"; } + " zoals jij" + (gives.isEmpty() ? "" : " — levert op: " + gives),
            skSteps.toString(), oldSk == null ? 1 : oldSk.gelukt() + 1, oldSk == null ? 0 : oldSk.mislukt(), System.currentTimeMillis()));
        saveMemory(false);
        String what = r.effect().equals("xp") ? "je krijgt hier xp" + (r.doel().isEmpty() ? "" : " (" + r.doel() + ")")
            : r.effect().startsWith("item:") ? "je krijgt hier " + r.effect().substring(5).replace("minecraft:", "").replace('_', ' ')
            : r.doel().isEmpty() ? "" : "je komt hier voor " + r.doel();
        String how = switch (r.actie()) { case "aanvallen" -> ", je slaat"; case "gebruiken" -> ", je rechtsklikt"; default -> ""; };
        tell("Onthouden: " + n + " op " + Math.round(r.x()) + " " + Math.round(r.y()) + " " + Math.round(r.z()) + " (" + r.pose() + ", kijkrichting " + Math.round(r.yaw()) + "/" + Math.round(r.pitch())
            + how + ")" + (what.isEmpty() ? "" : ", " + what) + (steps > 1 ? ", met jouw weg erheen (" + steps + " blokken)" : "") + ". Als ik het nodig heb, ga ik er zelf heen."
            + (r.effect().equals("xp") ? " Raakt je gereedschap op, dan ga ik hier repareren." : ""));
    }

    // ------------------------------------------------------------------ machines afleiden
    private BlockPos openPos; private Map<String, Integer> openC0, openP0, lastC, lastP;
    private final List<Machines.Deposit> deposits = new ArrayList<>();
    /** Kist dicht: wat stopte je erin en wat haalde je eruit? Daaruit volgen invoer en uitvoer van een machine. */
    private void closeContainer(Minecraft c) {
        var at = openPos; openPos = null;
        if (at == null || lastC == null || brain.active() || !cfg.zelfVerbanden) return;
        long now = System.currentTimeMillis();
        var keys = new TreeSet<String>(); keys.addAll(openC0.keySet()); keys.addAll(lastC.keySet());
        for (String id : keys) {
            int dc = lastC.getOrDefault(id, 0) - openC0.getOrDefault(id, 0), dp = lastP.getOrDefault(id, 0) - openP0.getOrDefault(id, 0);
            if (dc > 0 && dp < 0) {
                deposits.add(new Machines.Deposit(dim, at.getX(), at.getY(), at.getZ(), id, now));
                while (deposits.size() > 40) deposits.removeFirst();
            } else if (dc < 0 && dp > 0) {
                var near = new ArrayList<String>();
                var mp = new BlockPos.MutableBlockPos();
                for (int y = -4; y <= 4; y++) for (int z = -6; z <= 6; z++) for (int x = -6; x <= 6; x++) {
                    mp.set(at.getX() + x, at.getY() + y, at.getZ() + z);
                    String b = World.id(c.level.getBlockState(mp));
                    if (b.endsWith("furnace") || b.endsWith("smoker")) near.add(b);
                }
                var link = Machines.match(deposits, dim, at.getX(), at.getY(), at.getZ(), id, now, near);
                if (link != null) {
                    boolean known = memory.machines().stream().anyMatch(l -> l.ix() == link.ix() && l.iy() == link.iy() && l.iz() == link.iz() && l.ox() == link.ox() && l.oy() == link.oy() && l.oz() == link.oz());
                    memory.machine(link);
                    if (!known) tell("Verband gelegd: " + link.text() + ". Zeg \"" + prefix() + " smelt <item>\" en ik gebruik hem zelf.");
                }
            }
        }
        lastC = null;
    }
    private void scanChunk(Minecraft c, int cx, int cz) {
        var lvl = c.level;
        if (!World.has(lvl, cx, cz)) { scanned.remove(((((long) cx) << 32) ^ (cz & 0xffffffffL)) ^ dim.hashCode()); return; }
        var ground = new HashMap<String, Integer>(); var ores = new TreeMap<String, Integer>();
        int water = 0, lava = 0, trees = 0; long top = 0;
        var mp = new BlockPos.MutableBlockPos();
        int py = c.player.getBlockY();
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            int wx = (cx << 4) + x, wz = (cz << 4) + z;
            int h = lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz) - 1;
            top += h;
            var s = lvl.getBlockState(mp.set(wx, h, wz));
            String id = World.id(s);
            if (World.log(s)) trees++;
            if (s.getFluidState().is(net.minecraft.world.level.material.Fluids.WATER)) water++;
            else if (World.lava(s)) lava++;
            else ground.merge(id.replace("minecraft:", ""), 1, Integer::sum);
            for (int y = Math.max(lvl.getMinY(), py - 12); y <= Math.min(lvl.getMaxY() - 1, py + 12); y++) {
                var o = lvl.getBlockState(mp.set(wx, y, wz));
                String oid = World.id(o);
                if (oid.endsWith("_ore") || oid.equals("minecraft:ancient_debris")) ores.merge(oid.replace("minecraft:", ""), 1, Integer::sum);
                else if (World.lava(o)) lava++;
            }
        }
        String g = ground.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("");
        memory.chunk(new Memory.Chunk(dim, cx, cz, g, water, lava, trees, ores, (int) (top / 256), System.currentTimeMillis()));
    }

    // ------------------------------------------------------------------ opdrachten
    static String zonderVoorvoegsel(String t, String pre) { String s = t.strip(); return !pre.isBlank() && s.length() > pre.length() && s.toLowerCase(Locale.ROOT).startsWith(pre.toLowerCase(Locale.ROOT)) && !Character.isLetterOrDigit(s.charAt(pre.length())) ? s.substring(pre.length()).replaceFirst("^[\\s,:]+", "") : s; }
    void command(Minecraft c, String text, String source) {
        Recorder.command(text, source);
        addLog("jij", text);
        String low = text.toLowerCase(Locale.ROOT);
        if (escort != null && low.strip().matches("(hier|hier is het|hier ben ik|ik ben er|ik ben er nu|ik ben hier|ik ben er al|ben er)[.!]*")) {
            escort.arrive(); tell("Oké, dit is de plek. Ik kijk nog even wat je hier doet (zeg \"" + prefix() + " klaar\" als je klaar bent)."); return;
        }
        if (job != null && escort == null && low.strip().matches("(klaar|ik ben klaar|dat was het|kijk maar niet meer mee|stop met meekijken)[.!]*")) { finishJob(true); return; }
        if (escort != null && low.strip().matches("(klaar|ik ben klaar|dat was het|kijk maar niet meer mee|stop met meekijken)[.!]*")) {
            var r = escort.finish();
            if (r != null) saveEscort(r); else { escort = null; tell("Oké, ik kijk niet meer mee; ik had de plek nog niet gezien."); }
            return;
        }
        // "gebruik cobbled deepslate in plaats van quartz blocks" / "vervang quartz_block door cobbled_deepslate": in de lopende lijst.
        var sub = java.util.regex.Pattern.compile("(?:gebruik|neem|pak)\\s+(.+?)\\s+(?:in plaats van|i\\.p\\.v\\.?|ipv)\\s+(.+)|vervang\\s+(.+?)\\s+(?:door|met|voor)\\s+(.+)").matcher(low.strip());
        if (Gather.current != null && sub.matches()) {
            String to = sub.group(1) != null ? sub.group(1) : sub.group(4), from = sub.group(1) != null ? sub.group(2) : sub.group(3);
            String fi = Gather.itemId(from), ti = Gather.itemId(to);
            if (fi != null && ti != null) { tell(Gather.current.substitute(fi, ti) ? "Oké, ik haal " + ti.replace("minecraft:", "") + " in plaats van " + fi.replace("minecraft:", "") + "." : fi.replace("minecraft:", "") + " staat niet (meer) open op de lijst.");
            return; }
        }
        if (low.strip().matches("netherite (tools )?(lenen|gebruiken) (aan|uit)")) {
            cfg.netheriteLenen = low.strip().endsWith("aan"); Config.write(configDir.resolve("instellingen.json"), cfg);
            tell(cfg.netheriteLenen ? "Ik mag nu ook je netherite tools en wapens gebruiken." : "Ik blijf van je netherite tools en wapens af.");
            return;
        }
        if (low.strip().matches("zelf (verbanden|links) (leggen )?(aan|uit)")) {
            cfg.zelfVerbanden = low.strip().endsWith("aan"); Config.write(configDir.resolve("instellingen.json"), cfg);
            tell(cfg.zelfVerbanden ? "Ik leid farms en machines weer zelf af uit wat ik je zie doen." : "Ik leg zelf geen verbanden meer. Jij vertelt het me, of je laat het zien met een video of \"kijk je mee\".");
            return;
        }
        if (low.strip().matches("(web|webinterface|dashboard) (in het |in mijn )?(thuisnetwerk|netwerk) (aan|uit)")) { thuisnetwerk(low.strip().endsWith("aan")); return; }
        if (low.strip().matches("zelf (graven|halen|hakken) (aan|uit)")) {
            cfg.zelfGraven = low.strip().endsWith("aan"); Config.write(configDir.resolve("instellingen.json"), cfg);
            var bx = ClientMods.minihudBoxes().stream().findFirst().orElse(null);
            tell(cfg.zelfGraven ? "Wat ontbreekt mag ik nu zelf uit de wereld halen (graven, hakken)."
                : bx != null ? "Ik haal alleen nog zelf iets uit je MiniHUD-box (" + bx.text() + "); daarbuiten meld ik wat ontbreekt."
                : "Ik haal niets meer zelf uit de wereld; wat ontbreekt meld ik. (Ik zie geen MiniHUD-box.)");
            return;
        }
        var smu = java.util.regex.Pattern.compile("(?:de )?(?:grote )?smelter (?:(uit|aan)|doet het (even )?niet|is (?:weer )?(gefixed|gefixt|gemaakt|kapot))").matcher(low.strip());
        if (smu.matches()) {
            boolean off = "uit".equals(smu.group(1)) || low.contains("niet") || low.contains("kapot");
            cfg.smelterUit = off; Brain.smelterUit = off; if (!off) Stations.MachineSmelt.clearSlow(); Config.write(configDir.resolve("instellingen.json"), cfg);
            tell(off ? "Goed, ik gebruik de grote smelter niet. Smelten doe ik in gewone furnaces tot je \"smelter aan\" zegt." : "Goed, ik gebruik de grote smelter weer.");
            return;
        }
        if (low.strip().matches("(kist)?labels?( tonen)? (aan|uit)|(toon|verberg) (de )?(kist)?labels")) { toggleLabels(low.contains("aan") || low.contains("toon")); return; }
        if (low.strip().startsWith("label") && labelCommand(c, text)) return;
        // De seed van de wereld: dan weet ik waar elke biome ligt en hoef ik niet te zoeken.
        var sd = java.util.regex.Pattern.compile("(?i)^(?:onthoud )?(?:de )?seed\\s*(?:is|=|:)?\\s*(-?\\d{1,19})$").matcher(text.strip());
        if (sd.matches()) {
            try { memory.seed(Long.parseLong(sd.group(1))); } catch (NumberFormatException e) { tell("Dat is geen geldige seed."); return; }
            Biomes.use(memory.seed());
            var p = c.player.blockPosition(); String real = c.level.getBiome(p).unwrapKey().map(k -> k.identifier().getPath()).orElse("");
            tell("Seed onthouden. Ik controleer of hij klopt met de biome hier.");
            Biomes.biomeAt(dim.endsWith("the_nether"), p.getX(), p.getY(), p.getZ()).whenComplete((b, e) -> c.execute(() -> tell(e != null || b == null || b.isEmpty() ? "Ik kon de seed niet controleren." : b.equals(real) ? "De seed klopt: hier is " + real + ". Materialen die ik niet zie, zoek ik nu in de juiste biome."
                : "Let op: volgens de seed is hier " + b + ", maar ik sta in " + real + ". Sta je op de rand van een biome, probeer het dan ergens anders.")));
            return;
        }
        // Opslag naast een farm met lava: jij keurt die kisten goed (2-1: de volle kist van de cobblestone farm sloeg hij over).
        var lavaOk = LavaOk.lees(low);
        if (lavaOk != null) {
            LavaOk.zet(dim, lavaOk); Skills.Open.UNREACHABLE.removeIf(q -> LavaOk.mag(dim, q.getX(), q.getY(), q.getZ()));
            tell(lavaOk.aan() ? "Goed, uit die kisten pak ik, ook al is er lava in de buurt." : "Goed, daar blijf ik weer weg."); return;
        }
        // Een overgeslagen item weer aanzetten: ook zonder lopende lijst, meteen en zonder taalmodel.
        String weer = Gather.unskipText(low), weerId = weer == null ? null : Gather.itemId(weer);
        if (weerId != null) {
            var g = Gather.current; boolean loopt = g != null && !g.isFinished();
            int n = Gather.unskipSaved(weerId); if (loopt) g.setSkip(weerId, false);
            lastLists = Map.of();
            tell(weer + (loopt ? " doe ik weer mee op de lijst." : n > 0 ? " staat weer aan voor de volgende keer dat de lijst loopt." : " stond niet op overslaan.")); return;
        }
        // Zelf ingrijpen terwijl hij bezig is ("andere plek", "kom eruit"): hij doet het en leert ervan.
        var fix = Coach.command(low);
        if (fix != null && brain.active() && !brain.paused()) { tell(brain.teach(c, fix) ? "Ik doe het: " + fix.uitleg + ". Helpt het, dan doe ik dit de volgende keer zelf." : "Dat kan hier nu niet."); return; }
        if (low.strip().matches("hulplijst|wat (kan|lukt|lukte) (je )?(nog )?niet( zelf)?\\??")) {
            var ps = brain.coach.problems();
            if (ps.isEmpty()) tell("Er staat niets op de hulplijst.");
            else { tell("Dit kreeg ik nog niet zelf opgelost:"); ps.stream().limit(8).forEach(x -> tell(" - " + x)); tell("Zie je het gebeuren, zeg dan bijvoorbeeld \"" + prefix() + " andere plek\", \"" + prefix() + " kom eruit\" of \"" + prefix() + " sla dit item over\"."); }
            return;
        }
        // Meekijken = alleen kijken: wat er liep stopt, en zolang hij meekijkt drukt hij zelf niets in.
        // Uitleg zonder taalmodel: "onthoud dat ...", "weet dat ...", "uitleg: ...". Hij doet er niets mee behalve onthouden.
        var un = java.util.regex.Pattern.compile("(?i)^(?:onthoud|weet|vergeet niet|denk eraan|let erop)(?: wel| even| goed)*,?\\s+dat\\s+(.+)$|^(?:uitleg|info|regel|ter info)\\s*:\\s*(.+)$").matcher(text.strip());
        if (un.matches() && !text.strip().matches("(?s).*[.!?;\\n]\\s+\\S.*")) {
            String n = (un.group(1) != null ? un.group(1) : un.group(2)).strip();
            memory.note(n);
            tell("Onthouden: " + n + ". Ik houd er voortaan rekening mee. (\"" + prefix() + " uitleg\" laat zien wat ik weet.)");
            return;
        }
        if (low.strip().matches("(uitleg|wat heb ik je uitgelegd|wat weet je|wat heb je onthouden)\\??")) {
            var ns = memory.notes();
            if (ns.isEmpty()) tell("Je hebt me nog niets uitgelegd. Zeg bijvoorbeeld \"" + prefix() + " onthoud dat in de kist bij de deur mijn bouwblokken zitten\".");
            else { tell("Wat je me uitlegde:"); for (int i = 0; i < ns.size(); i++) tell(" " + (i + 1) + ". " + ns.get(i)); tell("Wissen: \"" + prefix() + " vergeet uitleg <nummer>\" of \"" + prefix() + " vergeet alle uitleg\"."); }
            return;
        }
        var vu = java.util.regex.Pattern.compile("(?i)^vergeet (?:uitleg|regel) (\\d+)$").matcher(low.strip());
        if (vu.matches()) { int i = Integer.parseInt(vu.group(1)) - 1; tell(memory.forgetNote(i) ? "Uitleg " + (i + 1) + " vergeten." : "Die uitleg ken ik niet."); return; }
        if (low.strip().matches("vergeet (alle|al je|al mijn) uitleg")) { memory.forgetNotes(); tell("Alle uitleg vergeten."); return; }
        var go = Escort.parse(text);
        if (go != null) { quietForWatch(c); startEscort(c, go); return; }
        var klus = Approach.parse(text);
        if (klus != null) { quietForWatch(c); startJob(c, klus); return; }
        if (Approach.watching(text)) {
            quietForWatch(c);
            String what = Approach.watchTopic(text);
            String sel = what.matches(".*\\b(minihud|mini hud|box)\\b.*") ? "minihud" : what.matches(".*\\b(litematica|schematic|selectie)\\b.*") ? "litematica" : "";
            startJob(c, new Approach.Intent("", what.isEmpty() ? "iets doet" : what, sel));
            return;
        }
        if (Gesprek.voortgang(text)) { String v = voortgang(); Log.d("GESPREK", text + " → " + v); tell(v); return; }
        // Alleen een los kort commando geldt meteen. Gezien 24-12: "stop de materials in shulkers en dan weer in een kist" stopte alles.
        String kort = Gesprek.kort(text);
        if (kort != null && pendingPlan == null && (kort.equals("ja") || kort.equals("nee"))) kort = null; // antwoord op iets wat ik zei
        String[] w = kort != null ? new String[] { kort.equals("hoek wis") ? "hoek" : kort } : Gesprek.beheer(text) ? low.strip().split("\\s+", 2) : new String[] { "(gesprek)" };
        String arg = "hoek wis".equals(kort) ? "wis" : w.length > 1 ? text.strip().split("\\s+", 2)[1] : "";
        switch (w[0]) {
            case "", "hulp", "help" -> tell("Zeg in gewone taal wat ik moet doen, bijvoorbeeld \"" + prefix() + " hak 64 stammen\". Verder: stop, pauze, verder, overslaan, ja, nee, \"dit is mijn nieuwe base\", \"ik ga naar <plek> (voor ...), kijk je mee\", \"ik ga <klus>\", klaar, onthoud <naam>, vergeet <naam>, \"onthoud dat ...\" (uitleg), uitleg, vergeet uitleg <nr>, plekken, hoek, opname aan/uit/weg, server toestaan/weigeren, status.");
            case "stop" -> { rij.wis(); stopAll(c, "Gestopt."); }
            case "pauze" -> brain.pause("Gepauzeerd. Zeg \"" + prefix() + " verder\" om door te gaan.");
            case "verder" -> {
                // Ook na opnieuw opstarten: een gear-opdracht die nog niet af was, staat op schijf.
                var open = brain.active() || brain.lost(server) != null ? null : GearSet.open(server);
                if (open != null) start(c, new Plan(List.of(open), "", null));
                else if (!brain.active() && brain.lost(server) == null && !rij.leeg()) { rij.vrij(); volgende(c); }
                else if (brain.active() || !brain.resumeLost(server, memory)) brain.resume();
            }
            case "overslaan" -> brain.skip();
            case "ja" -> {
                if (pendingPlan == null) { tell("Er wacht geen plan op bevestiging."); return; }
                if (watchOnly()) { pendingPlan = null; tell("Ik kijk alleen mee, dus ik doe zelf niets. Zeg \"" + prefix() + " klaar\" en geef dan je opdracht."); return; }
                var p = pendingPlan; pendingPlan = null;
                if (agent != null) { agent.riskOk = true; agent.running = true; }
                begin(c, p);
            }
            case "nee" -> { if (pendingPlan != null) { pendingPlan = null; straks = null; tell("Oké, niet uitgevoerd."); if (agent != null) { agent = null; tell("Ik stop met dit doel."); } } }
            case "onthoud" -> {
                if (arg.isBlank()) { tell("Zeg \"" + prefix() + " onthoud <naam>\"."); return; }
                if (baseOrder(c, arg)) return;
                // "onthoud birch op -1960 70 -2499": een plek op afstand (bv. een biome van Chunkbase), zonder er te staan.
                var far = java.util.regex.Pattern.compile("(?i)^(.+?)\\s+(?:op|bij)\\s+(-?\\d+)[ ,]+(-?\\d+)[ ,]+(-?\\d+)$").matcher(arg.strip());
                if (far.matches()) {
                    String n2 = Plan.name(far.group(1));
                    memory.remember(n2, dim, Integer.parseInt(far.group(2)), Integer.parseInt(far.group(3)), Integer.parseInt(far.group(4)), System.currentTimeMillis());
                    tell("Onthouden: " + n2 + " op " + far.group(2) + " " + far.group(3) + " " + far.group(4) + " (" + dim.replace("minecraft:", "") + ").");
                    return;
                }
                String n = Plan.name(arg.replaceFirst("(?i)^(dit|deze plek)\\s+als\\s+", ""));
                var p = c.player.blockPosition();
                memory.remember(n, dim, p.getX(), p.getY(), p.getZ(), System.currentTimeMillis());
                var sp = spotNow(c, "", "");
                var old = memory.spot(n);
                if (old != null && old.dim().equals(dim) && Math.hypot(old.x() - sp.x(), old.z() - sp.z()) < 2) sp = new Memory.Spot(sp.dim(), sp.x(), sp.y(), sp.z(), sp.yaw(), sp.pitch(), sp.houding(), old.actie(), old.effect(), old.gezien(), sp.laatst());
                memory.spot(n, sp);
                tell("Onthouden: " + n + " op " + p.toShortString() + " (" + sp.houding() + ", kijkrichting " + Math.round(sp.yaw()) + "/" + Math.round(sp.pitch()) + "). Wat je hier doet, leer ik vanzelf.");
            }
            case "vergeet" -> tell(memory.forget(Plan.name(arg)) ? "Vergeten: " + arg + "." : "Die plek kende ik niet.");
            case "plekken" -> tell(memory.places().isEmpty() ? "Nog geen plekken. Zeg \"" + prefix() + " onthoud <naam>\"." :
                String.join(", ", memory.places().entrySet().stream().map(e -> e.getKey() + " (" + e.getValue().x() + " " + e.getValue().y() + " " + e.getValue().z() + ")").toList()));
            case "hoek" -> { if (arg.equals("wis")) { cornerA = cornerB = null; tell("Hoeken gewist."); } else corner(c); }
            case "opname" -> {
                if (arg.startsWith("aan")) toggleRecording(c, true);
                else if (arg.startsWith("uit")) toggleRecording(c, false);
                else if (arg.startsWith("weg")) {
                    int m = 5;
                    try { m = Math.max(1, Math.min(60, Integer.parseInt(arg.replaceAll("\\D", "")))); } catch (NumberFormatException ignored) {}
                    discard(m);
                } else {
                    var r = Recorder.current();
                    tell(r == null ? "Opname staat uit." : "Opname loopt in " + r.dir() + ": " + (r.bytes() >> 20) + " MB ongecomprimeerd deze sessie, nu: " + r.label().name().toLowerCase(Locale.ROOT)
                        + (r.activeModules().isEmpty() ? "" : ", modules aan: " + String.join(", ", r.activeModules())) + ".");
                }
            }
            case "server" -> {
                if (kind.equals("singleplayer")) { tell("In singleplayer is de AI altijd toegestaan."); return; }
                if (arg.startsWith("toestaan")) { cfg.toegestaneServers.add(server); Config.write(configDir.resolve("instellingen.json"), cfg); tell("Deze server staat nu toe dat de AI speelt. Gebruik dit alleen waar de eigenaar dat goedvindt."); }
                else if (arg.startsWith("weigeren")) { cfg.toegestaneServers.remove(server); Config.write(configDir.resolve("instellingen.json"), cfg); brain.stop("AI uitgezet voor deze server."); }
                else tell(allowed() ? "AI is hier toegestaan." : "AI staat hier uit.");
            }
            case "web", "dashboard", "webinterface" -> openWeb(c);
            case "stijl" -> {
                if (arg.startsWith("leer") || arg.startsWith("opnieuw")) learnStyle(true);
                else { var s = Style.current().summary(); tell(((int) s.get("minuten")) == 0 ? "Nog geen stijl geleerd; dat gebeurt vanzelf als er opnames zijn. \"" + prefix() + " stijl leren\" doet het nu."
                    : "Stijl uit " + s.get("minuten") + " minuten spelen en " + s.get("draaien") + " draaien: je draait " + s.get("snelheid") + "% van de resterende hoek per tick, hooguit " + s.get("maxDraai") + "°, en sprint " + s.get("sprint") + "% van de tijd."); }
            }
            case "model" -> {
                if (arg.startsWith("install")) installModel();
                else tell("Taalmodel: " + (cfg.model.isBlank() ? "kiest zelf het beste geïnstalleerde model" : cfg.model) + " op " + cfg.adres
                    + ". \"" + prefix() + " model installeren\" downloadt " + Planner.RECOMMENDED + " in Ollama.");
            }
            case "status" -> tell((brain.active() ? brain.status() : "Geen taak.") + " • geheugen: " + memory.places().size() + " plekken, "
                + memory.chests().size() + " kisten, " + memory.chunkCount() + " chunks • opname " + (Recorder.recording() ? "aan" : "uit")
                + " • taalmodel " + cfg.adres + (cfg.model.isBlank() ? "" : " (" + cfg.model + ")"));
            default -> plan(c, text, source);
        }
    }

    /** "dit is mijn nieuwe base": vanaf nu werk ik daar (kistenrij, eigen opslag, afleveren). Zo is er niets vast aan één base of server. */
    private boolean baseOrder(Minecraft c, String text) {
        try {
            var o = Plan.baseOrder(text); if (o == null) return false;
            String dim = c.level.dimension().identifier().toString(), n = o.naam();
            if (o.vraag()) {
                String h = memory.homeName(dim); var p = h == null ? null : memory.place(h);
                tell(p == null ? "Ik ken hier nog geen base. Ga er staan en zeg \"" + prefix() + " dit is mijn nieuwe base\"." : "Je base is " + h + " op " + p.x() + " " + p.y() + " " + p.z() + ".");
                return true;
            }
            if (o.bekend()) {
                var p = memory.place(n);
                if (p == null) { tell("De plek " + n + " ken ik niet. Ga er staan en zeg \"" + prefix() + " dit is mijn nieuwe base\"."); return true; }
                if (!p.dim().equals(dim)) { tell(n + " ligt in een andere dimensie (" + p.dim().replace("minecraft:", "") + "). Zeg het daar nog eens."); return true; }
            } else {
                var me = c.player.blockPosition();
                int x = o.plek() == null ? me.getX() : o.plek().x(), y = o.plek() == null ? me.getY() : o.plek().y(), z = o.plek() == null ? me.getZ() : o.plek().z();
                if (n == null) n = memory.baseName(dim, x, y, z);
                memory.remember(n, dim, x, y, z, System.currentTimeMillis());
            }
            memory.chooseHome(n); saveMemory(false);
            var p = memory.place(n);
            tell("Je base is nu " + n + " op " + p.x() + " " + p.y() + " " + p.z() + ". Nieuwe kisten en mijn eigen opslag komen voortaan daar; wat ik van andere plekken weet, blijft bewaard.");
        } catch (IllegalArgumentException e) { tell(e.getMessage()); }
        return true;
    }
    private void plan(Minecraft c, String text, String source) {
        // Een nieuwe opdracht van jou: dan is het meekijken voorbij (wat ik zag wordt opgeslagen), en ga ik aan de slag.
        if (watchOnly()) { tell("Ik stop met meekijken en ga aan de slag."); endWatch(); }
        if (!allowed()) { tell("AI-opdrachten staan uit op deze server. Zeg \"" + prefix() + " server toestaan\" als bots hier mogen."); return; }
        if (lastQuestion == null && baseOrder(c, text)) return; // alleen onthouden, dus ook tijdens een klus
        tekstNu = text;
        if (thinking != null) { if (nogTeDoen.size() < 8) nogTeDoen.addLast(new String[] { text, source }); return; } // hij typte door: straks op volgorde
        // Een losse, duidelijke opdracht herken ik meteen, zonder taalmodel. Een gesprek, of iets nieuws terwijl er al iets loopt, niet.
        // Ligt er alleen nog iets van vorige keer in de wachtrij, dan wel (30-12: het taalmodel pakte daardoor een oude opdracht in plaats van de gevraagde).
        boolean praat = Gesprek.praat(text) || lastQuestion != null || brain.active() && !source.equals("extern");
        if (!praat && quick(c, text)) return;
        // Antwoord op een vraag van de AI die zelf speelt.
        if (agent != null && agent.waiting) { agent.waiting = false; agent.answer = text; lastQuestion = null; askAgent(c); return; }
        // Verder speelt de AI zelf: het taalmodel kiest stap voor stap, ziet wat er gebeurt en past zich aan.
        var zelf = java.util.regex.Pattern.compile("(?i)^(?:zelf|speel zelf|speel|probeer zelf)[:,]?\\s+(.+)$").matcher(text.strip());
        if (zelf.matches()) { startAgent(c, zelf.group(1)); return; }
        if (cfg.stapVoorStap) { startAgent(c, text); return; }
        String cmd = lastQuestion != null ? "(antwoord op jouw vraag \"" + lastQuestion + "\") " + text : text;
        lastQuestion = null;
        thinkingFor = text; retries = 0; pratend = true;
        thinking = planner.praat(cfg, gespreksSituatie(c), cmd);
    }
    /** Herkent een losse opdracht zonder taalmodel. Onwaar: dan is het iets voor het gesprek. */
    private boolean quick(Minecraft c, String text) {
        // "Mine het gebied in de minihud box uit" en dergelijke: direct, zonder taalmodel.
        String quick = lastQuestion == null ? Plan.quickArea(text) : null;
        if (quick != null) {
            try { String fl = Plan.fluidIn(text); start(c, fl == null ? Plan.area(quick, context(c)) : Plan.area(quick, fl, context(c))); }
            catch (IllegalArgumentException e) { tell(e.getMessage()); }
            return true;
        }
        // "craft alle items van deze schematic": direct, zonder taalmodel.
        var mineOrder = lastQuestion == null ? Plan.mineOrder(text) : null;
        if (mineOrder != null) { start(c, new Plan(List.of(mineOrder), "", null)); return true; }
        Plan.Step ownStore = lastQuestion == null ? Plan.ownStoreOrder(text) : null;
        if (ownStore == null) ownStore = Plan.ownGearOrder(text);
        if (ownStore == null && lastQuestion == null) ownStore = Plan.mendOrder(text);
        if (ownStore != null) { start(c, new Plan(List.of(ownStore), "", null)); return true; }
        try { var piece = lastQuestion == null ? Plan.pieceOrder(text) : null; if (piece != null) { start(c, new Plan(List.of(piece), "", null)); return true; } }
        catch (IllegalArgumentException e) { tell(e.getMessage()); return true; }
        var gearOrder = lastQuestion == null ? Plan.gearOrders(text) : List.<Plan.Step>of();
        if (!gearOrder.isEmpty()) { start(c, new Plan(gearOrder, "", null)); return true; }
        if (lastQuestion == null && text.toLowerCase(java.util.Locale.ROOT).matches("(maak |craft )?(nieuwe |mijn |een )?(uitrusting|diamond set)( maken)?[.!]?")) { start(c, new Plan(List.of(new Plan.Uitrusting()), "", null)); return true; }
        if (lastQuestion == null && text.toLowerCase(java.util.Locale.ROOT).strip().matches("(boeken|books) enchanten( en op de gear zetten)?[.!]?")) { start(c, new Plan(List.of(new Plan.Boeken(false)), "", null)); return true; }
        if (lastQuestion == null && text.toLowerCase(java.util.Locale.ROOT).strip().matches("(boeken|books) op (de |mijn )?gear( zetten)?[.!]?")) { start(c, new Plan(List.of(new Plan.Boeken(true)), "", null)); return true; }
        var verkoopM = java.util.regex.Pattern.compile("verkoop (?:voor )?(\\d{1,4}) (?:emeralds? )?(?:aan |met )?([a-z_]+)[.!]?").matcher(text.toLowerCase(java.util.Locale.ROOT).strip());
        if (lastQuestion == null && verkoopM.matches()) { start(c, new Plan(List.of(new Plan.Verkoop(Integer.parseInt(verkoopM.group(1)), verkoopM.group(2))), "", null)); return true; }
        var koopM = java.util.regex.Pattern.compile("koop (\\d{1,2}) ([a-z_]+)(?: (\\d))?[.!]?").matcher(text.toLowerCase(java.util.Locale.ROOT).strip());
        if (lastQuestion == null && koopM.matches()) { start(c, new Plan(List.of(new Plan.Koop(Integer.parseInt(koopM.group(1)), koopM.group(2), koopM.group(3) == null ? 0 : Integer.parseInt(koopM.group(3)))), "", null)); return true; }
        var gangM = java.util.regex.Pattern.compile("(?:ga |graaf )?door (?:een |de )?gang naar (-?\\d+) (-?\\d+) (-?\\d+)[.!]?").matcher(text.toLowerCase(java.util.Locale.ROOT).strip());
        if (lastQuestion == null && gangM.matches()) { start(c, new Plan(List.of(new Plan.Gang(Integer.parseInt(gangM.group(1)), Integer.parseInt(gangM.group(2)), Integer.parseInt(gangM.group(3)))), "", null)); return true; }
        if (lastQuestion == null && text.toLowerCase(java.util.Locale.ROOT).matches("(maak |upgrade )?(de |mijn )?(gear )?(naar )?netherite( gear| maken| upgraden)?[.!]?")) { start(c, new Plan(List.of(new Plan.Netherite()), "", null)); return true; }
        if (lastQuestion == null && Plan.quickMaterials(text)) { var mat = Plan.materials(text); start(c, new Plan(List.of(mat), mat.titel() + ".", null)); return true; }
        // "gebruik xp farm": een bekende farm direct, zonder taalmodel.
        var gm = java.util.regex.Pattern.compile("(?i)^gebruik (?:de |mijn )?(.+?)(?: (\\d+) ?min(?:uten)?)?$").matcher(text.trim());
        if (lastQuestion == null && gm.matches() && memory.spot(Plan.name(gm.group(1))) != null) {
            start(c, new Plan(List.of(new Plan.GebruikFarm(Plan.name(gm.group(1)), gm.group(2) == null ? 5 : Math.max(1, Math.min(120, Integer.parseInt(gm.group(2)))))), "", null));
            return true;
        }
        // "ga naar <plek of waypoint>" en "maak een iron pickaxe": direct, zonder taalmodel (snel en voorspelbaar).
        if (lastQuestion == null && (agent == null || !agent.waiting)) {
            String go = Plan.quickGo(text);
            if (go != null) {
                var at = Plan.coords(go);
                if (at != null) { start(c, new Plan(List.of(new Plan.GaNaar(null, at, true)), "", null)); return true; }
                // "ga naar de nether": dat is een dimensie, geen plek. Naar het dichtstbijzijnde portaal (gezien 24-12: hij vloog
                // naar timons waypoint "nether mob switch", 90.000 blokken ver in de overworld).
                if (go.matches("(?:the\\s+)?(?:nether|overworld|end)")) go = "nether portal";
                var pos = context(c).place(go);
                if (pos != null) { start(c, new Plan(List.of(new Plan.GaNaar(go, pos)), "", null)); return true; }
            }
            // "pakket 84 tot 87": deze shulkers zijn klaargezette sets, geen voorraad voor een volgende opdracht ("geen pakket 85" haalt het weg).
            var pk = java.util.regex.Pattern.compile("(?i)^(geen\\s+)?pakket(?:ten)?\\s+(.+?)(?:\\s+(?:is|zijn)?\\s*(?:voor|van)\\s+(?:de\\s+)?(?:schematic\\s+)?(.+))?$").matcher(text.strip());
            if (pk.matches()) {
                var ids = new ArrayList<String>();
                for (var part : pk.group(2).split("\\s*(?:,|\\ben\\b)\\s*")) {
                    var r = java.util.regex.Pattern.compile("(?i)^(\\d+)\\s+tot\\s+(\\d+)$").matcher(part.strip());
                    if (r.matches()) for (int k = Integer.parseInt(r.group(1)); k <= Math.min(Integer.parseInt(r.group(2)), Integer.parseInt(r.group(1)) + 200); k++) ids.add(String.valueOf(k));
                    else if (!part.isBlank()) ids.add(part.strip().toLowerCase(java.util.Locale.ROOT));
                }
                for (var id : ids) { if (pk.group(1) == null && pk.group(3) != null) memory.packetOf(id, pk.group(3).strip()); else memory.packet(id, pk.group(1) == null); }
                tell((pk.group(1) == null ? "Pakket (geen voorraad): shulker " : "Weer gewone voorraad: shulker ") + String.join(", ", ids) + ".");
                return true;
            }
            // "ruim lege shulkers op": lege shulkers die ergens neergezet staan en die ik niet ken (bijvoorbeeld door een
            // mislukte plaatsing), binnen 24 blokken, weer oppakken. Alleen lege, nooit die met een ID of label.
            if (text.strip().matches("(?i)(ruim\\s+)?(de\\s+)?lege\\s+shulkers?(boxen|boxes)?\\s+(op(ruimen)?|in de buurt)")) {
                var me = c.player.blockPosition(); var steps = new ArrayList<Plan.Step>(); var where = new ArrayList<String>();
                String dim = c.level.dimension().identifier().toString();
                for (var q : BlockPos.betweenClosed(me.offset(-24, -8, -24), me.offset(24, 8, 24))) {
                    if (!(c.level.getBlockEntity(q) instanceof net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity sb) || !sb.isEmpty()) continue;
                    if (memory.shulkerAt(dim, q.getX(), q.getY(), q.getZ()) != null || !memory.label(dim, q.getX(), q.getY(), q.getZ()).equals("opslag")) continue;
                    steps.add(new Plan.Breek(new Plan.Pos(q.getX(), q.getY(), q.getZ()))); where.add(q.toShortString());
                    if (steps.size() >= 8) break;
                }
                if (steps.isEmpty()) { tell("Ik zie geen lege, onbekende shulkers binnen 24 blokken."); return true; }
                tell("Lege shulkers gevonden op: " + String.join("; ", where) + ".");
                if (text.toLowerCase(java.util.Locale.ROOT).contains("op")&& !text.toLowerCase(java.util.Locale.ROOT).contains("in de buurt")) start(c, new Plan(steps, "Lege shulkers oppakken", null));
                return true;
            }
            var brk = java.util.regex.Pattern.compile("(?i)^\\s*(?:breek|sloop|mijn)\\s+(?:het\\s+|dat\\s+|de\\s+)?(?:blok\\s+|shulker\\s+|cobweb\\s+)?(?:(?:op|bij)\\s+)?(-?\\d+)[ ,]+(-?\\d+)[ ,]+(-?\\d+)\\s*$").matcher(text);
            if (text.toLowerCase(java.util.Locale.ROOT).strip().replaceAll("[.!?]+$", "").matches("trek (?:je |jouw |de )?(?:armor|gear|harnas|uitrusting)(?: weer)? aan|(?:je |jouw |de )?(?:armor|gear|harnas|uitrusting)(?: weer)? aan(?:trekken|doen)")) {
                start(c, new Plan(List.of(new Plan.Aantrekken()), "", null)); return true;
            }
            // "haal je spullen op": naar de plek waar ik het laatst doodging (die onthoudt het spel zelf).
            if (text.toLowerCase(java.util.Locale.ROOT).strip().replaceAll("[.!?]+$", "").matches("haal (?:je|jouw) spullen (?:weer )?op|(?:je|jouw) spullen ophalen")) {
                var gp = c.player.getLastDeathLocation();
                if (gp.isEmpty() || !gp.get().dimension().equals(c.level.dimension())) { tell("Ik weet niet waar ik doodging (of het is in een andere dimensie)."); return true; }
                var q = gp.get().pos();
                start(c, new Plan(List.of(new Plan.Terughalen(new Plan.Pos(q.getX(), q.getY(), q.getZ()))), "", null)); return true;
            }
            if (text.toLowerCase(java.util.Locale.ROOT).strip().replaceAll("[.!?]+$", "").matches("ruim (?:de |je |mijn |alle )?(?:test ?kisten|test ?spullen|testkisten)(?: op)?|(?:test ?kisten|test ?spullen) opruimen")) {
                start(c, new Plan(List.of(new Plan.TestOpruimen()), "", null)); return true;
            }
            if (Plan.chestsOrder(text)) { start(c, new Plan(List.of(new Plan.KistenOpruimen()), "", null)); return true; }
            var tidy = java.util.regex.Pattern.compile("ruim (?:de |je |mijn )?(?:base1?|basis|spullen|shulkers?|rommel)( [0-9][0-9 ,en]*)?(?: bij de base1?)? op( [0-9][0-9 ,en]*)?|base1? opruimen|opruimen base1?").matcher(text.toLowerCase(java.util.Locale.ROOT).strip());
            if (tidy.matches()) {
                var ids = new ArrayList<String>(); for (int gi = 1; gi <= 2; gi++) if (tidy.group(gi) != null) for (var m = java.util.regex.Pattern.compile("\\d+").matcher(tidy.group(gi)); m.find(); ) ids.add(m.group());
                start(c, new Plan(List.of(new Plan.BaseOpruimen(ids)), "", null)); return true;
            }
            // "zet shulker 269 in kist test11": het label niet aan het taalmodel overlaten (die liet het weg, 25-12).
            var shTo = java.util.regex.Pattern.compile("(?i)^\\s*(?:zet|leg|doe|stop)\\s+(?:de\\s+)?shulker\\s*#?(\\d+)\\s+in\\s+(?:de\\s+)?kist\\s+(?:bij\\s+|op\\s+)?(.+?)\\s*$").matcher(text);
            if (shTo.matches()) { start(c, new Plan(List.of(new Plan.Leg("shulker#" + shTo.group(1), shTo.group(2), 1)), "", null)); return true; }
            // "leg 6 cobweb in de kist bij x y z": de coördinaten niet aan het taalmodel overlaten (die raakte ze kwijt, 25-12).
            var legAt = java.util.regex.Pattern.compile("(?i)^\\s*(?:leg|doe|stop)\\s+(?:(\\d+)\\s+)?(?:x\\s*)?([a-z_:]+?)\\s+in\\s+de\\s+kist\\s+(?:bij|op)\\s+(-?\\d+)[ ,]+(-?\\d+)[ ,]+(-?\\d+)\\s*$").matcher(text);
            if (legAt.matches() && BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(legAt.group(2).replace("minecraft:", "")))) {
                int n = legAt.group(1) == null ? 0 : Integer.parseInt(legAt.group(1));
                start(c, new Plan(List.of(new Plan.Leg(legAt.group(2).replace("minecraft:", ""), legAt.group(3) + " " + legAt.group(4) + " " + legAt.group(5), n)), "", null)); return true;
            }
            // Jij noemt zelf het blok: geen "ja" nodig (gezien 25-12: elke cobweb vroeg om bevestiging).
            if (brk.matches()) { var bp = new Plan(List.of(new Plan.Breek(new Plan.Pos(Integer.parseInt(brk.group(1)), Integer.parseInt(brk.group(2)), Integer.parseInt(brk.group(3))))), "", null);
                if (watchOnly()) tell("Ik kijk alleen mee, dus ik doe zelf niets."); else begin(c, bp); return true; }
            var back = Plan.quickShulkerBack(text);
            if (back != null) { start(c, new Plan(List.of(back), "", null)); return true; }
            var sm = Plan.quickSmelt(text);
            if (sm != null) { start(c, sm); return true; }
            var mv = Plan.quickMove(text);
            if (mv != null && BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(mv.item()))) { start(c, new Plan(List.of(mv), "", null)); return true; }
            var farm = Plan.quickFarm(text);
            if (farm != null && BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(farm.item()))) { start(c, new Plan(List.of(farm), "", null)); return true; }
            var lst = Plan.quickList(text);
            if (lst != null) { start(c, new Plan(List.of(lst), "", null)); return true; }
            var col = Plan.quickCollect(text);
            if (col != null) { start(c, new Plan(List.of(col), "", null)); return true; }
            var mk = Plan.quickCraft(text, context(c));
            if (mk != null) { start(c, Plan.withDestination(new Plan(List.of(mk), "", null), text)); return true; }
        }
        return false;
    }

    // ------------------------------------------------------------------ gesprek en wachtrij
    private Wachtrij rij = new Wachtrij(); private String rijVan = "";
    private boolean pratend;
    /** Wat jij typte terwijl ik nog over het vorige bericht nadacht: {tekst, bron}. */
    private final ArrayDeque<String[]> nogTeDoen = new ArrayDeque<>();
    /** Hoe een plan dat op "ja" wacht begint: "nu", "erna" of "in_plaats_van", met de naam en de stappen als JSON. */
    private String[] straks; private Plan straksVan;
    private Path rijBestand() { return dataDir.resolve("geheugen").resolve(rijVan + "-wachtrij.json"); }
    private void rijOpslaan() {
        if (rijVan.isEmpty()) return;
        String json = rij.toJson(lopend); Path f = rijBestand();
        saver.execute(() -> { try { Files.createDirectories(f.getParent()); Files.writeString(f, json); } catch (IOException e) { LOG.warn("Wachtrij niet opgeslagen", e); } });
    }
    /** Een plan begint. Loopt er al iets, dan gaat dat opzij en komt het daarna vanzelf terug. */
    private void begin(Minecraft c, Plan p) {
        var s = p == straksVan ? straks : null; if (s != null) { straks = null; straksVan = null; }
        String wanneer = s == null ? "nu" : s[0];
        if (wanneer.equals("erna")) { rij.achteraan(new Wachtrij.Taak(s[1], "", s[2], null)); rijOpslaan(); tell("Staat in de wachtrij: " + s[1] + "."); if (!brain.active()) volgende(c); return; }
        // Een nieuwe reis vervangt de vorige reis (30-12: na een paar keer "ga naar" vloog hij terug naar een oud doel).
        if (wanneer.equals("nu") && brain.active() && agent == null && !(alleenReis(p) && alleenReis(brain.plan()))) opzij();
        lopend = new Wachtrij.Taak(s != null ? s[1] : p.uitleg() == null || p.uitleg().isBlank() ? p.steps().getFirst().titel() : p.uitleg(), s != null || tekstNu == null ? "" : tekstNu, s != null ? s[2] : "", null);
        tekstNu = null; rijOpslaan();
        brain.start(p, memory);
    }
    static boolean alleenReis(Plan p) { return p != null && !p.steps().isEmpty() && p.steps().stream().allMatch(s -> s instanceof Plan.GaNaar); }
    /** Wat nu loopt, om het na opnieuw opstarten opnieuw te kunnen beginnen (staat dan vooraan in de wachtrij). */
    private Wachtrij.Taak lopend; private String tekstNu;
    private void opzij() {
        var t = lopend; var r = brain.opzij(); if (r == null) return;
        String naam = t != null ? t.naam() : r.titel();
        rij.vooraan(new Wachtrij.Taak(naam, t == null ? "" : t.tekst(), t == null ? "" : t.json(), r)); note("Even opzij: " + naam + ".");
    }
    private void volgende(Minecraft c) {
        var t = rij.volgende();
        if (t == null) { rijOpslaan(); if (!rij.leeg()) tell("Van vorige keer ligt er nog: " + String.join(", ", rij.alles().stream().map(Wachtrij.Taak::naam).toList()) + ". Zeg \"" + prefix() + " verder\" als ik daarmee door moet gaan."); return; }
        lopend = new Wachtrij.Taak(t.naam(), t.tekst(), t.json(), null); rijOpslaan();
        if (t.rest() != null) { brain.hervat(t.rest(), memory); return; }
        if (t.json().isBlank()) { if (t.tekst().isBlank()) tell("\"" + t.naam() + "\" was half klaar, maar ik weet na het opstarten de stappen niet meer. Geef de opdracht nog een keer."); else { tekstNu = t.tekst(); if (!quick(c, t.tekst())) tell("\"" + t.naam() + "\" snap ik na het opstarten niet meer. Geef de opdracht nog een keer."); } return; }
        try { var p = Plan.parse(t.json(), context(c)); tell("Nu: " + t.naam() + "."); brain.start(p, memory); }
        catch (IllegalArgumentException e) { tell("\"" + t.naam() + "\" uit de wachtrij kan ik niet doen: " + e.getMessage()); if (!rij.leeg()) volgende(c); }
    }
    /** Hoe ver ben ik: zonder taalmodel, met de echte tellers. */
    String voortgang() {
        var sb = new StringBuilder(); var g = Gather.current;
        if (brain.active()) {
            sb.append(brain.paused() ? "Ik sta op pauze. " : "").append(g != null && g.bezig() ? g.voortgang() : brain.status() + ".").append(" Ik ben ").append(brain.bezigMs() / 60_000).append(" minuten bezig");
            var p = brain.plan(); if (p != null && p.steps().size() > 1) sb.append(" (stap ").append(Math.min(brain.step() + 1, p.steps().size())).append(" van ").append(p.steps().size()).append(")");
            sb.append('.');
        } else sb.append(thinking != null ? "Ik denk nog na over je bericht." : pendingPlan != null ? "Ik wacht op je \"ja\" om te beginnen." : "Ik doe nu niets." + (g != null ? " Het laatste was " + g.voortgang() : ""));
        if (!rij.leeg()) sb.append(" Daarna: ").append(String.join(", ", rij.alles().stream().map(Wachtrij.Taak::naam).toList())).append('.');
        return sb.toString();
    }
    /** Waar het antwoord van het taalmodel tegen wordt nagekeken. */
    private Gesprek.Stand stand() {
        String bezig = !brain.active() ? "" : (brain.plan().uitleg() == null ? "" : brain.plan().uitleg()) + " " + (Gather.current != null && Gather.current.bezig() ? Gather.current.voortgang() : "");
        var farms = new LinkedHashMap<String, Boolean>();
        for (var n : memory.spots().keySet()) farms.put(n, false);
        for (var l : memory.lessen().values()) if (l.soort().equals("farm") && l.uitvoerbaar()) farms.put(l.naam(), true);
        return new Gesprek.Stand(bezig, schematics(), farms);
    }
    private String gespreksSituatie(Minecraft c) {
        var sb = new StringBuilder(situation(c));
        sb.append("\nNu bezig: ").append(brain.active() ? (brain.plan().uitleg() == null || brain.plan().uitleg().isBlank() ? "" : brain.plan().uitleg() + " • ") + brain.status() + (brain.paused() ? " (gepauzeerd)" : "") + ", al " + brain.bezigMs() / 60_000 + " minuten" : "niets").append('\n');
        var g = Gather.current;
        if (g != null) sb.append(g.bezig() && brain.active() ? "Materialenlijst die loopt: " : "Laatste materialenlijst (loopt niet meer): ").append(g.voortgang()).append('\n');
        if (rij.leeg()) sb.append("Wachtrij: leeg\n"); else { sb.append("Wachtrij:\n"); int i = 1; for (var t : rij.alles()) sb.append(i++).append(". ").append(t.naam()).append(t.rest() != null ? " (half klaar)" : "").append('\n'); }
        var sch = schematics(); if (!sch.isEmpty()) sb.append("Schematics (nieuwste eerst): ").append(String.join(", ", sch)).append('\n');
        var lb = memory.labels(); if (!lb.isEmpty()) sb.append("Labels op kisten: ").append(String.join(", ", lb)).append('\n');
        if (!memory.targets().isEmpty()) sb.append("Kisten die je zelf voor de speler vulde (daar haal je niets uit terug, maar het is geen verbod van hem): ").append(String.join(", ", memory.targets())).append('\n');
        sb.append("Hier moet je van de speler afblijven: ").append(memory.afblijven().isEmpty() ? "nergens" : String.join(", ", memory.afblijven())).append('\n');
        synchronized (log) {
            // Wat er net gebeurde, zodat hij op "waarom deed je dat" kan antwoorden.
            var l = log.stream().filter(x -> x.wie().equals("ai")).toList();
            sb.append("Wat jij laatst meldde:\n"); for (var x : l.subList(Math.max(0, l.size() - 10), l.size())) sb.append("- ").append(x.tekst().length() > 220 ? x.tekst().substring(0, 220) + "…" : x.tekst()).append('\n');
        }
        return sb.toString();
    }
    /** Namen van de schematics in de map, nieuwste eerst. */
    static List<String> schematics() {
        Path dir = FabricLoader.getInstance().getGameDir().resolve("schematics");
        if (!Files.isDirectory(dir)) return List.of();
        try (var w = Files.walk(dir, 4)) {
            return w.filter(p -> p.toString().endsWith(".litematic")).sorted(Comparator.comparingLong((Path p) -> p.toFile().lastModified()).reversed()).limit(40).map(p -> p.getFileName().toString().replaceAll("\\.litematic$", "")).toList();
        } catch (IOException | java.io.UncheckedIOException e) { return List.of(); }
    }
    private void nieuweSchematic(String bestand) {
        String n = bestand.replaceAll("\\.litematic$", "");
        planner.gebeurd("(Ik heb net een schematic in je map gezet: " + n + ")", "Die heb ik: " + n + ".");
        tell("Schematic ontvangen: " + n + ". Zeg wat ik ermee moet doen, bijvoorbeeld \"haal de materialen van deze schematic en doe ze in shulkers in de kist " + n.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").strip().split(" ")[0] + "\".");
    }
    private void modelWeg(Throwable e) {
        var cause = e.getCause() != null ? e.getCause() : e;
        LOG.warn("Taalmodel niet bereikbaar", cause);
        boolean answered = cause.getMessage() != null && cause.getMessage().startsWith("De taalmodel-server draait");
        tell(answered ? cause.getMessage()
            : "Het taalmodel op " + planner.address(cfg) + " antwoordt niet (" + cause.getClass().getSimpleName() + (cause.getMessage() == null ? "" : ": " + cause.getMessage()) + "). Draait de server? Staat hij op een ander adres, vul dat dan in op de webinterface (F12).");
    }
    private void finishGesprek(Minecraft c, CompletableFuture<String> f) {
        String answer;
        try { answer = f.getNow(null); }
        catch (CompletionException | CancellationException e) {
            // Zonder taalmodel werken de duidelijke opdrachten nog wel.
            if (thinkingFor != null && quick(c, thinkingFor)) return;
            modelWeg(e); return;
        }
        Log.d("GESPREK", thinkingFor + " → " + answer.replaceAll("\\s+", " "));
        Gesprek.Antwoord a; var plannen = new IdentityHashMap<Gesprek.Handeling, Plan>();
        try {
            a = Gesprek.lees(answer, thinkingFor == null ? "" : thinkingFor, stand());
            // Eerst alles controleren, dan pas iets doen: anders is de helft gedaan als er een fout in zit.
            for (var h : a.doe()) if (h.op().equals("opdracht")) plannen.put(h, Plan.parse(h.o().toString(), context(c)));
        } catch (IllegalArgumentException e) {
            if (retries++ < 2) {
                note("Dat klopte niet (" + e.getMessage() + "); ik denk er nog eens over na.");
                pratend = true;
                thinking = planner.praat(cfg, gespreksSituatie(c), "(Je vorige antwoord kon niet: " + e.getMessage() + " Antwoord opnieuw, met alleen handelingen en bouwstenen die bestaan en namen uit de situatie. Kan het echt niet, zeg dan in \"zeg\" waarom.) " + thinkingFor);
                return;
            }
            tell("Dat kan ik niet: " + e.getMessage()); return;
        }
        if (!a.zeg().isBlank()) tell(a.zeg());
        if (a.doe().isEmpty() && a.zeg().endsWith("?")) lastQuestion = a.zeg();
        nuGedaan = 0;
        for (var h : a.doe()) try { doe(c, h, plannen.get(h)); } catch (IllegalArgumentException e) { tell(e.getMessage()); }
    }
    private int nuGedaan;
    private void doe(Minecraft c, Gesprek.Handeling h, Plan p) {
        switch (h.op()) {
            case "opdracht" -> {
                String naam = h.s("naam").isBlank() ? p.steps().getFirst().titel() : h.s("naam");
                var o = new JsonObject(); o.add("stappen", h.o().get("stappen")); o.addProperty("uitleg", naam);
                p = new Plan(p.steps(), naam, null);
                String wanneer = h.s("wanneer"); if (!Set.of("erna", "in_plaats_van").contains(wanneer)) wanneer = "nu";
                // Een tweede "nu" in hetzelfde bericht, of terwijl er al iets op "ja" wacht, komt erachter.
                if (pendingPlan != null) { rij.achteraan(new Wachtrij.Taak(naam, "", o.toString(), null)); rijOpslaan(); return; }
                // Twee dingen "nu" in één bericht: op volgorde, en vóór wat opzij ging.
                if (!wanneer.equals("erna")) nuGedaan++;
                if (wanneer.equals("nu") && nuGedaan > 1) { rij.opPlek(nuGedaan - 2, new Wachtrij.Taak(naam, "", o.toString(), null)); rijOpslaan(); return; }
                straks = new String[] { wanneer, naam, o.toString() }; straksVan = p;
                // Materialen halen heeft hij net zelf gevraagd: niet nog eens "ja" laten zeggen. Graven wel, dat is niet terug te draaien.
                if (p.steps().stream().anyMatch(s -> s.risico() && !(s instanceof Plan.Materialen) && !(s instanceof Plan.Pak))) start(c, p); else begin(c, p);
            }
            case "stop" -> { rij.wis(); stopAll(c, "Gestopt."); }
            case "pauze" -> brain.pause("Ik wacht.");
            case "verder" -> command(c, "verder", "gesprek");
            case "sla_stap_over" -> brain.skip();
            case "haal_weg" -> {
                String wat = h.s("wat");
                if (wat.equalsIgnoreCase("nu")) { if (brain.active()) { brain.abandon(); lopend = null; rijOpslaan(); if (!rij.leeg()) volgende(c); } return; }
                String n = rij.weg(wat);
                if (n == null) { tell("\"" + wat + "\" vind ik niet in de wachtrij."); return; }
                rijOpslaan(); note("Uit de wachtrij: " + n + ".");
            }
            case "lijst" -> {
                var g = Gather.current;
                // Geen lijst bezig maar wel "zet X weer aan": dan uit de bewaarde overslaan-lijst halen (27-12: kon niet voor de start).
                if ((g == null || g.isFinished()) && h.o().has("overslaan") && !h.ja("overslaan")) {
                    String id0 = h.s("item").contains("*") ? null : Gather.itemId(h.s("item"));
                    int n0 = Gather.unskipSaved(id0 == null ? h.s("item").toLowerCase(Locale.ROOT).replace(' ', '_') : id0);
                    note(n0 > 0 ? h.s("item") + " staat weer aan voor de volgende keer dat de lijst loopt." : h.s("item") + " stond niet op overslaan."); lastLists = Map.of(); return;
                }
                if (g == null) throw new IllegalArgumentException("Er is nu geen materialenlijst.");
                if (h.s("item").contains("*")) {
                    String wat = h.s("item").toLowerCase(Locale.ROOT).replace(' ', '_');
                    if (!wat.matches("[a-z0-9_:*]+")) throw new IllegalArgumentException("Het item " + wat + " ken ik niet.");
                    int n = 0;
                    if (!h.s("vervang").isBlank()) n = g.vervang(wat, h.s("vervang"));
                    else if (h.o().has("overslaan")) for (var i : g.passend(wat, null).keySet()) { g.setSkip(i, h.ja("overslaan")); n++; }
                    if (n == 0) tell("Op de lijst staat niets (meer) open dat lijkt op " + wat.replace("*", "") + ".");
                    lastLists = Map.of(); return;
                }
                String id = Gather.itemId(h.s("item")); if (id == null) throw new IllegalArgumentException("Het item " + h.s("item") + " ken ik niet.");
                // Bij overslaan aan/uit nooit het aantal veranderen (27-12: "zet gray_concrete weer aan" maakte van 1170 er 64).
                if (h.o().has("aantal") && !h.o().has("overslaan")) g.setWant(id, Math.max(0, h.n("aantal", 0)));
                if (h.o().has("vervang") && !h.s("vervang").isBlank()) { String to = Gather.itemId(h.s("vervang")); if (to == null || !g.substitute(id, to)) tell(id.replace("minecraft:", "") + " staat niet (meer) open op de lijst."); }
                if (h.o().has("overslaan")) g.setSkip(id, h.ja("overslaan"));
                lastLists = Map.of();
            }
            case "onthoud" -> { memory.note(h.s("tekst")); saveMemory(false); note("Onthouden: " + h.s("tekst")); }
            case "vergeet_uitleg" -> memory.forgetNote(h.n("nummer", 0) - 1);
            case "afblijven" -> afblijven(c, h);
            case "mag_weer" -> {
                String w = h.s("waarvan"); boolean weg = memory.untarget(w);
                var namen = memory.places().keySet().stream().filter(n -> n.startsWith("niet aanraken")).toList(); int i = Wachtrij.zoek(w.matches("\\d+") ? "" : w, namen);
                if (i >= 0) { memory.forget(namen.get(i)); weg = true; }
                tell(weg ? "Van " + w + " mag ik weer pakken." : "Ik bleef niet van \"" + w + "\" af.");
            }
            case "label" -> {
                var at = plekVan(h); BlockPos b = at != null ? new BlockPos(at.x(), at.y(), at.z()) : c.hitResult instanceof BlockHitResult r && r.getType() == HitResult.Type.BLOCK ? r.getBlockPos() : null;
                if (b == null || !(c.level.getBlockEntity(b) instanceof Container)) throw new IllegalArgumentException("Daar zie ik geen kist om een naam te geven. Kijk naar de kist of noem de coördinaten.");
                memory.label(dim, b.getX(), b.getY(), b.getZ(), h.s("label")); note("Kist bij " + b.toShortString() + " heet nu " + h.s("label") + ".");
            }
            case "les_verbeteren" -> verbeterLes(c, h.s("naam"), h.s("verbetering"));
            case "les_vergeten" -> vergeetLes(h.s("naam"));
            case "andere_aanpak" -> { var fix = Coach.command(h.s("wat").toLowerCase(Locale.ROOT)); if (fix == null || !brain.active() || !brain.teach(c, fix)) tell("Dat kan hier nu niet."); }
            default -> { }
        }
    }
    private static Plan.Pos plekVan(Gesprek.Handeling h) {
        if (!h.o().has("pos") || !h.o().get("pos").isJsonArray() || h.o().getAsJsonArray("pos").size() != 3) return null;
        var a = h.o().getAsJsonArray("pos"); return new Plan.Pos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
    }
    /** "Blijf van X af": een kist met die naam, of alles rond een plek. */
    private void afblijven(Minecraft c, Gesprek.Handeling h) {
        String w = h.s("waarvan"); var at = plekVan(h); int straal = h.n("straal", 0); String d = dim;
        if (at == null) {
            var p = memory.place(w.toLowerCase(Locale.ROOT)); var les = p == null ? memory.les(w) : null;
            var label = memory.labels().stream().filter(l -> Memory.sameLabel(l, w)).findFirst().orElse(null);
            if (label != null) { memory.blijfAf(label); saveMemory(false); tell("Uit de kist " + label + " pak ik niets."); return; }
            if (p != null) { at = new Plan.Pos(p.x(), p.y(), p.z()); d = p.dim(); }
            else if (les != null && les.hier() != null) { var s = les.hier(); at = new Plan.Pos((int) s.x(), (int) s.y(), (int) s.z()); d = les.dim(); }
            else if (w.matches("(?i)(hier|deze plek|dit)?")) { var b = c.player.blockPosition(); at = new Plan.Pos(b.getX(), b.getY(), b.getZ()); }
        }
        if (at == null) { memory.note("Afblijven van " + w + "."); tell("Ik weet nog niet waar \"" + w + "\" is. Noem de coördinaten, of zeg het nog eens als ik er sta, dan blijf ik er echt vanaf."); return; }
        String n = memory.verboden(w.isBlank() || w.equalsIgnoreCase("hier") ? at.x() + " " + at.z() : w, d, at.x(), at.y(), at.z(), straal > 0 ? straal : 32, System.currentTimeMillis());
        saveMemory(false);
        tell("Binnen " + (straal > 0 ? straal : 32) + " blokken van " + at + " pak ik niets (\"" + n + "\").");
    }

    // ------------------------------------------------------------------ leren van een video
    /** Voor de webinterface: waar het leren is ({"tekst":..., "bezig":true}), leeg als er niets loopt. */
    private volatile Map<String, Object> leren = Map.of();
    private void leerVideo(Minecraft c, VideoLes.Opname v) {
        if (Boolean.TRUE.equals(leren.get("bezig"))) throw new IllegalArgumentException("Ik kijk nog naar je vorige video.");
        leren = Map.of("bezig", true, "tekst", "Ik bekijk " + v.beelden().size() + " beelden uit je video…");
        String wereld = server; var mem = memory;
        // Een paar groepen tegelijk: de server kan er vier naast elkaar.
        var delen = new ArrayList<CompletableFuture<String>>();
        for (int i = 0; i < v.beelden().size(); i += VideoLes.PER_KEER) {
            int van = i, tot = Math.min(v.beelden().size(), i + VideoLes.PER_KEER);
            var beelden = new ArrayList<Map.Entry<String, String>>();
            for (int k = van; k < tot; k++) beelden.add(Map.entry(VideoLes.bijschrift(v, k), v.beelden().get(k).jpeg()));
            var wacht = delen.size() >= 3 ? delen.get(delen.size() - 3).handle((a, e) -> 0) : CompletableFuture.completedFuture(0);
            delen.add(wacht.thenCompose(x -> planner.kijk(cfg, VideoLes.KIJK, VideoLes.kijkVraag(v, van, tot), beelden)));
        }
        CompletableFuture.allOf(delen.toArray(CompletableFuture[]::new)).thenCompose(x -> {
            var antwoorden = delen.stream().map(CompletableFuture::join).toList();
            var spoor = v.spoor().size() >= 2 ? v.spoor() : VideoLes.uitAntwoorden(antwoorden, v);
            var stops = VideoLes.metGenoemd(VideoLes.stops(spoor), v.info()); String d = VideoLes.dimensie(antwoorden), twijfel = VideoLes.twijfel(v, stops);
            String gezien = String.join("", antwoorden.stream().map(a -> VideoLes.gezien(a, v)).toList());
            leren = Map.of("bezig", true, "tekst", "Ik maak er een les van…");
            return maakLes(v.naam(), v.info(), gezien, stops, d, null, null, 0).thenAccept(l -> c.execute(() -> bewaarLes(mem, wereld, VideoLes.metVraag(l, twijfel), v.spoor().size() < 2 ? null : VideoLes.weg(spoor), false)));
        }).whenComplete((x, e) -> { if (e != null) lesMislukt(c, e); });
    }
    /** Vraagt de les; is het antwoord geen goede JSON, dan nog één keer. */
    private CompletableFuture<VideoLes.Les> maakLes(String naam, String info, String gezien, List<VideoLes.Stop> stops, String d, String vorige, String verbetering, int keer) {
        return planner.once(cfg, VideoLes.LES, VideoLes.lesVraag(naam, info, gezien, stops, vorige, verbetering)).thenCompose(a -> {
            Log.d("LES", a.replaceAll("\\s+", " "));
            try { return CompletableFuture.completedFuture(VideoLes.maak(a, naam, info, gezien, stops, d, id -> BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(id)), System.currentTimeMillis())); }
            catch (RuntimeException e) { return keer < 1 ? maakLes(naam, info, gezien, stops, d, vorige, verbetering, keer + 1) : CompletableFuture.failedFuture(e); }
        });
    }
    private void lesMislukt(Minecraft c, Throwable e) {
        var t = e; while (t.getCause() != null && t instanceof CompletionException) t = t.getCause();
        String why = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage(); LOG.warn("Les maken mislukt", e);
        leren = Map.of("bezig", false, "fout", true, "tekst", "Dat lukte niet: " + why);
        c.execute(() -> tell("Van je video leren lukte niet: " + why));
    }
    private void bewaarLes(Memory mem, String wereld, VideoLes.Les l, List<int[]> weg, boolean beter) {
        if (mem != memory || !wereld.equals(server)) { leren = Map.of("bezig", false, "fout", true, "tekst", "Je bent van wereld gewisseld; geef de video daar nog een keer."); return; }
        try { mem.les(l, weg, System.currentTimeMillis()); } catch (IllegalArgumentException e) { lesMislukt(Minecraft.getInstance(), e); return; }
        if (weg != null && weg.size() > 1) Routes.current().addTrail(l.dim(), weg);
        saveMemory(false);
        leren = Map.of("bezig", false, "tekst", (beter ? "Verbeterd: " : "Geleerd: ") + l.naam());
        String s = (beter ? "Verbeterd: " : "Geleerd: ") + l.naam() + ". " + l.samenvatting();
        if (!l.vragen().isEmpty()) s += " Nog onduidelijk voor mij: " + String.join(" ", l.vragen());
        tell(s + (l.uitvoerbaar() ? " Zeg \"gebruik " + l.naam() + "\" en ik doe het; heb ik het ergens voor nodig, dan ga ik zelf." : ""));
        planner.gebeurd("(Ik leerde je net met een video: " + l.naam() + ")", s);
    }
    private void verbeterLes(Minecraft c, String naam, String wat) {
        var l = memory.les(naam); if (l == null) throw new IllegalArgumentException("Ik ken geen les \"" + naam + "\".");
        if (wat.isBlank()) throw new IllegalArgumentException("Zeg erbij wat er anders moet.");
        if (Boolean.TRUE.equals(leren.get("bezig"))) throw new IllegalArgumentException("Ik ben nog met een les bezig.");
        leren = Map.of("bezig", true, "tekst", "Ik pas " + l.naam() + " aan…");
        String wereld = server; var mem = memory;
        maakLes("", l.info() + "\nLater gezegd: " + wat, l.gezien(), VideoLes.metGenoemd(l.stops(), wat), l.dim(), l.antwoord(), wat, 0).whenComplete((n, e) -> {
            if (e != null) { lesMislukt(c, e); return; }
            c.execute(() -> { if (!n.naam().equals(l.naam())) mem.lesWeg(l.naam()); bewaarLes(mem, wereld, n, null, true); });
        });
    }
    private void vergeetLes(String naam) {
        var l = memory.les(naam); if (l == null) throw new IllegalArgumentException("Ik ken geen les \"" + naam + "\".");
        memory.lesWeg(l.naam()); saveMemory(false); tell("Les vergeten: " + l.naam() + ".");
    }
    private List<String> lesStappen(VideoLes.Les l) {
        if (!l.uitvoerbaar()) return List.of();
        var out = new ArrayList<String>();
        for (var e : com.google.gson.JsonParser.parseString(l.stappen()).getAsJsonArray()) try { out.add(Plan.parse("{\"stappen\":[" + e + "]}", context(Minecraft.getInstance())).steps().getFirst().titel()); } catch (RuntimeException x) { out.add(e.getAsJsonObject().get("actie").getAsString().replace('_', ' ') + " (andere dimensie)"); }
        return out;
    }
    private void thuisnetwerk(boolean aan) {
        cfg.webThuisnetwerk = aan;
        if (aan && cfg.webSleutel.length() < 32) cfg.webSleutel = Bridge.nieuweSleutel();
        Config.write(configDir.resolve("instellingen.json"), cfg);
        if (bridge != null) bridge.thuisnetwerk(aan, cfg.webSleutel);
        tell(aan ? "De webinterface werkt nu ook op je andere pc's in je thuisnetwerk. Open daar de link die bij Instellingen in de webinterface staat. Deel hem niet: wie hem heeft, kan mij besturen."
            : "De webinterface werkt weer alleen op deze pc.");
    }
    // ------------------------------------------------------------------ zelf spelen
    private Agent agent;
    private boolean agentThinking;
    private void startAgent(Minecraft c, String goal) {
        if (agent != null) { brain.abandon(); tell("Ik stop met \"" + agent.goal + "\" en begin aan je nieuwe doel."); }
        agent = new Agent(goal);
        tell("Ik ga het zelf doen: " + goal + ". Ik kijk steeds wat er gebeurt en pas me aan.");
        askAgent(c);
    }
    private void askAgent(Minecraft c) {
        if (agent == null) return;
        if (agent.turns.size() >= Agent.MAX_TURNS) { completeAgent(c, false, "Na " + Agent.MAX_TURNS + " beurten is het nog niet gelukt."); return; }
        if (thinking != null) thinking.cancel(true);
        agentThinking = true; recovering = false;
        thinking = planner.agent(cfg, agent.prompt(situation(c), memory.skills()));
    }
    private void finishAgent(Minecraft c, CompletableFuture<String> f) {
        if (agent == null) return;
        String answer;
        try { answer = f.getNow(null); }
        catch (CompletionException | CancellationException e) {
            var cause = e.getCause() != null ? e.getCause() : e;
            completeAgent(c, false, "Het taalmodel antwoordt niet (" + (cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage()) + ").");
            return;
        }
        com.google.gson.JsonObject o;
        try { o = Plan.extract(answer); }
        catch (IllegalArgumentException e) { agent.pendingDenk = ""; agent.pendingSteps = "[]"; agent.running = true; agent.outcome(false, "je antwoord was geen geldige JSON"); askAgent(c); return; }
        if (o.has("zeg") && o.get("zeg").isJsonPrimitive() && !o.get("zeg").getAsString().isBlank()) tell(o.get("zeg").getAsString());
        if (o.has("vraag") && !o.has("stappen")) { agent.waiting = true; tell(o.get("vraag").getAsString() + " (antwoord met \"" + prefix() + " <antwoord>\")"); return; }
        boolean klaar = o.has("klaar") && o.get("klaar").isJsonPrimitive() && o.get("klaar").getAsBoolean();
        var arr = o.has("stappen") && o.get("stappen").isJsonArray() ? o.getAsJsonArray("stappen") : new com.google.gson.JsonArray();
        String denk = o.has("denk") && o.get("denk").isJsonPrimitive() ? o.get("denk").getAsString() : "";
        if (arr.isEmpty()) { brain.abandon(); completeAgent(c, klaar, klaar ? null : "Ik weet niet hoe verder."); return; }
        o.addProperty("uitleg", denk.length() > 200 ? denk.substring(0, 200) : denk);
        Plan p;
        try { p = Plan.parse(o.toString(), context(c)); }
        catch (IllegalArgumentException e) {
            agent.pendingDenk = denk; agent.pendingSteps = arr.toString(); agent.running = true;
            agent.outcome(false, "deze stappen kunnen niet: " + e.getMessage());
            askAgent(c); return;
        }
        if (watchOnly()) { agent = null; agentThinking = false; return; }
        if (!denk.isBlank()) tell("💭 " + denk);
        agent.pendingDenk = denk; agent.pendingSteps = arr.toString(); agent.finishAfter = klaar;
        if (p.risico() && !agent.riskOk) { brain.abandon(); start(c, p); return; } // eerst "ja"; daarna vertrouwt hij de rest van dit doel
        agent.running = true;
        brain.start(p, memory);
    }
    /** Doel bereikt (of opgegeven). Wat lukte, wordt een eigen vaardigheid. */
    private void completeAgent(Minecraft c, boolean ok, String why) {
        var a = agent; agent = null; agentThinking = false;
        if (a == null) return;
        String name = Agent.skillName(a.goal);
        var old = memory.skill(name);
        String steps = a.skillSteps();
        if (ok && steps != null) {
            memory.skill(name, new Memory.Skill(a.goal, steps, old == null ? 1 : old.gelukt() + 1, old == null ? 0 : old.mislukt(), System.currentTimeMillis()));
            saveMemory(false);
            tell("Klaar: " + a.goal + " (" + a.turns.size() + " beurten). Onthouden als eigen vaardigheid, de volgende keer gaat het sneller.");
        } else if (ok) tell("Klaar: " + a.goal + ".");
        else {
            if (old != null) memory.skill(name, new Memory.Skill(old.doel(), old.stappen(), old.gelukt(), old.mislukt() + 1, old.laatst()));
            tell("Gestopt met \"" + a.goal + "\"" + (why == null ? "." : ": " + why));
        }
    }
    private boolean recovering;
    private void finishThinking(Minecraft c) {
        var f = thinking; thinking = null;
        if (recovering) { recovering = false; finishRecovery(c, f); return; }
        if (agentThinking) { agentThinking = false; finishAgent(c, f); return; }
        if (pratend) { pratend = false; finishGesprek(c, f); return; }
        String answer;
        try { answer = f.getNow(null); }
        catch (CompletionException | CancellationException e) {
            modelWeg(e); return;
        }
        // Uitleg of een vraag in plaats van een opdracht: onthouden en/of antwoorden, en verder niets doen.
        try {
            var o = Plan.extract(answer);
            if (o != null && !o.has("stappen") && (o.has("onthoud") || o.has("antwoord"))) {
                if (o.has("onthoud") && o.get("onthoud").isJsonPrimitive() && !o.get("onthoud").getAsString().isBlank()) {
                    memory.note(o.get("onthoud").getAsString());
                    tell("Onthouden: " + o.get("onthoud").getAsString() + (o.has("antwoord") ? " " + o.get("antwoord").getAsString() : ""));
                } else if (o.has("antwoord")) tell(o.get("antwoord").getAsString());
                return;
            }
        } catch (RuntimeException e) { }
        Plan p;
        try { p = Plan.parse(answer, context(c)); }
        catch (IllegalArgumentException e) {
            // Eén keer opnieuw vragen met de reden erbij; meestal lost het model het dan zelf op.
            if (retries++ < 1 && thinkingFor != null) {
                note("Plan klopte niet (" + e.getMessage() + "); ik vraag het opnieuw.");
                thinking = planner.ask(cfg, situation(c), "Je vorige plan kon niet: " + e.getMessage()
                    + " Maak een nieuw plan met alleen de bouwstenen voor deze opdracht, of stel een vraag: " + thinkingFor);
                return;
            }
            tell("Ik kan dat plan niet uitvoeren: " + e.getMessage()); return;
        }
        if (thinkingFor != null) p = Plan.withDestination(Plan.zoalsGezegd(p, thinkingFor), thinkingFor);
        if (p.steps().isEmpty() && p.vraag() == null) { tell("Ik weet niet hoe ik dat moet doen. Zeg het anders, of leg uit hoe het moet."); return; }
        start(c, p);
    }
    /** Antwoord van het taalmodel op een mislukte stap. */
    private void finishRecovery(Minecraft c, CompletableFuture<String> f) {
        Plan p;
        try { p = Plan.parse(f.getNow(null), context(c)); }
        catch (CompletionException | CancellationException | IllegalArgumentException e) { brain.unhelped("(Ik kon zelf geen andere aanpak bedenken.)"); return; }
        p = Plan.zoalsGezegd(p, ""); if (p.steps().isEmpty() && p.vraag() == null) { brain.unhelped("(Ik kon zelf geen andere aanpak bedenken.)"); return; }
        if (p.vraag() != null) { lastQuestion = p.vraag(); brain.unhelped(p.vraag() + " (antwoord met \"" + prefix() + " <antwoord>\")"); return; }
        // Breekt het nieuwe plan dingen terwijl de taak dat niet deed, dan eerst vragen.
        if (p.risico() && brain.plan() != null && !brain.plan().risico()) { brain.unhelped("Mijn idee (" + p.uitleg() + ") breekt blokken; geef het als opdracht als dat mag."); return; }
        brain.helped(p);
    }
    private void start(Minecraft c, Plan p) {
        if (p.vraag() != null) { lastQuestion = p.vraag(); tell(p.vraag() + " (antwoord met \"" + prefix() + " <antwoord>\")"); return; }
        if (p.risico()) {
            pendingPlan = p;
            tell("Plan" + (p.uitleg().isBlank() ? "" : " (" + p.uitleg() + ")") + ":");
            int i = 1;
            for (var s : p.steps()) {
                tell(" " + (i++) + ". " + s.titel());
                if (s instanceof Plan.Graaf g) try {
                    tell("    " + Terrain.survey(c, new BlockPos(g.van().x(), g.van().y(), g.van().z()), new BlockPos(g.tot().x(), g.tot().y(), g.tot().z())).text());
                } catch (RuntimeException e) { }
                // Schematic: de materialenlijst vóór je "ja" zegt (de grootste eerst).
                if (s instanceof Plan.Materialen m) try {
                    var list = ClientMods.litematicaMaterials(m.naam());
                    if (list != null && !list.counting()) {
                        int total = list.items().values().stream().mapToInt(Integer::intValue).sum();
                        var top = list.items().entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(12)
                            .map(e -> e.getValue() + "x " + e.getKey().replace("minecraft:", "")).toList();
                        tell("    " + list.items().size() + " soorten, " + total + " items: " + String.join(", ", top) + (list.items().size() > 12 ? ", …" : "") + ".");
                    }
                } catch (RuntimeException e) { }
            }
            tell("Dit breekt of verplaatst dingen. Zeg \"" + prefix() + " ja\" om te beginnen of \"" + prefix() + " nee\".");
            return;
        }
        if (watchOnly()) { tell("Ik kijk alleen mee, dus ik doe zelf niets."); return; }
        begin(c, p);
    }

    Plan.Context context(Minecraft c) {
        return new Plan.Context() {
            public Plan.Pos place(String n) {
                var p = memory.place(n);
                if (p != null && p.dim().equals(dim)) return new Plan.Pos(p.x(), p.y(), p.z());
                // Een kist met dat label (knop in het kistmenu, bv. "iron storage").
                var lab = memory.labelled(dim, n);
                if (!lab.isEmpty()) { var ch = lab.get(0); return new Plan.Pos(ch.x(), ch.y(), ch.z()); }
                // Een waypoint uit Xaero's Minimap met die naam.
                var wp = Xaero.find(waypoints, n, dim);
                // Een waypoint dat maar deels zo heet en heel ver weg ligt: niet zomaar heen.
                if (wp != null && !wp.name().equalsIgnoreCase(n.strip()) && Math.abs((long) wp.x() - c.player.getBlockX()) + Math.abs((long) wp.z() - c.player.getBlockZ()) > 5000) wp = null;
                if (wp != null) return new Plan.Pos(wp.x(), wp.y() != null ? wp.y() : c.player.getBlockY(), wp.z());
                // "de nether portal": het dichtstbijzijnde portaal dat ik zag in deze dimensie.
                if (n.contains("portal") || n.contains("portaal")) {
                    var me = c.player.blockPosition(); Memory.Portal best = null; long bd = Long.MAX_VALUE;
                    for (var q : memory.portals()) {
                        if (!q.fromDim().equals(dim)) continue;
                        long d = (long) (q.fx() - me.getX()) * (q.fx() - me.getX()) + (long) (q.fz() - me.getZ()) * (q.fz() - me.getZ());
                        if (d < bd) { bd = d; best = q; }
                    }
                    if (best != null) return new Plan.Pos(best.fx(), best.fy(), best.fz());
                }
                return null;
            }
            public Plan.Pos[] area(String source) { return AiSpeler.this.area(source); }
            public boolean block(String id) { return BuiltInRegistries.BLOCK.containsKey(Identifier.withDefaultNamespace(id)); }
            public boolean item(String id) { return BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(id)); }
            public int minY() { return c.level.getMinY(); }
            public int maxY() { return c.level.getMaxY(); }
            public String skill(String n) { var sk = memory.skill(Agent.skillName(n)); if (sk != null) return sk.stappen(); var l = memory.les(n); return l != null && l.uitvoerbaar() ? l.stappen() : null; }
        };
    }
    Plan.Pos[] area(String source) {
        switch (source) {
            case "minihud" -> {
                if (!minihud) throw new IllegalArgumentException("MiniHUD is niet geïnstalleerd.");
                var boxes = ClientMods.minihudBoxes();
                if (boxes.isEmpty()) throw new IllegalArgumentException("Ik zie geen MiniHUD-box die aanstaat. Maak een vorm \"Box\" in MiniHUD (Shapes) en zet hem aan.");
                var b = boxes.get(0);
                return new Plan.Pos[] { new Plan.Pos(b.x1(), b.y1(), b.z1()), new Plan.Pos(b.x2(), b.y2(), b.z2()) };
            }
            case "litematica" -> {
                if (!litematica) throw new IllegalArgumentException("Litematica is niet geïnstalleerd.");
                var b = ClientMods.litematicaSelection();
                if (b == null) throw new IllegalArgumentException("Ik zie geen Litematica-selectie. Maak er een met het selectiegereedschap (houten stok) en kies een deelgebied.");
                return new Plan.Pos[] { new Plan.Pos(b.x1(), b.y1(), b.z1()), new Plan.Pos(b.x2(), b.y2(), b.z2()) };
            }
            default -> {
                if (cornerA == null || cornerB == null) throw new IllegalArgumentException("Wijs eerst twee hoeken aan met \"" + prefix() + " hoek\".");
                return new Plan.Pos[] { pos(cornerA), pos(cornerB) };
            }
        }
    }
    private static Plan.Pos pos(BlockPos b) { return new Plan.Pos(b.getX(), b.getY(), b.getZ()); }

    /** Korte samenvatting van de situatie voor het taalmodel. Geen namen van andere spelers, geen chat. */
    /** Gevaren en lastige dingen dichtbij (5 blokken): lava, water, vallend grind/zand, diepe val onder je. */
    static String hazards(Minecraft c) {
        var p = c.player; var feet = p.blockPosition(); var lvl = c.level;
        int lava = 0, water = 0, gravel = 0;
        var mp = new BlockPos.MutableBlockPos();
        for (int y = -3; y <= 4; y++) for (int z = -5; z <= 5; z++) for (int x = -5; x <= 5; x++) {
            mp.set(feet.getX() + x, feet.getY() + y, feet.getZ() + z);
            var s = lvl.getBlockState(mp);
            if (World.lava(s)) lava++; else if (!s.getFluidState().isEmpty()) water++;
            else if (Solutions.gravity(World.id(s))) gravel++;
        }
        int drop = 0; var q = feet.below();
        while (drop < 24 && lvl.getBlockState(q).getCollisionShape(lvl, q).isEmpty() && !World.lava(lvl.getBlockState(q))) { drop++; q = q.below(); }
        return "Gevaren dichtbij: " + (lava + water + gravel == 0 && drop < 3 ? "geen" : (lava > 0 ? lava + " lava " : "") + (water > 0 ? water + " water " : "")
            + (gravel > 0 ? gravel + " grind/zand " : "") + (drop >= 3 ? "val van " + drop + " blokken onder je" : "")).trim();
    }
    /** Wat er vlak in de buurt staat (12 blokken), het dichtstbijzijnde van elke soort, zodat het taalmodel zelf kan kiezen. */
    static String nearby(Minecraft c) {
        var p = c.player.blockPosition(); var lvl = c.level;
        var best = new LinkedHashMap<String, BlockPos>(); var dist = new HashMap<String, Integer>(); var count = new HashMap<String, Integer>();
        var m = new BlockPos.MutableBlockPos();
        for (int dx = -12; dx <= 12; dx++) for (int dy = -8; dy <= 8; dy++) for (int dz = -12; dz <= 12; dz++) {
            var st = lvl.getBlockState(m.set(p.getX() + dx, p.getY() + dy, p.getZ() + dz));
            if (st.isAir()) continue;
            String id = World.id(st), k = null;
            if (id.endsWith("_log") || id.endsWith("_stem")) k = "boomstam";
            else if (id.endsWith("_ore") || id.equals("minecraft:ancient_debris")) k = id.replace("minecraft:", "");
            else if (id.equals("minecraft:crafting_table") || id.endsWith("furnace") || id.equals("minecraft:smoker") || id.endsWith("chest") || id.equals("minecraft:barrel")
                || id.endsWith("_bed") || id.endsWith("_door") || id.endsWith("shulker_box") || id.equals("minecraft:anvil") || id.equals("minecraft:enchanting_table")) k = id.replace("minecraft:", "");
            else if (World.lava(st)) k = "lava";
            else if (!st.getFluidState().isEmpty()) k = "water";
            if (k == null) continue;
            int d = dx * dx + dy * dy + dz * dz;
            count.merge(k, 1, Integer::sum);
            if (d < dist.getOrDefault(k, Integer.MAX_VALUE)) { dist.put(k, d); best.put(k, m.immutable()); }
        }
        if (best.isEmpty()) return "Dichtbij (12 blokken): niets bijzonders\n";
        var parts = new ArrayList<String>();
        for (var e : best.entrySet()) parts.add(e.getKey() + (count.get(e.getKey()) > 1 ? " (" + count.get(e.getKey()) + "x)" : "") + " dichtstbij op " + e.getValue().getX() + " " + e.getValue().getY() + " " + e.getValue().getZ());
        return "Dichtbij (12 blokken): " + String.join("; ", parts.stream().limit(20).toList()) + "\n";
    }
    String situation(Minecraft c) {
        var p = c.player; var sb = new StringBuilder();
        var b = p.blockPosition();
        sb.append("Positie speler: ").append(b.getX()).append(' ').append(b.getY()).append(' ').append(b.getZ())
          .append(" in ").append(dim.replace("minecraft:", "")).append(", kijkrichting ").append(p.getDirection().getName()).append('\n');
        if (c.hitResult instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK)
            sb.append("Kijkt naar blok: ").append(World.id(c.level.getBlockState(h.getBlockPos())).replace("minecraft:", "")).append(" op ").append(h.getBlockPos().toShortString().replace(",", "")).append('\n');
        var mods = ClientMods.active();
        sb.append("Vliegt nu: ").append(p.getAbilities().flying || ClientMods.flying(mods) ? "ja" : "nee")
          .append(mods.isEmpty() ? "" : " • Meteor-modules aan: " + String.join(", ", mods))
          .append(ClientMods.flightKey() != null ? " • vliegtoets " + ClientMods.flightKey().toUpperCase(java.util.Locale.ROOT) + " (de AI zet vliegen zelf aan)" : "").append('\n');
        String sol = Style.current().solutions().describe();
        if (!sol.isEmpty()) sb.append("Jouw oplossingen (uit je opnames): ").append(sol).append('\n');
        sb.append(hazards(c)).append('\n');
        sb.append("Leven ").append((int) p.getHealth()).append("/20, honger ").append(p.getFoodData().getFoodLevel()).append("/20\n");
        var items = new TreeMap<String, Integer>();
        for (var s : p.getInventory().getNonEquipmentItems()) if (!s.isEmpty()) items.merge(Brain.itemId(s).replace("minecraft:", ""), s.getCount(), Integer::sum);
        var inShulkers = new TreeMap<String, Integer>();
        for (var s : p.getInventory().getNonEquipmentItems()) {
            var cont = s.isEmpty() ? null : s.get(net.minecraft.core.component.DataComponents.CONTAINER);
            if (cont != null) cont.nonEmptyItemCopyStream().forEach(x -> inShulkers.merge(Brain.itemId(x).replace("minecraft:", ""), x.getCount(), Integer::sum));
        }
        if (!inShulkers.isEmpty()) sb.append("In shulkers in je inventaris: ").append(String.join(", ", inShulkers.entrySet().stream().map(e -> e.getValue() + "x " + e.getKey()).limit(20).toList())).append('\n');
        sb.append("Inventaris (").append(Skills.free(c)).append(" vrije plekken): ")
          .append(items.isEmpty() ? "leeg" : String.join(", ", items.entrySet().stream().map(e -> e.getValue() + "x " + e.getKey()).limit(30).toList())).append('\n');
        if (cornerA != null && cornerB != null) sb.append("Gemarkeerd gebied: ").append(cornerA.toShortString()).append(" tot ").append(cornerB.toShortString()).append('\n');
        sb.append(memory.summary(dim, b.getX(), b.getY(), b.getZ())).append('\n');
        if (!memory.notes().isEmpty()) sb.append("Wat de speler je uitlegde (houd hier altijd rekening mee):\n- ").append(String.join("\n- ", memory.notes())).append('\n');
        var wps = waypoints.stream().filter(w -> w.dim().equals(dim)).limit(30).toList();
        if (!wps.isEmpty()) sb.append("Xaero-waypoints (ga erheen met ga_naar plek \"<naam>\"): ")
          .append(String.join(", ", wps.stream().map(w -> w.name() + " " + w.x() + " " + (w.y() == null ? "~" : w.y()) + " " + w.z()).toList())).append('\n');
        for (var box : ClientMods.minihudBoxes()) {
            sb.append("MiniHUD-box \"").append(box.name()).append("\": ").append(box.text()).append(" (gebruik selectie \"minihud\")\n");
            try { sb.append("  ").append(Terrain.survey(c, new BlockPos(box.x1(), box.y1(), box.z1()), new BlockPos(box.x2(), box.y2(), box.z2())).text()).append('\n'); } catch (RuntimeException e) { }
            break;
        }
        var sel = ClientMods.litematicaSelection();
        if (sel != null) sb.append("Litematica-selectie \"").append(sel.name()).append("\": ").append(sel.text()).append(" (gebruik selectie \"litematica\")\n");
        sb.append(nearby(c));
        return sb.toString();
    }

    // ------------------------------------------------------------------ extern programma
    private void handleBridge(Minecraft c, boolean online) {
        if (bridge == null) return;
        for (int i = 0; i < 16; i++) {
            var r = bridge.poll();
            if (r == null) break;
            if (r.result().isCancelled()) continue;
            if (!online) { r.result().complete("Geen wereld geopend."); continue; }
            try { r.result().complete(bridgeRequest(c, r.path(), r.body())); }
            catch (IllegalArgumentException | IllegalStateException e) { r.result().complete(e.getMessage()); }
            catch (RuntimeException e) { LOG.warn("Koppelingsverzoek mislukt", e); r.result().complete("Verzoek mislukt."); }
        }
        if (online && tick % 2 == 0) bridge.publish(snapshot(c));
        if (!online && (offlineTicks++ % 10) == 0) bridge.publish(offline());
        if ((tick + offlineTicks) % 600 == 1) scanSessions();
    }
    private String bridgeRequest(Minecraft c, String path, JsonObject o) {
        switch (path) {
            case "/api/actie" -> { return webAction(c, o); }
            case "/api/video" -> { leerVideo(c, VideoLes.lees(o)); return ""; }
            case "/stop" -> { rij.wis(); stopAll(c, "Gestopt door het externe programma."); return ""; }
            case "/pauze" -> { brain.pause("Gepauzeerd door het externe programma."); return ""; }
            case "/verder" -> { brain.resume(); return ""; }
            case "/opdracht" -> {
                if (!o.has("tekst")) throw new IllegalArgumentException("tekst ontbreekt.");
                // "via":"gesprek": dezelfde weg als de chat en de webpagina, om het gesprek ook van buiten te kunnen testen.
                // "@ai verzamel ..." van buiten: zonder het voorvoegsel, anders herkent hij de vaste opdrachten niet en maakt het taalmodel er iets anders van (2-1).
                command(c, zonderVoorvoegsel(o.get("tekst").getAsString(), prefix()), "gesprek".equals(VideoLes.text(o, "via", 16)) ? "gesprek" : "extern"); return "";
            }
            case "/plan" -> {
                if (!allowed()) throw new IllegalStateException("AI staat uit op deze server.");
                var p = Plan.parse(o.toString(), context(c));
                start(c, p); return "";
            }
            case "/invoer" -> {
                if (!allowed()) throw new IllegalStateException("AI staat uit op deze server.");
                if (brain.active() && !brain.paused()) throw new IllegalStateException("De AI voert zelf een plan uit. Stop of pauzeer dat eerst.");
                if (brain.guarding()) throw new IllegalStateException("De AI brengt zichzelf in veiligheid (" + brain.guardText() + "). Probeer het zo weer.");
                // Ook in lava of met weinig levens: dan is bewegen juist nodig om weg te komen.
                int hold = o.has("duur") ? Math.max(1, Math.min(100, o.get("duur").getAsInt())) : 40;
                externalLeft = hold;
                if (o.has("toetsen")) for (var e : o.getAsJsonObject("toetsen").entrySet()) {
                    var k = Hands.Key.valueOf(e.getKey().toUpperCase(Locale.ROOT));
                    boolean down = e.getValue().getAsBoolean();
                    brain.hands.hold(c, k, down); externalKeys.put(k.name(), down);
                }
                if (o.has("tik")) for (var e : o.getAsJsonArray("tik")) brain.hands.tap(c, Hands.Key.valueOf(e.getAsString().toUpperCase(Locale.ROOT)));
                if (o.has("muis")) { var m = o.getAsJsonArray("muis"); Hands.move(m.get(0).getAsDouble(), m.get(1).getAsDouble()); }
                if (o.has("hotbar")) brain.hands.hotbar(c, o.get("hotbar").getAsInt());
                if (o.has("sluit_menu") && o.get("sluit_menu").getAsBoolean()) Hands.closeScreen(c);
                if (o.has("klik_slot") && c.gui.screen() instanceof AbstractContainerScreen<?> s) {
                    int idx = o.get("klik_slot").getAsInt();
                    if (idx < 0 || idx >= s.getMenu().slots.size()) throw new IllegalArgumentException("Slot bestaat niet.");
                    Hands.click(c, s.getMenu().slots.get(idx), o.has("shift") && o.get("shift").getAsBoolean());
                }
                return "";
            }
            default -> throw new IllegalArgumentException("Onbekend verzoek.");
        }
    }
    private static boolean externalPlaying;
    static boolean external() { return externalPlaying; }
    private void external(Minecraft c) {
        if (externalLeft <= 0) return;
        if (brain.guarding()) { endExternal(c); Log.d("VEILIG", "besturing van buiten gestopt: eerst uit het gevaar"); return; }
        if (c.gui.screen() == null && brain.hands.humanInput(c) || c.player.getHealth() <= 6 || c.player.isInLava()) { endExternal(c); tell("Extern programma gestopt: jij nam het over of er was gevaar."); return; }
        externalPlaying = true; Recorder.botActive = true;
        Hands.fallback(c);
        if (--externalLeft == 0) endExternal(c);
    }
    private void endExternal(Minecraft c) {
        if (externalLeft > 0 || externalPlaying) { brain.hands.releaseAll(c); }
        externalLeft = 0; externalPlaying = false; externalKeys.clear();
        if (!brain.active()) Recorder.botActive = false;
    }

    // ------------------------------------------------------------------ webinterface
    private String webAction(Minecraft c, JsonObject o) {
        String a = o.has("actie") ? o.get("actie").getAsString() : "";
        String arg = o.has("tekst") ? o.get("tekst").getAsString().strip() : "";
        switch (a) {
            case "opdracht" -> {
                if (arg.isEmpty() || arg.length() > 2000) throw new IllegalArgumentException("Typ een opdracht (maximaal 2000 tekens).");
                command(c, arg, "web");
            }
            case "ja", "nee", "pauze", "verder", "overslaan", "stop", "status" -> command(c, a, "web");
            case "opname_aan" -> toggleRecording(c, true);
            case "opname_uit" -> toggleRecording(c, false);
            case "opname_weg" -> discard(Math.max(1, Math.min(60, o.has("minuten") ? o.get("minuten").getAsInt() : 5)));
            case "vergeet" -> command(c, "vergeet " + arg, "web");
            case "server_toestaan" -> command(c, "server toestaan", "web");
            case "server_weigeren" -> command(c, "server weigeren", "web");
            case "hoeken_wissen" -> command(c, "hoek wis", "web");
            case "instellingen" -> {
                if (o.has("adres")) { cfg.adres = o.get("adres").getAsString(); planner.forgetAddress(); }
                if (o.has("zelfVerbanden")) cfg.zelfVerbanden = o.get("zelfVerbanden").getAsBoolean();
                if (o.has("webThuisnetwerk") && o.get("webThuisnetwerk").getAsBoolean() != cfg.webThuisnetwerk) thuisnetwerk(!cfg.webThuisnetwerk);
                if (o.has("model")) cfg.model = o.get("model").getAsString().strip();
                if (o.has("opnameMap")) cfg.opnameMap = o.get("opnameMap").getAsString();
                if (o.has("opnameStandaardAan")) cfg.opnameStandaardAan = o.get("opnameStandaardAan").getAsBoolean();
                if (o.has("maxOpnameMbPerServer")) cfg.maxOpnameMbPerServer = o.get("maxOpnameMbPerServer").getAsInt();
                cfg.fix();
                Config.write(configDir.resolve("instellingen.json"), cfg);
                tell("Instellingen opgeslagen." + (o.has("opnameMap") ? " Een nieuwe opnamemap geldt vanaf de volgende opname." : ""));
                scanSessions();
                if (o.has("adres")) testModel();
            }
            case "materiaal" -> {
                var g = Gather.current;
                if (g == null) throw new IllegalArgumentException("Er is geen materialenlijst.");
                String id = o.has("item") ? o.get("item").getAsString() : "";
                if (!id.contains(":")) id = "minecraft:" + id;
                if (o.has("aantal")) g.setWant(id, o.get("aantal").getAsInt());
                if (o.has("overslaan")) g.setSkip(id, o.get("overslaan").getAsBoolean());
                if (o.has("vervang")) { String to = Gather.itemId(o.get("vervang").getAsString()); if (to != null) g.substitute(id, to); }
                lastLists = Map.of();
            }
            case "shulker_naam" -> {
                memory.renameShulker(o.get("id").getAsString(), o.get("naam").getAsString());
                lastLists = Map.of();
            }
            case "shulker_uit" -> { memory.shulkerOff(o.get("id").getAsString(), o.get("uit").getAsBoolean()); lastLists = Map.of(); }
            case "les_verbeteren" -> verbeterLes(c, o.get("naam").getAsString(), arg);
            case "les_vergeten" -> vergeetLes(o.get("naam").getAsString());
            case "les_doen" -> {
                var l = memory.lessen().get(o.get("naam").getAsString());
                if (l == null || !l.uitvoerbaar()) throw new IllegalArgumentException("In deze les zit niets om te doen.");
                if (!allowed()) throw new IllegalArgumentException("AI-opdrachten staan uit op deze server.");
                start(c, Plan.parse("{\"stappen\":[{\"actie\":\"vaardigheid\",\"naam\":" + new com.google.gson.JsonPrimitive(l.naam()) + "}],\"uitleg\":\"\"}", context(c)));
            }
            case "rij_weg" -> { String n = rij.weg(String.valueOf(o.get("nr").getAsInt())); if (n != null) { rijOpslaan(); tell("Uit de wachtrij gehaald: " + n + "."); } }
            case "schematic" -> nieuweSchematic(o.get("bestand").getAsString());
            case "model_installeren" -> installModel();
            case "stijl_leren" -> learnStyle(true);
            case "test_model" -> testModel();
            default -> throw new IllegalArgumentException("Onbekende actie.");
        }
        return "";
    }
    private volatile String styleStatus = "";
    /** Leert je stijl uit de opnames op een achtergrondthread. Zonder force alleen als er nieuwe opnames zijn. */
    private void learnStyle(boolean force) {
        if (styleStatus.equals("bezig")) return;
        Path file = dataDir.resolve("stijl.json"), dir = recordingsDir();
        String srv = server;
        Path routeFile = srv.isEmpty() ? null : dataDir.resolve("geheugen").resolve(srv + "-routes.json.gz");
        styleStatus = "bezig";
        Thread.ofVirtual().name("aispeler-stijl").start(() -> {
            // Jouw routes op deze server (voor "ga naar": de weg die jij nam).
            if (routeFile != null) try {
                boolean newer = true;
                if (!force && Files.isRegularFile(routeFile)) {
                    long learned = Files.getLastModifiedTime(routeFile).toMillis();
                    try (var f = Files.walk(dir.resolve(srv), 3)) { newer = f.anyMatch(p -> { try { return p.toString().endsWith(".ndjson.gz") && Files.getLastModifiedTime(p).toMillis() > learned; } catch (IOException e) { return false; } }); }
                }
                // Overgenomen geheugen (ander account): ook de opnames onder de oude naam tellen mee.
                Path van = routeFile.resolveSibling(srv + ".van"); Path old = null;
                if (Files.isRegularFile(van)) {
                    String from = Files.readString(van).trim(); old = dir.resolve(from);
                    var oldRoutes = routeFile.resolveSibling(from + "-routes.json.gz");
                    // Routes onder de nieuwe naam kleiner dan het origineel (alleen de nieuwe opnames geleerd): opnieuw leren uit allebei.
                    if (Files.isRegularFile(oldRoutes) && (!Files.isRegularFile(routeFile) || Files.size(routeFile) < Files.size(oldRoutes))) newer = true;
                }
                if (newer) { var r = Routes.learn(dir.resolve(srv), old); if (r.minutes > 0) { r.write(routeFile); Routes.use(r); } }
            } catch (IOException | RuntimeException e) { LOG.warn("Routes leren mislukt", e); }
            try {
                if (!force && Files.isRegularFile(file)) {
                    long learned = Files.getLastModifiedTime(file).toMillis();
                    boolean newer;
                    try (var f = Files.walk(dir, 4)) { newer = f.anyMatch(p -> { try { return p.toString().endsWith(".ndjson.gz") && Files.getLastModifiedTime(p).toMillis() > learned; } catch (IOException e) { return false; } }); }
                    catch (IOException e) { newer = false; }
                    if (!newer) { styleStatus = ""; return; }
                }
                var s = Style.learn(dir);
                if (s.minutes > 0) { s.write(file); Style.use(s); }
                styleStatus = "";
                if (force) Minecraft.getInstance().execute(() -> tell(s.minutes == 0 ? "Nog te weinig opnames om je stijl te leren. Speel eerst even met de opname aan."
                    : "Stijl geleerd uit " + s.minutes + " minuten spelen. De AI draait en loopt nu meer zoals jij."));
            } catch (IOException | RuntimeException e) {
                styleStatus = "";
                LOG.warn("Stijl leren mislukt", e);
            }
        });
    }
    private volatile String installing;
    /** Laat Ollama het aanbevolen model downloaden; voortgang in de chat en op de webinterface. */
    private void installModel() {
        if (installing != null) { tell("Het model wordt al gedownload: " + installing + "."); return; }
        installing = "starten";
        tell("Ik laat Ollama " + Planner.RECOMMENDED + " downloaden (ongeveer 37 GB). Dat kan even duren; je kunt gewoon doorspelen.");
        planner.install(cfg, Planner.RECOMMENDED, s -> installing = s).whenComplete((v, err) -> {
            installing = null;
            String msg = err == null ? "Het taalmodel " + Planner.RECOMMENDED + " is geïnstalleerd. Geef de AI een opdracht met " + prefix() + "."
                : "Downloaden mislukt: " + (err.getCause() != null ? err.getCause().getMessage() : err.getMessage()) + ". Draait Ollama?";
            Minecraft.getInstance().execute(() -> tell(msg));
            testModel();
        });
    }
    void testModel() {
        modelTest = Map.of("bezig", true);
        planner.models(cfg).whenComplete((list, err) -> {
            modelTest = err == null
                ? Map.of("ok", true, "modellen", list, "adres", planner.address(cfg), "goed", Planner.good(list), "gekozen", String.valueOf(cfg.model.isBlank() ? Planner.pick(list) : cfg.model))
                : Map.of("ok", false, "fout", String.valueOf(err.getCause() != null ? err.getCause().getMessage() : err.getMessage()), "adres", cfg.adres);
            // Gevonden server onthouden, zodat hij de volgende keer meteen verbindt.
            if (err == null && !planner.address(cfg).equals(cfg.adres)) Minecraft.getInstance().execute(() -> {
                cfg.adres = planner.address(cfg); Config.write(configDir.resolve("instellingen.json"), cfg);
                tell("Taalmodel gevonden op " + cfg.adres + ".");
            });
        });
    }
    private void scanSessions() {
        Path base = recordingsDir();
        saver.execute(() -> {
            var out = new ArrayList<Map<String, Object>>();
            try (var servers = java.nio.file.Files.list(base)) {
                for (Path srv : servers.filter(java.nio.file.Files::isDirectory).toList()) {
                    try (var ss = java.nio.file.Files.list(srv)) {
                        for (Path s : ss.filter(java.nio.file.Files::isDirectory).toList()) {
                            long parts;
                            try (var f = java.nio.file.Files.list(s)) { parts = f.filter(x -> x.toString().endsWith(".gz")).count(); }
                            out.add(Map.of("server", srv.getFileName().toString(), "sessie", s.getFileName().toString(), "bytes", Sink.size(s), "minuten", parts));
                        }
                    }
                }
            } catch (Exception ignored) {}
            out.sort(Comparator.comparing((Map<String, Object> x) -> (String) x.get("sessie")).reversed());
            sessions = List.copyOf(out.subList(0, Math.min(100, out.size())));
        });
    }
    private Map<String, Object> settings() {
        var s = new LinkedHashMap<String, Object>();
        s.put("adres", cfg.adres); s.put("model", cfg.model); s.put("voorvoegsel", cfg.voorvoegsel);
        s.put("zelfVerbanden", cfg.zelfVerbanden); s.put("webThuisnetwerk", cfg.webThuisnetwerk); s.put("webLinks", bridge == null ? List.of() : bridge.links());
        s.put("opnameStandaardAan", cfg.opnameStandaardAan); s.put("opnameMap", cfg.opnameMap);
        s.put("opnameMapEcht", recordingsDir().toString()); s.put("maxOpnameMbPerServer", cfg.maxOpnameMbPerServer);
        return s;
    }
    private Map<String, Object> offline() {
        var m = new LinkedHashMap<String, Object>();
        m.put("online", false); m.put("versie", VERSION);
        synchronized (log) { m.put("log", List.copyOf(log)); }
        m.put("instellingen", settings()); m.put("opnames", sessions); m.put("modeltest", modelTest); m.put("installeren", installing == null ? "" : installing);
        var st = new LinkedHashMap<String, Object>(Style.current().summary()); st.put("bezig", styleStatus.equals("bezig")); m.put("stijl", st);
        return m;
    }
    private Map<String, Object> lastMemory = Map.of(), lastLists = Map.of();
    /** Extra velden voor de webinterface bovenop wat een extern programma ziet. */
    private void web(Minecraft c, Map<String, Object> m) {
        m.put("online", true); m.put("versie", VERSION); m.put("soort", kind);
        synchronized (log) { m.put("log", List.copyOf(log)); }
        m.put("denkt", thinking != null);
        var plan = brain.plan();
        if (plan != null) {
            m.put("plan", Map.of("stappen", plan.steps().stream().map(Plan.Step::titel).toList(), "stap", brain.step(),
                "gepauzeerd", brain.paused(), "uitleg", plan.uitleg(), "status", brain.status()));
        }
        m.put("wachtrij", rij.alles().stream().map(t -> t.naam() + (t.rest() != null ? " (half klaar)" : "")).toList());
        m.put("leren", leren);
        m.put("lessen", memory.lessen().values().stream().sorted(Comparator.comparingLong(VideoLes.Les::gemaakt).reversed()).map(l -> {
            var x = new LinkedHashMap<String, Object>();
            x.put("naam", l.naam()); x.put("soort", l.soort()); x.put("tekst", l.samenvatting()); x.put("wanneer", l.wanneer()); x.put("levert", l.levert()); x.put("regels", l.regels()); x.put("vragen", l.vragen());
            x.put("stappen", lesStappen(l)); x.put("doen", l.uitvoerbaar());
            var h = l.hier(); x.put("plek", h == null ? "" : Math.round(h.x()) + " " + Math.round(h.y()) + " " + Math.round(h.z()) + (l.dim().equals("minecraft:overworld") ? "" : " (" + l.dim().replace("minecraft:the_", "") + ")"));
            return x;
        }).toList());
        if (pendingPlan != null) m.put("bevestigen", Map.of("stappen", pendingPlan.steps().stream().map(Plan.Step::titel).toList(), "uitleg", pendingPlan.uitleg()));
        if (lastQuestion != null) m.put("vraag", lastQuestion);
        synchronized (Brain.pauses) { m.put("pauzes", new ArrayList<>(Brain.pauses)); }
        if (cornerA != null) m.put("hoeken", cornerB == null ? List.of(Recorder.pos(cornerA)) : List.of(Recorder.pos(cornerA), Recorder.pos(cornerB)));
        var r = Recorder.current();
        var rec = new LinkedHashMap<String, Object>();
        rec.put("aan", r != null);
        if (r != null) {
            rec.put("map", r.dir().toString()); rec.put("bytes", r.bytes()); rec.put("ticks", r.ticks());
            rec.put("activiteit", r.label().name().toLowerCase(Locale.ROOT)); rec.put("labels", r.labelTicks());
        }
        rec.put("modacties", Recorder.modActions().reversed().stream().limit(15).map(a -> Map.of("tijd", a.tijd(), "mod", a.mod(), "tekst", a.tekst())).toList());
        // Meteor-modules altijd, ook zonder opname; "meteor" zegt of Meteor er is en te lezen valt.
        var mods = ClientMods.active();
        rec.put("modules", List.copyOf(mods));
        m.put("meteor", ClientMods.meteorState());
        m.put("opname", rec);
        if (tick % 40 == 0 || lastMemory.isEmpty()) {
            var p = c.player;
            var g = new LinkedHashMap<String, Object>();
            g.put("plekken", memory.places().entrySet().stream().map(e -> Map.of("naam", e.getKey(), "pos", List.of(e.getValue().x(), e.getValue().y(), e.getValue().z()),
                "dimensie", e.getValue().dim().replace("minecraft:", ""))).toList());
            g.put("kisten", memory.chests().stream().filter(ch -> ch.dim().equals(dim))
                .sorted(Comparator.comparingLong(ch -> (long) (ch.x() - p.getBlockX()) * (ch.x() - p.getBlockX()) + (long) (ch.z() - p.getBlockZ()) * (ch.z() - p.getBlockZ())))
                .limit(40).map(ch -> Map.of("pos", List.of(ch.x(), ch.y(), ch.z()), "soort", ch.type().replace("minecraft:", ""),
                    "items", ch.items().entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(8)
                        .map(e -> e.getValue() + "x " + e.getKey().replace("minecraft:", "")).toList())).toList());
            g.put("aantalKisten", memory.chests().size()); g.put("chunks", memory.chunkCount()); g.put("portalen", memory.portals().size());
            lastMemory = g;
        }
        m.put("geheugen", lastMemory);
        // Materialenlijst die loopt (of het laatst liep) en alle shulkers met hun nummer.
        if (tick % 20 == 0 || lastLists.isEmpty()) {
            var l = new LinkedHashMap<String, Object>();
            var g = Gather.current;
            if (g != null) try { l.put("materialen", g.table(c)); } catch (RuntimeException e) { LOG.warn("Materialenlijst", e); }
            var me = c.player.blockPosition();
            l.put("shulkers", memory.shulkers().values().stream()
                .sorted(Comparator.comparing((Shulkers.Rec q) -> !Shulkers.auto(q.id())).thenComparingInt(q -> Shulkers.auto(q.id()) ? Integer.parseInt(q.id()) : 0).thenComparing(Shulkers.Rec::id))
                .map(q -> {
                    var x = new LinkedHashMap<String, Object>();
                    x.put("id", q.id()); x.put("kleur", Shulkers.color(q.print())); x.put("waar", q.waar()); x.put("zeker", q.zeker()); x.put("uit", memory.shulkerOff(q.id()));
                    x.put("inhoud", q.print().contains("|") ? q.print().substring(q.print().indexOf('|') + 1).replace("|", ", ").replace("=", " x") : "leeg");
                    x.put("afstand", q.plek().equals("inventaris") || !q.dim().equals(dim) ? 0 : (int) Math.sqrt(me.distSqr(new BlockPos(q.x(), q.y(), q.z()))));
                    return x;
                }).toList());
            l.put("aantalKisten", memory.chests().stream().filter(ch -> ch.dim().equals(dim)).count());
            lastLists = l;
        }
        m.putAll(lastLists);
        m.put("instellingen", settings()); m.put("opnames", sessions); m.put("modeltest", modelTest); m.put("installeren", installing == null ? "" : installing);
        var st = new LinkedHashMap<String, Object>(Style.current().summary()); st.put("bezig", styleStatus.equals("bezig")); m.put("stijl", st);
    }


    private Map<String, Object> snapshot(Minecraft c) {
        var p = c.player; var m = new LinkedHashMap<String, Object>();
        web(c, m);
        m.put("tik", tick); m.put("dimensie", dim);
        m.put("pos", List.of(p.getX(), p.getY(), p.getZ()));
        var v = p.getDeltaMovement(); m.put("snelheid", List.of(v.x, v.y, v.z));
        m.put("yaw", p.getYRot()); m.put("pitch", p.getXRot());
        m.put("opGrond", p.onGround()); m.put("elytra", p.isFallFlying()); m.put("vliegt", p.getAbilities().flying);
        m.put("leven", p.getHealth()); m.put("honger", p.getFoodData().getFoodLevel()); m.put("lucht", p.getAirSupply());
        m.put("slot", p.getInventory().getSelectedSlot());
        var inv = new ArrayList<List<Object>>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) { var s = p.getInventory().getItem(i); if (!s.isEmpty()) inv.add(List.of(i, Brain.itemId(s), s.getCount(), s.getDamageValue())); }
        m.put("inventaris", inv);
        // Per vak de enchants (ook van wat hij draagt of vasthoudt), zodat van buitenaf te controleren is wat erop zit.
        var ench = new LinkedHashMap<String, String>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) { var s = p.getInventory().getItem(i); if (Owned.enchanted(s)) ench.put(String.valueOf(i), Owned.text(s)); }
        m.put("enchants", ench);
        // Waar je naar kijkt: binnen bereik (wat je kunt slaan) of verder weg tot 128 blokken, ook tijdens vliegen.
        HitResult look = c.hitResult;
        if (look instanceof net.minecraft.world.phys.EntityHitResult e)
            m.put("doel", Map.of("wezen", net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getEntity().getType()).toString(),
                "afstand", Math.round(e.getEntity().distanceTo(p) * 10) / 10.0));
        else {
            if (!(look instanceof BlockHitResult b0) || b0.getType() != HitResult.Type.BLOCK) look = p.pick(128, 1f, false);
            if (look instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK)
                m.put("doel", Map.of("pos", Recorder.pos(h.getBlockPos()), "blok", World.id(c.level.getBlockState(h.getBlockPos())), "kant", h.getDirection().getName(),
                    "afstand", Math.round(Math.sqrt(h.getBlockPos().distToCenterSqr(p.getEyePosition())) * 10) / 10.0));
        }
        var screen = c.gui.screen();
        m.put("scherm", screen == null ? "" : screen.getClass().getSimpleName());
        if (screen instanceof AbstractContainerScreen<?> s) {
            var slots = new ArrayList<List<Object>>();
            for (var slot : s.getMenu().slots) if (!slot.getItem().isEmpty()) slots.add(List.of(slot.index, Brain.itemId(slot.getItem()), slot.getItem().getCount(), slot.container == p.getInventory()));
            m.put("menu", slots);
            var me = new LinkedHashMap<String, String>();
            for (var slot : s.getMenu().slots) if (Owned.enchanted(slot.getItem())) me.put(String.valueOf(slot.index), Owned.text(slot.getItem()));
            m.put("menuEnchants", me);
        }
        m.put("ai", Map.of("actief", brain.active(), "status", brain.status(), "extern", externalLeft > 0, "toegestaan", allowed()));
        // "opname" is al gevuld door web() (aan, map, labels, ...); hier niet overschrijven.
        if (Recorder.current() != null) m.put("activiteit", Recorder.current().label().name().toLowerCase(Locale.ROOT));
        m.put("toetsen", Map.copyOf(externalKeys));
        return m;
    }
}
