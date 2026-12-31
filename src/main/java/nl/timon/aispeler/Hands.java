package nl.timon.aispeler;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.inventory.Slot;
import java.util.*;

/** Virtuele handen: de AI bedient Minecraft uitsluitend zoals jij, met toetsen die ingedrukt worden en een muis die
 * beweegt. Muisbeweging is in pixels en gaat door dezelfde gevoeligheid, omkering en vloeiende camera als je echte muis.
 * Niets zet rechtstreeks een kijkhoek of hakt een blok buiten de gewone invoer om. */
public final class Hands {
    public enum Key { VOORUIT, ACHTERUIT, LINKS, RECHTS, SPRING, SNEAK, SPRINT, AANVAL, GEBRUIK, GOOI, WISSEL_HAND, INVENTARIS }

    private final Map<Key, Boolean> held = new EnumMap<>(Key.class);
    /** Welke toetsen de AI nu vasthoudt (voor het logboek). */
    String heldKeys() {
        var sb = new StringBuilder();
        for (var e : held.entrySet()) if (e.getValue()) sb.append(sb.isEmpty() ? "" : "+").append(e.getKey().name().toLowerCase(java.util.Locale.ROOT));
        return sb.isEmpty() ? "-" : sb.toString();
    }
    /** Houdt de AI een bewegingstoets vast (lopen, opzij, springen)? */
    boolean moving() {
        for (var k : new Key[]{Key.VOORUIT, Key.ACHTERUIT, Key.LINKS, Key.RECHTS, Key.SPRING}) if (held.getOrDefault(k, false)) return true;
        return false;
    }
    private static double pendingX, pendingY;
    private static boolean injected;
    /** Menselijke muisbeweging in deze frame, gemeten vóór de AI iets toevoegt. */
    private static double humanMove;
    /** Wanneer jij voor het laatst zelf de muis bewoog in het spel. */
    static volatile long mouseT;

    static KeyMapping mapping(Minecraft c, Key k) {
        var o = c.options;
        return switch (k) {
            case VOORUIT -> o.keyUp; case ACHTERUIT -> o.keyDown; case LINKS -> o.keyLeft; case RECHTS -> o.keyRight;
            case SPRING -> o.keyJump; case SNEAK -> o.keyShift; case SPRINT -> o.keySprint; case AANVAL -> o.keyAttack;
            case GEBRUIK -> o.keyUse; case GOOI -> o.keyDrop; case WISSEL_HAND -> o.keySwapOffhand; case INVENTARIS -> o.keyInventory;
        };
    }
    static InputConstants.Key key(KeyMapping m) { return InputConstants.getKey(m.saveString()); }

