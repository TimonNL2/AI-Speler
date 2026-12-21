package nl.timon.aispeler;

import java.util.*;

/** Compacte kubus met blokken rond de speler: een palet plus één byte per positie, in x-z-y-volgorde
 * (x snelst, dan z, dan y van onder naar boven). Palet-index 255 betekent "overig" als er meer dan 255 soorten zijn. */
record Cube(List<String> palette, byte[] data) {
    static Cube encode(String[] ids) {
        var index = new LinkedHashMap<String, Integer>();
        byte[] out = new byte[ids.length];
        for (int i = 0; i < ids.length; i++) {
            Integer k = index.get(ids[i]);
            if (k == null) {
                if (index.size() < 255) { k = index.size(); index.put(ids[i], k); }
                else k = 255;
            }
            out[i] = (byte) (int) k;
        }
        return new Cube(List.copyOf(index.keySet()), out);
    }
    String[] decode() {
        String[] ids = new String[data.length];
        for (int i = 0; i < data.length; i++) {
            int k = data[i] & 255;
            ids[i] = k < palette.size() ? palette.get(k) : "overig";
        }
        return ids;
    }
    String base64() { return Base64.getEncoder().encodeToString(data); }
    static int index(int x, int y, int z, int r) {
        int side = 2 * r + 1;
        return (x + r) + side * ((z + r) + side * (y + r));
    }
}
