package honeydusk.visuals;

import com.mojang.blaze3d.platform.NativeImage;
import honeydusk.HoneyduskOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

public final class CloudShadows {
    public static final String INPUT = "honeydusk:cloud_map";
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("honeydusk", "textures/effect/cloud_map.png");
    private static final Identifier MAP = Identifier.withDefaultNamespace("textures/environment/clouds.png");
    private static final double CELL = 12.0;
    private static final float MIDDLE = 2.0f;
    // how much of the sunlight a cloud takes away under a high sun
    private static final float STRENGTH = 0.34f;

    private static DynamicTexture map;
    private static boolean replaced;
    private static volatile boolean stale;
    private static int width = 256, height = 256;
    private static double mapX, mapZ;
    private static float foot;
    private static long noted;
    // until when the shadows are shown at full strength for a trial, in nanoseconds
    private static long asked;

    private CloudShadows() {}

    public static boolean on() { return HoneyduskOptions.cloudShadows(); }

    public static void renew() { stale = true; }

    public static boolean replaced() {
        boolean was = replaced;
        replaced = false;
        return was;
    }

    public static void prepare() {
        if (map != null && !stale) return;
        stale = false;
        NativeImage image;
        try (var input = Minecraft.getInstance().getResourceManager().getResourceOrThrow(MAP).open()) {
            image = NativeImage.read(input);
        } catch (java.io.IOException | RuntimeException missing) {
            // no map, no clouds: an empty sky casts no shadow
            image = new NativeImage(NativeImage.Format.RGBA, 1, 1, true);
        }
        width = image.getWidth();
        height = image.getHeight();
        var packed = new NativeImage(NativeImage.Format.RGBA, width, height, false);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int east = (x + 1) % width, south = (y + 1) % height;
                packed.setPixel(x, y, cloud(image, east, south) << 24 | cloud(image, x, y) << 16 | cloud(image, east, y) << 8 | cloud(image, x, south));
            }
        }
        image.close();
        // a chain built earlier holds the texture itself, so a map of the same size is written into it
        if (map != null && map.getPixels() != null && map.getPixels().getWidth() == width && map.getPixels().getHeight() == height) {
            map.setPixels(packed);
            map.upload();
            return;
        }
        map = new DynamicTexture(() -> "Honeydusk cloud map", packed);
        replaced = true;
        Minecraft.getInstance().getTextureManager().register(TEXTURE, map);
    }

    private static int cloud(NativeImage map, int x, int y) { return (map.getPixel(x, y) >>> 24) < 10 ? 0 : 255; }

    public static void note(double x, double z, float level) {
        mapX = x;
        mapZ = z;
        foot = level;
        noted = System.nanoTime();
    }

    public static void test() { asked = System.nanoTime() + 60_000_000_000L; }

    static void gather(float[] place, float[] size, double cameraY, float sunUp, float rain, float open) {
        long now = System.nanoTime();
        // clouds that were not drawn in the last half second cast nothing
        boolean clouds = on() && now - noted < 500_000_000L;
        float high = Math.max(0.0f, Math.min(1.0f, (sunUp - 0.1f) / 0.25f));
        float strength = clouds ? STRENGTH * high * high * (3.0f - 2.0f * high) * (1.0f - rain) * Math.min(1.0f, open * 1.5f) : 0.0f;
        if (clouds && now < asked) strength = STRENGTH * 1.2f;
        double wideX = width * CELL, wideZ = height * CELL;
        place[0] = (float) (mapX - Math.floor(mapX / wideX) * wideX);
        place[1] = (float) (mapZ - Math.floor(mapZ / wideZ) * wideZ);
        place[2] = (float) (foot + MIDDLE - cameraY);
        place[3] = Math.min(1.0f, strength * HoneyduskOptions.cloudShadowStrength());
        size[0] = width;
        size[1] = height;
    }
}
