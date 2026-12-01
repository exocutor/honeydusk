package honeydusk.visuals;

import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

public final class EndFlash {
    private static Method state, intensity;
    private static boolean none;

    private EndFlash() {}

    public static float intensity() {
        var game = Minecraft.getInstance();
        var level = game.level;
        if (none || level == null || level.dimension() != Level.END) return 0.0f;
        try {
            if (state == null) state = level.getClass().getMethod("endFlashState");
            Object flashes = state.invoke(level);
            if (flashes == null) return 0.0f;
            if (intensity == null) intensity = flashes.getClass().getMethod("getIntensity", float.class);
            return Math.max(0.0f, Math.min(1.0f, (Float) intensity.invoke(flashes, game.getDeltaTracker().getGameTimeDeltaPartialTick(false))));
        } catch (ReflectiveOperationException absent) {
            none = true;
            return 0.0f;
        }
    }
}