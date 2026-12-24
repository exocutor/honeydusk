package honeydusk.packs.iris.mixin;

import com.mojang.renderpearl.api.textures.GpuTexture;
import honeydusk.packs.iris.mixinterface.GpuTextureInterface;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(GpuTexture.class)
public interface MixinGpuTexture3 extends GpuTextureInterface {

}
