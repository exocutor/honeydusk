package honeydusk.mixin;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.BuriedBlocks;
import honeydusk.render.LeafCulling;
import honeydusk.visuals.Doors;

// Fabric API builds the blocks of the land with a renderer of its own, the same blocks and leaves are left out of it
@Pseudo
@Mixin(targets = "net.fabricmc.fabric.impl.client.indigo.renderer.render.AltModelBlockRendererImpl", remap = false)
abstract class BlocksBesideFabricMixin {
    @Shadow BlockState blockState;

    @Inject(method = "tesselateBlock", at = @At("HEAD"), cancellable = true, require = 0)
    private void honeydusk$inSight(@Coerce Object output, float x, float y, float z, BlockAndTintGetter level, BlockPos pos, BlockState state,
                                 BlockStateModel model, long seed, CallbackInfo info) {
        if (level instanceof RenderSectionRegion && (state.isSolidRender() ? ((BuriedBlocks) level).honeydusk$buried(pos) : Doors.hides(pos, state))) info.cancel();
    }

    @Redirect(method = "shouldCullFace", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockAndTintGetter;"
            + "getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState honeydusk$beside(BlockAndTintGetter level, BlockPos neighbor, Direction face) {
        return LeafCulling.beside(level, blockState, face, neighbor);
    }
}