    /** Houdt een toets vast of laat hem los, net als de toetsenbordafhandeling van Minecraft. */
    /** Nooit een iron golem raken (1-1: hij sloeg de bot dood tijdens het breken van chests): staat hij in het richtkruis, dan niet slaan. */
    private static boolean golem(Minecraft c, Key k) {
        return k == Key.AANVAL && c.hitResult instanceof net.minecraft.world.phys.EntityHitResult e && World.golem(e.getEntity());
    }
    void hold(Minecraft c, Key k, boolean down) {
        if (down && golem(c, k)) down = false;
        boolean was = held.getOrDefault(k, false);
        var m = mapping(c, k);
        // Al zo, tenzij Minecraft de toets intussen losliet (menu, ander venster): dan opnieuw indrukken.
        if (was == down && !(down && !m.isDown() && !toggled(c, k))) return;
        var key = key(m);
        if (key.equals(InputConstants.UNKNOWN)) return;
        if (toggled(c, k)) {
            // Bij "wisselen" in plaats van "vasthouden" schakelt één druk de stand om, net als bij jou.
            if (m.isDown() != down) { KeyMapping.set(key, true); KeyMapping.set(key, false); }
        } else {
            KeyMapping.set(key, down);
            if (down) KeyMapping.click(key);
        }
        held.put(k, down);
    }
    private static boolean toggled(Minecraft c, Key k) {
        return k == Key.SPRINT && c.options.toggleSprint().get() || k == Key.SNEAK && c.options.toggleCrouch().get();
    }
    /** Eén keer kort drukken (indrukken en loslaten in dezelfde tick telt voor Minecraft als één klik). */
    void tap(Minecraft c, Key k) {
        // Rechtsklik op een werkbank, kist of oven terwijl ik sluip (ook: omlaag vliegen = sluiptoets) zet het blok in mijn
        // hand erop in plaats van het menu te openen. Gezien op Stonehaven: een kei bovenop je werkbank. Dan eerst loslaten.
        if (k == Key.GEBRUIK && c.player != null && c.level != null && (Boolean.TRUE.equals(held.get(Key.SNEAK)) || c.player.isShiftKeyDown())
                && c.hitResult instanceof net.minecraft.world.phys.BlockHitResult b && c.hitResult.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                && (c.level.getBlockEntity(b.getBlockPos()) != null || World.usable(c.level.getBlockState(b.getBlockPos())))) {
            hold(c, Key.SNEAK, false); return;
        }
        if (golem(c, k)) return;
        var key = key(mapping(c, k));
        if (key.equals(InputConstants.UNKNOWN)) return;
        KeyMapping.click(key);
    }
    void hotbar(Minecraft c, int slot) {
        if (slot < 0 || slot > 8) return;
        var key = key(c.options.keyHotbarSlots[slot]);
        if (!key.equals(InputConstants.UNKNOWN)) KeyMapping.click(key);
    }
    boolean holding(Key k) { return held.getOrDefault(k, false); }

    /** Laat alle toetsen los die de AI vasthoudt. */
    void releaseAll(Minecraft c) {
        for (var k : List.copyOf(held.keySet())) hold(c, k, false);
        held.clear();
        synchronized (Hands.class) { pendingX = pendingY = 0; }
    }

    /** Beweegt de muis met zoveel pixels. Wordt in de volgende frame verwerkt door Minecraft zelf. */
    static synchronized void move(double dx, double dy) {
        if (Double.isFinite(dx) && Double.isFinite(dy)) { pendingX += dx; pendingY += dy; }
    }
    /** Aangeroepen door de mixin in iedere frame: geeft de AI-beweging door aan Minecraft en meet de jouwe. */
    public static synchronized double[] drain(double humanX, double humanY, boolean live) {
        humanMove = Math.max(humanMove, Math.hypot(humanX, humanY));
        if (live && Math.hypot(humanX, humanY) > 2) mouseT = System.currentTimeMillis();
        // Draait Minecraft deze frame niet met de muis (muis los, venster op de achtergrond, net uit bed): niets
        // doorgeven, dan draait fallback() de speler zelf. Gezien: na slapen bleef de kijkrichting vastzitten.
        if (!live) return new double[] { 0, 0 };
        double[] d = {pendingX, pendingY};
        pendingX = pendingY = 0;
        injected = true;
        return d;
    }
    /** Als het venster geen muis vastheeft, draait Minecraft niet met de muis. Dan passen we dezelfde formule toe. */
    static void fallback(Minecraft c) {
        double dx, dy;
        synchronized (Hands.class) {
            if (injected) { injected = false; return; }
            dx = pendingX; dy = pendingY; pendingX = pendingY = 0;
        }
        if (c.player == null || dx == 0 && dy == 0) return;
        double s = c.options.sensitivity().get() * .6 + .2, f = s * s * s * 8;
        c.player.turn(dx * f * (c.options.invertMouseX().get() ? -1 : 1), dy * f * (c.options.invertMouseY().get() ? -1 : 1));
    }
    /** Pixels nodig voor een draai van zoveel graden, met jouw gevoeligheid. */
    static double pixels(Minecraft c, double degrees) {
        double s = c.options.sensitivity().get() * .6 + .2, f = s * s * s * 8;
        return degrees / (f * .15);
    }

