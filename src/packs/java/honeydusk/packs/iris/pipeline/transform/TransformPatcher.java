// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform;

import com.mojang.blaze3d.systems.RenderSystem;
import honeydusk.packs.glsl.Parser;
import honeydusk.packs.glsl.Shader;
import honeydusk.packs.iris.Iris;
import honeydusk.packs.iris.gl.IrisLimits;
import honeydusk.packs.iris.gl.blending.AlphaTest;
import honeydusk.packs.iris.gl.shader.ShaderCompileException;
import honeydusk.packs.iris.gl.shader.ShaderType;
import honeydusk.packs.iris.gl.state.ShaderAttributeInputs;
import honeydusk.packs.iris.gl.texture.TextureType;
import honeydusk.packs.iris.helpers.Tri;
import honeydusk.packs.iris.pipeline.GraphicsBackend;
import honeydusk.packs.iris.pipeline.transform.parameter.ComputeParameters;
import honeydusk.packs.iris.pipeline.transform.parameter.Parameters;
import honeydusk.packs.iris.pipeline.transform.parameter.TextureStageParameters;
import honeydusk.packs.iris.pipeline.transform.parameter.VanillaParameters;
import honeydusk.packs.iris.pipeline.transform.transformer.CommonTransformer;
import honeydusk.packs.iris.pipeline.transform.transformer.CompatibilityTransformer;
import honeydusk.packs.iris.pipeline.transform.transformer.CompositeCoreTransformer;
import honeydusk.packs.iris.pipeline.transform.transformer.CompositeTransformer;
import honeydusk.packs.iris.pipeline.transform.transformer.DepthTransformer;
import honeydusk.packs.iris.pipeline.transform.transformer.GlintTransformer;
import honeydusk.packs.iris.pipeline.transform.transformer.LayoutTransformer;
import honeydusk.packs.iris.pipeline.transform.transformer.TextureTransformer;
import honeydusk.packs.iris.pipeline.transform.transformer.VanillaCoreTransformer;
import honeydusk.packs.iris.pipeline.transform.transformer.VanillaTransformer;
import honeydusk.packs.iris.pipeline.transform.vulkan.VulkanResourceTransformer;
import honeydusk.packs.iris.pipeline.transform.vulkan.VulkanShaderPatcher;
import honeydusk.packs.iris.samplers.ProgramSamplers;
import honeydusk.packs.iris.samplers.SamplerBindingPlan;
import honeydusk.packs.iris.shaderpack.texture.TextureStage;
import honeydusk.packs.iris.targets.ColorAttachmentPlan;
import honeydusk.packs.iris.uniforms.buffer.DrawUniforms;
import honeydusk.packs.iris.vulkan.VulkanPackResources;
import honeydusk.packs.land.LandFormat;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntMaps;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Brings the programs of a pack into the shape the game and the driver expect.
 * <p>
 * The TransformPatcher does caching on the source string and associated
 * parameters. For this to work, all objects contained in a parameter must have
 * an equals method and they must never be changed after having been used for
 * patching. Since the cache also contains the source string, it doesn't need to
 * be disabled when developing shaderpacks.
 * <p>
 * NOTE: This patcher expects (and ensures) that the string doesn't contain any
 * (!) preprocessor directives. The only allowed ones are #extension and #pragma
 * as they are considered "parsed" directives. If any other directive appears in
 * the string, it will throw.
 */
public class TransformPatcher {
	private static final Map<CacheKey, Map<PatchShaderType, String>> cache = new Cache<>(400);
	private static final Map<ProgramCacheKey, PatchedShader> programCache = new Cache<>(256);
	private static final List<String> internalPrefixes = List.of("iris_", "irisMain", "moj_import");
	private static final Pattern versionPattern = Pattern.compile("#version\\s+\\d+");

	private static Shader parse(String source) {
		if (!versionPattern.matcher(source).find()) {
			throw new IllegalArgumentException("No #version directive found in source code! See debugging.md for more information.");
		}
		return Parser.shader(source);
	}

