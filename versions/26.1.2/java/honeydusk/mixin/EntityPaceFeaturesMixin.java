package honeydusk.mixin;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.EntityPace;

@Mixin(FeatureRenderDispatcher.class)
abstract class EntityPaceFeaturesMixin {
    @Shadow @Final private MultiBufferSource.BufferSource bufferSource;

    @Redirect(require = 1, method = "renderSolidFeatures", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer;"
            + "renderSolid(Lnet/minecraft/client/renderer/SubmitNodeCollection;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;"
            + "Lnet/minecraft/client/renderer/OutlineBufferSource;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;)V"))
    private void honeydusk$draw(ModelFeatureRenderer models, SubmitNodeCollection collection, MultiBufferSource.BufferSource buffers, OutlineBufferSource outlines,
                                MultiBufferSource.BufferSource crumbling) {
        models.renderSolid(collection, buffers, outlines, crumbling);
        EntityPace.draw(collection, buffers);
    }

    @Inject(require = 1, method = "renderSolidFeatures", at = @At("TAIL"))
    private void honeydusk$rest(CallbackInfo info) {
        EntityPace.drawRest(bufferSource);
    }
}
