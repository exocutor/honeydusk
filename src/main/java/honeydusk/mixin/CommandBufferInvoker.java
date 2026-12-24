package honeydusk.mixin;

import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(VulkanCommandEncoder.class)
public interface CommandBufferInvoker {
    @Invoker("endCommandBuffer")
    void honeydusk$endCommandBuffer();
}
