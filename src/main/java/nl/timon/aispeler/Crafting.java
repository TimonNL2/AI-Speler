package nl.timon.aispeler;

import java.util.*;

/** Wat moet er gecraft worden? Uit wat je wilt hebben, wat er al is (inventaris en kisten) en de recepten die je kent
 * (je receptenboek) volgt een volgorde van craftstappen: eerst de tussenproducten (stammen → planken), dan het
 * eindproduct, en wat er nog ontbreekt. Puur rekenwerk, zodat het te testen is. */
final class Crafting {
    /** Een recept: per vakje de items die erin mogen (leeg = vakje leeg). width 0 = vormloos (volgorde maakt niet uit). */
    record Recipe(String result, int count, int width, int height, List<List<String>> cells) {
        boolean small() { return width == 0 ? cells.stream().filter(l -> !l.isEmpty()).count() <= 4 : width <= 2 && height <= 2; }
    }
    record Step(Recipe recipe, int crafts, List<String> chosen) {}
    record Result(List<Step> steps, Map<String, Integer> raw, Map<String, Integer> missing) {}

    static Result plan(Map<String, Integer> want, Map<String, Integer> have, Map<String, List<Recipe>> recipes) {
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
        Recipe r = depth > 5 || stack.contains(item) ? null : choose(recipes.getOrDefault(item, List.of()), avail, recipes, stack);
        if (r == null) { missing.merge(item, rest, Integer::sum); return; }
        int crafts = (rest + r.count() - 1) / r.count();
        stack.add(item);
        var chosen = new ArrayList<String>();
        var uses = new LinkedHashMap<String, Integer>();
        for (var cell : r.cells()) {
            if (cell.isEmpty()) { chosen.add(""); continue; }
            String pick = pick(cell, avail, recipes, stack);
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
    /** Liefst een recept waarvan alle ingrediënten er al zijn, anders een dat te maken is, anders het eerste. */
    private static Recipe choose(List<Recipe> options, Map<String, Integer> avail, Map<String, List<Recipe>> recipes, Set<String> stack) {
        Recipe makeable = null;
        for (var r : options) {
            boolean all = true, can = true;
            for (var cell : r.cells()) {
                if (cell.isEmpty()) continue;
                boolean has = cell.stream().anyMatch(i -> avail.getOrDefault(i, 0) > 0);
                all &= has;
                can &= has || cell.stream().anyMatch(i -> !stack.contains(i) && recipes.containsKey(i));
                if (cell.stream().anyMatch(stack::contains) && !has) can = false;
            }
            if (all) return r;
            if (can && makeable == null) makeable = r;
        }
        return makeable != null ? makeable : options.isEmpty() ? null : options.getFirst();
    }
    private static String pick(List<String> cell, Map<String, Integer> avail, Map<String, List<Recipe>> recipes, Set<String> stack) {
        String best = null; int most = 0;
        for (var i : cell) { int a = avail.getOrDefault(i, 0); if (a > most) { most = a; best = i; } }
        if (best != null) return best;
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
