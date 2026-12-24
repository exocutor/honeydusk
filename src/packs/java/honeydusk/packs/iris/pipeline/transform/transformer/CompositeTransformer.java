// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform.transformer;

import honeydusk.packs.glsl.Place;
import honeydusk.packs.glsl.Shader;
import honeydusk.packs.iris.gl.shader.ShaderType;
import honeydusk.packs.iris.pipeline.transform.parameter.Parameters;

public class CompositeTransformer {
	public static void transform(Shader tree, Parameters parameters) {
		CommonTransformer.transform(tree, parameters, true);
		CompositeDepthTransformer.transform(tree);

		// TODO: More solid way to handle texture matrices
		// TODO: Provide these values with uniforms

		for (int i = 0; i < 8; i++) {
			CommonTransformer.replaceElement(tree, "gl_TextureMatrix", i, "mat4(1.0)");
		}

		// TODO: Other fog things

		if (parameters.type.glShaderType == ShaderType.VERTEX) {
			tree.replace("gl_MultiTexCoord0", "vec4(UV0, 0.0, 1.0)");
			tree.put(Place.DECLARATIONS, "in vec2 UV0;");
			CommonTransformer.replaceGlMultiTexCoordBounded(tree, 1, 7);
		}

		// No color attributes, the color is always solid white.
		tree.replace("gl_Color", "vec4(1.0, 1.0, 1.0, 1.0)");

		if (parameters.type.glShaderType == ShaderType.VERTEX) {
			// https://www.khronos.org/registry/OpenGL-Refpages/gl2.1/xhtml/glNormal.xml
			// The initial value of the current normal is the unit vector, (0, 0, 1).
			tree.replace("gl_Normal", "vec3(0.0, 0.0, 1.0)");
		}

		tree.replace("gl_NormalMatrix", "mat3(1.0)");

		if (parameters.type.glShaderType == ShaderType.VERTEX) {
			tree.put(Place.DECLARATIONS, "in vec3 Position;");
			if (tree.has("ftransform")) {
				tree.put(Place.FUNCTIONS, "vec4 ftransform() { return gl_ModelViewProjectionMatrix * gl_Vertex; }");
			}
			tree.replace("gl_Vertex", "vec4(Position, 1.0)");
		}

		// TODO: All of the transformed variants of the input matrices, preferably
		// computed on the CPU side...
		tree.replace("gl_ModelViewProjectionMatrix", "(gl_ProjectionMatrix * gl_ModelViewMatrix)");
		tree.replace("gl_ModelViewMatrix", "mat4(1.0)");

		// This is used to scale the quad projection matrix from (0, 1) to (-1, 1).
		tree.replace("gl_ProjectionMatrix",
			"mat4(vec4(2.0, 0.0, 0.0, 0.0), vec4(0.0, 2.0, 0.0, 0.0), vec4(0.0), vec4(-1.0, -1.0, 0.0, 1.0))");

		CommonTransformer.applyIntelHd4000Workaround(tree);
	}
}
