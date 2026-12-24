package honeydusk.packs.iris.mixin.land;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import honeydusk.packs.land.LandFormat;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
	@Shadow
	private ViewArea viewArea;
	@Shadow
	private SectionRenderDispatcher sectionRenderDispatcher;

	@ModifyExpressionValue(method = "extractSectionDrawGroups", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;getVertexFormatBinding(I)Lcom/mojang/renderpearl/api/vertex/VertexFormat;"))
	private VertexFormat packs$corners(VertexFormat plain) {
		return LandFormat.corners(plain);
	}

	// the buffers of the land are cut for one layout of corners, so another layout starts with fresh ones.
	// the walk over the sections stays, it is told of a loaded chunk only once
	@Inject(method = "invalidateCompiledGeometry", at = @At("HEAD"))
	private void packs$settle(CallbackInfo ci) {
		if (!LandFormat.settle() || this.sectionRenderDispatcher == null) {
			return;
		}
		if (this.viewArea != null) {
			this.viewArea.releaseAllBuffers();
			this.viewArea = null;
		}
		this.sectionRenderDispatcher.dispose();
		this.sectionRenderDispatcher = null;
	}
}
