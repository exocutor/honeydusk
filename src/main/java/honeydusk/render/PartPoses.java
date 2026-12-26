package honeydusk.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Math;
import org.lwjgl.system.MemoryUtil;
import honeydusk.mixin.PoseAccess;

// where the parts of a model stand, worked out in one flat array. each step rounds as the game's own matrices do, so both put a corner in the same place
final class PartPoses {
    // three columns that turn, one that moves, three that turn the directions, and whether those keep their length
    private static final int STEP = 22;
    private static float[] poses = new float[STEP * 16];
    // the last turns asked for, each with its sine and cosine: the limbs of a crowd share most of them
    private static final int TURNS = 4096;
    private static final int[] ASKED = new int[TURNS];
    private static final float[] SINES = new float[TURNS], COSINES = new float[TURNS];

    private PartPoses() {}

    static void root(PoseStack.Pose pose) {
        var at = poses;
        var matrix = pose.pose();
        at[0] = matrix.m00();
        at[1] = matrix.m01();
        at[2] = matrix.m02();
        at[3] = matrix.m10();
        at[4] = matrix.m11();
        at[5] = matrix.m12();
        at[6] = matrix.m20();
        at[7] = matrix.m21();
        at[8] = matrix.m22();
        at[9] = matrix.m30();
        at[10] = matrix.m31();
        at[11] = matrix.m32();
        var sides = pose.normal();
        at[12] = sides.m00;
        at[13] = sides.m01;
        at[14] = sides.m02;
        at[15] = sides.m10;
        at[16] = sides.m11;
        at[17] = sides.m12;
        at[18] = sides.m20;
        at[19] = sides.m21;
        at[20] = sides.m22;
        at[21] = ((PoseAccess) (Object) pose).honeydusk$trusted() ? 1.0f : 0.0f;
    }

    // the pose at a depth from the one above it and the part's own turn, place and size
    static void step(int depth, ModelPart part) {
        int up = (depth - 1) * STEP, own = depth * STEP;
        if (own + STEP > poses.length) poses = java.util.Arrays.copyOf(poses, poses.length * 2);
        var at = poses;
        float m00 = at[up], m01 = at[up + 1], m02 = at[up + 2], m10 = at[up + 3], m11 = at[up + 4], m12 = at[up + 5], m20 = at[up + 6], m21 = at[up + 7], m22 = at[up + 8];
        float n00 = at[up + 12], n01 = at[up + 13], n02 = at[up + 14], n10 = at[up + 15], n11 = at[up + 16], n12 = at[up + 17], n20 = at[up + 18], n21 = at[up + 19], n22 = at[up + 20];
        float trusted = at[up + 21];
        float x = part.x / 16.0f, y = part.y / 16.0f, z = part.z / 16.0f;
        at[own + 9] = Math.fma(m00, x, Math.fma(m10, y, Math.fma(m20, z, at[up + 9])));
        at[own + 10] = Math.fma(m01, x, Math.fma(m11, y, Math.fma(m21, z, at[up + 10])));
        at[own + 11] = Math.fma(m02, x, Math.fma(m12, y, Math.fma(m22, z, at[up + 11])));
        if (part.xRot != 0.0f || part.yRot != 0.0f || part.zRot != 0.0f) {
            float sx = 0.0f, cx = 1.0f, sy = 0.0f, cy = 1.0f, sz = 0.0f, cz = 1.0f;
            if (part.xRot != 0.0f) {
                int turn = turn(part.xRot);
                sx = SINES[turn];
                cx = COSINES[turn];
            }
            if (part.yRot != 0.0f) {
                int turn = turn(part.yRot);
                sy = SINES[turn];
                cy = COSINES[turn];
            }
            if (part.zRot != 0.0f) {
                int turn = turn(part.zRot);
                sz = SINES[turn];
                cz = COSINES[turn];
            }
            float cycz = cy * cz, sysz = sy * sz, sycz = sy * cz, cysz = cy * sz;
            float qw = cx * cycz + sx * sysz, qx = sx * cycz - cx * sysz, qy = cx * sycz + sx * cysz, qz = cx * cysz - sx * sycz;
            float ww = qw * qw, xx = qx * qx, yy = qy * qy, zz = qz * qz, zw = qz * qw, xy = qx * qy, xz = qx * qz, yw = qy * qw, yz = qy * qz, xw = qx * qw;
            float dzw = zw + zw, dxy = xy + xy, dxz = xz + xz, dyw = yw + yw, dyz = yz + yz, dxw = xw + xw;
            float r00 = ww + xx - zz - yy, r01 = dxy + dzw, r02 = dxz - dyw;
            float r10 = dxy - dzw, r11 = yy - zz + ww - xx, r12 = dyz + dxw;
            float r20 = dyw + dxz, r21 = dyz - dxw, r22 = zz - yy - xx + ww;
            float a = m00, b = m10, c = m20;
            m00 = a * r00 + b * r01 + c * r02;
            m10 = a * r10 + b * r11 + c * r12;
            m20 = a * r20 + b * r21 + c * r22;
            a = m01;
            b = m11;
            c = m21;
            m01 = a * r00 + b * r01 + c * r02;
            m11 = a * r10 + b * r11 + c * r12;
            m21 = a * r20 + b * r21 + c * r22;
            a = m02;
            b = m12;
            c = m22;
            m02 = a * r00 + b * r01 + c * r02;
            m12 = a * r10 + b * r11 + c * r12;
            m22 = a * r20 + b * r21 + c * r22;
            a = n00;
            b = n10;
            c = n20;
            n00 = a * r00 + b * r01 + c * r02;
            n10 = a * r10 + b * r11 + c * r12;
            n20 = a * r20 + b * r21 + c * r22;
            a = n01;
            b = n11;
            c = n21;
            n01 = a * r00 + b * r01 + c * r02;
            n11 = a * r10 + b * r11 + c * r12;
            n21 = a * r20 + b * r21 + c * r22;
            a = n02;
            b = n12;
            c = n22;
            n02 = a * r00 + b * r01 + c * r02;
            n12 = a * r10 + b * r11 + c * r12;
            n22 = a * r20 + b * r21 + c * r22;
        }
        float wide = part.xScale, high = part.yScale, deep = part.zScale;
        if (wide != 1.0f || high != 1.0f || deep != 1.0f) {
            m00 *= wide;
            m01 *= wide;
            m02 *= wide;
            m10 *= high;
            m11 *= high;
            m12 *= high;
            m20 *= deep;
            m21 *= deep;
            m22 *= deep;
            if (Math.abs(wide) == Math.abs(high) && Math.abs(high) == Math.abs(deep)) {
                wide = java.lang.Math.signum(wide);
                high = java.lang.Math.signum(high);
                deep = java.lang.Math.signum(deep);
            } else {
                wide = 1.0f / wide;
                high = 1.0f / high;
                deep = 1.0f / deep;
                trusted = 0.0f;
            }
            n00 *= wide;
            n01 *= wide;
            n02 *= wide;
            n10 *= high;
            n11 *= high;
            n12 *= high;
            n20 *= deep;
            n21 *= deep;
            n22 *= deep;
        }
        at[own] = m00;
        at[own + 1] = m01;
        at[own + 2] = m02;
        at[own + 3] = m10;
        at[own + 4] = m11;
        at[own + 5] = m12;
        at[own + 6] = m20;
        at[own + 7] = m21;
        at[own + 8] = m22;
        at[own + 12] = n00;
        at[own + 13] = n01;
        at[own + 14] = n02;
        at[own + 15] = n10;
        at[own + 16] = n11;
        at[own + 17] = n12;
        at[own + 18] = n20;
        at[own + 19] = n21;
        at[own + 20] = n22;
        at[own + 21] = trusted;
    }

