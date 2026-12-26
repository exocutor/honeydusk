package honeydusk.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.render.EntityPace;

@Mixin(ModelFeatureRenderer.class)
abstract class EntityPaceModelMixin {
    @Redirect(require = 1, method = "prepareModel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/Model;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private void honeydusk$write(Model<?> model, PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color, ModelFeatureRenderer.Submit<?> submit) {
        var share = EntityPace.share(submit);
        if (share == null) {
            model.renderToBuffer(poseStack, buffer, light, overlay, color);
            return;
        }
        if (submit.uvMapping() == null && EntityPace.herd(share, submit.renderType(), model, poseStack, light, overlay, color)) return;
        var sink = EntityPace.sink();
        model.renderToBuffer(poseStack, submit.uvMapping() != null ? submit.uvMapping().wrap(sink) : sink, light, overlay, color);
        EntityPace.put(share, submit.renderType(), sink);
    }
}