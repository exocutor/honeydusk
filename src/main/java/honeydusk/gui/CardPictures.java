package honeydusk.gui;

import com.mojang.blaze3d.platform.NativeImage;
import honeydusk.render.Picture;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

// the cards' pictures, read and brought to the exact size they are shown at off the render thread
final class CardPictures {
    // how many pictures are handed to the graphics card in one frame at the most
    private static final int EACH_FRAME = 4;

    static final class Shown {
        Identifier name;
        long since;
        private int wide, tall;
        private CompletableFuture<NativeImage> made;
    }

    private final Map<String, Shown> pictures = new HashMap<>();
    private int handed;

    void frame() { handed = 0; }

    // the picture at this size in pixels of the screen, its name is null until there is something to draw
    Shown at(String key, int wide, int tall) {
        var shown = pictures.computeIfAbsent(key, asked -> new Shown());
        if (shown.wide != wide || shown.tall != tall) {
            forget(shown);
            shown.wide = wide;
            shown.tall = tall;
            shown.made = CompletableFuture.supplyAsync(() -> make(key, wide, tall), Util.backgroundExecutor());
        }
        if (shown.made != null && shown.made.isDone() && handed < EACH_FRAME) {
            var image = shown.made.getNow(null);
            shown.made = null;
            if (image != null) {
                handed++;
                var name = Identifier.fromNamespaceAndPath("honeydusk", "gui_preview/" + key.replace('-', '_'));
                Picture.show("Honeydusk drawing " + key, name, image);
                if (shown.name == null) shown.since = Util.getMillis();
                shown.name = name;
            }
        }
        return shown;
    }

    void close() {
        for (var shown : pictures.values()) {
            if (shown.name != null) Picture.drop(shown.name);
            forget(shown);
        }
        pictures.clear();
    }

    private static void forget(Shown shown) {
        if (shown.made != null) shown.made.thenAccept(image -> { if (image != null) image.close(); });
        shown.made = null;
    }

    private static NativeImage make(String key, int wide, int tall) {
        try (var stream = CardPictures.class.getResourceAsStream("/assets/honeydusk/textures/gui/preview/" + key + ".png")) {
            if (stream == null) return null;
            try (var whole = NativeImage.read(stream)) {
                return sized(whole, wide, tall);
            }
        } catch (IOException | RuntimeException unreadable) {
            return null;
        }
    }

    // each pixel is the mean of what it covers, so drawn pixels keep even edges at any size, what does not fit the shape is cut off evenly
    private static NativeImage sized(NativeImage from, int wide, int tall) {
        double scale = Math.min(from.getWidth() / (double) wide, from.getHeight() / (double) tall);
        double left = (from.getWidth() - wide * scale) / 2.0, top = (from.getHeight() - tall * scale) / 2.0;
        int[] pixels = from.getPixels();
        int across = from.getWidth(), down = from.getHeight();
        var made = new NativeImage(NativeImage.Format.RGBA, wide, tall, false);
        for (int y = 0; y < tall; y++) {
            double y0 = top + y * scale, y1 = y0 + scale;
            for (int x = 0; x < wide; x++) {
                double x0 = left + x * scale, x1 = x0 + scale, red = 0.0, green = 0.0, blue = 0.0, all = 0.0;
                for (int v = (int) y0; v < Math.min(down, Math.ceil(y1 - 1.0e-6)); v++) {
                    double high = Math.min(y1, v + 1) - Math.max(y0, v);
                    for (int u = (int) x0; u < Math.min(across, Math.ceil(x1 - 1.0e-6)); u++) {
                        double share = high * (Math.min(x1, u + 1) - Math.max(x0, u));
                        int pixel = pixels[v * across + u];
                        red += (pixel >> 16 & 255) * share;
                        green += (pixel >> 8 & 255) * share;
                        blue += (pixel & 255) * share;
                        all += share;
                    }
                }
                made.setPixel(x, y, 0xFF000000 | (int) Math.round(red / all) << 16 | (int) Math.round(green / all) << 8 | (int) Math.round(blue / all));
            }
        }
        return made;
    }
}
