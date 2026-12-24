// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform;

import honeydusk.packs.glsl.Kind;
import honeydusk.packs.glsl.Literal;
import honeydusk.packs.glsl.Node;
import honeydusk.packs.glsl.Shader;
import honeydusk.packs.glsl.Type;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class Glsl {
	public static String uniqueName(Collection<Shader> trees, String prefix) {
		for (int suffix = 0; ; suffix++) {
			String name = suffix == 0 ? prefix : prefix + (suffix - 1);
			if (trees.stream().filter(Objects::nonNull).noneMatch(tree -> tree.has(name))) {
				return name;
			}
		}
	}

	/** true when qualifiers, null for none, have a word among them */
	public static boolean has(Node qualifiers, String word) {
		return word(qualifiers, word) != null;
	}

	public static Node word(Node qualifiers, String word) {
		for (Node part = qualifiers == null ? null : qualifiers.first(); part != null; part = part.next()) {
			if (part.is(Kind.QUALIFIER, word)) {
				return part;
			}
		}
		return null;
	}

	/** true for qualifiers that say where a variable lives and who may touch it */
	public static boolean isStorage(Node part) {
		return part.kind == Kind.QUALIFIER && switch (part.text()) {
			case "highp", "mediump", "lowp", "precise", "invariant", "smooth", "flat", "noperspective" -> false;
			default -> true;
		};
	}

	public static boolean hasStorage(Node qualifiers) {
		for (Node part = qualifiers == null ? null : qualifiers.first(); part != null; part = part.next()) {
			if (isStorage(part)) {
				return true;
			}
		}
		return false;
	}

	/** leaves only the precision */
	public static void keepPrecision(Node qualifiers) {
		for (Node part : qualifiers.children()) {
			if (part.kind == Kind.LAYOUT || !Set.of("highp", "mediump", "lowp", "precise").contains(part.text())) {
				part.remove();
			}
		}
	}

	public static Node layout(Node qualifiers, String name) {
		if (qualifiers == null) {
			return null;
		}
		for (Node layout : qualifiers.children(Kind.LAYOUT)) {
			for (Node id = layout.first(); id != null; id = id.next()) {
				if (id.text().equals(name)) {
					return id;
				}
			}
		}
		return null;
	}

	public static void removeLayout(Node qualifiers, String... names) {
		Set<String> removed = Set.of(names);
		for (Node layout : qualifiers.children(Kind.LAYOUT)) {
			for (Node id : layout.children()) {
				if (removed.contains(id.text())) {
					id.remove();
				}
			}
			if (layout.isEmpty()) {
				layout.remove();
			}
		}
	}

	public static void setLayout(Node qualifiers, String name, int value) {
		removeLayout(qualifiers, name);
		addLayout(qualifiers, Node.of(Kind.LAYOUT_ID, name, Node.literal(String.valueOf(value))));
	}

	public static void addLayout(Node qualifiers, Node id) {
		Node layout = qualifiers.child(Kind.LAYOUT);
		if (layout == null) {
			qualifiers.addFirst(Node.of(Kind.LAYOUT, id));
		} else {
			layout.add(id);
		}
	}

	public static int integer(Node expression, Shader tree) {
		return integer(expression, tree, new HashSet<>());
	}

	private static int integer(Node expression, Shader tree, Set<String> visiting) {
		switch (expression.kind) {
			case LITERAL -> {
				if (Literal.isInteger(expression)) {
					return Math.toIntExact(Literal.integer(expression));
				}
			}
			case NAME -> {
				String name = expression.text();
				if (!visiting.add(name)) {
					throw new IllegalArgumentException("cyclic layout constant: " + name);
				}
				try {
					for (Node variable : tree.named(name, Kind.VARIABLE)) {
						if (has(variable.parent().qualifiers(), "const") && variable.value() != null && variable.value().kind != Kind.LIST) {
							return integer(variable.value(), tree, visiting);
						}
					}
				} finally {
					visiting.remove(name);
				}
			}
			case GROUP -> {
				return integer(expression.first(), tree, visiting);
			}
			case PREFIX -> {
				int value = integer(expression.first(), tree, visiting);
				return switch (expression.text()) {
					case "+" -> value;
					case "-" -> Math.negateExact(value);
					case "~" -> ~value;
					default -> throw new IllegalArgumentException("unsupported unary layout constant");
				};
			}
			case BINARY -> {
				int left = integer(expression.first(), tree, visiting);
				int right = integer(expression.last(), tree, visiting);
				return switch (expression.text()) {
					case "+" -> Math.addExact(left, right);
					case "-" -> Math.subtractExact(left, right);
					case "*" -> Math.multiplyExact(left, right);
					case "/" -> left / right;
					case "%" -> left % right;
					case "<<" -> left << right;
					case ">>" -> left >> right;
					case "&" -> left & right;
					case "|" -> left | right;
					case "^" -> left ^ right;
					default -> throw new IllegalArgumentException("unsupported layout constant: " + expression.text());
				};
			}
			default -> {
			}
		}
		throw new IllegalArgumentException("expected an integer layout constant, got " + expression);
	}

	/** the sizes of the arrays of the given nodes, null for none */
	public static List<Integer> dimensions(Shader tree, Node... holders) {
		List<Integer> dimensions = new ArrayList<>();
		for (Node holder : holders) {
			for (Node array : holder == null ? List.<Node>of() : holder.children(Kind.ARRAY)) {
				if (array.isEmpty()) {
					throw new IllegalArgumentException("the array needs a size: " + holder);
				}
				int size = integer(array.first(), tree);
				if (size <= 0) {
					throw new IllegalArgumentException("array size must be positive");
				}
				dimensions.add(size);
			}
		}
		return dimensions;
	}

	public static int count(List<Integer> dimensions) {
		return dimensions.stream().reduce(1, Math::multiplyExact);
	}

	public static Std140Type uniformType(Node specifier, Node variable, Shader tree) {
		Type type = Type.of(specifier);
		if (type == null || type.bits() == 8 || type.bits() == 16 || type.bits() == 64 && type.scalar() != Type.Scalar.FLOAT) {
			throw new IllegalArgumentException("unsupported uniform scalar width: " + specifier);
		}
		return new Std140Type(type.name(), Math.max(4, type.bits() / 8), type.columns(), type.rows(), dimensions(tree, variable, specifier));
	}

	public static boolean isShadowed(Node reference, String name) {
		return isShadowed(reference, name, null);
	}

	/** true when a name means a parameter other than the given one or a local variable at the place of a reference */
	public static boolean isShadowed(Node reference, String name, Node parameter) {
		Node function = reference.up(Kind.FUNCTION);
		if (function == null) {
			return false;
		}

		for (Node declaration : reference.shader().named(name)) {
			boolean variable = declaration.kind == Kind.VARIABLE;
			if (declaration == parameter || !variable && declaration.kind != Kind.PARAMETER || declaration.up(Kind.FUNCTION) != function) {
				continue;
			}
			if (!variable) {
				return true;
			}
			if (declaration == reference.up(Kind.VARIABLE)) {
				continue;
			}

			Node scope = declaration;
			while (scope.kind != Kind.BLOCK && scope.kind != Kind.FOR && scope.kind != Kind.WHILE && scope.kind != Kind.DO) {
				scope = scope.parent();
			}
			if (!reference.isIn(scope)) {
				continue;
			}

			if (scope.kind == Kind.BLOCK) {
				Node declaredAt = childOf(scope, declaration);
				Node referencedAt = childOf(scope, reference);
				Node reader = reference.up(Kind.VARIABLE);
				if (declaredAt == referencedAt) {
					if (reader != null && reader.parent() == declaration.parent() && declaration.index() > reader.index()) {
						continue;
					}
				} else if (declaredAt.index() > referencedAt.index()) {
					continue;
				}
			}
			return true;
		}
		return false;
	}

	private static Node childOf(Node parent, Node node) {
		while (node.parent() != parent) {
			node = node.parent();
		}
		return node;
	}

	/** every value read or written by a name, without those that mean something local */
	public static List<Node> references(Shader tree, String name) {
		var references = tree.named(name, Kind.NAME);
		references.removeIf(reference -> isShadowed(reference, name));
		return references;
	}

	/** takes a declaration away with the last of its variables */
	public static void removeVariable(Node variable) {
		Node declaration = variable.parent();
		variable.remove();
		if (declaration.child(Kind.VARIABLE) == null) {
			declaration.remove();
		}
	}
}