    /** Heeft de speler zelf iets ingedrukt of de muis bewogen? Dan neemt hij het over. */
    /** Ticks waarin muisbeweging niet telt: net na het sluiten van de chat of een menu springt de cursor naar het midden. */
    private int calm = 20;
    private final java.util.ArrayDeque<Double> recent = new java.util.ArrayDeque<>();
    /** Echt overnemen met de muis: in de laatste halve seconde in minstens 4 ticks bewogen en samen meer dan 60 pixels.
     * Eén losse sprong (cursor naar het midden, een tik tegen het bureau) telt niet. */
    static boolean takeover(java.util.Collection<Double> lastTicks) {
        int ticks = 0; double sum = 0;
        for (double m : lastTicks) { if (m > 2) ticks++; sum += m; }
        // Bewust overnemen is een flinke, aanhoudende beweging; een hand op de muis of een tikje telt niet.
        return ticks >= 6 && sum > 200;
    }
    void settle() { calm = 20; }
    /** Waarom het als overnemen telde (voor de melding, zodat je ziet wat er gebeurde). */
    String reason = "";
    /** Hoe lang (ticks) je elke muisknop echt vasthoudt, gelezen uit GLFW (de fysieke muis, niet wat een mod doorgeeft). */
    private final int[] mouseHeld = new int[3];
    private static java.lang.reflect.Method glfwButton;
    private static boolean glfwTried;
    /** De fysieke muisknop volgens GLFW (via reflectie, LWJGL zit niet in de compileerset). Lukt dat niet: wat Minecraft bijhoudt. */
    private static boolean physicalButton(Minecraft c, long win, int b) {
        if (!glfwTried) {
            glfwTried = true;
            try { glfwButton = Class.forName("org.lwjgl.glfw.GLFW").getMethod("glfwGetMouseButton", long.class, int.class); }
            catch (ReflectiveOperationException | LinkageError e) { glfwButton = null; }
        }
        if (glfwButton != null) try { return (int) glfwButton.invoke(null, win, b) == 1; } catch (ReflectiveOperationException | RuntimeException e) { glfwButton = null; }
        return b == 0 ? c.mouseHandler.isLeftPressed() : b == 1 ? c.mouseHandler.isRightPressed() : c.mouseHandler.isMiddlePressed();
    }
    /** Drukt jij nu zelf een bewegingstoets in (toetsenbord)? Zonder iets bij te houden, voor de redder in nood. */
    /** Houd jij nu zelf een muisknop ingedrukt? */
    static boolean physicalMouse(Minecraft c) { return c.isWindowActive() && (physicalButton(c, c.getWindow().handle(), 0) || physicalButton(c, c.getWindow().handle(), 1)); }
    static boolean physicalMoveKey(Minecraft c) {
        if (!c.isWindowActive()) return false;
        var o = c.options;
        for (var m : List.of(o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keyShift)) {
            var k = key(m);
            if (k.getType() != InputConstants.Type.MOUSE && k.getValue() >= 0 && InputConstants.isKeyDown(k.getValue())) return true;
        }
        return false;
    }
    boolean humanInput(Minecraft c) {
        double moved;
        synchronized (Hands.class) { moved = humanMove; humanMove = 0; }
        // Alleen als Minecraft echt de muis vastheeft en het venster actief is draait jouw muis de speler. Anders
        // (ander venster, browser, muis los, net een menu dicht) telt het niet: dan gebruik je je pc gewoon.
        boolean live = c.gui.screen() == null && c.mouseHandler.isMouseGrabbed() && c.isWindowActive();
        if (!live) { calm = 20; recent.clear(); java.util.Arrays.fill(mouseHeld, 0); return false; }
        long win = c.getWindow().handle();
        for (int b = 0; b < 3; b++) mouseHeld[b] = physicalButton(c, win, b) && calm == 0 ? mouseHeld[b] + 1 : 0;
        if (calm > 0) { calm--; recent.clear(); }
        // Timon (22-12): de muis (bewegen en knoppen) neemt hem niet meer over; "Left Button" pauzeerde hem steeds
        // ten onrechte. Pauzeren en verdergaan doe je met F10; alleen bewegingstoetsen op het toetsenbord tellen nog.
        var o = c.options;
        for (var m : List.of(o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keyAttack, o.keyUse, o.keyDrop, o.keyInventory)) {
            var k = key(m);
            boolean physical = switch (k.getType()) {
                case MOUSE -> false;
                default -> k.getValue() >= 0 && InputConstants.isKeyDown(k.getValue());
            };
            if (physical) { reason = "je drukte " + m.getTranslatedKeyMessage().getString() + " in"; return true; }
        }
        return false;
    }

