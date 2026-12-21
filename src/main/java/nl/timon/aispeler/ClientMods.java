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
    /** Een vliegmodule zoals Meteor "flight" (of "elytra-fly" e.d.). */
    static boolean flying(Set<String> modules) {
        for (String n : modules) { String l = n.toLowerCase(Locale.ROOT); if (l.contains("flight") || l.contains("fly")) return true; }
        return false;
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
