package honeydusk.visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

public final class EndFlash {
    // a flash asked for by command: when, and how long it burns, in ticks
    private static final double ASKED_LIFE = 170.0;
    private static double asked = -1.0e12;

    private EndFlash() {}

    public static float intensity() {
        var game = Minecraft.getInstance();
        var level = game.level;
        if (level == null || level.dimension() != Level.END) return 0.0f;
        float partial = game.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double age = (level.getGameTime() + partial - asked) / ASKED_LIFE;
        if (age >= 0.0 && age < 1.0) return swell((float) Math.sin(age * Math.PI));
        var flashes = level.endFlashState();
        return flashes == null ? 0.0f : swell(Math.clamp(flashes.getIntensity(partial), 0.0f, 1.0f));
    }

    // it comes and goes softly
    private static float swell(float light) { return light * light; }

    public static boolean asked(Level level) { return level.getGameTime() - asked < ASKED_LIFE; }

    // burns in the part of the sky the viewer looks at
    public static void test(Level level, float yawDegrees, float pitchDegrees) {
        asked = level.getGameTime();
        EndSky.flare(Math.clamp(pitchDegrees, -60.0f, 0.0f), yawDegrees);
    }
}
