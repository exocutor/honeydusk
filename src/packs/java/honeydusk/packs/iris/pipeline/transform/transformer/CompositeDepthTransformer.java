// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform.transformer;

import honeydusk.packs.glsl.Kind;
import honeydusk.packs.glsl.Node;
import honeydusk.packs.glsl.Place;
import honeydusk.packs.glsl.Shader;
import honeydusk.packs.iris.pipeline.transform.Glsl;

class CompositeDepthTransformer {
	public static void transform(Shader tree) {
		// replace original declaration
		boolean declared = false;
		for (Node variable : tree.named("centerDepthSmooth", Kind.VARIABLE)) {
			Node declaration = variable.parent();
			if (declaration.parent() == tree && CommonTransformer.isPlainUniform(declaration) && declaration.type().is(Kind.TYPE, "float")
				&& declaration.type().isEmpty()) {
				Glsl.removeVariable(variable);
				declared = true;
			}
		}
		if (declared) {
			tree.put(Place.DECLARATIONS, "uniform sampler2D iris_centerDepthSmooth;");

			// if centerDepthSmooth is not declared as a uniform, we don't make it available
			tree.replace("centerDepthSmooth", "texture(iris_centerDepthSmooth, vec2(0.5)).r");
		}
	}
}
