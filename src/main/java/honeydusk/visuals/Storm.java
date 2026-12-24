package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import java.util.Random;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;

// a storm as the sky shows it: a front that comes over with the wind, and the warm light it leaves behind
public final class Storm {
    // how long the front takes to come over and to pass on, and how long its warm light stays, in ticks
    private static final float ARRIVES = 180.0f, PASSES = 340.0f, WARMTH = 1200.0f;
    private static final int ASKED = 700;
    // the leading edge of a storm that is not there
    static final float NOWHERE = -0.9f;
    // how a flash inside the clouds flickers, tick by tick
    private static final float[] FLICKER = {0.9f, 0.45f, 0.15f, 1.0f, 0.6f, 0.4f, 0.24f, 0.13f, 0.06f, 0.0f};
    // where the front stands: from 0 to 1 it comes over, from 1 to 2 it passes on
    private static final int PLACE = 0, HEAVY = 1, RELIEF = 2, GLOW = 3, WET = 4;
    private static final float[] before = new float[5], after = new float[5], now = new float[5];
    private static final Random RANDOM = new Random();
    private static ClientLevel world;
    private static float wetBefore;
    // the way the front moves over the land
    private static float alongX = -1.0f, alongZ;
    private static int flicker = FLICKER.length;
    private static final float[] glowSide = {1.0f, 0.0f};
    private static double asked = -1.0e12;

    private Storm() {}

    static void tick(ClientLevel level, boolean weather) {
        float wet = weather ? level.getRainLevel(1.0f) : 0.0f;
        double since = level.getGameTime() - asked;
        boolean trial = weather && since >= 0.0 && since < ASKED, falls = trial || wet > 0.0f && wet >= wetBefore;
        wetBefore = wet;
        System.arraycopy(after, 0, before, 0, after.length);
        if (world != level) {
            world = level;
            java.util.Arrays.fill(after, 0.0f);
            after[PLACE] = wet > 0.5f ? 1.0f : 0.0f;
            after[WET] = wet;
            after[HEAVY] = weather ? level.getThunderLevel(1.0f) : 0.0f;
            flicker = FLICKER.length;
            System.arraycopy(after, 0, before, 0, after.length);
            return;
        }
        after[WET] = wet;
        float place = after[PLACE];
        if ((place == 0.0f && falls) || (place == 1.0f && !falls)) {
            float heading = Wind.heading(level);
            alongX = Mth.cos(heading);
            alongZ = Mth.sin(heading);
        }
        if (falls) place = place < 1.0f ? Math.min(1.0f, place + 1.0f / ARRIVES) : Math.max(1.0f, place - 1.0f / ARRIVES);
        else if (place < 1.0f) place = Math.max(0.0f, place - 1.0f / PASSES);
        else place += 1.0f / PASSES;
        if (place >= 2.0f) place = before[PLACE] = 0.0f;
        after[PLACE] = place;
        after[HEAVY] += ((trial ? 1.0f : weather ? level.getThunderLevel(1.0f) : 0.0f) - after[HEAVY]) * 0.05f;
        if (place > 1.0f && !falls) after[RELIEF] = Math.max(after[RELIEF], Math.min(1.0f, (place - 1.0f) * 1.5f));
        else after[RELIEF] = Math.max(0.0f, after[RELIEF] - (falls ? 1.0f / 80.0f : 1.0f / WARMTH));
        if (flicker < FLICKER.length) {
            after[GLOW] = FLICKER[flicker++];
        } else {
            after[GLOW] = 0.0f;
            if (after[HEAVY] > 0.5f && cover(place) > 0.7f && HoneyduskOptions.lightningFlash() && RANDOM.nextInt(90) == 0) {
                float side = RANDOM.nextFloat() * Mth.TWO_PI;
                glowSide[0] = Mth.cos(side);
                glowSide[1] = Mth.sin(side);
                flicker = 0;
            }
        }
    }

    static void frame(float partial) {
        for (int index = 0; index < now.length; index++) now[index] = before[index] + (after[index] - before[index]) * partial;
    }

    public static void test(double time) { asked = time; }

    private static float smooth(float low, float high, float value) {
        float share = Math.clamp((value - low) / (high - low), 0.0f, 1.0f);
        return share * share * (3.0f - 2.0f * share);
    }

    private static float cover(float place) { return place <= 1.0f ? smooth(0.0f, 1.0f, place) : 1.0f - smooth(1.0f, 2.0f, place); }

    // how much of the sky lies under the storm
    public static float cover() { return cover(now[PLACE]); }

    public static float heavy() { return now[HEAVY] * cover(); }

    // the warm light after a storm, strongest as the sky breaks open
    public static float relief() { return now[RELIEF] * now[RELIEF] * (3.0f - 2.0f * now[RELIEF]); }

    // the edges the storm lies between, from -1 at the land's edge it comes from to 1 at the one it goes to
    static float lead() { return NOWHERE + 2.1f * Math.min(1.0f, now[PLACE]); }

    static float trail() { return NOWHERE - 0.3f + 2.1f * Math.max(0.0f, now[PLACE] - 1.0f); }

    // how hard it rains or snows, which the front runs ahead of or behind
    static float wet() { return Math.max(now[WET], cover()); }

    static float along() { return (float) Math.atan2(alongZ, alongX); }

    // how free of the storm the sky is towards a place in it
    public static float open(float x, float y, float z) {
        if (now[PLACE] <= 0.0f) return 1.0f;
        float way = x * alongX + z * alongZ, at = way / (Math.abs(way) + Math.max(y, 0.0f) + 0.28f);
        return 1.0f - (1.0f - smooth(lead() - 0.3f, lead(), at)) * smooth(trail(), trail() + 0.3f, at);
    }

    static float glow() { return now[GLOW] * cover(); }

    static float[] glowSide() { return glowSide; }

    // the first drops wait until the front hangs over the land
    public static float drops(ClientLevel level, float rain) {
        return level.getRainLevel(1.0f) <= 0.0f || after[PLACE] >= 1.0f ? rain : rain * smooth(0.3f, 0.7f, after[PLACE]);
    }

    // how far the main clouds sink under a storm and how much deeper they hang, in blocks
    public static float sunk() { return 12.0f * cover(); }

    public static float deeper() { return 7.0f * cover(); }
}
