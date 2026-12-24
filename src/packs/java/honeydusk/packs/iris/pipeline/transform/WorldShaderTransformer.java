// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.GpuFormat;
import honeydusk.packs.glsl.Kind;
import honeydusk.packs.glsl.Node;
import honeydusk.packs.glsl.Parser;
import honeydusk.packs.glsl.Place;
import honeydusk.packs.glsl.Shader;
import honeydusk.packs.iris.backend.PipelineState;
import honeydusk.packs.iris.pipeline.transform.transformer.DepthTransformer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class WorldShaderTransformer {
	private static final Map<MatrixKey, String> matrixCache = new Cache<>(256);
	private static final Map<VertexInputKey, String> vertexCache = new Cache<>(256);
	private static final Map<AttributeKey, List<PipelineState.Attribute>> attributeCache = new Cache<>(256);

	public static int fallbackVertexBinding(List<VertexFormat> formats) {
		for (int i = 0; i < formats.size(); i++) {
			if (formats.get(i) == null) {
				return i;
			}
		}

		return formats.size();
	}

	public static Map<String, GpuFormat> availableFormats(List<VertexFormat> formats) {
		var available = new HashMap<String, GpuFormat>();

		for (var format : formats) {
			if (format != null) {
				for (var element : format.getElements()) {
					available.put(element.name(), element.format());
					available.put("iris_" + element.name(), element.format());
				}
			}
		}

		return available;
	}

	public static List<PipelineState.Attribute> attributes(String source, List<VertexFormat> formats) {
		var key = new AttributeKey(source, Collections.unmodifiableList(new ArrayList<>(formats)));
		var cached = attributeCache.get(key);

		if (cached != null) {
			return cached;
		}

		Shader tree = Parser.shader(source);
		var result = new ArrayList<PipelineState.Attribute>();
		for (Node declaration : tree.children(Kind.VARIABLES)) {
			Node qualifiers = declaration.qualifiers();

			if (!Glsl.has(qualifiers, "in")) {
				continue;
			}

			for (Node variable : declaration.children(Kind.VARIABLE)) {
				String name = variable.text();
				int location = Glsl.integer(Glsl.layout(qualifiers, "location").value(), tree);
				boolean found = false;

				for (int binding = 0; binding < formats.size(); binding++) {
					var format = formats.get(binding);

					if (format == null) {
						continue;
					}

					for (var element : format.getElements()) {
						if (name.equals(element.name()) || vertexAttributeName(name).equals(element.name())) {
							result.add(new PipelineState.Attribute(location, binding, element.format(), element.offset(), name));
							found = true;
						}
					}
				}

				if (!found) {
					var type = Glsl.uniformType(declaration.type(), variable, tree);
					GpuFormat format = zeroAttributeFormat(type);
					int columns = type.dimensions().stream().reduce(type.columns(), Math::multiplyExact);
					int locations = (type.rows() * type.scalarBytes() + 15) / 16;

					for (int column = 0; column < columns; column++) {
						result.add(new PipelineState.Attribute(location + column * locations, fallbackVertexBinding(formats), format, 0, name));
					}
				}
			}
		}

		var attributes = List.copyOf(result);
		attributeCache.put(key, attributes);
		return attributes;
	}

	public static GpuFormat zeroAttributeFormat(Std140Type type) {
		if (type.scalarBytes() == 8) {
			throw new UnsupportedOperationException("unsupported 64-bit vertex input format");
		}

		String channels = switch (type.rows()) {
			case 1 -> "R32";
			case 2 -> "RG32";
			case 3 -> "RGB32";
			default -> "RGBA32";
		};
		String kind = type.glsl().startsWith("u") ? "UINT" : type.glsl().startsWith("i") ? "SINT" : "FLOAT";

		return GpuFormat.valueOf(channels + "_" + kind);
	}

	public static String vertexAttributeName(String name) {
		return switch (name) {
			case "vaPosition", "vaColor", "vaNormal", "vaUV0", "vaUV1", "vaUV2" -> name.substring(2);
			default -> name.startsWith("iris_") ? name.substring(5) : name;
		};
	}

	public static Map<PatchShaderType, String> vertexInputs(Map<PatchShaderType, String> sources, Map<String, GpuFormat> available) {
		var key = new VertexInputKey(sources.get(PatchShaderType.VERTEX), Collections.unmodifiableMap(new HashMap<>(available)));
		String vertex = vertexCache.get(key);

		if (vertex == null) {
			vertex = vertexInputs(key.source(), available);
			vertexCache.put(key, vertex);
		}

		var result = new EnumMap<PatchShaderType, String>(PatchShaderType.class);
		result.putAll(sources);
		result.put(PatchShaderType.VERTEX, vertex);
		return result;
	}

	private static String vertexInputs(String source, Map<String, GpuFormat> available) {
		Shader tree = Parser.shader(source);

		for (Node declaration : tree.children(Kind.VARIABLES)) {
			if (!Glsl.has(declaration.qualifiers(), "in")) {
				continue;
			}

			String type = declaration.type().toString();

			for (Node variable : declaration.children(Kind.VARIABLE)) {
				String name = variable.text();
				GpuFormat format = available.getOrDefault(name, available.get(vertexAttributeName(name)));

				if (format == null && tree.named(name).size() == 1) {
					variable.remove();
					continue;
				}

				if (format != null) {
					String component = format.componentType().name();
					String prefix = component.startsWith("UINT_") ? "u" : component.startsWith("SINT_") ? "i" : "";
					String vector = type.replaceFirst("^[iu]", "");
					String inputType = vector.startsWith("vec") ? prefix + vector : prefix.equals("u") ? "uint" : prefix.equals(
						"i") ? "int" : "float";

					if (!type.equals(inputType)) {
						variable.remove();
						tree.replace(name, type + "(" + name + ")");
						tree.put(Place.DECLARATIONS, "in " + inputType + " " + name + ";");
					}

					continue;
				}

				String value = switch (name) {
					case "iris_UV0" -> type + "(0.5)";
					case "iris_UV1" -> type + "(0)";
					case "iris_UV2" -> type + "(240)";
					case "iris_Color" -> type + "(1)";
					case "iris_Normal" -> type + "(0,0,1)";
					case "iris_Entity", "mc_Entity", "at_tangent", "mc_midTexCoord", "at_midBlock" ->
						type.endsWith("vec4") ? type + "(0,0,0,1)" : type + "(0)";
					default -> null;
				};

				if (value == null) {
					var numeric = Glsl.uniformType(declaration.type(), variable, tree);

					if (numeric.scalarBytes() == 8) {
						String code = numeric.declaration(name);
						variable.remove();
						tree.put(Place.DECLARATIONS, "const " + code.substring(0, code.length() - 1) + " = " + numeric.zeroConstant() + ";");
					}

					continue;
				}

				variable.remove();
				tree.put(Place.DECLARATIONS, "const " + type + " " + name + " = " + value + ";");
			}

			if (declaration.child(Kind.VARIABLE) == null) {
				declaration.remove();
			}
		}

		return tree.print();
	}

	public static Map<PatchShaderType, String> patchMatrices(Map<PatchShaderType, String> sources, boolean intensity) {
		var result = new EnumMap<PatchShaderType, String>(PatchShaderType.class);
		sources.forEach((stage, source) -> {
			if (source == null) {
				return;
			}

			var key = new MatrixKey(source, intensity);
			String patched = matrixCache.get(key);

			if (patched == null) {
				patched = patchMatrices(source, intensity);
				matrixCache.put(key, patched);
			}

			result.put(stage, patched);
		});

		return result;
	}

	private static String patchMatrices(String source, boolean intensity) {
		Shader tree = Parser.shader(source);

		if (intensity) {
			for (Node call : DepthTransformer.textureReads(tree, Set.of("tex", "texture", "gtexture", "Sampler0"), "iris_intensity_")) {
				String name = call.text();

				if (name.startsWith("textureGather")) {
					if (call.size() > (name.startsWith("textureGatherOffset") ? 3 : 2)) {
						call.last().replace(Node.literal("0"));
					}

					continue;
				}

				Node swizzle = call.replace(Node.of(Kind.FIELD, "rrrr"));
				swizzle.add(call);
			}
		}

		String model = "iris_transforms.ModelViewMat";
		String projectionFunction = tree.has("iris_toMinusOneToOne") ? "iris_toMinusOneToOne" : "iris_undoRevZ";
		String projection = "iris_ProjMat";
		var replacements = Map.of("iris_NormalMat", "transpose(inverse(mat3(" + model + ")))", "iris_ModelViewMatInverse",
			"inverse(" + model + ")", "iris_ProjMatInverse", "inverse(" + projectionFunction + "(" + projection + "))");

		replacements.forEach((name, expression) -> {
			for (Node variable : tree.named(name, Kind.VARIABLE)) {
				if (Glsl.has(variable.parent().qualifiers(), "uniform")) {
					Glsl.removeVariable(variable);
					tree.replace(name, expression);
				}
			}
		});

		return tree.print();
	}

	public record MatrixKey(String source, boolean intensity) {
	}

	public record VertexInputKey(String source, Map<String, GpuFormat> formats) {
	}

	public record AttributeKey(String source, List<VertexFormat> formats) {
	}

}
