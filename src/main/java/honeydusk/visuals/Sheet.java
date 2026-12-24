package honeydusk.visuals;

// where each picture lies on the decal sheet, in shares of it
final class Sheet {
    static final int ACROSS = 1024, DOWN = 1784;
    // pictures of sixteen pixels in a grid of eight, by hand
    static final int PETAL = 4, PETALS = 5, LEAF = 6, WHITE = 7, GLOW = 22, SPARK = 23;
    // the water's pictures, a pixel to a sixteenth of a block, frame after frame
    static final int RINGS = 64, WIDE_RINGS = 73, WIDEST_RINGS = 96, VEIL = 111, SKIN = 113, SEED = 114, DROP = 115, SPRAY = 121, HAZE = 124, STREAK = 128;
    // the widest ring of the small family in pixels from its middle, and of the wide one
    static final int SMALL_MOST = 9, WIDE_LEAST = 2, WIDE_MOST = 24, WIDEST_LEAST = 26, WIDEST_MOST = 54;
    static final int VEILS = 2, DROPS = 6, SPRAYS = 3, HAZES = 4, STREAKS = 2;

    // the frames of a glint and of its white heart, and a firefly's light and body
    static final int GLINT = 132, GLINT_HEART = 140, GLINT_FRAMES = 8, FIREFLY = 148, FIREFLY_BODY = 149;
    // ribbons of blown sand
    static final int DRIFT = 150, DRIFTS = 3, DRIFT_FRAMES = 4;
    // a mote of light as it comes and goes
    static final int SPARKLE = 162, SPARKLE_FRAMES = 3;

    // what is over in a second or two has a picture for nearly every frame of it
    static final int FOAM = 165, FLECK = 261, FROTH = 357, LUMP = 421, RAIN = 481, SOFT = 577, PATTER = 641, BEATEN = 689, JET = 737, ALL = 833;
    static final int FOAMS = 3, FOAM_FRAMES = 32, FLECKS = 4, FLECK_FRAMES = 24, FROTH_FRAMES = 32, LUMPS = 3, LUMP_FRAMES = 20;
    static final int RAINS = 4, RAIN_FRAMES = 24, SOFTS = 4, SOFT_FRAMES = 16, PATTERS = 2, PATTER_FRAMES = 24;
    static final int[] FROTH_SIZE = {32, 56};
    // columns come in two sizes and crowns in three, each with a second set of pictures for what shines white on it, so many pixels to the right.
    // their pictures hang from the top of the water, a stage for each step of its tearing
    static final int JET_FRAMES = 24;
    static final int[] JET_WIDE = {10, 20}, JET_HIGH = {24, 44};
    static final int STAGES = 16;
    // how high a crown's tallest strands climb, and its wall
    static final int[] CROWN_HIGH = {12, 24, 40}, WALL_HIGH = {5, 11, 20}, WALL_ROUND = {32, 64, 128}, WALL_X = {896, 768, 512};
    // four tall strands and eight lower ones, a row for each
    static final int TALL_STRANDS = 4, LOW_STRANDS = 8;
    static final int[] STRAND_WIDE = {6, 10, 12}, STRAND_HIGH = {15, 30, 48}, STRAND_X = {704, 384, 0};
    static final int STRAND_Y = 768;

    static final float[] U = new float[ALL], V = new float[ALL], WIDE = new float[ALL], TALL = new float[ALL];

