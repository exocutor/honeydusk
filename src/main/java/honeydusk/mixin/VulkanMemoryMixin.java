package honeydusk.mixin;

import com.mojang.renderpearl.backend.vulkan.VulkanBackend;
import org.lwjgl.util.vma.VmaAllocatorCreateInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// the card's memory comes in blocks, and a driver makes a whole block ready in the frame that first draws from it. A block of 256 MB halts that frame
@Mixin(VulkanBackend.class)
abstract class VulkanMemoryMixin {
    @Unique private static final long honeydusk$BLOCK = 32L << 20;

    @ModifyArg(require = 0, method = "createVma", index = 0, at = @At(value = "INVOKE",
            target = "Lorg/lwjgl/util/vma/Vma;vmaCreateAllocator(Lorg/lwjgl/util/vma/VmaAllocatorCreateInfo;Lorg/lwjgl/PointerBuffer;)I"))
    private static VmaAllocatorCreateInfo honeydusk$blocks(VmaAllocatorCreateInfo info) { return info.preferredLargeHeapBlockSize(honeydusk$BLOCK); }
}
