package honeydusk.shader;

import java.util.Locale;
import java.util.regex.Pattern;
import honeydusk.Honeydusk;
import honeydusk.HoneyduskOptions;

public final class TerrainShader {
    private static final String PLACE = "vec3 pos = Position + (ChunkPosition - CameraBlockPos) + CameraOffset;", PLACE_BY_SECTION = "vec3 pos = Position + ModelOffset;";
    private static final String CLOCK = """
        layout(std140) uniform Globals {
            vec2 ScreenSize;
            float GlintAlpha;
            float GameTime;
            int MenuBlurRadius;
        };

        """;
    // the line that lights a vertex, the lightmap lookup has had more than one name
    private static final Pattern LIT = Pattern.compile("vertexColor = Color \\* (\\w+)\\(Sampler2, UV2\\);");
    // the line of the pass that writes only alpha, which keeps the vertex colour as it is
    private static final String PLAIN = "vertexColor = Color;";
    private static final String MOTION = """

            float honeyduskWind = @WIND@;
            float honeyduskMark = (1.0 - Color.a) * 12.75;
            int honeyduskKind = int(honeyduskMark + 0.5);
            bool honeyduskMoves = honeyduskKind >= 1 && honeyduskKind <= 3 && abs(honeyduskMark - float(honeyduskKind)) < 0.05;
            // The wind shows near the viewer and dies away smoothly with distance, so far land stands still.
            float honeyduskNear = 1.0 - smoothstep(20.0, 44.0, length(pos));
            if (honeyduskMoves && honeyduskNear > 0.0) {
                vec3 honeyduskPlace = Position;
                if (honeyduskKind == 2) {
                    pos.x += sin(GameTime * 6785.84 + honeyduskPlace.x * 0.7853982 + honeyduskPlace.z * 0.3926991) * 0.07 * honeyduskWind * honeyduskNear;
                    pos.z += cos(GameTime * 5277.88 + honeyduskPlace.z * 0.7853982 + honeyduskPlace.y * 0.3926991) * 0.05 * honeyduskWind * honeyduskNear;
                } else if (honeyduskKind == 1) {
                    pos.x += sin(GameTime * 4523.89 + (honeyduskPlace.x + honeyduskPlace.z + honeyduskPlace.y) * 0.3926991) * 0.035 * honeyduskWind * honeyduskNear;
                    pos.y += sin(GameTime * 3769.91 + (honeyduskPlace.y + honeyduskPlace.x) * 0.3926991) * 0.018 * honeyduskWind * honeyduskNear;
                    pos.z += cos(GameTime * 3392.92 + (honeyduskPlace.z + honeyduskPlace.y) * 0.3926991) * 0.035 * honeyduskWind * honeyduskNear;
                } else {
                    pos.y += (sin(GameTime * 3769.91 + honeyduskPlace.x * 0.7853982 + honeyduskPlace.z * 0.3926991)
                            + cos(GameTime * 3015.93 + honeyduskPlace.z * 0.7853982 - honeyduskPlace.x * 0.3926991)) * 0.035 * honeyduskNear - 0.03;
                }
            }
        """;    
    private static final Pattern TEXEL = Pattern.compile("(vec4 color = [^;\\n]*?) \\* vertexColor( \\* ColorModulator)?;");
    private static final String LAVA = """
        vec4 honeyduskTexel(vec4 texel, vec4 tint) {
            if (abs(tint.a - 0.749) > 0.01) return texel * tint;
            float heat = clamp((texel.g - 0.3) / 0.62, 0.0, 1.0);
            vec3 hue = min(tint.rgb * 1.12, vec3(1.0));
            vec3 glow = heat < 0.5 ? mix(hue * 0.5, hue, heat * 2.0) : mix(hue, mix(hue, vec3(1.0, 1.0, 0.92), 0.8), (heat - 0.5) * (heat - 0.5) * 4.0);
            float own = clamp(length(hue - vec3(1.0, 0.63, 0.17)) * 3.5, 0.0, 1.0);
            return vec4(mix(texel.rgb, glow, own), texel.a);
        }

        """;
    private static volatile boolean lavaHues;

    private TerrainShader() {}

    public static boolean lavaHues() { return lavaHues; }

    private static String fragment(String shader, String source) {
        var texel = TEXEL.matcher(source);
        boolean fits = HoneyduskOptions.biomeTints() && source.contains("void main() {") && texel.find();
        lavaHues = fits;
        if (!fits) return source;
        Honeydusk.LOG.info("Terrain shader {}: lava hues", shader);
        String tail = texel.group(2) == null ? "" : texel.group(2);
        return texel.replaceFirst("$1;\n    color = honeyduskTexel(color, vertexColor)" + tail + ";").replace("void main() {", LAVA + "void main() {");
    }

    public static String source(String shader, String source) {
        String name = shader.toLowerCase(Locale.ROOT);
        if (name.contains("core/terrain") && name.contains("fragment")) return fragment(shader, source);
        boolean moving = HoneyduskOptions.wavingPlants() || HoneyduskOptions.wavingLeaves() || HoneyduskOptions.wavingWater();
        if (!moving || !name.contains("core/terrain") || !name.contains("vertex")) return source;
        var lit = LIT.matcher(source);
        String place = source.contains(PLACE) ? PLACE : PLACE_BY_SECTION;
        if (!source.contains(place) || !lit.find() || !source.contains("void main() {")) {
            Honeydusk.LOG.warn("The terrain shader has an unexpected form; plants, leaves and water will not move");
            return source;
        }
        Honeydusk.LOG.info("Terrain shader {}: wind and waves", shader);
        String moved = lit.replaceFirst("vertexColor = vec4(Color.rgb, honeyduskMoves ? 1.0 : Color.a) * $1(Sampler2, UV2);")
                .replace(PLAIN, "vertexColor = vec4(Color.rgb, honeyduskMoves ? 1.0 : Color.a);")
                .replace(place, place + MOTION.replace("@WIND@", String.format(Locale.ROOT, "%.3f", HoneyduskOptions.windStrength())));
        return source.contains("GameTime") || source.contains("globals.glsl") ? moved : moved.replace("void main() {", CLOCK + "void main() {");
    }
}