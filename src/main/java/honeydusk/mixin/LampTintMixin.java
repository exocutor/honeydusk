package honeydusk.mixin;

import com.mojang.blaze3d.vertex.QuadInstance;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.light.CornerShade;
import honeydusk.light.LampTints;

@Mixin(ModelBlockRenderer.class)
abstract class LampTintMixin {
    @Shadow @Final private QuadInstance quadInstance;

    @ModifyVariable(require = 1, method = "putQuadWithTint", at = @At("HEAD"), argsOnly = true)
    private BakedQuad honeydusk$creases(BakedQuad quad) {
        if (CornerShade.on()) CornerShade.deepen(quadInstance);
        return quad;
    }

    @Redirect(require = 1, method = "putQuadWithTint", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/BlockQuadOutput;put(FFFLnet/minecraft/client/resources/model/geometry/BakedQuad;Lcom/mojang/blaze3d/vertex/QuadInstance;)V"))
    private void honeydusk$lamps(BlockQuadOutput output, float x, float y, float z, BakedQuad quad, QuadInstance face, BlockQuadOutput same, float sameX, float sameY,
                               float sameZ, BlockAndTintGetter level, BlockState state, BlockPos pos) {
        LampTints.tint(pos, quad, face);
        output.put(x, y, z, quad, face);
    }
}
