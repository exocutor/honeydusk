package honeydusk.mixin;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.render.LeafCulling;

@Mixin(ModelBlockRenderer.class)
abstract class ModelBlockRendererMixin {
    @Inject(method = "shouldRenderFace(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;"
            + "Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;Lnet/minecraft/core/BlockPos;)Z",
            at = @At("RETURN"), cancellable = true)
    private void honeydusk$buriedLeaves(BlockAndTintGetter level, BlockState state, Direction face, BlockPos neighbor,
                                      CallbackInfoReturnable<Boolean> shown) {
        if (shown.getReturnValueZ() && LeafCulling.hidden(level, state, face, neighbor)) shown.setReturnValue(false);
    }

    @Inject(method = "shouldRenderFace(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;Lnet/minecraft/core/BlockPos;)Z",
            at = @At("RETURN"), cancellable = true, require = 0)
    private void honeydusk$buriedLeavesAt(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction face, BlockPos neighbor,
                                        CallbackInfoReturnable<Boolean> shown) {
        if (shown.getReturnValueZ() && LeafCulling.hidden(level, state, face, neighbor)) shown.setReturnValue(false);
    }
}
