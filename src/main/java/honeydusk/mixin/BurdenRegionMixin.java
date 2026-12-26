package honeydusk.mixin;

import honeydusk.burden.Ledger;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderRegionCache.class)
abstract class BurdenRegionMixin {
    @Inject(require = 0, method = "createRegion", at = @At("HEAD"))
    private void honeydusk$copies(CallbackInfoReturnable<RenderSectionRegion> result) { if (Ledger.on) Ledger.turn(Ledger.CHANGES); }

    @Inject(require = 0, method = "createRegion", at = @At("RETURN"))
    private void honeydusk$copied(CallbackInfoReturnable<RenderSectionRegion> result) { if (Ledger.on) Ledger.turn(Ledger.LAND); }
}
