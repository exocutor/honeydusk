package honeydusk.mixin;

import honeydusk.gui.ItemPlay;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
abstract class ItemPlayMixin {
    @Inject(require = 0, method = "extractFloatingItem", at = @At("HEAD"))
    private void honeydusk$carried(GuiGraphicsExtractor graphics, ItemStack carried, int x, int y, CallbackInfo info) {
        graphics.pose().pushMatrix();
        ItemPlay.carried(graphics.pose(), x, y);
    }

    @Inject(require = 0, method = "extractFloatingItem", at = @At("RETURN"))
    private void honeydusk$carriedDone(GuiGraphicsExtractor graphics, ItemStack carried, int x, int y, CallbackInfo info) {
        graphics.pose().popMatrix();
    }
}
