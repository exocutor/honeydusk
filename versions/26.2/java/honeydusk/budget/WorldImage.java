package honeydusk.budget;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Vector4f;

// the image the world is drawn on while it is drawn smaller
final class WorldImage {
    private static final Vector4f EMPTY = new Vector4f();

    private WorldImage() {}

    static RenderTarget make(int width, int height) { return new TextureTarget("Honeydusk world", width, height, true, GpuFormat.RGBA8_UNORM); }

    // holds what is gathered over the frames, finer than a colour
    static RenderTarget fine(int width, int height) { return new TextureTarget("Honeydusk past", width, height, false, GpuFormat.RGBA16_FLOAT); }

    static void clear(RenderTarget target) { RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(target.getColorTexture(), EMPTY, target.getDepthTexture(), 0.0); }
}
