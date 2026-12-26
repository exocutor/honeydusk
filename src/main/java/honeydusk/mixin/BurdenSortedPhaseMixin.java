package honeydusk.mixin;

import honeydusk.burden.Ledger;
import net.minecraft.client.renderer.feature.phase.TranslucentFeatureRenderPhase;
import net.minecraft.client.renderer.feature.submit.TranslucentSubmit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TranslucentFeatureRenderPhase.class)
abstract class BurdenSortedPhaseMixin {
    @Inject(require = 0, method = "submit(Lnet/minecraft/client/renderer/feature/submit/TranslucentSubmit;)V", at = @At("HEAD"))
    private void honeydusk$note(TranslucentSubmit node, CallbackInfo info) { if (Ledger.fine) Ledger.note(node); }
}
