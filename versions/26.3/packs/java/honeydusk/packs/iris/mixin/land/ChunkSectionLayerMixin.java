package honeydusk.packs.iris.mixin.land;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import honeydusk.packs.land.LandFormat;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkSectionLayer.class)
public class ChunkSectionLayerMixin {
	@ModifyReturnValue(method = "vertexFormat", at = @At("RETURN"))
	private VertexFormat packs$corners(VertexFormat plain) {
		return LandFormat.corners(plain);
	}
}
