package honeydusk.packs.iris.mixin;

import com.mojang.renderpearl.backend.vulkan.VulkanDebug;
import honeydusk.packs.iris.Iris;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanDebug.Enabled.class)
public class MixinVulkanDebug {
	@Inject(method = {"beginDebugGroup", "endDebugGroup"}, at = @At("HEAD"), cancellable = true)
	private void iris$gateDebugGroups(CallbackInfo ci) {
		if (!Iris.getIrisConfig().areDebugOptionsEnabled()) {
			ci.cancel();
		}
	}
}
