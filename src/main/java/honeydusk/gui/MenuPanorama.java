package honeydusk.gui;

import com.mojang.blaze3d.platform.NativeImage;
import honeydusk.Honeydusk;
import honeydusk.HoneyduskOptions;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

public final class MenuPanorama {
    private static final int VIEWS = 6, WIDTH = 1600, HEIGHT = 900;
    private static final long SHOWN = 10_000L, MELT = 1_800L;
    private static final Identifier[] TEXTURES = new Identifier[VIEWS];
    private static CompletableFuture<int[][]> reading;
    private static boolean loaded, unreadable;

    private MenuPanorama() {}

    public static boolean on() { return HoneyduskOptions.menuPanorama() && !unreadable; }

    private static int[][] read() {
        try {
            var views = new int[VIEWS][];
            for (int view = 0; view < VIEWS; view++) {
                try (var stream = MenuPanorama.class.getResourceAsStream("/assets/honeydusk/textures/panorama/" + view + ".jpg")) {
                    if (stream == null) throw new IOException("View " + view + " is missing");
                    var picture = ImageIO.read(stream);
                    if (picture == null || picture.getWidth() != WIDTH || picture.getHeight() != HEIGHT) throw new IOException("View " + view + " cannot be read");
                    views[view] = picture.getRGB(0, 0, WIDTH, HEIGHT, null, 0, WIDTH);
                }
            }
            return views;
        } catch (IOException | RuntimeException failed) {
            Honeydusk.LOG.warn("Could not read the menu views: {}", failed.toString());
            return null;
        }
    }

    private static boolean load() {
        if (loaded) return true;
        if (unreadable) return false;
        if (reading == null) reading = CompletableFuture.supplyAsync(MenuPanorama::read);
        if (!reading.isDone()) return false;
        int[][] views = reading.join();
        reading = null;
        if (views == null) {
            unreadable = true;
            return false;
        }
        var textures = Minecraft.getInstance().getTextureManager();
        for (int view = 0; view < VIEWS; view++) {
            var image = new NativeImage(NativeImage.Format.RGBA, WIDTH, HEIGHT, false);
            int[] pixels = views[view];
            for (int y = 0; y < HEIGHT; y++) {
                for (int x = 0; x < WIDTH; x++) image.setPixel(x, y, pixels[y * WIDTH + x] | 0xFF000000);
            }
            var id = Identifier.fromNamespaceAndPath("honeydusk", "panorama/" + view);
            int index = view;
            textures.register(id, new DynamicTexture(() -> "Honeydusk panorama " + index, image));
            TEXTURES[view] = id;
        }
        loaded = true;
        return true;
    }

    public static boolean extract(GuiGraphicsExtractor graphics, int width, int height) {
        if (!on() || !load()) return false;
        long now = Util.getMillis();
        int view = (int) (now / SHOWN % VIEWS);
        long into = now % SHOWN;
        draw(graphics, view, width, height, into / (float) SHOWN, 1.0f);
        if (into > SHOWN - MELT) {
            // the next view comes up through this one, already drifting
            float share = (into - (SHOWN - MELT)) / (float) MELT;
            draw(graphics, (view + 1) % VIEWS, width, height, (into - SHOWN) / (float) SHOWN, share * share * (3.0f - 2.0f * share));
        }
        return true;
    }

    private static void draw(GuiGraphicsExtractor graphics, int view, int width, int height, float life, float alpha) {
        float zoom = 1.05f + 0.045f * (life + 0.18f);
        float scale = Math.max(width / (float) WIDTH, height / (float) HEIGHT) * zoom;
        float slide = (view % 2 == 0 ? 1.0f : -1.0f) * width * 0.012f * life;
        int color = Math.round(Math.max(0.0f, Math.min(1.0f, alpha)) * 255.0f) << 24 | 0xFFFFFF;
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(width * 0.5f + slide, height * 0.5f);
        pose.scale(scale, scale);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURES[view], -WIDTH / 2, -HEIGHT / 2, 0.0f, 0.0f, WIDTH, HEIGHT, WIDTH, HEIGHT, WIDTH, HEIGHT, color);
        pose.popMatrix();
    }
}
