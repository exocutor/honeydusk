package honeydusk.mixin;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.render.BuriedBlocks;
import honeydusk.visuals.Doors;

// a solid block with solid ones all around is left out of the land, and so is a door that is swinging, which is drawn on its own until it comes to rest
// Fabric API needs this call for itself, so it goes first. NeoForge has a second method of the name, the star takes both
@Mixin(value = SectionCompiler.class, priority = 900)
abstract class MeshedBlocksMixin {
    @Redirect(method = "compile*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock("
            + "Lnet/minecraft/client/renderer/block/BlockQuadOutput;FFFLnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;J)V"))
    private void honeydusk$inSight(ModelBlockRenderer renderer, BlockQuadOutput output, float x, float y, float z, BlockAndTintGetter level,
                                 BlockPos pos, BlockState state, BlockStateModel model, long seed) {
        if (state.isSolidRender() ? level instanceof BuriedBlocks region && region.honeydusk$buried(pos) : Doors.hides(pos, state)) return;
        renderer.tesselateBlock(output, x, y, z, level, pos, state, model, seed);
    }
}
