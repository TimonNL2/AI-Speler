package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import java.util.*;

/** Grondstoffen die niet in je kisten liggen en niet te craften of smelten zijn: zelf halen, zoals jij. Hout hakken bij de
 * dichtstbijzijnde echte boom van die soort, steensoorten (andesiet, dioriet, graniet, tuf, ...) en zand of grind
 * afgraven waar het vrij ligt, niet bij je basis en niet uit je gebouwen. */
final class Resources {
    private Resources() {}

    /** Welk blok levert dit item op als je het hakt (zonder zijdezacht). Null = niet zelf te halen. */
    static String blockFor(String item) {
        String id = item.replace("minecraft:", "");
        if (id.endsWith("_log") && !id.startsWith("stripped_") && !id.startsWith("crimson") && !id.startsWith("warped")) return "minecraft:" + id;
        return switch (id) {
            case "cobblestone" -> "minecraft:stone";
            case "cobbled_deepslate" -> "minecraft:deepslate";
            case "andesite", "diorite", "granite", "tuff", "calcite", "dripstone_block", "sand", "red_sand", "gravel", "dirt",
                 "netherrack", "blackstone", "basalt", "end_stone", "soul_sand", "soul_soil", "mud", "moss_block", "terracotta" -> "minecraft:" + id;
            case "clay_ball" -> "minecraft:clay";
            default -> null;
        };
    }
    /** Hoeveel items één blok oplevert. */
    static int per(String item) { return item.endsWith("clay_ball") ? 4 : 1; }
    static boolean log(String item) { var b = blockFor(item); return b != null && b.endsWith("_log"); }

    /** Een taak die n stuks van dit item haalt, of null als dat niet kan. */
    static Skills.Task obtain(String item, int n, Collection<BlockPos> base) { return obtain(item, n, base, null); }
    /** Met area: alleen daarbinnen (je MiniHUD-box). Graven doe ik dan ook alleen daar. */
    static Skills.Task obtain(String item, int n, Collection<BlockPos> base, ClientMods.Area area) {
        String block = blockFor(item);
        if (block == null || n <= 0) return null;
        if (block.endsWith("_log")) return new Skills.Chop(n, 64, block).in(area);
        if (area != null) { var d = new Dig(item, block, (n + per(item) - 1) / per(item), List.of()); d.area = area; return d; }
        return new Dig(item, block, (n + per(item) - 1) / per(item), base);
    }

