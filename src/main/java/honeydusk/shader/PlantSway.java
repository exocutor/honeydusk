package honeydusk.shader;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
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
import honeydusk.render.BlockVertices;

public final class PlantSway {
    // alpha of a vertex that sways in full
    private static final int SWAYING = 215;

    private PlantSway() {}

    public static void mark(SectionPos section, RenderSectionRegion region, SectionCompiler.Results results) {
        if (!HoneyduskOptions.wavingPlants() || results == null) return;
        int originX = section.minBlockX(), originY = section.minBlockY(), originZ = section.minBlockZ();
        for (var entry : results.renderedLayers.entrySet()) {
            if (entry.getKey() == ChunkSectionLayer.TRANSLUCENT) continue;
            var mesh = entry.getValue();
            var state = mesh.drawState();
            var layout = BlockVertices.of(state.format());
            if (layout == null || layout.color() < 0 || state.vertexCount() % 4 != 0) continue;
            mark(region, originX, originY, originZ, mesh.vertexBuffer(), layout.stride(), layout.position(), layout.color() + 3, state.vertexCount() / 4);
        }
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

    private static void mark(RenderSectionRegion region, int originX, int originY, int originZ, ByteBuffer source, int stride, int position,
                             int alpha, int quads) {
        var pos = new BlockPos.MutableBlockPos();
        var buffer = source.duplicate().order(ByteOrder.nativeOrder());
        int base = buffer.position();
        if (buffer.remaining() < quads * 4 * stride) return;
        LongOpenHashSet tops = null;
        boolean[] plant = new boolean[quads];
        for (int quad = 0; quad < quads; quad++) {
            int first = base + quad * 4 * stride + position;
            if (!plant(buffer, first, stride)) continue;
            float cx = 0.0f, cy = 0.0f, cz = 0.0f;
            for (int vertex = 0; vertex < 4; vertex++) {
                cx += buffer.getFloat(first + vertex * stride);
                cy += buffer.getFloat(first + vertex * stride + 4);
                cz += buffer.getFloat(first + vertex * stride + 8);
            }
            pos.set(originX + (int) Math.floor(cx * 0.25f), originY + (int) Math.floor(cy * 0.25f), originZ + (int) Math.floor(cz * 0.25f));
            if (!grows(region.getBlockState(pos))) continue;
            plant[quad] = true;
            if (tops == null) tops = new LongOpenHashSet();
            float top = top(buffer, first, stride);
            for (int vertex = 0; vertex < 4; vertex++) {
                int at = first + vertex * stride;
                if (buffer.getFloat(at + 4) >= top - 0.01f) tops.add(place(buffer, at));
            }
        }
        if (tops == null) return;
        for (int quad = 0; quad < quads; quad++) {
            if (!plant[quad]) continue;
            int first = base + quad * 4 * stride + position;
            float top = top(buffer, first, stride);
            boolean stacked = false;
            for (int vertex = 0; vertex < 4; vertex++) {
                int at = first + vertex * stride;
                stacked |= buffer.getFloat(at + 4) < top - 0.01f && tops.contains(place(buffer, at));
            }
            for (int vertex = 0; vertex < 4; vertex++) {
                int at = first + vertex * stride;
                int colour = at - position + alpha;
                if ((buffer.get(colour) & 255) != 255) continue;
                if (stacked || buffer.getFloat(at + 4) >= top - 0.01f) buffer.put(colour, (byte) SWAYING);
            }
        }
    }

    private static boolean plant(ByteBuffer buffer, int at, int stride) {
        float ax = buffer.getFloat(at + 2 * stride) - buffer.getFloat(at);
        float ay = buffer.getFloat(at + 2 * stride + 4) - buffer.getFloat(at + 4);
        float az = buffer.getFloat(at + 2 * stride + 8) - buffer.getFloat(at + 8);
        float bx = buffer.getFloat(at + 3 * stride) - buffer.getFloat(at + stride);
        float by = buffer.getFloat(at + 3 * stride + 4) - buffer.getFloat(at + stride + 4);
        float bz = buffer.getFloat(at + 3 * stride + 8) - buffer.getFloat(at + stride + 8);
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        float length = nx * nx + ny * ny + nz * nz;
        if (!(length > 1.0e-8f) || ny * ny > 0.01f * length || Math.abs(nx * nx - nz * nz) > 0.2f * length) return false;
        float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
        for (int vertex = 0; vertex < 4; vertex++) {
            float y = buffer.getFloat(at + vertex * stride + 4);
            low = Math.min(low, y);
            high = Math.max(high, y);
        }
        return high - low >= 0.33f;
    }

    private static float top(ByteBuffer buffer, int at, int stride) {
        float high = -Float.MAX_VALUE;
        for (int vertex = 0; vertex < 4; vertex++) high = Math.max(high, buffer.getFloat(at + vertex * stride + 4));
        return high;
    }

    private static long place(ByteBuffer buffer, int at) {
        long x = Math.round(buffer.getFloat(at) * 16.0f) + 1024, y = Math.round(buffer.getFloat(at + 4) * 16.0f) + 1024;
        long z = Math.round(buffer.getFloat(at + 8) * 16.0f) + 1024;
        return x << 40 | y << 20 | z;
    }
}