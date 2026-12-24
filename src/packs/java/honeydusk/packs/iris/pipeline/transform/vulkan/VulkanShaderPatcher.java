// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform.vulkan;

import honeydusk.packs.glsl.Kind;
import honeydusk.packs.glsl.Literal;
import honeydusk.packs.glsl.Node;
import honeydusk.packs.glsl.Parser;
import honeydusk.packs.glsl.Place;
import honeydusk.packs.glsl.Shader;
import honeydusk.packs.glsl.Type;
import honeydusk.packs.iris.pipeline.transform.Cache;
import honeydusk.packs.iris.pipeline.transform.Glsl;
import honeydusk.packs.iris.pipeline.transform.PatchShaderType;
import honeydusk.packs.iris.pipeline.transform.PatchedShader;
import honeydusk.packs.iris.pipeline.transform.ShaderResourceLayout;
import honeydusk.packs.iris.pipeline.transform.UniformPlan;
import honeydusk.packs.iris.pipeline.transform.transformer.CompatibilityTransformer;
import honeydusk.packs.iris.pipeline.transform.transformer.LayoutTransformer;
import honeydusk.packs.iris.samplers.SamplerBindingPlan;
import honeydusk.packs.iris.samplers.SamplerHeapLayout;
import honeydusk.packs.iris.samplers.VulkanHeapLayout;
import honeydusk.packs.iris.targets.ColorAttachmentPlan;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntMaps;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class VulkanShaderPatcher {
	// stands in the place of a sampler's index when the image has a sampler of its own
	private static final long OWN_SAMPLER = 0xffff_ffffL;
	private static final Map<Map<PatchShaderType, String>, PatchedShader> discoveryCache = new Cache<>(256);

	public static PatchedShader patch(Map<PatchShaderType, String> sources, SamplerBindingPlan samplers) {
		return patch(sources, samplers, null, name -> false, UniformPlan.LOCAL, true, Int2IntMaps.EMPTY_MAP);
	}

	public static PatchedShader discover(Map<PatchShaderType, String> sources) {
		var key = new EnumMap<PatchShaderType, String>(PatchShaderType.class);
		sources.forEach((stage, source) -> {
			if (source != null) {
				key.put(stage, source);
			}
		});
		return discoveryCache.computeIfAbsent(Map.copyOf(key), unused -> patch(sources, null, null, name -> true, null, true, Int2IntMaps.EMPTY_MAP));
	}

	public static PatchedShader patch(Map<PatchShaderType, String> sources, SamplerBindingPlan samplers,
		ColorAttachmentPlan.Program outputs, Predicate<String> registered, UniformPlan uniforms,
		boolean vulkan, Int2IntMap buffers) {
		return patch(sources, samplers, outputs, registered, uniforms, vulkan, buffers, Map.of());
	}

	public static PatchedShader patch(Map<PatchShaderType, String> sources, SamplerBindingPlan samplers,
		ColorAttachmentPlan.Program outputs, Predicate<String> registered, UniformPlan uniforms,
		boolean vulkan, Int2IntMap buffers, Map<String, Integer> storageImages) {

		var trees = new EnumMap<PatchShaderType, Shader>(PatchShaderType.class);

		sources.forEach((stage, source) -> {
			if (source != null) {
				trees.put(stage, Parser.shader(source));
			}
		});

		CompatibilityTransformer.transformLate(trees);
		if (vulkan) {
			trees.values().forEach(CompatibilityTransformer::transformConstTranspose);
		}
		LayoutTransformer.transformGrouped(trees, vulkan);

		BitSet written = outputs == null ? null : remapFragmentOutputs(trees.get(PatchShaderType.FRAGMENT), outputs);
		ShaderResourceLayout layout = VulkanResourceTransformer.transform(trees, registered, uniforms, vulkan, storageImages);

		if (vulkan && samplers != null) {
			layout = lowerStorageBufferHeap(trees, layout, samplers.vulkanHeap().buffers(), buffers);
			layout = lowerVulkanSamplerHeap(trees, layout, samplers);
		}

		if (vulkan) {
			trees.values().forEach(CompatibilityTransformer::initializeGlobals);
		}

		var result = new EnumMap<PatchShaderType, String>(PatchShaderType.class);
		trees.forEach((stage, tree) -> result.put(stage, tree.print()));

		return new PatchedShader(result, layout, samplers, written);
	}

	private static BitSet remapFragmentOutputs(Shader tree, ColorAttachmentPlan.Program plan) {
		var written = new BitSet(plan.attachmentCount());

		if (tree == null) {
			return written;
		}

		var copies = new StringBuilder();
		for (Node declaration : tree.children(Kind.VARIABLES)) {
			Node qualifiers = declaration.qualifiers();

			if (!Glsl.has(qualifiers, "out")) {
				continue;
			}

			var variables = declaration.children(Kind.VARIABLE);

			if (variables.stream().allMatch(variable -> variable.text().startsWith("gl_"))) {
				continue;
			}

			if (variables.size() != 1) {
				throw new IllegalArgumentException("split output declarations before remapping");
			}

			Node output = variables.getFirst();
			Type type = Type.of(declaration.type());

			if (type == null || type.isMatrix()) {
				throw new IllegalArgumentException("unsupported fragment output type: " + output.text());
			}

			Node index = Glsl.layout(qualifiers, "index");

			if (index != null && Glsl.integer(index.value(), tree) != 0) {
				throw new IllegalArgumentException("dual-source fragment outputs require a separate pipeline");
			}

			Node location = Glsl.layout(qualifiers, "location");

			if (location == null) {
				throw new IllegalArgumentException("allocate output locations before remapping");
			}

			int first = Glsl.integer(location.value(), tree);
			var dimensions = Glsl.dimensions(tree, output, declaration.type());

			if (dimensions.size() > 1) {
				throw new IllegalArgumentException("multidimensional fragment output arrays are unsupported");
			}

			int count = dimensions.isEmpty() ? 1 : dimensions.getFirst();
			int mapped = plan.attachment(first);

			if (dimensions.isEmpty() && mapped >= 0) {
				Glsl.setLayout(qualifiers, "location", mapped);
				written.set(mapped);
				continue;
			}

			Node outputQualifiers = qualifiers.copy();
			Glsl.keepPrecision(qualifiers);

			for (int i = 0; i < count; i++) {
				int attachment = plan.attachment(Math.addExact(first, i));

				if (attachment < 0) {
					continue;
				}

				String name = "iris_vkColorOutput" + attachment;

				if (tree.has(name)) {
					throw new IllegalArgumentException("reserved fragment output name: " + name);
				}

				Glsl.setLayout(outputQualifiers, "location", attachment);
				tree.put(Place.DECLARATIONS, outputQualifiers + " " + type.name() + " " + name + ";");
				copies.append(name).append('=').append(output.text());

				if (!dimensions.isEmpty()) {
					copies.append('[').append(i).append(']');
				}

				copies.append(';');
				written.set(attachment);
			}
		}

		if (!copies.isEmpty()) {
			if (tree.has("iris_vkFragmentMain")) {
				throw new IllegalArgumentException("reserved fragment entry point");
			}

			tree.rename("main", "iris_vkFragmentMain");
			tree.put(Place.END, "void main(){iris_vkFragmentMain();" + copies + "}");
		}

		return written;
	}

	private static ShaderResourceLayout lowerStorageBufferHeap(Map<PatchShaderType, Shader> trees, ShaderResourceLayout resources,
		int capacity, Int2IntMap indices) {
		var descriptors = resources.descriptors().stream().collect(Collectors.toMap(ShaderResourceLayout.Descriptor::name, descriptor -> descriptor));
		for (Shader tree : trees.values()) {
			for (Node block : tree.children(Kind.INTERFACE)) {
				if (!Glsl.has(block.qualifiers(), "buffer")) {
					continue;
				}
				var descriptor = descriptors.get(block.text());
				int first = descriptor.originalBinding() == null ? 0 : descriptor.originalBinding();
				Node instance = block.child(Kind.INSTANCE);
				var dimensions = Glsl.dimensions(tree, instance);
				String heap = "iris_heap_ssbo_" + block.text();
				if (instance == null) {
					for (Node members : block.children(Kind.MEMBERS)) {
						for (Node member : members.children(Kind.MEMBER)) {
							Node value = Parser.expression(heap + "[" + indices.get(first) + "]." + member.text());
							Glsl.references(tree, member.text()).forEach(reference -> reference.replace(value.copy()));
						}
					}
				} else {
					for (Node reference : Glsl.references(tree, instance.text())) {
						Node access = reference;
						String element = "0";
						for (int dimension : dimensions) {
							if (access.parent().kind == Kind.LENGTH) {
								access.parent().replace(Node.literal(String.valueOf(dimension)));
								access = null;
								break;
							}
							access = access.parent();
							element = "(" + element + " * " + dimension + " + int(" + access.last() + "))";
						}
						if (access == null) {
							continue;
						}
						String index = dimensions.isEmpty() ? String.valueOf(indices.get(first)) : "(int[" + descriptor.count() + "](" +
							IntStream.range(0, descriptor.count()).mapToObj(i -> String.valueOf(indices.get(first + i)))
								.collect(Collectors.joining(",")) + "))[" + element + "]";
						access.replace(Parser.expression(heap + "[" + index + "]"));
					}
					instance.remove();
				}
				block.add(Node.of(Kind.INSTANCE, heap, Node.of(Kind.ARRAY, Node.literal(String.valueOf(capacity)))));
				Glsl.setLayout(block.qualifiers(), "set", VulkanHeapLayout.DESCRIPTOR_SET);
				Glsl.setLayout(block.qualifiers(), "binding", VulkanHeapLayout.BUFFERS_BINDING);
			}
		}
		return new ShaderResourceLayout(resources.uniformBufferSize(), resources.uniforms(), resources.descriptors().stream()
			.map(descriptor -> descriptor.kind() == ShaderResourceLayout.Kind.STORAGE_BUFFER
				? new ShaderResourceLayout.Descriptor(descriptor.name(), descriptor.kind(), descriptor.type(), capacity,
					VulkanHeapLayout.DESCRIPTOR_SET, VulkanHeapLayout.BUFFERS_BINDING, descriptor.originalBinding(), descriptor.stages(), descriptor.access()) : descriptor)
			.toList(), resources.pushUniforms());
	}

	private static ShaderResourceLayout lowerVulkanSamplerHeap(Map<PatchShaderType, Shader> trees, ShaderResourceLayout resources,
		SamplerBindingPlan plan) {
		Map<SamplerHeapLayout.Type, Set<PatchShaderType>> heapStages = new EnumMap<>(SamplerHeapLayout.Type.class);
		var staticTypes = plan.slots().stream().filter(slot -> !plan.heap().isDraw(slot)).map(SamplerHeapLayout.Slot::type)
			.collect(Collectors.toSet());
		Map<SamplerHeapLayout.Type, Set<PatchShaderType>> drawStages = new EnumMap<>(SamplerHeapLayout.Type.class);
		var drawSlots = plan.slots().stream().filter(plan.heap()::isDraw).collect(Collectors.groupingBy(
			SamplerHeapLayout.Slot::type, () -> new EnumMap<>(SamplerHeapLayout.Type.class), Collectors.toList()));

		trees.forEach((stage, tree) -> {
			Set<SamplerHeapLayout.Type> used = EnumSet.noneOf(SamplerHeapLayout.Type.class);
			for (Node declaration : tree.children(Kind.VARIABLES)) {
				if (Glsl.has(declaration.qualifiers(), "uniform") && Type.isSampler(declaration.type())) {
					lowerSamplers(tree, declaration, plan, drawSlots, used);
				}
			}

			var functions = lowerSamplerParameters(tree, used);
			if (used.isEmpty()) {
				return;
			}
			rejectSamplerSelections(tree, used);
			lowerSamplerArguments(tree, functions);
			CompatibilityTransformer.removeUnreachableFunctions(tree);
			for (var type : used) {
				// SPIRV-Cross marks a whole image variable as depth when used for comparison.
				// Keep shadow and color arrays distinct while aliasing the same descriptor binding.
				// Otherwise, there will be a lot of macOS corruption.
				boolean hasStatic = staticTypes.contains(type);
				var typeDraws = drawSlots.getOrDefault(type, List.of());
				lowerAccesses(tree, type, hasStatic, !typeDraws.isEmpty());
				if (hasStatic) {
					String textureType = type.glsl.replace("sampler", "texture").replace("Shadow", "");
					tree.put(Place.DECLARATIONS,
						"layout(set = " + VulkanHeapLayout.DESCRIPTOR_SET + ", binding = " + VulkanHeapLayout.IMAGES_BINDING
							+ ") uniform " + textureType + " " + type.uniformName() + "["
							+ plan.vulkanHeap().images() + "];");
					heapStages.computeIfAbsent(type, ignored -> EnumSet.noneOf(PatchShaderType.class)).add(stage);
				}
				if (!typeDraws.isEmpty()) {
					tree.put(Place.DECLARATIONS,
						"layout(set = " + SamplerHeapLayout.DRAW_DESCRIPTOR_SET + ", binding = " + type.binding() + ") uniform " + type.glsl + " " + type.drawUniformName() + "[" + typeDraws.size() + "];");
					drawStages.computeIfAbsent(type, ignored -> EnumSet.noneOf(PatchShaderType.class)).add(stage);
				}
			}
			if (used.stream().anyMatch(type -> staticTypes.contains(type) && !type.glsl.endsWith("Shadow"))) {
				tree.put(Place.DECLARATIONS,
					"layout(set = " + VulkanHeapLayout.DESCRIPTOR_SET + ", binding = " + VulkanHeapLayout.SAMPLERS_BINDING + ") uniform sampler iris_heapSamplers[" + plan.vulkanHeap().samplers() + "];");
			}
			if (used.stream().anyMatch(type -> staticTypes.contains(type) && type.glsl.endsWith("Shadow"))) {
				tree.put(Place.DECLARATIONS,
					"layout(set = " + VulkanHeapLayout.DESCRIPTOR_SET + ", binding = " + VulkanHeapLayout.SAMPLERS_BINDING + ") uniform samplerShadow iris_heapShadowSamplers[" + plan.vulkanHeap().samplers() + "];");
			}
		});

		List<ShaderResourceLayout.Descriptor> descriptors = new ArrayList<>();

		for (var descriptor : resources.descriptors()) {
			if (descriptor.kind() != ShaderResourceLayout.Kind.SAMPLER) {
				descriptors.add(descriptor);
			}
		}

		heapStages.forEach((type, stages) -> descriptors.add(
			new ShaderResourceLayout.Descriptor(type.uniformName(), ShaderResourceLayout.Kind.SAMPLER, type.name(),
				plan.vulkanHeap().images(), SamplerHeapLayout.DESCRIPTOR_SET, VulkanHeapLayout.IMAGES_BINDING, null, stages)));

		drawStages.forEach((type, stages) -> descriptors.add(new ShaderResourceLayout.Descriptor(type.drawUniformName(),
			ShaderResourceLayout.Kind.SAMPLER, type.name(), drawSlots.get(type).size(),
			SamplerHeapLayout.DRAW_DESCRIPTOR_SET, type.binding(), null, stages)));

		return new ShaderResourceLayout(resources.uniformBufferSize(), resources.uniforms(), descriptors, resources.pushUniforms());
	}

	private static SamplerHeapLayout.Type heapType(Node specifier) {
		try {
			return SamplerHeapLayout.Type.valueOf(specifier.text().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException exception) {
			throw new IllegalArgumentException("unsupported sampler heap type: " + specifier, exception);
		}
	}

	/** turns the samplers of a declaration into constants that say where they lie in the heap, and their uses into accesses of the heap */
	private static void lowerSamplers(Shader tree, Node declaration, SamplerBindingPlan plan,
		Map<SamplerHeapLayout.Type, List<SamplerHeapLayout.Slot>> drawSlots, Set<SamplerHeapLayout.Type> used) {
		var type = heapType(declaration.type());

		for (Node variable : declaration.children(Kind.VARIABLE)) {
			String name = variable.text();
			var dimensions = Glsl.dimensions(tree, variable, declaration.type());
			int count = Glsl.count(dimensions);
			var slots = plan.require(name, type, count);
			String record;
			String constant;
			if (dimensions.isEmpty()) {
				var slot = slots.getFirst();
				boolean draw = plan.heap().isDraw(slot);
				int image = draw ? drawSlots.get(type).indexOf(slot) : plan.descriptor(slot).image();
				constant = "const uint " + name + " = " + image + "u;";
				record = "uvec2(" + name + "," + (draw ? OWN_SAMPLER : plan.descriptor(slot).sampler()) + "u)";
			} else {
				String records = slots.stream().map(slot -> plan.heap().isDraw(slot)
					? "uvec2(" + drawSlots.get(slot.type()).indexOf(slot) + "u," + OWN_SAMPLER + "u)"
					: plan.descriptor(slot).expression()).collect(Collectors.joining(","));
				constant = "const uvec2 " + name + "[" + count + "] = uvec2[" + count + "](" + records + ");";
				record = name;
			}
			declaration.before(Parser.declaration(constant));

			for (Node reference : Glsl.references(tree, name)) {
				Node access = reference;
				String element = "0u";
				boolean wholeArray = !dimensions.isEmpty() && access.parent().kind != Kind.INDEX;
				if (wholeArray && dimensions.size() != 1) {
					throw new IllegalArgumentException("multidimensional sampler array arguments are not supported: " + name);
				}
				if (!wholeArray) {
					for (int dimension : dimensions) {
						Node array = access.parent();
						if (array.kind != Kind.INDEX || array.first() != access) {
							throw new IllegalArgumentException("sampler arrays must be fully indexed: " + name);
						}
						element = "(" + element + " * " + dimension + "u + uint(" + array.last() + "))";
						access = array;
					}
				}
				String indexed = !wholeArray && !dimensions.isEmpty() ? record + "[" + element + "]" : record;
				access.replace(Parser.expression(type.uniformName() + "[" + indexed + "]"));
				used.add(type);
			}
		}

		declaration.remove();
	}

	/** gives every access of a heap the image and the sampler that its record names */
	private static void lowerAccesses(Shader tree, SamplerHeapLayout.Type type, boolean hasStatic, boolean hasDraws) {
		var uses = tree.named(type.uniformName(), Kind.NAME);
		uses.sort(Comparator.comparingInt(VulkanShaderPatcher::depth).reversed());
		for (Node use : uses) {
			Node access = use.parent();
			if (access.kind != Kind.INDEX) {
				continue;
			}
			var literal = constantSamplerRecord(access.last(), tree);
			boolean constant = literal != null;
			String record = constant ? null : "(" + access.last() + ")";
			String imageIndex = constant ? literal.image() : record + ".x";
			String samplerIndex = constant ? literal.sampler() : record + ".y";
			if (!hasStatic || constant && literal.draw()) {
				access.replace(Parser.expression(type.drawUniformName() + "[" + imageIndex + "]"));
				continue;
			}
			String combined = type.glsl + "(" + type.uniformName() + "[" + imageIndex + "], "
				+ (type.glsl.endsWith("Shadow") ? "iris_heapShadowSamplers" : "iris_heapSamplers") + "[" + samplerIndex + "])";
			if (!hasDraws || constant) {
				access.replace(Parser.expression(combined));
				continue;
			}
			Node call = access;
			while (call != null && call.kind != Kind.CALL && call.kind != Kind.MAKE) {
				call = call.parent();
			}
			if (call == null || call.kind != Kind.CALL || heapAccess(call.first(), Set.of(type.uniformName())) == null) {
				throw new IllegalArgumentException("sampler must be used directly by a texture operation");
			}
			String arguments = call.children().stream().skip(1).map(argument -> "," + argument).collect(Collectors.joining());
			String function = call.text();
			call.replace(Parser.expression(record + ".y == " + OWN_SAMPLER + "u ? " + function + "("
				+ type.drawUniformName() + "[" + record + ".x]" + arguments + ") : " + function + "(" + combined + arguments + ")"));
		}
	}

	private record ConstantSamplerRecord(String image, String sampler, boolean draw) {
	}

	private static ConstantSamplerRecord constantSamplerRecord(Node expression, Shader tree) {
		Node make = expression.bare();
		if (make.kind != Kind.MAKE || make.size() != 3 || !make.first().is(Kind.TYPE, "uvec2") || !make.first().isEmpty()) {
			return null;
		}
		var indices = new long[2];
		for (int i = 0; i < indices.length; i++) {
			Node component = make.get(i + 1).bare();
			if (Literal.isInteger(component)) {
				indices[i] = Literal.integer(component);
			} else {
				try {
					indices[i] = Glsl.integer(component, tree);
				} catch (IllegalArgumentException | ArithmeticException exception) {
					return null;
				}
			}
			if (indices[i] < 0 || indices[i] > OWN_SAMPLER) {
				return null;
			}
		}
		return new ConstantSamplerRecord(make.get(1).toString(), make.get(2).toString(), indices[1] == OWN_SAMPLER);
	}

	private static int depth(Node node) {
		int depth = 0;
		while ((node = node.parent()) != null) {
			depth++;
		}
		return depth;
	}

	private record SamplerFunction(String name, String lowered, Map<Integer, SamplerHeapLayout.Type> parameters, int count) {
	}

	private static List<SamplerFunction> lowerSamplerParameters(Shader tree, Set<SamplerHeapLayout.Type> used) {
		List<SamplerFunction> functions = new ArrayList<>();
		for (Node prototype : tree.all(Kind.PROTOTYPE)) {
			var lowered = new TreeMap<Integer, SamplerHeapLayout.Type>();
			var parameters = prototype.children(Kind.PARAMETER);
			for (int i = 0; i < parameters.size(); i++) {
				Node parameter = parameters.get(i);
				if (!Type.isSampler(parameter.type())) {
					continue;
				}
				var type = heapType(parameter.type());
				lowered.put(i, type);
				used.add(type);
				Node function = prototype.up(Kind.FUNCTION);
				if (function != null && parameter.text() != null) {
					for (Node reference : tree.named(parameter.text(), Kind.NAME)) {
						if (reference.up(Kind.FUNCTION) != function || Glsl.isShadowed(reference, parameter.text(), parameter)) {
							continue;
						}
						Node access = reference;
						while (access.parent().kind == Kind.INDEX && access.parent().first() == access) {
							access = access.parent();
						}
						access.replace(Parser.expression(type.uniformName() + "[" + access + "]"));
					}
				}
				parameter.type().replace(Node.of(Kind.TYPE, "uvec2"));
			}
			if (!lowered.isEmpty()) {
				String name = "iris_heapFunction_" + prototype.text() + lowered.entrySet().stream()
					.map(entry -> "_" + entry.getKey() + "_" + entry.getValue().name()).collect(Collectors.joining());
				functions.add(new SamplerFunction(prototype.text(), name, lowered, parameters.size()));
				prototype.setText(name);
			}
		}
		return functions;
	}

	private static void lowerSamplerArguments(Shader tree, List<SamplerFunction> functions) {
		for (var function : functions) {
			for (Node call : tree.named(function.name(), Kind.CALL)) {
				if (call.size() != function.count() || !function.parameters().entrySet().stream()
					.allMatch(entry -> heapAccess(call.get(entry.getKey()), Set.of(entry.getValue().uniformName())) != null)) {
					continue;
				}
				function.parameters().forEach((index, type) -> {
					Node argument = call.get(index);
					argument.replace(heapAccess(argument, Set.of(type.uniformName())).last().copy());
				});
				call.setText(function.lowered());
			}
		}
	}

	private static void rejectSamplerSelections(Shader tree, Set<SamplerHeapLayout.Type> used) {
		var heaps = new HashSet<String>();
		used.forEach(type -> heaps.add(type.uniformName()));
		for (Node choice : tree.all(Kind.CHOICE)) {
			if (heapAccess(choice.get(1), heaps) != null || heapAccess(choice.get(2), heaps) != null) {
				throw new IllegalArgumentException("conditional expressions cannot select opaque sampler values");
			}
		}
	}

	private static Node heapAccess(Node expression, Set<String> heaps) {
		Node access = expression == null ? null : expression.bare();
		return access != null && access.kind == Kind.INDEX && access.first().kind == Kind.NAME && heaps.contains(access.first().text()) ? access : null;
	}
}
