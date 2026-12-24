package honeydusk.packs.iris.mixin;

import honeydusk.packs.iris.shadows.ShadowRenderingState;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
	// maDU59_ was here =D
	// Enchantment glint does not need to be rendered during the shadow pass as it's not visible in the shadow anyway
	@Inject(method = "hasFoil", at = @At("HEAD"), cancellable = true)
	private void fism$cancelGlintRendering(CallbackInfoReturnable<Boolean> cir) {
		if (ShadowRenderingState.areShadowsCurrentlyBeingRendered())
			cir.setReturnValue(false);
	}
}
