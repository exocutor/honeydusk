package honeydusk.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.EntityPace;

@Mixin(targets = "net.minecraft.client.renderer.feature.FeatureRenderDispatcher$PreparedFrame")
abstract class EntityPaceDrawMixin {
    @Inject(require = 1, method = "executeSolid", at = @At("TAIL"))
    private void honeydusk$draw(CallbackInfo info) {
        EntityPace.draw(null);
    }
}
