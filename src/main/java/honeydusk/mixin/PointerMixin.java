package honeydusk.mixin;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.platform.cursor.CursorType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.gui.Pointers;

@Mixin(GuiGraphicsExtractor.class)
abstract class PointerMixin {
    @Inject(require = 0, method = "applyCursor", at = @At("HEAD"))
    private void honeydusk$trail(Window window, CallbackInfo info) {
        Pointers.trail((GuiGraphicsExtractor) (Object) this);
    }

    @Redirect(require = 0, method = "applyCursor", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/Window;selectCursor(Lcom/mojang/blaze3d/platform/cursor/CursorType;)V"))
    private void honeydusk$themed(Window window, CursorType asked) {
        window.selectCursor(Pointers.themed(asked));
    }
}