    // the slot with the sine and cosine of half an angle that is not zero
    private static int turn(float angle) {
        int bits = Float.floatToRawIntBits(angle), slot = bits * 0x9E3779B1 >>> 20;
        if (ASKED[slot] != bits) {
            ASKED[slot] = bits;
            COSINES[slot] = Math.cosFromSin(SINES[slot] = Math.sin(angle * 0.5f), angle * 0.5f);
        }
        return slot;
    }

    // three rows of the matrix, and in the fourth where the three sides of a box look
    static void write(int depth, long to) {
        var at = poses;
        int own = depth * STEP;
        MemoryUtil.memPutFloat(to, at[own]);
        MemoryUtil.memPutFloat(to + 4L, at[own + 3]);
        MemoryUtil.memPutFloat(to + 8L, at[own + 6]);
        MemoryUtil.memPutFloat(to + 12L, at[own + 9]);
        MemoryUtil.memPutFloat(to + 16L, at[own + 1]);
        MemoryUtil.memPutFloat(to + 20L, at[own + 4]);
        MemoryUtil.memPutFloat(to + 24L, at[own + 7]);
        MemoryUtil.memPutFloat(to + 28L, at[own + 10]);
        MemoryUtil.memPutFloat(to + 32L, at[own + 2]);
        MemoryUtil.memPutFloat(to + 36L, at[own + 5]);
        MemoryUtil.memPutFloat(to + 40L, at[own + 8]);
        MemoryUtil.memPutFloat(to + 44L, at[own + 11]);
        boolean trusted = at[own + 21] != 0.0f;
        for (int side = 0; side < 3; side++) {
            int first = own + 12 + side * 3;
            MemoryUtil.memPutFloat(to + 48L + side * 4L, facing(at[first], at[first + 1], at[first + 2], trusted));
        }
        MemoryUtil.memPutFloat(to + 60L, 1.0f);
    }

    // a direction as three bytes in one number, rounded the way the game rounds it for a vertex
    private static float facing(float x, float y, float z, boolean trusted) {
        if (!trusted) {
            float size = Math.invsqrt(Math.fma(x, x, Math.fma(y, y, z * z)));
            x *= size;
            y *= size;
            z *= size;
        }
        return part(x) + 128 | part(y) + 128 << 8 | part(z) + 128 << 16;
    }

    private static int part(float value) { return (int) ((value > 1.0f ? 1.0f : value < -1.0f ? -1.0f : value) * 127.0f); }
}
