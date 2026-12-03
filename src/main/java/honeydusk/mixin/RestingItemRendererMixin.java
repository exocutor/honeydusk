package honeydusk.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import honeydusk.visuals.RestingItems;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
abstract class RestingItemRendererMixin {
    @Inject(require = 0, method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V", at = @At("TAIL"))
    private void honeydusk$landed(ItemEntity item, ItemEntityRenderState state, float partialTicks, CallbackInfo info) {
        int landed = ((RestingItems.Ground) item).honeydusk$landed();
        ((RestingItems.Rest) state).honeydusk$landed(landed < 0 ? -1.0f : landed);
    }

    @Inject(require = 0, method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V", at = @At("HEAD"))
    private void honeydusk$drawing(ItemEntityRenderState state, PoseStack pose, net.minecraft.client.renderer.SubmitNodeCollector collector,
                                   net.minecraft.client.renderer.state.level.CameraRenderState camera, CallbackInfo info) {
        RestingItems.drawing(state);
    }

    @Redirect(require = 0, method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal = 0))
    private void honeydusk$lift(PoseStack pose, float x, float y, float z) { RestingItems.lift(pose, x, y, z); }

    @Redirect(require = 0, method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotate(Lcom/mojang/math/Axis;F)V"))
    private void honeydusk$turn(PoseStack pose, Axis axis, float spin) {
        if (!RestingItems.rest(pose)) pose.rotate(axis, spin);
    }
}
