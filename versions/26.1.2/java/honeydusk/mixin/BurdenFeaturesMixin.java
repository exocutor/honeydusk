package honeydusk.mixin;

import honeydusk.burden.Ledger;
import honeydusk.burden.Written;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FeatureRenderDispatcher.class)
abstract class BurdenFeaturesMixin {
    // what they write is drawn right after them, when the buffers are drawn out
    @Inject(require = 0, method = {"renderSolidFeatures", "renderTranslucentFeatures", "renderTranslucentParticles"}, at = @At("HEAD"))
    private void honeydusk$begins(CallbackInfo info) { if (Ledger.on) Ledger.things(null); }

    // from one kind of nodes to the next nobody is at work
    @Inject(require = 0, method = {"renderSolidFeatures", "renderTranslucentFeatures"}, at = @At("INVOKE"))
    private void honeydusk$between(CallbackInfo info) { if (Ledger.fine) Ledger.turn(Ledger.SHARED); }

    @Inject(require = 0, method = {"renderSolidFeatures", "renderTranslucentFeatures"}, at = @At("RETURN"))
    private void honeydusk$written(CallbackInfo info) {
        if (!Ledger.on) return;
        Ledger.turn(Ledger.fine ? Ledger.SHARED : Ledger.THINGS);
        Written.whole();
    }

    @Inject(require = 0, method = "renderTranslucentParticles", at = @At("RETURN"))
    private void honeydusk$ends(CallbackInfo info) { if (Ledger.on) Ledger.thingsDone(null); }
}
