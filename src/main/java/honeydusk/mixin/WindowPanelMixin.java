package honeydusk.mixin;

import honeydusk.gui.WindowPop;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// a container window draws its panel right after the dimmed world, so the growing pose starts there
@Mixin(Screen.class)
abstract class WindowPanelMixin {
    @Inject(require = 0, method = "extractBackground", at = @At("RETURN"))
    private void honeydusk$panel(GuiGraphicsExtractor graphics, CallbackInfo info) {
        if ((Object) this instanceof AbstractContainerScreen<?>) WindowPop.panel(this, graphics.pose(), graphics.guiWidth(), graphics.guiHeight());
        else WindowPop.rest();
    }
}
