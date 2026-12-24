package honeydusk.packs.land;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import honeydusk.packs.iris.shaderpack.materialmap.WorldRenderingSettings;
import honeydusk.packs.iris.vertices.IrisVertexFormats;
import java.util.List;

// how the land's corners lie in memory and what a program has to declare to read them
public final class LandFormat {
    private static volatile boolean marked;

    private LandFormat() {}

    // whether the corners carry the marks that packs read
    public static boolean marked() { return marked; }

    public static VertexFormat corners(VertexFormat plain) { return marked && plain == DefaultVertexFormat.BLOCK ? IrisVertexFormats.TERRAIN : plain; }

    // takes up what the pipeline asks for, true when the land has to be laid out anew
    public static boolean settle() {
        boolean wanted = WorldRenderingSettings.INSTANCE.isLandMarked();
        if (wanted == marked) return false;
        marked = wanted;
        return true;
    }

    // whether many sections go to the card in one draw, each then has its place in a vertex buffer of its own
    public static boolean together() {
        var device = RenderSystem.getDevice().getDeviceInfo();
        return device.limits().maxDrawIndirectDrawCount() > 0 && device.features().nonZeroFirstInstance()
                && !device.hintsAndWorkarounds().multiDrawIndirectHasKnownIssues();
    }

    public static List<VertexFormat> formats(VertexFormat corners) {
        return together() ? List.of(corners, DefaultVertexFormat.CHUNK_DATA_INSTANCED) : List.of(corners);
    }

    // the corners come through the card's own vertex fetch here, so a finished program stays as it is
    public static String unpacked(String source) { return source; }

    public static List<String> uniforms(String prefix) {
        return List.of("layout(std140) uniform " + prefix + "TerrainUniform {\n    mat4 ModelViewMat;\n    ivec2 TextureSize;\n} " + prefix + "terrain;\n");
    }

    public static List<String> places(String prefix) {
        return together() ? List.of("in ivec3 " + prefix + "ChunkPosition;", "in float " + prefix + "ChunkVisibility;")
                : List.of("layout(std140) uniform " + prefix + "ChunkSection {\n    ivec3 " + prefix + "ChunkPosition;\n    float " + prefix + "ChunkVisibility;\n};\n");
    }
}
