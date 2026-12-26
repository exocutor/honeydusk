package honeydusk.mixin;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.render.OutOfSight;

// asked before a kept pose is looked for
@Mixin(value = BlockEntityRenderDispatcher.class, priority = 900)
abstract class CoverBlockMixin {
    private static final String ASKED = "tryExtractRenderState(Lnet/minecraft/world/level/block/entity/BlockEntity;FLnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;Z";
    private static final String STATE = ")Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;";
    private static final String PLAIN = ASKED + STATE, CULLED = ASKED + "Lnet/minecraft/client/renderer/culling/Frustum;" + STATE;

    @Shadow
    public abstract <E extends BlockEntity, S extends BlockEntityRenderState> BlockEntityRenderer<E, S> getRenderer(E block);

    @Inject(require = 1, method = PLAIN, at = @At("HEAD"), cancellable = true)
    private void honeydusk$behind(BlockEntity block, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breaking, boolean everywhere,
                                  CallbackInfoReturnable<BlockEntityRenderState> info) {
        if (!everywhere && breaking == null && OutOfSight.hides(block, getRenderer(block))) info.setReturnValue(null);
    }

    @Inject(require = 0, method = CULLED, at = @At("HEAD"), cancellable = true)
    private void honeydusk$behindInView(BlockEntity block, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breaking, boolean everywhere, Frustum view,
                                        CallbackInfoReturnable<BlockEntityRenderState> info) {
        if (!everywhere && breaking == null && OutOfSight.hides(block, getRenderer(block))) info.setReturnValue(null);
    }
}
