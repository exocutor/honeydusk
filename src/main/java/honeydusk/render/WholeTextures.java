package honeydusk.render;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.util.IdentityHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.resources.Identifier;
import honeydusk.mixin.RenderSetupAccess;
import honeydusk.mixin.RenderTypeAccess;
import honeydusk.mixin.TextureBindingAccess;
import honeydusk.visuals.SkinPixels;

// players, piglins, allays and some others are blended by the game in case a spot of their texture is half seen. Where each spot is
// either whole or cut out, the creature hides what is behind it and can go right after the solid ones
final class WholeTextures {
    // the shader leaves out spots with less than a tenth of their colour
    private static final int CUT = 25;
    // how long a texture that is not here yet waits to be looked for again, in nanoseconds
    private static final long LOOK_AGAIN = 1_000_000_000L;
    private static final IdentityHashMap<RenderType, Boolean> KNOWN = new IdentityHashMap<>();
    private static final IdentityHashMap<RenderType, Long> AWAITED = new IdentityHashMap<>();

    private WholeTextures() {}

    static boolean of(RenderType type, long now) {
        Boolean known = KNOWN.get(type);
        if (known != null) return known;
        Long asked = AWAITED.get(type);
        if (asked != null && now - asked < LOOK_AGAIN) return false;
        Boolean whole = look(type);
        if (whole == null) {
            AWAITED.put(type, now);
            return false;
        }
        AWAITED.remove(type);
        KNOWN.put(type, whole);
        return whole;
    }

    static void forget() {
        KNOWN.clear();
        AWAITED.clear();
    }

    // null while the texture is not here
    private static Boolean look(RenderType type) {
        var pipeline = HerdPass.pipeline(type.prepare());
        if (Herds.posing(pipeline) == null || !PipelineCopy.mixes(pipeline)) return false;
        var setup = (RenderSetupAccess) (Object) ((RenderTypeAccess) type).honeydusk$setup();
        if (setup.honeydusk$transform() != TextureTransform.DEFAULT_TEXTURING || !(setup.honeydusk$textures().get("Sampler0") instanceof TextureBindingAccess bound)) return false;
        Identifier texture = bound.honeydusk$location();
        if (texture.getPath().startsWith("skins/")) {
            int[] skin = SkinPixels.of(texture);
            if (skin == null) return null;
            for (int pixel : skin) if (half(pixel)) return false;
            return skin.length > 0;
        }
        var picture = Minecraft.getInstance().getResourceManager().getResource(texture);
        if (picture.isEmpty()) return null;
        try (var stream = picture.get().open(); var image = NativeImage.read(stream)) {
            for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) if (half(image.getPixel(x, y))) return false;
            return true;
        } catch (IOException | RuntimeException unreadable) {
            return false;
        }
    }

    private static boolean half(int pixel) { return pixel >>> 24 > CUT && pixel >>> 24 < 255; }
}
