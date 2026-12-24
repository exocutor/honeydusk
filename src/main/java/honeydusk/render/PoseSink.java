package honeydusk.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

public final class PoseSink implements VertexConsumer, CubeVertices {
    private long memory = MemoryUtil.nmemAlloc(4096L * VERTEX_BYTES);
    private int room = 4096, vertices;
    // where the vertex being written begins
    private long vertex;
    private final Vector3f quadNormal = new Vector3f();

    public void clear() { vertices = 0; }

    public int vertices() { return vertices; }

    public long address() { return memory; }

    @Override
    public long honeydusk$reserve(int count) {
        if (vertices + count > room) {
            room = Math.max(vertices + count, room * 2);
            memory = MemoryUtil.nmemRealloc(memory, (long) room * VERTEX_BYTES);
        }
        long first = memory + (long) vertices * VERTEX_BYTES;
        vertices += count;
        return first;
    }

    @Override
    public long honeydusk$reserveBlock(int count) { return 0L; }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        vertex = honeydusk$reserve(1);
        MemoryUtil.memPutFloat(vertex, x);
        MemoryUtil.memPutFloat(vertex + 4L, y);
        MemoryUtil.memPutFloat(vertex + 8L, z);
        MemoryUtil.memPutInt(vertex + 12L, -1);
        MemoryUtil.memPutLong(vertex + 16L, 0L);
        MemoryUtil.memPutLong(vertex + 24L, 0L);
        MemoryUtil.memPutInt(vertex + 32L, 0);
        return this;
    }

    @Override
    public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float normalX, float normalY, float normalZ) {
        long at = honeydusk$reserve(1);
        MemoryUtil.memPutFloat(at, x);
        MemoryUtil.memPutFloat(at + 4L, y);
        MemoryUtil.memPutFloat(at + 8L, z);
        // the colour as the buffer keeps it: red first
        MemoryUtil.memPutInt(at + 12L, color & 0xFF00FF00 | color << 16 & 0xFF0000 | color >> 16 & 0xFF);
        MemoryUtil.memPutFloat(at + 16L, u);
        MemoryUtil.memPutFloat(at + 20L, v);
        MemoryUtil.memPutInt(at + 24L, overlay);
        MemoryUtil.memPutInt(at + 28L, light);
        MemoryUtil.memPutInt(at + 32L, part(normalX) | part(normalY) << 8 | part(normalZ) << 16);
    }

    @Override
    public VertexConsumer setColor(int red, int green, int blue, int alpha) {
        MemoryUtil.memPutInt(vertex + 12L, red & 0xFF | (green & 0xFF) << 8 | (blue & 0xFF) << 16 | alpha << 24);
        return this;
    }

    @Override
    public VertexConsumer setColor(int color) {
        // the colour as the buffer keeps it: red first
        MemoryUtil.memPutInt(vertex + 12L, color & 0xFF00FF00 | color << 16 & 0xFF0000 | color >> 16 & 0xFF);
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        MemoryUtil.memPutFloat(vertex + 16L, u);
        MemoryUtil.memPutFloat(vertex + 20L, v);
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        MemoryUtil.memPutInt(vertex + 24L, u & 0xFFFF | v << 16);
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        MemoryUtil.memPutInt(vertex + 28L, u & 0xFFFF | v << 16);
        return this;
    }

    @Override
    public VertexConsumer setUv3(float u, float v) { return this; }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        MemoryUtil.memPutInt(vertex + 32L, part(x) | part(y) << 8 | part(z) << 16);
        return this;
    }

    @Override
    public VertexConsumer setLineWidth(float width) { return this; }

    @Override
    public void putBakedQuad(PoseStack.Pose pose, BakedQuad quad, QuadInstance instance) {
        long at = honeydusk$reserve(4);
        var matrix = pose.pose();
        float m00 = matrix.m00(), m01 = matrix.m01(), m02 = matrix.m02();
        float m10 = matrix.m10(), m11 = matrix.m11(), m12 = matrix.m12();
        float m20 = matrix.m20(), m21 = matrix.m21(), m22 = matrix.m22();
        float m30 = matrix.m30(), m31 = matrix.m31(), m32 = matrix.m32();
        var normal = pose.transformNormal(quad.direction().getUnitVec3f(), quadNormal);
        int packed = part(normal.x()) | part(normal.y()) << 8 | part(normal.z()) << 16;
        int emission = quad.materialInfo().lightEmission(), overlay = instance.overlayCoords();
        for (int corner = 0; corner < 4; corner++) {
            var position = quad.position(corner);
            float x = position.x(), y = position.y(), z = position.z();
            long uv = quad.packedUV(corner);
            int color = Corners.color(instance, corner);
            MemoryUtil.memPutFloat(at, m00 * x + (m10 * y + (m20 * z + m30)));
            MemoryUtil.memPutFloat(at + 4L, m01 * x + (m11 * y + (m21 * z + m31)));
            MemoryUtil.memPutFloat(at + 8L, m02 * x + (m12 * y + (m22 * z + m32)));
            // the colour as the buffer keeps it: red first
            MemoryUtil.memPutInt(at + 12L, color & 0xFF00FF00 | color << 16 & 0xFF0000 | color >> 16 & 0xFF);
            MemoryUtil.memPutFloat(at + 16L, UVPair.unpackU(uv));
            MemoryUtil.memPutFloat(at + 20L, UVPair.unpackV(uv));
            MemoryUtil.memPutInt(at + 24L, overlay);
            MemoryUtil.memPutInt(at + 28L, emission == 0 ? instance.getLightCoords(corner) : instance.getLightCoordsWithEmission(corner, emission));
            MemoryUtil.memPutInt(at + 32L, packed);
            at += VERTEX_BYTES;
        }
    }

    private static int part(float value) {
        return (int) (Math.max(-1.0f, Math.min(1.0f, value)) * 127.0f) & 0xFF;
    }
}