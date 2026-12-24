package honeydusk.mixin;

import honeydusk.gui.BoxPeek;
import honeydusk.gui.ItemPlay;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SlotWidget.class)
abstract class ItemSlotMixin extends AbstractWidget {
    private static final String LIGHT = "Lnet/minecraft/client/gui/components/inventory/SlotWidget;extractSlotHighlight("
            + "Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/resources/Identifier;)V";

    @Shadow @Final private Slot slot;
    @Shadow @Final protected Minecraft minecraft;
    @Unique private boolean honeydusk$moved;

    private ItemSlotMixin(int x, int y, int width, int height, Component message) { super(x, y, width, height, message); }

    // the item moves between the two halves of the slot's light, which stay where they are
    @Inject(require = 0, method = "extractWidgetRenderState", at = @At(value = "INVOKE", ordinal = 0, shift = At.Shift.AFTER, target = LIGHT))
    private void honeydusk$item(GuiGraphicsExtractor graphics, CallbackInfo info) {
        honeydusk$moved = true;
        graphics.pose().pushMatrix();
        ItemPlay.slot(minecraft.player.containerMenu, graphics.pose(), slot, getX() + 1, getY() + 1, isHovered());
    }

    @Inject(require = 0, method = "extractWidgetRenderState", at = {@At(value = "INVOKE", ordinal = 1, target = LIGHT),
            @At(value = "INVOKE", ordinal = 2, target = LIGHT), @At("RETURN")})
    private void honeydusk$itemDone(GuiGraphicsExtractor graphics, CallbackInfo info) {
        if (honeydusk$moved) graphics.pose().popMatrix();
        honeydusk$moved = false;
    }

    @Inject(require = 0, method = "extractTooltipForNextRenderPass", cancellable = true, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/inventory/SlotWidget;updateTooltip()V"))
    private void honeydusk$peek(GuiGraphicsExtractor graphics, CallbackInfo info) {
        var stack = slot.getItem();
        var peek = BoxPeek.of(stack);
        var lines = peek == null ? List.<Component>of() : Screen.getTooltipFromItem(minecraft, stack);
        if (lines.isEmpty()) return;
        var name = ClientTooltipComponent.create(lines.get(0).getVisualOrderText());
        int x = isHovered() ? graphics.mouseX() : getX() + getWidth(), y = isHovered() ? graphics.mouseY() : getY() + getHeight();
        ((TooltipPartsInvoker) graphics).honeydusk$tooltip(minecraft.font, List.of(name, peek), x, y, DefaultTooltipPositioner.INSTANCE,
                stack.get(DataComponents.TOOLTIP_STYLE), false);
        info.cancel();
    }
}
