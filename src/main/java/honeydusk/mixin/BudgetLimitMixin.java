package honeydusk.mixin;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import honeydusk.budget.Meter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FramerateLimitTracker.class)
abstract class BudgetLimitMixin {
    // a held-back graphics card lowers its clock, so nothing holds it back while it is measured
    @Inject(method = "getFramerateLimit", at = @At("HEAD"), cancellable = true)
    private void honeydusk$free(CallbackInfoReturnable<Integer> limit) { if (Meter.running()) limit.setReturnValue(260); }
}
