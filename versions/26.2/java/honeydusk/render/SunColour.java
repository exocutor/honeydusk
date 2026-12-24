package honeydusk.render;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;

// a pass takes no depth without colour here, so a picture of the same width goes along that nothing is written to
final class SunColour {
    private static final GpuTexture[] TEXTURES = new GpuTexture[2];
    private static final GpuTextureView[] VIEWS = new GpuTextureView[2];

    private SunColour() {}

    static GpuTextureView of(int size) {
        int which = size > 1024 ? 1 : 0;
        if (TEXTURES[which] == null || TEXTURES[which].getWidth(0) != size) {
            if (TEXTURES[which] != null) {
                VIEWS[which].close();
                TEXTURES[which].close();
            }
            TEXTURES[which] = RenderSystem.getDevice().createTexture(() -> "Honeydusk sun map, colour", GpuTexture.USAGE_RENDER_ATTACHMENT, GpuFormat.RGBA8_UNORM, size, size, 1, 1);
            VIEWS[which] = RenderSystem.getDevice().createTextureView(TEXTURES[which]);
        }
        return VIEWS[which];
    }
}
