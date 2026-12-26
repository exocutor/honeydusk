package honeydusk.mixin;

import honeydusk.burden.Ledger;
import net.minecraft.client.renderer.feature.phase.SimpleFeatureRenderPhase;
import net.minecraft.client.renderer.feature.submit.SubmitNode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SimpleFeatureRenderPhase.class)
abstract class BurdenPhaseMixin {
    @Inject(require = 0, method = "submit(Lnet/minecraft/client/renderer/feature/submit/SubmitNode;)V", at = @At("HEAD"))
    private void honeydusk$note(SubmitNode node, CallbackInfo info) { if (Ledger.fine) Ledger.note(node); }
}
