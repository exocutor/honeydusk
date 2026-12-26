package honeydusk.mixin;

import honeydusk.burden.CardClock;
import honeydusk.burden.Ledger;
import net.minecraft.client.renderer.feature.ParticleFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleFeatureRenderer.class)
abstract class BurdenMotesMixin {
    @Inject(require = 0, method = {"renderSolid", "renderTranslucent"}, at = @At("HEAD"))
    private void honeydusk$begins(CallbackInfo info) {
        if (!Ledger.on) return;
        Ledger.turn(Ledger.PARTICLES);
        CardClock.turn(Ledger.PARTICLES);
    }

    @Inject(require = 0, method = {"renderSolid", "renderTranslucent"}, at = @At("RETURN"))
    private void honeydusk$ends(CallbackInfo info) { if (Ledger.on) Ledger.things(null); }
}
