package honeydusk.visuals;

import honeydusk.render.SpriteVertices;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

// loose sand and snow on the run: ribbons of grains that wind over the ground with the gusts, and fly higher in a storm
final class Drifts {
    private static final int MOST = 144;
    // a ribbon on the ground bends in so many places
    private static final int PIECES = 6;
    // ticks in which one comes up and dies away
    private static final float COMES = 7.0f, GOES = 9.0f;
    private static final float LONGEST = 5.4f;
    private static final double[] x = new double[MOST], y = new double[MOST], z = new double[MOST], wasX = new double[MOST], wasY = new double[MOST], wasZ = new double[MOST];
    private static final double[] ground = new double[MOST];
    private static final float[] speed = new float[MOST], length = new float[MOST], width = new float[MOST], strength = new float[MOST];
    // no life means a free place
    private static final int[] age = new int[MOST], life = new int[MOST], hue = new int[MOST], light = new int[MOST];
    private static final boolean[] aloft = new boolean[MOST], snow = new boolean[MOST];
    private static int live, next;
    private static float alongX = 1.0f, alongZ;

    private Drifts() {}

    static void clear() {
        java.util.Arrays.fill(life, 0);
        live = 0;
    }

    static boolean room() { return live < MOST; }

    // on the ground it winds over a step, in the air it meets the wall at its own height
    private static double over(boolean flies) { return flies ? 0.2 : 1.9; }

    static void add(ClientLevel level, double px, double py, double pz, boolean flies, boolean snowy, float fast, float a, int color) {
        // none comes up right before a wall
        float heading = Wind.heading(level);
        if (!room() || Decals.barred(level, px, py, pz, Mth.cos(heading), Mth.sin(heading), LONGEST * 0.5f + fast * GOES, over(flies))) return;
        while (life[next] > 0) next = (next + 1) % MOST;
        int slot = next;
        live++;
        x[slot] = wasX[slot] = px;
        y[slot] = wasY[slot] = py;
        z[slot] = wasZ[slot] = pz;
        ground[slot] = py;
        speed[slot] = fast;
        length[slot] = LONGEST - (slot * 7 & 15) * 0.16f;
        width[slot] = 0.75f;
        strength[slot] = a;
        age[slot] = 0;
        life[slot] = 34 + (slot * 5 & 31);
        hue[slot] = color & 0xFFFFFF;
        light[slot] = Decals.lightAt(px, py, pz);
        aloft[slot] = flies;
        snow[slot] = snowy;
    }

    static void tick(ClientLevel level, Entity viewer) {
        if (live == 0) return;
        float heading = Wind.heading(level);
        alongX = Mth.cos(heading);
        alongZ = Mth.sin(heading);
        for (int slot = 0; slot < MOST; slot++) {
            if (life[slot] == 0) continue;
            if (++age[slot] >= life[slot]) {
                life[slot] = 0;
                live--;
                continue;
            }
            wasX[slot] = x[slot];
            wasY[slot] = y[slot];
            wasZ[slot] = z[slot];
            x[slot] += alongX * speed[slot];
            z[slot] += alongZ * speed[slot];
            // it ends before its head reaches a wall or a house
            float ahead = length[slot] * 0.5f + speed[slot] * GOES;
            if (life[slot] - age[slot] > GOES + 1 && Decals.roofed(level, x[slot] + alongX * ahead, y[slot], z[slot] + alongZ * ahead, over(aloft[slot]))) life[slot] = age[slot] + 1 + (int) GOES;
            if (aloft[slot]) {
                y[slot] += Mth.sin(age[slot] * 0.2f + slot) * 0.012f;
                continue;
            }
            if (Mth.floor(x[slot]) != Mth.floor(wasX[slot]) || Mth.floor(z[slot]) != Mth.floor(wasZ[slot])) {
                double top = Ambience.looseTop(level, viewer, snow[slot], x[slot], z[slot]);
                // it goes over low steps and ends at a high one, or where the ground is firm
                if (Double.isNaN(top) || Math.abs(top - ground[slot]) > 0.6) life[slot] = Math.min(life[slot], age[slot] + 1 + (int) GOES);
                else ground[slot] = top;
                light[slot] = Decals.lightAt(x[slot], y[slot], z[slot]);
            }
            y[slot] += (ground[slot] - y[slot]) * 0.4;
        }
    }

