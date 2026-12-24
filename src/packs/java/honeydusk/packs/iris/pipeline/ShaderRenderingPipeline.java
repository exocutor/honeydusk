package honeydusk.packs.iris.pipeline;

import honeydusk.packs.iris.pipeline.programs.ShaderMap;
import honeydusk.packs.iris.uniforms.FrameUpdateNotifier;

public interface ShaderRenderingPipeline extends WorldRenderingPipeline {
	ShaderMap getShaderMap();

	FrameUpdateNotifier getFrameUpdateNotifier();

	boolean shouldOverrideShaders();
}
