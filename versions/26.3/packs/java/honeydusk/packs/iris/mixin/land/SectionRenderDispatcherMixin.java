package honeydusk.packs.iris.mixin.land;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import honeydusk.packs.land.LandFormat;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SectionRenderDispatcher.class)
public class SectionRenderDispatcherMixin {
	// the lambda that makes the buffers of a layer
	@ModifyExpressionValue(method = "*", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;getVertexFormatBinding(I)Lcom/mojang/renderpearl/api/vertex/VertexFormat;"))
	private VertexFormat packs$corners(VertexFormat plain) {
		return LandFormat.corners(plain);
	}
}