    static int most() { return live * PIECES * 2; }

    static int build(SpriteVertices sprites, double eyeX, double eyeY, double eyeZ, float partial) {
        if (live == 0) return 0;
        int quads = 0;
        for (int slot = 0; slot < MOST; slot++) {
            if (life[slot] == 0) continue;
            float lived = age[slot] + partial, a = strength[slot] * Math.min(1.0f, Math.min(lived / COMES, Math.max(0.0f, life[slot] - lived) / GOES));
            float px = (float) (Mth.lerp(partial, wasX[slot], x[slot]) - eyeX), py = (float) (Mth.lerp(partial, wasY[slot], y[slot]) - eyeY),
                    pz = (float) (Mth.lerp(partial, wasZ[slot], z[slot]) - eyeZ);
            float far = Mth.sqrt(px * px + py * py + pz * pz);
            int picture = Sheet.DRIFT + slot % Sheet.DRIFTS * Sheet.DRIFT_FRAMES + (age[slot] / 2 + slot & Sheet.DRIFT_FRAMES - 1);
            float u = Sheet.U[picture], v = Sheet.V[picture], du = Sheet.WIDE[picture], dv = Sheet.TALL[picture], half = length[slot] * 0.5f, side = width[slot] * 0.5f;
            if (aloft[slot]) {
                a *= Math.clamp((far - 1.5f) * 0.4f, 0.0f, 1.0f);
                if (a <= 0.01f) continue;
                // it lies along the wind and turns its broad side to the eye
                float sx = -alongZ * py, sy = alongZ * px - alongX * pz, sz = alongX * py, size = Mth.sqrt(sx * sx + sy * sy + sz * sz);
                if (size < 1.0e-3f) continue;
                sx *= side / size;
                sy *= side / size;
                sz *= side / size;
                int color = Math.round(a * 255.0f) << 24 | hue[slot];
                float dx = alongX * half, dz = alongZ * half;
                sprites.put(px - dx - sx, py - sy, pz - dz - sz, u, v, color, light[slot]);
                sprites.put(px - dx + sx, py + sy, pz - dz + sz, u, v + dv, color, light[slot]);
                sprites.put(px + dx + sx, py + sy, pz + dz + sz, u + du, v + dv, color, light[slot]);
                sprites.put(px + dx - sx, py - sy, pz + dz - sz, u + du, v, color, light[slot]);
                quads++;
                continue;
            }
            if (a <= 0.01f) continue;
            // near by a second, fainter layer over the first gives it depth
            for (int layer = far < 14.0f ? 1 : 0; layer >= 0; layer--) {
                float height = py + 0.03f + (slot & 7) * 0.002f + layer * 0.09f, sway = lived * 0.21f + slot + layer * 0.9f;
                int color = Math.round(a * (layer == 0 ? 1.0f : 0.55f) * 255.0f) << 24 | hue[slot];
                float s = -half, off = Mth.sin(sway) * 0.2f;
                for (int piece = 0; piece < PIECES; piece++) {
                    float to = s + 2.0f * half / PIECES, toOff = Mth.sin(sway - (piece + 1) * 0.75f) * 0.2f, from = u + du * piece / PIECES, until = u + du * (piece + 1) / PIECES;
                    sprites.put(px + alongX * s - alongZ * (off - side), height, pz + alongZ * s + alongX * (off - side), from, v, color, light[slot]);
                    sprites.put(px + alongX * s - alongZ * (off + side), height, pz + alongZ * s + alongX * (off + side), from, v + dv, color, light[slot]);
                    sprites.put(px + alongX * to - alongZ * (toOff + side), height, pz + alongZ * to + alongX * (toOff + side), until, v + dv, color, light[slot]);
                    sprites.put(px + alongX * to - alongZ * (toOff - side), height, pz + alongZ * to + alongX * (toOff - side), until, v, color, light[slot]);
                    s = to;
                    off = toOff;
                }
                quads += PIECES;
            }
        }
        return quads;
    }

    static boolean any() { return live > 0; }
}
