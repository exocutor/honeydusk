package honeydusk.hud;

import com.mojang.blaze3d.platform.NativeImage;
import honeydusk.gui.Plate;
import honeydusk.gui.Type;
import honeydusk.render.Picture;
import it.unimi.dsi.fastutil.chars.Char2IntOpenHashMap;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

// what the helpers on the play screen are drawn with: their colours, small figures five units tall, and a few signs
final class Signs {
    static final int INK = 0xFF2C1E3A, PALE = 0xFFF4F8FF, GROUND = 0xFF1B2236, GROOVE = 0xFF3A3352;
    static final int BLUE = 0xFF88BAEE, LAVENDER = 0xFFB69EEA, PINK = 0xFFEE9CC4, YELLOW = 0xFFF0D480, GREEN = 0xFF96D6AC, PEACH = 0xFFF6B68C, ROSE = 0xFFEE9CA0;
    static final int HONEY = 0xFFFFC55C, GOOD = 0xFF4FB866, WARN = 0xFFE0A030, BAD = 0xFFE0605A;
    static final char TICK = 'v', CROSS = 'x', GLASS = 'g', DROP = 'D', HALF_DROP = 'd', ENDLESS = '~', HERE = 'o';
    // the eight ways from straight ahead on, clockwise
    static final String WAYS = "↑↗→↘↓↙←↖";

    private static final int CELL = 8;
    // each sign as its letter and its rows, '#' for what takes the colour asked for, the letters of the honey for its own
    private static final String[][] SIGNS = {
            {"0", ".##.", "#..#", "#..#", "#..#", ".##."}, {"1", ".#.", "##.", ".#.", ".#.", "###"}, {"2", "###.", "...#", ".##.", "#...", "####"},
            {"3", "###.", "...#", ".##.", "...#", "###."}, {"4", "#..#", "#..#", "####", "...#", "...#"}, {"5", "####", "#...", "###.", "...#", "###."},
            {"6", ".##.", "#...", "###.", "#..#", ".##."}, {"7", "####", "...#", "..#.", ".#..", ".#.."}, {"8", ".##.", "#..#", ".##.", "#..#", ".##."},
            {"9", ".##.", "#..#", ".###", "...#", ".##."}, {":", ".", "#", ".", "#", "."}, {"/", "..#", "..#", ".#.", "#..", "#.."},
            {"%", "#...#", "...#.", "..#..", ".#...", "#...#"}, {"+", "...", ".#.", "###", ".#.", "..."},
            {"M", "#...#", "##.##", "#.#.#", "#...#", "#...#"}, {"I", "#", "#", "#", "#", "#"}, {"V", "#.#", "#.#", "#.#", "#.#", ".#."}, {"X", "#.#", "#.#", ".#.", "#.#", "#.#"},
            {"v", ".....", "....#", "...#.", "#.#..", ".#..."}, {"x", "#...#", ".#.#.", "..#..", ".#.#.", "#...#"}, {"g", "#####", ".#.#.", "..#..", ".#.#.", "#####"},
            {"~", ".......", ".##.##.", "#..#..#", ".##.##.", "......."},
            {"↑", "...#...", "..###..", ".#####.", "#######", "..###..", "..###..", "..###.."}, {"↗", "..#####", "...####", "...####", "..#####", ".###..#", "###....", ".#....."},
            {"→", "...#...", "...##..", "######.", "#######", "######.", "...##..", "...#..."}, {"↘", ".#.....", "###....", ".###..#", "..#####", "...####", "...####", "..#####"},
            {"↓", "..###..", "..###..", "..###..", "#######", ".#####.", "..###..", "...#..."}, {"↙", ".....#.", "....###", "#..###.", "#####..", "####...", "####...", "#####.."},
            {"←", "...#...", "..##...", ".######", "#######", ".######", "..##...", "...#..."}, {"↖", "#####..", "####...", "####...", "#####..", "#..###.", "....###", ".....#."},
            {"o", ".......", "..###..", ".#####.", ".##.##.", ".#####.", "..###..", "......."},
            {"D", "...b...", "..bhb..", ".bylhb.", "bylhhhb", "bylhhhb", "bhhhhhb", ".bbbbb."},
            {"d", "...b...", "..bhb..", ".bgghb.", "bggghhb", "bggghhb", "bggghhb", ".bbbbb."}};
    private static final Char2IntOpenHashMap PLACES = new Char2IntOpenHashMap();
    private static Identifier sheet;
    private static boolean failed;

