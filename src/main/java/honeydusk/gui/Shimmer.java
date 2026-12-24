package honeydusk.gui;

public final class Shimmer {
    // the ring of dusk
    public static final int[] DUSK = {0xFFFFC14D, 0xFFFF8A5C, 0xFFE879B9, 0xFFA98BFF, 0xFF6FB6FF, 0xFFA98BFF, 0xFFE879B9, 0xFFFF8A5C};

    private Shimmer() {}

    public static int blend(int[] ring, float at) {
        float turn = (at - (float) Math.floor(at)) * ring.length;
        int from = (int) turn % ring.length;
        return mix(ring[from], ring[(from + 1) % ring.length], turn - (int) turn);
    }

    public static int letter(int place, float seconds) { return blend(DUSK, place * 0.085f - seconds * 0.28f); }

    private static int mix(int from, int to, float share) {
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int a = from >>> shift & 255, b = to >>> shift & 255;
            result |= Math.round(a + (b - a) * share) << shift;
        }
        return result;
    }

    // a line of text whose colours run along it
    public static void line(net.minecraft.client.gui.GuiGraphicsExtractor graphics, net.minecraft.client.gui.Font font, String text, int left, int top, boolean shadow) {
        float seconds = (System.nanoTime() % 3_600_000_000_000L) / 1.0e9f;
        int pen = left;
        for (int place = 0; place < text.length(); place++) {
            String letter = text.substring(place, place + 1);
            graphics.text(font, letter, pen, top, letter(place, seconds), shadow);
            pen += font.width(letter);
        }
    }
}
