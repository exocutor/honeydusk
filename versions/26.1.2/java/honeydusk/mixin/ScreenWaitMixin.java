package honeydusk.mixin;

import honeydusk.render.FramePace;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// the window shows a finished picture, with vertical sync once the screen is ready for it
@Mixin(Minecraft.class)
abstract class ScreenWaitMixin {
    @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;flipFrame(Lcom/mojang/blaze3d/TracyFrameCapture;)V"))
    private void honeydusk$screenAsked(boolean advance, CallbackInfo info) { FramePace.screenAsked(); }

    @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;flipFrame(Lcom/mojang/blaze3d/TracyFrameCapture;)V", shift = At.Shift.AFTER))
    private void honeydusk$screenReady(boolean advance, CallbackInfo info) { FramePace.screenReady(); }
}
