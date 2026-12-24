package honeydusk.gui;

import honeydusk.Clock;
import honeydusk.HoneyduskOptions;
import java.util.WeakHashMap;
import org.joml.Matrix3x2fStack;

// a chest or inventory window grows out of a slightly smaller size as it opens, a touch past its size and back
public final class WindowPop {
    // how long the opening lasts, in seconds, and how small the window starts
    private static final float LASTS = 0.22f, FROM = 0.86f;
    private static final WeakHashMap<Object, Long> OPENED = new WeakHashMap<>();
    // the pose the window's panel, drawn after the dimmed world, is still grown on, or null
    private static Matrix3x2fStack panel;
    // how the window being drawn is grown: its scale, and where the corner of the screen comes to lie
    private static float scale = 1.0f, cornerX, cornerY;

    private WindowPop() {}

    // the panel is drawn grown as well as the slots, the world behind is not
    public static void panel(Object screen, Matrix3x2fStack pose, int wide, int tall) {
        pose.pushMatrix();
        panel = pose;
        apply(screen, pose, wide, tall);
    }

    public static void contents(Object screen, Matrix3x2fStack pose, int wide, int tall) {
        if (panel == pose) pose.popMatrix();
        panel = null;
        pose.pushMatrix();
        apply(screen, pose, wide, tall);
    }

    private static void apply(Object screen, Matrix3x2fStack pose, int wide, int tall) {
        rest();
        if (!HoneyduskOptions.windowPop()) return;
        long now = Clock.nanos();
        float t = (now - OPENED.computeIfAbsent(screen, opened -> now)) / 1.0e9f / LASTS * HoneyduskOptions.windowSpeed();
        if (t >= 1.0f) return;
        // ease out with a small overshoot past full size
        float u = t - 1.0f, grown = 1.0f + 2.2f * u * u * u + 1.2f * u * u;
        scale = FROM + (1.0f - FROM) * grown;
        cornerX = wide / 2.0f * (1.0f - scale);
        cornerY = tall / 2.0f * (1.0f - scale) + (1.0f - grown) * 6.0f;
        pose.translate(cornerX, cornerY);
        pose.scale(scale, scale);
    }

    public static void rest() {
        scale = 1.0f;
        cornerX = cornerY = 0.0f;
    }

    public static float size(float size) { return size * scale; }

    public static int x(int x) { return Math.round(cornerX + x * scale); }

    public static int y(int y) { return Math.round(cornerY + y * scale); }
}
