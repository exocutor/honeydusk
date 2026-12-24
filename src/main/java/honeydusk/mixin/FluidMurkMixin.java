package honeydusk.mixin;

import honeydusk.HoneyduskOptions;
import honeydusk.render.FluidFaces;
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
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FluidRenderer.class)
abstract class FluidMurkMixin {
    private static final Identifier WHITE = Identifier.withDefaultNamespace("block/snow");
    private static final float DEPTH = 0.3f;

    @Inject(method = "tesselate", at = @At("TAIL"))
    private void honeydusk$murk(BlockAndTintGetter level, BlockPos pos, FluidRenderer.Output output, BlockState state, FluidState fluid, CallbackInfo info) {
        if (!HoneyduskOptions.waterMurk() || !fluid.isSource() || !fluid.is(FluidTags.WATER)) return;
        var over = level.getBlockState(pos.above());
        if (!over.getFluidState().isEmpty() || over.isSolidRender()) return;
        int murk = WaterMurk.at(pos), thick = murk >>> 24;
        if (thick < 10) return;
        // every twentieth alpha down from 255 is a mark that sets a face moving, so the murk keeps two steps away from each
        int alpha = Math.min(235, thick * 9 / 8), past = (256 - alpha) % 20;
        if (past < 3) alpha -= 3 - past;
        int color = alpha << 24 | murk & 0xFFFFFF;
        var sprite = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(WHITE);
        float u = sprite.getU(0.5f), v = sprite.getV(0.5f);
        int light = LightCoordsUtil.getLightCoords(level, pos.above());
        FluidFaces.level(output, ChunkSectionLayer.TRANSLUCENT, pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, 0.0f, 0.0f, 1.0f, 1.0f,
                fluid.getOwnHeight() - DEPTH, color, u, v, light);
    }
}
