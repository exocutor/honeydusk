package honeydusk.mixin;

import honeydusk.HoneyduskOptions;
import honeydusk.burden.Ledger;
import honeydusk.render.FrameDelay;
import honeydusk.render.FramePace;
import net.minecraft.client.FramerateLimiter;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class FramePaceMixin {
    @Inject(method = "run", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;pollEvents(Lcom/mojang/blaze3d/platform/SDLEventHandler;)V"))
    private void honeydusk$beforeInput(CallbackInfo info) {
        FramePace.beforeInput();
        FrameDelay.read();
    }

    @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;submit()V"))
    private void honeydusk$beforeSubmit(boolean advance, CallbackInfo info) {
        FrameDelay.ends();
        FramePace.beforeSubmit();
    }

    @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;submit()V", shift = At.Shift.AFTER))
    private void honeydusk$afterSubmit(boolean advance, CallbackInfo info) { FramePace.afterSubmit(); }

    @Redirect(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/FramerateLimiter;limitDisplayFPS(I)V"))
    private void honeydusk$limit(int rate) {
        if (Ledger.on) Ledger.limited(rate);
        if (HoneyduskOptions.evenFrames()) FramePace.limit(rate);
        else FramerateLimiter.limitDisplayFPS(rate);
        if (Ledger.on) Ledger.turn(Ledger.REST);
    }
}
