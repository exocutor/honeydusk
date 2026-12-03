package honeydusk.mixin;

import honeydusk.gui.Notice;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
abstract class NoticeMixin {
    @Inject(require = 0, method = "extractRenderState", at = @At("TAIL"))
    private void honeydusk$notice(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo info) {
        Notice.draw(graphics, graphics.guiWidth());
    }
}
