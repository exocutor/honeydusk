package honeydusk.render;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.lwjgl.system.MemoryUtil;

public final class SpriteVertices {
    private final int size, place, picture, tint, light;
    private long start, at;
    private int room, stride;
    public static final int WIDEST = 48;

    private SpriteVertices(int size, int place, int picture, int tint, int light) {
        this.size = size;
        this.place = place;
        this.picture = picture;
        this.tint = tint;
        this.light = light;
    }

    public static SpriteVertices of(VertexFormat format) {
        int size = format.getVertexSize();
        if (size != 28 || ByteOrder.nativeOrder() != ByteOrder.LITTLE_ENDIAN) return null;
        try (var bytes = new ByteBufferBuilder(size * 4)) {
            var builder = Draw.builder(bytes, format, true);
            for (int corner = 0; corner < 4; corner++) builder.addVertex(1.0f, 2.0f, 3.0f).setUv(4.0f, 5.0f).setColor(0x80402010).setLight(0x00F000A0);
            try (var mesh = builder.buildOrThrow()) {
                ByteBuffer data = mesh.vertexBuffer();
                int base = data.position(), place = -1, picture = -1, tint = -1, light = -1;
                for (int offset = 0; offset + 4 <= size; offset += 4) {
                    int word = data.getInt(base + offset);
                    if (word == Float.floatToRawIntBits(1.0f) && offset + 12 <= size && data.getFloat(base + offset + 4) == 2.0f
                            && data.getFloat(base + offset + 8) == 3.0f) {
                        place = offset;
                    } else if (word == Float.floatToRawIntBits(4.0f) && offset + 8 <= size && data.getFloat(base + offset + 4) == 5.0f) {
                        picture = offset;
                    } else if (word == 0x80102040) {
                        tint = offset;
                    } else if (word == 0x00F000A0) {
                        light = offset;
                    }
                }
                return place < 0 || picture < 0 || tint < 0 || light < 0 ? null : new SpriteVertices(size, place, picture, tint, light);
            }
        }
    }

    // a vertex takes as many bytes as asked for, what is past its own is left empty
    public void begin(int vertices, int bytes) {
        stride = Math.clamp(bytes, size, WIDEST);
        if (vertices > room) {
            if (start != 0L) MemoryUtil.nmemFree(start);
            room = vertices + 1024;
            start = MemoryUtil.nmemAlloc((long) room * WIDEST);
        }
        at = start;
    }

    public void put(float x, float y, float z, float u, float v, int argb, int lit) {
        if (at - start >= (long) room * stride) return;
        long vertex = at;
        MemoryUtil.memPutFloat(vertex + place, x);
        MemoryUtil.memPutFloat(vertex + place + 4L, y);
        MemoryUtil.memPutFloat(vertex + place + 8L, z);
        MemoryUtil.memPutFloat(vertex + picture, u);
        MemoryUtil.memPutFloat(vertex + picture + 4L, v);
        // the tint as the buffer keeps it: red first
        MemoryUtil.memPutInt(vertex + tint, argb & 0xFF00FF00 | argb << 16 & 0xFF0000 | argb >> 16 & 0xFF);
        MemoryUtil.memPutInt(vertex + light, lit);
        for (int past = size; past < stride; past += 4) MemoryUtil.memPutInt(vertex + past, 0);
        at = vertex + stride;
    }

    public int stride() { return stride; }

    public ByteBuffer written() { return MemoryUtil.memByteBuffer(start, (int) (at - start)); }
}