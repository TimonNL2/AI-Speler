package nl.timon.aispeler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

/** De base netjes maken (timon 25-12: "zorg ervoor dat hij alle kisten netjes op een rij maakt en niet zo random"): mijn eigen
 * losse kisten (met een doellabel van een opdracht van mij) naar de kistenrij bij base1. Kisten van timon nooit. */
final class Tidy {
    private Tidy() {}

    /** Vaste kistenrij: de plek "kistenrij" als die er is; anders zoek ik bij base1 een vlak, leeg stuk gewone grond van 17 bij 8
     * en onthoud dat als "kistenrij" (gezien 25-12: 6 blokken van base1 lag een strook met hekken, logs en kisten; mikken lukte niet). */
    static BlockPos origin(Memory mem, String dim, BlockPos home) {
        var p = mem.row(dim); if (p != null) return new BlockPos(p.x(), p.y(), p.z());
        if (home == null) return null;
        var c = Minecraft.getInstance();
        var found = findRow(c, home);
        if (found != null) {
            try { mem.remember(mem.rowName(), dim, found.getX(), found.getY(), found.getZ(), System.currentTimeMillis()); } catch (IllegalArgumentException e) { Log.d("KIST", "kistenrij niet onthouden: " + e.getMessage()); } // een volle lijst stopt nooit een klus
            Log.d("OPRUIMEN", "kistenrij gekozen op " + found.toShortString());
            return found;
        }
        Log.d("OPRUIMEN", "geen vlak stuk grond voor de kistenrij gevonden bij de base");
        return home.offset(0, 0, 6);
    }
    static int ROW_W = 17, ROW_D = 8;
    /** Het dichtstbijzijnde vlakke, lege stuk grond tussen 8 en 64 blokken van base1: eerst 17 x 8, anders kleiner (gezien 25-12: niets
     * gevonden, en toen kwamen de kisten in drie groepjes in de bebouwde strook). */
    static BlockPos findRow(Minecraft c, BlockPos home) {
        for (int[] size : new int[][] { { 17, 8 }, { 13, 6 }, { 9, 5 } }) {
            var lvl = c.level; BlockPos best = null; double bd = Double.MAX_VALUE;
            for (int dx = -64; dx <= 64; dx += 2) for (int dz = -64; dz <= 64; dz += 2) {
                double d = dx * dx + dz * dz;
                if (d < 8 * 8 || d > 64 * 64 || d >= bd) continue;
                int x0 = home.getX() + dx, z0 = home.getZ() + dz;
                int y = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x0, z0);
                if (!flat(c, x0, y, z0, size[0], size[1])) continue;
                bd = d; best = new BlockPos(x0, y, z0);
            }
            if (best != null) { ROW_W = size[0]; ROW_D = size[1]; return best; }
        }
        return null;
    }
    private static boolean flat(Minecraft c, int x0, int y, int z0, int w, int dpt) {
        var lvl = c.level;
        for (int x = x0 - 1; x <= x0 + w; x++) for (int z = z0 - 1; z <= z0 + dpt; z++) {
            if (!World.has(lvl, new BlockPos(x, y, z))) return false;
            if (lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) != y) return false;
            var g = new BlockPos(x, y - 1, z);
            if (!World.id(lvl.getBlockState(g)).matches("minecraft:(grass_block|dirt|coarse_dirt|podzol|stone|sand|gravel|mud|rooted_dirt|moss_block|dirt_path)")) return false;
            if (!lvl.getBlockState(g.above()).isAir() && !lvl.getBlockState(g.above()).canBeReplaced()) return false;
            if (!lvl.getBlockState(g.above(2)).isAir() && !lvl.getBlockState(g.above(2)).canBeReplaced()) return false;
            if (lvl.getBlockEntity(g.above()) != null) return false;
        }
        return true;
    }

    /** Een vrije plek in de rij: vaste grond, niets erboven, niet naast een andere kist (anders wordt het een dubbele). */
    static BlockPos spot(Minecraft c, BlockPos origin, java.util.Set<BlockPos> taken) {
        var lvl = c.level;
        for (int row = 0; row < 8; row++) for (int k = 0; k < 16; k++) for (int dy : new int[] { 0, 1, -1 }) {
            var p = origin.offset(k * 2, dy, row * 3);
            if (taken.contains(p)) continue;
            var st = lvl.getBlockState(p);
            if (!st.canBeReplaced() || !st.getFluidState().isEmpty() || !lvl.getBlockState(p.above()).isAir()) continue;
            if (lvl.getBlockState(p.below()).getCollisionShape(lvl, p.below()).isEmpty() || lvl.getBlockEntity(p.below()) != null) continue;
            // Alleen op gewone grond, niet op een vloer van logs of planken (gezien 25-12: daar kreeg hij geen mikpunt).
            String under = World.id(lvl.getBlockState(p.below()));
            if (!under.matches("minecraft:(grass_block|dirt|coarse_dirt|podzol|stone|cobblestone|sand|gravel|mud|rooted_dirt|moss_block|dirt_path)")) continue;
            boolean next = false;
            for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                var q = p.relative(d);
                // Vrij rondom: geen kist, hek of muur ernaast, en aan elke kant vaste grond om op te staan.
                next |= lvl.getBlockEntity(q) != null || World.usable(lvl.getBlockState(q)) || taken.contains(q) || !lvl.getBlockState(q).getCollisionShape(lvl, q).isEmpty();
            }
            if (next || c.player.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(p))) continue;
            return p;
        }
        return null;
    }

    /** Eén losse kist leeghalen, controleren dat hij echt leeg is, hakken, in de rij zetten, alles terug en het label mee. */
    static final class MoveChest implements Skills.Task {
        final BlockPos from, to; final String label, dim; private int phase, before, gained; private Skills.Task sub; private final List<String> took = new ArrayList<>();
        MoveChest(BlockPos from, BlockPos to, String label, String dim) { this.from = from; this.to = to; this.label = label; this.dim = dim; }
        public String titel() { return "Kist \"" + label + "\" naar de kistenrij"; }
        public void reset() { if (sub != null) sub.reset(); }
        private static int total(Minecraft c) { int n = 0; for (var s : c.player.getInventory().getNonEquipmentItems()) n += s.getCount(); return n; }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (sub != null) {
                var s = sub.tick(c, h);
                if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
                sub = null;
                switch (phase) {
                    case 1 -> { if (s.state() == Skills.State.MISLUKT) return Skills.Status.fail("Kist \"" + label + "\" ging niet open: " + s.info()); gained = total(c) - before; phase = 2; }
                    case 2 -> {
                        // Nog iets gekregen bij de tweede keer: niet helemaal leeg geweest (vol of iets dat ik niet mag pakken). Dan niet hakken.
                        if (total(c) - before > gained) { Log.d("OPRUIMEN", "kist " + label + " was niet leeg na één keer: ik laat hem staan"); phase = 9; sub = putBack(from); return Skills.Status.BUSY; }
                        if (s.state() == Skills.State.MISLUKT && !(s.info() != null && s.info().startsWith("Niets"))) { phase = 9; sub = putBack(from); return Skills.Status.BUSY; }
                        phase = 3;
                    }
                    case 3 -> phase = 4;
                    case 4 -> {
                        if (s.state() == Skills.State.MISLUKT) {
                            // Niet gelukt in de rij: terug op de oude plek, met alles erin (gezien 25-12: test1 kwam nergens te staan).
                            Log.d("OPRUIMEN", "kist neerzetten op " + to.toShortString() + " mislukte (" + s.info() + "): terug naar " + from.toShortString());
                            phase = 6; sub = new Skills.PlaceAt(from, Skills.item("chest"), "kist \"" + label + "\" terug"); return Skills.Status.BUSY;
                        }
                        phase = 5; }
                    case 6 -> {
                        if (s.state() == Skills.State.MISLUKT) return Skills.Status.fail("Kist \"" + label + "\" kon niet in de rij en ook niet terug: de spullen zitten in mijn inventaris.");
                        phase = 7; sub = putBack(Skills.PlaceAt.MOVED.getOrDefault(from, from)); return Skills.Status.BUSY;
                    }
                    case 7 -> {
                        var mem = Memory.current; var real = Skills.PlaceAt.MOVED.getOrDefault(from, from);
                        if (mem != null) mem.label(dim, real.getX(), real.getY(), real.getZ(), label);
                        return Skills.Status.fail("Kist \"" + label + "\" staat weer op zijn oude plek; in de rij lukte het niet.");
                    }
                    case 5 -> {
                        var mem = Memory.current;
                        if (mem != null) { mem.label(dim, to.getX(), to.getY(), to.getZ(), label); mem.chestGone(dim, from.getX(), from.getY(), from.getZ()); }
                        Log.d("OPRUIMEN", "kist " + label + " van " + from.toShortString() + " naar " + to.toShortString());
                        return Skills.Status.done("");
                    }
                    case 9 -> { return Skills.Status.fail("Kist \"" + label + "\" laat ik staan: hij was niet helemaal leeg te krijgen."); }
                    default -> {}
                }
            }
            switch (phase) {
                case 0 -> {
                    if (c.gui.screen() != null) { Hands.closeScreen(c); return Skills.Status.BUSY; } // eerst een open menu dicht
                    int need = stacks() + 2;
                    if (Skills.free(c) < need) return Skills.Status.fail("Te weinig plek in mijn inventaris om kist \"" + label + "\" te verplaatsen (" + need + " vakken nodig).");
                    before = total(c); phase = 1; startCounts.clear(); startCounts.putAll(counts(c));
                    sub = new Skills.Chest(from, true, st -> !st.isEmpty(), 27 * 64, "Kist \"" + label + "\" leeghalen");
                }
                case 2 -> sub = new Skills.Chest(from, true, st -> !st.isEmpty(), 1, "Is kist \"" + label + "\" leeg?");
                case 3 -> sub = new Skills.Seq(List.of(Skills.area(from, from, bs -> World.id(bs).endsWith("chest"), "Lege kist hakken"), new Skills.Optional(new Skills.PickUp(from), "Kist oprapen")));
                case 4 -> sub = new Skills.PlaceAt(to, Skills.item("chest"), "kist \"" + label + "\" verplaatst");
                case 5 -> {
                    var real = Skills.PlaceAt.MOVED.getOrDefault(to, to);
                    sub = putBack(real);
                }
                default -> {}
            }
            return Skills.Status.BUSY;
        }
        /** Precies terugleggen wat uit de kist kwam: per soort het verschil met wat ik al bij me had. */
        private final java.util.Map<String, Integer> startCounts = new java.util.HashMap<>();
        private static String key(ItemStack s) { return Skills.shulker(s) ? "S|" + Skills.shulkerPrint(s) : Workbench.id(s); }
        private static java.util.Map<String, Integer> counts(Minecraft c) {
            var m = new java.util.HashMap<String, Integer>();
            for (var s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty()) m.merge(key(s), s.getCount(), Integer::sum);
            return m;
        }
        private Skills.Task putBack(BlockPos at) {
            return new Skills.Later("Spullen terug in kist \"" + label + "\"", () -> {
                var now = counts(Minecraft.getInstance()); var steps = new ArrayList<Skills.Task>();
                for (var e : now.entrySet()) {
                    int n = e.getValue() - startCounts.getOrDefault(e.getKey(), 0); if (n <= 0) continue;
                    final String k = e.getKey();
                    steps.add(new Skills.Chest(at, false, st -> !st.isEmpty() && key(st).equals(k), n, "Terug: " + n + "x " + (k.startsWith("S|") ? "shulker" : k.replace("minecraft:", ""))));
                }
                if (steps.isEmpty()) steps.add(new Skills.Wait(0));
                return new Skills.Seq(steps);
            });
        }
        /** Hoeveel vakken de inhoud ongeveer nodig heeft (uit wat ik van de kist weet); onbekend = een hele kist. */
        private int stacks() {
            var mem = Memory.current; var ch = mem == null ? null : mem.chestAt(dim, from.getX(), from.getY(), from.getZ());
            if (ch == null) return 27;
            int n = 0;
            for (var e : ch.items().entrySet()) {
                String k = e.getKey(); if (k.contains("#") || k.contains(":leeg") || k.contains("@") || k.startsWith("shulker")) continue;
                n += k.endsWith("shulker_box") ? e.getValue() : (e.getValue() + 63) / 64;
            }
            return Math.min(27, n);
        }
        MoveChest remember(Minecraft c) { startCounts.putAll(counts(c)); return this; }
    }
}
