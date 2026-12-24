package honeydusk.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.visuals.Crumbs;

@Mixin(ClientLevel.class)
abstract class CrumbsLevelMixin {
    @Inject(require = 0, method = "addDestroyBlockEffect", at = @At("HEAD"), cancellable = true)
    private void honeydusk$breaks(BlockPos pos, BlockState state, CallbackInfo info) {
        if (Crumbs.breaks((ClientLevel) (Object) this, pos, state)) info.cancel();
    }

    @Inject(require = 0, method = "addBreakingParticles", at = @At("HEAD"), cancellable = true)
    private void honeydusk$chips(BlockPos pos, Direction side, BlockState state, CallbackInfo info) {
        if (Crumbs.chips((ClientLevel) (Object) this, pos, side, state)) info.cancel();
    }
}
