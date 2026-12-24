package honeydusk.mixin;

import honeydusk.hud.Peek;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(GuiGraphicsExtractor.class)
abstract class TooltipOrderMixin {
    @ModifyVariable(require = 0, method = "tooltip*", at = @At("HEAD"), argsOnly = true)
    private List<ClientTooltipComponent> honeydusk$order(List<ClientTooltipComponent> parts) { return Peek.last(parts); }
}
