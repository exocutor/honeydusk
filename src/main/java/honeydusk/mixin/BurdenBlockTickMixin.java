package honeydusk.mixin;

import honeydusk.burden.Ledger;
import honeydusk.burden.Ticks;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
abstract class BurdenBlockTickMixin {
    @Shadow @Final private BlockEntity blockEntity;

    @Inject(require = 0, method = "tick", at = @At("HEAD"))
    private void honeydusk$ticks(CallbackInfo info) {
        if (Ledger.on && honeydusk$here()) Ledger.turn(blockEntity);
        else if (Ticks.asked) Ticks.busy = blockEntity;
    }

    @Inject(require = 0, method = "tick", at = @At("RETURN"))
    private void honeydusk$ticked(CallbackInfo info) {
        if (Ledger.on && honeydusk$here()) Ledger.turn(Ledger.REST);
        else if (Ticks.asked) Ticks.busy = null;
    }

    // the world of one's own ticks the same blocks a second time on the server's thread
    private boolean honeydusk$here() { return blockEntity.getLevel() != null && blockEntity.getLevel().isClientSide(); }
}
