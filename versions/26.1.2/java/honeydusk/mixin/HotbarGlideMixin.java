package honeydusk.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import honeydusk.gui.HotbarGlide;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Gui;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// the second sprite of the hotbar is the frame round the chosen slot
@Mixin(Gui.class)
abstract class HotbarGlideMixin {
    @Redirect(method = "extractItemHotbar", require = 0, at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
    private void honeydusk$glide(GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier sprite, int x, int y, int wide, int tall) {
        float at = HotbarGlide.at(x);
        graphics.pose().pushMatrix();
        graphics.pose().translate(at - x, 0.0f);
        graphics.blitSprite(pipeline, sprite, x, y, wide, tall);
        graphics.pose().popMatrix();
    }
}
