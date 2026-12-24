package honeydusk.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.visuals.BodyShadows;

// chests, beds and the like are darker in the shade, as the land about them is
@Mixin(BlockEntityRenderDispatcher.class)
abstract class BlockShadeMixin {
    @Inject(method = "submit", at = @At("HEAD"), require = 0)
    private void honeydusk$shaded(BlockEntityRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo info) {
        state.lightCoords = BodyShadows.shaded(state.lightCoords, state.blockPos);
    }
}
