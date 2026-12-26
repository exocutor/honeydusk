package honeydusk.shader;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import honeydusk.Honeydusk;

// lets the shader of creatures take a model's corners as they lie in the model and stand them where the creature's parts are
public final class HerdShader {
    // the word a pipeline sets to have its creatures posed on the card
    public static final String FLAG = "HONEYDUSK_HERD";
    private static final Pattern INPUT = Pattern.compile("(?m)^[ \\t]*(layout\\s*\\(\\s*location\\s*=\\s*\\d+\\s*\\)\\s*)?in\\s+(\\w+)\\s+(\\w+)\\s*;");
    // what stays an input of the shader, a creature gives it once for all its corners
    private static final Set<String> KEPT = Set.of("vec4 Color", "vec2 UV0", "ivec2 UV1", "ivec2 UV2");
    private static final Pattern PLACED = Pattern.compile("(?m)^[ \\t]*(?:layout\\s*\\([^)]*\\)\\s*)?in\\s+vec3\\s+(?:Position|Normal)\\s*;");
    private static final Pattern MAIN = Pattern.compile("void\\s+main\\s*\\(\\s*\\)\\s*\\{");
    private static final String STAND = """
        uniform samplerBuffer Poses;
        vec3 Position;
        vec3 Normal;

        void honeyduskStand() {
            int row = int(Place.w) + (Part & 0xFFFF) * 4;
            vec4 across = texelFetch(Poses, row), up = texelFetch(Poses, row + 1), along = texelFetch(Poses, row + 2);
            Position = vec3(across.x * Corner.x + (across.y * Corner.y + (across.z * Corner.z + across.w)), up.x * Corner.x + (up.y * Corner.y + (up.z * Corner.z + up.w)),
                    along.x * Corner.x + (along.y * Corner.y + (along.z * Corner.z + along.w))) + Place.xyz;
            // the three sides a box can look to, each as three bytes
            int side = int(texelFetch(Poses, row + 3)[Part >> 17]);
            ivec3 facing = ivec3(side & 255, side >> 8 & 255, side >> 16) - 128;
            Normal = vec3((Part & 0x10000) != 0 ? -facing : facing) / 127.0;
        }
        """;
    // whether the shader in use knows the word
    private static volatile boolean known;

    private HerdShader() {}

    public static boolean known() { return known; }

    public static String source(String shader, String source) {
        String name = shader.toLowerCase(Locale.ROOT);
        if (!name.startsWith("minecraft:core/entity (") || !name.contains("vertex")) return source;
        known = false;
        int inputs = 0, end = 0;
        String position = null, normal = null;
        for (Matcher input = INPUT.matcher(source); input.find(); inputs++) {
            String kind = input.group(2) + " " + input.group(3);
            String layout = input.group(1) == null ? "" : input.group(1);
            if (kind.equals("vec3 Position")) position = layout;
            else if (kind.equals("vec3 Normal")) normal = layout;
            else if (!KEPT.contains(kind)) inputs = 6;
            end = input.end();
        }
        Matcher main = MAIN.matcher(source);
        if (inputs != 6 || position == null || normal == null || !main.find(end)) {
            Honeydusk.LOG.warn("The shader of creatures has an unexpected form, their poses are worked out by the processor");
            return source;
        }
        var text = new StringBuilder(source).insert(main.end(), "\n#ifdef " + FLAG + "\n    honeyduskStand();\n#endif");
        text.insert(end, "\n#ifdef " + FLAG + "\n" + position + "in vec3 Corner;\n" + normal + "in int Part;\n" + (position.isEmpty() ? "" : "layout(location = 6) ") + "in vec4 Place;\n" + STAND + "#endif\n");
        known = true;
        return PLACED.matcher(text).replaceAll("#ifndef " + FLAG + "\n$0\n#endif");
    }
}
