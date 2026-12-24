package honeydusk.photo;

import honeydusk.Words;
import honeydusk.gui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

// what goes around the picture, and which part of the screen the picture keeps
final class PhotoFrame {
    record Box(int left, int top, int right, int bottom) {
        int wide() { return right - left; }

        int tall() { return bottom - top; }
    }

    private static final int BLACK = 0xFF08070C, VEIL = 0x15101E, CARD = 0xFFFFF7E6, CARD_SHADE = 0xFFE9DCC4, WELL = 0xFFD3C4AC, WRITING = 0xFF4A3550, PRINT = 0xFFB4813C;
    private static final double SCREEN = 2.39;

    private static int kind;
    private static float shown;

    private PhotoFrame() {}

    // the card and the window in it, for a screen of this size
    private static Box card(int width, int height) {
        int margin = Math.max(6, Math.round(height * 0.04f)), tall = height - 2 * margin;
        int wide = Math.min(width - 2 * margin, Math.round((tall - border(tall) - strip(tall)) * 1.2f) + 2 * border(tall));
        int left = (width - wide) / 2;
        return new Box(left, margin, left + wide, margin + tall);
    }

    private static int border(int tall) { return Math.round(tall * 0.045f); }

    private static int strip(int tall) { return Math.max(26, Math.round(tall * 0.15f)); }

    // the part of the screen that is saved
    static Box saved(int kind, int width, int height) {
        if (kind == PhotoLook.POLAROID) return card(width, height);
        if (kind != PhotoLook.SQUARE) return new Box(0, 0, width, height);
        int side = Math.min(width, height);
        return new Box((width - side) / 2, (height - side) / 2, (width - side) / 2 + side, (height - side) / 2 + side);
    }

    // the part of the screen the world is seen in
    private static Box window(int kind, int width, int height) {
        if (kind == PhotoLook.CINEMA) {
            int bar = bar(width, height);
            return new Box(0, bar, width, height - bar);
        }
        var saved = saved(kind, width, height);
        if (kind != PhotoLook.POLAROID) return saved;
        int border = border(saved.tall());
        return new Box(saved.left + border, saved.top + border, saved.right - border, saved.bottom - strip(saved.tall()));
    }

    private static int bar(int width, int height) { return Math.max(0, (int) Math.round((height - width / SCREEN) / 2.0)); }

    // half the size and the middle of the seen part, in uv from the lower left
    static float[] kept(float aspect) {
        int height = 1000, width = Math.round(1000 * aspect);
        var box = window(PhotoLook.FRAME.value(), width, height);
        return new float[] {box.wide() / 2.0f / width, box.tall() / 2.0f / height, (box.left + box.right) / 2.0f / width, 1.0f - (box.top + box.bottom) / 2.0f / height};
    }

    static void draw(GuiGraphicsExtractor graphics, int width, int height, float seconds, boolean clean) {
        int chosen = PhotoLook.FRAME.value();
        if (clean) {
            around(graphics, chosen, width, height, 1.0f, true);
            return;
        }
        // one frame leaves before the next comes in
        if (kind != chosen) {
            shown -= seconds * 6.0f;
            if (shown <= 0.0f || kind == PhotoLook.NO_FRAME) {
                shown = 0.0f;
                kind = chosen;
            }
        } else {
            shown = Math.min(1.0f, shown + seconds * 3.2f);
        }
        float left = 1.0f - Math.max(0.0f, shown), eased = 1.0f - left * left * left;
        around(graphics, kind, width, height, eased * PhotoMode.share(), false);
        if (PhotoLook.GRID.on()) grid(graphics, window(kind, width, height));
    }

    private static void around(GuiGraphicsExtractor graphics, int kind, int width, int height, float share, boolean clean) {
        if (kind == PhotoLook.CINEMA) {
            int bar = Math.round(bar(width, height) * share);
            graphics.fill(0, 0, width, bar, BLACK);
            graphics.fill(0, height - bar, width, height, BLACK);
        } else if (kind == PhotoLook.SQUARE && !clean) {
            var box = saved(kind, width, height);
            veil(graphics, box, width, height, share);
            int line = Math.round(200 * share) << 24 | 0xFFF3DA;
            graphics.fill(box.left - 1, 0, box.left, height, line);
            graphics.fill(box.right, 0, box.right + 1, height, line);
        } else if (kind == PhotoLook.POLAROID) {
            var card = saved(kind, width, height);
            if (!clean) veil(graphics, card, width, height, share);
            int sunk = Math.round((1.0f - share) * height);
            card(graphics, card, window(kind, width, height), sunk);
        }
    }

