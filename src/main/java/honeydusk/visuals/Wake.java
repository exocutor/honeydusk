package honeydusk.visuals;

import net.minecraft.util.Mth;

public final class Wake {
    private static final int PAIRS = 6, TRAILS = PAIRS * 2, POINTS = 48;
    // a line is laid in squares of one pixel of the land, with a dark one on the outer side of each: at most this many between two points.
    // as it ages every second square grows to twice its size and takes the place of the one beside it
    private static final int SQUARES = 5;
    // the most squares a frame can hold
    public static final int MAX_QUADS = TRAILS * (POINTS - 1) * SQUARES * 2;
    // the most ticks a point lasts, each lasts about as long as its mover takes to go nine blocks
    private static final int LIFE = 90;
    private static final double PIXEL = 1.0 / 16.0;
    private static final int TROUGH = 0x0C2246;
    // how far apart in blocks the points along a line are laid
    private static final double SPACING = 0.25;
    private static final double[][] x = new double[TRAILS][POINTS], y = new double[TRAILS][POINTS], z = new double[TRAILS][POINTS];
    private static final float[][] vx = new float[TRAILS][POINTS], vz = new float[TRAILS][POINTS], strength = new float[TRAILS][POINTS];
    private static final int[][] age = new int[TRAILS][POINTS], life = new int[TRAILS][POINTS], light = new int[TRAILS][POINTS];
    // how many squares lead from a point to the one before it
    private static final int[][] squares = new int[TRAILS][POINTS];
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
        int lasts = Math.clamp((int) (9.0 / Math.max(0.01, speed)), 30, LIFE);
        int pair = pair(id);
        if (pair < 0) return;
        double dx = px - lastX[pair], dz = pz - lastZ[pair];
        if (dx * dx + dz * dz < SPACING * SPACING) return;
        int laid = Math.clamp((int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dz)) / PIXEL), 1, SQUARES);
        lastX[pair] = px;
        lastZ[pair] = pz;
        double sideX = -headingZ, sideZ = headingX;
        double sway = Mth.sin(ticks * 0.35f + id) * 0.06;
        int lit = SeaGlow.light(Decals.lightAt(px, surface, pz), SeaGlow.strength());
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
            squares[trail][point] = laid;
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
        // every pair is in use, so the seventh on the water leaves no trail
        if (ticks - seen[oldest] < 2) return -1;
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
                double late = partial - 1.0, nearX = x[trail][near] + vx[trail][near] * late, nearZ = z[trail][near] + vz[trail][near] * late;
                double alongX = x[trail][far] + vx[trail][far] * late - nearX, alongZ = z[trail][far] + vz[trail][far] * late - nearZ;
                double longest = Math.max(Math.abs(alongX), Math.abs(alongZ));
                if (longest > 1.5 || longest < 1.0e-4) continue;
                float nearSpan = Math.min(1.0f, (nearAge + partial) / life[trail][near]), farSpan = Math.min(1.0f, (farAge + partial) / life[trail][far]);
                float nearBright = strength[trail][near] * Math.min(1.0f, (nearAge + partial) * 0.4f), farBright = strength[trail][far] * Math.min(1.0f, (farAge + partial) * 0.4f);
                int steps = squares[trail][near], lit = light[trail][near];
                double least = Math.max(PIXEL, longest / steps);
                // the outer side is where the line is moving to
                double fastest = Math.max(1.0e-6, Math.max(Math.abs(vx[trail][near]), Math.abs(vz[trail][near]))), outX = vx[trail][near] / fastest, outZ = vz[trail][near] / fastest;
                for (int step = 0; step < steps; step++) {
                    float share = step / (float) steps, span = Mth.lerp(share, nearSpan, farSpan), grown = Math.clamp((span - 0.2f) * 5.0f, 0.0f, 1.0f);
                    boolean stays = (step & 1) == 0;
                    if (!stays && grown == 1.0f) continue;
                    double wide = stays ? least * (1.0 + grown) : least, atX = nearX + alongX * share - wide * 0.5, atZ = nearZ + alongZ * share - wide * 0.5;
                    int color = color(span, Mth.lerp(share, nearBright, farBright) * (stays ? 1.0f : 1.0f - grown));
                    float px = (float) (atX - eyeX), pz = (float) (atZ - eyeZ), py = (float) (y[trail][near] - eyeY);
                    // the lines lie on the water and ride its waves
                    py += Waves.lift(atX, atZ, Mth.sqrt(px * px + py * py + pz * pz));
                    square(sprites, (float) (px + outX * wide), py - 0.002f, (float) (pz + outZ * wide), (float) wide, u, v, (color >>> 24) * 2 / 5 << 24 | TROUGH, lit);
                    square(sprites, px, py, pz, (float) wide, u, v, color, lit);
                    quads += 2;
                }
            }
        }
        return quads;
    }

    private static void square(honeydusk.render.SpriteVertices sprites, float x, float y, float z, float wide, float u, float v, int color, int lit) {
        sprites.put(x, y, z, u, v, color, lit);
        sprites.put(x, y, z + wide, u, v, color, lit);
        sprites.put(x + wide, y, z + wide, u, v, color, lit);
        sprites.put(x + wide, y, z, u, v, color, lit);
    }

    private static int color(float span, float bright) {
        float alpha = 0.85f * bright * (1.0f - span * span);
        float glow = SeaGlow.strength() * 0.85f;
        return Math.clamp(Math.round(alpha * 255.0f), 0, 255) << 24 | Math.round((0.95f + (SeaGlow.RED - 0.95f) * glow) * 255.0f) << 16
                | Math.round((0.97f + (SeaGlow.GREEN - 0.97f) * glow) * 255.0f) << 8 | 0xFF;
    }
}
