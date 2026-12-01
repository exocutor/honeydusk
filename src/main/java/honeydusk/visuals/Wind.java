package honeydusk.visuals;

import net.minecraft.world.level.Level;

public final class Wind {
    private Wind() {}

    public static float heading(Level level) {
        double time = level.getGameTime();
        return (float) (time * 0.00011 + Math.sin(time * 0.00023) * 1.3 + Math.sin(time * 0.00061 + 1.7) * 0.5);
    }

    public static float strength(Level level) {
        double time = level.getGameTime();
        float calm = 0.35f + 0.15f * (float) Math.sin(time * 0.00071 + 0.4) + 0.08f * (float) Math.sin(time * 0.0031);
        return Math.min(1.0f, calm + level.getRainLevel(1.0f) * 0.3f + level.getThunderLevel(1.0f) * 0.35f);
    }

    public static float x(Level level) { return (float) Math.cos(heading(level)) * strength(level); }

    public static float z(Level level) { return (float) Math.sin(heading(level)) * strength(level); }
}
