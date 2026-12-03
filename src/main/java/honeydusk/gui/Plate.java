package honeydusk.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

// a plate in the manner of the mod's art: a fill, a rim one unit wide with its corners cut, a lip under it
public final class Plate {
    private Plate() {}

    // the parts never overlap, so a plate of see-through colours is even all over
    public static void draw(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, int fill, int rim, int lipColor, int lip) {
        if (right - left < 3 || bottom - top < 3) return;
        if (lip > 0) graphics.fill(left + 1, bottom, right - 1, bottom + lip, lipColor);
        graphics.fill(left + 1, top, right - 1, top + 1, rim);
        graphics.fill(left + 1, bottom - 1, right - 1, bottom, rim);
        graphics.fill(left, top + 1, left + 1, bottom - 1, rim);
        graphics.fill(right - 1, top + 1, right, bottom - 1, rim);
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, fill);
    }

    // a plate of one colour, its rim a good deal lighter
    public static void tinted(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, int fill, int lipColor, int lip) {
        draw(graphics, left, top, right, bottom, fill, toward(fill, 0xFFFFFFFF, 0.45f) & 0xFFFFFF | fill & 0xFF000000, lipColor, lip);
    }

    // a line of dots from one place to another, bright at the end that leans on something and fading away from it
    public static void dots(GuiGraphicsExtractor graphics, int from, int to, int y, int color, boolean brightAtEnd) {
        int length = Math.max(1, to - from);
        for (int x = from; x + 2 <= to; x += 4) {
            float along = (x - from) / (float) length, share = 0.15f + 0.85f * (brightAtEnd ? along : 1.0f - along);
            int alpha = Math.round((color >>> 24) * share);
            if (alpha > 8) graphics.fill(x, y, x + 2, y + 2, alpha << 24 | color & 0xFFFFFF);
        }
    }

    public static int toward(int from, int to, float share) {
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int a = from >>> shift & 255, b = to >>> shift & 255;
            result |= Math.round(a + (b - a) * share) << shift;
        }
        return result;
    }
}
