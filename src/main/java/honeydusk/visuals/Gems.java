package honeydusk.visuals;

import com.mojang.blaze3d.platform.NativeImage;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.io.IOException;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

// what glints in an ore: which pixels of its picture stand out of the stone, and the colour they shine in
public final class Gems {
    // places as x and y in one byte, sixteen to a side
    record Gem(byte[] places, float red, float green, float blue) {}

    private static final Gem NONE = new Gem(new byte[0], 0.0f, 0.0f, 0.0f);
    private static final Reference2ObjectOpenHashMap<Block, Gem> KNOWN = new Reference2ObjectOpenHashMap<>();
    private static final int MOST = 14;

    private Gems() {}

    public static void forget() { KNOWN.clear(); }

    // null for a block that is no ore
    static Gem of(Block block) {
        var gem = KNOWN.get(block);
        if (gem == null) KNOWN.put(block, gem = read(block));
        return gem == NONE ? null : gem;
    }

    private static Gem read(Block block) {
        var name = BuiltInRegistries.BLOCK.getKey(block);
        String path = name.getPath();
        if (!path.endsWith("_ore") && !path.equals("ancient_debris") && !path.equals("amethyst_cluster") && !path.equals("gilded_blackstone") && !path.startsWith("raw_")) return NONE;
        for (String end : new String[] {".png", "_side.png"}) {
            var picture = Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath(name.getNamespace(), "textures/block/" + path + end));
            if (picture.isEmpty()) continue;
            try (var stream = picture.get().open(); var image = NativeImage.read(stream)) {
                return pick(image);
            } catch (IOException | RuntimeException broken) {
                return NONE;
            }
        }
        return new Gem(NONE.places, 1.0f, 1.0f, 1.0f);
    }

    // the pixels furthest from the picture's middle colour are the gem's
    private static Gem pick(NativeImage image) {
        int side = image.getWidth(), step = Math.max(1, side / 16);
        int[] colors = new int[256];
        int[][] parts = new int[3][256];
        int solid = 0;
        for (int at = 0; at < 256; at++) {
            int x = Math.min(side - 1, (at & 15) * step + step / 2), y = Math.min(side - 1, (at >> 4) * step + step / 2), color = colors[at] = image.getPixel(x, y);
            if (color >>> 24 < 128) continue;
            for (int part = 0; part < 3; part++) parts[part][solid] = color >> 16 - part * 8 & 255;
            solid++;
        }
        if (solid == 0) return NONE;
        for (int[] part : parts) Arrays.sort(part, 0, solid);
        int[] order = new int[256];
        for (int at = 0; at < 256; at++) {
            int r = colors[at] >> 16 & 255, g = colors[at] >> 8 & 255, b = colors[at] & 255;
            int dr = r - parts[0][solid / 2], dg = g - parts[1][solid / 2], db = b - parts[2][solid / 2];
            // of two that stand out alike the brighter one glints
            int apart = colors[at] >>> 24 < 128 ? 0 : (int) Math.sqrt(dr * dr + dg * dg + db * db) * 4 + (r + g + b) / 3;
            order[at] = apart << 8 | at;
        }
        Arrays.sort(order);
        int count = Math.min(MOST, solid);
        byte[] places = new byte[count];
        float red = 0.0f, green = 0.0f, blue = 0.0f;
        for (int at = 0; at < count; at++) {
            int place = order[255 - at] & 255;
            places[at] = (byte) place;
            red += colors[place] >> 16 & 255;
            green += colors[place] >> 8 & 255;
            blue += colors[place] & 255;
        }
        // the hue at its brightest, and a dark gem shines pale
        float most = Math.max(1.0f, Math.max(red, Math.max(green, blue))), pale = most / count < 90.0f ? 0.85f : 0.3f;
        return new Gem(places, light(red / most, pale), light(green / most, pale), light(blue / most, pale));
    }

    private static float light(float share, float pale) { return share + (1.0f - share) * pale; }
}
