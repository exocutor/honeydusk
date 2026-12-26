package honeydusk.mixin;

import honeydusk.burden.CardClock;
import honeydusk.burden.Ledger;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// the land opens passes of its own here
@Mixin(value = ChunkSectionsToRender.class, priority = 900)
abstract class BurdenLandMixin {
    @Inject(require = 0, method = "renderGroup", at = @At("HEAD"))
    private void honeydusk$land(CallbackInfo info) {
        if (!Ledger.on) return;
        Ledger.turn(Ledger.LAND);
        CardClock.turn(Ledger.LAND);
    }

    @Inject(require = 0, method = "renderGroup", at = @At("RETURN"))
    private void honeydusk$done(CallbackInfo info) { if (Ledger.on) CardClock.turn(Ledger.REST); }
}
