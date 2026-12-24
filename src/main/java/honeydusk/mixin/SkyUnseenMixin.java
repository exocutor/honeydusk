package honeydusk.mixin;

import honeydusk.render.SkySight;
import net.minecraft.client.renderer.SkyRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// ahead of everything else at work in the sky, so nothing of it is drawn where none of it can be seen
@Mixin(value = SkyRenderer.class, priority = 900)
abstract class SkyUnseenMixin {
    @Inject(method = {"renderSkyDisc", "renderSunriseAndSunset", "renderSunMoonAndStars", "renderSkyOccluder"}, at = @At("HEAD"), cancellable = true)
    private void honeydusk$unseen(CallbackInfo info) {
        if (SkySight.unseen()) info.cancel();
    }
}
