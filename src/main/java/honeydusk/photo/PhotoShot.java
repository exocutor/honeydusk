package honeydusk.photo;

import com.mojang.blaze3d.platform.NativeImage;
import honeydusk.Honeydusk;
import honeydusk.gui.Plate;
import honeydusk.gui.Sounds;
import honeydusk.gui.Type;
import honeydusk.render.Picture;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

// the shutter, the taking of the picture while it is closed, and the small print that comes out
final class PhotoShot {
    private enum Phase { READY, CLOSING, CLOSED, OPENING }

    private static final float CLOSE = 0.22f, HOLD = 0.12f, OPEN = 0.42f;
    private static final long MOST_PIXELS = 36_000_000L;
    private static final int LONGEST_SIDE = 16384;
    private static final int BLADE = 0xFF1A1626, RIM = 0xFFFFC55C, RIM_SOFT = 0xFFB87A34;

    private static Phase phase = Phase.READY;
    private static float age;
    private static int seenClosed;
    private static boolean exposed, exposing;

    private static final Identifier PRINT = Identifier.fromNamespaceAndPath("honeydusk", "photo_print");
    private static final float LANDS = 0.42f, DEVELOPS = 1.5f, STAYS = 8.0f, GOES = 0.3f;
    private static Path file;
    private static int printWide, printTall, wholeWide, wholeTall;
    private static float printAge = -1.0f, leaving;
    private static boolean failed, hovered, saving;

    private PhotoShot() {}

    static boolean exposing() { return exposing; }

    static boolean ready() { return phase == Phase.READY; }

    static void press() {
        if (phase != Phase.READY || saving || !PhotoMode.open() || PhotoMode.camera().gliding()) return;
        phase = Phase.CLOSING;
        age = 0.0f;
        exposed = false;
        seenClosed = 0;
        if (printAge >= 0.0f && leaving == 0.0f) leaving = 0.001f;
        Sounds.shutter(true);
    }

    static void cancel() {
        phase = Phase.READY;
        printAge = -1.0f;
    }

    static void advance(float seconds) {
        if (printAge >= 0.0f) {
            printAge += seconds;
            // a large picture is written for some seconds, the print waits for it
            if (saving) printAge = Math.min(printAge, LANDS + DEVELOPS * 1.6f);
            if (printAge > STAYS && !hovered && leaving == 0.0f) leaving = 0.001f;
            if (leaving > 0.0f) leaving += seconds;
            if (leaving > GOES) printAge = -1.0f;
        }
        if (phase == Phase.READY) return;
        age += seconds;
        if (phase == Phase.CLOSING && age >= CLOSE) {
            phase = Phase.CLOSED;
            age = 0.0f;
        } else if (phase == Phase.CLOSED) {
            seenClosed++;
            if (!exposed) age = 0.0f;
            else if (age >= HOLD) {
                phase = Phase.OPENING;
                age = 0.0f;
                Sounds.shutter(false);
            }
        } else if (phase == Phase.OPENING && age >= OPEN) {
            phase = Phase.READY;
        }
    }

    // between two frames, once the closed shutter has been on the screen
    static void tick(Minecraft game) {
        if (phase != Phase.CLOSED || exposed || seenClosed < 2) return;
        exposed = true;
        for (int times = times(game); times > 0; times = times > 2 ? 2 : times > 1 ? 1 : 0) {
            try {
                expose(game, times);
                return;
            } catch (RuntimeException | OutOfMemoryError unmade) {
                Honeydusk.LOG.warn("Honeydusk could not take the picture at {} times the window's size: {}", times, unmade.toString());
            }
        }
        failed = true;
        saving = false;
        print(0, 0);
    }

    // how many times larger than the window the picture comes out, as far as the graphics card can be trusted with it
    static int times(Minecraft game) {
        int width = game.getWindow().getWidth(), height = game.getWindow().getHeight(), times = 1 << PhotoLook.SIZE.value();
        while (times > 1 && ((long) width * times * height * times > MOST_PIXELS || Math.max(width, height) * times > LONGEST_SIDE)) times /= 2;
        return times;
    }

    private static void expose(Minecraft game, int times) {
        var window = game.getWindow();
        int width = window.getWidth(), height = window.getHeight(), scale = window.getGuiScale();
        var box = PhotoFrame.saved(PhotoLook.FRAME.value(), window.getGuiScaledWidth(), window.getGuiScaledHeight());
        boolean whole = PhotoLook.FRAME.value() < PhotoLook.SQUARE;
        int unit = scale * times;
        var kept = whole ? new PhotoFrame.Box(0, 0, width * times, height * times)
                : new PhotoFrame.Box(box.left() * unit, box.top() * unit, Math.min(width * times, box.right() * unit), Math.min(height * times, box.bottom() * unit));
        exposing = true;
        try {
            resize(game, width * times, height * times, unit);
            var delta = game.getDeltaTracker();
            var renderer = game.gameRenderer;
            renderer.update(delta);
            renderer.extract(delta, true);
            renderer.render();
            var folder = game.gameDirectory.toPath().resolve(Screenshot.SCREENSHOT_DIR);
            Screenshot.takeScreenshot(Minecraft.getInstance().gameRenderer.mainRenderTarget(), image -> Util.ioPool().execute(() -> keep(image, kept, folder, scale)));
        } finally {
            exposing = false;
            resize(game, width, height, scale);
        }
    }

