package honeydusk.shader;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.VineBlock;
import honeydusk.HoneyduskOptions;
import honeydusk.render.Faces;

public final class WindMarks {
    // alpha of a leaf vertex, a water surface vertex and a hanging lantern vertex, TerrainShader tells the kinds apart by it
    private static final int LEAF = 235, WATER = 195, LANTERN = 175;
    // foam at the shore on moving water and on still water
    public static final int FOAM = 135, STILL_FOAM = 115;

    private WindMarks() {}

    public static void mark(SectionPos section, RenderSectionRegion region, SectionCompiler.Results results) {
        boolean leaves = HoneyduskOptions.wavingLeaves(), water = HoneyduskOptions.wavingWater(), lanterns = HoneyduskOptions.lanternSway();
        if (!leaves && !water && !lanterns || results == null) return;
        int originX = section.minBlockX(), originY = section.minBlockY(), originZ = section.minBlockZ();
        var pos = new BlockPos.MutableBlockPos();
        for (var entry : results.renderedLayers.entrySet()) {
            boolean translucent = entry.getKey() == ChunkSectionLayer.TRANSLUCENT;
            if (translucent ? !water : !leaves && !lanterns) continue;
            var faces = Faces.of(entry.getValue(), entry.getKey());
            if (faces == null) continue;
            for (int quad = 0; quad < faces.count; quad++) {
                float length = faces.measure(quad);
                if (!(length > 1.0e-6f)) continue;
                float nx = faces.normalX / length, ny = faces.normalY / length, nz = faces.normalZ / length;
                float centerX = faces.middleX, centerY = faces.middleY, centerZ = faces.middleZ;
                int mark;
                if (translucent) {
                    // a water surface: a level face whose block, just under it, holds a fluid
                    if (Math.abs(ny) < 0.9f) continue;
                    pos.set(originX + (int) Math.floor(centerX), originY + (int) Math.floor(centerY - 0.05f), originZ + (int) Math.floor(centerZ));
                    if (region.getFluidState(pos).isEmpty()) continue;
                    mark = WATER;
                } else if (lanterns && isHanging(region, pos.set(originX + (int) Math.floor(centerX - nx * 0.02f), originY + (int) Math.floor(centerY - ny * 0.02f),
                        originZ + (int) Math.floor(centerZ - nz * 0.02f)))) {
                    // looked for behind the face, the ground right under a lantern belongs to the ground
                    mark = LANTERN;
                } else {
                    if (!leaves) continue;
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
                faces.mark(quad, mark);
            }
        }
    }

    private static boolean isHanging(RenderSectionRegion region, BlockPos pos) {
        var state = region.getBlockState(pos);
        return state.getBlock() instanceof LanternBlock && state.getValue(LanternBlock.HANGING);
    }
}
