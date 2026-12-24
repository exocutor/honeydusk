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

    static void clear(RenderTarget target) { RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(target.getColorTexture(), EMPTY, target.getDepthTexture(), 0.0); }
}
