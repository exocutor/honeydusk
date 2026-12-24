package honeydusk.mixin;

import honeydusk.photo.PhotoSky;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.ClientClockManager$ClientClockInstance")
abstract class PhotoClockMixin {
    @Inject(method = "totalTicks", at = @At("RETURN"), cancellable = true)
    private void honeydusk$photoTime(CallbackInfoReturnable<Long> ticks) {
        long world = ticks.getReturnValue(), seen = PhotoSky.time(world);
        if (seen != world) ticks.setReturnValue(seen);
    }
}
