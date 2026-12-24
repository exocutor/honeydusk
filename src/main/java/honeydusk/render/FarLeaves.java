package honeydusk.render;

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
            var faces = Faces.of(entry.getValue(), entry.getKey());
            if (faces == null) continue;
            int quads = faces.count;
            BitSet inner = null;
            for (int quad = 0; quad < quads; quad++) {
                float length = faces.measure(quad);
                // a whole block face: one square block in area, facing along an axis
                if (Math.abs(length - 2.0f) > 0.02f) continue;
                float nx = faces.normalX / length, ny = faces.normalY / length, nz = faces.normalZ / length;
                if (Math.max(Math.abs(nx), Math.max(Math.abs(ny), Math.abs(nz))) < 0.999f) continue;
                float centerX = faces.middleX, centerY = faces.middleY, centerZ = faces.middleZ;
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