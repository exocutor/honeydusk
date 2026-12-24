package honeydusk.mixin;

import net.minecraft.client.gui.Hud;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// in full light the game's vignette is black, takes nothing from the picture and is not drawn
@Mixin(Hud.class)
abstract class VignetteMixin {
    @Unique private int honeydusk$vignette;

    @Redirect(method = "extractVignette", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;colorFromFloat(FFFF)I"))
    private int honeydusk$color(float alpha, float red, float green, float blue) {
        return honeydusk$vignette = ARGB.colorFromFloat(alpha, red, green, blue);
    }

    @Inject(method = "extractVignette", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit"), cancellable = true)
    private void honeydusk$skip(CallbackInfo info) {
        if ((honeydusk$vignette & 0xFFFFFF) == 0) info.cancel();
    }
}
