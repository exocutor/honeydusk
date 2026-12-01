package honeydusk.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import honeydusk.HoneyduskOptions;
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
import org.spongepowered.asm.mixin.Shadow;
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

    @Shadow
    private void vertex(VertexConsumer builder, float x, float y, float z, int color, float u, float v, int light) {
        throw new AssertionError();
    }

    @Inject(method = "tesselate", at = @At("TAIL"))
    private void honeydusk$shore(BlockAndTintGetter level, BlockPos pos, FluidRenderer.Output output, BlockState state, FluidState fluid, CallbackInfo info) {
        if (!HoneyduskOptions.shoreLines() || !fluid.isSource()) return;
        var over = level.getBlockState(pos.above());
        if (!over.getFluidState().isEmpty() || over.isSolidRender()) return;
        boolean lava = fluid.is(FluidTags.LAVA);
        VertexConsumer builder = null;
        float u = 0.0f, v = 0.0f;
        int light = 0, color = lava ? 0xFFFFF2D6 : HoneyduskOptions.wavingWater() ? 0xC3FFFFFF : 0xFFFFFFFF;
        float x = pos.getX() & 15, z = pos.getZ() & 15, y = (pos.getY() & 15) + fluid.getOwnHeight() + 0.01f;
        for (var side : SIDES) {
            var bank = level.getBlockState(pos.relative(side));
            if (!bank.getFluidState().isEmpty() || !bank.isSolidRender()) continue;
            if (builder == null) {
                builder = output.getBuilder(ChunkSectionLayer.SOLID);
                var sprite = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(WHITE);
                u = sprite.getU(0.5f);
                v = sprite.getV(0.5f);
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
                    x0 = x + from; x1 = x + to; z0 = z; z1 = z + wide;
                } else if (side == Direction.SOUTH) {
                    x0 = x + from; x1 = x + to; z0 = z + 1.0f - wide; z1 = z + 1.0f;
                } else if (side == Direction.WEST) {
                    x0 = x; x1 = x + wide; z0 = z + from; z1 = z + to;
                } else {
                    x0 = x + 1.0f - wide; x1 = x + 1.0f; z0 = z + from; z1 = z + to;
                }
                vertex(builder, x0, y, z0, color, u, v, light);
                vertex(builder, x0, y, z1, color, u, v, light);
                vertex(builder, x1, y, z1, color, u, v, light);
                vertex(builder, x1, y, z0, color, u, v, light);
            }
        }
    }
}
