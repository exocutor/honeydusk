package honeydusk.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.gui.ItemPlay;

@Mixin(AbstractContainerScreen.class)
abstract class ItemPlayMixin {
    @Shadow protected Slot hoveredSlot;
    @Shadow @Final protected AbstractContainerMenu menu;

    @Inject(require = 0, method = "extractSlot", at = @At("HEAD"))
    private void honeydusk$slot(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo info) {
        graphics.pose().pushMatrix();
        ItemPlay.slot(this, graphics.pose(), slot, slot.x, slot.y, slot == hoveredSlot);
    }

    @Inject(require = 0, method = "extractSlot", at = @At("RETURN"))
    private void honeydusk$slotDone(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo info) {
        graphics.pose().popMatrix();
    }

    @Inject(require = 0, method = "extractFloatingItem", at = @At("HEAD"))
    private void honeydusk$carried(GuiGraphicsExtractor graphics, ItemStack carried, int x, int y, String count, CallbackInfo info) {
        graphics.pose().pushMatrix();
        ItemPlay.carried(graphics.pose(), x, y);
    }

    @Inject(require = 0, method = "extractFloatingItem", at = @At("RETURN"))
    private void honeydusk$carriedDone(GuiGraphicsExtractor graphics, ItemStack carried, int x, int y, String count, CallbackInfo info) {
        graphics.pose().popMatrix();
    }
}
