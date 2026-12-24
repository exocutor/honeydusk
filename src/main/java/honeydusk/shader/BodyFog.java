package honeydusk.shader;

import java.util.Locale;
import java.util.regex.Pattern;

// a kept pose is laid out from a point near the camera, so its distance in the fog takes in the way from there to the camera
public final class BodyFog {
    private static final Pattern DISTANCE = Pattern.compile("(fog_(?:spherical|cylindrical)_distance)\\(Position\\)");
    private static final String[] BODIES = {"core/entity", "core/item", "core/text", "core/glint", "core/rendertype_entity_shadow", "core/rendertype_end_portal"};

    private BodyFog() {}

    public static String source(String shader, String source) {
        String name = shader.toLowerCase(Locale.ROOT);
        if (!name.contains("vertex") || !source.contains("ModelViewMat")) return source;
        for (String body : BODIES) {
            if (name.contains(body)) return DISTANCE.matcher(source).replaceAll("$1(Position + ModelViewMat[3].xyz * mat3(ModelViewMat))");
        }
        return source;
    }
}
