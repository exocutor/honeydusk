package honeydusk.mixin;

import honeydusk.photo.PhotoSky;
import net.minecraft.client.ClientClockManager;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientClockManager.class)
abstract class PhotoClockMixin {
    @Inject(method = "getTotalTicks", at = @At("RETURN"), cancellable = true)
    private void honeydusk$photoTime(Holder<WorldClock> clock, CallbackInfoReturnable<Long> ticks) {
        long world = ticks.getReturnValue(), seen = PhotoSky.time(world);
        if (seen != world) ticks.setReturnValue(seen);
    }
}
