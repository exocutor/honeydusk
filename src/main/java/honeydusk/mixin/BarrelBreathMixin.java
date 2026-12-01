package honeydusk.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.visuals.Lids;

@Mixin(ClientLevel.class)
abstract class BarrelBreathMixin {
    @Inject(require = 0, method = "sendBlockUpdated", at = @At("HEAD"))
    private void honeydusk$changed(BlockPos pos, BlockState before, BlockState after, int flags, CallbackInfo info) {
        Lids.changed(pos, before, after);
    }
}
