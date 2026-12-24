package honeydusk.packs.iris.mixinterface;

import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;

public interface GlRenderPipelineAccess {
	CompiledRenderPipeline.CreateInfo getCreateInfo();
}