    private static void resize(Minecraft game, int width, int height, int scale) {
        var window = game.getWindow();
        window.setWidth(width);
        window.setHeight(height);
        window.setGuiScale(scale);
        game.gameRenderer.resize(width, height);
    }

    private static void keep(NativeImage taken, PhotoFrame.Box kept, Path folder, int scale) {
        Path saved = null;
        try (taken) {
            var print = shrunk(taken, kept, scale);
            Minecraft.getInstance().execute(() -> {
                printWide = print.getWidth() / scale;
                printTall = print.getHeight() / scale;
                Picture.show("Honeydusk photo print", PRINT, print);
                failed = false;
                saving = true;
                file = null;
                print(kept.wide(), kept.tall());
            });
            Files.createDirectories(folder);
            String name = Util.getFilenameFormattedDateTime();
            saved = folder.resolve(name + ".png");
            for (int more = 1; Files.exists(saved); more++) saved = folder.resolve(name + "_" + more + ".png");
            if (kept.wide() == taken.getWidth() && kept.tall() == taken.getHeight()) {
                taken.writeToFile(saved);
            } else {
                try (var cut = new NativeImage(kept.wide(), kept.tall(), false)) {
                    for (int y = 0; y < kept.tall(); y++) for (int x = 0; x < kept.wide(); x++) cut.setPixel(x, y, taken.getPixel(kept.left() + x, kept.top() + y));
                    cut.writeToFile(saved);
                }
            }
        } catch (IOException | RuntimeException unwritable) {
            Honeydusk.LOG.warn("Honeydusk could not save the picture: {}", unwritable.toString());
            saved = null;
        }
        var where = saved;
        Minecraft.getInstance().execute(() -> {
            saving = false;
            file = where;
            if (where != null) return;
            failed = true;
            print(kept.wide(), kept.tall());
        });
    }

    private static NativeImage shrunk(NativeImage taken, PhotoFrame.Box kept, int scale) {
        double fit = Math.min(104.0 / kept.wide(), 70.0 / kept.tall());
        int wide = Math.max(8, (int) Math.round(kept.wide() * fit)), tall = Math.max(8, (int) Math.round(kept.tall() * fit));
        var small = new NativeImage(wide * scale, tall * scale, false);
        final int taps = 5;
        for (int y = 0; y < small.getHeight(); y++) {
            for (int x = 0; x < small.getWidth(); x++) {
                int red = 0, green = 0, blue = 0;
                for (int tap = 0; tap < taps * taps; tap++) {
                    int fromX = kept.left() + Math.min(kept.wide() - 1, (int) ((x + (tap % taps + 0.5) / taps) * kept.wide() / small.getWidth()));
                    int fromY = kept.top() + Math.min(kept.tall() - 1, (int) ((y + (tap / taps + 0.5) / taps) * kept.tall() / small.getHeight()));
                    int color = taken.getPixel(fromX, fromY);
                    red += color >> 16 & 255;
                    green += color >> 8 & 255;
                    blue += color & 255;
                }
                int all = taps * taps;
                small.setPixel(x, y, 0xFF000000 | red / all << 16 | green / all << 8 | blue / all);
            }
        }
        return small;
    }

    private static void print(int wide, int tall) {
        wholeWide = wide;
        wholeTall = tall;
        printAge = 0.0f;
        leaving = 0.0f;
        if (failed) Sounds.end();
        else Sounds.open();
    }

    // how far the shutter is closed
    private static float closed() {
        return switch (phase) {
            case READY -> 0.0f;
            case CLOSING -> (float) Math.pow(age / CLOSE, 1.6);
            case CLOSED -> 1.0f;
            case OPENING -> 1.0f - PhotoMode.smooth(Math.min(1.0f, age / OPEN));
        };
    }

    // a hole of eight corners in steps of a few units, that shrinks to nothing in the middle
    static void drawShutter(GuiGraphicsExtractor graphics, int width, int height) {
        float closed = closed();
        if (closed <= 0.0f) return;
        int cell = 4;
        double corner = Math.hypot(width, height) / 2.0, hole = corner * 1.09 * (1.0 - closed);
        for (int top = 0; top < height; top += cell) {
            double y = Math.abs(top + cell / 2.0 - height / 2.0);
            int bottom = Math.min(height, top + cell);
            double open = half(hole, y), rim = half(hole + cell * 1.5, y);
            int half = (int) (Math.round(open / cell) * cell), around = (int) (Math.round(rim / cell) * cell);
            if (closed >= 1.0f || around <= 0) {
                graphics.fill(0, top, width, bottom, BLADE);
                continue;
            }
            int middle = width / 2;
            graphics.fill(0, top, middle - around, bottom, BLADE);
            graphics.fill(middle + around, top, width, bottom, BLADE);
            if (half <= 0) {
                graphics.fill(middle - around, top, middle + around, bottom, RIM_SOFT);
            } else {
                graphics.fill(middle - around, top, middle - half, bottom, RIM);
                graphics.fill(middle + half, top, middle + around, bottom, RIM_SOFT);
            }
        }
    }

