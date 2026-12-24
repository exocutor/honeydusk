package honeydusk.packs.iris.pipeline.programs;

import com.google.common.collect.ImmutableSet;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import honeydusk.packs.iris.gl.blending.AlphaTest;
import honeydusk.packs.iris.gl.blending.BlendModeOverride;
import honeydusk.packs.iris.gl.state.FogMode;
import honeydusk.packs.iris.gl.state.ShaderAttributeInputs;
import honeydusk.packs.iris.pipeline.IrisRenderingPipeline;
import honeydusk.packs.iris.pipeline.WorldRenderingPipeline;
import honeydusk.packs.iris.pipeline.fallback.ShaderSynthesizer;
import honeydusk.packs.iris.pipeline.transform.Patch;
import honeydusk.packs.iris.pipeline.transform.PatchShaderType;
import honeydusk.packs.iris.pipeline.transform.TransformPatcher;
import honeydusk.packs.iris.shaderpack.loading.ProgramId;
import honeydusk.packs.iris.shaderpack.programs.ProgramSource;
import honeydusk.packs.iris.shaderpack.texture.TextureStage;
import honeydusk.packs.iris.shadows.ShadowRenderTargets;
import honeydusk.packs.iris.uniforms.FrameUpdateNotifier;
import honeydusk.packs.iris.uniforms.custom.CustomUniforms;
import honeydusk.packs.land.LandFormat;

import java.io.IOException;
import java.util.Map;
import java.util.function.Supplier;

public class ShaderCreator {
	public static ShaderSupplier create(WorldRenderingPipeline pipeline, String name, ShaderKey shaderKey, ProgramSource source,
		ProgramId programId, AlphaTest fallbackAlpha, VertexFormat vertexFormat, ShaderAttributeInputs inputs,
		FrameUpdateNotifier updateNotifier, IrisRenderingPipeline parent, Supplier<ImmutableSet<Integer>> flipped, FogMode fogMode,
		boolean isIntensity, boolean isFullbright, boolean isShadowPass, boolean isLines, CustomUniforms customUniforms,
		Patch patch) throws IOException {
		AlphaTest alpha = source.getDirectives().getAlphaTestOverride().orElse(fallbackAlpha);
		BlendModeOverride blendModeOverride = source.getDirectives().getBlendModeOverride().orElse(programId.getBlendModeOverride());


		Map<PatchShaderType, String> transformed;

		transformed = TransformPatcher.patchWorld(name, patch, source.getVertexSource().orElseThrow(RuntimeException::new),
			source.getGeometrySource().orElse(null), source.getTessControlSource().orElse(null),
			source.getTessEvalSource().orElse(null), source.getFragmentSource().orElseThrow(RuntimeException::new), alpha, isLines,
			shaderKey == ShaderKey.CLOUDS, true, inputs, pipeline.getTextureMap(),
			pipeline.getTextureOverrides(TextureStage.GBUFFERS_AND_SHADOW));


		var shaderVertexFormat = vertexFormat;
		return new ShaderSupplier(shaderKey,
			() -> new ExtendedShader(parent, name, transformed, source.getDirectives(), source.getDirectives().getDrawBuffers(),
				blendModeOverride, alpha, inputs, shaderVertexFormat, shaderKey));
	}

	public static ShaderSupplier createFallback(String name, ShaderKey shaderKey, AlphaTest alpha, VertexFormat vertexFormat,
		BlendModeOverride blendModeOverride, IrisRenderingPipeline parent, FogMode fogMode, boolean entityLighting, boolean isGlint,
		boolean isText, boolean intensityTex, boolean isFullbright) throws IOException {
		ShaderAttributeInputs inputs = new ShaderAttributeInputs(vertexFormat, isFullbright, false, isGlint, isText, false);


		boolean isLeash = vertexFormat == DefaultVertexFormat.POSITION_COLOR_LIGHTMAP;
		String synthesized = ShaderSynthesizer.vsh(true, inputs, fogMode, entityLighting, isLeash, shaderKey.patch == Patch.SECTION);
		String vertex = shaderKey.patch == Patch.SECTION ? LandFormat.unpacked(synthesized) : synthesized;
		String fragment = ShaderSynthesizer.fsh(inputs, fogMode, alpha, intensityTex, isLeash);


		var shaderVertexFormat = vertexFormat;
		return new ShaderSupplier(shaderKey,
			() -> new ExtendedShader(parent, name, Map.of(PatchShaderType.VERTEX, vertex, PatchShaderType.FRAGMENT, fragment), null,
				new int[]{0}, blendModeOverride, alpha, inputs, shaderVertexFormat, shaderKey));
	}

