package nl.timon.aispeler;

import java.util.*;

/** Wat moet er gecraft worden? Uit wat je wilt hebben, wat er al is (inventaris en kisten) en de recepten die je kent
 * (je receptenboek) volgt een volgorde van craftstappen: eerst de tussenproducten (stammen → planken), dan het
 * eindproduct, en wat er nog ontbreekt. Puur rekenwerk, zodat het te testen is. */
final class Crafting {
    /** Een recept: per vakje de items die erin mogen (leeg = vakje leeg). width 0 = vormloos (volgorde maakt niet uit). */
    /** kind: "craft" (werkbank/inventaris), "smelt" (oven) of "cut" (steenzaag). */
    record Recipe(String result, int count, int width, int height, List<List<String>> cells, String kind) {
        Recipe(String result, int count, int width, int height, List<List<String>> cells) { this(result, count, width, height, cells, Recipes.CRAFT); }
        boolean small() { return kind.equals(Recipes.CRAFT) && (width == 0 ? cells.stream().filter(l -> !l.isEmpty()).count() <= 4 : width <= 2 && height <= 2); }
    }
    record Step(Recipe recipe, int crafts, List<String> chosen) {}
    record Result(List<Step> steps, Map<String, Integer> raw, Map<String, Integer> missing) {}

