package honeydusk.mixin;

import honeydusk.gui.BoxPeek;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(AbstractContainerScreen.class)
abstract class ShulkerPeekMixin {
    @Shadow protected Slot hoveredSlot;

    @Redirect(require = 0, method = "extractTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;"
            + "setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;IILnet/minecraft/resources/Identifier;Z)V"))
    private void honeydusk$peek(GuiGraphicsExtractor graphics, Font font, List<Component> lines, Optional<TooltipComponent> image, int x, int y,
                                Identifier style, boolean focused) {
        if (!honeydusk$peeked(graphics, font, lines, x, y, style, focused)) graphics.setTooltipForNextFrame(font, lines, image, x, y, style, focused);
    }

    @Redirect(require = 0, method = "extractTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;"
            + "setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;"
            + "Lnet/minecraft/world/item/ItemStack;IILnet/minecraft/resources/Identifier;Z)V"))
    private void honeydusk$peekWithStack(GuiGraphicsExtractor graphics, Font font, List<Component> lines, Optional<TooltipComponent> image, ItemStack stack,
                                         int x, int y,
                                         Identifier style, boolean focused) {
        if (honeydusk$peeked(graphics, font, lines, x, y, style, focused)) return;
        try {
            if (honeydusk$withStack == null) {
                honeydusk$withStack = MethodHandles.lookup().findVirtual(GuiGraphicsExtractor.class, "setTooltipForNextFrame", MethodType.methodType(void.class,
                        Font.class, List.class, Optional.class, ItemStack.class, int.class, int.class, Identifier.class, boolean.class));
            }
            honeydusk$withStack.invoke(graphics, font, lines, image, stack, x, y, style, focused);
        } catch (Throwable absent) {
            graphics.setTooltipForNextFrame(font, lines, image, x, y, style, focused);
        }
    }

    @Unique private static MethodHandle honeydusk$withStack;

    @Unique
    private boolean honeydusk$peeked(GuiGraphicsExtractor graphics, Font font, List<Component> lines, int x, int y, Identifier style, boolean focused) {
        var peek = hoveredSlot == null || lines.isEmpty() ? null : BoxPeek.of(hoveredSlot.getItem());
        if (peek == null) return false;
        List<ClientTooltipComponent> parts = new ArrayList<>();
        parts.add(ClientTooltipComponent.create(lines.get(0).getVisualOrderText()));
        parts.add(peek);
        ((TooltipPartsInvoker) graphics).honeydusk$tooltip(font, parts, x, y, DefaultTooltipPositioner.INSTANCE, style, focused);
        return true;
    }
}