    /** Vrijliggende blokken van één soort afgraven, telkens de dichtstbijzijnde plek. Nooit binnen 20 blokken van een kist
     * of label die ik ken (je basis, je machines) en niet hoger dan waar het natuurlijk ligt. */
    static final class Dig implements Skills.Task {
        final String item, block; final int goal; final Collection<BlockPos> base; ClientMods.Area area;
        private int start = -1, searches; private Skills.Mine mine; private final Set<BlockPos> tried = new HashSet<>();
        Dig(String item, String block, int goal, Collection<BlockPos> base) { this.item = item; this.block = block; this.goal = goal; this.base = base; }
        int have(Minecraft c) { return Skills.count(c, Skills.item(item)); }
        public String titel() { return "Afgraven: " + block.replace("minecraft:", "") + " (" + Math.max(0, have(Minecraft.getInstance()) - Math.max(0, start)) + "/" + goal * per(item) + ")"; }
        public String doing() { return mine == null ? "plek zoeken" : mine.doing(); }
        public void reset() { if (mine != null) mine.reset(); }
        public Skills.Status tick(Minecraft c, Hands h) {
            if (start < 0) start = have(c);
            int got = have(c) - start;
            if (got >= goal * per(item)) { Skills.Mine.release(c, h); Skills.Walk.stop(c, h); return Skills.Status.done(got + "x " + item.replace("minecraft:", "") + " gehaald."); }
            if (mine == null || mine.empty()) {
                var found = find(c, goal * per(item) - got);
                if (found.isEmpty()) {
                    if (++searches > 2) return Skills.Status.fail("Geen vrijliggend " + block.replace("minecraft:", "") + " gevonden " + (area != null ? "in je MiniHUD-box" : "(niet bij je basis)") + ". " + got + " gehaald.");
                    return Skills.Status.BUSY;
                }
                searches = 0; tried.addAll(found);
                int x0 = Integer.MAX_VALUE, y0 = x0, z0 = x0, x1 = Integer.MIN_VALUE, y1 = x1, z1 = x1;
                for (var q : found) { x0 = Math.min(x0, q.getX()); y0 = Math.min(y0, q.getY()); z0 = Math.min(z0, q.getZ()); x1 = Math.max(x1, q.getX()); y1 = Math.max(y1, q.getY()); z1 = Math.max(z1, q.getZ()); }
                Log.d("GRAVEN", block + " bij " + found.getFirst().toShortString() + ": " + found.size() + " blokken");
                mine = new Skills.Mine(found, st -> World.id(st).equals(block), "Afgraven " + block.replace("minecraft:", ""), new AABB(x0 - 1, y0 - 1, z0 - 1, x1 + 2, y1 + 2, z1 + 2));
            }
            var s = mine.tick(c, h);
            if (s.state() == Skills.State.OPSLAG_NODIG) return s;
            if (s.state() != Skills.State.BEZIG) mine = null;
            return Skills.Status.BUSY;
        }
        /** Een groepje aan elkaar vast liggende blokken waarvan er minstens één aan de lucht grenst. */
        private List<BlockPos> find(Minecraft c, int want) {
            var lvl = c.level; var feet = c.player.blockPosition(); int r = 48;
            BlockPos best = null; double bd = Double.MAX_VALUE;
            var mp = new BlockPos.MutableBlockPos();
            for (int y = -24; y <= 16; y++) for (int z = -r; z <= r; z++) for (int x = -r; x <= r; x++) {
                mp.set(feet.getX() + x, feet.getY() + y, feet.getZ() + z);
                if (!lvl.hasChunkAt(mp) || tried.contains(mp) || !World.id(lvl.getBlockState(mp)).equals(block)) continue;
                double d = x * x + z * z + y * y * 3;
                if (d >= bd || nearBase(mp) || area != null && !inArea(mp)) continue;
                boolean open = false;
                for (var dir : Direction.values()) { var n = mp.relative(dir); if (lvl.getBlockState(n).isAir()) { open = true; break; } }
                if (!open || !safe(c, mp) || built(lvl, mp)) continue;
                bd = d; best = mp.immutable();
            }
            if (best == null) return List.of();
            var out = new ArrayList<BlockPos>(); var seen = new HashSet<BlockPos>(); var q = new ArrayDeque<BlockPos>();
            q.add(best); seen.add(best);
            while (!q.isEmpty() && out.size() < Math.min(64, Math.max(4, want))) {
                var p = q.poll(); out.add(p);
                for (var dir : Direction.values()) {
                    var n = p.relative(dir);
                    if (seen.add(n) && World.id(lvl.getBlockState(n)).equals(block) && !nearBase(n) && (area == null || inArea(n)) && safe(c, n) && !built(lvl, n)) q.add(n);
                }
            }
            out.sort(Comparator.comparingInt((BlockPos b) -> -b.getY()).thenComparingDouble(b -> b.distSqr(feet)));
            return out;
        }
        private boolean inArea(BlockPos p) { return p.getX() >= area.x1() && p.getX() <= area.x2() && p.getY() >= area.y1() && p.getY() <= area.y2() && p.getZ() >= area.z1() && p.getZ() <= area.z2(); }
        private boolean nearBase(BlockPos p) {
            // 48 blokken van je basis, kisten en labels (was 20; gezien op Stonehaven: hij wilde dirt halen op 40 blokken).
            for (var b : base) if (b.distSqr(p) < 48 * 48) return true;
            return false;
        }
        /** Staat er iets gebouwds vlakbij (planken, glas, steen­bewerkingen, rails, redstone, wol...)? Dan niet: dat is van jou. */
        static boolean built(net.minecraft.world.level.Level lvl, BlockPos p) {
            for (var q : BlockPos.betweenClosed(p.offset(-2, -2, -2), p.offset(2, 2, 2))) {
                String id = World.id(lvl.getBlockState(q));
                if (id.matches(".*(planks|glass|brick|wool|concrete|terracotta|_slab|_stairs|_wall|fence|door|rail|redstone|hopper|piston|chest|barrel|furnace|torch|lantern|carpet|bed|sign|trapdoor|smooth_|polished_|chiseled_|cut_|shulker|crafting|observer|dispenser|dropper|lamp|campfire|ladder|scaffold|bars|chain|_block)$|.*(planks|glass|brick|wool|concrete|terracotta|slab|stairs|wall|fence|door|rail|redstone|hopper|piston|chest|barrel|furnace|torch|lantern|carpet|bed|sign|trapdoor|smooth_|polished_|chiseled_|cut_|shulker|crafting|observer|dispenser|dropper|lamp|campfire|ladder|scaffold|bars|chain).*") && !id.endsWith("grass_block") && !id.endsWith("snow_block")) return true;
            }
            return false;
        }
        /** Geen lava of water ernaast. */
        private static boolean safe(Minecraft c, BlockPos p) {
            for (var dir : Direction.values()) { var s = c.level.getBlockState(p.relative(dir)); if (World.lava(s) || !s.getFluidState().isEmpty()) return false; }
            return true;
        }
    }
}
