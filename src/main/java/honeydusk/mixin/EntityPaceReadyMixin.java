package honeydusk.mixin;

import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.render.EntityPace;

@Mixin(FeatureRenderDispatcher.class)
abstract class EntityPaceReadyMixin {
    @Inject(require = 1, method = "prepareFrame", at = @At("RETURN"))
    private void honeydusk$ready(SubmitNodeStorage storage, CallbackInfoReturnable<FeatureRenderDispatcher.PreparedFrame> info) {
        EntityPace.ready();
    }
}