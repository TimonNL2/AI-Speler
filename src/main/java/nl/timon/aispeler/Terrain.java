package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import java.util.*;

/** Verkent het terrein van een gebied vóór het werk, zoals jij eerst even rondkijkt: wat zit erin (steen, erts, lava,
 * water, grind), hoe hoog ligt de grond eromheen, waar kun je het best beginnen en ga je daar vliegend of lopend heen. */
final class Terrain {
    private Terrain() {}

    record Report(int blocks, int air, int lava, int water, int gravity, Map<String, Integer> kinds, BlockPos stand,
                  boolean fly, int fillers, String text) {}

    static Report survey(Minecraft c, BlockPos a, BlockPos b) {
        var lvl = c.level; var p = c.player;
        int x0 = Math.min(a.getX(), b.getX()), x1 = Math.max(a.getX(), b.getX());
        int y0 = Math.min(a.getY(), b.getY()), y1 = Math.max(a.getY(), b.getY());
        int z0 = Math.min(a.getZ(), b.getZ()), z1 = Math.max(a.getZ(), b.getZ());
        int blocks = 0, air = 0, lava = 0, water = 0, gravity = 0;
        var kinds = new HashMap<String, Integer>();
        var mp = new BlockPos.MutableBlockPos();
        long volume = (long) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1);
        boolean full = volume <= 200_000;
        // Binnen het gebied en een rand van 1 (daar kan lava of water uit komen, grind erin vallen).
        for (int y = y0 - 1; full && y <= y1 + 1; y++)
            for (int z = z0 - 1; z <= z1 + 1; z++)
                for (int x = x0 - 1; x <= x1 + 1; x++) {
                    mp.set(x, y, z);
                    if (!World.has(lvl, mp)) continue;
                    var s = lvl.getBlockState(mp);
                    boolean inside = x >= x0 && x <= x1 && y >= y0 && y <= y1 && z >= z0 && z <= z1;
                    if (World.lava(s)) lava++;
                    else if (!s.getFluidState().isEmpty()) water++;
                    else if (inside && s.isAir()) air++;
                    else if (Solutions.gravity(World.id(s)) && (inside || y == y1 + 1)) gravity++;
                    if (inside && !s.isAir() && s.getFluidState().isEmpty()) { blocks++; kinds.merge(World.id(s).replace("minecraft:", ""), 1, Integer::sum); }
                }
        // Beginplek: een plek naast de bovenste laag waar je kunt staan, het dichtst bij jou.
        var cands = new ArrayList<int[]>();
        for (int y = y1 + 2; y >= y1 - 1; y--)
            for (int z = z0 - 1; z <= z1 + 1; z++)
                for (int x = x0 - 1; x <= x1 + 1; x++) {
                    boolean ring = x == x0 - 1 || x == x1 + 1 || z == z0 - 1 || z == z1 + 1;
                    boolean onTop = y == y1 + 1 && !ring;
                    if (!ring && !onTop) continue;
                    if (standable(c, new BlockPos(x, y, z))) cands.add(new int[] { x, y, z, onTop ? 1 : 0 });
                }
        var feet = p.blockPosition();
        int[] best = bestStand(cands, feet.getX(), feet.getY(), feet.getZ(), y1);
        boolean canFly = Skills.Fly.canFly(c), flying = Skills.Fly.flying(c);
        BlockPos stand;
        if (best != null) stand = new BlockPos(best[0], best[1], best[2]);
        else stand = new BlockPos(Math.clamp(feet.getX(), x0, x1), y1 + 2, Math.clamp(feet.getZ(), z0, z1)); // boven het gebied, vliegend
        double dist = Math.sqrt(stand.distSqr(feet));
        boolean fly = best == null ? canFly : preferFly(dist, stand.getY() - feet.getY(), canFly, flying);
        int fillers = 0;
        var inv = p.getInventory();
        for (int i = 0; i < 36; i++) {
            var s = inv.getItem(i);
            if (!s.isEmpty() && s.getItem() instanceof net.minecraft.world.item.BlockItem && Skills.FILLERS.contains(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).toString())) fillers += s.getCount();
        }
        String text = describe(full, volume, blocks, air, lava, water, gravity, kinds, stand, best != null, fly, dist, stand.getY() - feet.getY(), fillers,
            Style.current().solutions().choice("lava", "dichtmaken"), x0, x1, z0, z1);
        return new Report(blocks, air, lava, water, gravity, kinds, stand, fly, fillers, text);
    }

    static boolean standable(Minecraft c, BlockPos f) {
        var lvl = c.level;
        if (!World.has(lvl, f)) return false;
        var below = lvl.getBlockState(f.below());
        return lvl.getBlockState(f).getCollisionShape(lvl, f).isEmpty() && lvl.getBlockState(f.above()).getCollisionShape(lvl, f.above()).isEmpty()
            && lvl.getBlockState(f).getFluidState().isEmpty() && !below.getCollisionShape(lvl, f.below()).isEmpty() && !World.danger(below);
    }
    /** Dichtstbijzijnde plek {x,y,z,bovenop}; een plek naast het gebied op de hoogte van de bovenste laag gaat voor. */
    static int[] bestStand(List<int[]> cands, int px, int py, int pz, int top) {
        int[] best = null; double bs = Double.MAX_VALUE;
        for (int[] s : cands) {
            double d = Math.sqrt(Math.pow(s[0] - px, 2) + Math.pow(s[1] - py, 2) + Math.pow(s[2] - pz, 2));
            double score = d + 3 * Math.abs(s[1] - (top + 1)) + (s[3] == 1 ? 4 : 0);
            if (score < bs) { bs = score; best = s; }
        }
        return best;
    }
    /** Vliegen of lopen: vliegen als je al vliegt, of als het ver is of veel hoger/lager ligt (en vliegen kan). */
    static boolean preferFly(double dist, int dy, boolean canFly, boolean flying) {
        if (!canFly) return false;
        return flying && dist > 2 || dist > 8 || Math.abs(dy) > 3;
    }
    static String describe(boolean full, long volume, int blocks, int air, int lava, int water, int gravity, Map<String, Integer> kinds, BlockPos stand,
                           boolean ground, boolean fly, double dist, int dy, int fillers, String lavaChoice, int x0, int x1, int z0, int z1) {
        if (!full) return "Terrein: groot gebied (" + volume + " blokken), niet vooraf verkend; ik kijk onderweg.";
        var top = new ArrayList<>(kinds.entrySet());
        top.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
        var sb = new StringBuilder("Terrein: ").append(blocks).append(" blokken te hakken");
        if (!top.isEmpty()) sb.append(" (").append(String.join(", ", top.stream().limit(3).map(e -> e.getValue() + " " + e.getKey()).toList())).append(")");
        if (air > 0) sb.append(", ").append(air).append(" al lucht");
        sb.append(". ");
        if (lava > 0) sb.append(lava).append(" lava in of naast het gebied: ").append(lavaChoice.equals("weglopen") ? "daar blijf ik vandaan (zo doe jij het)" :
            fillers >= Math.min(lava, 64) ? "ik maak het dicht (" + fillers + " blokken bij me)" : "te weinig blokken om dicht te maken (" + fillers + "), die blokken sla ik over").append(". ");
        if (water > 0) sb.append(water).append(" water. ");
        if (gravity > 0) sb.append(gravity).append(" grind/zand: ik ga er niet onder staan. ");
        String side = (stand.getZ() < z0 ? "noord" : stand.getZ() > z1 ? "zuid" : "") + (stand.getX() > x1 ? "oost" : stand.getX() < x0 ? "west" : "");
        sb.append("Ik begin ").append(ground ? (side.isEmpty() ? "bovenop" : "aan de " + side + "kant") : "vliegend boven het gebied")
          .append(" bij ").append(stand.getX()).append(' ').append(stand.getY()).append(' ').append(stand.getZ())
          .append(" en ga daar ").append(fly ? "vliegend" : "lopend").append(" heen (").append(Math.round(dist)).append(" blokken")
          .append(dy != 0 ? ", " + Math.abs(dy) + (dy > 0 ? " hoger" : " lager") : "").append("), van boven naar beneden.");
        return sb.toString();
    }
}