	public static ShaderSupplier createFallbackShadow(String name, ShaderKey shaderKey, Supplier<ShadowRenderTargets> shadowSupplier,
		AlphaTest alpha, VertexFormat vertexFormat, BlendModeOverride blendModeOverride, IrisRenderingPipeline parent, FogMode fogMode,
		boolean entityLighting, boolean isGlint, boolean isText, boolean intensityTex, boolean isFullbright) throws IOException {
		ShaderAttributeInputs inputs = new ShaderAttributeInputs(vertexFormat, isFullbright, false, isGlint, isText, false);


		boolean isLeash = vertexFormat == DefaultVertexFormat.POSITION_COLOR_LIGHTMAP;
		String synthesized = ShaderSynthesizer.vsh(true, inputs, fogMode, entityLighting, isLeash, shaderKey.patch == Patch.SECTION);
		String vertex = shaderKey.patch == Patch.SECTION ? LandFormat.unpacked(synthesized) : synthesized;
		String fragment = ShaderSynthesizer.fsh(inputs, fogMode, alpha, intensityTex, isLeash);


		var shaderVertexFormat = vertexFormat;
		return new ShaderSupplier(shaderKey,
			() -> new ExtendedShader(parent, name, Map.of(PatchShaderType.VERTEX, vertex, PatchShaderType.FRAGMENT, fragment), null,
				new int[]{0}, blendModeOverride, alpha, inputs, shaderVertexFormat, shaderKey));
	}

	public static ShaderSupplier createShadow(WorldRenderingPipeline pipeline, String name, ShaderKey shaderKey, ProgramSource source,
		ProgramId programId, Supplier<ShadowRenderTargets> shadowSupplier, AlphaTest fallbackAlpha, VertexFormat vertexFormat,
		ShaderAttributeInputs inputs, FrameUpdateNotifier updateNotifier, IrisRenderingPipeline parent,
		Supplier<ImmutableSet<Integer>> flipped, FogMode fogMode, boolean isIntensity, boolean isFullbright, boolean isShadowPass,
		boolean isLines, CustomUniforms customUniforms, Patch patchType) throws IOException {
		AlphaTest alpha = source.getDirectives().getAlphaTestOverride().orElse(fallbackAlpha);
		BlendModeOverride blendModeOverride = source.getDirectives().getBlendModeOverride().orElse(programId.getBlendModeOverride());
		Map<PatchShaderType, String> transformed;
		transformed = TransformPatcher.patchWorld(name, patchType, source.getVertexSource().orElseThrow(RuntimeException::new),
			source.getGeometrySource().orElse(null), source.getTessControlSource().orElse(null),
			source.getTessEvalSource().orElse(null), source.getFragmentSource().orElseThrow(RuntimeException::new), alpha, isLines,
			shaderKey == ShaderKey.CLOUDS, true, inputs, pipeline.getTextureMap(),
			pipeline.getTextureOverrides(TextureStage.GBUFFERS_AND_SHADOW));


		var shaderVertexFormat = vertexFormat;
		return new ShaderSupplier(shaderKey, () -> {
			int[] drawBuffers = shadowSupplier.get()
				.getDrawBuffers(source.getDirectives().hasUnknownDrawBuffers() ? new int[]{0, 1} : source.getDirectives().getDrawBuffers());
			return new ExtendedShader(parent, name, transformed, source.getDirectives().withOverriddenDrawBuffers(drawBuffers), drawBuffers,
				blendModeOverride, alpha, inputs, shaderVertexFormat, shaderKey);
		});
	}
}
