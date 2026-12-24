package honeydusk.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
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

    @Inject(require = 0, method = "addBreakingBlockEffect(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)V", at = @At("HEAD"), cancellable = true)
    private void honeydusk$chips(BlockPos pos, Direction side, CallbackInfo info) {
        var level = (ClientLevel) (Object) this;
        if (level.getBlockState(pos).shouldSpawnTerrainParticles() && Crumbs.chips(level, pos, side, level.getBlockState(pos))) info.cancel();
    }

    // NeoForge digs through a method of its own
    @Inject(require = 0, method = "addBreakingBlockEffect(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/phys/HitResult;)V", at = @At("HEAD"), cancellable = true)
    private void honeydusk$chipsAt(BlockPos pos, Direction side, HitResult hit, CallbackInfo info) { honeydusk$chips(pos, side, info); }
}
