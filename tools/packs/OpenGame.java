import honeydusk.packs.start.GameOpening;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.ClassNode;

// makes the game jar that the compiler sees for the shader packs: access lifted, the interfaces of the mixins added
// java OpenGame <client.jar> <game.open> <game.interfaces> <out.jar>
public final class OpenGame {
    public static void main(String[] args) throws IOException {
        GameOpening opening;
        try (var list = Files.newBufferedReader(Path.of(args[1]))) { opening = new GameOpening(list); }
        Map<String, List<String>> interfaces = new HashMap<>();
        for (String line : Files.readAllLines(Path.of(args[2]))) {
            String[] part = line.strip().split("\\s+");
            if (part.length == 2) interfaces.computeIfAbsent(part[0], key -> new ArrayList<>()).add(part[1]);
        }
        var unseen = new java.util.HashSet<>(opening.classes());
        unseen.addAll(interfaces.keySet());
        try (ZipFile in = new ZipFile(args[0]); ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(Path.of(args[3])))) {
            for (var entries = in.entries(); entries.hasMoreElements();) {
                ZipEntry entry = entries.nextElement();
                if (!entry.getName().endsWith(".class")) continue;
                byte[] bytes = in.getInputStream(entry).readAllBytes();
                ClassNode node = new ClassNode();
                new ClassReader(bytes).accept(node, 0);
                unseen.remove(node.name);
                String missing = opening.open(node);
                if (missing != null) System.err.println("NOT FOUND " + missing);
                for (String type : interfaces.getOrDefault(node.name, List.of())) {
                    node.interfaces.add(type);
                    if (node.signature != null) node.signature += "L" + type + ";";
                }
                ClassWriter writer = new ClassWriter(0);
                node.accept(writer);
                out.putNextEntry(new ZipEntry(entry.getName()));
                out.write(writer.toByteArray());
                out.closeEntry();
            }
        }
        if (!unseen.isEmpty()) System.err.println("NOT FOUND " + unseen);
    }
}
