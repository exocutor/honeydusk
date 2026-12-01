package honeydusk.mixin;

import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.EntityPace;

@Mixin(ItemFeatureRenderer.class)
abstract class EntityPaceItemMixin {
    @Inject(require = 1, method = "prepareMainSubmit", at = @At("HEAD"), cancellable = true)
    private void honeydusk$write(ItemFeatureRenderer.Submit submit, CallbackInfo info) {
        var share = EntityPace.share(submit);
        if (share == null) return;
        EntityPace.item(submit, share);
        info.cancel();
    }
}