package honeydusk.mixin;

import honeydusk.burden.Ledger;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticlesRenderState.class)
abstract class BurdenMotesStateMixin {
    @Inject(require = 0, method = "submit", at = @At("HEAD"))
    private void honeydusk$begins(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.PARTICLES); }

    @Inject(require = 0, method = "submit", at = @At("RETURN"))
    private void honeydusk$ends(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.fine ? Ledger.SHARED : Ledger.THINGS); }
}
