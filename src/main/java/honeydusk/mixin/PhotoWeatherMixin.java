package honeydusk.mixin;

import honeydusk.photo.PhotoSky;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
abstract class PhotoWeatherMixin {
    @Inject(method = "getRainLevel", at = @At("RETURN"), cancellable = true)
    private void honeydusk$photoRain(float partialTick, CallbackInfoReturnable<Float> level) {
        float world = level.getReturnValue(), seen = PhotoSky.rain(this, world);
        if (seen != world) level.setReturnValue(seen);
    }

    @Inject(method = "getThunderLevel", at = @At("RETURN"), cancellable = true)
    private void honeydusk$photoThunder(float partialTick, CallbackInfoReturnable<Float> level) {
        float world = level.getReturnValue(), seen = PhotoSky.thunder(this, world);
        if (seen != world) level.setReturnValue(seen);
    }
}
