package honeydusk.packs.iris.mixin;

import honeydusk.packs.iris.shadows.ShadowRenderingState;
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractSignRenderer.class)
public abstract class AbstractSignRendererMixin {
	// maDU59_ was here =D
	// Sign text does not need to be rendered during the shadow pass as it's not visible in the shadow anyway
	@Inject(method = "submitSignText", at = @At("HEAD"), cancellable = true)
	public void fism$cancelSignTextRendering(CallbackInfo ci) {
		if (ShadowRenderingState.areShadowsCurrentlyBeingRendered())
			ci.cancel();
	}
}