    static {
        for (int cell = 0; cell < 64; cell++) cell(cell, (cell & 7) * 16, (cell >> 3) * 16, 16, 16);
        for (int r = 1; r <= SMALL_MOST; r++) ring(RINGS + r - 1, (r - 1) * 24 + 128, 0, 24, r);
        for (int r = WIDE_LEAST; r <= WIDE_MOST; r++) ring(WIDE_RINGS + r - WIDE_LEAST, (r - WIDE_LEAST) % 9 * 54, 128 + (r - WIDE_LEAST) / 9 * 54, 54, r);
        for (int at = 0; at < FOAMS * FOAM_FRAMES; at++) cell(FOAM + at, at % 32 * 32, 1488 + at / 32 * 32, 32, 32);
        for (int at = 0; at < FLECKS * FLECK_FRAMES; at++) cell(FLECK + at, 768 + at % 16 * 16, 1584 + at / 16 * 16, 16, 16);
        for (int at = 0; at < LUMPS * LUMP_FRAMES; at++) cell(LUMP + at, 288 + at % LUMP_FRAMES * 8, 320 + at / LUMP_FRAMES * 8, 8, 8);
        for (int at = 0; at < VEILS; at++) cell(VEIL + at, 384 + at * 64, 64, 64, 64);
        for (int at = 0; at < GLINT_FRAMES; at++) {
            cell(GLINT + at, at * 10, 456, 9, 9);
            cell(GLINT_HEART + at, at * 10, 466, 9, 9);
        }
        for (int at = 0; at < DRIFTS * DRIFT_FRAMES; at++) cell(DRIFT + at, 128 + at % DRIFT_FRAMES * 64, 456 + at / DRIFT_FRAMES * 12, 64, 12);
        for (int at = 0; at < SPARKLE_FRAMES; at++) cell(SPARKLE + at, 104 + at * 6, 456, 5, 5);
        cell(FIREFLY, 90, 456, 9, 9);
        cell(FIREFLY_BODY, 100, 456, 2, 3);
        cell(SKIN, 304, 80, 16, 16);
        cell(SEED, 320, 80, 9, 9);
        int[] dropWide = {1, 1, 2, 2, 3, 3}, dropTall = {1, 2, 2, 3, 3, 4};
        for (int at = 0; at < DROPS; at++) cell(DROP + at, 344 + at * 6, 360, dropWide[at], dropTall[at]);
        for (int at = 0; at < RAINS * RAIN_FRAMES; at++) cell(RAIN + at, at % RAIN_FRAMES * 12, 296 + at / RAIN_FRAMES * 10, 12, 10);
        for (int at = 0; at < SPRAYS; at++) cell(SPRAY + at, 256 + at * 48, 402, 48, 14);
        for (int at = 0; at < PATTERS * PATTER_FRAMES; at++) {
            cell(PATTER + at, at % PATTER_FRAMES * 32, 1584 + at / PATTER_FRAMES * 32, 32, 32);
            cell(BEATEN + at, at % PATTER_FRAMES * 32, 1648 + at / PATTER_FRAMES * 32, 32, 32);
        }
        for (int at = 0; at < FROTH_FRAMES; at++) {
            cell(FROTH + at, at * 32, 1456, 32, 32);
            cell(FROTH + FROTH_FRAMES + at, at % 18 * 56, 1344 + at / 18 * 56, 56, 56);
        }
        for (int at = 0; at < JET_FRAMES * 2; at++) {
            cell(JET + at, at * 10, 1712, 10, 24);
            cell(JET + JET_FRAMES * 2 + at, at * 20, 1736, 20, 44);
        }
        for (int at = 0; at < SOFTS * SOFT_FRAMES; at++) cell(SOFT + at, 288 + at % SOFT_FRAMES * 10, 296 + at / SOFT_FRAMES * 6, 10, 6);
        for (int at = 0; at < HAZES; at++) cell(HAZE + at, 448 + at * 64, 734, 64, 16);
        for (int at = 0; at < STREAKS * 2; at++) cell(STREAK + at, 706 + at * 4, 734, 2, 32);
        for (int r = WIDEST_LEAST, x = 0, y = 512; r <= WIDEST_MOST; r += 2) {
            int cell = 2 * r + 7;
            if (x + cell > ACROSS) {
                x = 0;
                y += cell - 2;
            }
            ring(WIDEST_RINGS + (r - WIDEST_LEAST) / 2, x, y, cell, r);
            x += cell;
        }
    }

    private Sheet() {}

    private static void cell(int picture, int x, int y, int wide, int tall) {
        U[picture] = x / (float) ACROSS;
        V[picture] = y / (float) DOWN;
        WIDE[picture] = wide / (float) ACROSS;
        TALL[picture] = tall / (float) DOWN;
    }

    // a ring's picture is cut close round it, its trough and one empty pixel kept
    private static void ring(int picture, int x, int y, int cell, int r) {
        int middle = (cell - 1) / 2;
        cell(picture, x + middle - r - 2, y + middle - r - 2, 2 * r + 5, 2 * r + 5);
    }

    // the ring picture nearest to a ring this many pixels from its middle to its crest
    static int ring(boolean small, int r) {
        if (small) return RINGS + Math.clamp(r, 1, SMALL_MOST) - 1;
        return r > WIDE_MOST ? WIDEST_RINGS + (Math.clamp(r, WIDEST_LEAST, WIDEST_MOST) - WIDEST_LEAST + 1) / 2 : WIDE_RINGS + Math.max(r, WIDE_LEAST) - WIDE_LEAST;
    }

    // the pixels from the middle of a ring's picture to its crest
    static int crest(int picture) {
        return picture >= WIDEST_RINGS ? WIDEST_LEAST + (picture - WIDEST_RINGS) * 2 : picture >= WIDE_RINGS ? picture - WIDE_RINGS + WIDE_LEAST : picture - RINGS + 1;
    }

    static int frame(int frames, float span) { return Math.min(frames - 1, (int) (span * frames)); }
}
