package honeydusk.render;

import java.nio.ByteOrder;
import java.util.BitSet;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.LeavesBlock;
import honeydusk.HoneyduskOptions;

public final class FarLeaves {
    private FarLeaves() {}

    public interface Marks {
        BitSet honeydusk$farLeaves(int layer);
        void honeydusk$farLeaves(int layer, BitSet quads);
    }

    public static void mark(SectionPos section, RenderSectionRegion region, SectionCompiler.Results results) {
        if (!HoneyduskOptions.farLeafCulling() || !((Object) results instanceof Marks marks)) return;
        int originX = section.minBlockX(), originY = section.minBlockY(), originZ = section.minBlockZ();
        var pos = new BlockPos.MutableBlockPos();
        for (var entry : results.renderedLayers.entrySet()) {
            if (entry.getKey() == ChunkSectionLayer.TRANSLUCENT) continue;
            var state = entry.getValue().drawState();
            var layout = BlockVertices.of(state.format());
            if (layout == null || state.vertexCount() % 4 != 0) continue;
            var buffer = entry.getValue().vertexBuffer().duplicate().order(ByteOrder.nativeOrder());
            int quads = state.vertexCount() / 4, stride = layout.stride(), base = buffer.position() + layout.position();
            if (buffer.remaining() < quads * 4 * stride) continue;
            BitSet inner = null;
            for (int quad = 0; quad < quads; quad++) {
                int at = base + quad * 4 * stride;
                float x0 = buffer.getFloat(at), y0 = buffer.getFloat(at + 4), z0 = buffer.getFloat(at + 8);
                float x2 = buffer.getFloat(at + 2 * stride), y2 = buffer.getFloat(at + 2 * stride + 4), z2 = buffer.getFloat(at + 2 * stride + 8);
                float x1 = buffer.getFloat(at + stride), y1 = buffer.getFloat(at + stride + 4), z1 = buffer.getFloat(at + stride + 8);
                float x3 = buffer.getFloat(at + 3 * stride), y3 = buffer.getFloat(at + 3 * stride + 4), z3 = buffer.getFloat(at + 3 * stride + 8);
                float nx = (y2 - y0) * (z3 - z1) - (z2 - z0) * (y3 - y1);
                float ny = (z2 - z0) * (x3 - x1) - (x2 - x0) * (z3 - z1);
                float nz = (x2 - x0) * (y3 - y1) - (y2 - y0) * (x3 - x1);
                float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                // a whole block face: one square block in area, facing along an axis
                if (Math.abs(length - 2.0f) > 0.02f) continue;
                nx /= length;
                ny /= length;
                nz /= length;
                if (Math.max(Math.abs(nx), Math.max(Math.abs(ny), Math.abs(nz))) < 0.999f) continue;
                float centerX = (x0 + x2) * 0.5f, centerY = (y0 + y2) * 0.5f, centerZ = (z0 + z2) * 0.5f;
                pos.set(originX + (int) Math.floor(centerX - nx * 0.5f), originY + (int) Math.floor(centerY - ny * 0.5f),
                        originZ + (int) Math.floor(centerZ - nz * 0.5f));
                if (!(region.getBlockState(pos).getBlock() instanceof LeavesBlock)) continue;
                pos.set(originX + (int) Math.floor(centerX + nx * 0.5f), originY + (int) Math.floor(centerY + ny * 0.5f),
                        originZ + (int) Math.floor(centerZ + nz * 0.5f));
                if (!(region.getBlockState(pos).getBlock() instanceof LeavesBlock)) continue;
                if (inner == null) inner = new BitSet(quads);
                inner.set(quad);
            }
            if (inner != null) marks.honeydusk$farLeaves(entry.getKey().ordinal(), inner);
        }
    }
}