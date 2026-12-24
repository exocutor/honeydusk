package honeydusk.mixin;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import honeydusk.HoneyduskOptions;
import honeydusk.render.Corners;
import honeydusk.render.CubeVertices;

@Mixin(BufferBuilder.class)
abstract class BakedQuadWriteMixin implements VertexConsumer {
    @Unique private final Vector3f honeydusk$quadNormal = new Vector3f();

    @Override
    public void putBakedQuad(PoseStack.Pose pose, BakedQuad quad, QuadInstance instance) {
        if (!HoneyduskOptions.terrainBatching()) {
            VertexConsumer.super.putBakedQuad(pose, quad, instance);
            return;
        }
        long at = ((CubeVertices) this).honeydusk$reserve(4);
        if (at == 0L) {
            at = ((CubeVertices) this).honeydusk$reserveBlock(4);
            if (at == 0L) VertexConsumer.super.putBakedQuad(pose, quad, instance);
            else honeydusk$blockQuad(at, pose, quad, instance);
            return;
        }
        var matrix = pose.pose();
        float m00 = matrix.m00(), m01 = matrix.m01(), m02 = matrix.m02();
        float m10 = matrix.m10(), m11 = matrix.m11(), m12 = matrix.m12();
        float m20 = matrix.m20(), m21 = matrix.m21(), m22 = matrix.m22();
        float m30 = matrix.m30(), m31 = matrix.m31(), m32 = matrix.m32();
        var normal = pose.transformNormal(quad.direction().getUnitVec3f(), honeydusk$quadNormal);
        int packed = honeydusk$part(normal.x()) | honeydusk$part(normal.y()) << 8 | honeydusk$part(normal.z()) << 16;
        int emission = quad.materialInfo().lightEmission(), overlay = instance.overlayCoords();
        for (int vertex = 0; vertex < 4; vertex++) {
            var position = quad.position(vertex);
            float x = position.x(), y = position.y(), z = position.z();
            long uv = quad.packedUV(vertex);
            int color = Corners.color(instance, vertex);
            MemoryUtil.memPutFloat(at, m00 * x + (m10 * y + (m20 * z + m30)));
            MemoryUtil.memPutFloat(at + 4L, m01 * x + (m11 * y + (m21 * z + m31)));
            MemoryUtil.memPutFloat(at + 8L, m02 * x + (m12 * y + (m22 * z + m32)));
            // the colour as the buffer keeps it: red first
            MemoryUtil.memPutInt(at + 12L, color & 0xFF00FF00 | color << 16 & 0xFF0000 | color >> 16 & 0xFF);
            MemoryUtil.memPutFloat(at + 16L, UVPair.unpackU(uv));
            MemoryUtil.memPutFloat(at + 20L, UVPair.unpackV(uv));
            MemoryUtil.memPutInt(at + 24L, overlay);
            MemoryUtil.memPutInt(at + 28L, emission == 0 ? instance.getLightCoords(vertex) : instance.getLightCoordsWithEmission(vertex, emission));
            MemoryUtil.memPutInt(at + 32L, packed);
            at += CubeVertices.VERTEX_BYTES;
        }
    }

    @Unique
    private static void honeydusk$blockQuad(long at, PoseStack.Pose pose, BakedQuad quad, QuadInstance instance) {
        var matrix = pose.pose();
        float m00 = matrix.m00(), m01 = matrix.m01(), m02 = matrix.m02();
        float m10 = matrix.m10(), m11 = matrix.m11(), m12 = matrix.m12();
        float m20 = matrix.m20(), m21 = matrix.m21(), m22 = matrix.m22();
        float m30 = matrix.m30(), m31 = matrix.m31(), m32 = matrix.m32();
        int emission = quad.materialInfo().lightEmission();
        for (int vertex = 0; vertex < 4; vertex++) {
            var position = quad.position(vertex);
            float x = position.x(), y = position.y(), z = position.z();
            long uv = quad.packedUV(vertex);
            int color = Corners.color(instance, vertex);
            MemoryUtil.memPutFloat(at, m00 * x + (m10 * y + (m20 * z + m30)));
            MemoryUtil.memPutFloat(at + 4L, m01 * x + (m11 * y + (m21 * z + m31)));
            MemoryUtil.memPutFloat(at + 8L, m02 * x + (m12 * y + (m22 * z + m32)));
            MemoryUtil.memPutInt(at + 12L, color & 0xFF00FF00 | color << 16 & 0xFF0000 | color >> 16 & 0xFF);
            MemoryUtil.memPutFloat(at + 16L, UVPair.unpackU(uv));
            MemoryUtil.memPutFloat(at + 20L, UVPair.unpackV(uv));
            MemoryUtil.memPutInt(at + 24L, emission == 0 ? instance.getLightCoords(vertex) : instance.getLightCoordsWithEmission(vertex, emission));
            at += CubeVertices.BLOCK_VERTEX_BYTES;
        }
    }
    @Unique
    private static int honeydusk$part(float value) {
        return (int) (Math.max(-1.0f, Math.min(1.0f, value)) * 127.0f) & 0xFF;
    }
}