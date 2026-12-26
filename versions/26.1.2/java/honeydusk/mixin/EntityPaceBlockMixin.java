package honeydusk.mixin;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.burden.Bearer;
import honeydusk.burden.Ledger;
import honeydusk.render.EntityPace;

@Mixin(BlockEntityRenderDispatcher.class)
abstract class EntityPaceBlockMixin {
    @Shadow private Vec3 cameraPos;

    @Shadow
    public abstract <E extends BlockEntity, S extends BlockEntityRenderState> BlockEntityRenderer<E, S> getRenderer(E block);

    private static final String ASKED = "tryExtractRenderState(Lnet/minecraft/world/level/block/entity/BlockEntity;FLnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;";
    private static final String STATE = ")Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;";
    private static final String PLAIN = ASKED + STATE, CULLED = ASKED + "Lnet/minecraft/client/renderer/culling/Frustum;" + STATE;

    @Inject(require = 1, method = PLAIN, at = @At("HEAD"), cancellable = true)
    private void honeydusk$kept(BlockEntity block, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breaking, CallbackInfoReturnable<BlockEntityRenderState> info) {
        if (EntityPace.keeps(block, breaking, honeydusk$near(block))) info.setReturnValue(null);
    }

    @Inject(require = 1, method = PLAIN, at = @At("RETURN"))
    private void honeydusk$posed(BlockEntity block, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breaking, CallbackInfoReturnable<BlockEntityRenderState> info) {
        EntityPace.posed(block, info.getReturnValue(), breaking);
    }

    @Inject(require = 0, method = CULLED, at = @At("HEAD"), cancellable = true)
    private void honeydusk$keptInView(BlockEntity block, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breaking, Frustum view,
                                      CallbackInfoReturnable<BlockEntityRenderState> info) {
        if (Ledger.fine) Ledger.turn(block);
        if (EntityPace.keeps(block, breaking, honeydusk$near(block))) info.setReturnValue(null);
    }

    @Inject(require = 0, method = CULLED, at = @At("RETURN"))
    private void honeydusk$posedInView(BlockEntity block, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breaking, Frustum view,
                                       CallbackInfoReturnable<BlockEntityRenderState> info) {
        if (Ledger.fine && info.getReturnValue() != null) ((Bearer) info.getReturnValue()).honeydusk$thing(Ledger.of(block));
        EntityPace.posed(block, info.getReturnValue(), breaking);
    }

    // a block farther than its kind is drawn at is left out by the game, kept or not
    @Unique
    private boolean honeydusk$near(BlockEntity block) {
        var renderer = getRenderer(block);
        return renderer != null && renderer.shouldRender(block, cameraPos);
    }
}
