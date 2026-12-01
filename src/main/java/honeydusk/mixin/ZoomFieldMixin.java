package honeydusk.mixin;

import honeydusk.visuals.Zoom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
abstract class ZoomFieldMixin {
    @Inject(method = "getFieldOfViewModifier", at = @At("RETURN"), cancellable = true)
    private void honeydusk$zoom(boolean firstPerson, float effectScale, CallbackInfoReturnable<Float> field) {
        if (Zoom.on() && (Object) this == Minecraft.getInstance().player) field.setReturnValue(field.getReturnValue() * Zoom.field());
    }
}