package honeydusk.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.EntityPace;

@Mixin(LevelRenderer.class)
abstract class EntityPaceLevelMixin {
    @Shadow
    private EntityRenderState extractEntity(Entity entity, float partialTicks) { throw new AssertionError(); }

    @Redirect(require = 1, method = "extractVisibleEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;extractEntity(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"))
    private EntityRenderState honeydusk$posed(LevelRenderer renderer, Entity entity, float partialTicks) {
        EntityRenderState state = extractEntity(entity, partialTicks);
        EntityPace.posed(entity, state);
        return state;
    }

    @Inject(require = 1, method = "submitEntities", at = @At("HEAD"))
    private void honeydusk$begin(PoseStack poseStack, LevelRenderState state, SubmitNodeCollector output, CallbackInfo info) {
        var camera = state.cameraRenderState.pos;
        EntityPace.begin(output, camera.x(), camera.y(), camera.z());
    }

    @Redirect(require = 1, method = "submitEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"
                    + "Lnet/minecraft/client/renderer/state/level/CameraRenderState;DDDLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;)V"))
    private void honeydusk$take(EntityRenderDispatcher dispatcher, EntityRenderState state, CameraRenderState camera, double x, double y, double z,
                                PoseStack poseStack, SubmitNodeCollector output) {
        EntityPace.take(state);
        try {
            dispatcher.submit(state, camera, x, y, z, poseStack, output);
        } finally {
            EntityPace.taken();
        }
    }

    @Redirect(require = 1, method = "submitBlockEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderDispatcher;submit(Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;"
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
    private void honeydusk$takeBlock(BlockEntityRenderDispatcher dispatcher, BlockEntityRenderState state, PoseStack poseStack, SubmitNodeCollector output,
                                     CameraRenderState camera) {
        EntityPace.take(state);
        try {
            dispatcher.submit(state, poseStack, output, camera);
        } finally {
            EntityPace.taken();
        }
    }

    @Inject(require = 1, method = "submitBlockEntities", at = @At("TAIL"))
    private void honeydusk$again(PoseStack poseStack, LevelRenderState state, SubmitNodeStorage output, CallbackInfo info) {
        EntityPace.again();
    }
}
