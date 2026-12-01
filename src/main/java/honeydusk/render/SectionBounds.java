package honeydusk.render;

import java.nio.ByteOrder;
import net.minecraft.client.renderer.chunk.SectionCompiler;

public final class SectionBounds {
    public static final long WHOLE = pack(-1, -1, -1, 17, 17, 17);

    private SectionBounds() {}

    public interface Access { long honeydusk$bounds(); }

    public static long of(SectionCompiler.Results results) {
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        for (var mesh : results.renderedLayers.values()) {
            var state = mesh.drawState();
            var layout = BlockVertices.of(state.format());
            if (layout == null) return WHOLE;
            var buffer = mesh.vertexBuffer().duplicate().order(ByteOrder.nativeOrder());
            int vertices = state.vertexCount(), stride = layout.stride(), base = buffer.position() + layout.position();
            if (buffer.remaining() < vertices * stride) return WHOLE;
            for (int vertex = 0; vertex < vertices; vertex++) {
                int at = base + vertex * stride;
                float x = buffer.getFloat(at), y = buffer.getFloat(at + 4), z = buffer.getFloat(at + 8);
                minX = Math.min(minX, x);
                minY = Math.min(minY, y);
                minZ = Math.min(minZ, z);
                maxX = Math.max(maxX, x);
                maxY = Math.max(maxY, y);
                maxZ = Math.max(maxZ, z);
            }
        }
        if (minX > maxX) return WHOLE;
        return pack((int) Math.floor(minX), (int) Math.floor(minY), (int) Math.floor(minZ),
                (int) Math.ceil(maxX), (int) Math.ceil(maxY), (int) Math.ceil(maxZ));
    }

    private static long pack(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return part(minX) | part(minY) << 5 | part(minZ) << 10 | part(maxX) << 15 | part(maxY) << 20 | part(maxZ) << 25;
    }

    private static long part(int blocks) { return Math.clamp(blocks, -1, 17) + 1; }

    public static int side(long bounds, int side) { return (int) (bounds >> side * 5 & 31) - 1; }
}