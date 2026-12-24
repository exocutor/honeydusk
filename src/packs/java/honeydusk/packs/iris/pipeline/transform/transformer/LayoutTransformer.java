// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform.transformer;

import honeydusk.packs.glsl.Kind;
import honeydusk.packs.glsl.Node;
import honeydusk.packs.glsl.Place;
import honeydusk.packs.glsl.Shader;
import honeydusk.packs.glsl.Type;
import honeydusk.packs.iris.pipeline.transform.Glsl;
import honeydusk.packs.iris.pipeline.transform.PatchShaderType;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public class LayoutTransformer {
	private static final List<PatchShaderType> PIPELINE = List.of(PatchShaderType.VERTEX, PatchShaderType.TESS_CONTROL,
		PatchShaderType.TESS_EVAL, PatchShaderType.GEOMETRY, PatchShaderType.FRAGMENT);

	public static void transformGrouped(Map<PatchShaderType, Shader> trees, boolean vulkan) {
		if (!vulkan) {
			var vertex = trees.get(PatchShaderType.VERTEX);
			if (vertex != null) {
				assign(List.of(), collect(vertex, PatchShaderType.VERTEX, "in", Set.of()), false);
			}
			var fragment = trees.get(PatchShaderType.FRAGMENT);
			if (fragment != null) {
				assign(collect(fragment, PatchShaderType.FRAGMENT, "out", Set.of()), List.of(), false);
			}
			return;
		}

		Set<String> memberBlocks = new HashSet<>();

		for (var tree : trees.values()) {
			for (Node block : tree.children(Kind.INTERFACE)) {
				if (block.children(Kind.MEMBERS).stream().anyMatch(members -> Glsl.layout(members.qualifiers(), "location") != null)) {
					memberBlocks.add(block.text());
				}
			}
		}

		flattenStructures(trees);

		List<Variable> previous = List.of();

		for (PatchShaderType stage : PIPELINE) {
			Shader tree = trees.get(stage);

			if (tree == null) {
				continue;
			}

			List<Variable> inputs = collect(tree, stage, "in", memberBlocks);
			assign(previous, inputs, true);
			previous = collect(tree, stage, "out", memberBlocks);
		}

		assign(previous, List.of(), true);
	}

	private static void flattenStructures(Map<PatchShaderType, Shader> trees) {
		if (trees.containsKey(PatchShaderType.TESS_CONTROL)) {
			return;
		}

		Set<String> blocked = new HashSet<>();
		for (var tree : trees.values()) {
			for (Node declaration : tree.children(Kind.VARIABLES)) {
				Node qualifiers = declaration.qualifiers();
				if (!Glsl.has(qualifiers, "in") && !Glsl.has(qualifiers, "out")) {
					continue;
				}
				var variables = declaration.children(Kind.VARIABLE);
				boolean whole = variables.size() == 1 && Glsl.layout(qualifiers, "location") == null && declaration.type().child(Kind.ARRAY) == null;
				for (Node variable : variables) {
					if (!whole || variable.child(Kind.ARRAY) != null) {
						blocked.add(variable.text());
					}
				}
			}
		}

		Map<String, String> names = new HashMap<>();
		trees.forEach((stage, tree) -> {
			StringBuilder inputs = new StringBuilder();
			StringBuilder outputs = new StringBuilder();
			for (Node declaration : tree.children(Kind.VARIABLES)) {
				if (declaration.children(Kind.VARIABLE).size() != 1) {
					continue;
				}
				Node qualifiers = declaration.qualifiers();
				boolean input = Glsl.has(qualifiers, "in");
				boolean output = Glsl.has(qualifiers, "out");
				String name = declaration.child(Kind.VARIABLE).text();
				if (!input && !output || input && stage == PatchShaderType.VERTEX || output && stage == PatchShaderType.FRAGMENT || blocked.contains(name)) {
					continue;
				}
				var leaves = new ArrayList<Leaf>();
				if (structure(declaration.type(), tree) == null || !leaves(declaration.type(), "", tree, leaves)) {
					continue;
				}
				for (var leaf : leaves) {
					String key = name + leaf.path;
					String varying = names.computeIfAbsent(key, ignored -> varyingName(trees, names));
					tree.put(Place.FUNCTIONS, qualifiers + " " + leaf.type + " " + varying + ";");
					(input ? inputs : outputs).append(input ? key + "=" + varying : varying + "=" + key).append(';');
				}
				qualifiers.remove();
			}
			if (inputs.isEmpty() && outputs.isEmpty()) {
				return;
			}
			String main = "iris_varying_main";
			while (tree.has(main)) {
				main += "_";
			}
			tree.rename("main", main);
			if (stage == PatchShaderType.GEOMETRY && !outputs.isEmpty()) {
				for (String function : List.of("EmitVertex", "EmitStreamVertex")) {
					var calls = tree.named(function, Kind.CALL);
					if (calls.isEmpty()) {
						continue;
					}
					String wrapper = "iris_varying_" + function;
					calls.forEach(call -> call.setText(wrapper));
					tree.put(Place.TOP, "void " + wrapper + (function.equals("EmitVertex") ? "(){" + outputs + "EmitVertex();}"
						: "(int stream){" + outputs + "EmitStreamVertex(stream);}"));
				}
			}
			tree.put(Place.END, "void main(){" + inputs + main + "();" + outputs + "}");
		});
	}

	private static String varyingName(Map<PatchShaderType, Shader> trees, Map<String, String> names) {
		String candidate = "iris_varying_" + names.size();
		while (names.containsValue(candidate) || has(trees, candidate)) {
			candidate += "_";
		}
		return candidate;
	}

	private static boolean has(Map<PatchShaderType, Shader> trees, String name) {
		return trees.values().stream().anyMatch(tree -> tree.has(name));
	}

	private static Node structure(Node type, Shader tree) {
		return switch (type.kind) {
			case STRUCT -> type;
			case TYPE_NAME -> tree.struct(type.text());
			default -> null;
		};
	}

	private static boolean leaves(Node type, String path, Shader tree, List<Leaf> leaves) {
		if (type.child(Kind.ARRAY) != null) {
			return false;
		}
		if (Type.of(type) != null) {
			leaves.add(new Leaf(path, type.toString()));
			return true;
		}
		Node struct = structure(type, tree);
		if (struct == null) {
			return false;
		}
		for (Node members : struct.children(Kind.MEMBERS)) {
			for (Node member : members.children(Kind.MEMBER)) {
				if (!member.isEmpty() || !leaves(members.type(), path + "." + member.text(), tree, leaves)) {
					return false;
				}
			}
		}
		return true;
	}

	public record Leaf(String path, String type) {
	}

	private static List<Variable> collect(Shader tree, PatchShaderType stage, String direction, Set<String> memberBlocks) {
		List<Variable> variables = new ArrayList<>();
		for (Node declaration : tree.children()) {
			Node qualifiers = declaration.qualifiers();
			if (!Glsl.has(qualifiers, direction)) {
				continue;
			}

			if (declaration.kind == Kind.VARIABLES) {
				Integer explicit = location(qualifiers, tree);
				int nextLocation = explicit == null ? 0 : explicit;

				for (Node member : declaration.children(Kind.VARIABLE)) {
					if (member.text().startsWith("gl_")) {
						continue;
					}

					int size = locations(declaration.type(), member, tree, perVertex(stage, direction, qualifiers));
					Node splitQualifiers = qualifiers.copy();
					declaration.before(Node.of(Kind.VARIABLES, splitQualifiers, declaration.type().copy(), member.remove()));

					if (explicit != null) {
						Glsl.setLayout(splitQualifiers, "location", nextLocation);
					}

					variables.add(new Variable(member.text(), splitQualifiers, size, declaration.type(), null));
					nextLocation = Math.addExact(nextLocation, size);
				}

				if (declaration.child(Kind.VARIABLE) == null) {
					declaration.remove();
				}
			} else if (declaration.kind == Kind.INTERFACE && !declaration.text().startsWith("gl_")) {
				if (memberBlocks.contains(declaration.text())) {
					collectBlock(declaration, stage, direction, tree, variables);
					continue;
				}

				int size = arrayLocations(blockLocations(declaration, tree), tree, perVertex(stage, direction, qualifiers),
					declaration.child(Kind.INSTANCE));
				variables.add(new Variable(declaration.text(), qualifiers, size, null, null));
			}
		}
		return variables;
	}

	private static void collectBlock(Node block, PatchShaderType stage, String direction, Shader tree, List<Variable> variables) {
		Node qualifiers = block.qualifiers();

		if (arrayLocations(1, tree, perVertex(stage, direction, qualifiers), block.child(Kind.INSTANCE)) != 1) {
			throw new IllegalArgumentException("member locations cannot be used on interface block arrays");
		}

		Integer nextLocation = location(qualifiers, tree);

		for (Node members : block.children(Kind.MEMBERS)) {
			Integer explicit = location(members.qualifiers(), tree);

			if (explicit != null) {
				nextLocation = explicit;
			}

			for (Node member : members.children(Kind.MEMBER)) {
				int size = locations(members.type(), member, tree, false);
				Node splitQualifiers = members.qualifiers() == null ? Node.of(Kind.QUALIFIERS) : members.qualifiers().copy();
				members.before(Node.of(Kind.MEMBERS, splitQualifiers, members.type().copy(), member.remove()));

				if (nextLocation != null) {
					Glsl.setLayout(splitQualifiers, "location", nextLocation);
					nextLocation = Math.addExact(nextLocation, size);
				}

				variables.add(new Variable(block.text() + "." + member.text(), splitQualifiers, size, members.type(), block.text()));
			}

			members.remove();
		}

		Glsl.removeLayout(qualifiers, "location");
	}

	private static boolean perVertex(PatchShaderType stage, String direction, Node qualifiers) {
		if (Glsl.has(qualifiers, "patch")) {
			return false;
		}

		return direction.equals("in") ? stage == PatchShaderType.TESS_CONTROL || stage == PatchShaderType.TESS_EVAL || stage == PatchShaderType.GEOMETRY
			: stage == PatchShaderType.TESS_CONTROL;
	}

	private static int locations(Node specifier, Node name, Shader tree, boolean perVertex) {
		Type type = Type.of(specifier);
		int size;

		if (type != null) {
			size = type.columns() * ((Math.max(32, type.bits()) * type.rows() + 127) / 128);
		} else {
			Node struct = structure(specifier, tree);
			if (struct == null) {
				throw new IllegalArgumentException(
					(specifier.kind == Kind.TYPE_NAME ? "missing interface struct: " : "unsupported stage interface type: ") + specifier);
			}
			size = blockLocations(struct, tree);
		}

		return arrayLocations(size, tree, perVertex, name, specifier);
	}

	private static int arrayLocations(int size, Shader tree, boolean skipOuter, Node... holders) {
		for (Node holder : holders) {
			for (Node array : holder == null ? List.<Node>of() : holder.children(Kind.ARRAY)) {
				if (skipOuter) {
					skipOuter = false;
					continue;
				}

				int length = array.isEmpty() ? 0 : Glsl.integer(array.first(), tree);

				if (length <= 0) {
					throw new IllegalArgumentException("invalid interface array size");
				}

				size = Math.multiplyExact(size, length);
			}
		}

		return size;
	}

	private static int blockLocations(Node body, Shader tree) {
		int size = 0;

		for (Node members : body.children(Kind.MEMBERS)) {
			if (Glsl.layout(members.qualifiers(), "location") != null) {
				throw new IllegalArgumentException("explicit interface block member locations need separate allocation");
			}

			for (Node member : members.children(Kind.MEMBER)) {
				size = Math.addExact(size, locations(members.type(), member, tree, false));
			}
		}

		return size;
	}

	private static Integer location(Node qualifiers, Shader tree) {
		Node part = Glsl.layout(qualifiers, "location");

		return part == null ? null : Glsl.integer(part.value(), tree);
	}

	private static void assign(List<Variable> outputs, List<Variable> inputs, boolean packComponents) {
		Map<String, List<Variable>> groups = new TreeMap<>();
		Map<String, BitSet> occupiedOutputs = new HashMap<>();
		Map<String, BitSet> occupiedInputs = new HashMap<>();

		for (var side : List.of(outputs, inputs)) {
			Map<String, BitSet> occupied = side == outputs ? occupiedOutputs : occupiedInputs;

			for (Variable variable : side) {
				groups.computeIfAbsent(variable.namespace() + ":" + variable.name, ignored -> new ArrayList<>()).add(variable);

				if (variable.location != null) {
					reserve(occupied, variable, variable.location);
				}
			}
		}

		for (var group : groups.values()) {
			Integer explicit = null;

			for (Variable variable : group) {
				if (variable.location == null) {
					continue;
				}

				if (explicit != null && !explicit.equals(variable.location)) {
					throw new IllegalArgumentException("conflicting stage locations: " + variable.name);
				}

				explicit = variable.location;
			}

			if (explicit != null) {
				int component = group.stream().filter(variable -> variable.location != null).findFirst().orElseThrow().component;
				if (group.stream().anyMatch(variable -> variable.location != null && variable.component != component)) {
					throw new IllegalArgumentException("conflicting stage components: " + group.getFirst().name);
				}
				assignGroup(group, outputs, occupiedOutputs, occupiedInputs, explicit, component, false);
			}
		}

		for (var group : groups.values()) {
			if (group.getFirst().location != null) {
				continue;
			}

			boolean packed = packComponents && !outputs.isEmpty() && !inputs.isEmpty()
				&& group.stream().allMatch(variable -> variable.packable);
			int position = 0;
			while (!fits(group, outputs, inputs, occupiedOutputs, occupiedInputs, position / 4, packed ? position % 4 : 0, packed)) {
				position += packed ? 1 : 4;
			}
			assignGroup(group, outputs, occupiedOutputs, occupiedInputs, position / 4, packed ? position % 4 : 0, packed);
		}
	}

	private static boolean fits(List<Variable> group, List<Variable> outputs, List<Variable> inputs, Map<String, BitSet> out, Map<String, BitSet> in,
		int location, int component, boolean packed) {
		for (var variable : group) {
			if (packed && (component + variable.components > 4 || component % variable.alignment != 0)) return false;
			var occupied = (outputs.contains(variable) ? out : in).computeIfAbsent(variable.namespace(), ignored -> new BitSet());
			for (int i = 0; i < variable.size; i++) {
				int start = Math.addExact(Math.multiplyExact(Math.addExact(location, i), 4), component);
				int end = Math.addExact(start, packed || Glsl.layout(variable.qualifiers, "component") != null ? variable.components : 4);
				int used = occupied.nextSetBit(start);

				if (used >= 0 && used < end) {
					return false;
				}
			}
			if (packed) {
				for (var other : outputs.contains(variable) ? outputs : inputs) {
					if (other.location != null && other.namespace().equals(variable.namespace()) && other.location < location + variable.size && location < other.location + other.size && !other.packing.equals(variable.packing)) return false;
				}
			}
		}

		return true;
	}

	private static void assignGroup(List<Variable> group, List<Variable> outputs, Map<String, BitSet> out, Map<String, BitSet> in,
		int location, int component, boolean packed) {
		for (var variable : group) {
			if (variable.location != null) {
				continue;
			}

			variable.component = component;
			reserve(outputs.contains(variable) ? out : in, variable, location);
			Glsl.setLayout(variable.qualifiers, "location", location);
			if (packed || component != 0) {
				Glsl.setLayout(variable.qualifiers, "component", component);
			}
			variable.location = location;
		}
	}

	private static void reserve(Map<String, BitSet> map, Variable variable, int location) {
		if (location < 0 || location > 65535) {
			throw new IllegalArgumentException("invalid interface location: " + location);
		}

		var occupied = map.computeIfAbsent(variable.namespace(), ignored -> new BitSet());

		for (int i = 0; i < variable.size; i++) {
			int start = Math.addExact(Math.multiplyExact(Math.addExact(location, i), 4), variable.component);
			int end = Math.addExact(start, variable.components);
			int used = occupied.nextSetBit(start);

			if (used >= 0 && used < end) {
				throw new IllegalArgumentException("overlapping interface locations: " + variable.name);
			}

			occupied.set(start, end);
		}
	}

	public static class Variable {
		private final String name;
		private final Node qualifiers;
		private final int size;
		private int component;
		private final int components;
		private final boolean packable;
		private final int alignment;
		private final String packing;
		private Integer location;

		private Variable(String name, Node qualifiers, int size, Node specifier, String interfaceBlock) {
			this.name = name;
			this.qualifiers = qualifiers;
			this.size = size;
			this.location = location(qualifiers, qualifiers.shader());
			Node component = Glsl.layout(qualifiers, "component");
			this.component = component == null ? 0 : Glsl.integer(component.value(), qualifiers.shader());
			Type type = specifier == null ? null : Type.of(specifier);
			boolean vector = type != null && !type.isMatrix();
			int components = vector ? type.rows() * Math.max(32, type.bits()) / 32 : 4;
			this.components = component == null && components > 4 ? 4 : components;
			this.packable = vector && components <= 4 && size == 1;
			this.alignment = type != null && type.bits() == 64 ? 2 : 1;
			this.packing = interfaceBlock + ":" + (type != null ? type.scalar() + ":" + type.bits() + ":" + qualifiers.children().stream()
				.filter(part -> part.kind != Kind.LAYOUT && !Glsl.isStorage(part)).map(Node::toString).sorted().toList() : "aggregate");

			if (this.component < 0 || this.component + this.components > 4 || component != null && !vector) {
				throw new IllegalArgumentException("invalid interface component: " + name);
			}
		}

		private String namespace() {
			Node index = Glsl.layout(this.qualifiers, "index");

			return (Glsl.has(this.qualifiers, "patch") ? "patch:" : "vertex:") + (index == null ? 0 : Glsl.integer(index.value(), this.qualifiers.shader()));
		}
	}
}
