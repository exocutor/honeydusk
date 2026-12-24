package honeydusk.gui;

import com.mojang.blaze3d.platform.NativeImage;
import honeydusk.render.Picture;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

public final class Type {
    // the running text, and the headings at twice its size
    public static final Type BODY = new Type(1), TITLE = new Type(2);

    // a small capital's cell in the sheet: eight pixels each way, the letter at its left
    private static final int CELL = 8;
    // the small capitals, each as its letter and then its rows from the top, '#' for ink
    private static final String[][] LETTERS = {
            {"a", ".###.", "#...#", "#####", "#...#", "#...#"}, {"b", "####.", "#...#", "####.", "#...#", "####."},
            {"c", ".####", "#....", "#....", "#....", ".####"}, {"d", "####.", "#...#", "#...#", "#...#", "####."},
            {"e", "#####", "#....", "####.", "#....", "#####"}, {"f", "#####", "#....", "####.", "#....", "#...."},
            {"g", ".####", "#....", "#..##", "#...#", ".####"}, {"h", "#...#", "#...#", "#####", "#...#", "#...#"},
            {"i", "###", ".#.", ".#.", ".#.", "###"}, {"j", "..###", "....#", "....#", "#...#", ".###."},
            {"k", "#..#", "#.#.", "##..", "#.#.", "#..#"}, {"l", "#...", "#...", "#...", "#...", "####"},
            {"m", "#...#", "##.##", "#.#.#", "#...#", "#...#"}, {"n", "#...#", "##..#", "#.#.#", "#..##", "#...#"},
            {"o", ".###.", "#...#", "#...#", "#...#", ".###."}, {"p", "####.", "#...#", "####.", "#....", "#...."},
            {"q", ".###.", "#...#", "#...#", "#..#.", ".##.#"}, {"r", "####.", "#...#", "####.", "#..#.", "#...#"},
            {"s", ".####", "#....", ".###.", "....#", "####."}, {"t", "#####", "..#..", "..#..", "..#..", "..#.."},
            {"u", "#...#", "#...#", "#...#", "#...#", ".###."}, {"v", "#...#", "#...#", "#...#", ".#.#.", "..#.."},
            {"w", "#...#", "#...#", "#.#.#", "##.##", "#...#"}, {"x", "#...#", ".#.#.", "..#..", ".#.#.", "#...#"},
            {"y", "#...#", ".#.#.", "..#..", "..#..", "..#.."}, {"z", "#####", "...#.", "..#..", ".#...", "#####"},
            {"а", ".###.", "#...#", "#####", "#...#", "#...#"}, {"б", "#####", "#....", "####.", "#...#", "####."},
            {"в", "####.", "#...#", "####.", "#...#", "####."}, {"г", "####", "#...", "#...", "#...", "#..."},
            {"д", "..##.", ".#.#.", ".#.#.", ".#.#.", "#####", "#...#"}, {"е", "#####", "#....", "####.", "#....", "#####"},
            {"ё", ".#.#.", ".....", "#####", "#....", "####.", "#....", "#####"}, {"ж", "#.#.#", "#.#.#", ".###.", "#.#.#", "#.#.#"},
            {"з", "####.", "....#", ".###.", "....#", "####."}, {"и", "#...#", "#..##", "#.#.#", "##..#", "#...#"},
            {"й", ".###.", ".....", "#...#", "#..##", "#.#.#", "##..#", "#...#"}, {"к", "#..#", "#.#.", "##..", "#.#.", "#..#"},
            {"л", ".####", ".#..#", ".#..#", ".#..#", "#...#"}, {"м", "#...#", "##.##", "#.#.#", "#...#", "#...#"},
            {"н", "#...#", "#...#", "#####", "#...#", "#...#"}, {"о", ".###.", "#...#", "#...#", "#...#", ".###."},
            {"п", "#####", "#...#", "#...#", "#...#", "#...#"}, {"р", "####.", "#...#", "####.", "#....", "#...."},
            {"с", ".####", "#....", "#....", "#....", ".####"}, {"т", "#####", "..#..", "..#..", "..#..", "..#.."},
            {"у", "#...#", "#...#", ".####", "....#", "####."}, {"ф", ".###.", "#.#.#", "#.#.#", ".###.", "..#.."},
            {"х", "#...#", ".#.#.", "..#..", ".#.#.", "#...#"}, {"ц", "#..#.", "#..#.", "#..#.", "#..#.", "#####", "....#"},
            {"ч", "#...#", "#...#", ".####", "....#", "....#"}, {"ш", "#.#.#", "#.#.#", "#.#.#", "#.#.#", "#####"},
            {"щ", "#.#.#.", "#.#.#.", "#.#.#.", "#.#.#.", "######", ".....#"}, {"ъ", "##...", ".#...", ".###.", ".#..#", ".###."},
            {"ы", "#....#", "#....#", "###..#", "#..#.#", "###..#"}, {"ь", "#....", "#....", "####.", "#...#", "####."},
            {"э", "####.", "....#", ".####", "....#", "####."}, {"ю", "#..##.", "#.#..#", "###..#", "#.#..#", "#..##."},
            {"я", ".####", "#...#", ".####", ".#..#", "#...#"}};

