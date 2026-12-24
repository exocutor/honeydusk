package honeydusk.mixin;

import honeydusk.visuals.Rainfall;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WeatherEffectRenderer.class)
abstract class WeatherMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void honeydusk$alone(ClientLevel level, float partialTick, Vec3 camera, WeatherRenderState state, CallbackInfo info) {
        if (!Rainfall.alone(level)) return;
        state.reset();
        info.cancel();
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void honeydusk$streaks(ClientLevel level, float partialTick, Vec3 camera, WeatherRenderState state, CallbackInfo info) {
        if (Rainfall.falls(level) && !honeydusk.photo.PhotoSky.stillRain()) state.rainColumns.clear();
    }
}
