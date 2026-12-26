package honeydusk.mixin;

import honeydusk.burden.CardClock;
import honeydusk.burden.Ledger;
import honeydusk.burden.Marks;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class BurdenFrameMixin {
    @Inject(require = 0, method = "runTick", at = @At("HEAD"))
    private void honeydusk$next(CallbackInfo info) { if (Ledger.on) Ledger.frame(); }

    @Inject(require = 0, method = "renderFrame", at = @At("HEAD"))
    private void honeydusk$draws(CallbackInfo info) {
        if (Ledger.on) Ledger.draws();
        if (Marks.visible()) Marks.step();
    }

    @Inject(require = 0, method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;submit()V"))
    private void honeydusk$handedOver(CallbackInfo info) { CardClock.end(); }
}
