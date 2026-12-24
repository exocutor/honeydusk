package honeydusk.mixin;

import honeydusk.render.FramePace;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// both the next picture of the window and the showing of a finished one may have to wait for the screen
@Mixin(Minecraft.class)
abstract class ScreenWaitMixin {
    @Inject(method = "renderFrame", at = {@At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuSurface;acquireNextTexture()V"),
            @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuSurface;present()V")})
    private void honeydusk$screenAsked(boolean advance, CallbackInfo info) { FramePace.screenAsked(); }

    @Inject(method = "renderFrame", at = {@At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuSurface;acquireNextTexture()V", shift = At.Shift.AFTER),
            @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuSurface;present()V", shift = At.Shift.AFTER)})
    private void honeydusk$screenReady(boolean advance, CallbackInfo info) { FramePace.screenReady(); }
}
