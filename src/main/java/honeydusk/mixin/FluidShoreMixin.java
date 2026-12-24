package honeydusk.mixin;

import honeydusk.HoneyduskOptions;
import honeydusk.render.FluidFaces;
import honeydusk.shader.WindMarks;
import honeydusk.visuals.WaterMurk;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FluidRenderer.class)
abstract class FluidShoreMixin {
    private static final Identifier WHITE = Identifier.withDefaultNamespace("block/snow");
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private static final float PIXEL = 1.0f / 16.0f;
    // an edge is drawn in this many stretches, each with its own width
    private static final int STRETCHES = 4;

    // white on clear water, on a marsh the pale green of what floats in it
    private static int honeydusk$foam(int murk) {
        float share = HoneyduskOptions.waterMurk() ? Math.clamp(((murk >>> 24) - 48) / 110.0f, 0.0f, 1.0f) * 0.8f : 0.0f;
        int color = 0;
        for (int shift = 16; shift >= 0; shift -= 8) color |= Math.round(255.0f + ((murk >> shift & 255) * 0.9f + 62.0f - 255.0f) * share) << shift;
        return color;
    }

    // the mark by which the shader of the land knows the foam
    private static int honeydusk$alpha() {
        return !HoneyduskOptions.motionWritten() ? 255 : HoneyduskOptions.wavingWater() ? WindMarks.FOAM : WindMarks.STILL_FOAM;
    }

    @Inject(method = "tesselate", at = @At("TAIL"))
    private void honeydusk$shore(BlockAndTintGetter level, BlockPos pos, FluidRenderer.Output output, BlockState state, FluidState fluid, CallbackInfo info) {
        if (!HoneyduskOptions.shoreLines() || !fluid.isSource()) return;
        var over = level.getBlockState(pos.above());
        if (!over.getFluidState().isEmpty() || over.isSolidRender()) return;
        boolean lava = fluid.is(FluidTags.LAVA);
        boolean ready = false;
        float u = 0.0f, v = 0.0f;
        int light = 0, color = lava ? 0xFFFFF2D6 : honeydusk$alpha() << 24 | 0xFFFFFF;
        float height = fluid.getOwnHeight() + 0.01f;
        for (var side : SIDES) {
            var bank = level.getBlockState(pos.relative(side));
            if (!bank.getFluidState().isEmpty() || !bank.isSolidRender()) continue;
            if (!ready) {
                ready = true;
                var sprite = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(WHITE);
                u = sprite.getU(0.5f);
                v = sprite.getV(0.5f);
                if (!lava) color = color & 0xFF000000 | honeydusk$foam(WaterMurk.at(pos));
                light = lava ? LightCoordsUtil.FULL_BRIGHT : LightCoordsUtil.getLightCoords(level, pos.above());
            }
            for (int stretch = 0; stretch < STRETCHES; stretch++) {
                long mixed = (pos.getX() * 73856093L ^ pos.getZ() * 19349663L ^ pos.getY() * 83492791L ^ side.ordinal() * 1640531513L ^ stretch * 2654435761L) * 0x9E3779B97F4A7C15L;
                // mostly two pixels wide, here and there one or three
                int pick = (int) ((mixed >>> 40) & 3L);
                float wide = PIXEL * (pick == 0 ? 1 : pick == 3 ? 3 : 2);
                float from = stretch / (float) STRETCHES, to = (stretch + 1) / (float) STRETCHES;
                float x0, x1, z0, z1;
                if (side == Direction.NORTH) {
                    x0 = from; x1 = to; z0 = 0.0f; z1 = wide;
                } else if (side == Direction.SOUTH) {
                    x0 = from; x1 = to; z0 = 1.0f - wide; z1 = 1.0f;
                } else if (side == Direction.WEST) {
                    x0 = 0.0f; x1 = wide; z0 = from; z1 = to;
                } else {
                    x0 = 1.0f - wide; x1 = 1.0f; z0 = from; z1 = to;
                }
                FluidFaces.level(output, ChunkSectionLayer.SOLID, pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, x0, z0, x1, z1, height, color, u, v, light);
            }
        }
    }
}
