package honeydusk.render;

import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

// the faces of a section's mesh as the game writes them: 32 bytes a face, then the shapes of the faces, each kept once.
// the bytes the game leaves free hold what the effects need: byte 3 the corners a mark passes by, byte 4 the mark, bytes 24 to 31 lamp tints
public final class Faces {
    private static final int CORNERS = 3, MARK = 4, SHAPE = 20;
    // the mark of a face that has none
    public static final int PLAIN = 255;

    public final int count;
    // faces of one shape differ only in where they stand
    public final int shapes;
    public final float[] x = new float[4], y = new float[4], z = new float[4];
    // where the middle of the loaded face is and which way it looks, once measured
    public float middleX, middleY, middleZ, normalX, normalY, normalZ;
    // where the placed face stands
    public float placeX, placeY, placeZ;
    private final ByteBuffer buffer;
    private final int base, face, shape, shapesAt;
    // of every shape once measured: its middle, its normal and the length of that
    private float[] measures;

    private Faces(ByteBuffer buffer, int count, int face, int shape) {
        this.buffer = buffer;
        this.count = count;
        this.face = face;
        this.shape = shape;
        base = buffer.position();
        shapesAt = base + count * face;
        shapes = (buffer.limit() - shapesAt) / shape;
    }

    public static Faces of(MeshData mesh, ChunkSectionLayer layer) {
        int vertices = mesh.drawState().vertexCount();
        if (vertices % 4 != 0) return null;
        var buffer = mesh.vertexBuffer().duplicate().order(ByteOrder.nativeOrder());
        int face = layer.vertexBufferFaceSize();
        return buffer.remaining() < vertices / 4 * face ? null : new Faces(buffer, vertices / 4, face, layer.vertexBufferBakedFaceSize());
    }

    public int shapeOf(int index) { return buffer.getInt(base + index * face + SHAPE); }

    public void place(int index) {
        int place = buffer.getInt(base + index * face);
        placeX = SectionBufferBuilder.unpackPositionChannel(place);
        placeY = SectionBufferBuilder.unpackPositionChannel(place >> 8);
        placeZ = SectionBufferBuilder.unpackPositionChannel(place >> 16);
    }

    public void load(int index) {
        place(index);
        corners(shapeOf(index), placeX, placeY, placeZ);
    }

    private void corners(int of, float fromX, float fromY, float fromZ) {
        int corner = shapesAt + of * shape;
        for (int each = 0; each < 4; each++, corner += shape / 4) {
            x[each] = fromX + buffer.getFloat(corner);
            y[each] = fromY + buffer.getFloat(corner + 4);
            z[each] = fromZ + buffer.getFloat(corner + 8);
        }
    }

    // loads a shape standing at the section's corner and works out its middle and its normal, whose length is twice the area
    public float measureShape(int of) {
        corners(of, 0.0f, 0.0f, 0.0f);
        middleX = (x[0] + x[1] + x[2] + x[3]) * 0.25f;
        middleY = (y[0] + y[1] + y[2] + y[3]) * 0.25f;
        middleZ = (z[0] + z[1] + z[2] + z[3]) * 0.25f;
        float ax = x[2] - x[0], ay = y[2] - y[0], az = z[2] - z[0], bx = x[3] - x[1], by = y[3] - y[1], bz = z[3] - z[1];
        normalX = ay * bz - az * by;
        normalY = az * bx - ax * bz;
        normalZ = ax * by - ay * bx;
        return (float) Math.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ);
    }

    // the same for a face where it stands, without its corners
    public float measure(int index) {
        if (measures == null) {
            measures = new float[shapes * 7];
            for (int of = 0, at = 0; of < shapes; of++) {
                float length = measureShape(of);
                measures[at++] = middleX;
                measures[at++] = middleY;
                measures[at++] = middleZ;
                measures[at++] = normalX;
                measures[at++] = normalY;
                measures[at++] = normalZ;
                measures[at++] = length;
            }
        }
        place(index);
        int at = shapeOf(index) * 7;
        middleX = placeX + measures[at];
        middleY = placeY + measures[at + 1];
        middleZ = placeZ + measures[at + 2];
        normalX = measures[at + 3];
        normalY = measures[at + 4];
        normalZ = measures[at + 5];
        return measures[at + 6];
    }

    public void mark(int index, int mark) { mark(index, mark, 15); }

    // marks the corners named by the bits, a face marked before keeps its first mark
    public void mark(int index, int mark, int corners) {
        int at = base + index * face;
        if (corners == 0 || (buffer.get(at + MARK) & 255) != PLAIN) return;
        buffer.put(at + CORNERS, (byte) (~corners & 15));
        buffer.put(at + MARK, (byte) mark);
    }

    // puts the faces in the order of their keys, next holds where the first face of each key goes
    public void order(byte[] keys, int[] next) {
        byte[] original = new byte[count * face];
        buffer.get(base, original);
        for (int index = 0; index < count; index++) buffer.put(base + next[keys[index] & 255]++ * face, original, index * face, face);
    }
}
