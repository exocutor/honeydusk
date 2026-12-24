package honeydusk.packs.iris.mixinterface;

import com.mojang.renderpearl.backend.api.BackendRenderPipeline;

public interface GlRenderPipelineAccess {
	BackendRenderPipeline.CreateInfo getCreateInfo();
}