    private static final Int2IntOpenHashMap PLACES = new Int2IntOpenHashMap();
    private static Identifier sheet;
    private static boolean failed;

    private final int size;
    // how wide each text is at its natural size
    private static final Map<String, Integer> WIDTHS = new HashMap<>();

    private Type(int size) { this.size = size; }

    // the game's own font stands in for letters the sheet has none of, so its widths change with the language and the packs
    static void forget() { WIDTHS.clear(); }

    // where along the sheet its one full cell lies, for whatever is drawn in a single colour
    static float ink() { return (LETTERS.length + 0.5f) / (LETTERS.length + 1); }

    static Identifier sheet() {
        if (sheet != null || failed) return sheet;
        try {
            var image = new NativeImage(NativeImage.Format.RGBA, (LETTERS.length + 1) * CELL, CELL, true);
            for (int y = 0; y < CELL; y++) for (int x = 0; x < CELL; x++) image.setPixel(LETTERS.length * CELL + x, y, 0xFFFFFFFF);
            for (int index = 0; index < LETTERS.length; index++) {
                String[] letter = LETTERS[index];
                int rows = letter.length - 1, top = rows == 7 ? 0 : 2, wide = 0;
                for (int row = 0; row < rows; row++) {
                    String pattern = letter[row + 1];
                    wide = Math.max(wide, pattern.length());
                    for (int x = 0; x < pattern.length(); x++) if (pattern.charAt(x) == '#') image.setPixel(index * CELL + x, top + row, 0xFFFFFFFF);
                }
                PLACES.put(letter[0].codePointAt(0), index << 4 | wide);
            }
            var id = Identifier.fromNamespaceAndPath("honeydusk", "small_capitals");
            Picture.show("Honeydusk small capitals", id, image);
            sheet = id;
        } catch (RuntimeException unmade) {
            failed = true;
        }
        return sheet;
    }

    private static int runEnd(String text, int from, boolean small) {
        int at = from;
        while (at < text.length() && PLACES.containsKey(text.charAt(at)) == small) at++;
        return at;
    }

    public float width(String text) {
        Integer known = WIDTHS.get(text);
        if (known == null) {
            if (WIDTHS.size() > 4000) WIDTHS.clear();
            WIDTHS.put(text, known = measured(text));
        }
        return known * size;
    }

    private static int measured(String text) {
        var font = Minecraft.getInstance().font;
        if (sheet() == null) return font.width(text);
        int wide = 0;
        for (int at = 0; at < text.length(); ) {
            boolean small = PLACES.containsKey(text.charAt(at));
            int end = runEnd(text, at, small);
            if (small) for (int each = at; each < end; each++) wide += (PLACES.get(text.charAt(each)) & 15) + 1;
            else wide += font.width(text.substring(at, end));
            at = end;
        }
        return wide;
    }

    public float draw(GuiGraphicsExtractor graphics, String text, float x, float y, int color) {
        var font = Minecraft.getInstance().font;
        var letters = sheet();
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(Math.round(x), Math.round(y));
        pose.scale(size, size);
        int pen = 0;
        if (letters == null) {
            graphics.text(font, text, 0, 0, color, false);
            pen = font.width(text);
        } else {
            for (int at = 0; at < text.length(); ) {
                boolean small = PLACES.containsKey(text.charAt(at));
                int end = runEnd(text, at, small);
                if (small) {
                    for (int each = at; each < end; each++) {
                        int place = PLACES.get(text.charAt(each)), wide = place & 15;
                        graphics.blit(GuiPipeline.TEXTURED, letters, pen, 0, (place >> 4) * (float) CELL, 0.0f, wide, CELL, wide, CELL, (LETTERS.length + 1) * CELL, CELL, color);
                        pen += wide + 1;
                    }
                } else {
                    String run = text.substring(at, end);
                    graphics.text(font, run, pen, 0, color, false);
                    pen += font.width(run);
                }
                at = end;
            }
        }
        pose.popMatrix();
        return pen * size;
    }

    public List<String> wrap(String text, float wide) {
        var lines = new ArrayList<String>();
        var line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (line.length() > 0 && width(line + " " + word) > wide) {
                lines.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0) line.append(' ');
            line.append(word);
        }
        if (line.length() > 0) lines.add(line.toString());
        return lines;
    }
}
