package honeydusk.packs.iris.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.pipeline.PipelineBuilder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.frontend.FrontendRenderPipeline;
import honeydusk.packs.iris.mixinterface.FrontendRenderPipelineAccess;
import honeydusk.packs.iris.vertices.ImmediateState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PipelineBuilder.class)
public class MixinPipelineBuilder {
	@WrapMethod(method = "compilePipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lcom/mojang/renderpearl/api/pipeline/RenderPassLayout$Subpass;Lcom/mojang/blaze3d/pipeline/ShaderSource;)Lcom/mojang/renderpearl/api/pipeline/CompiledRenderPipeline$Pending;")
	private CompiledRenderPipeline.Pending iris$useDeclaredVertexFormats(RenderPipeline pipeline,
		RenderPassLayout.Subpass subpass, ShaderSource shaderSource, Operation<CompiledRenderPipeline.Pending> original) {
		boolean previous = ImmediateState.skipExtension.get();
		ImmediateState.skipExtension.set(true);
		try {
			return original.call(pipeline, subpass, shaderSource);
		} finally {
			ImmediateState.skipExtension.set(previous);
		}
	}

	@ModifyReturnValue(method = "compilePipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lcom/mojang/renderpearl/api/pipeline/RenderPassLayout$Subpass;Lcom/mojang/blaze3d/pipeline/ShaderSource;)Lcom/mojang/renderpearl/api/pipeline/CompiledRenderPipeline$Pending;", at = @At("RETURN"))
	private CompiledRenderPipeline.Pending iris$finishWithDeclaredVertexFormats(
		CompiledRenderPipeline.Pending original, RenderPipeline pipeline) {
		return () -> {
			boolean previous = ImmediateState.skipExtension.get();
			ImmediateState.skipExtension.set(true);
			try {
				var compiled = original.finishCompile();
				if (compiled instanceof FrontendRenderPipeline frontend) {
					((FrontendRenderPipelineAccess) (Object) frontend).iris$setSource(pipeline);
				}
				return compiled;
			} finally {
				ImmediateState.skipExtension.set(previous);
			}
		};
	}
}
