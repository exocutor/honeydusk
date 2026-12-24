package honeydusk.packs.iris.mixin.land;

import honeydusk.packs.land.LandFormat;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
	// every section is built anew from here on, so this is when the faces may start or stop carrying marks
	@Inject(method = "invalidateCompiledGeometry", at = @At("HEAD"))
	private void packs$settle(CallbackInfo ci) {
		LandFormat.settle();
	}
}
