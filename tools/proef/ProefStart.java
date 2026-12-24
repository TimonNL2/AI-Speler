import java.io.File;
import java.nio.file.*;
import java.util.*;

/** java tools/proef/ProefStart.java gesprek|video ...   (eerst java Build.java). Werkt op Windows en Linux. */
public class ProefStart {
    public static void main(String[] a) throws Exception {
        var cp = new ArrayList<String>();
        try (var w = Files.list(Path.of("build"))) { w.filter(p -> p.toString().endsWith(".jar")).max(Comparator.comparingLong(p -> p.toFile().lastModified())).ifPresent(p -> cp.add(p.toString())); }
        if (cp.isEmpty()) throw new IllegalStateException("Eerst java Build.java.");
        try (var w = Files.walk(Path.of(".cache"))) { w.filter(p -> p.toString().endsWith(".jar")).forEach(p -> cp.add(p.toString())); }
        String bin = Path.of(System.getProperty("java.home"), "bin").toString(), path = String.join(File.pathSeparator, cp); Path uit = Files.createTempDirectory("proef");
        Path args = uit.resolve("args"); Files.writeString(args, "-cp \"" + path.replace("\\", "\\\\") + File.pathSeparator + uit.toString().replace("\\", "\\\\") + "\"");
        if (new ProcessBuilder(bin + File.separator + "javac", "-nowarn", "-encoding", "UTF-8", "-d", uit.toString(), "@" + args, "tools/proef/Proef.java").inheritIO().start().waitFor() != 0) System.exit(1);
        var c = new ArrayList<>(List.of(bin + File.separator + "java", "-Dstdout.encoding=UTF-8", "@" + args));
        for (var k : List.of("adres", "alleen", "beter", "beelden")) if (System.getProperty(k) != null) c.add("-D" + k + "=" + System.getProperty(k));
        c.add("nl.timon.aispeler.Proef"); c.addAll(List.of(a)); System.exit(new ProcessBuilder(c).inheritIO().start().waitFor());
    }
}
