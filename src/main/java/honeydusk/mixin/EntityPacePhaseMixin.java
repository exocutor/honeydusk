package honeydusk.mixin;

import net.minecraft.client.renderer.feature.phase.FeatureRenderPhase;
import net.minecraft.client.renderer.feature.phase.SimpleFeatureRenderPhase;
import net.minecraft.client.renderer.feature.submit.SubmitNode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.EntityPace;

@Mixin(SimpleFeatureRenderPhase.class)
abstract class EntityPacePhaseMixin {
    @Inject(require = 1, method = "submit(Lnet/minecraft/client/renderer/feature/submit/SubmitNode;)V", at = @At("HEAD"))
    private void honeydusk$note(SubmitNode node, CallbackInfo info) {
        EntityPace.note((FeatureRenderPhase<?>) (Object) this, node);
    }
}