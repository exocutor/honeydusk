package honeydusk.mixin;

import honeydusk.HoneyduskOptions;
import honeydusk.render.FrameDelay;
import honeydusk.render.WindowLibrary;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class LateMouseMixin {
    @Shadow @Final private com.mojang.blaze3d.platform.SDLEventHandler sdlEventHandler;

    // the camera is set next, and what the player looks at is found with it
    @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;update(Lnet/minecraft/client/DeltaTracker;)V"))
    private void honeydusk$lateMouse(boolean advance, CallbackInfo info) {
        FrameDelay.begins();
        var game = (Minecraft) (Object) this;
        if (!advance || !HoneyduskOptions.quickResponse() || !game.mouseHandler.isMouseGrabbed() || game.gui.screen() != null || game.gui.overlay() != null) return;
        if (WindowLibrary.readMouse((MouseEventInvoker) sdlEventHandler)) game.mouseHandler.handleAccumulatedMovement();
        FrameDelay.read();
    }
}
