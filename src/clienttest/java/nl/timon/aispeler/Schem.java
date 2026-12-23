package nl.timon.aispeler;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import java.nio.file.Path;
import java.util.*;

/** Een .litematic lezen (alleen voor de clienttest): blokken per positie, en een materialenlijst. */
final class Schem {
    final List<BlockPos> pos = new ArrayList<>();
    final List<BlockState> state = new ArrayList<>();
    /** Entiteiten (zoals de hopper-minecarts onder de invoerkist van de smelter): id en plek ten opzichte van de schematic. */
    final List<String> entityIds = new ArrayList<>();
    final List<double[]> entityPos = new ArrayList<>();
    final String name;
    Schem(String name) { this.name = name; }

    static Schem read(Path file) throws Exception {
        CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        var s = new Schem(file.getFileName().toString().replaceAll("\\.litematic$", ""));
        var regions = root.getCompoundOrEmpty("Regions");
        for (String key : regions.keySet()) {
            var r = regions.getCompoundOrEmpty(key);
            var size = r.getCompoundOrEmpty("Size"); var at = r.getCompoundOrEmpty("Position");
            int sx = size.getIntOr("x", 0), sy = size.getIntOr("y", 0), sz = size.getIntOr("z", 0);
            int ox = at.getIntOr("x", 0) + Math.min(0, sx + 1), oy = at.getIntOr("y", 0) + Math.min(0, sy + 1), oz = at.getIntOr("z", 0) + Math.min(0, sz + 1);
            sx = Math.abs(sx); sy = Math.abs(sy); sz = Math.abs(sz);
            var palTag = r.getListOrEmpty("BlockStatePalette");
            var pal = new ArrayList<BlockState>();
            for (int i = 0; i < palTag.size(); i++) pal.add(state(palTag.getCompoundOrEmpty(i)));
            int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(Math.max(1, pal.size() - 1)));
            long[] longs = r.getLongArray("BlockStates").orElse(new long[0]);
            long mask = (1L << bits) - 1;
            System.out.println("CLIENTTEST info schematic " + s.name + " regio " + key + ": " + sx + "x" + sy + "x" + sz + ", palet " + pal.size() + " (" + (pal.size() > 1 ? pal.get(1) : "") + "), " + longs.length + " longs");
            var ents = r.getListOrEmpty("Entities");
            for (int i = 0; i < ents.size(); i++) {
                var e = ents.getCompoundOrEmpty(i); var p = e.getListOrEmpty("Pos");
                s.entityIds.add(e.getStringOr("id", ""));
                s.entityPos.add(new double[] { at.getIntOr("x", 0) + p.getDoubleOr(0, 0), at.getIntOr("y", 0) + p.getDoubleOr(1, 0), at.getIntOr("z", 0) + p.getDoubleOr(2, 0) });
            }
            long vol = (long) sx * sy * sz;
            for (long k = 0; k < vol; k++) {
                long bit = k * bits; int li = (int) (bit >>> 6); int off = (int) (bit & 63);
                long v = longs[li] >>> off;
                if (off + bits > 64) v |= longs[li + 1] << (64 - off);
                int idx = (int) (v & mask);
                var st = pal.get(idx);
                if (st.isAir()) continue;
                int x = (int) (k % sx), z = (int) ((k / sx) % sz), y = (int) (k / ((long) sx * sz));
                s.pos.add(new BlockPos(ox + x, oy + y, oz + z)); s.state.add(st);
            }
        }
        return s;
    }
    @SuppressWarnings({ "unchecked", "rawtypes" })
    static BlockState state(CompoundTag t) {
        var block = BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse(t.getStringOr("Name", "minecraft:air")));
        BlockState st = block.defaultBlockState();
        var props = t.getCompoundOrEmpty("Properties");
        for (String k : props.keySet()) {
            var prop = block.getStateDefinition().getProperty(k);
            if (prop == null) continue;
            var v = prop.getValue(props.getStringOr(k, ""));
            if (v.isPresent()) st = st.setValue((net.minecraft.world.level.block.state.properties.Property) prop, (Comparable) v.get());
        }
        return st;
    }
    /** Materialenlijst zoals Litematica die ongeveer geeft: blok → item, aantallen. */
    Map<String, Integer> materials() {
        var out = new TreeMap<String, Integer>();
        for (var st : state) {
            var item = st.getBlock().asItem();
            String id;
            if (st.is(Blocks.WATER)) id = "minecraft:water_bucket";
            else if (st.is(Blocks.LAVA)) id = "minecraft:lava_bucket";
            else if (st.is(Blocks.POWDER_SNOW)) id = "minecraft:powder_snow_bucket";
            else if (item == net.minecraft.world.item.Items.AIR) continue;
            else id = BuiltInRegistries.ITEM.getKey(item).toString();
            // Dubbele slabs tellen twee keer.
            if (st.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.SLAB_TYPE)
                && st.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.SLAB_TYPE) == net.minecraft.world.level.block.state.properties.SlabType.DOUBLE) out.merge(id, 1, Integer::sum);
            if (st.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF)
                && st.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER) continue;
            if (st.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.BED_PART)
                && st.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.BED_PART) == net.minecraft.world.level.block.state.properties.BedPart.HEAD) continue;
            if (st.is(Blocks.PISTON_HEAD) || st.is(Blocks.MOVING_PISTON) || st.is(Blocks.FIRE) || st.is(Blocks.SOUL_FIRE)) continue;
            out.merge(id, 1, Integer::sum);
        }
        return out;
    }
    /** Op de server neerzetten met de hoek (0,0,0) van de schematic op 'at'. */
    void paste(net.minecraft.server.level.ServerLevel level, BlockPos at) {
        for (int i = 0; i < pos.size(); i++) level.setBlock(at.offset(pos.get(i)), state.get(i), 2 | 16);
    }
}
