// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform.transformer;

import honeydusk.packs.glsl.Kind;
import honeydusk.packs.glsl.Node;
import honeydusk.packs.glsl.Place;
import honeydusk.packs.glsl.Shader;
import honeydusk.packs.glsl.Type;
import honeydusk.packs.iris.pipeline.transform.Glsl;
import honeydusk.packs.iris.pipeline.transform.PatchShaderType;
import honeydusk.packs.iris.pipeline.transform.parameter.GeometryInfoParameters;

import java.util.List;
import java.util.Map;

public final class VaryingTransformer {
	public static void add(Map<PatchShaderType, Shader> trees, Type type, String name) {
		add(trees, type, name, requiresFlat(type), "0");
	}

	public static void add(Map<PatchShaderType, Shader> trees, Type type, String name, boolean flat, String geometryVertexIndex) {
		trees.forEach((stage, tree) -> {
			if (tree != null) {
				add(tree, stage, trees.get(PatchShaderType.GEOMETRY) != null, trees.get(PatchShaderType.TESS_EVAL) != null,
					trees.get(PatchShaderType.TESS_CONTROL) != null, type, name, flat, geometryVertexIndex);
			}
		});
	}

	public static void add(Shader tree, GeometryInfoParameters parameters, Type type, String name) {
		add(tree, parameters, type, name, requiresFlat(type), "0");
	}

	public static void add(Shader tree, GeometryInfoParameters parameters, Type type, String name, boolean flat,
		String geometryVertexIndex) {
		add(tree, parameters.type, parameters.hasGeometry, parameters.hasTesselation, parameters.hasTesselation, type, name, flat,
			geometryVertexIndex);
	}

	private static boolean requiresFlat(Type type) {
		return type.scalar() != Type.Scalar.FLOAT || type.bits() == 64;
	}

	private static void add(Shader tree, PatchShaderType stage, boolean hasGeometry, boolean hasTessellation,
		boolean hasTessellationControl, Type type, String name, boolean flat, String geometryVertexIndex) {
		String declaration = flat || requiresFlat(type) ? "flat " : "";
		String glslType = type.name();
		String input;
		String output;

		switch (stage) {
			case VERTEX -> tree.put(Place.DECLARATIONS, declaration + "out " + glslType + " " + name + ";");
			case TESS_CONTROL -> {
				output = name + "TCS";
				tree.replace(name, name + "[gl_InvocationID]");
				tree.put(Place.DECLARATIONS, declaration + "in " + glslType + " " + name + "[];",
					declaration + "out " + glslType + " " + output + "[];");
				tree.begin(output + "[gl_InvocationID] = " + name + "[gl_InvocationID];");
			}
			case TESS_EVAL -> {
				input = name + (hasTessellationControl ? "TCS" : "");
				output = name + "TES";
				String value = flat || requiresFlat(type) ? input + "[0]" : interpolate(tree, input);
				tree.rename(name, output);
				tree.put(Place.DECLARATIONS, declaration + "in " + glslType + " " + input + "[];",
					declaration + "out " + glslType + " " + output + ";");
				tree.begin(output + " = " + value + ";");
			}
			case GEOMETRY -> {
				input = name + (hasTessellation ? "TES" : "");
				output = name + "GS";
				String value = input + "[" + geometryVertexIndex + "]";
				tree.replace(name, value);
				tree.put(Place.DECLARATIONS, declaration + "in " + glslType + " " + input + "[];",
					declaration + "out " + glslType + " " + output + ";");
				DepthTransformer.beforeEmit(tree, output + " = " + value);
			}
			case FRAGMENT -> {
				input = name + (hasGeometry ? "GS" : hasTessellation ? "TES" : "");
				tree.rename(name, input);
				tree.put(Place.DECLARATIONS, declaration + "in " + glslType + " " + input + ";");
			}
			default -> throw new IllegalArgumentException("Cannot add a varying to " + stage);
		}
	}

	private static String domain(Shader tree) {
		for (Node defaults : tree.children(Kind.DEFAULTS)) {
			for (Node id : Glsl.has(defaults.qualifiers(), "in") ? defaults.all(Kind.LAYOUT_ID) : List.<Node>of()) {
				if (id.text().equals("triangles") || id.text().equals("quads") || id.text().equals("isolines")) {
					return id.text();
				}
			}
		}
		throw new IllegalArgumentException("Missing tessellation evaluation domain");
	}

	private static String interpolate(Shader tree, String input) {
		return switch (domain(tree)) {
			case "triangles" -> input + "[0] * gl_TessCoord.x + " + input + "[1] * gl_TessCoord.y + " + input + "[2] * gl_TessCoord.z";
			case "quads" ->
				"(" + input + "[0] * (1.0 - gl_TessCoord.x) + " + input + "[1] * gl_TessCoord.x) * (1.0 - gl_TessCoord.y) + (" + input + "[2] * (1.0 - gl_TessCoord.x) + " + input + "[3] * gl_TessCoord.x) * gl_TessCoord.y";
			default -> input + "[0] * (1.0 - gl_TessCoord.x) + " + input + "[1] * gl_TessCoord.x";
		};
	}
}
