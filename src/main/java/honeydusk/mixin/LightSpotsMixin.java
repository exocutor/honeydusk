package honeydusk.mixin;

import honeydusk.render.LightSpots;
import java.util.Deque;
import java.util.function.BooleanSupplier;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class LightSpotsMixin {
    @Shadow @Final private Deque<Runnable> lightUpdateQueue;

    @Inject(require = 1, method = "tick", at = {@At("HEAD"), @At("RETURN")})
    private void honeydusk$ticked(BooleanSupplier time, CallbackInfo info) { LightSpots.changed(); }

    // light that came with chunks is taken in between two frames
    @Inject(require = 1, method = "pollLightUpdates", at = @At("HEAD"))
    private void honeydusk$fetched(CallbackInfo info) { if (!lightUpdateQueue.isEmpty()) LightSpots.changed(); }

    @Inject(require = 1, method = "sendBlockUpdated", at = @At("HEAD"))
    private void honeydusk$placed(BlockPos place, BlockState before, BlockState after, int flags, CallbackInfo info) { LightSpots.changed(); }
}
