package honeydusk.render;

import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.DynamicGpuData.ChunkSectionInfo;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;

// what the shader is told about where a section's faces lie: every layer of a section has a record of its own that names its place in the buffer
final class Places {
    // whether each layer of a section has its own record, or all of them share one
    static final boolean EACH_LAYER = true;
    private static final int TEXEL = BindGroupLayouts.TERRAIN_VERTEX_TEXEL_FORMAT.blockSize();

    private Places() {}

    static ChunkSectionInfo of(BlockPos origin, float visibility, ChunkSectionLayer layer, long offset, int faces) {
        return new ChunkSectionInfo(origin.getX(), origin.getY(), origin.getZ(), visibility, (int) (offset / TEXEL),
                (int) ((offset + (long) faces * layer.vertexBufferFaceSize()) / TEXEL));
    }

    // the first vertex of a draw that begins at a face of the mesh lying at this offset
    static int vertex(ChunkSectionLayer layer, long offset, int face) { return face * 4; }
}
