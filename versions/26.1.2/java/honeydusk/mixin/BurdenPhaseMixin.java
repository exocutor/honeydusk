package honeydusk.mixin;

import honeydusk.burden.Ledger;
import honeydusk.burden.Watched;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SubmitNodeCollection.class)
abstract class BurdenPhaseMixin {
    @Inject(require = 0, method = {"getShadowSubmits", "getFlameSubmits", "getTextSubmits", "getLeashSubmits", "getMovingBlockSubmits", "getBlockModelSubmits", "getItemSubmits"}, at = @At("RETURN"), cancellable = true)
    private void honeydusk$watched(CallbackInfoReturnable<List<?>> result) {
        if (Ledger.fine && !result.getReturnValue().isEmpty()) result.setReturnValue(new Watched<>(result.getReturnValue()));
    }
}
