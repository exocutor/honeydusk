package honeydusk.mixin;

import honeydusk.visuals.Zoom;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class ZoomMouseMixin {
    @Shadow private double accumulatedDX;
    @Shadow private double accumulatedDY;

    @Inject(method = "turnPlayer", at = @At("HEAD"))
    private void honeydusk$slow(double movementTime, CallbackInfo info) {
        if (!Zoom.on()) return;
        accumulatedDX *= Zoom.turning();
        accumulatedDY *= Zoom.turning();
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void honeydusk$wheel(long window, double across, double up, CallbackInfo info) {
        if (!Zoom.on() || up == 0.0 || !honeydusk.HoneyduskOptions.zoomScroll()) return;
        Zoom.wheel(up);
        info.cancel();
    }
}