package honeydusk.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import honeydusk.visuals.SunShadows;
import java.nio.ByteBuffer;

// the maps of depths the light sees: one the land reads while the next is drawn
public final class SunMap {
    // the names the land's shader knows the maps by
    public static final String SAMPLER = "HoneyduskSunMap", BODY_SAMPLER = "HoneyduskBodyMap";
    // the third map holds what moves, and is drawn every frame
    static final int BODIES = 2;
    private static final GpuTexture[] TEXTURES = new GpuTexture[3];
    private static final GpuTextureView[] VIEWS = new GpuTextureView[3];
    // stands in for the map while there is none
    private static GpuTextureView blank;
    private static GpuBuffer corners;

    private SunMap() {}

    public static boolean held() { return TEXTURES[0] != null || TEXTURES[1] != null || TEXTURES[BODIES] != null; }

    public static void release() {
        for (int slot = 0; slot < TEXTURES.length; slot++) free(slot);
    }

    private static void free(int slot) {
        if (TEXTURES[slot] == null) return;
        VIEWS[slot].close();
        TEXTURES[slot].close();
        VIEWS[slot] = null;
        TEXTURES[slot] = null;
    }

    private static GpuTexture texture(int size) {
        return RenderSystem.getDevice().createTexture(() -> "Honeydusk sun map", GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT
                | GpuTexture.USAGE_COPY_DST, GpuFormat.D32_FLOAT, size, size, 1, 1);
    }

    static GpuTextureView target(int slot, int size) {
        if (TEXTURES[slot] == null || TEXTURES[slot].getWidth(0) != size) {
            free(slot);
            TEXTURES[slot] = texture(size);
            VIEWS[slot] = RenderSystem.getDevice().createTextureView(TEXTURES[slot]);
        }
        return VIEWS[slot];
    }

    // the corners of what moves, on the graphics card
    static GpuBuffer corners(ByteBuffer data) {
        int bytes = data.remaining();
        if (corners == null || corners.size() < bytes) {
            if (corners != null) corners.close();
            corners = Draw.buffer("Honeydusk body shadows", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, Math.max(1 << 17, bytes * 3 / 2));
        }
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(corners.slice(0, bytes), data);
        return corners;
    }

    public static void bind(RenderPass pass) {
        int slot = SunShadows.front();
        if (blank == null) blank = RenderSystem.getDevice().createTextureView(texture(1));
        Draw.texture(pass, SAMPLER, slot >= 0 && VIEWS[slot] != null ? VIEWS[slot] : blank, false);
        Draw.texture(pass, BODY_SAMPLER, slot >= 0 && VIEWS[BODIES] != null ? VIEWS[BODIES] : blank, false);
    }
}