    private Signs() {}

    private static int honey(char part) {
        return switch (part) {
            case '#' -> 0xFFFFFFFF;
            case 'b' -> 0xFF96601E;
            case 'h' -> HONEY;
            case 'y' -> 0xFFFFDE94;
            case 'l' -> 0xFFFFF3DA;
            case 'g' -> GROOVE;
            default -> 0;
        };
    }

    private static boolean ready() {
        if (sheet != null || failed) return sheet != null;
        try {
            var image = new NativeImage(NativeImage.Format.RGBA, SIGNS.length * CELL, CELL, true);
            for (int index = 0; index < SIGNS.length; index++) {
                String[] sign = SIGNS[index];
                for (int row = 1; row < sign.length; row++) {
                    for (int x = 0; x < sign[row].length(); x++) {
                        int colour = honey(sign[row].charAt(x));
                        if (colour != 0) image.setPixel(index * CELL + x, row - 1, colour);
                    }
                }
                PLACES.put(sign[0].charAt(0), index << 4 | sign[1].length());
            }
            var name = Identifier.fromNamespaceAndPath("honeydusk", "small_signs");
            Picture.show("Honeydusk small signs", name, image);
            sheet = name;
        } catch (RuntimeException unmade) {
            failed = true;
        }
        return sheet != null;
    }

    static int width(String signs) {
        if (!ready()) return 0;
        int wide = -1;
        for (int at = 0; at < signs.length(); at++) wide += (PLACES.get(signs.charAt(at)) & 15) + 1;
        return Math.max(0, wide);
    }

    static void draw(GuiGraphicsExtractor graphics, String signs, int x, int y, int colour) {
        if (!ready()) return;
        for (int at = 0; at < signs.length(); at++) {
            int place = PLACES.get(signs.charAt(at)), wide = place & 15;
            graphics.blit(GuiPipeline.TEXTURED, sheet, x, y, (place >> 4) * (float) CELL, 0.0f, wide, CELL, wide, CELL, SIGNS.length * CELL, CELL, colour);
            x += wide + 1;
        }
    }

    // a pastel plate with a lip under it, two units tall
    static void plate(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, int tint) {
        Plate.tinted(graphics, left, top, right, bottom, tint, Plate.toward(tint, 0xFF000000, 0.42f), 2);
    }

    // a dark window let into a plate for a picture to stand in
    static void window(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, int ground) {
        graphics.fill(left + 1, top, right - 1, top + 1, ground);
        graphics.fill(left + 1, bottom - 1, right - 1, bottom, ground);
        graphics.fill(left, top + 1, right, bottom - 1, ground);
    }

    // a bar five units tall, with what it was a moment ago trailing behind what it is
    static void bar(GuiGraphicsExtractor graphics, int left, int top, int wide, float share, float trail, int colour) {
        graphics.fill(left, top, left + wide, top + 5, INK);
        int inner = wide - 2, full = Math.round(inner * Soft.hold(share, 0.0f, 1.0f)), was = Math.round(inner * Soft.hold(trail, 0.0f, 1.0f));
        if (share > 0.0f && full == 0) full = 1;
        graphics.fill(left + 1, top + 1, left + 1 + inner, top + 4, GROOVE);
        if (was > full) graphics.fill(left + 1 + full, top + 1, left + 1 + was, top + 4, PALE);
        if (full == 0) return;
        graphics.fill(left + 1, top + 1, left + 1 + full, top + 2, Plate.toward(colour, 0xFFFFFFFF, 0.45f));
        graphics.fill(left + 1, top + 2, left + 1 + full, top + 4, colour);
    }

    static int faded(int colour, float share) {
        return Math.round((colour >>> 24) * Soft.hold(share, 0.0f, 1.0f)) << 24 | colour & 0xFFFFFF;
    }

    // green while there is plenty, honey at the middle, red near the end
    static int measure(float share) {
        return share > 0.5f ? Plate.toward(WARN, GOOD, (share - 0.5f) * 2.0f) : Plate.toward(BAD, WARN, Math.max(0.0f, share) * 2.0f);
    }

    // the words cut to a width, three dots standing for what is left out
    static String fit(String words, float wide) {
        if (Type.BODY.width(words) <= wide) return words;
        int kept = words.length();
        while (kept > 0 && Type.BODY.width(words.substring(0, kept).stripTrailing() + "...") > wide) kept--;
        return words.substring(0, kept).stripTrailing() + "...";
    }
}
