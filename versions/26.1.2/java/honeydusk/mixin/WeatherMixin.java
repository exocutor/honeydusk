package honeydusk.mixin;

import honeydusk.HoneyduskOptions;
import net.minecraft.world.level.Level;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WeatherEffectRenderer.class)
abstract class WeatherMixin {
    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void honeydusk$streaks(Level level, int ticks, float partialTick, Vec3 camera, WeatherRenderState state, CallbackInfo info) {
        if (HoneyduskOptions.slantedRain()) state.rainColumns.clear();
    }
}