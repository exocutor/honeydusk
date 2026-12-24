package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

public final class Waves {
    // steps to a block, and to the sixteen blocks the waves repeat over
    private static final int FINE = 8, STEPS = 16 * FINE;
    private static final float ALONG = 0.7853982f, ACROSS = 0.3926991f;
    // the slant's part, the same in every frame
    private static final float[] SLANT_SIN = new float[STEPS], SLANT_COS = new float[STEPS];
    // each wave's own part at this frame's moment: the first by x, the second by z
    private static final float[] FIRST_SIN = new float[STEPS], FIRST_COS = new float[STEPS], SECOND_SIN = new float[STEPS], SECOND_COS = new float[STEPS];
    private static boolean moving;

    static {
        for (int step = 0; step < STEPS; step++) {
            double place = (step + 0.5) / FINE;
            SLANT_SIN[step] = (float) Math.sin(place * ACROSS);
            SLANT_COS[step] = (float) Math.cos(place * ACROSS);
        }
    }

    private Waves() {}

    public static void frame(Minecraft game) {
        var level = game.level;
        moving = level != null && HoneyduskOptions.wavingWater();
        if (!moving) return;
        double day = (level.getGameTime() % 24000L + game.getDeltaTracker().getGameTimeDeltaPartialTick(false)) / 24000.0;
        double first = day * 3769.91, second = day * 3015.93;
        for (int step = 0; step < STEPS; step++) {
            double place = (step + 0.5) / FINE * ALONG;
            FIRST_SIN[step] = (float) Math.sin(first + place);
            FIRST_COS[step] = (float) Math.cos(first + place);
            SECOND_SIN[step] = (float) Math.sin(second + place);
            SECOND_COS[step] = (float) Math.cos(second + place);
        }
    }

    public static boolean moving() { return moving; }

    public static float lift(double worldX, double worldZ, float far) {
        if (!moving) return 0.0f;
        float near = 1.0f - Math.clamp((far - 20.0f) / 24.0f, 0.0f, 1.0f);
        near = 1.0f - (1.0f - near) * (1.0f - near) * (3.0f - 2.0f * (1.0f - near));
        if (near <= 0.0f) return 0.0f;
        int x = Mth.floor(worldX * FINE) & STEPS - 1, z = Mth.floor(worldZ * FINE) & STEPS - 1;
        float one = FIRST_SIN[x] * SLANT_COS[z] + FIRST_COS[x] * SLANT_SIN[z];
        float two = SECOND_COS[z] * SLANT_COS[x] + SECOND_SIN[z] * SLANT_SIN[x];
        return (one + two) * 0.035f * near - 0.03f;
    }
}