package honeydusk.packs.iris.vulkan;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import honeydusk.packs.iris.mixin.FrontendDeviceAccessor;
import honeydusk.packs.iris.mixin.VulkanCommandEncoderAccessor;
import honeydusk.packs.iris.mixinterface.VulkanPipelineCacheAccess;
import honeydusk.packs.iris.samplers.SamplerHeapLayout;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkWriteDescriptorSet;

public class VulkanCommandBridge {
	public static VulkanDevice getDevice() {
		return (VulkanDevice) ((FrontendDeviceAccessor) RenderSystem.getDevice()).iris$getBackend();
	}

	public static VulkanCommandEncoder encoder() {
		return getDevice().createCommandEncoder();
	}

	public static VkCommandBuffer commandBuffer() {
		return encoder().commandBuffer();
	}

	static void bindDrawDescriptors(VkCommandBuffer command, int bindPoint, long pipelineLayout, long setLayout,
		VkWriteDescriptorSet.Buffer writes, MemoryStack stack) {
		long set = ((VulkanCommandEncoderAccessor) encoder()).iris$allocateDescriptorSet(setLayout);
		for (int i = writes.position(); i < writes.limit(); i++) {
			writes.get(i).dstSet(set);
		}
		VK10.vkUpdateDescriptorSets(command.getDevice(), writes, null);
		VK10.vkCmdBindDescriptorSets(command, bindPoint, pipelineLayout, SamplerHeapLayout.DRAW_DESCRIPTOR_SET, stack.longs(set), null);
	}

	public static long pipelineCache() {
		return ((VulkanPipelineCacheAccess) getDevice()).iris$getPipelineCache();
	}

	public static void deleteWhenDone(Runnable destructor) {
		encoder().queueForDestroy(destructor::run);
	}
}
