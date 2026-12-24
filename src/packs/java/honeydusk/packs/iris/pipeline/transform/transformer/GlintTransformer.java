// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform.transformer;

import honeydusk.packs.glsl.Place;
import honeydusk.packs.glsl.Shader;
import honeydusk.packs.glsl.Type;
import honeydusk.packs.iris.pipeline.transform.PatchShaderType;
import honeydusk.packs.iris.pipeline.transform.parameter.Parameters;
import honeydusk.packs.iris.pipeline.transform.parameter.VanillaParameters;

import java.util.Map;

public final class GlintTransformer {
	private static boolean hasGlint(Parameters parameters) {
		return parameters instanceof VanillaParameters vanilla && vanilla.inputs.isGlint() && vanilla.inputs.hasOverlay();
	}

	public static void transform(Shader tree, Parameters parameters) {
		tree.put(Place.DECLARATIONS, "bool mc_hasGlint();", "vec3 mc_sampleGlint();");
		if (!hasGlint(parameters)) {
			tree.put(Place.END, "bool mc_hasGlint() { return false; }", "vec3 mc_sampleGlint() { return vec3(0.0); }");
			return;
		}

		CommonTransformer.addIfNotExists(tree, "glintTexture", "uniform sampler2D");
		CommonTransformer.addIfNotExists(tree, "glintAlpha", "uniform float");

		if (parameters.type == PatchShaderType.VERTEX) {
			String uv = ((VanillaParameters) parameters).inputs.isSpecialGlint() ? "iris_UV3" : "iris_UV0";
			CommonTransformer.addIfNotExists(tree, uv, "in vec2");
			tree.begin("iris_glintCoord = (iris_transforms.TextureMat * vec4(" + uv + ", 0.0, 1.0)).xy;");
		}

		tree.put(Place.END, "bool mc_hasGlint() { return true; }",
			"vec3 mc_sampleGlint() { return glintAlpha * texture(glintTexture, iris_glintCoord).rgb; }");
	}

	public static void transformGrouped(Map<PatchShaderType, Shader> trees, Parameters parameters) {
		if (hasGlint(parameters)) {
			VaryingTransformer.add(trees, Type.of("vec2"), "iris_glintCoord");
		}
	}
}
