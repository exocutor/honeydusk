package honeydusk.gui;

import honeydusk.Clock;
import honeydusk.HoneyduskOptions;

// the frame round the chosen hotbar slot slides to the next one with a little overshoot instead of jumping there
public final class HotbarGlide {
    // how stiff the spring is and how much of its swing it keeps, per second
    private static final float STIFF = 520.0f, DAMP = 34.0f;
    private static float shown = Float.NaN, speed;
    private static long last;

    private HotbarGlide() {}

    // where the frame is drawn, in gui pixels, for the slot it belongs at
    public static float at(int target) {
        long now = Clock.nanos();
        float passed = Math.min(0.05f, (now - last) / 1.0e9f) * HoneyduskOptions.hotbarSpeed();
        last = now;
        if (!HoneyduskOptions.hotbarGlide() || Float.isNaN(shown) || passed <= 0.0f) {
            shown = target;
            speed = 0.0f;
            return target;
        }
        // small steps keep the spring steady when frames are slow
        for (int step = 0; step < 4; step++) {
            float dt = passed / 4.0f;
            speed += ((target - shown) * STIFF - speed * DAMP) * dt;
            shown += speed * dt;
        }
        if (Math.abs(target - shown) < 0.02f && Math.abs(speed) < 0.5f) {
            shown = target;
            speed = 0.0f;
        }
        return shown;
    }
}
