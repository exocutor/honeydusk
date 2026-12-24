package honeydusk.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.light.DynamicLights;

@Mixin(LightCoordsUtil.class)
abstract class CarriedLightMixin {
    @Redirect(require = 1, method = "getLightCoords(Lnet/minecraft/util/LightCoordsUtil$BrightnessGetter;"
            + "Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/world/level/block/state/BlockState;"
            + "Lnet/minecraft/core/BlockPos;)I", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/LightCoordsUtil$BrightnessGetter;"
            + "packedBrightness(Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/core/BlockPos;)I"))
    private static int honeydusk$carried(LightCoordsUtil.BrightnessGetter brightness, BlockAndLightGetter level, BlockPos pos) {
        int stored = brightness.packedBrightness(level, pos);
        // the land is lit in its shader, only what is lit on the processor takes carried light here
        return level instanceof ClientLevel ? DynamicLights.raise(stored, pos) : stored;
    }
}
