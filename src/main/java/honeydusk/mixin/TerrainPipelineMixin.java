package honeydusk.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.render.SunCast;

// every pipeline that draws the land has a place for the map of the sun's shadows
@Mixin(RenderPipeline.Builder.class)
abstract class TerrainPipelineMixin {
    @Inject(method = "withFragmentShader(Ljava/lang/String;)Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;", at = @At("HEAD"))
    private void honeydusk$sunMap(String shader, CallbackInfoReturnable<RenderPipeline.Builder> result) {
        if (shader.equals("core/terrain")) SunCast.seat((RenderPipeline.Builder) (Object) this);
    }
}
