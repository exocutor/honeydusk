package honeydusk.shader;

import java.util.Locale;
import honeydusk.Honeydusk;
import honeydusk.HoneyduskOptions;

// the shine of an enchanted thing as a soft sheen of pastel colours drifting over it, in place of the striped picture
public final class Glint {
    private static final String READ = "vec4 color = texture(Sampler0, texCoord0) * ColorModulator;";
    // 26.3 and later draw the shine of items and creatures inside their own shaders
    private static final String READ_WITHIN = "texture(GlintSampler, texCoordGlint)";
    private static final String FINAL = "vec4 calculateFinalColor(";
    private static final String SHEEN = """
        // the picture's own stripes show while the sheen has no strength
        vec4 honeyduskSheen(vec4 stripes, vec2 at) {
            if (HoneyduskStrength.w <= 0.0) return stripes;
            // the game starts its scroll over by whole pictures, so everything here repeats with the picture
            float phase = at.x * 3.0 + at.y;
            // the game's time of day counts the day as one, so this is seconds
            float seconds = GameTime * 1200.0;
            // a small thing spans little of the wave, so the wave travels and leaves a faint shine behind it
            float wave = 0.5 + 0.5 * sin((phase - seconds / 8.0) * 6.2831853);
            float soft = wave * wave * (3.0 - 2.0 * wave);
            float turn = fract(seconds / 6.0 + 0.06 * sin((at.x + at.y) * 6.2831853)) * 3.0;
            vec3 lilac = vec3(0.62, 0.45, 1.0), rose = vec3(1.0, 0.52, 0.82), sky = vec3(0.45, 0.72, 1.0);
            vec3 hue = turn < 1.0 ? mix(lilac, rose, turn) : turn < 2.0 ? mix(rose, sky, turn - 1.0) : mix(sky, lilac, turn - 2.0);
            return vec4(hue * (0.36 + 0.48 * soft) * HoneyduskStrength.w, 1.0);
        }

        """;

    private Glint() {}

    public static String source(String shader, String source) {
        String name = shader.toLowerCase(Locale.ROOT);
        if (!HoneyduskOptions.glintWritten() || !name.contains("fragment")) return source;
        boolean apart = name.contains("core/glint"), within = (name.contains("core/item") || name.contains("core/entity")) && source.contains(READ_WITHIN);
        if (!apart && !within) return source;
        if (apart ? !source.contains(READ) || !source.contains("void main() {") : !source.contains(FINAL)) {
            Honeydusk.LOG.warn("The glint shader has an unexpected form; enchanted things keep their stripes");
            return source;
        }
        Honeydusk.LOG.info("Glint shader {}: soft sheen", shader);
        if (apart) return source.replace(READ, "vec4 color = honeyduskSheen(texture(Sampler0, texCoord0), texCoord0) * ColorModulator;").replace("void main() {", SHEEN + "void main() {");
        return source.replace(READ_WITHIN, "honeyduskSheen(" + READ_WITHIN + ", texCoordGlint)").replaceFirst(java.util.regex.Pattern.quote(FINAL), "#ifdef GLINT\n" + SHEEN + "#endif\n" + FINAL);
    }
}
