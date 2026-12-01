package honeydusk.mixin;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.render.EntityPace;

@Mixin(BlockEntityRenderDispatcher.class)
abstract class EntityPaceBlockMixin {
    private static final String ASKED = "tryExtractRenderState(Lnet/minecraft/world/level/block/entity/BlockEntity;FLnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;Z";
    private static final String STATE = ")Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;";
    private static final String PLAIN = ASKED + STATE, CULLED = ASKED + "Lnet/minecraft/client/renderer/culling/Frustum;" + STATE;

    @Inject(require = 1, method = PLAIN, at = @At("HEAD"), cancellable = true)
    private void honeydusk$kept(BlockEntity block, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breaking, boolean everywhere,
                                CallbackInfoReturnable<BlockEntityRenderState> info) {
        if (!everywhere && EntityPace.keeps(block, breaking)) info.setReturnValue(null);
    }

    @Inject(require = 1, method = PLAIN, at = @At("RETURN"))
    private void honeydusk$posed(BlockEntity block, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breaking, boolean everywhere,
                                 CallbackInfoReturnable<BlockEntityRenderState> info) {
        if (!everywhere) EntityPace.posed(block, info.getReturnValue(), breaking);
    }

    @Inject(require = 0, method = CULLED, at = @At("HEAD"), cancellable = true)
    private void honeydusk$keptInView(BlockEntity block, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breaking, boolean everywhere, Frustum view,
                                      CallbackInfoReturnable<BlockEntityRenderState> info) {
        if (!everywhere && EntityPace.keeps(block, breaking)) info.setReturnValue(null);
    }

    @Inject(require = 0, method = CULLED, at = @At("RETURN"))
    private void honeydusk$posedInView(BlockEntity block, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breaking, boolean everywhere, Frustum view,
                                       CallbackInfoReturnable<BlockEntityRenderState> info) {
        if (!everywhere) EntityPace.posed(block, info.getReturnValue(), breaking);
    }
}