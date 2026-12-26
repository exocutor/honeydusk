package honeydusk.visuals;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

// the pixels of players' skins, which the game keeps beside the texture
public final class SkinPixels {
    private static final int SIDE = 64;

    private SkinPixels() {}

    // null while the skin is not here, empty when it is not a skin's size
    public static int[] of(Identifier skin) {
        return Minecraft.getInstance().getTextureManager().getTexture(skin) instanceof DynamicTexture loaded && loaded.getPixels() != null
                ? read(loaded.getPixels()) : null;
    }

    static int[] read(NativeImage image) {
        if (image.getWidth() != SIDE || image.getHeight() != SIDE) return new int[0];
        int[] pixels = new int[SIDE * SIDE];
        for (int y = 0; y < SIDE; y++) for (int x = 0; x < SIDE; x++) pixels[x + y * SIDE] = image.getPixel(x, y);
        return pixels;
    }
}
