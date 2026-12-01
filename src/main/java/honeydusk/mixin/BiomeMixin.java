package honeydusk.mixin;

import honeydusk.visuals.BiomeTints;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Biome.class)
abstract class BiomeMixin {
    @Inject(method = "getGrassColor", at = @At("RETURN"), cancellable = true)
    private void honeydusk$grass(double x, double z, CallbackInfoReturnable<Integer> info) {
        info.setReturnValue(BiomeTints.grass((Biome) (Object) this, info.getReturnValue()));
    }

    @Inject(method = {"getFoliageColor", "getDryFoliageColor"}, at = @At("RETURN"), cancellable = true)
    private void honeydusk$leaves(CallbackInfoReturnable<Integer> info) {
        info.setReturnValue(BiomeTints.leaves((Biome) (Object) this, info.getReturnValue()));
    }

    @Inject(method = "getWaterColor", at = @At("RETURN"), cancellable = true)
    private void honeydusk$water(CallbackInfoReturnable<Integer> info) {
        info.setReturnValue(BiomeTints.water((Biome) (Object) this, info.getReturnValue()));
    }
}
