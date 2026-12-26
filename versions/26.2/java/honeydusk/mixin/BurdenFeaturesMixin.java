package honeydusk.mixin;

import honeydusk.burden.Ledger;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// every draw opens its own pass here, so the marks go between them
@Mixin(FeatureRenderDispatcher.PreparedFrame.class)
abstract class BurdenFeaturesMixin {
    @Inject(require = 0, method = {"executeSolid", "executeTranslucent", "executeTranslucentAfterTerrain"}, at = @At("HEAD"))
    private void honeydusk$begins(CallbackInfo info) { if (Ledger.on) Ledger.things(null); }

    @Inject(require = 0, method = {"executeSolid", "executeTranslucent", "executeTranslucentAfterTerrain"}, at = @At("RETURN"))
    private void honeydusk$ends(CallbackInfo info) { if (Ledger.on) Ledger.thingsDone(null); }
}
