package honeydusk.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

// a picture of the mod's own under a name the game finds it by
public final class Picture extends AbstractTexture {
    public final int width, height;

    private Picture(String label, int width, int height, boolean smooth) {
        this.width = width;
        this.height = height;
        var device = RenderSystem.getDevice();
        texture = device.createTexture(() -> label, GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST,
                GpuFormat.RGBA8_UNORM, width, height, 1, 1);
        textureView = device.createTextureView(texture);
        sampler = RenderSystem.getSamplerCache().getClampToEdge(smooth ? FilterMode.LINEAR : FilterMode.NEAREST);
    }

    // hands an image over to be drawn under the name
    public static void show(String label, Identifier name, NativeImage image) {
        Minecraft.getInstance().getTextureManager().register(name, new DynamicTexture(() -> label, image));
    }

    // takes a picture away from the game and off the graphics card
    public static void drop(Identifier name) { Minecraft.getInstance().getTextureManager().release(name); }

    // an empty picture that is written to again and again
    public static Picture blank(String label, Identifier name, int width, int height, boolean smooth) {
        var picture = new Picture(label, width, height, smooth);
        Minecraft.getInstance().getTextureManager().register(name, picture);
        return picture;
    }

    public void write(NativeImage image) { RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, image); }

    public static GpuTextureView view(Identifier name) { return Minecraft.getInstance().getTextureManager().getTexture(name).getTextureView(); }

    // the picture as the interface is given it
    public static TextureSetup setup(Identifier name) {
        var texture = Minecraft.getInstance().getTextureManager().getTexture(name);
        return TextureSetup.singleTexture(texture.getTextureView(), texture.getSampler());
    }
}