	private static Map<PatchShaderType, String> transformStages(Map<PatchShaderType, String> inputs, Parameters parameters) {
		var trees = new EnumMap<PatchShaderType, Shader>(PatchShaderType.class);
		inputs.forEach((type, source) -> {
			if (source != null) {
				trees.put(type, parse(source));
			}
		});

		trees.forEach((type, tree) -> {
			parameters.type = type;

			// check for illegal references to internal Iris shader interfaces
			for (String prefix : internalPrefixes) {
				tree.names(prefix).stream().findFirst().ifPresent(name -> {
					throw new IllegalArgumentException("unsupported internal shader reference: " + name);
				});
			}

			transformStage(tree, parameters);
		});

		GlintTransformer.transformGrouped(trees, parameters);

		// the compatibility transformer does a grouped transformation
		CompatibilityTransformer.transformGrouped(trees, parameters);

		if (IrisLimits.VK_CONFORMANCE) {
			LayoutTransformer.transformGrouped(trees, true);
			VulkanResourceTransformer.transform(trees);
		}
		CommonTransformer.transformDepthPosition(trees, parameters);

		var result = new EnumMap<PatchShaderType, String>(PatchShaderType.class);
		trees.forEach((type, tree) -> result.put(type, tree.print()));
		return result;
	}

	private static void transformStage(Shader tree, Parameters parameters) {
		if (parameters.patch == Patch.COMPUTE) {
			// we can assume the version is at least 400 because it's a compute shader
			tree.setVersion(tree.version(), "core");
			CommonTransformer.transform(tree, parameters, true);
		} else {
			// handling of Optifine's special core profile mode
			boolean isLine = parameters.patch == Patch.VANILLA && ((VanillaParameters) parameters).isLines();
			boolean core = "core".equals(tree.profile()) || tree.version() >= 150 && tree.profile() == null || isLine;

			// patch the version number to at least 330
			tree.setVersion(Math.max(tree.version(), 330), core ? tree.profile() : "core");

			switch (parameters.patch) {
				case COMPOSITE -> {
					if (core) {
						CompositeCoreTransformer.transform(tree, parameters);
					} else {
						CompositeTransformer.transform(tree, parameters);
					}
				}
				case VANILLA, SECTION -> {
					if (core) {
						VanillaCoreTransformer.transform(tree, (VanillaParameters) parameters);
					} else {
						VanillaTransformer.transform(tree, (VanillaParameters) parameters);
					}
				}
				default -> throw new UnsupportedOperationException("Unknown patch type: " + parameters.patch);
			}

			if (core && parameters.type == PatchShaderType.FRAGMENT) {
				CompatibilityTransformer.transformFragmentCore(tree);
			}
		}
		CommonTransformer.transformTextureFunctions(tree);
		GlintTransformer.transform(tree, parameters);
		TextureTransformer.transform(tree, parameters.getTextureStage(), parameters.getTextureMap());
		CommonTransformer.transformDepth(tree, parameters);
		CompatibilityTransformer.transformEach(tree, parameters);
	}

	private static Map<PatchShaderType, String> transform(String name, Map<PatchShaderType, String> inputs, Parameters parameters) {
		// stop if all are null
		if (inputs.values().stream().allMatch(source -> source == null)) {
			return null;
		}

		// check if this has been cached
		var key = new CacheKey(RenderSystem.getDevice().getDeviceInfo().isZZeroToOne(), CommonTransformer.isShadowPass(parameters, name),
			parameters, inputs);
		var result = cache.get(key);

		// if there is no cache result, transform the shaders
		if (result == null) {
			try {
				// set shader name
				parameters.name = name;
				result = transformStages(inputs, parameters);
			} catch (IllegalStateException | IllegalArgumentException e) {
				// print the offending programs and rethrow to stop the loading process
				ShaderPrinter.printProgram("errored_" + name).addSources(inputs).print();
				throw new ShaderCompileException(name, e);
			}
			if (parameters.patch == Patch.SECTION) {
				result.computeIfPresent(PatchShaderType.VERTEX, (stage, source) -> LandFormat.unpacked(source));
			}
			cache.put(key, result);
		}
		return result;
	}

	private static Map<PatchShaderType, String> transform(String name, String vertex, String geometry, String tessControl, String tessEval,
		String fragment, Parameters parameters) {
		var inputs = new EnumMap<PatchShaderType, String>(PatchShaderType.class);
		inputs.put(PatchShaderType.VERTEX, vertex);
		inputs.put(PatchShaderType.GEOMETRY, geometry);
		inputs.put(PatchShaderType.TESS_CONTROL, tessControl);
		inputs.put(PatchShaderType.TESS_EVAL, tessEval);
		inputs.put(PatchShaderType.FRAGMENT, fragment);
		return transform(name, inputs, parameters);
	}

