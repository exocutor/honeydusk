package honeydusk.mixin;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import java.nio.ByteOrder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import honeydusk.render.CubeVertices;

@Mixin(BufferBuilder.class)
abstract class BufferBuilderMixin implements CubeVertices {
    @Shadow @Final private ByteBufferBuilder buffer;
    @Shadow private long vertexPointer;
    @Shadow private int vertices;
    @Shadow @Final private boolean entityFormat;
    @Shadow @Final private boolean blockFormat;
    @Shadow @Final private int vertexSize;
    @Shadow private int elementsToFill;
    @Shadow private boolean building;

    @Override
    public long honeydusk$reserve(int count) {
        if (!entityFormat || !building || vertexSize != VERTEX_BYTES || vertices != 0 && elementsToFill != 0
                || vertices + count >= 0xFFFFFF || ByteOrder.nativeOrder() != ByteOrder.LITTLE_ENDIAN) {
            return 0L;
        }
        long first = buffer.reserve(VERTEX_BYTES * count);
        vertices += count;
        vertexPointer = first + (long) VERTEX_BYTES * (count - 1);
        elementsToFill = 0;
        return first;
    }

    @Override
    public long honeydusk$reserveBlock(int count) {
        if (!blockFormat || !building || vertexSize != BLOCK_VERTEX_BYTES || vertices != 0 && elementsToFill != 0
                || vertices + count >= 0xFFFFFF || ByteOrder.nativeOrder() != ByteOrder.LITTLE_ENDIAN) {
            return 0L;
        }
        long first = buffer.reserve(BLOCK_VERTEX_BYTES * count);
        vertices += count;
        vertexPointer = first + (long) BLOCK_VERTEX_BYTES * (count - 1);
        elementsToFill = 0;
        return first;
    }
}