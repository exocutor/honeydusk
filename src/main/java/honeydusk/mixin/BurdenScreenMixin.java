package honeydusk.mixin;

import honeydusk.burden.CardClock;
import honeydusk.burden.Ledger;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class BurdenScreenMixin {
    @Inject(require = 0, method = "render", at = @At("HEAD"))
    private void honeydusk$begins(CallbackInfo info) { if (Ledger.on) CardClock.begin(); }

    @Inject(require = 0, method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render()V"))
    private void honeydusk$screen(CallbackInfo info) { if (Ledger.on) Ledger.screen(); }

    @Inject(require = 0, method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render()V", shift = At.Shift.AFTER))
    private void honeydusk$screenDrawn(CallbackInfo info) { if (Ledger.on) Ledger.screenDone(); }

    @Inject(require = 0, method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;extractRenderState(Lnet/minecraft/client/DeltaTracker;ZZ)V"))
    private void honeydusk$laysOut(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.SCREEN); }

    @Inject(require = 0, method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;extractRenderState(Lnet/minecraft/client/DeltaTracker;ZZ)V", shift = At.Shift.AFTER))
    private void honeydusk$laidOut(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.REST); }
}
