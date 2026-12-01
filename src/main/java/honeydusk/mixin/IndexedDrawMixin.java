package honeydusk.mixin;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.client.renderer.DynamicGpuData;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(DynamicGpuData.IndexedDraw.class)
abstract class IndexedDrawMixin {
    @Shadow @Final private int indexCount;
    @Shadow @Final private int instanceCount;
    @Shadow @Final private int firstIndex;
    @Shadow @Final private int baseVertex;
    @Shadow @Final private int baseInstance;

    @Overwrite
    public void write(ByteBuffer buffer) {
        if (!buffer.isDirect() || buffer.order() != ByteOrder.nativeOrder() || buffer.remaining() < 20) {
            buffer.putInt(indexCount).putInt(instanceCount).putInt(firstIndex).putInt(baseVertex).putInt(baseInstance);
            return;
        }
        long at = MemoryUtil.memAddress(buffer);
        MemoryUtil.memPutInt(at, indexCount);
        MemoryUtil.memPutInt(at + 4L, instanceCount);
        MemoryUtil.memPutInt(at + 8L, firstIndex);
        MemoryUtil.memPutInt(at + 12L, baseVertex);
        MemoryUtil.memPutInt(at + 16L, baseInstance);
        buffer.position(buffer.position() + 20);
    }
}