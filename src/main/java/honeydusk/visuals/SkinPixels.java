package honeydusk.visuals;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.Identifier;

// the pixels of players' skins, noted as the game takes a skin in: it keeps none once the skin is on the graphics card
public final class SkinPixels {
    private static final int SIDE = 64, KEPT = 1024;
    private static final Map<Identifier, int[]> NOTED = Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Identifier, int[]> eldest) { return size() > KEPT; }
    });

    private SkinPixels() {}

    public static void note(Identifier skin, NativeImage image) { NOTED.put(skin, read(image)); }

    // null while the skin is not here, empty when it is not a skin's size
    public static int[] of(Identifier skin) { return NOTED.get(skin); }

    static int[] read(NativeImage image) {
        if (image.getWidth() != SIDE || image.getHeight() != SIDE) return new int[0];
        int[] pixels = new int[SIDE * SIDE];
        for (int y = 0; y < SIDE; y++) for (int x = 0; x < SIDE; x++) pixels[x + y * SIDE] = image.getPixel(x, y);
        return pixels;
    }
}
