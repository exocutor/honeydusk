package honeydusk.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.render.SunCast;

@Mixin(ChunkSectionLayer.class)
abstract class LayerPipelineMixin {
    @Inject(method = "pipeline", at = @At("HEAD"), cancellable = true)
    private void honeydusk$cast(CallbackInfoReturnable<RenderPipeline> result) {
        if (SunCast.casting()) result.setReturnValue(SunCast.pipeline((ChunkSectionLayer) (Object) this));
    }
}
