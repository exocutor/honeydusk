package honeydusk.packs.land;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import honeydusk.packs.iris.shaderpack.materialmap.WorldRenderingSettings;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// how the land's faces lie in memory and how a program reads its corners from them: a face is one record that names its shape,
// the shapes lie behind the faces, and the bytes the game leaves free hold what packs ask about the block
public final class LandFormat {
    // the free bytes of a face: the block's number in the pack and what it is, then its place in the section and its light
    static final long BLOCK = 24L, PLACE = 28L;
    // in the second word: whether the soft shade of the corners goes to the pack apart from the light
    static final int APART = 1 << 16;

    private static final Pattern CORNER = Pattern.compile("(?:layout\\s*\\([^)]*\\)\\s*)?\\bin\\s+(?:(?:highp|mediump|lowp|smooth)\\s+)*(\\w+)\\s+(\\w+)\\s*;");
    private static final Pattern HEADER = Pattern.compile("\\A(?:\\s*#[^\\n]*\\n)*");
    // what the corner's values are called, each with its widest form
    private static final Map<String, String> VALUES = Map.ofEntries(Map.entry("Position", "vec4(position, 1.0)"), Map.entry("Color", "colour"),
            Map.entry("UV0", "vec4(texture, 0.0, 1.0)"), Map.entry("UV2", "vec4(light, 0.0, 0.0)"), Map.entry("Normal", "vec4(normal, 0.0)"),
            Map.entry("Entity", "vec4(block, 0.0, 0.0)"), Map.entry("mc_Entity", "vec4(block, 0.0, 0.0)"),
            Map.entry("mc_midTexCoord", "vec4(middle, 0.0, 1.0)"), Map.entry("at_tangent", "tangent"), Map.entry("at_midBlock", "around"));

    private static volatile boolean marked;

    private LandFormat() {}

    // whether the faces carry the marks that packs read
    public static boolean marked() { return marked; }

    // takes up what the pipeline asks for
    public static void settle() { marked = WorldRenderingSettings.INSTANCE.isLandMarked(); }

    // whether many sections go to the card in one draw, each then has its place in a vertex buffer of its own
    public static boolean together() {
        var device = RenderSystem.getDevice().getDeviceInfo();
        return device.limits().maxDrawIndirectDrawCount() > 0 && device.features().nonZeroFirstInstance()
                && !device.hintsAndWorkarounds().multiDrawIndirectHasKnownIssues();
    }

    public static List<VertexFormat> formats(VertexFormat corners) { return together() ? List.of(DefaultVertexFormat.CHUNK_DATA_INSTANCED) : List.of(); }

    public static List<String> uniforms(String prefix) {
        return List.of("layout(std140) uniform " + prefix + "TerrainUniform {\n    mat4 ModelViewMat;\n    ivec2 TextureSize;\n} " + prefix + "terrain;\n");
    }

    public static List<String> places(String prefix) {
        return together()
                ? List.of("in ivec3 " + prefix + "ChunkPosition;", "in float " + prefix + "ChunkVisibility;", "in ivec2 " + prefix + "BufferStartOffsets;")
                : List.of("layout(std140) uniform " + prefix + "ChunkSection {\n    ivec3 " + prefix + "ChunkPosition;\n    float " + prefix
                        + "ChunkVisibility;\n    ivec2 " + prefix + "BufferStartOffsets;\n};\n");
    }

    // turns the corner values a finished program takes from the card's vertex fetch into ones it reads from the faces itself
    public static String unpacked(String source) {
        var given = new StringBuilder();
        var rest = new StringBuilder();
        Matcher corner = CORNER.matcher(source);
        while (corner.find()) {
            String type = corner.group(1), name = corner.group(2);
            String plain = name.startsWith("iris_") ? name.substring(5) : name.startsWith("va") ? name.substring(2) : name;
            String value = VALUES.get(plain);
            if (value == null) continue;
            corner.appendReplacement(rest, type + " " + name + ";");
            given.append("    ").append(name).append(" = ").append(type).append('(').append(value).append(");\n");
        }
        corner.appendTail(rest);
        if (given.isEmpty()) return source;
        String offsets = source.contains("iris_BufferStartOffsets") ? "iris_BufferStartOffsets" : "BufferStartOffsets";
        var header = HEADER.matcher(rest);
        int top = header.find() ? header.end() : 0;
        // the first thing to run, since other values of the program are worked out from these before its main function begins
        rest.insert(top, "bool packs_corner();\nbool packs_read = packs_corner();\n");
        return rest.append(READER.replace("OFFSETS", offsets).replace("GIVEN", given)).toString();
    }

