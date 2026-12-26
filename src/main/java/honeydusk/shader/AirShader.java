package honeydusk.shader;

import honeydusk.Honeydusk;
import honeydusk.Platform;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

// the sky's own shader, and the same light of the sun and the moon laid into the land's haze
public final class AirShader {
    public static final String SKY = "core/sky", STORM = "core/storm", END_SKY = "core/endsky";
    public static final java.util.List<String> SKIES = java.util.List.of(SKY, STORM, END_SKY);
    private static final Pattern TEXTURED = Pattern.compile("texCoord0 = [^;\\n]+;");
    private static final Pattern COORDS_IN = Pattern.compile("(layout\\(location = \\d+\\) )?in vec2 texCoord0;");
    // the light as main() can read it, which a field of a struct or a value of another function is not
    private static final Pattern LIGHT_READ = Pattern.compile("\\bin i?vec2 UV2;|\\bvec2 UV2 = vertexData\\.UV2;");
    private static final Pattern FOG_COLOR = Pattern.compile("(?<!vec4 )\\bFogColor\\b");
    // haze over a place under the open sky keeps the day's light, whatever the eye itself is under
    private static final String HAZE = """
        float honeyduskOpen(ivec2 light) { return smoothstep(0.15, 0.8, float(light.y) / 240.0); }

        float honeyduskOpen(vec2 light) { return smoothstep(0.15, 0.8, light.y * 255.0 / 240.0); }

        vec3 honeyduskHazed(vec3 at, float open) {
            vec3 haze = HoneyduskFog.rgb * mix(1.0, HoneyduskOpen.x, open);
            float far = length(at);
            // land nearer than the haze begins shows none of it
            if (HoneyduskAir.y + HoneyduskAir.w + HoneyduskOpen.y <= 0.002 || far < HoneyduskFog.w) return haze;
            vec3 look = at / far;
            if (HoneyduskAir.y + HoneyduskAir.w > 0.002) {
                vec4 air = HoneyduskAir * vec4(1.0, open, open, open);
                haze = honeyduskAirlight(haze, look, air);
                haze += (1.0 - haze) * honeyduskHeart(dot(look.xy, vec2(-sin(air.x), cos(air.x))), air);
            }
            if (HoneyduskOpen.y > 0.0) haze = honeyduskNight(haze, look, HoneyduskOpen.y * open, HoneyduskOpen.z * open);
            return haze;
        }

        """;

    private AirShader() {}

    public static String read(String file) {
        try (var input = AirShader.class.getResourceAsStream("/assets/honeydusk/shaders/core/" + file)) {
            if (input == null) throw new IOException("Missing shader " + file);
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    public static String sky(String shader, boolean fragment, boolean places) throws IOException {
        boolean storm = shader.equals(STORM);
        String source = read((storm ? SKY : shader).substring(5) + (fragment ? ".fsh" : ".vsh")).replace("//#storm", storm ? "#define STORM" : "").replace("//#transforms", block("dynamictransforms"))
                .replace("//#projection", block("projection")).replace("//#airlight", read("airlight.glsl"));
        return places ? source : source.replace("#extension GL_ARB_separate_shader_objects : require\n", "").replaceAll("layout\\(location = \\d+\\) ", "");
    }

    // a block of values stands in another order from version to version, so it is taken from the game
    private static String block(String name) throws IOException {
        try (var reader = Minecraft.getInstance().getResourceManager()
                .getResourceOrThrow(Identifier.withDefaultNamespace("shaders/include/" + name + ".glsl")).openAsReader()) {
            return reader.lines().filter(line -> !line.startsWith("#version")).collect(java.util.stream.Collectors.joining("\n"));
        }
    }

    public static String land(String shader, String source) {
        String name = shader.toLowerCase(Locale.ROOT);
        if (Platform.SODIUM || !name.contains("core/terrain") || !source.contains("void main() {")) return source;
        boolean places = source.contains("layout(location = 0)");
        if (name.contains("vertex")) {
            var textured = TEXTURED.matcher(source);
            boolean known = source.contains("HoneyduskAir") || source.contains("globals.glsl");
            if (!known || !source.contains("vec3 pos = ") || !LIGHT_READ.matcher(source).find() || !textured.find()) {
                Honeydusk.LOG.warn("The terrain shader has an unexpected form; the haze takes no light of the sun");
                return source.replace("void main() {", (places ? "layout(location = 7) " : "") + "out vec3 honeyduskHaze;\n\nvoid main() {\n    honeyduskHaze = FogColor.rgb;\n");
            }
            return new StringBuilder(source).insert(textured.end(), "\n    honeyduskHaze = honeyduskHazed(pos, honeyduskOpen(UV2));").toString()
                    .replace("void main() {", (places ? "layout(location = 7) " : "") + "out vec3 honeyduskHaze;\n\n" + read("airlight.glsl") + "\n" + HAZE + "void main() {");
        }
        var coords = COORDS_IN.matcher(source);
        if (!name.contains("fragment") || !coords.find()) return source;
        Honeydusk.LOG.info("Terrain shader {}: haze lit by the sky", shader);
        String hazed = FOG_COLOR.matcher(source).replaceAll("vec4(honeyduskHaze, FogColor.a)");
        return hazed.replace(coords.group(), coords.group() + "\n" + (places ? "layout(location = 7) " : "") + "in vec3 honeyduskHaze;");
    }
}