    private static void veil(GuiGraphicsExtractor graphics, Box box, int width, int height, float share) {
        int color = Math.round(178 * share) << 24 | VEIL;
        graphics.fill(0, 0, box.left, height, color);
        graphics.fill(box.right, 0, width, height, color);
        graphics.fill(box.left, 0, box.right, box.top, color);
        graphics.fill(box.left, box.bottom, box.right, height, color);
    }

    private static void card(GuiGraphicsExtractor graphics, Box card, Box window, int sunk) {
        graphics.fill(card.left, card.top + sunk, card.right, window.top + sunk, CARD);
        graphics.fill(card.left, window.top + sunk, window.left, window.bottom + sunk, CARD);
        graphics.fill(window.right, window.top + sunk, card.right, window.bottom + sunk, CARD);
        graphics.fill(card.left, window.bottom + sunk, card.right, card.bottom + sunk, CARD);
        graphics.fill(card.left, card.bottom - 2 + sunk, card.right, card.bottom + sunk, CARD_SHADE);
        graphics.fill(window.left - 1, window.top - 1 + sunk, window.right + 1, window.top + sunk, WELL);
        graphics.fill(window.left - 1, window.top + sunk, window.left, window.bottom + sunk, WELL);
        graphics.fill(window.right, window.top + sunk, window.right + 1, window.bottom + sunk, WELL);
        int strip = card.bottom - window.bottom, unit = Math.max(1, Math.round(strip / 40.0f));
        String caption = caption();
        int room = window.wide() - 4, size = Math.max(1, Math.round(strip * 0.4f / 8.0f));
        float wide = Type.BODY.width(caption);
        while (size > 1 && wide * size > room) size--;
        int markTall = PhotoLook.MARK.on() ? 8 * unit + 2 : 0, middle = window.bottom + (strip - markTall) / 2 + sunk;
        written(graphics, caption, window.left + (window.wide() - wide * size) / 2.0f, middle - 5 * size, size, WRITING);
        if (!PhotoLook.MARK.on()) return;
        float mark = (Type.BODY.width("Honeydusk") + 8) * unit;
        int left = Math.round(window.right - mark), top = card.bottom - 10 * unit - 3 + sunk;
        drop(graphics, left, top + unit, unit);
        written(graphics, "Honeydusk", left + 8 * unit, top, unit, PRINT);
    }

    // a drop of honey, five cells wide and seven tall
    private static void drop(GuiGraphicsExtractor graphics, int left, int top, int unit) {
        PhotoIcons.draw(graphics, PhotoIcons.DROP, left, top, unit, 0xFFF0A93C, 0xFFFFD98A);
    }

    private static void written(GuiGraphicsExtractor graphics, String text, float left, float top, int size, int color) {
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(Math.round(left), Math.round(top));
        pose.scale(size, size);
        Type.BODY.draw(graphics, text, 0, 0, color);
        pose.popMatrix();
    }

    // what the card says: the player's words, or else the name of the land
    static String caption() { return PhotoLook.caption.isBlank() ? land() : PhotoLook.caption; }

    static String land() {
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return "";
        var biome = game.level.getBiome(game.player.blockPosition()).unwrapKey();
        if (biome.isEmpty()) return "";
        return net.minecraft.network.chat.Component.translatable(biome.get().identifier().toLanguageKey("biome")).getString();
    }

    private static void grid(GuiGraphicsExtractor graphics, Box box) {
        int line = 0x70FFFFFF, shade = 0x38000000;
        for (int third = 1; third < 3; third++) {
            int x = box.left + box.wide() * third / 3, y = box.top + box.tall() * third / 3;
            graphics.fill(x, box.top, x + 1, box.bottom, line);
            graphics.fill(x + 1, box.top, x + 2, box.bottom, shade);
            graphics.fill(box.left, y, box.right, y + 1, line);
            graphics.fill(box.left, y + 1, box.right, y + 2, shade);
        }
    }

    static String savedSize(int width, int height) {
        var game = Minecraft.getInstance();
        int times = PhotoShot.times(game), scale = game.getWindow().getGuiScale();
        var box = saved(PhotoLook.FRAME.value(), width, height);
        boolean whole = PhotoLook.FRAME.value() < PhotoLook.SQUARE;
        int wide = whole ? game.getWindow().getWidth() : box.wide() * scale, tall = whole ? game.getWindow().getHeight() : box.tall() * scale;
        return wide * times + " x " + tall * times;
    }

    static String say(String key) { return Words.say("honeydusk.photo." + key); }
}
