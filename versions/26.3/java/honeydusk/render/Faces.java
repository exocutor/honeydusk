package honeydusk.render;

import com.mojang.blaze3d.vertex.MeshData;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

// the faces of a section's mesh as the game writes them: four whole vertices a face, a mark is the alpha of a vertex
public final class Faces {
    // the mark of a vertex that has none
    public static final int PLAIN = 255;

    public final int count;
    // every face has a shape of its own here
    public final int shapes;
    public final float[] x = new float[4], y = new float[4], z = new float[4];
    // where the middle of the loaded face is and which way it looks, once measured
    public float middleX, middleY, middleZ, normalX, normalY, normalZ;
    // a shape is kept where its face stands
    public final float placeX = 0.0f, placeY = 0.0f, placeZ = 0.0f;
    private final ByteBuffer buffer;
    private final BlockVertices layout;
    private final int base, stride;

    private Faces(ByteBuffer buffer, int count, BlockVertices layout) {
        this.buffer = buffer;
        this.count = count;
        shapes = count;
        this.layout = layout;
        base = buffer.position();
        stride = layout.stride();
    }

    public static Faces of(MeshData mesh, ChunkSectionLayer layer) {
        var state = mesh.drawState();
        var layout = BlockVertices.of(state.format());
        if (layout == null || state.vertexCount() % 4 != 0) return null;
        var buffer = mesh.vertexBuffer().duplicate().order(ByteOrder.nativeOrder());
        return buffer.remaining() < state.vertexCount() * layout.stride() ? null : new Faces(buffer, state.vertexCount() / 4, layout);
    }

    public int shapeOf(int index) { return index; }

    public void place(int index) {}

    public float measureShape(int of) { return measure(of); }

    public void load(int index) {
        int at = base + index * 4 * stride + layout.position();
        for (int each = 0; each < 4; each++, at += stride) {
            x[each] = buffer.getFloat(at);
            y[each] = buffer.getFloat(at + 4);
            z[each] = buffer.getFloat(at + 8);
        }
    }

    // loads a face and works out its middle and its normal, whose length is twice the face's area
    public float measure(int index) {
        load(index);
        middleX = (x[0] + x[1] + x[2] + x[3]) * 0.25f;
        middleY = (y[0] + y[1] + y[2] + y[3]) * 0.25f;
        middleZ = (z[0] + z[1] + z[2] + z[3]) * 0.25f;
        float ax = x[2] - x[0], ay = y[2] - y[0], az = z[2] - z[0], bx = x[3] - x[1], by = y[3] - y[1], bz = z[3] - z[1];
        normalX = ay * bz - az * by;
        normalY = az * bx - ax * bz;
        normalZ = ax * by - ay * bx;
        return (float) Math.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ);
    }

    public void mark(int index, int mark) { mark(index, mark, 15); }

    // marks the corners named by the bits, a corner marked before keeps its first mark
    public void mark(int index, int mark, int corners) {
        if (layout.color() < 0) return;
        int at = base + index * 4 * stride + layout.color() + 3;
        for (int each = 0; each < 4; each++, at += stride) {
            if ((corners & 1 << each) != 0 && (buffer.get(at) & 255) == PLAIN) buffer.put(at, (byte) mark);
        }
    }

    // puts the faces in the order of their keys, next holds where the first face of each key goes
    public void order(byte[] keys, int[] next) {
        int face = stride * 4;
        byte[] original = new byte[count * face];
        buffer.get(base, original);
        for (int index = 0; index < count; index++) buffer.put(base + next[keys[index] & 255]++ * face, original, index * face, face);
    }
}
