// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform.vulkan;

import honeydusk.packs.glsl.Node;
import honeydusk.packs.glsl.Parser;
import honeydusk.packs.glsl.Place;
import honeydusk.packs.glsl.Shader;
import honeydusk.packs.glsl.Type;
import honeydusk.packs.iris.pipeline.transform.Glsl;
import honeydusk.packs.iris.pipeline.transform.PatchShaderType;
import honeydusk.packs.iris.pipeline.transform.ShaderResourceLayout;
import honeydusk.packs.iris.pipeline.transform.ShaderResourceLayout.Access;
import honeydusk.packs.iris.pipeline.transform.ShaderResourceLayout.Descriptor;
import honeydusk.packs.iris.pipeline.transform.ShaderResourceLayout.Kind;
import honeydusk.packs.iris.pipeline.transform.ShaderResourceLayout.Uniform;
import honeydusk.packs.iris.pipeline.transform.Std140Type;
import honeydusk.packs.iris.pipeline.transform.UniformPlan;
import honeydusk.packs.iris.pipeline.transform.VulkanPushConstants;
import honeydusk.packs.iris.samplers.SamplerHeapLayout;
import honeydusk.packs.iris.samplers.VulkanHeapLayout;
import org.lwjgl.opengl.GL31C;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;

import static honeydusk.packs.glsl.Kind.FUNCTION;
import static honeydusk.packs.glsl.Kind.INSTANCE;
import static honeydusk.packs.glsl.Kind.INTERFACE;
import static honeydusk.packs.glsl.Kind.MEMBER;
import static honeydusk.packs.glsl.Kind.MEMBERS;
import static honeydusk.packs.glsl.Kind.QUALIFIER;
import static honeydusk.packs.glsl.Kind.STRUCT;
import static honeydusk.packs.glsl.Kind.TYPE_NAME;
import static honeydusk.packs.glsl.Kind.VARIABLE;
import static honeydusk.packs.glsl.Kind.VARIABLES;

public class VulkanResourceTransformer {
	private static String zeroValue(Node specifier, Node variable, Shader tree) {
		Type type = Type.of(specifier);
		String name;
		String value;

		if (type != null) {
			name = type.name();
			value = name + "(0)";
		} else {
			Node struct = switch (specifier.kind) {
				case STRUCT -> specifier;
				case TYPE_NAME -> tree.named(specifier.text(), STRUCT).stream().filter(candidate -> candidate.up(FUNCTION) == null).findFirst()
					.orElseThrow(() -> new IllegalArgumentException("missing uniform struct: " + specifier.text()));
				default -> throw new IllegalArgumentException("cannot initialize opaque struct uniform member: " + specifier);
			};

			name = struct.text();
			List<String> parts = new ArrayList<>();

			for (Node members : struct.children(MEMBERS)) {
				for (Node member : members.children(MEMBER)) {
					parts.add(zeroValue(members.type(), member, tree));
				}
			}

			value = name + "(" + String.join(",", parts) + ")";
		}

		var dimensions = Glsl.dimensions(tree, variable, specifier);
		String suffix = "";

		for (int i = dimensions.size() - 1; i >= 0; i--) {
			int count = dimensions.get(i);
			suffix = "[" + count + "]" + suffix;
			value = name + suffix + "(" + String.join(",", Collections.nCopies(count, value)) + ")";
		}

		return value;
	}

	private static void setZero(Node specifier, Node variable, Shader tree) {
		if (variable.value() == null) {
			variable.add(Parser.expression(zeroValue(specifier, variable, tree)));
		}
	}

	private static void resolveDefaults(Shader tree, Predicate<String> registered, boolean resolveUnset) {
		for (Node declaration : tree.children(VARIABLES)) {
			Node qualifiers = declaration.qualifiers();
			if (!Glsl.has(qualifiers, "uniform")) {
				continue;
			}

			Node specifier = declaration.type();
			var variables = declaration.children(VARIABLE);
			if (specifier.kind == STRUCT || specifier.kind == TYPE_NAME) {
				if (specifier.text() == null) {
					specifier.setText(Glsl.uniqueName(List.of(tree), "iris_uniformStruct"));
				}
				variables.forEach(variable -> setZero(specifier, variable, tree));
				makeConstant(qualifiers);
				continue;
			}
			if (Type.of(specifier) == null || variables.stream().noneMatch(variable -> variable.value() != null
				|| resolveUnset && !registered.test(variable.text()))) {
				continue;
			}

			for (Node variable : variables) {
				Node own = qualifiers.copy();
				declaration.before(Node.of(VARIABLES, own, specifier.copy(), variable.remove()));
				if (registered.test(variable.text())) {
					if (variable.value() != null) {
						variable.value().remove();
					}
				} else if (variable.value() != null || resolveUnset) {
					setZero(specifier, variable, tree);
					makeConstant(own);
				}
			}
			declaration.remove();
		}
	}