    /** Een paar losse ores in de kist trokken het hele plan naar ores ("ik mis 122x copper_ore", 2-1), terwijl hij raw copper of raw iron
     * mijnt. Te weinig ores: dan rekenen zonder die ores, als er dan alleen raw mist. */
    static Result plan(Map<String, Integer> want, Map<String, Integer> have, Map<String, List<Recipe>> recipes) {
        var p = plan0(want, have, recipes);
        for (var metaal : List.of("copper", "iron")) {
            var ores = List.of("minecraft:" + metaal + "_ore", "minecraft:deepslate_" + metaal + "_ore");
            if (ores.stream().noneMatch(p.missing()::containsKey) || ores.stream().anyMatch(want::containsKey)) continue;
            var h = new HashMap<>(have); ores.forEach(h::remove); var q = plan0(want, h, recipes);
            if (q.missing().containsKey("minecraft:raw_" + metaal)) { p = q; have = h; }
        }
        return p;
    }
    private static Result plan0(Map<String, Integer> want, Map<String, Integer> have, Map<String, List<Recipe>> recipes) {
        var avail = new HashMap<>(have);
        var steps = new ArrayList<Step>(); var raw = new LinkedHashMap<String, Integer>(); var missing = new LinkedHashMap<String, Integer>();
        for (var e : want.entrySet()) need(e.getKey(), e.getValue(), avail, recipes, steps, raw, missing, new HashSet<>(), 0);
        return new Result(steps, raw, missing);
    }
    private static void need(String item, int n, Map<String, Integer> avail, Map<String, List<Recipe>> recipes, List<Step> steps,
                             Map<String, Integer> raw, Map<String, Integer> missing, Set<String> stack, int depth) {
        if (n <= 0) return;
        int a = avail.getOrDefault(item, 0), took = Math.min(a, n);
        if (took > 0) { avail.put(item, a - took); raw.merge(item, took, Integer::sum); }
        int rest = n - took;
        if (rest <= 0) return;
        Recipe r = depth > 5 || stack.contains(item) ? null : choose(recipes.getOrDefault(item, List.of()).stream().filter(o -> !fewNuggets(o, rest, avail)).toList(), avail, recipes, stack);
        if (r == null) { missing.merge(item, rest, Integer::sum); return; }
        int crafts = (rest + r.count() - 1) / r.count();
        stack.add(item);
        var chosen = new ArrayList<String>();
        var uses = new LinkedHashMap<String, Integer>();
        var picked = new HashMap<List<String>, String>();
        for (var cell : r.cells()) {
            if (cell.isEmpty()) { chosen.add(""); continue; }
            String pick = picked.get(cell);
            if (pick == null) {
                int per = (int) r.cells().stream().filter(cell::equals).count();
                pick = pick(cell, crafts * per, avail, recipes, stack, depth);
                picked.put(cell, pick);
            }
            chosen.add(pick);
            uses.merge(pick, 1, Integer::sum);
        }
        // Per ingrediënt in één keer (6 planken voor trappen is één keer planken craften, niet zes keer).
        for (var u : uses.entrySet()) need(u.getKey(), crafts * u.getValue(), avail, recipes, steps, raw, missing, stack, depth + 1);
        stack.remove(item);
        steps.add(new Step(r, crafts, chosen));
        int extra = crafts * r.count() - rest;
        if (extra > 0) avail.merge(item, extra, Integer::sum);
    }
    /** Ingots uit nuggets alleen als er voor alles genoeg nuggets zijn (30-12: 157 nuggets in huis, en daardoor 302 iron_ingot "nodig" voor 17 buckets). */
    static boolean fewNuggets(Recipe r, int need, Map<String, Integer> avail) {
        var cells = r.cells().stream().filter(cl -> !cl.isEmpty()).toList();
        return cells.size() == 9 && cells.stream().allMatch(cl -> cl.stream().allMatch(i -> i.endsWith("_nugget")))
            && cells.getFirst().stream().mapToInt(i -> avail.getOrDefault(i, 0)).sum() < 9 * ((need + r.count() - 1) / r.count());
    }
    /** Het recept dat het minst tekort geeft (uitgerekend tot de grondstoffen), bij gelijkspel werkbank vóór steenzaag
     * vóór oven. Zo kiest hij voor ijzer een ijzerblok uit je kist en niet "smelt een ijzeren schep". */
    private static Recipe choose(List<Recipe> options, Map<String, Integer> avail, Map<String, List<Recipe>> recipes, Set<String> stack) {
        if (options.isEmpty()) return null;
        if (options.size() == 1) {
            var o = options.getFirst(); var cells = o.cells().stream().filter(cl -> !cl.isEmpty()).toList();
            // Alleen uit een blok te halen (diamond block) en dat blok heb ik niet: dan mist het item zelf.
            // Leather alleen uit rabbit hide die ik heb (4 per stuk): anders mist leather zelf en haalt hij het uit je kisten.
            if (o.result().equals("minecraft:leather") && avail.getOrDefault("minecraft:rabbit_hide", 0) < 4) return null;
            return o.count() >= 9 && cells.size() == 1 && cells.getFirst().stream().allMatch(i -> avail.getOrDefault(i, 0) == 0) ? null : o;
        }
        Recipe best = null; long bestScore = Long.MAX_VALUE;
        for (var r : options.subList(0, Math.min(options.size(), 12))) {
            if (r.cells().stream().anyMatch(cell -> !cell.isEmpty() && cell.stream().allMatch(stack::contains))) continue; // kringloop
            // Een blok uit elkaar halen (netherite block → 9 ingots) alleen als ik dat blok heb: anders loopt het rond.
            if (r.count() >= 4 && r.cells().stream().filter(cl -> !cl.isEmpty()).count() == 1 && r.cells().stream().filter(cl -> !cl.isEmpty()).findFirst().get().stream().allMatch(i -> avail.getOrDefault(i, 0) == 0)) continue;
            long score = cost(r, avail, recipes, stack, 0);
            // Bamboo is zeldzaam (moet uit een jungle): bij gelijke kosten liever hout.
            if (r.cells().stream().anyMatch(cl -> !cl.isEmpty() && cl.stream().allMatch(i -> i.contains("bamboo")))) score += 1;
            // Zeldzame bloemen die hij niet zelf vindt: liever de andere weg (gezien 25-12: gray dye via closed_eyeblossom i.p.v. black + white).
            if (r.cells().stream().anyMatch(cl -> !cl.isEmpty() && cl.stream().allMatch(i -> i.matches(".*(eyeblossom|torchflower|pitcher_plant|wither_rose).*") && avail.getOrDefault(i, 0) == 0))) score += 3000;
            // Leather uit rabbit hide (4 per stuk, niet in huis): liever leather zelf, uit je kisten (gezien 25-12: "ik mis 56x rabbit_hide").
            if (r.result().equals("minecraft:leather") && r.cells().stream().anyMatch(cl -> cl.contains("minecraft:rabbit_hide")) && avail.getOrDefault("minecraft:rabbit_hide", 0) < 4) score += 3000;
            // White wool uit string alleen als die string er is: anders schapen scheren (gezien 25-12: "ik mis 47x string" voor beds).
            if (r.result().equals("minecraft:white_wool") && r.cells().stream().anyMatch(cl -> cl.contains("minecraft:string")) && avail.getOrDefault("minecraft:string", 0) < 4) score += 3000;
            // Wool verven alleen als het moet: voor een painting of bed is elke wool goed (gezien 25-12: dyes voor lime/magenta wool).
            if (r.result().endsWith("_wool") && !r.result().equals("minecraft:white_wool") && r.cells().stream().anyMatch(cl -> cl.stream().anyMatch(i -> i.endsWith("_dye")))) score += 3000;
            // Iron: is er niets van in huis, dan raw iron, want dat kan hij zelf minen.
            if (score >= 1000 && r.cells().stream().anyMatch(cl -> cl.contains("minecraft:raw_iron") || cl.contains("minecraft:raw_copper"))) score -= 500;
            if (score < bestScore) { bestScore = score; best = r; }
        }
        return best;
    }
    /** Ruwe kosten van één keer dit recept: ontbrekende grondstoffen tellen zwaar, stappen licht. */
    private static long cost(Recipe r, Map<String, Integer> avail, Map<String, List<Recipe>> recipes, Set<String> stack, int depth) {
        long missing = 0, steps = 1;
        var copy = new HashMap<>(avail);
        var seen = new HashSet<List<String>>(); // hetzelfde ingrediënt in meerdere vakjes telt één keer
        for (var cell : r.cells()) {
            if (cell.isEmpty() || !seen.add(cell)) continue;
            String pick = null; int most = 0;
            for (var i : cell) { int a = copy.getOrDefault(i, 0); if (a > most) { most = a; pick = i; } }
            if (pick != null) { copy.merge(pick, -1, Integer::sum); continue; }
            if (depth >= 3) { missing++; continue; }
            long sub = Long.MAX_VALUE;
            for (var i : cell) {
                if (stack.contains(i)) continue;
                for (var o : recipes.getOrDefault(i, List.of()).stream().limit(6).toList()) {
                    if (o.cells().stream().anyMatch(cc -> cc.contains(r.result()))) continue;
                    var st = new HashSet<>(stack); st.add(i);
                    sub = Math.min(sub, cost(o, copy, recipes, st, depth + 1));
                }
                if (sub == 0) break;
            }
            if (sub == Long.MAX_VALUE) missing++; else { missing += sub / 1000; steps += sub % 1000; }
        }
        // Oven en steenzaag kosten extra (erheen, wachten, eventueel eerst maken): werkbank gaat voor als het even kan.
        steps += r.kind().equals(Recipes.CRAFT) ? 0 : r.kind().equals(Recipes.CUT) ? 2 : r.kind().equals(Recipes.STRIP) || r.kind().equals(Recipes.WET) ? 6 : 4;
        return missing * 1000 + Math.min(steps, 999);
    }
    /** Welk item voor een vakje met keuze (bv. #planks): liefst een dat er genoeg is, anders een dat helemaal te maken is
     * (sparrenplanken uit sparrenstammen), anders het meeste. */
    private static String pick(List<String> cell, int qty, Map<String, Integer> avail, Map<String, List<Recipe>> recipes, Set<String> stack, int depth) {
        String best = null; int most = 0;
        for (var i : cell) { int a = avail.getOrDefault(i, 0); if (a >= qty) return i; if (a > most) { most = a; best = i; } }
        // Elke kleur wool is goed: de kleur die er het meest is, anders white (nooit verven; zie choose).
        if (cell.size() > 4 && cell.stream().allMatch(i -> i.endsWith("_wool"))) return best != null ? best : cell.contains("minecraft:white_wool") ? "minecraft:white_wool" : cell.getFirst();
        String minst = null; int tekort = Integer.MAX_VALUE;
        if (cell.size() > 1 && depth < 4) {
            for (var i : cell) {
                if (stack.contains(i) || !recipes.containsKey(i)) continue;
                var copy = new HashMap<>(avail); var st = new HashSet<>(stack);
                var miss = new LinkedHashMap<String, Integer>();
                need(i, qty, copy, recipes, new ArrayList<>(), new LinkedHashMap<>(), miss, st, depth + 2);
                if (miss.isEmpty()) return i;
                int m = miss.values().stream().mapToInt(Integer::intValue).sum(); if (m < tekort) { tekort = m; minst = i; }
            }
            // Planks: de houtsoort waarvan het minst ontbreekt (2-1: 766 birch_log hakken voor note blocks, met 1.000 oak_log in de kisten).
            if (minst != null && cell.stream().allMatch(i -> i.endsWith("_planks"))) return minst;
        }
        if (best != null) return best;
        // Niets er en niets helemaal te maken: liefst iets wat ik zelf kan halen (berkenstam hakken), niet berkenhout
        // craften uit vier stammen die er ook niet zijn.
        for (var i : cell) if (Resources.blockFor(i) != null) return i;
        for (var i : cell) if (!stack.contains(i) && recipes.containsKey(i)) return i;
        return cell.getFirst();
    }
    /** Hoeveel inventarisvakken deze items innemen (stapels van 64; gereedschap e.d. telt de aanroeper zelf). */
    static int slots(Map<String, Integer> items, java.util.function.ToIntFunction<String> stackSize) {
        int n = 0;
        for (var e : items.entrySet()) { int s = Math.max(1, stackSize.applyAsInt(e.getKey())); n += (e.getValue() + s - 1) / s; }
        return n;
    }
}
