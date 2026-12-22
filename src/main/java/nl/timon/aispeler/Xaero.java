package nl.timon.aispeler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** Leest de waypoints van Xaero's Minimap (alleen lezen, uit de bestanden die Xaero zelf opslaat).
 * Zo kent de AI jouw waypoints bij naam en kan hij er zelf heen. De verkende wereldkaart zelf is een eigen
 * binair formaat en wordt niet gelezen; de AI verkent het terrein zelf. */
final class Xaero {
    record Waypoint(String name, int x, Integer y, int z, String dim) {}

    private Xaero() {}

    /** Een regel uit mw$default_1.txt: waypoint:naam:letters:x:y:z:kleur:uit:soort:set:...; null als het geen gewone waypoint is. */
    static Waypoint parse(String line, String dim) {
        if (!line.startsWith("waypoint:")) return null;
        String[] f = line.split(":", -1);
        if (f.length < 9) return null;
        try {
            String name = f[1].replace("§§", ":").strip();
            int x = Integer.parseInt(f[3].strip());
            Integer y = f[4].strip().equals("~") ? null : Integer.valueOf(f[4].strip());
            int z = Integer.parseInt(f[5].strip());
            int type = f[8].isBlank() ? 0 : Integer.parseInt(f[8].strip());
            if (type != 0 || name.isEmpty()) return null; // 1 en 2 zijn sterfplekken
            if (name.startsWith("gui.xaero")) return null;
            return new Waypoint(name, x, y, z, dim);
        } catch (NumberFormatException e) { return null; }
    }

    /** Mapnaam van Xaero ("dim%0", "dim%-1", "dim%1", "dim%mod$naam") naar een dimensie-id. */
    static String dim(String folder) {
        if (!folder.startsWith("dim%")) return null;
        String d = folder.substring(4);
        return switch (d) {
            case "0" -> "minecraft:overworld";
            case "-1" -> "minecraft:the_nether";
            case "1" -> "minecraft:the_end";
            default -> d.replace('$', ':');
        };
    }

    /** Hoe goed past een wereldmap van Xaero bij deze server of wereld (hoger is beter, 0 = niet). */
    static int match(String folder, String hint) {
        if (hint == null || hint.isBlank()) return 0;
        String f = folder.toLowerCase(Locale.ROOT), h = hint.toLowerCase(Locale.ROOT);
        String host = h.contains(":") ? h.substring(0, h.lastIndexOf(':')) : h;
        if (f.contains(h.replace(':', '_'))) return 3;
        if (f.contains(host)) return 2;
        return 0;
    }

    /** Alle waypoints voor deze server ("adres:poort") of singleplayer-wereld (naam). */
    static List<Waypoint> read(Path gameDir, String hint) {
        var out = new ArrayList<Waypoint>();
        List<Path> worlds = new ArrayList<>();
        for (var root : List.of(gameDir.resolve("xaero").resolve("minimap"), gameDir.resolve("XaeroWaypoints"))) {
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> s = Files.list(root)) { s.filter(Files::isDirectory).forEach(worlds::add); } catch (IOException e) { }
        }
        Path best = null; int score = 0; long newest = 0; Path recent = null;
        for (var w : worlds) {
            int m = match(w.getFileName().toString(), hint);
            if (m > score) { score = m; best = w; }
            try { long t = Files.getLastModifiedTime(w).toMillis(); if (t > newest) { newest = t; recent = w; } } catch (IOException e) { }
        }
        if (best == null) best = recent; // geen naam die past: de wereld waar Xaero het laatst iets schreef
        if (best == null) return out;
        try (Stream<Path> dims = Files.list(best)) {
            for (var d : dims.filter(Files::isDirectory).toList()) {
                String dim = dim(d.getFileName().toString());
                if (dim == null) continue;
                try (Stream<Path> files = Files.list(d)) {
                    for (var f : files.filter(p -> p.getFileName().toString().matches("mw.*\\.txt")).toList()) {
                        for (var line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                            var wp = parse(line, dim);
                            if (wp != null) out.add(wp);
                        }
                    }
                }
            }
        } catch (IOException e) { }
        return out;
    }

    /** Waypoint met deze naam in deze dimensie (hoofdletters en lidwoorden maken niet uit). */
    static Waypoint find(List<Waypoint> all, String name, String dim) {
        String n = norm(name);
        Waypoint part = null;
        for (var w : all) {
            if (!w.dim().equals(dim)) continue;
            String wn = norm(w.name());
            if (wn.equals(n)) return w;
            if (part == null && !n.isEmpty() && (wn.contains(n) || n.contains(wn) && wn.length() >= 3)) part = w;
        }
        return part;
    }
    static String norm(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("\\b(de|het|een|mijn|the)\\b", " ").replaceAll("[^a-z0-9]+", " ").strip();
    }
}
