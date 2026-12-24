package honeydusk.mixin;

import honeydusk.gui.WindowPop;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
abstract class WindowPopMixin {
    @Inject(require = 0, method = "extractContents", at = @At("HEAD"))
    private void honeydusk$open(GuiGraphicsExtractor graphics, CallbackInfo info) {
        WindowPop.contents(this, graphics.pose(), graphics.guiWidth(), graphics.guiHeight());
    }

    @Inject(require = 0, method = "extractContents", at = @At("RETURN"))
    private void honeydusk$opened(GuiGraphicsExtractor graphics, CallbackInfo info) {
        graphics.pose().popMatrix();
        WindowPop.rest();
    }
}
