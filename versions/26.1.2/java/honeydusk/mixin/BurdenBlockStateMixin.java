package honeydusk.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import honeydusk.burden.Bearer;
import honeydusk.burden.Ledger;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BlockEntityRenderDispatcher.class, priority = 900)
abstract class BurdenBlockStateMixin {
    private static final String ASKED = "tryExtractRenderState(Lnet/minecraft/world/level/block/entity/BlockEntity;FLnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;"
            + ")Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;";

    @Inject(require = 0, method = ASKED, at = @At("HEAD"))
    private void honeydusk$next(BlockEntity block, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breaking, CallbackInfoReturnable<BlockEntityRenderState> result) {
        if (Ledger.fine) Ledger.turn(block);
    }

    @Inject(require = 0, method = ASKED, at = @At("RETURN"))
    private void honeydusk$state(BlockEntity block, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breaking, CallbackInfoReturnable<BlockEntityRenderState> result) {
        if (Ledger.fine && result.getReturnValue() != null) ((Bearer) result.getReturnValue()).honeydusk$thing(Ledger.of(block));
    }

    @Inject(require = 0, method = "submit", at = @At("HEAD"))
    private void honeydusk$submits(BlockEntityRenderState state, PoseStack poses, SubmitNodeCollector nodes, CameraRenderState camera, CallbackInfo info) { if (Ledger.fine) Ledger.follow(state); }
}
