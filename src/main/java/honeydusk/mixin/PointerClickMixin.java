package honeydusk.mixin;

import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.gui.Pointers;

@Mixin(MouseHandler.class)
abstract class PointerClickMixin {
    @Inject(require = 0, method = "onButton", at = @At("HEAD"))
    private void honeydusk$pressed(long handle, MouseButtonInfo button, int action, CallbackInfo info) {
        if (action == 1) Pointers.pressed();
    }
}
