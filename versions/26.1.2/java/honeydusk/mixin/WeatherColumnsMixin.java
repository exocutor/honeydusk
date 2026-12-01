package honeydusk.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.render.WeatherColumns;

@Mixin(WeatherEffectRenderer.class)
abstract class WeatherColumnsMixin {
    @Shadow
    private Biome.Precipitation getPrecipitationAt(Level level, BlockPos place) { throw new AssertionError(); }

    @Redirect(require = 1, method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/WeatherEffectRenderer;"
            + "getPrecipitationAt(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
    private Biome.Precipitation honeydusk$falls(WeatherEffectRenderer renderer, Level level, BlockPos place) {
        return level instanceof ClientLevel client ? WeatherColumns.at(client, place) : getPrecipitationAt(level, place);
    }
}
