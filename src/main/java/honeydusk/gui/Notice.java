package honeydusk.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

// a blue plate that drops in at the top of the play screen when a key throws a switch, and the switch flips on it
public final class Notice {
    private static final float DROP = 0.28f, FLIP = 0.32f, STAY = 1.9f, LEAVE = 0.22f;
    private static final int BLUE = 0xFF7CA8E6, PALE = 0xFFF4F8FF;
    private static String name;
    private static boolean on;
    private static long since = -1L;

    private Notice() {}

    public static void show(String what, boolean nowOn) {
        name = what;
        on = nowOn;
        since = Util.getMillis();
    }

    public static boolean showing() { return since >= 0L; }

    public static void draw(GuiGraphicsExtractor graphics, int screenWide) {
        if (since < 0L || name == null) return;
        float age = (Util.getMillis() - since) / 1000.0f;
        if (age > STAY + LEAVE) {
            since = -1L;
            return;
        }
        // in with a little overshoot, out by rising
        float t = Math.min(1.0f, age / DROP) - 1.0f, in = 1.0f + 2.9f * t * t * t + 1.9f * t * t;
        float out = Math.max(0.0f, (age - STAY) / LEAVE);
        int wide = (int) Math.ceil(Type.BODY.width(name)) + 50, tall = 17;
        int left = (screenWide - wide) / 2, top = Math.round(-tall - 4 + (tall + 10) * in - (tall + 14) * out * out);
        Plate.tinted(graphics, left, top, left + wide, top + tall, BLUE, Plate.toward(BLUE, 0xFF000000, 0.38f), 2);
        Type.BODY.draw(graphics, name, left + 7, top + 5, PALE);
        // the switch starts where it was and flips once the plate has landed
        float flip = Math.max(0.0f, Math.min(1.0f, (age - DROP * 0.6f) / FLIP)), eased = 1.0f - (1.0f - flip) * (1.0f - flip) * (1.0f - flip);
        float slid = on ? eased : 1.0f - eased;
        SettingsScreen.lever(graphics, left + wide - 31, top + 8, slid, 0.0f, false, 0.0f);
    }
}
