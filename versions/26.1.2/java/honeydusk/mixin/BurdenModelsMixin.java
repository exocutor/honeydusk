package honeydusk.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import honeydusk.burden.CardClock;
import honeydusk.burden.Ledger;
import honeydusk.burden.Written;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelFeatureRenderer.class)
abstract class BurdenModelsMixin {
    @Inject(require = 0, method = "renderModel", at = @At("HEAD"))
    private void honeydusk$next(SubmitNodeStorage.ModelSubmit<?> node, RenderType type, VertexConsumer buffer, OutlineBufferSource outlines, MultiBufferSource.BufferSource crumbling, CallbackInfo info) {
        if (!Ledger.fine) return;
        Ledger.follow(node);
        if (CardClock.fine()) Written.into(buffer);
    }
}
