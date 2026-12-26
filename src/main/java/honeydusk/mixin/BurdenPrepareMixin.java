package honeydusk.mixin;

import honeydusk.burden.Ledger;
import honeydusk.burden.Watched;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets = "net.minecraft.client.renderer.feature.FeatureRenderDispatcher$PreparedGroup")
abstract class BurdenPrepareMixin {
    @ModifyArg(require = 0, method = "prepare", index = 1, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/FeatureRenderer;"
            + "prepareGroup(Lnet/minecraft/client/renderer/feature/FeatureFrameContext;Ljava/util/List;Z)V"))
    private List<?> honeydusk$watched(List<?> nodes) { return Ledger.fine ? new Watched<>(nodes) : nodes; }

    @Inject(require = 0, method = "prepare", at = @At("RETURN"))
    private void honeydusk$prepared(CallbackInfo info) { if (Ledger.fine) Ledger.turn(Ledger.SHARED); }
}