	private static void makeConstant(Node qualifiers) {
		for (Node part : qualifiers.children()) {
			if (Glsl.isStorage(part)) {
				part.remove();
			}
		}
		qualifiers.add(Node.of(QUALIFIER, "const"));
		Glsl.removeLayout(qualifiers, "location", "set", "binding", "offset");
	}

	public static ShaderResourceLayout transform(Map<PatchShaderType, Shader> trees) {
		return transform(trees, name -> false, null, true, Map.of());
	}

	public static ShaderResourceLayout transform(Map<PatchShaderType, Shader> trees, Predicate<String> registered, UniformPlan uniformPlan,
		boolean vulkan, Map<String, Integer> storageImages) {
		var frameLayout = uniformPlan == null ? null : uniformPlan.frame();
		boolean frameBlock = frameLayout != null && (vulkan || (frameLayout.uniformBufferSize() > 0
			&& frameLayout.uniformBufferSize() <= GL31C.glGetInteger(GL31C.GL_MAX_UNIFORM_BLOCK_SIZE)));
		trees.values().forEach(tree -> resolveDefaults(tree, registered, uniformPlan != null));

		Map<String, Std140Type> types = new TreeMap<>();
		Map<String, Resource> resources = new TreeMap<>();
		Map<Shader, Set<String>> stageUniforms = new HashMap<>();

		trees.forEach((stage, tree) -> {
			for (Node declaration : tree.children()) {
				if (declaration.kind == VARIABLES && Glsl.has(declaration.qualifiers(), "uniform")) {
					Node specifier = declaration.type();
					boolean sampler = Type.isSampler(specifier);

					if (sampler || Type.isImage(specifier)) {
						for (Node variable : declaration.children(VARIABLE)) {
							Node own = declaration.qualifiers().copy();
							declaration.before(Node.of(VARIABLES, own, specifier.copy(), variable.remove()));

							var dimensions = Glsl.dimensions(tree, variable, specifier);
							addResource(resources, variable.text(), sampler ? Kind.SAMPLER : Kind.IMAGE, specifier.text().toUpperCase(Locale.ROOT),
								Glsl.count(dimensions), specifier.text() + dimensions, own, stage, tree);
						}

						declaration.remove();
					} else if (Type.of(specifier) != null) {
						for (Node variable : declaration.children(VARIABLE)) {
							String name = variable.text();
							Std140Type uniformType = Glsl.uniformType(specifier, variable, tree);
							var shared = frameLayout == null ? null : frameLayout.uniforms().get(name);

							if (shared != null && uniformPlan.isFrame(name) && !compatibleSharedType(uniformType, shared.type())) {
								Node own = declaration.qualifiers().copy();
								makeConstant(own);
								declaration.before(Node.of(VARIABLES, own, specifier.copy(), variable.remove()));
								if (variable.value() != null) {
									variable.value().remove();
								}
								variable.add(Parser.expression(uniformType.zeroConstant()));
								continue;
							}

							stageUniforms.computeIfAbsent(tree, ignored -> new LinkedHashSet<>()).add(name);
							Std140Type previous = types.putIfAbsent(name, uniformType);

							if (previous != null && !previous.equals(uniformType)) {
								throw new IllegalArgumentException("conflicting uniform types across stages: " + name);
							}
							if (vulkan || (frameBlock && uniformPlan.isFrame(name))) {
								variable.remove();
							}
						}

						if (declaration.child(VARIABLE) == null) {
							declaration.remove();
						}
					} else {
						throw new IllegalArgumentException("Vulkan resource lowering does not support " + declaration);
					}
				} else if (declaration.kind == INTERFACE) {
					Node qualifiers = declaration.qualifiers();
					Kind kind = Glsl.has(qualifiers, "buffer") ? Kind.STORAGE_BUFFER : Glsl.has(qualifiers, "uniform") ? Kind.UNIFORM_BUFFER : null;

					if (kind == null) {
						continue;
					}

					var dimensions = Glsl.dimensions(tree, declaration.child(INSTANCE));
					String signature = declaration.children(MEMBERS) + ":" + dimensions + (Glsl.layout(qualifiers, "row_major") != null) + ":" + (Glsl.layout(
						qualifiers, "std430") != null);
					addResource(resources, declaration.text(), kind, "block", Glsl.count(dimensions), signature, qualifiers, stage, tree);
				}
			}
		});

		if (frameLayout != null && resources.containsKey(ShaderResourceLayout.FRAME_BLOCK)) {
			throw new IllegalArgumentException("reserved uniform block: " + ShaderResourceLayout.FRAME_BLOCK);
		}

		Map<String, Std140Type> frameTypes = new HashMap<>();
		if (frameLayout != null) {
			for (var entry : List.copyOf(types.entrySet())) {
				if (uniformPlan.isFrame(entry.getKey())) {
					frameTypes.put(entry.getKey(), entry.getValue());
					types.remove(entry.getKey());
				}
			}
		}

		Map<String, Uniform> pushUniforms = new LinkedHashMap<>();
		if (vulkan && uniformPlan != null) {
			for (var entry : VulkanPushConstants.UNIFORMS.entrySet()) {
				var type = types.remove(entry.getKey());
				if (type != null) {
					if (!type.equals(entry.getValue().type())) {
						throw new IllegalArgumentException("unexpected draw uniform type: " + entry.getKey());
					}
					pushUniforms.put(entry.getKey(), entry.getValue());
				}
			}
			int end = VulkanPushConstants.UNIFORM_SIZE;
			for (var entry : types.entrySet()) {
				end = Std140Type.align(end, entry.getValue().std430Alignment());
				pushUniforms.put(entry.getKey(), new Uniform(end, entry.getValue()));
				end = Math.addExact(end, entry.getValue().std430Size());
			}
			if (end > VulkanPushConstants.MAX_SIZE) {
				throw new IllegalArgumentException("draw uniforms exceed " + VulkanPushConstants.MAX_SIZE + " push-constant bytes: " + end);
			}
			types.clear();
		}

		StringBuilder frameBody = new StringBuilder();

		if (frameLayout != null) {
			frameLayout.uniforms().entrySet().stream().sorted(Comparator.comparingInt(e -> e.getValue().offset())).forEach(entry -> {
				frameBody.append(entry.getValue().type().declaration(entry.getKey()));
			});
		}

		Map<String, Uniform> uniforms = new LinkedHashMap<>();
		int offset = 0;
		int alignment = 16;
		StringBuilder body = new StringBuilder();

		for (var entry : types.entrySet()) {
			Std140Type type = entry.getValue();
			offset = Std140Type.align(offset, type.alignment());
			alignment = Math.max(alignment, type.alignment());
			uniforms.put(entry.getKey(), new Uniform(offset, type));
			body.append(type.declaration(entry.getKey()));
			offset = Math.addExact(offset, type.size());
		}

		List<Descriptor> descriptors = new ArrayList<>();

		if (frameBlock) {
			descriptors.addAll(frameLayout.descriptors());
		}

		int binding = 0;

		if (vulkan && !uniforms.isEmpty()) {
			if (resources.containsKey(ShaderResourceLayout.UNIFORM_BLOCK)) {
				throw new IllegalArgumentException("reserved uniform block: " + ShaderResourceLayout.UNIFORM_BLOCK);
			}

			descriptors.add(
				new Descriptor(ShaderResourceLayout.UNIFORM_BLOCK, Kind.UNIFORM_BUFFER, "block", 1,
					SamplerHeapLayout.DRAW_DESCRIPTOR_SET, VulkanHeapLayout.DRAW_BUFFER_BINDING + binding++, null, EnumSet.copyOf(trees.keySet())));
		}

		for (Resource resource : resources.values()) {
			Integer storageImage = resource.kind == Kind.IMAGE ? storageImages.get(resource.name) : null;
			boolean drawResource = vulkan && (resource.kind == Kind.UNIFORM_BUFFER || resource.kind == Kind.IMAGE && storageImage == null);
			int assignedSet = drawResource ? SamplerHeapLayout.DRAW_DESCRIPTOR_SET : 0;
			int assignedBinding = storageImage == null ? binding + (drawResource ? VulkanHeapLayout.DRAW_BUFFER_BINDING : 0) : storageImage;
			binding++;

			for (Node qualifiers : resource.qualifiers) {
				Glsl.removeLayout(qualifiers, "location", "set", "binding");
				if (vulkan) {
					Glsl.setLayout(qualifiers, "set", assignedSet);
					Glsl.setLayout(qualifiers, "binding", assignedBinding);
				}
			}

			descriptors.add(
				new Descriptor(resource.name, resource.kind, resource.type, resource.count, assignedSet, assignedBinding, resource.originalBinding,
					resource.stages, resource.access));
		}

		String uniformInstance = Glsl.uniqueName(trees.values(), "iris_uniformData");
		String frameInstance = Glsl.uniqueName(trees.values(), "iris_frameData");

		for (Shader tree : trees.values()) {
			for (String name : stageUniforms.getOrDefault(tree, Set.of())) {
				if (!vulkan && (!frameBlock || !frameTypes.containsKey(name))) {
					continue;
				}

				String expression = pushUniforms.containsKey(name) ? "iris_draw_" + name
					: (frameTypes.containsKey(name) ? frameInstance : uniformInstance) + "." + name;

				if (frameTypes.containsKey(name) && !frameTypes.get(name).equals(frameLayout.uniforms().get(name).type())) {
					expression = frameTypes.get(name).glsl() + "(" + expression + ")";
				}

				Node value = Parser.expression(expression);
				Glsl.references(tree, name).forEach(reference -> reference.replace(value.copy()));
			}

			if (vulkan && !uniforms.isEmpty()) {
				tree.put(Place.DECLARATIONS,
					"layout(std140, column_major, set = " + SamplerHeapLayout.DRAW_DESCRIPTOR_SET + ", binding = "
						+ VulkanHeapLayout.DRAW_BUFFER_BINDING + ") uniform " + ShaderResourceLayout.UNIFORM_BLOCK + " {" + body + "} " + uniformInstance + ";");
			}

			if (frameBlock) {
				String bindingLayout = vulkan ? ", set = " + VulkanHeapLayout.DESCRIPTOR_SET + ", binding = " + VulkanHeapLayout.FRAME_UNIFORMS_BINDING : "";
				tree.put(Place.DECLARATIONS,
					"layout(std140, column_major" + bindingLayout + ") uniform " + ShaderResourceLayout.FRAME_BLOCK + " {" + frameBody + "} " + frameInstance + ";");
			}

			tree.setVersion(Math.max(tree.version(), vulkan ? 450 : 330), "core");

			if (vulkan) {
				tree.rename("gl_VertexID", "gl_VertexIndex");

				if (tree.has("gl_InstanceID")) {
					tree.replace("gl_InstanceID", "(gl_InstanceIndex - gl_BaseInstanceARB)");
					tree.put(Place.TOP, "#extension GL_ARB_shader_draw_parameters : require\n");
				}
			}
		}

		var layout = new ShaderResourceLayout(Std140Type.align(offset, alignment), uniforms, descriptors, pushUniforms);
		if (vulkan && uniformPlan != null) {
			injectPushConstants(trees, layout);
		}
		return layout;
	}

