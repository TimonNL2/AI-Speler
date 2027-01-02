package nl.timon.aispeler;

import net.minecraft.core.BlockPos;
import java.nio.file.*;
import java.util.*;

/** Kisten die jij goedkeurt terwijl er lava in de buurt is, zoals de opslag naast een cobblestone farm (2-1). Alleen voor het openen
 * en pakken: bij vliegen, lopen en landen blijft hij gewoon bij lava weg. Regels "dim x1 y1 z1 x2 y2 z2" in aispeler/lava-mag.txt. */
final class LavaOk {
    private LavaOk() {}
    record Vak(String dim, int x1, int y1, int z1, int x2, int y2, int z2) {
        static Vak of(String dim, int[] a, int[] b) {
            return new Vak(dim, Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.min(a[2], b[2]), Math.max(a[0], b[0]), Math.max(a[1], b[1]), Math.max(a[2], b[2]));
        }
        /** Een blok speling opzij: de andere helft van een dubbele kist hoort erbij. */
        boolean in(String d, int x, int y, int z) { return d.equals(dim) && x >= x1 - 1 && x <= x2 + 1 && y >= y1 && y <= y2 && z >= z1 - 1 && z <= z2 + 1; }
        String regel() { return dim + " " + x1 + " " + y1 + " " + z1 + " " + x2 + " " + y2 + " " + z2; }
        static Vak lees(String l) {
            var p = l.strip().split("\\s+"); if (p.length != 7) return null;
            try { int[] n = new int[6]; for (int i = 0; i < 6; i++) n[i] = Integer.parseInt(p[i + 1]); return new Vak(p[0], n[0], n[1], n[2], n[3], n[4], n[5]); } catch (NumberFormatException e) { return null; }
        }
    }
    record Vraag(int[] a, int[] b, boolean aan) {}
    private static final String P = "(-?\\d+)[ ,]+(-?\\d+)[ ,]+(-?\\d+)";
    private static final java.util.regex.Pattern ZIN = java.util.regex.Pattern.compile("^(?:de )?(?:kist|kisten|chest|chests) (?:bij |op |van )?" + P + "(?: (?:t/m|tot en met|tot) " + P + ")? (?:mag|mogen) (niet meer |wel )?ondanks (?:de )?lava[.!]?$");
    /** "de kisten op 10 61 -5 t/m 10 61 5 mogen ondanks lava" (of "mogen niet meer ondanks lava"), anders null. */
    static Vraag lees(String t) {
        var m = ZIN.matcher(t.toLowerCase(Locale.ROOT).strip()); if (!m.matches()) return null;
        int[] a = { Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)) };
        int[] b = m.group(4) == null ? a : new int[] { Integer.parseInt(m.group(4)), Integer.parseInt(m.group(5)), Integer.parseInt(m.group(6)) };
        return new Vraag(a, b, m.group(7) == null || !m.group(7).startsWith("niet"));
    }
    private static List<Vak> vakken;
    private static Path file() { try { return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("aispeler").resolve("lava-mag.txt"); } catch (Throwable t) { return null; } }
    private static synchronized List<Vak> all() {
        if (vakken != null) return vakken;
        var out = new ArrayList<Vak>(); var f = file();
        try { if (f != null && Files.exists(f)) for (var l : Files.readAllLines(f)) { var v = Vak.lees(l); if (v != null) out.add(v); } } catch (Exception e) { Log.d("VEILIG", "lava-mag.txt lezen lukte niet: " + e); }
        return vakken = List.copyOf(out);
    }
    static synchronized void zet(String dim, Vraag v) {
        var l = new ArrayList<>(all()); var nieuw = Vak.of(dim, v.a(), v.b());
        l.removeIf(o -> o.equals(nieuw) || !v.aan() && o.in(dim, v.a()[0], v.a()[1], v.a()[2])); if (v.aan()) l.add(nieuw);
        vakken = List.copyOf(l); var f = file();
        try { if (f != null) { Files.createDirectories(f.getParent()); Files.write(f, l.stream().map(Vak::regel).toList()); } } catch (Exception e) { Log.d("VEILIG", "lava-mag.txt schrijven lukte niet: " + e); }
    }
    static boolean mag(String dim, int x, int y, int z) { for (var v : all()) if (v.in(dim, x, y, z)) return true; return false; }
    /** Te heet om uit deze kist te pakken? */
    static boolean hot(net.minecraft.world.level.Level l, BlockPos p) { return World.hot(l, p) && !mag(l.dimension().identifier().toString(), p.getX(), p.getY(), p.getZ()); }
}
