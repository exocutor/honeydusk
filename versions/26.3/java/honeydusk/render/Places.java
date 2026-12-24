package honeydusk.render;

import net.minecraft.client.renderer.DynamicGpuData.ChunkSectionInfo;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;

// what the shader is told about where a section's faces lie: one record a section, the draws name the vertices themselves
final class Places {
    // whether each layer of a section has its own record, or all of them share one
    static final boolean EACH_LAYER = false;

    private Places() {}

    static ChunkSectionInfo of(BlockPos origin, float visibility, ChunkSectionLayer layer, long offset, int faces) {
        return new ChunkSectionInfo(origin.getX(), origin.getY(), origin.getZ(), visibility);
    }

    // the first vertex of a draw that begins at a face of the mesh lying at this offset
    static int vertex(ChunkSectionLayer layer, long offset, int face) {
        return (int) (offset / layer.vertexFormat().getVertexSize()) + face * 4;
    }
}