	private static void injectPushConstants(Map<PatchShaderType, Shader> trees, ShaderResourceLayout layout) {
		String pushMembers = VulkanPushConstants.members(layout);
		for (Shader tree : trees.values()) {
			tree.put(Place.DECLARATIONS, "layout(push_constant, std430) uniform iris_Draw {" + pushMembers + "};");
		}
	}

	private static boolean compatibleSharedType(Std140Type type, Std140Type shared) {
		return type.equals(shared) || Set.of("int", "bool").contains(type.glsl()) && Set.of("int", "bool")
			.contains(shared.glsl()) && type.dimensions().isEmpty() && shared.dimensions().isEmpty();
	}

	private static void addResource(Map<String, Resource> resources, String name, Kind kind, String type, int count, String signature,
		Node qualifiers, PatchShaderType stage, Shader tree) {
		Node binding = Glsl.layout(qualifiers, "binding");
		Integer original = binding == null ? null : Glsl.integer(binding.value(), tree);
		Access access = kind != Kind.IMAGE && kind != Kind.STORAGE_BUFFER || Glsl.has(qualifiers, "readonly")
			? Access.READ_ONLY : Glsl.has(qualifiers, "writeonly") ? Access.WRITE_ONLY : Access.READ_WRITE;
		Resource resource = resources.computeIfAbsent(name, ignored -> new Resource(name, kind, type, count, signature, access));

		if (resource.kind != kind || !resource.signature.equals(signature)) {
			throw new IllegalArgumentException("conflicting resource declarations: " + name);
		}

		if (original != null) {
			if (original < 0 || resource.originalBinding != null && !resource.originalBinding.equals(original)) {
				throw new IllegalArgumentException("conflicting resource binding: " + name);
			}

			resource.originalBinding = original;
		}

		resource.qualifiers.add(qualifiers);
		resource.stages.add(stage);
		resource.access = resource.access.merge(access);
	}

	private static class Resource {
		private final String name;
		private final Kind kind;
		private final String type;
		private final int count;
		private final String signature;
		private final List<Node> qualifiers = new ArrayList<>();
		private final Set<PatchShaderType> stages = EnumSet.noneOf(PatchShaderType.class);
		private Integer originalBinding;
		private Access access;

		private Resource(String name, Kind kind, String type, int count, String signature, Access access) {
			this.name = name;
			this.kind = kind;
			this.type = type;
			this.count = count;
			this.signature = signature;
			this.access = access;
		}
	}
}
