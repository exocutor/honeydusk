// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform.transformer;

import honeydusk.packs.glsl.Kind;
import honeydusk.packs.glsl.Node;
import honeydusk.packs.glsl.Parser;
import honeydusk.packs.glsl.Place;
import honeydusk.packs.glsl.Shader;
import honeydusk.packs.iris.pipeline.transform.PatchShaderType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class DepthTransformer {
	private static final Set<String> DEPTH_SAMPLERS = Set.of("depthtex0", "depthtex1", "depthtex2", "gdepthtex");
	private static final Set<String> TEXTURE_READ_FUNCTIONS = Set.of("texture", "textureProj", "textureLod", "textureOffset",
		"textureProjOffset", "textureLodOffset", "textureProjLod", "textureProjLodOffset", "textureGrad", "textureGradOffset",
		"textureProjGrad", "textureProjGradOffset", "texelFetch", "texelFetchOffset", "textureGather", "textureGatherOffset",
		"textureGatherOffsets", "texture1D", "texture1DProj", "texture1DLod", "texture1DProjLod", "texture1DGrad", "texture1DProjGrad",
		"texture1DOffset", "texture1DProjOffset", "texture1DLodOffset", "texture1DProjLodOffset", "texture1DGradOffset",
		"texture1DProjGradOffset", "texture2D", "texture2DProj", "texture2DLod", "texture2DProjLod", "texture2DGrad", "texture2DProjGrad",
		"texture2DOffset", "texture2DProjOffset", "texture2DLodOffset", "texture2DProjLodOffset", "texture2DGradOffset",
		"texture2DProjGradOffset", "texture3D", "texture3DProj", "texture3DLod", "texture3DProjLod", "texture3DGrad", "texture3DProjGrad",
		"texture3DOffset", "texture3DProjOffset", "texture3DLodOffset", "texture3DProjLodOffset", "texture3DGradOffset",
		"texture3DProjGradOffset", "textureCube", "textureCubeLod", "textureCubeGrad", "texture2DRect", "texture2DRectProj",
		"texture2DRectGrad", "texture2DRectProjGrad", "texture2DRectOffset", "texture2DRectProjOffset", "texture2DRectGradOffset",
		"texture2DRectProjGradOffset", "texture1DArray", "texture1DArrayLod", "texture1DArrayGrad", "texture1DArrayOffset",
		"texture1DArrayLodOffset", "texture1DArrayGradOffset", "texture2DArray", "texture2DArrayLod", "texture2DArrayGrad",
		"texture2DArrayOffset", "texture2DArrayLodOffset", "texture2DArrayGradOffset", "texelFetch1D", "texelFetch2D", "texelFetch3D",
		"texelFetch2DRect", "texelFetchBuffer", "texelFetch1DArray", "texelFetch2DArray", "texelFetch1DOffset", "texelFetch2DOffset",
		"texelFetch3DOffset", "texelFetch2DRectOffset", "texelFetch1DArrayOffset", "texelFetch2DArrayOffset");

	public static void transform(Shader tree, PatchShaderType type, boolean shadow, boolean zZeroToOne) {
		transform(tree, type, shadow, zZeroToOne, Set.of());
	}

	public static void transform(Shader tree, PatchShaderType type, boolean shadow, boolean zZeroToOne, Set<String> textureOverrides) {
		Set<String> depthSamplers = new HashSet<>(DEPTH_SAMPLERS);
		depthSamplers.removeAll(textureOverrides);
		invertDepthReads(tree, depthSamplers);
		if (shadow) {
			boolean removed = false;
			for (Node prototype : tree.named("iris_undoRevZ", Kind.PROTOTYPE)) {
				if (prototype.parent().kind == Kind.FUNCTION) {
					prototype.parent().remove();
					removed = true;
				}
			}
			if (removed) {
				tree.rename("iris_undoRevZ", "iris_toMinusOneToOne");
				injectClipRangeProjection(tree, zZeroToOne);
			}
		}
		if (!shadow && type == PatchShaderType.FRAGMENT) {
			tree.replace("gl_FragCoord", "vec4(gl_FragCoord.xy, 1.0 - gl_FragCoord.z, gl_FragCoord.w)");
			for (Node depth : tree.named("gl_FragDepth", Kind.NAME)) {
				Node target = depth;
				while (target.parent().kind == Kind.GROUP) {
					target = target.parent();
				}
				Node assignment = target.parent();
				if (assignment.kind == Kind.ASSIGN && assignment.first() == target) {
					Node value = assignment.last().remove();
					assignment.add(Node.of(Kind.BINARY, "-", Node.literal("1.0"), Node.of(Kind.GROUP, value)));
				}
			}
		}
	}

	public static void transformPosition(Map<PatchShaderType, Shader> trees, boolean zZeroToOne, boolean shadow) {
		if (shadow && !zZeroToOne) {
			return;
		}
		String positionRemap = shadow ? "gl_Position.z = 0.5f * (gl_Position.z + gl_Position.w)" : zZeroToOne ? "gl_Position.z = 0.5 * (gl_Position.w - gl_Position.z)" : "gl_Position.z = -gl_Position.z";
		Shader geometry = trees.get(PatchShaderType.GEOMETRY);
		// gl_in[].gl_Position and gl_PerVertex declarations are not output references.
		if (geometry != null && !geometry.named("gl_Position", Kind.NAME).isEmpty()) {
			beforeEmit(geometry, positionRemap);
			return;
		}

		Shader lastStage = trees.get(PatchShaderType.TESS_EVAL);
		if (lastStage == null) {
			lastStage = trees.get(PatchShaderType.VERTEX);
		}
		if (lastStage != null) {
			lastStage.rename("main", "iris_depthMain");
			lastStage.put(Place.END, "void main() { iris_depthMain(); " + positionRemap + "; }");
		}
	}

	/** evaluates an expression in front of every vertex a geometry shader emits */
	static void beforeEmit(Shader geometry, String expression) {
		for (String name : List.of("EmitVertex", "EmitStreamVertex")) {
			for (Node call : geometry.named(name, Kind.CALL)) {
				if (call.size() == (name.equals("EmitVertex") ? 0 : 1)) {
					Node wrapper = call.replace(Parser.expression("(" + expression + ", 0)"));
					wrapper.first().last().replace(call);
				}
			}
		}
	}

	static void injectForwardZProjection(Shader tree, boolean zZeroToOne) {
		tree.put(Place.DECLARATIONS, zZeroToOne ? """
				mat4 iris_undoRevZ(mat4 p) {
				    p[0][2] = p[0][3] - 2.0 * p[0][2];
				    p[1][2] = p[1][3] - 2.0 * p[1][2];
				    p[2][2] = p[2][3] - 2.0 * p[2][2];
				    p[3][2] = p[3][3] - 2.0 * p[3][2];
				    return p;
				}
			""" : """
				mat4 iris_undoRevZ(mat4 p) {
				    p[0][2] = -p[0][2];
				    p[1][2] = -p[1][2];
				    p[2][2] = -p[2][2];
				    p[3][2] = -p[3][2];
				    return p;
				}
			""");
	}

	static void injectClipRangeProjection(Shader tree, boolean zZeroToOne) {
		tree.put(Place.DECLARATIONS, zZeroToOne ? """
				mat4 iris_toMinusOneToOne(mat4 p) {
				    p[0][2] = 2.0 * p[0][2] - p[0][3];
				    p[1][2] = 2.0 * p[1][2] - p[1][3];
				    p[2][2] = 2.0 * p[2][2] - p[2][3];
				    p[3][2] = 2.0 * p[3][2] - p[3][3];
				    return p;
				}
			""" : "mat4 iris_toMinusOneToOne(mat4 p) { return p; }");
	}

	private static void invertDepthReads(Shader tree, Set<String> depthSamplers) {
		for (Node call : textureReads(tree, depthSamplers, "iris_depth_")) {
			Node wrapper = Node.of(Kind.MAKE, Node.of(Kind.TYPE, "vec4"));
			call.replace(wrapper);
			wrapper.add(Node.of(Kind.BINARY, "-", Node.literal("1.0"),
				call.text().startsWith("textureGather") ? call : Node.of(Kind.FIELD, "x", call)));
		}
	}

	/** the calls that read one of the samplers, also through the parameters of the shader's own functions */
	public static List<Node> textureReads(Shader tree, Set<String> samplers, String prefix) {
		Set<Node> parameters = specializeDepthFunctions(tree, samplers, prefix);
		var reads = tree.all(Kind.CALL);
		reads.removeIf(call -> !isDepthRead(call, parameters, samplers));
		return reads;
	}

	private static Set<Node> specializeDepthFunctions(Shader tree, Set<String> depthSamplers, String prefix) {
		var declarations = tree.children();
		Set<Node> depthParameters = new HashSet<>();
		Map<DepthSpecialization, String> specializations = new HashMap<>();
		Map<Node, String> renamedCalls = new LinkedHashMap<>();
		var calls = new ArrayDeque<>(tree.all(Kind.CALL));
		while (!calls.isEmpty()) {
			Node call = calls.removeFirst();
			List<Integer> indices = new ArrayList<>();
			int arity = 0;
			for (Node argument = call.first(); argument != null; argument = argument.next()) {
				if (isDepthSampler(argument, depthParameters, depthSamplers)) {
					indices.add(arity);
				}
				arity++;
			}
			if (indices.isEmpty()) {
				continue;
			}
			DepthSpecialization key = new DepthSpecialization(call.text(), arity, List.copyOf(indices));
			String name = specializations.get(key);
			if (name == null) {
				List<Node> overloads = declarations.stream()
					.filter(declaration -> declaration.kind == Kind.FUNCTION && key.matches(declaration.first())).toList();
				if (overloads.isEmpty()) {
					continue;
				}
				name = prefix + specializations.size() + "_" + key.name();
				specializations.put(key, name);
				for (Node original : overloads) {
					Node specialized = original.copy();
					specialized.first().setText(name);
					var parameters = specialized.first().children(Kind.PARAMETER);
					indices.forEach(index -> depthParameters.add(parameters.get(index)));
					original.after(specialized);
					calls.addAll(specialized.all(Kind.CALL));
				}
				for (Node declaration : declarations) {
					if (declaration.kind == Kind.PROTOTYPE && key.matches(declaration)) {
						Node specialized = declaration.copy();
						specialized.setText(name);
						declaration.after(specialized);
					}
				}
			}
			renamedCalls.put(call, name);
		}
		renamedCalls.forEach(Node::setText);
		return depthParameters;
	}

	/** the parameter of the surrounding function that an argument names, or null */
	private static Node getSamplerParameter(Node argument) {
		Node definition = argument.up(Kind.FUNCTION);
		if (definition == null) {
			return null;
		}
		String name = getReferenceName(argument);
		return definition.first().children(Kind.PARAMETER).stream().filter(parameter -> name.equals(parameter.text())).findFirst().orElse(null);
	}

	private static boolean isDepthSampler(Node argument, Set<Node> depthParameters, Set<String> depthSamplers) {
		if (getReferenceName(argument).isEmpty()) {
			return false;
		}
		Node parameter = getSamplerParameter(argument);
		return parameter != null ? depthParameters.contains(parameter) : depthSamplers.contains(getReferenceName(argument));
	}

	private static String getReferenceName(Node sampler) {
		Node name = sampler.bare();
		return name.kind == Kind.NAME ? name.text() : "";
	}

	private static boolean isDepthRead(Node call, Set<Node> depthParameters, Set<String> depthSamplers) {
		if (call.isEmpty()) {
			return false;
		}
		String name = call.text();
		if (name.endsWith("ARB") || name.endsWith("EXT") || name.endsWith("OES")) {
			name = name.substring(0, name.length() - 3);
		}
		return TEXTURE_READ_FUNCTIONS.contains(name) && isDepthSampler(call.first(), depthParameters, depthSamplers);
	}

	private record DepthSpecialization(String name, int arity, List<Integer> parameters) {
		boolean matches(Node prototype) {
			var own = prototype.children(Kind.PARAMETER);
			return prototype.text().equals(name) && own.size() == arity && parameters.stream()
				.allMatch(index -> own.get(index).type().is(Kind.TYPE, "sampler2D"));
		}
	}
}
