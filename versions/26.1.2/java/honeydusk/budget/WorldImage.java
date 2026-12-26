package honeydusk.budget;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;

// the image the world is drawn on while it is drawn smaller
public final class WorldImage {
    private WorldImage() {}

    static RenderTarget make(int width, int height) { return new TextureTarget("Honeydusk world", width, height, true); }

    // whether the image being made holds what is gathered over the frames, finer than a colour
    public static boolean fine;

    static RenderTarget fine(int width, int height) {
        fine = true;
        try {
            return new TextureTarget("Honeydusk past", width, height, false);
        } finally {
            fine = false;
        }
    }

    static void clear(RenderTarget target) { RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(target.getColorTexture(), 0, target.getDepthTexture(), 1.0); }
}
