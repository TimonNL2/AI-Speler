package nl.timon.aispeler;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;

/** Het blok dat je in een video bedoelde: "de deur bij stop 2". De video geeft alleen waar jij stond en welke kant je op keek;
 * welk blok het precies is, zoekt de bot ter plekke in de echte wereld op. */
final class Dichtbij {
    /** Lager is beter: dichtbij, en in de richting waarin je keek. */
    static double score(double dx, double dy, double dz, String kant) {
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double voor = switch (kant == null ? "" : kant) { case "north" -> -dz; case "south" -> dz; case "west" -> -dx; case "east" -> dx; default -> 0; };
        return d - (d < .01 ? 0 : 2.5 * voor / d);
    }
    static List<BlockPos> zoek(Minecraft c, BlockPos bij, String kant, int straal, Predicate<BlockState> wat) {
        var out = new ArrayList<BlockPos>();
        for (var q : BlockPos.betweenClosed(bij.offset(-straal, -4, -straal), bij.offset(straal, 5, straal))) if (wat.test(c.level.getBlockState(q))) out.add(q.immutable());
        out.sort(Comparator.comparingDouble(q -> score(q.getX() - bij.getX(), q.getY() - bij.getY() - 1, q.getZ() - bij.getZ(), kant)));
        return out;
    }
    /** "oak_door" past op oak_door; "door" of een soort die er niet staat, op elk blok dat daarop eindigt. */
    static boolean past(String id, String wat, boolean precies) {
        id = id.replace("minecraft:", "");
        if (id.equals(wat)) return true;
        if (precies) return false;
        String s = wat.contains("trapdoor") ? "trapdoor" : wat.contains("door") ? "_door" : wat.contains("button") ? "_button" : wat.contains("gate") ? "_gate" : wat;
        return id.endsWith(s);
    }
    /** Staat het blok al zoals gevraagd? null: dit blok heeft die stand niet. */
    static Boolean staat(BlockState s, String stand) {
        return switch (stand) {
            case "open", "dicht" -> s.hasProperty(BlockStateProperties.OPEN) ? s.getValue(BlockStateProperties.OPEN) == stand.equals("open") : null;
            case "aan", "uit" -> s.hasProperty(BlockStateProperties.POWERED) ? s.getValue(BlockStateProperties.POWERED) == stand.equals("aan") : null;
            default -> null;
        };
    }
    static Skills.Task klik(Minecraft c, Plan.Bij b) {
        var at = new BlockPos(b.pos().x(), b.pos().y(), b.pos().z());
        Predicate<BlockState> onder = s -> !s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) || s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER;
        var alle = zoek(c, at, b.kant(), 5, s -> onder.test(s) && past(World.id(s), b.wat(), true));
        if (alle.isEmpty()) alle = zoek(c, at, b.kant(), 5, s -> onder.test(s) && past(World.id(s), b.wat(), false));
        if (alle.isEmpty()) return Skills.failing("Ik zie geen " + b.wat() + " bij " + b.pos() + ".");
        if (b.stand().isEmpty()) return new Skills.UseBlock(alle.getFirst());
        // "Deuren dicht": allemaal, en alleen die nog niet goed staan.
        var tasks = new ArrayList<Skills.Task>();
        for (var q : alle) if (Boolean.FALSE.equals(staat(c.level.getBlockState(q), b.stand())) && tasks.size() < 6) tasks.add(new Skills.UseBlock(q));
        return tasks.isEmpty() ? new Skills.Wait(0) : new Skills.Seq(tasks);
    }
    static BlockPos kist(Minecraft c, Plan.Bij b) {
        var at = new BlockPos(b.pos().x(), b.pos().y(), b.pos().z());
        var l = zoek(c, at, b.kant(), 5, s -> { String id = World.id(s); return id.endsWith("chest") && !id.endsWith("ender_chest") || id.endsWith("barrel") || id.endsWith("shulker_box"); });
        return l.isEmpty() ? null : l.getFirst();
    }
}
