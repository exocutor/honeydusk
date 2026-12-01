package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import honeydusk.Keys;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

public final class Zoom {
    private static final float LEAST = 1.5f, MOST = 12.0f;
    private static float times = 4.0f;
    private static boolean held;
    // whether the view was set gliding for the zoom, to be let go with it
    private static boolean gliding;

    private Zoom() {}

    public static boolean on() { return held; }

    public static float field() { return held ? 1.0f / times : 1.0f; }

    public static double turning() { return held ? 1.0 / times : 1.0; }

    public static void wheel(double steps) {
        if (!HoneyduskOptions.zoomScroll()) return;
        times = Mth.clamp(times * (float) Math.pow(1.18, steps), LEAST, MOST);
    }

    public static void tick(Minecraft game) {
        boolean now = Keys.zooming() && game.player != null && game.mouseHandler.isMouseGrabbed();
        if (now && !held) times = HoneyduskOptions.zoomLevel();
        held = now;
        if (held && HoneyduskOptions.zoomSmooth() && !game.options.smoothCamera) {
            game.options.smoothCamera = true;
            gliding = true;
        } else if (!held && gliding) {
            game.options.smoothCamera = false;
            gliding = false;
        }
    }
}
