package honeydusk.mixin;

import honeydusk.HoneyduskOptions;
import honeydusk.render.FrameDelay;
import honeydusk.render.WindowLibrary;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class LateMouseMixin {
    // the game's ticks are done, the mouse turns the player next and the frame is drawn with it
    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MouseHandler;handleAccumulatedMovement()V"))
    private void honeydusk$lateMouse(boolean advance, CallbackInfo info) {
        var game = (Minecraft) (Object) this;
        if (advance && HoneyduskOptions.quickResponse() && game.mouseHandler.isMouseGrabbed() && game.gui.screen() == null && game.gui.overlay() == null) {
            WindowLibrary.readInput();
            FrameDelay.read();
        }
        FrameDelay.begins();
    }
}
