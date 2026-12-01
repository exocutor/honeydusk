package honeydusk.mixin;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GuiGraphicsExtractor.class)
public interface TooltipPartsInvoker {
    @Invoker("setTooltipForNextFrameInternal")
    void honeydusk$tooltip(Font font, List<ClientTooltipComponent> parts, int x, int y, ClientTooltipPositioner positioner, Identifier style, boolean focused);
}
