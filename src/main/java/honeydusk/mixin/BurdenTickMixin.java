package honeydusk.mixin;

import honeydusk.burden.Ledger;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class BurdenTickMixin {
    @Inject(require = 0, method = "tickNonPassenger", at = @At("HEAD"))
    private void honeydusk$ticks(Entity entity, CallbackInfo info) { if (Ledger.on) Ledger.turn(entity); }

    @Inject(require = 0, method = "tickPassenger", at = @At("HEAD"))
    private void honeydusk$rides(Entity vehicle, Entity entity, CallbackInfo info) { if (Ledger.on) Ledger.turn(entity); }

    @Inject(require = 0, method = {"tickNonPassenger", "tickPassenger"}, at = @At("RETURN"))
    private void honeydusk$ticked(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.REST); }

    @Inject(require = 0, method = {"update", "setServerVerifiedBlockState"}, at = @At("HEAD"))
    private void honeydusk$light(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.CHANGES); }

    @Inject(require = 0, method = {"update", "setServerVerifiedBlockState"}, at = @At("RETURN"))
    private void honeydusk$lit(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.REST); }
}
