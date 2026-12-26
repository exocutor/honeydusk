package honeydusk.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.function.Consumer;

// a table that is written anew when its stamp has moved on, into the buffer that has rested longest
final class LandTable {
    // the shaders read a table to the end of its last row
    static final int ROW_BYTES = LandCommands.ACROSS * LandCommands.WORDS * 4;

    private final String name;
    private final int usage;
    private final GpuBuffer[] buffers = new GpuBuffer[3];
    private ByteBuffer data = ByteBuffer.allocateDirect(4096).order(ByteOrder.nativeOrder());
    private int at, stamp = -1;

    LandTable(String name, int usage) {
        this.name = name;
        this.usage = usage;
    }

    GpuBufferSlice slice() { return buffers[at].slice(); }

    boolean write(int stamp, int bytes, Consumer<ByteBuffer> writer) {
        if (stamp == this.stamp && buffers[at] != null) return false;
        this.stamp = stamp;
        at = (at + 1) % buffers.length;
        if (data.capacity() < bytes) data = ByteBuffer.allocateDirect(bytes * 3 / 2).order(ByteOrder.nativeOrder());
        data.clear().limit(bytes);
        writer.accept(data);
        data.position(0).limit(bytes);
        if (buffers[at] == null || buffers[at].size() < bytes) {
            if (buffers[at] != null) buffers[at].close();
            buffers[at] = Draw.buffer("Honeydusk land " + name, usage | GpuBuffer.USAGE_COPY_DST, (Math.max(bytes * 3 / 2, 1) + ROW_BYTES - 1) / ROW_BYTES * ROW_BYTES);
        }
        if (bytes > 0) RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffers[at].slice(0L, bytes), data);
        return true;
    }
}
