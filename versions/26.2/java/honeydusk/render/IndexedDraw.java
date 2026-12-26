package honeydusk.render;

import java.nio.ByteBuffer;

public record IndexedDraw(int indexCount, int instanceCount, int firstIndex, int baseVertex, int baseInstance) {
    // as a graphics card takes it
    void write(ByteBuffer into) { into.putInt(indexCount).putInt(instanceCount).putInt(firstIndex).putInt(baseVertex).putInt(baseInstance); }
}
