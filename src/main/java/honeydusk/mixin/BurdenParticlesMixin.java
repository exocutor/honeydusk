package honeydusk.mixin;

import honeydusk.burden.Ledger;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleEngine.class)
abstract class BurdenParticlesMixin {
    @Inject(require = 0, method = {"tick", "extract"}, at = @At("HEAD"))
    private void honeydusk$turn(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.PARTICLES); }

    @Inject(require = 0, method = "tick", at = @At("RETURN"))
    private void honeydusk$ticked(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.REST); }

    @Inject(require = 0, method = "extract", at = @At("RETURN"))
    private void honeydusk$extracted(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.LAND); }
}
