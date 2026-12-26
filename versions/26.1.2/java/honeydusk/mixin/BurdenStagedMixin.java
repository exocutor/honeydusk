package honeydusk.mixin;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import honeydusk.burden.CardClock;
import honeydusk.burden.Ledger;
import honeydusk.burden.Written;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiBufferSource.BufferSource.class)
abstract class BurdenStagedMixin {
    @Inject(require = 0, method = "getBuffer", at = @At("RETURN"))
    private void honeydusk$written(RenderType type, CallbackInfoReturnable<VertexConsumer> result) { if (CardClock.fine()) Written.into(result.getReturnValue()); }

    @Inject(require = 0, method = "endBatch(Lnet/minecraft/client/renderer/rendertype/RenderType;Lcom/mojang/blaze3d/vertex/BufferBuilder;)V", at = @At("HEAD"))
    private void honeydusk$drawn(RenderType type, BufferBuilder buffer, CallbackInfo info) {
        if (CardClock.fine()) Written.drawn(buffer);
        if (Ledger.fine) Written.draws();
    }

    @Inject(require = 0, method = "endBatch(Lnet/minecraft/client/renderer/rendertype/RenderType;Lcom/mojang/blaze3d/vertex/BufferBuilder;)V", at = @At("RETURN"))
    private void honeydusk$drew(RenderType type, BufferBuilder buffer, CallbackInfo info) { if (Ledger.fine) Written.drew(); }

    @Inject(require = 0, method = "endBatch()V", at = @At("RETURN"))
    private void honeydusk$over(CallbackInfo info) { Written.over(); }
}
