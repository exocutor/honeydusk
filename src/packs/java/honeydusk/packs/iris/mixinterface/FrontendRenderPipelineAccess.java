package honeydusk.packs.iris.mixinterface;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import org.jspecify.annotations.Nullable;

public interface FrontendRenderPipelineAccess {
	@Nullable RenderPipeline iris$getSource();

	void iris$setSource(RenderPipeline source);
}
