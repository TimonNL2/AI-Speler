package nl.timon.aispeler;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Alle recepten van Minecraft zelf, ook die je nog niet in je receptenboek hebt: werkbank (met en zonder vorm),
 * oven en steenzaag. Gelezen uit de gegevens die in het spel zitten (data/minecraft/recipe en de item-tags),
 * dus ze kloppen altijd met deze Minecraft-versie. Het lezen zelf is puur tekstwerk, zodat het te testen is. */
final class Recipes {
    static final String CRAFT = "craft", SMELT = "smelt", CUT = "cut", STRIP = "strip", WET = "wet";

    /** recipeJson: bestandsnaam → inhoud; tagJson: tagnaam (zonder #, bv. minecraft:planks) → inhoud. */
    static Map<String, List<Crafting.Recipe>> parse(Map<String, String> recipeJson, Map<String, String> tagJson) {
        var tags = new HashMap<String, JsonObject>();
        tagJson.forEach((k, v) -> { try { tags.put(k, JsonParser.parseString(v).getAsJsonObject()); } catch (RuntimeException ignored) {} });
        var cache = new HashMap<String, List<String>>();
        var out = new HashMap<String, List<Crafting.Recipe>>();
        for (var e : new TreeMap<>(recipeJson).entrySet()) {
            try {
                var r = recipe(JsonParser.parseString(e.getValue()).getAsJsonObject(), tags, cache);
                // Diamond of lapis ore smelten doet niemand: missen is dan "diamond", en dat kan hij zelf minen.
                if (r != null && r.kind().equals(SMELT) && (r.result().equals("minecraft:diamond") || r.result().equals("minecraft:lapis_lazuli") || r.result().equals("minecraft:coal"))) continue;
                if (r != null) out.computeIfAbsent(r.result(), k -> new ArrayList<>()).add(r);
            } catch (RuntimeException ignored) { /* vreemd recept: overslaan */ }
        }
        // Strippen met een axe: log of wood neerzetten, rechtsklikken, weer hakken (gezien 25-12: stripped_dark_oak_wood kon hij niet maken).
        for (String w : List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak", "poplar"))
            for (String k : List.of("_log", "_wood")) strip(out, w + k);
        for (String w : List.of("crimson", "warped")) for (String k : List.of("_stem", "_hyphae")) strip(out, w + k);
        strip(out, "bamboo_block");
        // Concrete: powder neerzetten, water erop, water terug in de bucket, hakken (gezien 25-12: 94 gray concrete overgeslagen).
        for (String col : List.of("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"))
            out.computeIfAbsent("minecraft:" + col + "_concrete", k -> new ArrayList<>()).add(new Crafting.Recipe("minecraft:" + col + "_concrete", 1, 1, 1, List.of(List.of("minecraft:" + col + "_concrete_powder")), WET));
        // String: een cobweb neerzetten en met een sword kapotslaan (timon heeft geen spider farm; gezien 25-12: dispensers bleven weg).
        out.computeIfAbsent("minecraft:string", k -> new ArrayList<>()).add(new Crafting.Recipe("minecraft:string", 1, 1, 1, List.of(List.of("minecraft:cobweb")), STRIP));
        // Werkbank eerst, dan steenzaag, dan oven: craften is het snelst.
        for (var l : out.values()) l.sort(Comparator.comparingInt(r -> switch (r.kind()) { case CRAFT -> 0; case CUT -> 1; default -> 2; }));
        return out;
    }

    private static void strip(Map<String, List<Crafting.Recipe>> out, String from) {
        out.computeIfAbsent("minecraft:stripped_" + from, k -> new ArrayList<>()).add(new Crafting.Recipe("minecraft:stripped_" + from, 1, 1, 1, List.of(List.of("minecraft:" + from)), STRIP));
    }
    private static Crafting.Recipe recipe(JsonObject o, Map<String, JsonObject> tags, Map<String, List<String>> cache) {
        String type = o.get("type").getAsString().replace("minecraft:", "");
        String result; int count = 1;
        var res = o.get("result");
        if (res == null) return null;
        if (res.isJsonPrimitive()) result = res.getAsString();
        else { result = res.getAsJsonObject().get("id").getAsString(); if (res.getAsJsonObject().has("count")) count = res.getAsJsonObject().get("count").getAsInt(); }
        result = full(result);
        switch (type) {
            case "crafting_shaped" -> {
                var pattern = o.getAsJsonArray("pattern"); var key = o.getAsJsonObject("key");
                int h = pattern.size(), w = 0;
                for (var row : pattern) w = Math.max(w, row.getAsString().length());
                var cells = new ArrayList<List<String>>();
                for (var row : pattern) {
                    String s = row.getAsString();
                    for (int x = 0; x < w; x++) {
                        char ch = x < s.length() ? s.charAt(x) : ' ';
                        if (ch == ' ') { cells.add(List.of()); continue; }
                        var ids = ingredient(key.get(String.valueOf(ch)), tags, cache);
                        if (ids.isEmpty()) return null;
                        cells.add(ids);
                    }
                }
                return new Crafting.Recipe(result, count, w, h, cells, CRAFT);
            }
            case "crafting_shapeless" -> {
                var cells = new ArrayList<List<String>>();
                for (var i : o.getAsJsonArray("ingredients")) { var ids = ingredient(i, tags, cache); if (ids.isEmpty()) return null; cells.add(ids); }
                if (cells.isEmpty() || cells.size() > 9) return null;
                return new Crafting.Recipe(result, count, 0, 0, cells, CRAFT);
            }
            case "crafting_transmute" -> { // bv. shulker + kleurstof = gekleurde shulker
                var a = ingredient(o.get("input"), tags, cache); var b = ingredient(o.get("material"), tags, cache);
                if (a.isEmpty() || b.isEmpty()) return null;
                return new Crafting.Recipe(result, count, 0, 0, List.of(a, b), CRAFT);
            }
            case "smelting" -> {
                var a = ingredient(o.get("ingredient"), tags, cache);
                return a.isEmpty() ? null : new Crafting.Recipe(result, count, 0, 0, List.of(a), SMELT);
            }
            case "stonecutting" -> {
                var a = ingredient(o.get("ingredient"), tags, cache);
                return a.isEmpty() ? null : new Crafting.Recipe(result, count, 0, 0, List.of(a), CUT);
            }
            default -> { return null; } // smeden, kampvuur, roker, hoogoven (de oven kan hetzelfde) en speciale recepten
        }
    }

    /** "minecraft:stick", "#minecraft:planks" of een lijst daarvan → item-ids. */
    static List<String> ingredient(JsonElement e, Map<String, JsonObject> tags, Map<String, List<String>> cache) {
        var out = new ArrayList<String>();
        if (e == null || e.isJsonNull()) return out;
        if (e.isJsonArray()) { for (var x : e.getAsJsonArray()) for (var id : ingredient(x, tags, cache)) if (!out.contains(id)) out.add(id); return out; }
        if (e.isJsonObject()) { // oude vorm {"item": ...} / {"tag": ...}
            var o = e.getAsJsonObject();
            if (o.has("item")) out.add(full(o.get("item").getAsString()));
            else if (o.has("tag")) out.addAll(tag(full(o.get("tag").getAsString()), tags, cache, 0));
            return out;
        }
        String s = e.getAsString();
        if (s.startsWith("#")) return new ArrayList<>(tag(full(s.substring(1)), tags, cache, 0));
        out.add(full(s));
        return out;
    }
    private static List<String> tag(String name, Map<String, JsonObject> tags, Map<String, List<String>> cache, int depth) {
        var hit = cache.get(name);
        if (hit != null) return hit;
        var out = new ArrayList<String>();
        var o = tags.get(name);
        if (o != null && depth < 8)
            for (var v : o.getAsJsonArray("values")) {
                String s = v.isJsonObject() ? v.getAsJsonObject().get("id").getAsString() : v.getAsString();
                if (s.startsWith("#")) { for (var id : tag(full(s.substring(1)), tags, cache, depth + 1)) if (!out.contains(id)) out.add(id); }
                else if (!out.contains(full(s))) out.add(full(s));
            }
        cache.put(name, out);
        return out;
    }
    static String full(String id) { return id.contains(":") ? id : "minecraft:" + id; }

    private static Map<String, List<Crafting.Recipe>> vanilla;
    /** De recepten van deze Minecraft-versie, uit de gegevens in het spel zelf (één keer gelezen). */
    static synchronized Map<String, List<Crafting.Recipe>> vanilla() {
        if (vanilla != null) return vanilla;
        var rec = new HashMap<String, String>(); var tags = new HashMap<String, String>();
        try (var pack = net.minecraft.server.packs.repository.ServerPacksSource.createVanillaPackSource().fullResources()) {
            pack.listResources(net.minecraft.server.packs.PackType.SERVER_DATA, "minecraft", "recipe", (id, io) -> read(io, s -> rec.put(id.toString(), s)));
            pack.listResources(net.minecraft.server.packs.PackType.SERVER_DATA, "minecraft", "tags/item", (id, io) -> {
                String p = id.getPath(); // tags/item/planks.json
                read(io, s -> tags.put(id.getNamespace() + ":" + p.substring("tags/item/".length(), p.length() - 5), s));
            });
        } catch (RuntimeException e) { AiSpeler.LOG.warn("Recepten lezen mislukt", e); }
        if (rec.isEmpty()) fromJar(rec, tags); // reserveroute: rechtstreeks uit het Minecraft-jarbestand
        vanilla = parse(rec, tags);
        AiSpeler.LOG.info("Recepten: {} bestanden, {} items te maken", rec.size(), vanilla.size());
        return vanilla;
    }
    private static void fromJar(Map<String, String> rec, Map<String, String> tags) {
        try {
            var src = net.minecraft.client.Minecraft.class.getProtectionDomain().getCodeSource();
            if (src == null) return;
            var path = java.nio.file.Path.of(src.getLocation().toURI());
            if (!java.nio.file.Files.isRegularFile(path)) return;
            try (var z = new java.util.zip.ZipFile(path.toFile())) {
                for (var e : java.util.Collections.list(z.entries())) {
                    String n = e.getName();
                    if (n.startsWith("data/minecraft/recipe/") && n.endsWith(".json")) rec.put(n, new String(z.getInputStream(e).readAllBytes(), StandardCharsets.UTF_8));
                    else if (n.startsWith("data/minecraft/tags/item/") && n.endsWith(".json")) tags.put("minecraft:" + n.substring(25, n.length() - 5), new String(z.getInputStream(e).readAllBytes(), StandardCharsets.UTF_8));
                }
            }
        } catch (Exception e) { AiSpeler.LOG.warn("Recepten uit het jarbestand lezen mislukt", e); }
    }
    private static void read(net.minecraft.server.packs.resources.IoSupplier<InputStream> io, java.util.function.Consumer<String> to) {
        try (var in = io.get()) { to.accept(new String(in.readAllBytes(), StandardCharsets.UTF_8)); } catch (Exception ignored) {}
    }
    /** Vanilla-recepten plus wat in je receptenboek staat (recepten van mods of de server). */
    /** Gereedschap en armor omsmelten tot nuggets: nooit doen. Zonder ijzer in huis werd dat zijn plan voor ijzer: 302 ingots nodig voor 17
     * buckets (30-12), in plaats van 51 of raw iron minen. */
    static boolean meltsGear(Crafting.Recipe r) { return r.kind().equals(SMELT) && r.result().endsWith("_nugget"); }
    static Map<String, List<Crafting.Recipe>> all(net.minecraft.client.Minecraft c) {
        var out = new HashMap<String, List<Crafting.Recipe>>();
        vanilla().forEach((k, v) -> out.put(k, new ArrayList<>(v.stream().filter(r -> !meltsGear(r)).toList())));
        Workbench.recipes(c).forEach((k, v) -> {
            var l = out.computeIfAbsent(k, x -> new ArrayList<>());
            for (var r : v) if (l.stream().noneMatch(o -> o.kind().equals(CRAFT) && o.cells().size() == r.cells().size() && o.width() == r.width())) l.add(r);
        });
        return out;
    }
    private static volatile java.util.Set<String> smeltInputs;
    /** Kan dit in een oven (vanilla smeltrecept)? Alleen zulke items mogen in een smeltmachine (gezien: quartz blocks,
     * coal ore en een powered rail in jouw smelter). */
    static boolean smeltable(String id) {
        var set = smeltInputs;
        String i = id.replace("minecraft:", "");
        if (set == null) {
            set = new java.util.HashSet<>();
            try { for (var l : vanilla().values()) for (var r : l) if (r.kind().equals(SMELT)) for (var cell : r.cells()) set.addAll(cell); }
            catch (Throwable t) { set = null; } // buiten het spel (tests): op naam schatten
            if (set == null || set.isEmpty()) {
                return Plan.SMELT.containsKey(i) || i.endsWith("_ore") || i.startsWith("raw_") || i.endsWith("_log") || i.endsWith("_wood")
                    || i.equals("quartz_block") || i.equals("ancient_debris") || i.equals("clay_ball") || i.equals("kelp") || i.equals("cactus")
                    || i.matches("(beef|chicken|porkchop|mutton|rabbit|cod|salmon|potato)");
            }
            smeltInputs = set;
        }
        return set.contains("minecraft:" + i);
    }
}
