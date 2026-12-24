package honeydusk.gui;

import com.mojang.blaze3d.platform.cursor.CursorType;
import honeydusk.Honeydusk;
import honeydusk.HoneyduskOptions;
import honeydusk.mixin.CursorTypeInvoker;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

public final class Pointers {
    public static final int RETRO = 1, PAW = 2;
    private static final int SIDE = 16;
    // the trail: how many ghosts follow the pointer, how far apart they are left in pixels of the screen, and how long one lasts, in milliseconds
    private static final int GHOSTS = 28;
    private static final float APART = 9.0f;
    private static final long LASTS = 240L;

    // a shape is sixteen rows of sixteen letters, the letters standing for the colours below, then where it points
    private record Shape(String[] rows, int hotX, int hotY) {}

    private static final Map<Character, Integer> INK = Map.of('#', 0xFF101014, '.', 0xFFFFFFFF, 'w', 0xFFF4EDE2, 'p', 0xFFF29CB2, 'o', 0xFFE0D2C0);

    private static final Shape RETRO_ARROW = new Shape(new String[] {
            "#               ",
            "##              ",
            "#.#             ",
            "#..#            ",
            "#...#           ",
            "#....#          ",
            "#.....#         ",
            "#......#        ",
            "#.......#       ",
            "#........#      ",
            "#.....#####     ",
            "#..#..#         ",
            "#.# #..#        ",
            "##  #..#        ",
            "#    #..#       ",
            "     ###        "}, 0, 0);
    private static final Shape RETRO_HAND = new Shape(new String[] {
            "     ##         ",
            "    #..#        ",
            "    #..#        ",
            "    #..#        ",
            "    #..###      ",
            "    #..#..###   ",
            " ## #..#..#..#  ",
            "#..##..#..#..## ",
            "#...#........#.#",
            " #..#..........#",
            "  #.#..........#",
            "  #............#",
            "   #...........#",
            "   #..........# ",
            "    #.........# ",
            "     #########  "}, 5, 0);
    private static final Shape RETRO_TEXT = new Shape(new String[] {
            "   ### ###      ",
            "      #         ",
            "      #         ",
            "      #         ",
            "      #         ",
            "      #         ",
            "      #         ",
            "      #         ",
            "      #         ",
            "      #         ",
            "      #         ",
            "      #         ",
            "      #         ",
            "      #         ",
            "      #         ",
            "   ### ###      "}, 6, 8);
    private static final Shape PAW_REST = new Shape(new String[] {
            "     ##  ##     ",
            "    #ww##ww#    ",
            "  ###pp##pp###  ",
            " #ww#pp##pp#ww# ",
            " #pp########pp# ",
            " #pp#wwwwww#pp# ",
            "  ##wwwwwwww##  ",
            "  #wwwppppwww#  ",
            "  #wwppppppww#  ",
            "  #wppppppppw#  ",
            "  #wppppppppw#  ",
            "  #wwppppppww#  ",
            "   #wwwwwwww#   ",
            "    #oooooo#    ",
            "     ######     ",
            "                "}, 7, 1);
    private static final Shape PAW_PRESS = new Shape(new String[] {
            "                ",
            "     ##  ##     ",
            "   ##pp##pp##   ",
            "  #pp#pp##pp#pp#",
            "  #pp########pp#",
            "  #pp#wwwwww#pp#",
            "  ###wwwwwwww###",
            "  #wwppppppppww#",
            "  #wppppppppppw#",
            "  #wppppppppppw#",
            "  #wppppppppppw#",
            "  #wwppppppppww#",
            "   #wwwwwwwwww# ",
            "    #oooooooo#  ",
            "     ########   ",
            "                "}, 8, 2);

    private static final Map<String, CursorType> MADE = new HashMap<>();
    private static final float[] GHOST_X = new float[GHOSTS], GHOST_Y = new float[GHOSTS];
    private static final long[] GHOST_AT = new long[GHOSTS];
    private static int ghost;
    private static float lastX, lastY;
    private static boolean placed;

    private Pointers() {}

    public static boolean on() { return HoneyduskOptions.pointerTheme(); }

    private static Shape shape(int style, String kind) {
        if (style == PAW) return kind.equals("pointing_hand") ? PAW_PRESS : PAW_REST;
        return kind.equals("pointing_hand") ? RETRO_HAND : kind.equals("ibeam") ? RETRO_TEXT : RETRO_ARROW;
    }

