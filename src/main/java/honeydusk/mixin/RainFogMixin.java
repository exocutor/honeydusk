package honeydusk.mixin;

import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AtmosphericFogEnvironment.class)
abstract class RainFogMixin {
    @Shadow private float rainFogMultiplier;

    // the game's own easing overshoots on frames longer than a quarter of a second, and past half a second it swings ever wider until fog fills the picture
    @Inject(method = "updateRainFogState", at = @At("RETURN"))
    private void honeydusk$bound(CallbackInfo info) {
        rainFogMultiplier = Math.clamp(rainFogMultiplier, 0.0f, 1.0f);
    }
}
