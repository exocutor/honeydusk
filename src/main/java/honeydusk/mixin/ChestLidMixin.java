package honeydusk.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.visuals.Lids;

@Mixin(ChestRenderer.class)
abstract class ChestLidMixin {
    private static final String SUBMIT = "submit(Lnet/minecraft/client/renderer/blockentity/state/ChestRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V";

    @Unique private boolean honeydusk$swinging;

    @Inject(require = 0, method = SUBMIT, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lcom/mojang/math/Transformation;)V"))
    private void honeydusk$hop(ChestRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo info) {
        honeydusk$swinging = Lids.on() && state.blockPos != null && state.blockEntityType != null;
        if (!honeydusk$swinging) return;
        Lids.swing(state.blockPos, state.open, state.facing, state.material == ChestRenderState.ChestMaterialType.ENDER_CHEST);
        float tall = Lids.stood();
        if (tall == 1.0f) return;
        // taller is thinner and flatter is wider, about the middle of the chest's foot
        float wide = 1.0f / (float) Math.sqrt(tall);
        pose.translate(0.5f, 0.0f, 0.5f);
        pose.scale(wide, tall, wide);
        pose.translate(-0.5f, 0.0f, -0.5f);
    }

    @ModifyArg(require = 0, method = SUBMIT, index = 1, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;"
            + "submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;III"
            + "Lnet/minecraft/client/resources/model/sprite/SpriteId;Lnet/minecraft/client/resources/model/sprite/SpriteGetter;I)V"))
    private Object honeydusk$lid(Object open) { return honeydusk$swinging ? (Object) Float.valueOf(Lids.swung()) : open; }
}
