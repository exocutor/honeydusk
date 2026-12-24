package honeydusk.packs.iris.mixin.land;

import com.mojang.renderpearl.api.textures.GpuSampler;
import honeydusk.packs.PackState;
import honeydusk.packs.iris.samplers.IrisSamplers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChunkSectionsToRender.class)
public class ChunkSectionsToRenderMixin {
	// the game's own program sharpens a smoothing sampler itself, packs expect the bare texels
	@ModifyVariable(method = "renderGroup", at = @At("HEAD"), argsOnly = true)
	private GpuSampler packs$texels(GpuSampler smoothing) {
		if (!PackState.drawing || PackState.casting) {
			return smoothing;
		}
		var options = Minecraft.getInstance().options;
		return IrisSamplers.getTerrainCache(
			options.textureFiltering().get() == TextureFilteringMethod.ANISOTROPIC ? options.maxAnisotropyValue() : 1);
	}
}