    private static final String READER = """

            uniform usamplerBuffer TerrainVertexBuffer;

            vec3 packs_point(int shape, int corner, out vec2 texture) {
                vec4 first = uintBitsToFloat(texelFetch(TerrainVertexBuffer, shape + corner * 2));
                texture = vec2(first.w, uintBitsToFloat(texelFetch(TerrainVertexBuffer, shape + corner * 2 + 1).x));
                return first.xyz;
            }

            bool packs_corner() {
                int corner = gl_VertexID & 3, at = OFFSETS.x + (gl_VertexID >> 2) * 2;
                uvec4 first = texelFetch(TerrainVertexBuffer, at), second = texelFetch(TerrainVertexBuffer, at + 1);
                int shape = OFFSETS.y + int(second.y) * 8;
                vec2 uv0, uv1, uv2, uv3;
                vec3 point0 = packs_point(shape, 0, uv0), point1 = packs_point(shape, 1, uv1);
                vec3 point2 = packs_point(shape, 2, uv2), point3 = packs_point(shape, 3, uv3);

                vec3 place = vec3(ivec3(first.x & 255u, first.x >> 8u & 255u, first.x >> 16u & 255u) - 7) / 15.0;
                vec3 position = place + (corner == 0 ? point0 : corner == 1 ? point1 : corner == 2 ? point2 : point3);
                vec2 texture = corner == 0 ? uv0 : corner == 1 ? uv1 : corner == 2 ? uv2 : uv3;
                vec2 middle = (uv0 + uv1 + uv2 + uv3) * 0.25;

                float shade = float(first.z >> uint(corner * 8) & 255u) / 255.0;
                vec4 colour = vec4(uvec3(first.y >> 8u, first.y >> 16u, first.y >> 24u) & 255u, 255.0) / 255.0;
                colour *= (second.w & 65536u) != 0u ? vec4(1.0, 1.0, 1.0, shade) : vec4(vec3(shade), 1.0);
                uint both = (corner < 2 ? first.w : second.x) >> uint((corner & 1) * 16);
                vec2 light = vec2(both & 255u, both >> 8u & 255u);

                vec3 normal = cross(point2 - point0, point3 - point1);
                normal = dot(normal, normal) > 0.0 ? normalize(normal) : vec3(0.0, 1.0, 0.0);
                vec3 edge1 = point1 - point0, edge2 = point2 - point0;
                vec2 step1 = uv1 - uv0, step2 = uv2 - uv0;
                float turn = step1.x * step2.y - step2.x * step1.y < 0.0 ? -1.0 : 1.0;
                vec3 along = turn * (step2.y * edge1 - step1.y * edge2), across = turn * (step1.x * edge2 - step2.x * edge1);
                along = dot(along, along) > 0.0 ? normalize(along) : vec3(1.0, 0.0, 0.0);
                vec4 tangent = vec4(along, dot(across, cross(along, normal)) < 0.0 ? -1.0 : 1.0);

                ivec2 block = ivec2(int(second.z << 16u) >> 16, int(second.z) >> 16);
                vec3 home = vec3(second.w & 15u, second.w >> 4u & 15u, second.w >> 8u & 15u);
                vec4 around = vec4(clamp((home + 0.5 - position) * 64.0, -128.0, 127.0), float(second.w >> 12u & 15u)) / 127.0;
            GIVEN    return true;
            }
            """;
}
