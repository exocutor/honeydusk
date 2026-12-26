package honeydusk.mixin;

import honeydusk.burden.Ledger;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class BurdenLevelMixin {
    @Inject(require = 0, method = "renderLevel", at = @At("HEAD"))
    private void honeydusk$land(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.LAND); }

    @Inject(require = 0, method = "renderLevel", at = @At("RETURN"))
    private void honeydusk$over(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.REST); }

    @Inject(require = 0, method = {"submitEntities", "submitBlockEntities"}, at = @At("HEAD"))
    private void honeydusk$things(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.fine ? Ledger.SHARED : Ledger.THINGS); }

    @Inject(require = 0, method = {"submitEntities", "submitBlockEntities"}, at = @At("RETURN"))
    private void honeydusk$submitted(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.fine ? Ledger.SHARED : Ledger.THINGS); }

    @Inject(require = 0, method = "compileSections", at = @At("HEAD"))
    private void honeydusk$changes(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.CHANGES); }

    @Inject(require = 0, method = "compileSections", at = @At("RETURN"))
    private void honeydusk$changed(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.LAND); }
}