	public static PatchedShader patchProgram(String name, Map<PatchShaderType, String> sources, ProgramSamplers resources,
		DrawUniforms uniforms, ColorAttachmentPlan.Program outputs) {
		boolean vulkan = GraphicsBackend.isVulkan();
		var inputs = new EnumMap<PatchShaderType, String>(PatchShaderType.class);
		sources.forEach((stage, source) -> {
			if (source != null) {
				inputs.put(stage, source);
			}
		});
		var pack = vulkan ? (VulkanPackResources) resources.getPackSamplers().getResources() : null;
		var samplers = pack == null ? null : pack.assign(resources);
		var buffers = pack == null ? Int2IntMaps.EMPTY_MAP : pack.assignStorageBuffers(resources);
		var storageImages = pack == null ? Map.<String, Integer>of() : pack.assignStorageImages(resources);
		var key = new ProgramCacheKey(Map.copyOf(inputs), samplers, buffers, storageImages,
			outputs == null ? null : outputs.outputLocations(), outputs == null ? 0 : outputs.attachmentCount(),
			uniforms.registeredUniforms(), uniforms.plan(), vulkan);
		var result = programCache.computeIfAbsent(key, unused -> VulkanShaderPatcher.patch(key.sources(), key.samplers(), outputs,
			key.registered()::contains, key.uniforms(), key.vulkan(), key.buffers(), key.storageImages()));
		if (Iris.getIrisConfig() != null && Iris.getIrisConfig().areDebugOptionsEnabled()) {
			ShaderPrinter.printProgram(name).addSources(result.sources()).print();
		}
		return result;
	}

	public static String patchDepth(String input, ShaderType type) {
		if (input == null) {
			return null;
		}

		PatchShaderType patchType = PatchShaderType.fromGlShaderType(type)[0];
		boolean zZeroToOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
		Shader tree = parse(input);
		DepthTransformer.transform(tree, patchType, false, zZeroToOne);
		DepthTransformer.transformPosition(Map.of(patchType, tree), zZeroToOne, false);
		return tree.print();
	}

	public static Map<PatchShaderType, String> patchWorld(String name, Patch patch, String vertex, String geometry, String tessControl,
		String tessEval, String fragment, AlphaTest alpha, boolean isLines, boolean isClouds, boolean hasChunkOffset,
		ShaderAttributeInputs inputs, Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap,
		Set<String> textureOverrides) {
		return transform(name, vertex, geometry, tessControl, tessEval, fragment,
			new VanillaParameters(patch, textureMap, textureOverrides, alpha, isLines, isClouds, hasChunkOffset, inputs,
				geometry != null, tessControl != null || tessEval != null));
	}

	public static Map<PatchShaderType, String> patchComposite(String name, String vertex, String geometry, String fragment,
		TextureStage stage, Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap, Set<String> textureOverrides) {
		return transform(name, vertex, geometry, null, null, fragment,
			new TextureStageParameters(Patch.COMPOSITE, stage, textureMap, textureOverrides));
	}

	public static String patchCompute(String name, String compute, TextureStage stage,
		Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap, Set<String> textureOverrides) {
		if (compute == null) {
			return null;
		}
		var inputs = new EnumMap<PatchShaderType, String>(PatchShaderType.class);
		inputs.put(PatchShaderType.COMPUTE, compute);
		return transform(name, inputs, new ComputeParameters(Patch.COMPUTE, stage, textureMap, textureOverrides)).get(PatchShaderType.COMPUTE);
	}

	private record CacheKey(boolean zZeroToOne, boolean shadow, Parameters parameters, Map<PatchShaderType, String> sources) {
	}

	private record ProgramCacheKey(Map<PatchShaderType, String> sources, SamplerBindingPlan samplers, Int2IntMap buffers,
		Map<String, Integer> storageImages, List<Integer> outputs, int attachmentCount, Set<String> registered, UniformPlan uniforms, boolean vulkan) {
	}
}
