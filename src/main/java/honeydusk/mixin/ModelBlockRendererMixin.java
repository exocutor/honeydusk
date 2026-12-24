package honeydusk.mixin;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.render.LeafCulling;

// asked for every side of every block, so these stand in for a call of the game's and make no objects
@Mixin(ModelBlockRenderer.class)
abstract class ModelBlockRendererMixin {
    private static final String BESIDE = "Lnet/minecraft/client/renderer/block/BlockAndTintGetter;getBlockState(Lnet/minecraft/core/BlockPos;)"
            + "Lnet/minecraft/world/level/block/state/BlockState;";

    @Group(name = "honeydusk$beside", min = 1, max = 2)
    @Redirect(method = "shouldRenderFace(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;"
            + "Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;Lnet/minecraft/core/BlockPos;)Z",
            at = @At(value = "INVOKE", target = BESIDE))
    private BlockState honeydusk$beside(BlockAndTintGetter level, BlockPos neighbor, BlockAndTintGetter same, BlockState state, Direction face) {
        return LeafCulling.beside(level, state, face, neighbor);
    }

    // the form NeoForge has beside that one
    @Group(name = "honeydusk$beside", min = 1, max = 2)
    @Redirect(method = "shouldRenderFace(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;Lnet/minecraft/core/BlockPos;)Z",
            at = @At(value = "INVOKE", target = BESIDE))
    private BlockState honeydusk$besideAt(BlockAndTintGetter level, BlockPos neighbor, BlockAndTintGetter same, BlockPos pos, BlockState state, Direction face) {
        return LeafCulling.beside(level, state, face, neighbor);
    }
}
