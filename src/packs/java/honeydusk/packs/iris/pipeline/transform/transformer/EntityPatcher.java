// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform.transformer;

import honeydusk.packs.glsl.Kind;
import honeydusk.packs.glsl.Node;
import honeydusk.packs.glsl.Parser;
import honeydusk.packs.glsl.Place;
import honeydusk.packs.glsl.Shader;
import honeydusk.packs.glsl.Type;
import honeydusk.packs.iris.gl.shader.ShaderType;
import honeydusk.packs.iris.pipeline.transform.parameter.VanillaParameters;

public class EntityPatcher {
	/** takes a declaration away that says exactly this */
	private static void removeDeclaration(Shader tree, String name, String code) {
		Node declaration = Parser.declaration(code);
		for (Node variable : tree.named(name, Kind.VARIABLE)) {
			if (variable.parent().parent() == tree && variable.parent().same(declaration)) {
				variable.parent().remove();
			}
		}
	}

	// Add entity color -> overlay color attribute support.
	public static void patchOverlayColor(Shader tree, VanillaParameters parameters) {
		// delete original declaration
		removeDeclaration(tree, "entityColor", "uniform vec4 entityColor;");

		if (parameters.type.glShaderType == ShaderType.VERTEX) {
			// add our own declarations
			// TODO: We're exposing entityColor to this stage even if it isn't declared in
			// this stage. But this is needed for the pass-through behavior.
			tree.put(Place.DECLARATIONS, "uniform sampler2D iris_overlay;",
				parameters.inputs.isIE() ? "uniform ivec2 iris_OverlayUV;" : "in ivec2 iris_UV1;");

			// Create our own main function to wrap the existing main function, so that we
			// can pass through the overlay color at the end to the geometry or fragment
			// stage.
			tree.begin(
				"vec4 overlayColor = texelFetch(iris_overlay, " + (parameters.inputs.isIE() ? "iris_OverlayUV" : "iris_UV1") + ", 0);",
				"entityColor = vec4(overlayColor.rgb, 1.0 - overlayColor.a);", "iris_vertexColor = iris_Color;",
				// Workaround for a shader pack bug:
				// https://github.com/IrisShaders/Iris/issues/1549
				// Some shader packs incorrectly ignore the alpha value, and assume that rgb
				// will be zero if there is no hit flash, we try to emulate that here
				"entityColor.rgb *= float(entityColor.a != 0.0);");
		} else if (parameters.type.glShaderType == ShaderType.FRAGMENT) {
			tree.begin("float iris_vertexColorAlpha = iris_vertexColor.a;");
		}

		VaryingTransformer.add(tree, parameters, Type.of("vec4"), "entityColor");
		VaryingTransformer.add(tree, parameters, Type.of("vec4"), "iris_vertexColor");
	}

	public static void patchEntityId(Shader tree, VanillaParameters parameters) {
		// delete original declaration
		removeDeclaration(tree, "entityId", "uniform int entityId;");
		removeDeclaration(tree, "blockEntityId", "uniform int blockEntityId;");
		removeDeclaration(tree, "currentRenderedItemId", "uniform int currentRenderedItemId;");

		tree.replace("entityId", "iris_entityInfo.x");
		tree.replace("blockEntityId", "iris_entityInfo.y");
		tree.replace("currentRenderedItemId", "iris_entityInfo.z");

		if (parameters.type.glShaderType == ShaderType.VERTEX) {
			tree.put(Place.DECLARATIONS, "in ivec3 iris_Entity;");
			tree.begin("iris_entityInfo = iris_Entity;");
		}

		VaryingTransformer.add(tree, parameters, Type.of("ivec3"), "iris_entityInfo");
	}
}
