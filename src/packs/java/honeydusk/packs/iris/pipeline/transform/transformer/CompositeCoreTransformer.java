// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform.transformer;

import honeydusk.packs.glsl.Shader;
import honeydusk.packs.iris.pipeline.transform.PatchShaderType;
import honeydusk.packs.iris.pipeline.transform.parameter.Parameters;

public class CompositeCoreTransformer {
	public static void transform(Shader tree, Parameters parameters) {
		CompositeDepthTransformer.transform(tree);

		if (parameters.type == PatchShaderType.VERTEX) {
			tree.rename("vaPosition", "Position");
			tree.rename("vaUV0", "UV0");
			tree.replace("modelViewMatrix", "mat4(1.0)");
			// This is used to scale the quad projection matrix from (0, 1) to (-1, 1).
			tree.replace("projectionMatrix",
				"mat4(vec4(2.0, 0.0, 0.0, 0.0), vec4(0.0, 2.0, 0.0, 0.0), vec4(0.0), vec4(-1.0, -1.0, 0.0, 1.0))");
			tree.replace("modelViewMatrixInverse", "mat4(1.0)");
			tree.replace("projectionMatrixInverse",
				"inverse(mat4(vec4(2.0, 0.0, 0.0, 0.0), vec4(0.0, 2.0, 0.0, 0.0), vec4(0.0), vec4(-1.0, -1.0, 0.0, 1.0)))");
			tree.replace("textureMatrix", "mat4(1.0)");
		}
	}
}
