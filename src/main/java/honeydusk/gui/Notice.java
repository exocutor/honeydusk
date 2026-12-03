package honeydusk.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

// a blue plate that drops in at the top of the play screen when a key throws a switch, and the switch flips on it
public final class Notice {
    private static final float DROP = 0.28f, FLIP = 0.32f, STAY = 1.9f, LEAVE = 0.22f;
    private static final int BLUE = 0xFF7CA8E6, PALE = 0xFFF4F8FF, INK = 0xFF2C1E3A, GROOVE = 0xFF5A4A70, HONEY = 0xFFFFC55C;
    private static String name;
    private static boolean on;
    private static long since = -1L;

    private Notice() {}

    public static void show(String what, boolean nowOn) {
        name = what;
        on = nowOn;
        since = Util.getMillis();
    }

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
        lever(graphics, left + wide - 31, top + 8, slid);
    }

    private static void lever(GuiGraphicsExtractor graphics, int left, int middle, float slid) {
        int right = left + 24, groove = middle - 3, knob = left + Math.round(16.0f * slid);
        graphics.fill(left, groove, right, groove + 6, INK);
        graphics.fill(left + 1, groove + 1, right - 1, groove + 5, GROOVE);
        int honey = Plate.toward(GROOVE, HONEY, slid);
        if (knob + 4 > left + 1) {
            graphics.fill(left + 1, groove + 1, knob + 4, groove + 5, honey);
            graphics.fill(left + 1, groove + 1, knob + 4, groove + 2, Plate.toward(honey, 0xFFFFFFFF, 0.35f * slid));
        }
        int top = middle - 5;
        graphics.fill(knob - 1, top - 1, knob + 9, top + 11, INK);
        graphics.fill(knob, top, knob + 8, top + 10, 0xFFFFFFFF);
        graphics.fill(knob, top + 8, knob + 8, top + 10, 0xFFD8CCE0);
        graphics.fill(knob + 3, top + 3, knob + 5, top + 6, Plate.toward(0xFFD8CCE0, HONEY, slid));
    }
}
