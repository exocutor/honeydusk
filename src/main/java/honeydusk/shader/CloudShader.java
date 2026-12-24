package honeydusk.shader;

import honeydusk.Honeydusk;
import honeydusk.HoneyduskOptions;
import java.util.Locale;

public final class CloudShader {
    private static final String PLACE = "vec3 pos = (faceVertex * CellSize) + (vec3(cellX, 0, cellZ) * CellSize) + CloudOffset;";
    private static final String PROJECT = "gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);";
    private static final String COLOR = "vertexColor = (useTopColor ? faceColors[1] : faceColors[direction]) * CloudColor;";
    // leaves four bytes of its row free, and the light of the low sun goes there
    private static final String OFFSET = "vec3 CloudOffset;";
    public static final int SUN_AT = 28;
    // stands in the sun's place where the clouds are the game's own
    private static final float PLAIN = -1.0f;
    private static final int FLASH = 1 << 22;
    private static final String STROKE = """
            bool honeyStroke = CellSize.y < 0.0;
                float honeyFade = 1.0;
                if (honeyStroke) {
                    if (direction < 2) {
                        pos = vec3(0.0);
                    } else {
                        float honeyFar = length(pos);
                        // laid flat, the line is made as much wider as the eye sees it narrower
                        float honeyAlong = (direction < 4 ? pos.z : pos.x) / honeyFar;
                        float honeyOut = faceVertex.y * clamp(honeyFar * 0.0032, 0.36, 2.2) / max(0.3, sqrt(1.0 - honeyAlong * honeyAlong));
                        pos.y = CloudOffset.y + (CloudOffset.y > 0.0 ? -honeySag : honeyCell.y);
                        if (direction == 2) pos.z -= honeyOut;
                        else if (direction == 3) pos.z += honeyOut;
                        else if (direction == 4) pos.x -= honeyOut;
                        else pos.x += honeyOut;
                        honeyFade = clamp((640.0 - honeyFar) / 224.0, 0.0, 1.0) * smoothstep(40.0, 96.0, honeyFar);
                    }
                }
                gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);""";
    public static final float REACH = 1024.0f;

    private CloudShader() {}

    // a turn and a strength in one number, eleven bits each, cloudlight.glsl takes them apart: the sun's from -1 for a full moon to 1
    public static float sun(boolean own, float turn, float strength) {
        return own ? packed(turn, Math.round(Math.clamp(strength, -1.0f, 1.0f) * 1023.0f) + 1024) : PLAIN;
    }

    // a flash inside the clouds, by the side of the sky it burns on
    public static float flash(float side, float strength) { return FLASH + packed(side, Math.round(Math.clamp(strength, 0.0f, 1.0f) * 2047.0f)); }

    private static int packed(float turn, int strength) {
        double round = turn / (Math.PI * 2.0);
        return strength * 2048 + ((int) ((round - Math.floor(round)) * 2048.0) & 2047);
    }

    // a cell's size carries where the layer lies on the cloud map, in its fraction
    public static float placed(float size, int cell) { return size + Math.copySign((cell & 255) / 1024.0f, size); }

    public static String source(String shader, String source) {
        String name = shader.toLowerCase(Locale.ROOT);
        if (!HoneyduskOptions.cloudLayersWritten() || !name.contains("clouds") || !name.contains("vertex")) return source;
        if (!source.contains(PLACE) || !source.contains(PROJECT) || !source.contains(COLOR) || !source.contains(OFFSET)) {
            Honeydusk.LOG.warn("The cloud shader has an unexpected form; clouds keep the game's shading and wear no stroke");
            return source;
        }
        return source.replace(PLACE, "vec3 honeyCell = vec3(floor(abs(CellSize.x)), abs(CellSize.y), floor(abs(CellSize.z)));\n    vec3 pos = (faceVertex * honeyCell) + (vec3(cellX, 0, cellZ) * honeyCell) + CloudOffset;"
                + "\n    ivec2 honeyMap = ivec2(fract(abs(CellSize.xz)) * 1024.0 + 0.5);"
                + "\n    float honeyStorm = CellSize.z < 0.0 ? 0.0 : clamp((honeyCell.y - 4.0) / 7.0, 0.0, 1.0), honeyThick = 0.0;"
                + "\n    if (CellSize.y > 0.0 || honeyStorm > 0.0) honeyThick = honeyduskThick(honeyMap + ivec2(cellX, cellZ) + ivec2(faceVertex.xz), CellSize.z < 0.0);"
                // the floors of a deep cloud hang lowest where it is thick
                + "\n    float honeySag = honeyStorm * 5.6 * honeyThick;\n    if (CellSize.z > 0.0) pos.y -= (1.0 - faceVertex.y) * honeySag;")
                .replace(PROJECT, STROKE)
                .replace(OFFSET, OFFSET + "\n    float HoneyduskSun;")
                .replace("void main() {", AirShader.read("cloudlight.glsl") + "void main() {")
                .replace(COLOR, "int honeySide = useTopColor ? 1 : direction;\n    float honeyShade = honeyduskShade(honeySide);\n    vertexColor = vec4(CloudColor.rgb * (1.0 - honeyShade), CloudColor.a);"
                        + "\n    if (honeyStroke) vertexColor = vec4(CloudColor.rgb * mix(vec3(1.0), vec3(0.62, 0.65, 0.7), honeyStorm), CloudColor.a * honeyFade);"
                        + "\n    else vertexColor.rgb = honeyduskCloudlight(vertexColor.rgb, pos, honeySide, faceVertex, honeyShade, honeyThick, (dirAndFlags & 8) != 0, honeyStorm, CellSize.z < 0.0);"
                        + "\n    if (CellSize.z < 0.0) vertexDistance *= max(1.0, FogCloudsEnd / " + REACH + ");");
    }
}