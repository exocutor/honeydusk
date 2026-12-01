package honeydusk.shader;

import java.nio.ByteOrder;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.VineBlock;
import honeydusk.HoneyduskOptions;
import honeydusk.render.BlockVertices;

public final class WindMarks {
    // alpha of a leaf vertex and of a water surface vertex, TerrainShader tells the kinds apart by it
    private static final int LEAF = 235, WATER = 195;

    private WindMarks() {}

    public static void mark(SectionPos section, RenderSectionRegion region, SectionCompiler.Results results) {
        boolean leaves = HoneyduskOptions.wavingLeaves(), water = HoneyduskOptions.wavingWater();
        if (!leaves && !water || results == null) return;
        int originX = section.minBlockX(), originY = section.minBlockY(), originZ = section.minBlockZ();
        var pos = new BlockPos.MutableBlockPos();
        for (var entry : results.renderedLayers.entrySet()) {
            boolean translucent = entry.getKey() == ChunkSectionLayer.TRANSLUCENT;
            if (translucent ? !water : !leaves) continue;
            var state = entry.getValue().drawState();
            var layout = BlockVertices.of(state.format());
            if (layout == null || layout.color() < 0 || state.vertexCount() % 4 != 0) continue;
            var buffer = entry.getValue().vertexBuffer().duplicate().order(ByteOrder.nativeOrder());
            int quads = state.vertexCount() / 4, stride = layout.stride(), base = buffer.position();
            if (buffer.remaining() < quads * 4 * stride) continue;
            for (int quad = 0; quad < quads; quad++) {
                int at = base + quad * 4 * stride + layout.position();
                float x0 = buffer.getFloat(at), y0 = buffer.getFloat(at + 4), z0 = buffer.getFloat(at + 8);
                float x1 = buffer.getFloat(at + stride), y1 = buffer.getFloat(at + stride + 4), z1 = buffer.getFloat(at + stride + 8);
                float x2 = buffer.getFloat(at + 2 * stride), y2 = buffer.getFloat(at + 2 * stride + 4), z2 = buffer.getFloat(at + 2 * stride + 8);
                float x3 = buffer.getFloat(at + 3 * stride), y3 = buffer.getFloat(at + 3 * stride + 4), z3 = buffer.getFloat(at + 3 * stride + 8);
                float nx = (y2 - y0) * (z3 - z1) - (z2 - z0) * (y3 - y1);
                float ny = (z2 - z0) * (x3 - x1) - (x2 - x0) * (z3 - z1);
                float nz = (x2 - x0) * (y3 - y1) - (y2 - y0) * (x3 - x1);
                float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                if (!(length > 1.0e-6f)) continue;
                nx /= length;
                ny /= length;
                nz /= length;
                float centerX = (x0 + x1 + x2 + x3) * 0.25f, centerY = (y0 + y1 + y2 + y3) * 0.25f, centerZ = (z0 + z1 + z2 + z3) * 0.25f;
                int mark;
                if (translucent) {
                    // a water surface: a level face whose block, just under it, holds a fluid
                    if (Math.abs(ny) < 0.9f) continue;
                    pos.set(originX + (int) Math.floor(centerX), originY + (int) Math.floor(centerY - 0.05f), originZ + (int) Math.floor(centerZ));
                    if (region.getFluidState(pos).isEmpty()) continue;
                    mark = WATER;
                } else {
                    // a leaf face: a face along an axis whose block, just behind it, is leaves
                    if (Math.max(Math.abs(nx), Math.max(Math.abs(ny), Math.abs(nz))) < 0.999f) continue;
                    pos.set(originX + (int) Math.floor(centerX - nx * 0.5f), originY + (int) Math.floor(centerY - ny * 0.5f),
                            originZ + (int) Math.floor(centerZ - nz * 0.5f));
                    if (!(region.getBlockState(pos).getBlock() instanceof LeavesBlock)) {
                        pos.set(originX + (int) Math.floor(centerX - nx * 0.02f), originY + (int) Math.floor(centerY - ny * 0.02f),
                                originZ + (int) Math.floor(centerZ - nz * 0.02f));
                        if (!(region.getBlockState(pos).getBlock() instanceof VineBlock)) continue;
                    }
                    mark = LEAF;
                }
                for (int vertex = 0; vertex < 4; vertex++) {
                    int alpha = base + (quad * 4 + vertex) * stride + layout.color() + 3;
                    if ((buffer.get(alpha) & 255) == 255) buffer.put(alpha, (byte) mark);
                }
            }
        }
    }
}