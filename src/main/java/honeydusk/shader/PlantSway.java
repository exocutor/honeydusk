package honeydusk.shader;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import honeydusk.HoneyduskOptions;
import honeydusk.render.Faces;

public final class PlantSway {
    // alpha of a vertex that bows to the wind, and of one that rocks in water or in the still air under the ground
    private static final int SWAYING = 215, ROCKING = 155;

    private PlantSway() {}

    public static void mark(SectionPos section, RenderSectionRegion region, SectionCompiler.Results results) {
        if (!HoneyduskOptions.wavingPlants() || results == null) return;
        int originX = section.minBlockX(), originY = section.minBlockY(), originZ = section.minBlockZ();
        for (var entry : results.renderedLayers.entrySet()) {
            if (entry.getKey() == ChunkSectionLayer.TRANSLUCENT) continue;
            var faces = Faces.of(entry.getValue(), entry.getKey());
            if (faces != null) mark(region, originX, originY, originZ, faces);
        }
    }

    private static boolean sheltered(BlockState state) {
        return state.is(Blocks.KELP) || state.is(Blocks.KELP_PLANT) || state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS) || state.is(Blocks.HANGING_ROOTS)
                || state.is(Blocks.WEEPING_VINES) || state.is(Blocks.WEEPING_VINES_PLANT) || state.is(Blocks.TWISTING_VINES) || state.is(Blocks.TWISTING_VINES_PLANT)
                || state.is(Blocks.CAVE_VINES) || state.is(Blocks.CAVE_VINES_PLANT) || state.is(Blocks.NETHER_SPROUTS) || state.is(Blocks.CRIMSON_ROOTS) || state.is(Blocks.WARPED_ROOTS);
    }

    private static boolean grows(BlockState state) {
        if (state.is(Blocks.COBWEB) || state.is(Blocks.POINTED_DRIPSTONE)) return false;
        return state.is(BlockTags.FLOWERS) || state.getBlock() instanceof SaplingBlock || state.is(BlockTags.CROPS) || state.is(BlockTags.REPLACEABLE_BY_TREES)
                || state.is(BlockTags.SWORD_EFFICIENT) || state.is(Blocks.BROWN_MUSHROOM) || state.is(Blocks.RED_MUSHROOM)
                || state.is(Blocks.DEAD_BUSH) || state.is(Blocks.SUGAR_CANE) || state.is(Blocks.SWEET_BERRY_BUSH)
                || state.is(Blocks.NETHER_SPROUTS) || state.is(Blocks.CRIMSON_ROOTS) || state.is(Blocks.WARPED_ROOTS)
                || state.is(Blocks.CRIMSON_FUNGUS) || state.is(Blocks.WARPED_FUNGUS) || state.is(Blocks.KELP) || state.is(Blocks.KELP_PLANT)
                || state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS) || state.is(Blocks.HANGING_ROOTS)
                || state.is(Blocks.WEEPING_VINES) || state.is(Blocks.WEEPING_VINES_PLANT) || state.is(Blocks.TWISTING_VINES)
                || state.is(Blocks.TWISTING_VINES_PLANT) || state.is(Blocks.CAVE_VINES) || state.is(Blocks.CAVE_VINES_PLANT);
    }

    private static void mark(RenderSectionRegion region, int originX, int originY, int originZ, Faces faces) {
        var pos = new BlockPos.MutableBlockPos();
        LongOpenHashSet tops = null;
        boolean[] upright = new boolean[faces.shapes];
        for (int shape = 0; shape < upright.length; shape++) upright[shape] = upright(faces, shape);
        byte[] plant = new byte[faces.count];
        for (int quad = 0; quad < faces.count; quad++) {
            if (!upright[faces.shapeOf(quad)]) continue;
            faces.measure(quad);
            pos.set(originX + (int) Math.floor(faces.middleX), originY + (int) Math.floor(faces.middleY), originZ + (int) Math.floor(faces.middleZ));
            var state = region.getBlockState(pos);
            if (!grows(state)) continue;
            plant[quad] = (byte) (sheltered(state) ? ROCKING : SWAYING);
            faces.load(quad);
            if (tops == null) tops = new LongOpenHashSet();
            float top = top(faces);
            for (int corner = 0; corner < 4; corner++) if (faces.y[corner] >= top - 0.01f) tops.add(place(faces, corner));
        }
        if (tops == null) return;
        for (int quad = 0; quad < faces.count; quad++) {
            if (plant[quad] == 0) continue;
            faces.load(quad);
            float top = top(faces);
            boolean stacked = false;
            int upper = 0;
            for (int corner = 0; corner < 4; corner++) {
                if (faces.y[corner] >= top - 0.01f) upper |= 1 << corner;
                else stacked |= tops.contains(place(faces, corner));
            }
            faces.mark(quad, plant[quad] & 255, stacked ? 15 : upper);
        }
    }

    // the shape of a leaf of a plant: it stands up, turned an eighth from the block's sides
    private static boolean upright(Faces faces, int shape) {
        float length = faces.measureShape(shape);
        float nx = faces.normalX, ny = faces.normalY, nz = faces.normalZ;
        length *= length;
        if (!(length > 1.0e-8f) || ny * ny > 0.01f * length || Math.abs(nx * nx - nz * nz) > 0.2f * length) return false;
        float low = Math.min(Math.min(faces.y[0], faces.y[1]), Math.min(faces.y[2], faces.y[3]));
        return top(faces) - low >= 0.33f;
    }

    private static float top(Faces faces) {
        return Math.max(Math.max(faces.y[0], faces.y[1]), Math.max(faces.y[2], faces.y[3]));
    }

    private static long place(Faces faces, int corner) {
        long x = Math.round(faces.x[corner] * 16.0f) + 1024, y = Math.round(faces.y[corner] * 16.0f) + 1024;
        long z = Math.round(faces.z[corner] * 16.0f) + 1024;
        return x << 40 | y << 20 | z;
    }
}