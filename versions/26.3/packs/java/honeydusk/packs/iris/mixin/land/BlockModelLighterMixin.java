package honeydusk.packs.iris.mixin.land;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.QuadInstance;
import honeydusk.packs.iris.shaderpack.materialmap.WorldRenderingSettings;
import honeydusk.packs.land.LandMarks;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Hands the soft shade of corners to packs in the alpha of the colour when they ask for it apart from the light.
 */
@Mixin(BlockModelLighter.class)
public class BlockModelLighterMixin {
	@WrapOperation(method = "prepareQuadAmbientOcclusion", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/QuadInstance;scaleColor(F)V"))
	private void packs$apart(QuadInstance quad, float light, Operation<Void> original) {
		if (!WorldRenderingSettings.INSTANCE.shouldUseSeparateAo() || !LandMarks.mine().building()) {
			original.call(quad, light);
			return;
		}
		for (int corner = 0; corner < 4; corner++) {
			quad.setColor(corner, ARGB.color(ARGB.red(quad.getColor(corner)), ARGB.gray(light)));
		}
	}
}
