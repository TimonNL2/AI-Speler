package nl.timon.aispeler;

import net.fabricmc.loader.api.FabricLoader;
import java.lang.reflect.*;
import java.util.*;

/** Leest welke modules van een client-mod (nu Meteor) aanstaan. Via reflectie, zodat de AI-speler zonder Meteor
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
    /** Ziet de tekst eruit als een commando voor een client-mod (Meteor ".", Baritone "#")? */
    static boolean clientCommand(String text) { return text.startsWith(".") || text.startsWith("#"); }
}
