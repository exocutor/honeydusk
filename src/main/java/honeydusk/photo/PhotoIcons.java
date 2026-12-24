package honeydusk.photo;

import net.minecraft.client.gui.GuiGraphicsExtractor;

// small pictures drawn cell by cell: '#' in the first colour, '+' in the second
final class PhotoIcons {
    static final String[] CAMERA = {"...###....", ".########.", ".#......#.", ".#.####.#.", ".#.#++#.#.", ".#.#++#.#.", ".#.####.#.", ".########."};
    static final String[] SUN = {"....##....", ".#......#.", "...####...", "..######..", "#.######.#", "#.######.#", "..######..", "...####...", ".#......#.", "....##...."};
    static final String[] DROPS = {"....##....", "...####...", "..######..", "..#++###..", ".##+#####.", ".##+#####.", ".########.", "..######..", "...####..."};
    static final String[] FRAME = {"##########", "#........#", "#.....++.#", "#..#..++.#", "#.###....#", "#.#####..#", "##########", "##########", "##########"};
    static final String[] FIGURE = {"...####...", "...#++#...", "...####...", ".########.", ".#.####.#.", ".#.####.#.", "...####...", "...#..#...", "...#..#...", "...#..#..."};
    static final String[] DROP = {"..#..", "..#..", ".###.", ".#+#.", "##+##", "#####", ".###."};
    static final String[] CROSS = {"#.....#", "##...##", ".##.##.", "..###..", ".##.##.", "##...##", "#.....#"};
    static final String[] EYE = {"...###...", ".##...##.", "#...#...#", "#..###..#", "#...#...#", ".##...##.", "...###..."};

    private PhotoIcons() {}

    static int wide(String[] rows) { return rows[0].length(); }

    static void draw(GuiGraphicsExtractor graphics, String[] rows, int left, int top, int unit, int color, int light) {
        for (int y = 0; y < rows.length; y++) {
            String row = rows[y];
            for (int x = 0; x < row.length(); ) {
                char ink = row.charAt(x);
                int end = x + 1;
                while (end < row.length() && row.charAt(end) == ink) end++;
                if (ink != '.') graphics.fill(left + x * unit, top + y * unit, left + end * unit, top + (y + 1) * unit, ink == '#' ? color : light);
                x = end;
            }
        }
    }
}
