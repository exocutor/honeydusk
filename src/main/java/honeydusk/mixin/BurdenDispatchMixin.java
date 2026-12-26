package honeydusk.mixin;

import honeydusk.burden.Ledger;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FeatureRenderDispatcher.class, priority = 1100)
abstract class BurdenDispatchMixin {
    @Inject(require = 0, method = "prepareFrame", at = @At("HEAD"))
    private void honeydusk$prepares(SubmitNodeStorage nodes, CallbackInfoReturnable<FeatureRenderDispatcher.PreparedFrame> info) {
        if (Ledger.on) Ledger.turn(Ledger.fine ? Ledger.SHARED : Ledger.THINGS);
    }

    @Inject(require = 0, method = "prepareFrame", at = @At("RETURN"))
    private void honeydusk$prepared(SubmitNodeStorage nodes, CallbackInfoReturnable<FeatureRenderDispatcher.PreparedFrame> info) { if (Ledger.on) Ledger.turn(Ledger.LAND); }
}
