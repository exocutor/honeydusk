package honeydusk.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.EntityPace;

@Mixin(LevelRenderer.class)
abstract class EntityPaceSubmitMixin {
    @Inject(require = 1, method = "submitEntities", at = @At("HEAD"))
    private void honeydusk$begin(PoseStack poseStack, LevelRenderState state, SubmitNodeCollector output, CallbackInfo info) {
        var camera = state.cameraRenderState.pos;
        EntityPace.begin(output, camera.x(), camera.y(), camera.z());
    }

    @Redirect(require = 1, method = "submitEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lnet/minecraft/client/renderer/state/level/CameraRenderState;DDDLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;)V"))
    private void honeydusk$take(EntityRenderDispatcher dispatcher, EntityRenderState state, CameraRenderState camera, double x, double y, double z,
                                PoseStack poseStack, SubmitNodeCollector output) {
        EntityPace.take(state);
        try {
            dispatcher.submit(state, camera, x, y, z, poseStack, output);
        } finally {
            EntityPace.taken();
        }
    }

    @Inject(require = 1, method = "executeSolid", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;executeSolid(Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
    private void honeydusk$draw(net.minecraft.client.renderer.chunk.ChunkSectionsToRender sections, net.minecraft.client.renderer.feature.FeatureRenderDispatcher.PreparedFrame features,
                                com.mojang.renderpearl.api.commands.RenderPass pass, CallbackInfo info) {
        EntityPace.draw(pass);
    }

    @Redirect(require = 1, method = "submitBlockEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderDispatcher;submit(Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
    private void honeydusk$takeBlock(net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher dispatcher, net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState state,
                                     PoseStack poseStack, SubmitNodeCollector output, CameraRenderState camera) {
        EntityPace.take(state);
        try {
            dispatcher.submit(state, poseStack, output, camera);
        } finally {
            EntityPace.taken();
        }
    }

    @Inject(require = 1, method = "submitBlockEntities", at = @At("TAIL"))
    private void honeydusk$again(PoseStack poseStack, LevelRenderState state, SubmitNodeCollector output, CallbackInfo info) {
        EntityPace.again();
    }
}