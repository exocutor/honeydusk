package honeydusk.packs.iris.mixin.land;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import honeydusk.packs.PackState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// a pack has programs for one way to draw the land, so the game's debug keys for other ways rest
@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {
	@ModifyExpressionValue(method = "extract", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;multiDrawIndirect:Z"))
	private boolean packs$multiDraw(boolean wanted) {
		return wanted || PackState.drawing;
	}

	@ModifyExpressionValue(method = "extract", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;wireframe:Z"))
	private boolean packs$wireframe(boolean wanted) {
		return wanted && !PackState.drawing;
	}
}
