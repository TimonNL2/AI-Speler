package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CropBlock;
import java.util.*;
import java.util.function.Predicate;

/** Wheat zelf verbouwen (timon 26-12: geen farms; villages uit de seed vond hij niet). Een eigen veldje van 3x3 op gras of dirt
 * naast me: met een hoe omploegen, seeds erin, met bone meal laten groeien, oogsten, opnieuw. Alles met de Hands (rechtsklik en
 * slaan), zoals jij het doet. Nooit op farmland of gewassen die er al waren (die zijn van iemand). */
final class WheatPlot implements Skills.Task {
    final int want; private int start = -1, t, rounds, stuck; private List<BlockPos> plot; private Skills.Task sub; private Skills.ToHotbar fetch;
    /** Mijn eigen veldjes (ook na een nieuwe poging: dan is het farmland en anders zou ik het weigeren). */
    private static volatile List<BlockPos> last;
    private BlockPos stand; private int lastSig, sigT;
    /** Een staplek direct naast het veldje: vaste vloer, twee lucht erboven. */
    private static BlockPos side(Minecraft c, BlockPos mid) {
        for (var d : List.of(net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.WEST, net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.SOUTH)) {
            var f = mid.relative(d, 2);
            for (int dy = 0; dy >= -1; dy--) { var fl = f.above(dy); var st = c.level.getBlockState(fl);
                if (!st.isAir() && st.isCollisionShapeFullBlock(c.level, fl) && !World.id(st).equals("minecraft:farmland") && c.level.getBlockState(fl.above()).isAir() && c.level.getBlockState(fl.above(2)).isAir() && !World.hot(c.level, fl)) return fl.above().immutable(); }
        }
        return null;
    }
    private final Set<BlockPos> skipTile = new HashSet<>();
    private static final Set<BlockPos> mine = java.util.concurrent.ConcurrentHashMap.newKeySet();
    WheatPlot(int want) { this.want = want; }
    public String titel() { return "Wheat verbouwen (" + got() + "/" + want + ")"; }
    public String doing() { return "wheat: " + got() + " van " + want; }
    private int got() { var c = Minecraft.getInstance(); return start < 0 || c.player == null ? 0 : Math.max(0, Skills.count(c, Skills.item("minecraft:wheat")) - start); }
    @Override public int gained(Minecraft c) { return got(); }
    public void reset() { sub = null; fetch = null; }
    /** Rechtsklik op een blok met wat ik nu vasthoud (UseBlock wisselt seeds en bone meal weg als "riskant"). */
    static final class Click implements Skills.Task {
        final BlockPos at; private int t; private boolean used;
        Click(BlockPos at) { this.at = at; }
        public String titel() { return "Klik op " + at.toShortString(); }
        public Skills.Status tick(Minecraft c, Hands h) {
            // Al geklikt: alleen nog even wachten. Het blok is dan veranderd en niet altijd meer te raken (clienttest 30-12: elk gelukt vak telde als mislukt).
            if (used) return ++t >= 56 ? Skills.Status.done("") : Skills.Status.BUSY;
            var aim = World.aimUse(c, at, 4.5);
            if (aim == null) return ++t > 40 ? Skills.Status.fail("Ik kan " + at.toShortString() + " niet raken.") : Skills.Status.BUSY;
            Skills.lookAt(c, at, aim, 2);
            if (++t > 60) return Skills.Status.fail("Klik op " + at.toShortString() + " lukte niet.");
            if (!used && c.hitResult instanceof net.minecraft.world.phys.BlockHitResult b && b.getBlockPos().equals(at)) { h.tap(c, Hands.Key.GEBRUIK); used = true; t = 50; }
            return used && t >= 56 ? Skills.Status.done("") : Skills.Status.BUSY;
        }
    }

    private static boolean hoe(ItemStack s) { return Workbench.id(s).endsWith("_hoe"); }
    private static boolean seeds(ItemStack s) { return Workbench.id(s).equals("minecraft:wheat_seeds"); }
    private static boolean meal(ItemStack s) { return Workbench.id(s).equals("minecraft:bone_meal"); }