    // the pointer the theme puts in the place of the game's own, or the game's own where the theme has none
    public static CursorType themed(CursorType asked) {
        if (!on()) return asked;
        String kind = String.valueOf(asked);
        int style = HoneyduskOptions.pointerStyle();
        if (!kind.equals("default") && !kind.equals("arrow") && !kind.equals("pointing_hand") && !(kind.equals("ibeam") && style == RETRO)) return asked;
        int grown = HoneyduskOptions.pointerSize();
        String key = style + ":" + kind + ":" + grown;
        CursorType made = MADE.get(key);
        if (made == null && !MADE.containsKey(key)) {
            made = make(shape(style, kind), "honeydusk_" + style + "_" + kind + "_" + grown, grown);
            MADE.put(key, made);
        }
        return made == null ? asked : made;
    }

    // each drawn pixel takes so many of the screen's
    private static CursorType make(Shape shape, String name, int grown) {
        int wide = SIDE * grown;
        int[] pixels = new int[wide * wide];
        for (int y = 0; y < wide; y++) {
            String row = shape.rows[y / grown];
            for (int x = 0; x < wide; x++) pixels[y * wide + x] = INK.getOrDefault(row.charAt(x / grown), 0);
        }
        try {
            long handle = PointerHandle.make(pixels, wide, shape.hotX * grown, shape.hotY * grown);
            return handle == 0L ? null : CursorTypeInvoker.honeydusk$make(name, handle);
        } catch (RuntimeException | LinkageError failed) {
            Honeydusk.LOG.warn("Honeydusk could not make the pointer {}: {}", name, failed.toString());
            return null;
        }
    }

    // the ghosts the pointer leaves behind it as it moves, drawn over everything on the screen
    public static void trail(GuiGraphicsExtractor graphics) {
        if (!on() || !HoneyduskOptions.pointerTrail()) return;
        var game = Minecraft.getInstance();
        if (game.mouseHandler.isMouseGrabbed()) return;
        var window = game.getWindow();
        float scale = window.getGuiScaledWidth() / (float) Math.max(1, window.getScreenWidth());
        float x = (float) game.mouseHandler.getScaledXPos(window), y = (float) game.mouseHandler.getScaledYPos(window);
        long now = Util.getMillis();
        // a ghost is left for every stretch of the way the pointer has gone, so the trail has no gaps however fast it moves
        float apart = APART * scale, gone = (float) Math.hypot(x - lastX, y - lastY);
        if (!placed || gone > apart * GHOSTS) {
            placed = true;
            lastX = x;
            lastY = y;
        } else {
            while (gone >= apart) {
                lastX += (x - lastX) * apart / gone;
                lastY += (y - lastY) * apart / gone;
                gone -= apart;
                GHOST_X[ghost] = lastX;
                GHOST_Y[ghost] = lastY;
                GHOST_AT[ghost] = now;
                ghost = (ghost + 1) % GHOSTS;
            }
        }
        Shape shape = shape(HoneyduskOptions.pointerStyle(), "arrow");
        // a pixel of the pointer on the screen, in the units the screen is drawn in
        float pixel = HoneyduskOptions.pointerSize() * scale, lasts = LASTS * HoneyduskOptions.trailLength();
        boolean begun = false;
        for (int at = 0; at < GHOSTS; at++) {
            long age = now - GHOST_AT[at];
            if (GHOST_AT[at] == 0L || age >= lasts) continue;
            if (!begun) {
                begun = true;
                graphics.nextStratum();
            }
            // an older ghost is fainter and smaller, shrinking toward the point the pointer points with
            float young = 1.0f - age / lasts;
            int alpha = (int) (80 * young * young);
            float size = pixel * (0.55f + 0.45f * young);
            var pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(GHOST_X[at] - shape.hotX * size, GHOST_Y[at] - shape.hotY * size);
            pose.scale(size, size);
            for (int row = 0; row < SIDE; row++) {
                String letters = shape.rows[row];
                int from = 0;
                while (from < SIDE) {
                    char letter = letters.charAt(from);
                    int to = from + 1;
                    while (to < SIDE && letters.charAt(to) == letter) to++;
                    Integer ink = INK.get(letter);
                    if (ink != null) graphics.fill(from, row, to, row + 1, alpha << 24 | ink & 0xFFFFFF);
                    from = to;
                }
            }
            pose.popMatrix();
        }
    }

    private static long mewed;

    public static void pressed() {
        if (!on() || !HoneyduskOptions.pointerSound() || Minecraft.getInstance().mouseHandler.isMouseGrabbed()) return;
        if (HoneyduskOptions.pointerStyle() != PAW) {
            Sounds.blip();
            return;
        }
        Sounds.paw();
        // the cat does not mew at every press, and never twice in a breath
        long now = Util.getMillis();
        if (now - mewed > 900L && Math.random() < 0.45) {
            mewed = now;
            Sounds.mew((float) Math.random());
        }
    }
}
