package honeydusk.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.Workers;

@Mixin(targets = "net.minecraft.util.Util$2")
abstract class WorkerMixin {
    @Inject(require = 0, method = "onStart", at = @At("HEAD"))
    private void honeydusk$stepBack(CallbackInfo info) { Workers.stepBack(); }
}
