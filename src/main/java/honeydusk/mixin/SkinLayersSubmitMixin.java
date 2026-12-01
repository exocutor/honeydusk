package honeydusk.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.UvMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.visuals.SkinLayers;

@Mixin(LivingEntityRenderer.class)
abstract class SkinLayersSubmitMixin {
    @SuppressWarnings({"rawtypes", "unchecked"})
    @Redirect(require = 0, method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;"
                    + "Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;III"
                    + "Lnet/minecraft/client/renderer/texture/UvMapping;I)V"))
    private void honeydusk$outerLayer(SubmitNodeCollector collector, Model model, Object state, PoseStack pose, RenderType type, int light, int overlay,
                                      int color, UvMapping sprite, int outline) {
        collector.submitModel(model, state, pose, type, light, overlay, color, sprite, outline);
        if (model instanceof PlayerModel && state instanceof AvatarRenderState avatar) {
            var figure = SkinLayers.figure(avatar);
            if (figure != null) collector.submitModel((Model) figure, state, pose, type, light, overlay, color, sprite, outline);
        }
    }
}
