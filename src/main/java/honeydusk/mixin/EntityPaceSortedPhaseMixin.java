package honeydusk.mixin;

import net.minecraft.client.renderer.feature.phase.FeatureRenderPhase;
import net.minecraft.client.renderer.feature.phase.TranslucentFeatureRenderPhase;
import net.minecraft.client.renderer.feature.submit.TranslucentSubmit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.EntityPace;

@Mixin(TranslucentFeatureRenderPhase.class)
abstract class EntityPaceSortedPhaseMixin {
    @Inject(require = 1, method = "submit(Lnet/minecraft/client/renderer/feature/submit/TranslucentSubmit;)V", at = @At("HEAD"))
    private void honeydusk$note(TranslucentSubmit node, CallbackInfo info) {
        EntityPace.note((FeatureRenderPhase<?>) (Object) this, node);
    }
}