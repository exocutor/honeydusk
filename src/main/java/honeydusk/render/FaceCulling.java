package honeydusk.render;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.BitSet;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.SectionMesh;
import honeydusk.HoneyduskOptions;

public final class FaceCulling {
    // group order: up, north, west, quads that face no single axis, east, south, down
    public static final int GROUPS = 7;
    public static final int UP = 0, NORTH = 1, WEST = 2, UNASSIGNED = 3, EAST = 4, SOUTH = 5, DOWN = 6;
    // plane buckets of one direction
    public static final int BUCKETS = 18;
    private static final int LAYERS = ChunkSectionLayer.values().length;
    public static final int SLOTS = 2 * BUCKETS;
    // directions with fewer quads than this, all needed by every view, are drawn whole
    private static final int MIN_SPLIT = 12;

    private FaceCulling() {}

    public interface Access {
        Groups honeydusk$groups();

        SectionMesh.SectionDraw honeydusk$opaqueDraw(int layer);

        TerrainBatches.Plan honeydusk$plan();

        void honeydusk$plan(TerrainBatches.Plan plan);
    }

    public record Groups(int[] counts, int[][] starts, int[] totals) {}

    public static boolean positive(int group) { return group == UP || group == EAST || group == SOUTH; }

    public static Groups group(SectionCompiler.Results results) {
        if (!HoneyduskOptions.faceCulling()) return null;
        Groups groups = null;
        for (var entry : results.renderedLayers.entrySet()) {
            var layer = entry.getKey();
            if (layer.translucent()) continue;
            var mesh = entry.getValue();
            var state = mesh.drawState();
            var layout = BlockVertices.of(state.format());
            int vertices = state.vertexCount();
            if (layout == null || vertices % 4 != 0 || state.indexCount() != vertices / 4 * 6) continue;
            if (groups == null) groups = new Groups(new int[LAYERS * GROUPS], new int[LAYERS * GROUPS][], new int[LAYERS]);
            var distant = (Object) results instanceof FarLeaves.Marks marks ? marks.honeydusk$farLeaves(layer.ordinal()) : null;
            if (!reorder(mesh.vertexBuffer(), layout.stride(), layout.position(), vertices / 4, distant, groups,
                    layer.ordinal() * GROUPS)) return null;
        }
        return groups;
    }

    private static boolean reorder(ByteBuffer source, int stride, int offset, int quads, BitSet distant, Groups groups,
                                   int groupBase) {
        var buffer = source.duplicate().order(ByteOrder.nativeOrder());
        int base = buffer.position();
        int quadBytes = stride * 4;
        if (buffer.remaining() < quads * quadBytes) return false;
        byte[] keys = new byte[quads];
        int[] next = new int[GROUPS * SLOTS + 1];
        boolean ordered = true;
        int previous = 0;
        for (int quad = 0; quad < quads; quad++) {
            int key = key(buffer, base + quad * quadBytes + offset, stride);
            int group = key / BUCKETS;
            key = group * SLOTS + key % BUCKETS + (group != UNASSIGNED && distant != null && distant.get(quad) ? BUCKETS : 0);
            keys[quad] = (byte) key;
            next[key + 1]++;
            ordered &= key >= previous;
            previous = key;
        }
        for (int key = 0; key < GROUPS * SLOTS; key++) next[key + 1] += next[key];
        for (int group = 0; group < GROUPS; group++) {
            int first = next[group * SLOTS];
            int count = next[(group + 1) * SLOTS] - first;
            groups.counts[groupBase + group] = count;
            groups.totals[groupBase / GROUPS] += count;
            boolean everyView = next[group * SLOTS + BUCKETS] - first == count;
            if (group == UNASSIGNED || count < MIN_SPLIT && everyView) continue;
            int[] starts = new int[SLOTS + 1];
            for (int slot = 0; slot <= SLOTS; slot++) starts[slot] = next[group * SLOTS + slot] - first;
            groups.starts[groupBase + group] = starts;
        }
        if (ordered) return true;
        byte[] original = new byte[quads * quadBytes];
        buffer.get(base, original);
        for (int quad = 0; quad < quads; quad++) {
            buffer.put(base + next[keys[quad] & 255]++ * quadBytes, original, quad * quadBytes, quadBytes);
        }
        return true;
    }

    static int facing(ByteBuffer buffer, int at, int stride) { return key(buffer, at, stride) / BUCKETS; }

    private static int key(ByteBuffer buffer, int at, int stride) {
        float x0 = buffer.getFloat(at), y0 = buffer.getFloat(at + 4), z0 = buffer.getFloat(at + 8);
        float x1 = buffer.getFloat(at + stride), y1 = buffer.getFloat(at + stride + 4), z1 = buffer.getFloat(at + stride + 8);
        float x2 = buffer.getFloat(at + 2 * stride), y2 = buffer.getFloat(at + 2 * stride + 4), z2 = buffer.getFloat(at + 2 * stride + 8);
        float x3 = buffer.getFloat(at + 3 * stride), y3 = buffer.getFloat(at + 3 * stride + 4), z3 = buffer.getFloat(at + 3 * stride + 8);
        // the quad's diagonals give a normal that tolerates one collapsed edge
        float ax = x2 - x0, ay = y2 - y0, az = z2 - z0;
        float bx = x3 - x1, by = y3 - y1, bz = z3 - z1;
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        float length = nx * nx + ny * ny + nz * nz;
        if (!(length > 1.0e-12f)) return UNASSIGNED * BUCKETS;
        float limit = 0.999f * 0.999f * length;
        if (nx * nx >= limit && planar(x0, x1, x2, x3)) return (nx > 0 ? EAST : WEST) * BUCKETS + bucket(x0);
        if (ny * ny >= limit && planar(y0, y1, y2, y3)) return (ny > 0 ? UP : DOWN) * BUCKETS + bucket(y0);
        if (nz * nz >= limit && planar(z0, z1, z2, z3)) return (nz > 0 ? SOUTH : NORTH) * BUCKETS + bucket(z0);
        return UNASSIGNED * BUCKETS;
    }

    private static int bucket(float plane) {
        return Math.clamp((int) Math.floor(plane + 1.0f), 0, BUCKETS - 1);
    }

    private static boolean planar(float a, float b, float c, float d) {
        float low = Math.min(Math.min(a, b), Math.min(c, d));
        float high = Math.max(Math.max(a, b), Math.max(c, d));
        return high - low < 1.0e-4f;
    }
}
