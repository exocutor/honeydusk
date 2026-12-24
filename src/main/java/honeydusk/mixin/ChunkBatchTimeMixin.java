package honeydusk.mixin;

import net.minecraft.client.multiplayer.ChunkBatchSizeCalculator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.render.LandPace;

@Mixin(ChunkBatchSizeCalculator.class)
abstract class ChunkBatchTimeMixin {
    @Redirect(require = 0, method = {"onBatchStart", "onBatchFinished"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Util;getNanos()J"))
    private long honeydusk$reading() { return LandPace.clock(); }
}
