package nl.timon.aispeler;

import net.fabricmc.loader.api.FabricLoader;
import java.lang.reflect.*;
import java.util.*;

/** Informatie over andere mods: welke modules van Meteor aanstaan, en bij welke mod een scherm, knop of toets hoort.
 * Modules lezen gaat via reflectie, zodat de AI-speler zonder Meteor
 * gewoon start en een andere Meteor-versie hooguit deze informatie mist. */
final class ClientMods {
    private ClientMods() {}
    private static Boolean meteor;
    private static boolean broken;
    private static Method get, active, all, isActive;
    private static Field name;

    /** Namen van actieve modules, of een lege set als dat niet te lezen is. */
    static Set<String> active() {
        if (meteor == null) meteor = FabricLoader.getInstance().isModLoaded("meteor-client");
        if (!meteor || broken) return Set.of();
        try {
            if (get == null) {
                Class<?> modules = Class.forName("meteordevelopment.meteorclient.systems.modules.Modules");
                get = modules.getMethod("get");
                try { active = modules.getMethod("getActive"); } catch (NoSuchMethodException e) { all = modules.getMethod("getAll"); }
                Class<?> module = Class.forName("meteordevelopment.meteorclient.systems.modules.Module");
                name = module.getField("name");
                isActive = module.getMethod("isActive");
            }
            Object m = get.invoke(null);
            if (m == null) return Set.of();
            var out = new TreeSet<String>();
            var list = (Iterable<?>) (active != null ? active.invoke(m) : all.invoke(m));
            for (Object mod : List.copyOf((Collection<?>) list)) {
                if (active == null && !(Boolean) isActive.invoke(mod)) continue;
                out.add(String.valueOf(name.get(mod)));
            }
            return out;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            broken = true;
            AiSpeler.LOG.warn("Meteor-modules niet leesbaar; opname gaat verder zonder modulestatus", e);
            return Set.of();
        }
    }
    /** "geen" (Meteor niet geïnstalleerd), "kapot" (niet te lezen in deze Meteor-versie) of "ok". */
    static String meteorState() {
        if (meteor == null) meteor = FabricLoader.getInstance().isModLoaded("meteor-client");
        return !meteor ? "geen" : broken ? "kapot" : "ok";
    }
    /** Vliegtoets die de mod zag werken: een toets waarna een vliegmodule aan of uit ging. */
    static volatile String learnedFlightKey;
    /** De toets waarmee jij vliegen aanzet: de sneltoets van Meteor Flight, anders de geleerde toets, anders null. */
    static String flightKey() {
        String k = meteorKey("flight");
        return k != null ? k : learnedFlightKey;
    }
    /** Sneltoets van een Meteor-module ("v"), of null. Via reflectie: Module.keybind, Keybind.isSet/isKey/getValue. */
    static String meteorKey(String module) {
        if (meteor == null) meteor = FabricLoader.getInstance().isModLoaded("meteor-client");
        if (!meteor) return null;
        try {
            Class<?> modules = Class.forName("meteordevelopment.meteorclient.systems.modules.Modules");
            Object m = modules.getMethod("get").invoke(null);
            Object mod = modules.getMethod("get", String.class).invoke(m, module);
            if (mod == null) return null;
            Object kb = mod.getClass().getField("keybind").get(mod);
            var k = kb.getClass();
            if (!(Boolean) k.getMethod("isSet").invoke(kb) || !(Boolean) k.getMethod("isKey").invoke(kb)) return null;
            int code = (Integer) k.getMethod("getValue").invoke(kb);
            String name = com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD.getOrCreate(code).getName();
            return name.startsWith("key.keyboard.") ? name.substring(13) : null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }
    /** Welke van de toetsfuncties op één toets ({naam, label, mod}) echt reageren. */
    static List<String[]> reacting(List<String[]> all, boolean screen, boolean f3) {
        var out = new ArrayList<String[]>();
        boolean game = false;
        for (String[] f : all) if (f[2].equals("minecraft") && !f[0].startsWith("key.debug.")) game = true;
        for (String[] f : all) {
            boolean debug = f[0].startsWith("key.debug.");
            if (debug) { if (f3) out.add(f); continue; }
            if (f3) continue; // F3 + toets is een debugcombinatie, niets anders
            if (screen) { if (!f[2].equals("minecraft") || !game) out.add(f); else if (inScreen(f[0])) out.add(f); continue; }
            if (f[2].equals("minecraft") || !game) out.add(f);
        }
        return out;
    }
    /** In het menu van een mod hoort een gedeelde toets bij die mod: hebben functies van de mod van het menu deze toets,
     * dan alleen die. Anders (gewone inventaris, kist) blijft alles uit {@link #reacting} staan. */
    static List<String[]> inMenu(List<String[]> functions, String screenOwner) {
        if (screenOwner == null || screenOwner.equals("minecraft") || screenOwner.equals("?")) return functions;
        var own = new ArrayList<String[]>();
        for (String[] f : functions) if (f[2].equals(screenOwner)) own.add(f);
        return own.isEmpty() ? functions : own;
    }
    /** Minecraft-toetsen die ook in een menu iets doen. */
    private static boolean inScreen(String name) {
        return name.equals("key.inventory") || name.equals("key.drop") || name.equals("key.swapOffhand") || name.startsWith("key.hotbar.") || name.equals("key.pickItem");
    }
    /** Een vliegmodule zoals Meteor "flight" (of "elytra-fly" e.d.). */
    static boolean flying(Set<String> modules) {
        for (String n : modules) { String l = n.toLowerCase(Locale.ROOT); if (l.contains("flight") || l.contains("fly")) return true; }
        return false;
    }
    /** Een gebied in blokken (beide hoeken inclusief) met een naam. */
    record Area(String name, int x1, int y1, int z1, int x2, int y2, int z2) {
        String text() { return x1 + " " + y1 + " " + z1 + " tot " + x2 + " " + y2 + " " + z2; }
    }
    /** Blokken binnen een box met wereldcoördinaten van de randen (zoals MiniHUD die tekent). */
    static Area blocks(String name, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        int x1 = (int) Math.floor(minX + 1e-3), y1 = (int) Math.floor(minY + 1e-3), z1 = (int) Math.floor(minZ + 1e-3);
        int x2 = Math.max(x1, (int) Math.ceil(maxX - 1e-3) - 1), y2 = Math.max(y1, (int) Math.ceil(maxY - 1e-3) - 1), z2 = Math.max(z1, (int) Math.ceil(maxZ - 1e-3) - 1);
        return new Area(name, x1, y1, z1, x2, y2, z2);
    }
    /** Box-vormen van MiniHUD die aanstaan. De geselecteerde vorm komt eerst. Leeg zonder MiniHUD. */
    static List<Area> minihudBoxes() {
        if (!AiSpeler.minihud) return List.of();
        try {
            Class<?> mgr = Class.forName("fi.dy.masa.minihud.renderer.shapes.ShapeManager");
            Object inst = mgr.getField("INSTANCE").get(null);
            Object selected = mgr.getMethod("getSelectedShape").invoke(inst);
            var shapes = new ArrayList<Object>((Collection<?>) mgr.getMethod("getAllShapes").invoke(inst));
            if (selected != null && shapes.remove(selected)) shapes.add(0, selected);
            var out = new ArrayList<Area>();
            for (Object s : shapes) {
                Method box;
                try { box = s.getClass().getMethod("getBox"); } catch (NoSuchMethodException e) { continue; }
                try { if (!(Boolean) s.getClass().getMethod("isEnabled").invoke(s)) continue; } catch (NoSuchMethodException e) { /* geen aan/uit */ }
                if (!(box.invoke(s) instanceof net.minecraft.world.phys.AABB b)) continue;
                String name = String.valueOf(s.getClass().getMethod("getDisplayName").invoke(s));
                out.add(blocks(name, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ));
            }
            return out;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            AiSpeler.LOG.warn("MiniHUD-vormen niet leesbaar", e);
            return List.of();
        }
    }
    record Materials(String name, Map<String, Integer> items, boolean counting) {}
    /** De materialenlijst van Litematica: de open lijst, anders die van de geselecteerde schematic-plaatsing (die telt
     * Litematica op de achtergrond; dan is counting true tot hij klaar is). Null zonder Litematica of plaatsing. */
    static Materials litematicaMaterials() {
        if (!AiSpeler.litematica) return null;
        try {
            Class<?> dm = Class.forName("fi.dy.masa.litematica.data.DataManager");
            Object list = dm.getMethod("getMaterialList").invoke(null);
            String name = null;
            if (list == null) {
                Object pm = dm.getMethod("getSchematicPlacementManager").invoke(null);
                Object pl = pm.getClass().getMethod("getSelectedSchematicPlacement").invoke(pm);
                if (pl == null) return null;
                name = String.valueOf(pl.getClass().getMethod("getName").invoke(pl));
                list = pl.getClass().getMethod("getMaterialList").invoke(pl);
            }
            if (list == null) return null;
            if (name == null) name = String.valueOf(list.getClass().getMethod("getName").invoke(list));
            var items = new TreeMap<String, Integer>();
            for (Object e : (Collection<?>) list.getClass().getMethod("getMaterialsAll").invoke(list)) {
                var st = (net.minecraft.world.item.ItemStack) e.getClass().getMethod("getStack").invoke(e);
                int n = ((Number) e.getClass().getMethod("getCountTotal").invoke(e)).intValue();
                if (st == null || st.isEmpty() || n <= 0) continue;
                items.merge(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).toString(), n, Integer::sum);
            }
            return new Materials(name, items, items.isEmpty());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            AiSpeler.LOG.warn("Litematica-materialenlijst niet leesbaar", e);
            return null;
        }
    }
    /** Het geselecteerde deelgebied van de huidige Litematica-selectie, of null. */
    static Area litematicaSelection() {
        if (!AiSpeler.litematica) return null;
        try {
            Object sm = Class.forName("fi.dy.masa.litematica.data.DataManager").getMethod("getSelectionManager").invoke(null);
            Object sel = sm.getClass().getMethod("getCurrentSelection").invoke(sm);
            if (sel == null) return null;
            Object box = sel.getClass().getMethod("getSelectedSubRegionBox").invoke(sel);
            if (box == null) {
                var all = (List<?>) sel.getClass().getMethod("getAllSubRegionBoxes").invoke(sel);
                if (all.size() != 1) return null;
                box = all.get(0);
            }
            var a = (net.minecraft.core.BlockPos) box.getClass().getMethod("getPos1").invoke(box);
            var b = (net.minecraft.core.BlockPos) box.getClass().getMethod("getPos2").invoke(box);
            if (a == null || b == null) return null;
            String name = String.valueOf(sel.getClass().getMethod("getName").invoke(sel));
            return new Area(name, Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            AiSpeler.LOG.warn("Litematica-selectie niet leesbaar", e);
            return null;
        }
    }

    private static final Map<String, String> OWNERS = new java.util.concurrent.ConcurrentHashMap<>();
    /** Bij welke mod hoort deze klasse (een scherm, een knop)? "minecraft" voor het spel zelf, "?" als het niet te vinden is. */
    static String owner(Class<?> cls) {
        String n = cls.getName();
        if (n.startsWith("net.minecraft.") || n.startsWith("com.mojang.")) return "minecraft";
        return OWNERS.computeIfAbsent(n, k -> {
            String path = k.replace('.', '/') + ".class";
            try {
                for (var mod : FabricLoader.getInstance().getAllMods()) {
                    String id = mod.getMetadata().getId();
                    if (id.equals("java") || id.equals("minecraft")) continue;
                    if (mod.findPath(path).isPresent()) return id;
                }
            } catch (RuntimeException | LinkageError e) { return "?"; }
            return "?";
        });
    }
    /** Mod van een toetsfunctie: de naamruimte van de categorie, anders het tweede deel van "key.mod.naam". */
    static String keyOwner(String name, String categoryNamespace) {
        if (categoryNamespace != null && !categoryNamespace.isEmpty() && !categoryNamespace.equals("minecraft")) return categoryNamespace;
        String[] parts = name.split("\\.");
        return parts.length >= 3 && parts[0].equals("key") ? parts[1] : "minecraft";
    }
    /** Map in de configmap naar een mod: "litematica.json" of "meteor-client/modules.nbt" wordt "litematica" of "meteor-client". */
    static String configOwner(String relative) {
        String first = relative.replace('\\', '/').split("/", 2)[0];
        int dot = first.lastIndexOf('.');
        return relative.contains("/") || dot <= 0 ? first : first.substring(0, dot);
    }
    /** Ziet de tekst eruit als een commando voor een client-mod (Meteor ".", Baritone "#")? */
    static boolean clientCommand(String text) { return text.startsWith(".") || text.startsWith("#"); }
}
