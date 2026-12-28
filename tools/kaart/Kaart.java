import java.io.*; import java.nio.file.*; import java.util.zip.*;
/** java Kaart.java <kaart.bin.gz> x0 y0 z0 x1 y1 z1 : laag per laag, # dicht, ~ water, ! gevaar, . vrij, ? onbekend. */
public class Kaart {
    public static void main(String[] a) throws Exception {
        int[] v = new int[6]; for (int i = 0; i < 6; i++) v[i] = Integer.parseInt(a[i + 1]);
        var m = new java.util.HashMap<Long, long[]>();
        try (var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(Path.of(a[0])))))) {
            int n = in.readInt(); boolean wet = n < 0; n = Math.abs(n);
            var want = new java.util.HashSet<Long>();
            for (int x = v[0] >> 4; x <= v[3] >> 4; x++) for (int y = v[1] >> 4; y <= v[4] >> 4; y++) for (int z = v[2] >> 4; z <= v[5] >> 4; z++) want.add(key(x, y, z));
            for (int i = 0; i < n; i++) { long k = in.readLong(); long[] s = new long[192]; if (!in.readBoolean()) for (int j = 0; j < (wet ? 192 : 128); j++) s[j] = in.readLong(); if (want.contains(k)) m.put(k, s); }
        }
        for (int y = v[4]; y >= v[1]; y--) {
            System.out.println("y " + y + "  (kolommen x " + v[0] + ".." + v[3] + ")");
            for (int z = v[2]; z <= v[5]; z++) {
                var sb = new StringBuilder();
                for (int x = v[0]; x <= v[3]; x++) {
                    var s = m.get(key(x >> 4, y >> 4, z >> 4)); int i = (y & 15) << 8 | (z & 15) << 4 | x & 15;
                    sb.append(s == null ? '?' : bit(s, 64, i) ? '!' : bit(s, 0, i) ? '#' : bit(s, 128, i) ? '~' : '.');
                }
                System.out.println(sb + "  z " + z);
            }
        }
    }
    static boolean bit(long[] s, int o, int i) { return (s[o + (i >> 6)] >>> (i & 63) & 1) != 0; }
    static long key(int cx, int sy, int cz) { return ((long) (cx & 0x3FFFFF) << 42) | ((long) (cz & 0x3FFFFF) << 20) | (sy & 0xFFFFF); }
}