    /** Drukt een gewone toets in en laat hem los, precies zoals het toetsenbord dat aan Minecraft (en mods als Meteor) doorgeeft.
     * Geen chat-, commando- of gooitoets, en Escape nooit. */
    static String pressRaw(Minecraft c, String name, boolean down) {
        var key = InputConstants.getKey("key.keyboard." + name);
        if (key == InputConstants.UNKNOWN || key.getType() != InputConstants.Type.KEYBOARD) return "Onbekende toets: " + name + ".";
        var o = c.options;
        for (var m : List.of(o.keyChat, o.keyCommand, o.keyDrop)) if (key(m).equals(key)) return "Die toets opent de chat of gooit iets weg; die druk ik niet in.";
        // De vliegtoets terwijl ik vlieg zet het uit: nooit zonder veilige grond vlak onder mij, wie er ook om vraagt.
        if (down && c.player != null && name.equals(ClientMods.flightKey()) && Skills.Fly.flying(c) && !Skills.Land.floor(c, 3)) {
            Log.d("VEILIG", "vliegen blijft aan: geen veilige grond onder mij bij " + c.player.blockPosition().toShortString());
            return "Vliegen blijft aan: er is geen veilige grond vlak onder mij.";
        }
        c.keyboardHandler.keyPress(c.getWindow().handle(), down ? 1 : 0, new net.minecraft.client.input.KeyEvent(key.getValue(), 0, 0));
        return "";
    }