    /** Een 3x3 stuk gras/dirt met lucht erboven, rond een blok bij mij, niet bij gebouwen. */
    private List<BlockPos> findPlot(Minecraft c) {
        var me = c.player.blockPosition();
        for (int r = 2; r <= 40; r++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
            for (int dy = -2; dy <= 1; dy++) {
                var mid = me.offset(dx, dy, dz); var out = new ArrayList<BlockPos>(); boolean ok = true;
                for (int i = -1; i <= 1 && ok; i++) for (int j = -1; j <= 1 && ok; j++) {
                    var q = mid.offset(i, 0, j); String id = World.id(c.level.getBlockState(q));
                    boolean own = mine.contains(q.immutable()) && id.equals("minecraft:farmland");
                    if (!(own || id.equals("minecraft:grass_block") || id.equals("minecraft:dirt")) || !(c.level.getBlockState(q.above()).isAir() || own) || !c.level.getBlockState(q.above(2)).isAir() || World.hot(c.level, q)) ok = false;
                    else out.add(q.immutable());
                }
                // Niet tussen kisten of gebouwen (26-12: het eerste veldje kwam naast de slime farm-kisten).
                if (ok) for (var q : BlockPos.betweenClosed(mid.offset(-6, -2, -6), mid.offset(6, 3, 6))) if (c.level.getBlockEntity(q) != null || World.usable(c.level.getBlockState(q)) || c.level.getFluidState(q).is(net.minecraft.tags.FluidTags.LAVA) || World.id(c.level.getBlockState(q)).contains("fire")) { ok = false; break; }
                if (ok) return out;
            }
        }
        return null;
    }
    /** Hier in de buurt niets: gewoon gras verderop, tot 160 blokken, langs de bovenkant van de grond (30-12: hij stond midden in de opslag bij de seeds). */
    static BlockPos verderop(Minecraft c) {
        var me = c.player.blockPosition(); BlockPos best = null; double bd = 1e18;
        for (int dx = -160; dx <= 160; dx += 4) for (int dz = -160; dz <= 160; dz += 4) {
            double d = dx * dx + dz * dz; int x = me.getX() + dx, z = me.getZ() + dz;
            if (d < 24 * 24 || d >= bd || !World.has(c.level, new BlockPos(x, me.getY(), z))) continue;
            int y = c.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) - 1; boolean ok = true;
            for (int i = -2; i <= 2 && ok; i++) for (int j = -2; j <= 2 && ok; j++) {
                var q = new BlockPos(x + i, y, z + j); ok = World.id(c.level.getBlockState(q)).equals("minecraft:grass_block") && c.level.getBlockState(q.above(2)).isAir() && c.level.getFluidState(q.above()).isEmpty()
                    && (Math.abs(i) == 2 || Math.abs(j) == 2 || c.level.getBlockState(q.above()).isAir());
            }
            if (!ok || World.hot(c.level, new BlockPos(x, y, z))) continue;
            for (var q : BlockPos.betweenClosed(new BlockPos(x - 8, y - 2, z - 8), new BlockPos(x + 8, y + 4, z + 8))) if (c.level.getBlockEntity(q) != null || World.usable(c.level.getBlockState(q))) { ok = false; break; }
            if (ok) { bd = d; best = new BlockPos(x + 2, y + 1, z); }
        }
        return best;
    }
    private int reizen, meals;
    /** Bone meal per wheat: gemiddeld 2 tot 3 keer tot rijp. */
    static int meer(int wheat) { return Math.max(16, Math.min(192, wheat * 3 + 6)); }
    /** Dit item in de hand: false = nog bezig (of mislukt via fail). */
    private Boolean hold(Minecraft c, Hands h, Predicate<ItemStack> what) {
        var inv = c.player.getInventory(); int slot = -1;
        for (int i = 0; i < 36; i++) if (!inv.getItem(i).isEmpty() && what.test(inv.getItem(i))) { slot = i; if (i < 9) break; }
        if (slot < 0) return null;
        if (slot >= 9) { fetch = new Skills.ToHotbar(slot); return false; }
        if (inv.getSelectedSlot() != slot) { h.hotbar(c, slot); return false; }
        return true;
    }
    public Skills.Status tick(Minecraft c, Hands h) {
        if (start < 0) start = Skills.count(c, Skills.item("minecraft:wheat"));
        if (got() >= want) return Skills.Status.done("");
        if (fetch != null) { var s = fetch.tick(c, h); if (s.state() == Skills.State.BEZIG) return s; fetch = null; if (s.state() == Skills.State.MISLUKT) return s; }
        if (sub != null) { var s = sub.tick(c, h); if (s.state() == Skills.State.BEZIG) return s; var was = sub; sub = null;
            if (s.state() == Skills.State.MISLUKT && was instanceof Click ck) { skipTile.add(ck.at); skipTile.add(ck.at.below()); Log.d("WHEAT", "vak " + ck.at.toShortString() + " niet te raken: overslaan"); }
            if (s.state() == Skills.State.MISLUKT && ++stuck > 12) return Skills.Status.fail("Wheat verbouwen lukt niet: " + s.info()); return Skills.Status.BUSY; }
        if (Skills.count(c, WheatPlot::hoe) == 0) return Skills.Status.fail("Ik heb geen hoe.");
        if (Skills.count(c, WheatPlot::seeds) == 0) return Skills.Status.fail("Ik heb geen wheat seeds.");
        if (plot == null && last != null && World.id(c.level.getBlockState(last.get(4))).equals("minecraft:farmland")) { plot = last; Log.d("WHEAT", "mijn veldje van eerder op " + plot.get(4).toShortString()); stand = null; }
        if (plot == null) { plot = findPlot(c);
            if (plot == null && reizen++ < 2) { var q = verderop(c); if (q != null) { Log.d("WHEAT", "hier geen plek: naar het gras bij " + q.toShortString()); sub = new Skills.Go(q, "gras om wheat te verbouwen"); return Skills.Status.BUSY; } }
            if (plot == null) return Skills.Status.fail("Geen vrij stuk gras of dirt van 3x3 hier."); Log.d("WHEAT", "veldje op " + plot.get(4).toShortString()); mine.addAll(plot); last = plot; stand = null; }
        if (++t > 20 * 60 * 45) return Skills.Status.fail("Wheat verbouwen duurde te lang (" + got() + "/" + want + ").");
        var mid = plot.get(4);
        // Naast het veldje staan, nooit erop: erop springen maakt farmland weer dirt (26-12) en het vak onder mij raak ik slecht.
        if (stand == null) stand = side(c, mid);
        if (stand == null) { Log.d("WHEAT", "geen plek naast " + mid.toShortString() + ": nieuw veldje"); plot = null; last = null; return Skills.Status.BUSY; }
        // Na het oprapen sta ik soms nog op een vak van het veldje: er dan eerst af (clienttest 30-12: stilstaan na ronde 1).
        var ik = c.player.blockPosition(); boolean erop = plot.stream().anyMatch(q -> q.getX() == ik.getX() && q.getZ() == ik.getZ());
        if (ik.distSqr(stand) > 1 || erop) { sub = ik.distSqr(stand) <= 9 ? new Skills.Walk(stand, .35, "naast het wheatveldje") : new Skills.Go(stand, "naast het wheatveldje"); return Skills.Status.BUSY; }
        // Verandert er 30 s niets aan het veldje, of is elk vak overgeslagen: een nieuw veldje (26-12: 2 minuten stil bij een dirt-vak).
        int sig = 0; for (var q : plot) { sig = sig * 31 + c.level.getBlockState(q).hashCode(); sig = sig * 31 + c.level.getBlockState(q.above()).hashCode(); }
        if (sig != lastSig) { lastSig = sig; sigT = t; }
        if (t - sigT > 20 * 12 || skipTile.size() >= 18) { Log.d("WHEAT", "veldje " + mid.toShortString() + " komt niet verder: nieuw veldje"); plot = null; last = null; stand = null; skipTile.clear(); sigT = t; return Skills.Status.BUSY; }
        for (var q : plot) {
            if (skipTile.contains(q)) continue;
            String g = World.id(c.level.getBlockState(q)); var up = q.above(); var crop = c.level.getBlockState(up);
            if ((g.equals("minecraft:grass_block") || g.equals("minecraft:dirt")) && crop.isAir()) {
                var r = hold(c, h, WheatPlot::hoe); if (r == null) return Skills.Status.fail("Ik heb geen hoe."); if (!r) return Skills.Status.BUSY;
                sub = new Click(q); return Skills.Status.BUSY;
            }
            if (g.equals("minecraft:farmland") && crop.isAir()) {
                var r = hold(c, h, WheatPlot::seeds); if (r == null) return Skills.Status.fail("Mijn wheat seeds zijn op."); if (!r) return Skills.Status.BUSY;
                sub = new Click(q); return Skills.Status.BUSY;
            }
            if (crop.getBlock() instanceof CropBlock cb && !cb.isMaxAge(crop)) {
                var r = hold(c, h, WheatPlot::meal); 
                // Geen bone meal meer: bijmaken (2-1: twee keer 25 s stil naast het veldje en toen vastgelopen). Lukt dat niet, dan groeit het ook niet vanzelf op tijd.
                if (r == null) {
                    if (meals++ < 3 && Resources.supply != null) { Log.d("WHEAT", "bone meal op: bijmaken"); sub = new Skills.Optional(Resources.supply.apply("bone_meal", meer(want - got())), "Bone meal maken"); sigT = t; return Skills.Status.BUSY; }
                    return Skills.Status.fail("Mijn bone meal is op (" + got() + "/" + want + " wheat).");
                }
                if (!r) return Skills.Status.BUSY;
                sub = new Click(up); return Skills.Status.BUSY;
            }
        }
        // Alles rijp: oogsten (slaan), dan opnieuw zaaien.
        var ripe = new ArrayList<BlockPos>();
        for (var q : plot) { var crop = c.level.getBlockState(q.above()); if (crop.getBlock() instanceof CropBlock cb && cb.isMaxAge(crop)) ripe.add(q.above()); }
        if (!ripe.isEmpty()) { rounds++; Log.d("WHEAT", "ronde " + rounds + ": " + ripe.size() + " rijp, oogsten"); sub = new Skills.Mine(ripe, st -> st.getBlock() instanceof CropBlock, "Wheat oogsten", new net.minecraft.world.phys.AABB(mid.above()).inflate(3)); return Skills.Status.BUSY; }
        return Skills.Status.BUSY;
    }
}
