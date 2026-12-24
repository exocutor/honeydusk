package honeydusk.packs.start;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InnerClassNode;
import org.objectweb.asm.tree.MethodNode;

// lifts the access of the game's classes, fields and methods that the shader packs reach into, by the list in game.open
public final class GameOpening {
    private record Rule(String how, String kind, String name, String type) {}

    private final Map<String, List<Rule>> rules = new HashMap<>();

    public GameOpening(BufferedReader list) throws IOException {
        for (String line; (line = list.readLine()) != null;) {
            String[] part = line.strip().split("\\s+");
            if (part.length < 3 || part[0].startsWith("#")) continue;
            rules.computeIfAbsent(part[2], key -> new ArrayList<>())
                .add(new Rule(part[0], part[1], part.length > 3 ? part[3] : null, part.length > 4 ? part[4] : null));
        }
    }

    public Set<String> classes() { return rules.keySet(); }

    // returns what could not be found, or null when every rule met its member
    public String open(ClassNode node) {
        StringBuilder missing = null;
        for (InnerClassNode inner : node.innerClasses) {
            for (Rule rule : rules.getOrDefault(inner.name, List.of())) {
                if (rule.kind.equals("class")) inner.access = lift(inner.access, rule.how);
            }
        }
        for (Rule rule : rules.getOrDefault(node.name, List.of())) {
            if (apply(node, rule)) continue;
            if (missing == null) missing = new StringBuilder();
            missing.append(node.name).append(' ').append(rule.name).append(' ');
        }
        return missing == null ? null : missing.toString();
    }

    private static boolean apply(ClassNode node, Rule rule) {
        boolean found = false;
        switch (rule.kind) {
            case "class" -> {
                node.access = lift(node.access, rule.how);
                found = true;
            }
            case "field" -> {
                for (FieldNode field : node.fields) {
                    if (!field.name.equals(rule.name)) continue;
                    field.access = lift(field.access, rule.how);
                    found = true;
                }
            }
            case "method" -> {
                for (MethodNode method : node.methods) {
                    if (!method.name.equals(rule.name) || !method.desc.equals(rule.type)) continue;
                    method.access = lift(method.access, rule.how);
                    found = true;
                }
            }
            default -> throw new IllegalArgumentException(rule.kind);
        }
        return found;
    }

    private static int lift(int access, String how) {
        return switch (how) {
            case "accessible" -> access & ~(Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED) | Opcodes.ACC_PUBLIC;
            case "extendable" -> access & ~(Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED | Opcodes.ACC_FINAL) | Opcodes.ACC_PUBLIC;
            case "mutable" -> access & ~Opcodes.ACC_FINAL;
            default -> throw new IllegalArgumentException(how);
        };
    }
}
