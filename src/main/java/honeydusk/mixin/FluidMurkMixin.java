package honeydusk.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import honeydusk.HoneyduskOptions;
import honeydusk.visuals.WaterMurk;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;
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
abstract class FluidMurkMixin {
    private static final Identifier WHITE = Identifier.withDefaultNamespace("block/snow");
    private static final float DEPTH = 0.3f;

    @Shadow
    private void vertex(VertexConsumer builder, float x, float y, float z, int color, float u, float v, int light) {
        throw new AssertionError();
    }

    @Inject(method = "tesselate", at = @At("TAIL"))
    private void honeydusk$murk(BlockAndTintGetter level, BlockPos pos, FluidRenderer.Output output, BlockState state, FluidState fluid, CallbackInfo info) {
        if (!HoneyduskOptions.waterMurk() || !fluid.isSource() || !fluid.is(FluidTags.WATER)) return;
        var over = level.getBlockState(pos.above());
        if (!over.getFluidState().isEmpty() || over.isSolidRender()) return;
        int murk = WaterMurk.at(pos), thick = murk >>> 24;
        if (thick < 10) return;
        int color = Math.min(235, thick * 9 / 8) << 24 | murk & 0xFFFFFF;
        var builder = output.getBuilder(ChunkSectionLayer.TRANSLUCENT);
        var sprite = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(WHITE);
        float u = sprite.getU(0.5f), v = sprite.getV(0.5f);
        int light = LightCoordsUtil.getLightCoords(level, pos.above());
        float x = pos.getX() & 15, z = pos.getZ() & 15, y = (pos.getY() & 15) + fluid.getOwnHeight() - DEPTH;
        vertex(builder, x, y, z, color, u, v, light);
        vertex(builder, x, y, z + 1.0f, color, u, v, light);
        vertex(builder, x + 1.0f, y, z + 1.0f, color, u, v, light);
        vertex(builder, x + 1.0f, y, z, color, u, v, light);
    }
}
