package honeydusk.render;

import net.minecraft.client.renderer.chunk.SectionCompiler;

public final class SectionBounds {
    public static final long WHOLE = pack(-1, -1, -1, 17, 17, 17);

    private SectionBounds() {}

    public interface Access { long honeydusk$bounds(); }

    public static long of(SectionCompiler.Results results) {
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        for (var entry : results.renderedLayers.entrySet()) {
            var faces = Faces.of(entry.getValue(), entry.getKey());
            if (faces == null) return WHOLE;
            float[] low = new float[faces.shapes * 3], high = new float[faces.shapes * 3];
            for (int shape = 0, at = 0; shape < faces.shapes; shape++, at += 3) {
                faces.measureShape(shape);
                low[at] = least(faces.x);
                low[at + 1] = least(faces.y);
                low[at + 2] = least(faces.z);
                high[at] = most(faces.x);
                high[at + 1] = most(faces.y);
                high[at + 2] = most(faces.z);
            }
            for (int face = 0; face < faces.count; face++) {
                faces.place(face);
                int at = faces.shapeOf(face) * 3;
                minX = Math.min(minX, faces.placeX + low[at]);
                minY = Math.min(minY, faces.placeY + low[at + 1]);
                minZ = Math.min(minZ, faces.placeZ + low[at + 2]);
                maxX = Math.max(maxX, faces.placeX + high[at]);
                maxY = Math.max(maxY, faces.placeY + high[at + 1]);
                maxZ = Math.max(maxZ, faces.placeZ + high[at + 2]);
            }
        }
        if (minX > maxX) return WHOLE;
        return pack((int) Math.floor(minX), (int) Math.floor(minY), (int) Math.floor(minZ),
                (int) Math.ceil(maxX), (int) Math.ceil(maxY), (int) Math.ceil(maxZ));
    }

    static float least(float[] at) { return Math.min(Math.min(at[0], at[1]), Math.min(at[2], at[3])); }

    static float most(float[] at) { return Math.max(Math.max(at[0], at[1]), Math.max(at[2], at[3])); }

    private static long pack(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return part(minX) | part(minY) << 5 | part(minZ) << 10 | part(maxX) << 15 | part(maxY) << 20 | part(maxZ) << 25;
    }

    private static long part(int blocks) { return Math.clamp(blocks, -1, 17) + 1; }

    public static int side(long bounds, int side) { return (int) (bounds >> side * 5 & 31) - 1; }
}