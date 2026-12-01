package honeydusk.shader;

import honeydusk.Honeydusk;
import honeydusk.HoneyduskOptions;
import java.util.Locale;

public final class CloudShader {
    private static final String PLACE = "vec3 pos = (faceVertex * CellSize) + (vec3(cellX, 0, cellZ) * CellSize) + CloudOffset;";
    private static final String PROJECT = "gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);";
    private static final String COLOR = "vertexColor = (useTopColor ? faceColors[1] : faceColors[direction]) * CloudColor;";
    private static final String STROKE = """
            bool honeyStroke = CellSize.y < 0.0;
                float honeyFade = 1.0;
                if (honeyStroke) {
                    if (direction < 2) {
                        pos = vec3(0.0);
                    } else {
                        float honeyFar = length(pos);
                        float honeyOut = faceVertex.y * clamp(honeyFar * 0.0032, 0.36, 2.2);
                        pos.y = CloudOffset.y + (CloudOffset.y > 0.0 ? 0.0 : honeyCell.y);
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

    public static String source(String shader, String source) {
        String name = shader.toLowerCase(Locale.ROOT);
        if (!HoneyduskOptions.cloudLayers() || !name.contains("clouds") || !name.contains("vertex")) return source;
        if (!source.contains(PLACE) || !source.contains(PROJECT) || !source.contains(COLOR)) {
            Honeydusk.LOG.warn("The cloud shader has an unexpected form; clouds keep the game's shading and wear no stroke");
            return source;
        }
        return source.replace("vec4(0.7, 0.7, 0.7, 1.0)", "vec4(0.82, 0.88, 0.98, 1.0)")
                .replace("vec4(0.8, 0.8, 0.8, 1.0)", "vec4(0.84, 0.89, 0.98, 1.0)")
                .replace("vec4(0.9, 0.9, 0.9, 1.0)", "vec4(0.9, 0.94, 1.0, 1.0)")
                .replace(PLACE, "vec3 honeyCell = abs(CellSize);\n    vec3 pos = (faceVertex * honeyCell) + (vec3(cellX, 0, cellZ) * honeyCell) + CloudOffset;")
                .replace(PROJECT, STROKE)
                .replace(COLOR, COLOR + "\n    if (honeyStroke) vertexColor = vec4(CloudColor.rgb, CloudColor.a * honeyFade);"
                        + "\n    if (CellSize.z < 0.0) vertexDistance *= max(1.0, FogCloudsEnd / " + REACH + ");");
    }
}