package honeydusk.mixin;

import java.util.Map;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderSetup.class)
public interface RenderSetupAccess {
    // of TextureBindingAccess each
    @Accessor("textures")
    Map<String, ?> honeydusk$textures();

    @Accessor("textureTransform")
    TextureTransform honeydusk$transform();
}
