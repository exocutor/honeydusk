import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

// moves the libraries of the shader packs into the mod's own packages, so that they cannot meet another copy
// java Relocate <out.jar> <library.jar>...
public final class Relocate {
    private static final Map<String, String> HOMES = Map.of(
            "org/anarres/cpp/", "honeydusk/packs/lib/jcpp/");

    private static String moved(String name) {
        for (var home : HOMES.entrySet()) {
            if (name.startsWith(home.getKey())) return home.getValue() + name.substring(home.getKey().length());
        }
        return name;
    }

    public static void main(String[] args) throws IOException {
        var remapper = new Remapper(org.objectweb.asm.Opcodes.ASM9) {
            @Override
            public String map(String name) { return moved(name); }
        };
        try (var out = new ZipOutputStream(Files.newOutputStream(Path.of(args[0])))) {
            for (int each = 1; each < args.length; each++) {
                try (ZipFile in = new ZipFile(args[each])) {
                    for (var entries = in.entries(); entries.hasMoreElements();) {
                        ZipEntry entry = entries.nextElement();
                        String name = entry.getName();
                        if (!name.endsWith(".class") || moved(name).equals(name)) continue;
                        var writer = new ClassWriter(0);
                        new ClassReader(in.getInputStream(entry).readAllBytes()).accept(new ClassRemapper(writer, remapper), ClassReader.SKIP_DEBUG);
                        out.putNextEntry(new ZipEntry(moved(name)));
                        out.write(writer.toByteArray());
                        out.closeEntry();
                    }
                }
            }
        }
    }
}
