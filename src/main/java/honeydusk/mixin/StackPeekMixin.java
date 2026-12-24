package honeydusk.mixin;

import honeydusk.hud.Peek;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TooltipDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
abstract class StackPeekMixin {
    @Inject(method = "getTooltipImage", at = @At("RETURN"), cancellable = true)
    private void honeydusk$peek(CallbackInfoReturnable<Optional<TooltipComponent>> info) {
        var stack = (ItemStack) (Object) this;
        if (info.getReturnValue().isPresent() || stack.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT).hideTooltip()) return;
        var peek = Peek.of(stack);
        if (peek != null) info.setReturnValue(Optional.of(peek));
    }
}
