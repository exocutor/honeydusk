package honeydusk.visuals;

import com.mojang.blaze3d.platform.NativeImage;
import honeydusk.mixin.SpriteImageAccess;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.io.IOException;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;

// a picture bits are cut from: where it lies on its sheet and which of its spots are solid. A spot is as large as a pixel of the land
final class Cut {
    // which pixels of a creature's texture are solid
    record Skin(int wide, int tall, boolean[] solid) {
        boolean at(float u, float v) {
            if (solid == null) return true;
            return solid[Math.clamp((int) (u * wide), 0, wide - 1) + Math.clamp((int) (v * tall), 0, tall - 1) * wide];
        }
    }

    private static final Skin WHOLE = new Skin(1, 1, null);
    // the widest bit is so many spots across
    static final int BROAD = 3;
    private static final Reference2ObjectOpenHashMap<TextureAtlasSprite, Cut> SPRITES = new Reference2ObjectOpenHashMap<>();
    private static final Object2ObjectOpenHashMap<Identifier, Skin> SKINS = new Object2ObjectOpenHashMap<>();

    final Identifier sheet;
    // u and v of the picture's corner, and how far one spot reaches
    final float left, top, across, down;
    // spots as x and y in one byte: those with solid ones all round to the right and below, and all solid ones
    private final byte[] broad, single;
    // the colour of the whole, its light spots counting most
    final int tone;

    private Cut(TextureAtlasSprite sprite) {
        sheet = sprite.atlasLocation();
        var contents = sprite.contents();
        int wide = contents.width(), tall = contents.height(), spots = Math.min(16, wide), rows = Math.max(1, Math.min(16, tall * spots / wide)), step = Math.max(1, wide / spots);
        left = sprite.getU0();
        top = sprite.getV0();
        across = (sprite.getU1() - left) / spots;
        down = (sprite.getV1() - top) / rows;
        var image = ((SpriteImageAccess) contents).honeydusk$image();
        boolean[] solid = new boolean[256];
        for (int y = 0; y < rows; y++) for (int x = 0; x < spots; x++) solid[x | y << 4] = image.getPixel(x * step + step / 2, Math.min(tall - 1, y * step + step / 2)) >>> 24 > 24;
        byte[] all = new byte[256], wides = new byte[256];
        int count = 0, countWide = 0;
        long red = 0, green = 0, blue = 0, weight = 1;
        for (int y = 0; y < rows; y++) for (int x = 0; x < spots; x++) {
            if (!solid[x | y << 4]) continue;
            int pixel = image.getPixel(x * step + step / 2, Math.min(tall - 1, y * step + step / 2)), r = pixel >> 16 & 255, g = pixel >> 8 & 255, b = pixel & 255, light = r + g + b;
            red += r * light;
            green += g * light;
            blue += b * light;
            weight += light;
            all[count++] = (byte) (x | y << 4);
            boolean full = x + BROAD <= spots && y + BROAD <= rows;
            for (int other = 0; full && other < BROAD * BROAD; other++) full = solid[x + other % BROAD | y + other / BROAD << 4];
            if (full) wides[countWide++] = (byte) (x | y << 4);
        }
        tone = (int) (red / weight) << 16 | (int) (green / weight) << 8 | (int) (blue / weight);
        single = java.util.Arrays.copyOf(all, count);
        broad = java.util.Arrays.copyOf(wides, countWide);
    }

    static void forget() {
        SPRITES.clear();
        SKINS.clear();
    }

    static Cut of(TextureAtlasSprite sprite) {
        var cut = SPRITES.get(sprite);
        if (cut == null) SPRITES.put(sprite, cut = new Cut(sprite));
        return cut;
    }

    static Cut of(BlockState state) { return of(Minecraft.getInstance().getModelManager().getBlockStateModelSet().getParticleMaterial(state).sprite()); }

    boolean wide() { return broad.length > 0; }

    // a solid spot by chance, below nothing where the picture is empty
    int spot(Random random, boolean wide) {
        byte[] from = wide && broad.length > 0 ? broad : single;
        return from.length == 0 ? -1 : from[random.nextInt(from.length)] & 255;
    }

    static Skin skin(Identifier texture) {
        var skin = SKINS.get(texture);
        if (skin != null) return skin;
        int[] own = SkinPixels.of(texture);
        if (own != null && own.length == 64 * 64) skin = new Skin(64, 64, solid(own));
        else {
            skin = WHOLE;
            var picture = Minecraft.getInstance().getResourceManager().getResource(texture);
            if (picture.isPresent()) {
                try (var stream = picture.get().open(); var image = NativeImage.read(stream)) {
                    int[] pixels = new int[image.getWidth() * image.getHeight()];
                    for (int at = 0; at < pixels.length; at++) pixels[at] = image.getPixel(at % image.getWidth(), at / image.getWidth());
                    skin = new Skin(image.getWidth(), image.getHeight(), solid(pixels));
                } catch (IOException | RuntimeException unreadable) {
                    // a texture that cannot be read counts as solid all over
                }
            }
        }
        if (SKINS.size() > 256) SKINS.clear();
        SKINS.put(texture, skin);
        return skin;
    }

    private static boolean[] solid(int[] pixels) {
        boolean[] solid = new boolean[pixels.length];
        for (int at = 0; at < pixels.length; at++) solid[at] = pixels[at] >>> 24 > 24;
        return solid;
    }
}
