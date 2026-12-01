package honeydusk.mixin;

import honeydusk.gui.MenuPanorama;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Panorama;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Panorama.class)
abstract class PanoramaMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void honeydusk$views(GuiGraphicsExtractor graphics, int width, int height, boolean spin, CallbackInfo info) {
        if (MenuPanorama.extract(graphics, width, height)) info.cancel();
    }
}