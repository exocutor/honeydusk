package honeydusk.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

// a picture of the mod's own under a name the game finds it by
public final class Picture {
    // the game leaves what is registered this way for its owner to close
    private static final Map<Identifier, TextureResources> OWNED = new HashMap<>();

    public final int width, height;
    private final GpuTexture texture;

    private Picture(GpuTexture texture, int width, int height) {
        this.texture = texture;
        this.width = width;
        this.height = height;
    }

    // hands an image over to be drawn under the name
    public static void show(String label, Identifier name, NativeImage image) {
        try (image) {
            own(name, TextureResources.from2dImage(() -> label, image));
        }
    }

    // takes a picture away from the game and off the graphics card
    public static void drop(Identifier name) {
        Minecraft.getInstance().getTextureManager().release(name);
        var owned = OWNED.remove(name);
        if (owned != null) owned.close();
    }

    // an empty picture that is written to again and again
    public static Picture blank(String label, Identifier name, int width, int height, boolean smooth) {
        var device = RenderSystem.getDevice();
        var texture = device.createTexture(() -> label, GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST, GpuFormat.RGBA8_UNORM, width, height, 1, 1);
        own(name, new TextureResources(texture, device.createTextureView(texture),
                RenderSystem.getSamplerCache().getClampToEdge(smooth ? FilterMode.LINEAR : FilterMode.NEAREST)));
        return new Picture(texture, width, height);
    }

    private static void own(Identifier name, TextureResources resources) {
        Minecraft.getInstance().getTextureManager().registerProvider(name, new ExternalTextureProvider(resources));
        var earlier = OWNED.put(name, resources);
        if (earlier != null) earlier.close();
    }

    public void write(NativeImage image) { image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture); }

    public static GpuTextureView view(Identifier name) { return Minecraft.getInstance().getTextureManager().getTexture(name).textureView(); }

    // the picture as the interface is given it
    public static TextureSetup setup(Identifier name) {
        var texture = Minecraft.getInstance().getTextureManager().getTexture(name);
        return TextureSetup.singleTexture(texture.textureView(), texture.sampler());
    }
}
