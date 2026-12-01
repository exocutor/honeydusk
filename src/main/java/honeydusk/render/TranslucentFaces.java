package honeydusk.render;

import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.pipeline.IndexType;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import honeydusk.HoneyduskOptions;

public final class TranslucentFaces {
    private static volatile double cameraX, cameraY, cameraZ;
    private static volatile boolean cameraKnown;

    private TranslucentFaces() {}

    public interface Sorted {
        byte[] honeydusk$facings();
        long honeydusk$origin();
        void honeydusk$facings(byte[] facings, long origin);

        int honeydusk$leftOut();
        void honeydusk$leftOut(int groups);
    }

    public static void camera(double x, double y, double z) {
        cameraX = x;
        cameraY = y;
        cameraZ = z;
        cameraKnown = true;
    }

    public static int awayFrom(double x, double y, double z) {
        int groups = 0;
        if (y < -1.0) groups |= 1 << FaceCulling.UP;
        if (y > 17.0) groups |= 1 << FaceCulling.DOWN;
        if (x < -1.0) groups |= 1 << FaceCulling.EAST;
        if (x > 17.0) groups |= 1 << FaceCulling.WEST;
        if (z < -1.0) groups |= 1 << FaceCulling.SOUTH;
        if (z > 17.0) groups |= 1 << FaceCulling.NORTH;
        return groups;
    }

    public static void mark(SectionPos section, SectionCompiler.Results results) {
        if (!HoneyduskOptions.translucentFaceCulling() || results == null) return;
        var mesh = results.renderedLayers.get(ChunkSectionLayer.TRANSLUCENT);
        if (mesh == null || !((Object) results.transparencyState instanceof Sorted sorted)) return;
        var state = mesh.drawState();
        var layout = BlockVertices.of(state.format());
        if (layout == null || state.vertexCount() % 4 != 0) return;
        var buffer = mesh.vertexBuffer().duplicate().order(ByteOrder.nativeOrder());
        int quads = state.vertexCount() / 4, stride = layout.stride(), base = buffer.position() + layout.position();
        if (buffer.remaining() < quads * 4 * stride) return;
        byte[] facings = new byte[quads];
        for (int quad = 0; quad < quads; quad++) facings[quad] = (byte) FaceCulling.facing(buffer, base + quad * 4 * stride, stride);
        sorted.honeydusk$facings(facings, BlockPos.asLong(section.minBlockX(), section.minBlockY(), section.minBlockZ()));
        var indices = mesh.indexBuffer();
        if (indices != null) leaveOut(indices, results.transparencyState);
    }

    public static void leaveOut(ByteBuffer indices, MeshData.SortState state) {
        if (!((Object) state instanceof Sorted sorted)) return;
        byte[] facings = sorted.honeydusk$facings();
        if (facings == null || !cameraKnown) return;
        long origin = sorted.honeydusk$origin();
        int away = awayFrom(cameraX - BlockPos.getX(origin), cameraY - BlockPos.getY(origin), cameraZ - BlockPos.getZ(origin));
        sorted.honeydusk$leftOut(away);
        if (away == 0) return;
        var buffer = indices.duplicate().order(ByteOrder.nativeOrder());
        boolean wide = state.indexType() == IndexType.INT;
        int size = wide ? 4 : 2, start = buffer.position();
        int quads = Math.min(facings.length, buffer.remaining() / (6 * size));
        for (int quad = 0; quad < quads; quad++) {
            int at = start + quad * 6 * size;
            int first = wide ? buffer.getInt(at) : buffer.getShort(at) & 0xFFFF;
            int source = first / 4;
            if (source >= facings.length || (away & 1 << facings[source]) == 0) continue;
            for (int corner = 1; corner < 6; corner++) {
                if (wide) buffer.putInt(at + corner * size, first);
                else buffer.putShort(at + corner * size, (short) first);
            }
        }
    }
}