    private static double half(double hole, double y) {
        if (hole <= 0.0 || y >= hole) return 0.0;
        return Math.min(hole, hole * 1.414 - y);
    }

    private static final int PAD = 5, BUTTON = 14;

    private static PhotoFrame.Box plate() {
        int text = (int) Math.ceil(Type.BODY.width(PhotoFrame.say(failed ? "failed" : "saved")));
        int wide = failed ? text + 16 : Math.max(Math.max(printWide, 104), text) + 2 * PAD, tall = failed ? 18 : PAD + printTall + 5 + 10 + BUTTON + 7;
        float in = Math.min(1.0f, printAge / LANDS) - 1.0f, landed = 1.0f + 2.9f * in * in * in + 1.9f * in * in;
        float gone = Math.max(0.0f, leaving / GOES);
        int left = Math.round(-wide - 6 + (wide + 14) * landed - (wide + 16) * gone * gone);
        return new PhotoFrame.Box(left, 8, left + wide, 8 + tall);
    }

    static void drawPrint(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        hovered = false;
        if (printAge < 0.0f) return;
        var plate = plate();
        hovered = mouseX >= plate.left() && mouseX < plate.right() && mouseY >= plate.top() && mouseY < plate.bottom();
        if (failed) {
            Plate.tinted(graphics, plate.left(), plate.top(), plate.right(), plate.bottom(), 0xFFEE9CA0, 0xFF8C4A58, 2);
            Type.BODY.draw(graphics, PhotoFrame.say("failed"), plate.left() + 8, plate.top() + 5, 0xFF2C1E3A);
            return;
        }
        Plate.draw(graphics, plate.left(), plate.top(), plate.right(), plate.bottom(), 0xFFFFF7E6, 0xFFFFFFFF, 0xFFC9B08C, 2);
        int left = plate.left() + (plate.wide() - printWide) / 2, top = plate.top() + PAD;
        graphics.fill(left - 1, top - 1, left + printWide + 1, top + printTall + 1, 0xFFD3C4AC);
        graphics.blit(GuiPipeline.TEXTURED, PRINT, left, top, 0.0f, 0.0f, printWide, printTall, printWide, printTall);
        // the print comes out dark and clears up from the top
        float developed = Math.max(0.0f, printAge - LANDS * 0.7f) / DEVELOPS;
        for (int band = 0; band * 4 < printTall && developed < 1.6f; band++) {
            float veil = 1.0f - Math.clamp(developed * 1.6f - band * 4.0f / printTall * 0.6f, 0.0f, 1.0f);
            if (veil > 0.0f) graphics.fill(left, top + band * 4, left + printWide, Math.min(top + printTall, top + band * 4 + 4), Math.round(255 * veil * veil) << 24 | 0x2A2138);
        }
        int line = top + printTall + 5;
        Type.BODY.draw(graphics, PhotoFrame.say(saving ? "saving" : "saved"), plate.left() + PAD, line, 0xFF4A3550);
        String size = wholeWide + "x" + wholeTall;
        Type.BODY.draw(graphics, size, plate.right() - PAD - Type.BODY.width(size), line, 0xFFB4813C);
        for (int each = 0; each < 2; each++) {
            var box = button(plate, each);
            boolean over = mouseX >= box.left() && mouseX < box.right() && mouseY >= box.top() && mouseY < box.bottom() && !saving;
            int fill = saving ? 0xFFDDD0C0 : each == 0 ? 0xFFFFC55C : 0xFFB69EEA;
            Plate.tinted(graphics, box.left(), box.top() - (over ? 1 : 0), box.right(), box.bottom() - (over ? 1 : 0), fill, Plate.toward(fill, 0xFF000000, 0.4f), over ? 2 : 1);
            String name = PhotoFrame.say(each == 0 ? "open" : "folder");
            Type.BODY.draw(graphics, name, box.left() + (box.wide() - Type.BODY.width(name)) / 2.0f + 0.5f, box.top() + 3 - (over ? 1 : 0), 0xFF2C1E3A);
        }
    }

    private static PhotoFrame.Box button(PhotoFrame.Box plate, int which) {
        int wide = (plate.wide() - 2 * PAD - 4) / 2, left = plate.left() + PAD + which * (wide + 4), top = plate.bottom() - BUTTON - 4;
        return new PhotoFrame.Box(left, top, left + wide, top + BUTTON);
    }

    static boolean click(double x, double y) {
        if (printAge < 0.0f || !hovered) return false;
        if (failed || file == null) return true;
        for (int each = 0; each < 2; each++) {
            var box = button(plate(), each);
            if (x < box.left() || x >= box.right() || y < box.top() || y >= box.bottom()) continue;
            Sounds.press();
            com.mojang.blaze3d.Blaze3D.openPath(each == 0 ? file : file.getParent());
        }
        return true;
    }
}
