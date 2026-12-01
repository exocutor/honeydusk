package honeydusk.visuals;

import net.minecraft.util.Mth;

public final class Wake {
    private static final int PAIRS = 6, TRAILS = PAIRS * 2, POINTS = 48;
    // the most strips a frame can hold
    public static final int MAX_QUADS = TRAILS * (POINTS - 1);
    // the most ticks a point lasts, each lasts about as long as its mover takes to go nine blocks
    private static final int LIFE = 90;
    private static final float WIDTH = 1.0f / 16.0f, SPREAD = 1.5f / 16.0f;
    // how far apart in blocks the points along a line are laid
    private static final double SPACING = 0.25;
    private static final double[][] x = new double[TRAILS][POINTS], y = new double[TRAILS][POINTS], z = new double[TRAILS][POINTS];
    private static final float[][] vx = new float[TRAILS][POINTS], vz = new float[TRAILS][POINTS], strength = new float[TRAILS][POINTS];
    private static final int[][] age = new int[TRAILS][POINTS], life = new int[TRAILS][POINTS], light = new int[TRAILS][POINTS];
    private static final int[] head = new int[TRAILS];
    private static final int[] owner = new int[PAIRS], seen = new int[PAIRS];
    private static final double[] lastX = new double[PAIRS], lastZ = new double[PAIRS];
    private static int ticks, livePoints;

    static {
        clear();
    }

    private Wake() {}

    public static void clear() {
        for (int trail = 0; trail < TRAILS; trail++) {
            for (int point = 0; point < POINTS; point++) {
                age[trail][point] = LIFE;
                life[trail][point] = LIFE;
            }
        }
        for (int pair = 0; pair < PAIRS; pair++) {
            owner[pair] = -1;
            seen[pair] = -1000;
        }
        livePoints = 0;
    }

    public static boolean any() { return livePoints > 0; }

    public static void tick() {
        ticks++;
        int count = 0;
        for (int trail = 0; trail < TRAILS; trail++) {
            for (int point = 0; point < POINTS; point++) {
                if (age[trail][point] >= life[trail][point]) continue;
                age[trail][point]++;
                x[trail][point] += vx[trail][point];
                z[trail][point] += vz[trail][point];
                vx[trail][point] *= 0.97f;
                vz[trail][point] *= 0.97f;
                count++;
            }
        }
        livePoints = count;
    }

    public static void trace(int id, double px, double surface, double pz, double headingX, double headingZ, double half, double speed, float bright) {
        double spread = Math.min(0.045, speed * 0.13);
        int lasts = Mth.clamp((int) (9.0 / Math.max(0.01, speed)), 30, LIFE);
        int pair = pair(id);
        double dx = px - lastX[pair], dz = pz - lastZ[pair];
        if (dx * dx + dz * dz < SPACING * SPACING) return;
        lastX[pair] = px;
        lastZ[pair] = pz;
        double sideX = -headingZ, sideZ = headingX;
        double sway = Mth.sin(ticks * 0.35f + id) * 0.06;
        int lit = Decals.lightAt(px, surface, pz);
        for (int which = 0; which < 2; which++) {
            int trail = pair * 2 + which;
            double side = which == 0 ? -1.0 : 1.0;
            double out = side * (half + sway * side);
            int point = head[trail] = (head[trail] + 1) % POINTS;
            x[trail][point] = px + sideX * out;
            y[trail][point] = surface + 0.004;
            z[trail][point] = pz + sideZ * out;
            vx[trail][point] = (float) (sideX * side * spread);
            vz[trail][point] = (float) (sideZ * side * spread);
            age[trail][point] = 0;
            life[trail][point] = lasts;
            light[trail][point] = lit;
            strength[trail][point] = bright;
        }
        livePoints += 2;
    }

    private static int pair(int id) {
        int oldest = 0;
        for (int pair = 0; pair < PAIRS; pair++) {
            if (owner[pair] == id) {
                seen[pair] = ticks;
                return pair;
            }
            if (seen[pair] < seen[oldest]) oldest = pair;
        }
        owner[oldest] = id;
        seen[oldest] = ticks;
        lastX[oldest] = Double.MAX_VALUE / 4.0;
        lastZ[oldest] = 0.0;
        for (int which = 0; which < 2; which++) {
            for (int point = 0; point < POINTS; point++) age[oldest * 2 + which][point] = LIFE;
        }
        return oldest;
    }

    static int build(honeydusk.render.SpriteVertices sprites, double eyeX, double eyeY, double eyeZ, float partial, float u, float v) {
        if (livePoints == 0) return 0;
        int quads = 0;
        for (int trail = 0; trail < TRAILS; trail++) {
            int first = head[trail];
            for (int back = 0; back < POINTS - 1; back++) {
                int near = (first - back + POINTS) % POINTS, far = (near - 1 + POINTS) % POINTS;
                int nearAge = age[trail][near], farAge = age[trail][far];
                if (nearAge >= life[trail][near] || farAge >= life[trail][far] || farAge - nearAge > 8) break;
                float nearX = (float) (x[trail][near] + vx[trail][near] * (partial - 1.0f) - eyeX);
                float nearZ = (float) (z[trail][near] + vz[trail][near] * (partial - 1.0f) - eyeZ);
                float farX = (float) (x[trail][far] + vx[trail][far] * (partial - 1.0f) - eyeX);
                float farZ = (float) (z[trail][far] + vz[trail][far] * (partial - 1.0f) - eyeZ);
                float alongX = farX - nearX, alongZ = farZ - nearZ;
                float length = alongX * alongX + alongZ * alongZ;
                if (length > 2.25f || length < 1.0e-6f) continue;
                float nearSpan = Math.min(1.0f, (nearAge + partial) / life[trail][near]);
                float farSpan = Math.min(1.0f, (farAge + partial) / life[trail][far]);
                float scale = 0.5f / Mth.sqrt(length);
                float nearHalf = (WIDTH + SPREAD * nearSpan) * scale, farHalf = (WIDTH + SPREAD * farSpan) * scale;
                int nearColor = color(nearSpan, strength[trail][near]), farColor = color(farSpan, strength[trail][far]);
                float nearY = (float) (y[trail][near] - eyeY), farY = (float) (y[trail][far] - eyeY);
                // the lines lie on the water and ride its waves
                nearY += Waves.lift(nearX + eyeX, nearZ + eyeZ, Mth.sqrt(nearX * nearX + nearY * nearY + nearZ * nearZ));
                farY += Waves.lift(farX + eyeX, farZ + eyeZ, Mth.sqrt(farX * farX + farY * farY + farZ * farZ));
                sprites.put(nearX - alongZ * nearHalf, nearY, nearZ + alongX * nearHalf, u, v, nearColor, light[trail][near]);
                sprites.put(nearX + alongZ * nearHalf, nearY, nearZ - alongX * nearHalf, u, v, nearColor, light[trail][near]);
                sprites.put(farX + alongZ * farHalf, farY, farZ - alongX * farHalf, u, v, farColor, light[trail][far]);
                sprites.put(farX - alongZ * farHalf, farY, farZ + alongX * farHalf, u, v, farColor, light[trail][far]);
                quads++;
            }
        }
        return quads;
    }

    private static int color(float span, float bright) {
        float alpha = 0.85f * bright * (1.0f - span * span);
        return Mth.clamp(Math.round(alpha * 255.0f), 0, 255) << 24 | 0xF2F7FF;
    }
}
