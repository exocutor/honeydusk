package honeydusk.packs.iris.mixinterface;

import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import honeydusk.packs.iris.vulkan.VulkanTextureState;
import honeydusk.packs.iris.vulkan.VulkanWorldCommands;

public interface VulkanWorldPassAccess {
	RenderPassBackend iris$createRenderPass(RenderPassDescriptor descriptor);

	void iris$setWorldPass(VulkanWorldCommands pass);

	void iris$setTextureState(VulkanTextureState textures);
}
