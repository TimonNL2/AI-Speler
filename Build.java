import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.security.MessageDigest;
import javax.tools.ToolProvider;
import java.lang.classfile.*;
import java.lang.classfile.instruction.InvokeInstruction;

/** Losse build met JDK 25. Minecraft 26.3 is niet geobfusceerd, dus geen remap of buildsysteem nodig. */
class Build {
    static final String VERSION="0.15.65.209";
    static final Path cache=Path.of(".cache"), build=Path.of("build");
    static final List<String> jars=new ArrayList<>();
    static String sha(Path p) throws Exception {
        var md=MessageDigest.getInstance("SHA-256");
        try(var in=Files.newInputStream(p)) {
            byte[] buf=new byte[65536];
            int n;
            while((n=in.read(buf))>0) md.update(buf,0,n);
        }
        return HexFormat.of().formatHex(md.digest());
    }
    static void deps() throws Exception {
        Files.createDirectories(cache);
        try(var client=HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build()) {
            for(String line:Files.readAllLines(Path.of("dependencies.lock"))) {
                String[] row=line.split(" ");
                Path p=cache.resolve(row[0]);
                if(!Files.exists(p) || !sha(p).equals(row[1])) {
                    System.out.println("Download "+p);
                    var req=HttpRequest.newBuilder(URI.create(row[2])).timeout(Duration.ofMinutes(3)).GET().build();
                    var res=client.send(req,HttpResponse.BodyHandlers.ofFile(p));
                    if(res.statusCode()!=200 || !sha(p).equals(row[1])) {
                        Files.deleteIfExists(p);throw new IOException("Download of hashcontrole mislukt: "+row[2]);
                    }
                }
                if(row[0].equals("api.jar")) {
                    try(var api=new JarFile(p.toFile())) {
                        for(var e:api.stream().filter(z->z.getName().startsWith("META-INF/jars/")&&z.getName().endsWith(".jar")).toList()) {
                            var out=cache.resolve(Path.of(e.getName()).getFileName());
                            try(var in=api.getInputStream(e)){Files.copy(in,out,StandardCopyOption.REPLACE_EXISTING);}
                            jars.add(out.toString());
                        }
                    }
                } else jars.add(p.toString());
            }
        }
    }
    static void compile(String sources,Path out) throws Exception {
        Files.createDirectories(out);
        var args=new ArrayList<>(List.of("--release","25","-proc:none","-encoding","UTF-8","-d",out.toString(),"-cp",String.join(File.pathSeparator,jars)));
        try(var stream=Files.walk(Path.of(sources))){
            stream.filter(p->p.toString().endsWith(".java")).map(Path::toString).sorted().forEach(args::add);
        }
        if(ToolProvider.getSystemJavaCompiler().run(null,null,null,args.toArray(String[]::new))!=0)
            throw new IllegalStateException("Compilatie mislukt");
        jars.add(out.toString());
    }
    static void pack(JarOutputStream dest,Path dir) throws Exception {
        try(var stream=Files.walk(dir)){
            for(var p:stream.filter(Files::isRegularFile).sorted().toList()) {
                var e=new JarEntry(dir.relativize(p).toString().replace('\\','/'));
                e.setTime(1700000000000L);
                dest.putNextEntry(e);Files.copy(p,dest);dest.closeEntry();
            }
        }
    }
    /** Controleert dat alles waar de mixins op haken nog bestaat in deze Minecraft-versie. Zo valt een breuk na een
     * update al bij het bouwen op in plaats van pas bij het starten van het spel. */
    static void mixinTargets() throws Exception {
        String[][] checks = {
            {"net/minecraft/client/MouseHandler", "m", "handleAccumulatedMovement", "()V"},
            {"net/minecraft/client/MouseHandler", "f", "accumulatedDX", "D"},
            {"net/minecraft/client/MouseHandler", "f", "accumulatedDY", "D"},
            {"net/minecraft/client/multiplayer/MultiPlayerGameMode", "m", "startDestroyBlock", "(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"},
            {"net/minecraft/client/multiplayer/MultiPlayerGameMode", "m", "useItemOn", "(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;"},
            {"net/minecraft/client/multiplayer/MultiPlayerGameMode", "m", "useItem", "(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"},
            {"net/minecraft/client/multiplayer/MultiPlayerGameMode", "m", "attack", "(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)V"},
            {"net/minecraft/client/multiplayer/MultiPlayerGameMode", "m", "handleContainerInput", "(IIILnet/minecraft/world/inventory/ContainerInput;Lnet/minecraft/world/entity/player/Player;)V"},
            {"net/minecraft/client/gui/screens/inventory/AbstractContainerScreen", "f", "leftPos", "I"},
            {"net/minecraft/client/gui/screens/inventory/AbstractContainerScreen", "f", "topPos", "I"},
            {"net/minecraft/client/Minecraft", "m", "pauseIfInactive", "()V"},
            {"net/minecraft/client/KeyboardHandler", "m", "keyPress", "(JILnet/minecraft/client/input/KeyEvent;)V"},
            {"net/minecraft/client/MouseHandler", "m", "onButton", "(JLnet/minecraft/client/input/MouseButtonInfo;I)V"},
            {"net/minecraft/client/gui/screens/ChatScreen", "m", "handleChatInput", "(Ljava/lang/String;Z)V"},
            {"net/minecraft/client/Minecraft", "call", "handleKeybinds", "net/minecraft/client/MouseHandler.isMouseGrabbed()Z"},
            {"net/minecraft/client/gui/screens/inventory/AbstractContainerScreen", "m", "keyPressed", "(Lnet/minecraft/client/input/KeyEvent;)Z"},
            {"net/minecraft/client/gui/screens/inventory/AbstractContainerScreen", "m", "mouseClicked", "(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z"},
        };
        int n = 0;
        try (var mc = new JarFile(cache.resolve("minecraft.jar").toFile())) {
            for (String[] c : checks) {
                var entry = mc.getEntry(c[0] + ".class");
                if (entry == null) throw new IllegalStateException("Mixin-doel ontbreekt: " + c[0]);
                ClassModel model;
                try (var in = mc.getInputStream(entry)) { model = ClassFile.of().parse(in.readAllBytes()); }
                boolean found = switch (c[1]) {
                    case "f" -> model.fields().stream().anyMatch(f -> f.fieldName().equalsString(c[2]) && f.fieldType().equalsString(c[3]));
                    case "m" -> model.methods().stream().anyMatch(m -> m.methodName().equalsString(c[2]) && m.methodType().equalsString(c[3]));
                    default -> model.methods().stream().filter(m -> m.methodName().equalsString(c[2])).flatMap(m -> m.code().stream())
                        .flatMap(code -> code.elementStream()).filter(e -> e instanceof InvokeInstruction i
                            && (i.owner().asInternalName() + "." + i.name().stringValue() + i.type().stringValue()).equals(c[3])).count() == 1;
                };
                if (!found) throw new IllegalStateException("Mixin-doel veranderd: " + String.join(" ", c));
                n++;
            }
        }
        System.out.println(n + " mixin-doelen gevonden in Minecraft.");
    }
    public static void main(String[] args) throws Exception {
        if(Runtime.version().feature()<25)throw new IllegalStateException("JDK 25 vereist.");
        deps();
        mixinTargets();
        Files.createDirectories(build);
        Path work=Files.createTempDirectory(build,"compile-"),classes=work.resolve("main");
        compile("src/main/java",classes);
        compile("src/test/java",work.resolve("test"));
        var proc=new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
            "-ea","-cp",String.join(File.pathSeparator,jars)+File.pathSeparator+"src/main/resources","nl.timon.aispeler.Tests");
        if(proc.inheritIO().start().waitFor()!=0)throw new IllegalStateException("Tests mislukt.");
        Path out=build.resolve("AiSpeler-"+VERSION+"-mc26.3.jar");
        try(var dest=new JarOutputStream(Files.newOutputStream(out))){pack(dest,classes);pack(dest,Path.of("src/main/resources"));}
        System.out.println(out+"  SHA-256 "+sha(out));
    }
}
