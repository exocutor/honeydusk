package honeydusk.mixin;

import honeydusk.burden.Ticks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class BurdenServerMixin {
    @Inject(require = 0, method = "tickNonPassenger", at = @At("HEAD"))
    private void honeydusk$ticks(Entity entity, CallbackInfo info) { if (Ticks.asked) Ticks.busy = entity; }

    @Inject(require = 0, method = "tickPassenger", at = @At("HEAD"))
    private void honeydusk$rides(Entity vehicle, Entity entity, CallbackInfo info) { if (Ticks.asked) Ticks.busy = entity; }

    @Inject(require = 0, method = "tickBlock", at = @At("HEAD"))
    private void honeydusk$updates(BlockPos at, Block block, CallbackInfo info) { if (Ticks.asked) Ticks.busy = at; }

    @Inject(require = 0, method = {"tickNonPassenger", "tickPassenger", "tickBlock"}, at = @At("RETURN"))
    private void honeydusk$ticked(CallbackInfo info) { if (Ticks.asked) Ticks.busy = null; }
}
