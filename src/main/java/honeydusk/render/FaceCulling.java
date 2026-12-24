package honeydusk.render;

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
            var faces = Faces.of(mesh, layer);
            if (faces == null || state.indexCount() != faces.count * 6) continue;
            if (groups == null) groups = new Groups(new int[LAYERS * GROUPS], new int[LAYERS * GROUPS][], new int[LAYERS]);
            var distant = (Object) results instanceof FarLeaves.Marks marks ? marks.honeydusk$farLeaves(layer.ordinal()) : null;
            reorder(faces, distant, groups, layer.ordinal() * GROUPS);
        }
        return groups;
    }

    private static void reorder(Faces faces, BitSet distant, Groups groups, int groupBase) {
        int quads = faces.count;
        byte[] keys = new byte[quads];
        int[] next = new int[GROUPS * SLOTS + 1];
        boolean ordered = true;
        int previous = 0;
        var directions = new Directions(faces);
        for (int quad = 0; quad < quads; quad++) {
            int group = directions.of(quad);
            int key = group * SLOTS + directions.bucket(quad) + (group != UNASSIGNED && distant != null && distant.get(quad) ? BUCKETS : 0);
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
        if (!ordered) faces.order(keys, next);
    }

    // which way every shape of a mesh looks, and the plane it lies in
    static final class Directions {
        private final Faces faces;
        private final byte[] groups;
        private final float[] planes;

        Directions(Faces faces) {
            this.faces = faces;
            groups = new byte[faces.shapes];
            planes = new float[faces.shapes];
            for (int shape = 0; shape < groups.length; shape++) {
                // the quad's diagonals give a normal that tolerates one collapsed edge
                float length = faces.measureShape(shape), limit = 0.999f * length;
                int group = UNASSIGNED;
                if (!(length > 1.0e-6f)) {
                    groups[shape] = UNASSIGNED;
                    continue;
                }
                if (Math.abs(faces.normalX) >= limit && planar(faces.x)) {
                    group = faces.normalX > 0 ? EAST : WEST;
                    planes[shape] = faces.x[0];
                } else if (Math.abs(faces.normalY) >= limit && planar(faces.y)) {
                    group = faces.normalY > 0 ? UP : DOWN;
                    planes[shape] = faces.y[0];
                } else if (Math.abs(faces.normalZ) >= limit && planar(faces.z)) {
                    group = faces.normalZ > 0 ? SOUTH : NORTH;
                    planes[shape] = faces.z[0];
                }
                groups[shape] = (byte) group;
            }
        }

        int of(int quad) { return groups[faces.shapeOf(quad)]; }

        int bucket(int quad) {
            int shape = faces.shapeOf(quad), group = groups[shape];
            if (group == UNASSIGNED) return 0;
            faces.place(quad);
            float place = group == UP || group == DOWN ? faces.placeY : group == EAST || group == WEST ? faces.placeX : faces.placeZ;
            return Math.clamp((int) Math.floor(place + planes[shape] + 1.0f), 0, BUCKETS - 1);
        }

        private static boolean planar(float[] at) { return SectionBounds.most(at) - SectionBounds.least(at) < 1.0e-4f; }
    }
}