    /** Klikt op een slot in een geopend menu, zoals jij met de muis doet. Shift-klik verplaatst de hele stapel. */
    static int clickLog;
    static boolean click(Minecraft c, Slot slot, boolean shift) { return click(c, slot, 0, shift); }
    /** button 0 = links (hele stapel), 1 = rechts (één item neerleggen of de helft oppakken). */
    static boolean click(Minecraft c, Slot slot, int button, boolean shift) {
        if (!(c.gui.screen() instanceof AbstractContainerScreen<?> screen)) return false;
        double x = Access.left(screen) + slot.x + 8, y = Access.top(screen) + slot.y + 8;
        // Let op: sinds 26.x zijn de muisknoppen niet meer de GLFW-nummers 0/1 maar InputConstants (links = 1, rechts = 3).
        // Met 0 deed een klik in een menu helemaal niets; dat was waarom hij niets uit kisten pakte.
        int b = button == 1 ? com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT : com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT;
        // Een klik op een vak stuurt het spel als één klik-pakket (oppakken/neerleggen, of shift-klik). Via de schermknoppen
        // (mouseClicked + mouseReleased in dezelfde tik) zag de server rechtsklikken anders dan de client: in een echte client
        // getest kwamen er dan 2 items per klik in een vak, of in het verkeerde vak. Dit is precies wat één klik verstuurt.
        if (c.gameMode != null && slot.index >= 0 && slot.index < screen.getMenu().slots.size() && screen.getMenu().slots.get(slot.index) == slot) {
            if (Boolean.getBoolean("aispeler.kliklog") && clickLog++ < 300) Log.d("KLIK", "vak " + slot.index + " knop " + button + (shift ? " shift" : "") + " voor " + slot.getItem().getCount() + " cursor " + screen.getMenu().getCarried().getCount() + " state " + screen.getMenu().getStateId());
            c.gameMode.handleContainerInput(screen.getMenu().containerId, slot.index, button == 1 ? 1 : 0,
                shift ? net.minecraft.world.inventory.ContainerInput.QUICK_MOVE : net.minecraft.world.inventory.ContainerInput.PICKUP, c.player);
            return true;
        }
        var info = new MouseButtonInfo(b, shift ? com.mojang.blaze3d.platform.InputConstants.MOD_SHIFT : 0);
        var e = new MouseButtonEvent(x, y, info);
        screen.mouseClicked(e, false);
        screen.mouseReleased(e);
        return true;
    }
    /** De hele stapel uit dit vak weggooien (Ctrl+Q boven het vak), zonder cursor. */
    static void throwStack(Minecraft c, Slot slot) {
        if (!(c.gui.screen() instanceof AbstractContainerScreen<?> screen) || c.gameMode == null) return;
        c.gameMode.handleContainerInput(screen.getMenu().containerId, slot.index, 1, net.minecraft.world.inventory.ContainerInput.THROW, c.player);
    }
    /** Cijfertoets boven een vak (zoals jij 1-9 indrukt met de muis op een item): wisselt dat vak met hotbarvak 'hotbar'. */
    static void swap(Minecraft c, Slot slot, int hotbar) {
        if (!(c.gui.screen() instanceof AbstractContainerScreen<?> screen) || c.gameMode == null) return;
        c.gameMode.handleContainerInput(screen.getMenu().containerId, slot.index, hotbar, net.minecraft.world.inventory.ContainerInput.SWAP, c.player);
    }
    /** Klik met links op een plek in het menu (bv. een receptknop van de steenzaag), in schermpixels. */
    static boolean clickAt(Minecraft c, double x, double y) {
        if (!(c.gui.screen() instanceof AbstractContainerScreen<?> screen)) return false;
        var e = new MouseButtonEvent(x, y, new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
        screen.mouseClicked(e, false);
        screen.mouseReleased(e);
        return true;
    }
    /** Klik met de muis op een plek in elk scherm (Respawn op het doodsscherm). */
    static void clickScreen(Minecraft c, double x, double y) {
        var screen = c.gui.screen(); if (screen == null) return;
        var e = new MouseButtonEvent(x, y, new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
        screen.mouseClicked(e, false);
        screen.mouseReleased(e);
    }
    /** Scrollen met het muiswiel boven het menu (negatief = omlaag). */
    static void scroll(Minecraft c, double x, double y, double amount) {
        if (c.gui.screen() != null) c.gui.screen().mouseScrolled(x, y, 0, amount);
    }
    /** Shift-klik die het spel niet oppakte (de muisklik kwam niet aan): dezelfde actie die de shift-klik zelf doet. */
    static void quickMove(Minecraft c, Slot slot) {
        if (!(c.gui.screen() instanceof AbstractContainerScreen<?> screen) || c.gameMode == null) return;
        c.gameMode.handleContainerInput(screen.getMenu().containerId, slot.index, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, c.player);
    }
    /** Waarom een klik niets deed, voor het logboek. */
    static String clickInfo(Minecraft c, Slot slot) {
        if (!(c.gui.screen() instanceof AbstractContainerScreen<?> screen)) return "geen menu";
        return screen.getClass().getSimpleName() + " / " + screen.getMenu().getClass().getSimpleName() + ", vak " + slot.index + " (" + slot.getItem().getCount() + "x "
            + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()).getPath() + "), cursor " + (screen.getMenu().getCarried().isEmpty() ? "leeg" : screen.getMenu().getCarried().getCount() + "x " + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(screen.getMenu().getCarried().getItem()).getPath())
            + ", klik op " + (Access.left(screen) + slot.x + 8) + "," + (Access.top(screen) + slot.y + 8);
    }
    /** Sluit het menu zoals Escape dat doet. */
    static void closeScreen(Minecraft c) {
        if (c.gui.screen() != null) { AiSpeler.beforeClose(c); c.gui.screen().onClose(); }
    }
}
