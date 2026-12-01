package honeydusk.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.light.DynamicLights;

@Mixin(LevelRenderer.class)
abstract class CarriedLightMixin {
    @Inject(method = "getLightCoords(Lnet/minecraft/client/renderer/LevelRenderer$BrightnessGetter;"
            + "Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/world/level/block/state/BlockState;"
            + "Lnet/minecraft/core/BlockPos;)I", at = @At("RETURN"), cancellable = true)
    private static void honeydusk$carried(LevelRenderer.BrightnessGetter brightness, BlockAndLightGetter level, BlockState state,
                                        BlockPos pos, CallbackInfoReturnable<Integer> coords) {
        int stored = coords.getReturnValueI();
        int raised = DynamicLights.raise(stored, pos);
        if (raised != stored) coords.setReturnValue(raised);
    }
}