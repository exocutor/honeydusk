package honeydusk.packs.glsl;

/** writes a tree as code, adds the parentheses that an edited expression needs */
final class Printer {
	private final StringBuilder out = new StringBuilder();
	private final boolean lines;
	private int depth;

	/** @param lines true for a statement on every line, false for one long line */
	Printer(boolean lines) {
		this.lines = lines;
	}

	String print(Node node) {
		if (node instanceof Shader shader) {
			this.out.append("#version ").append(shader.version());
			if (shader.profile() != null) {
				this.out.append(' ').append(shader.profile());
			}
			this.out.append('\n');
			for (Node child = node.first(); child != null; child = child.next()) {
				this.write(child);
				this.line();
			}
		} else {
			this.write(node);
		}
		return this.out.toString();
	}

	private void line() {
		if (!this.lines) {
			this.out.append(' ');
			return;
		}
		this.out.append('\n');
		for (int i = 0; i < this.depth; i++) {
			this.out.append('\t');
		}
	}

	private void write(Node node) {
		var out = this.out;
		Node first = node.first();
		Node last = node.last();
		switch (node.kind) {
			case SHADER -> throw new IllegalStateException("a shader is not part of a tree");
			case DIRECTIVE -> {
				out.append(node.text());
				if (!this.lines) {
					out.append('\n');
				}
			}
			case EMPTY -> out.append(';');
			case FUNCTION -> {
				this.prototype(first);
				out.append(' ');
				this.write(last);
			}
			case PROTOTYPE -> {
				this.prototype(node);
				out.append(';');
			}
			case PARAMETER -> this.declared(node);
			case VARIABLES -> {
				this.variables(node);
				out.append(';');
			}
			case VARIABLE, MEMBER, INSTANCE -> {
				out.append(node.text());
				this.arrays(node);
				if (node.value() != null) {
					out.append(" = ");
					this.write(node.value(), 2);
				}
			}
			case INTERFACE -> {
				this.write(first);
				out.append(' ').append(node.text()).append(' ');
				this.members(node);
				if (last.kind == Kind.INSTANCE) {
					out.append(' ');
					this.write(last);
				}
				out.append(';');
			}
			case STRUCT -> {
				out.append("struct ");
				if (node.text() != null) {
					out.append(node.text()).append(' ');
				}
				this.members(node);
				this.arrays(node);
			}
			case MEMBERS -> {
				this.variables(node);
				out.append(';');
			}
			case DEFAULTS -> {
				this.write(first);
				if (last != first) {
					out.append(' ');
					this.list(first.next(), 0);
				}
				out.append(';');
			}
			case PRECISION -> {
				out.append("precision ").append(node.text()).append(' ');
				this.write(first);
				out.append(';');
			}
			case TYPE, TYPE_NAME -> {
				out.append(node.text());
				this.arrays(node);
			}
			case ARRAY -> {
				out.append('[');
				if (first != null) {
					this.write(first, 0);
				}
				out.append(']');
			}
			case QUALIFIERS -> {
				for (Node child = first; child != null; child = child.next()) {
					if (child != first) {
						out.append(' ');
					}
					this.write(child);
				}
			}
			case QUALIFIER -> {
				out.append(node.text());
				if (first != null) {
					this.arguments(first);
				}
			}
			case LAYOUT -> {
				out.append("layout");
				this.arguments(first);
			}
			case LAYOUT_ID -> {
				out.append(node.text());
				if (first != null) {
					out.append(" = ");
					this.write(first, 3);
				}
			}
			case NAME, LITERAL, ID -> out.append(node.text());
			case CALL -> {
				out.append(node.text());
				this.arguments(first);
			}
			case MAKE -> {
				this.write(first);
				this.arguments(first.next());
			}
			case LENGTH -> {
				this.write(first, 16);
				out.append(".length()");
			}
			case FIELD -> {
				this.write(first, 16);
				out.append('.').append(node.text());
			}
			case INDEX -> {
				this.write(first, 16);
				out.append('[');
				this.write(last, 0);
				out.append(']');
			}
			case PREFIX -> {
				out.append(node.text());
				if (first.kind == Kind.PREFIX && first.text().charAt(0) == node.text().charAt(0)) {
					out.append(' ');
				}
				this.write(first, 15);
			}
			case POSTFIX -> {
				this.write(first, 16);
				out.append(node.text());
			}
			case GROUP -> {
				out.append('(');
				this.write(first, 0);
				out.append(')');
			}
			case BINARY -> {
				int binding = Words.binding(node.text());
				this.write(first, binding);
				out.append(' ').append(node.text()).append(' ');
				this.write(last, binding + 1);
			}
			case ASSIGN -> {
				this.write(first, 15);
				out.append(' ').append(node.text()).append(' ');
				this.write(last, 2);
			}
			case CHOICE -> {
				this.write(first, 4);
				out.append(" ? ");
				this.write(first.next(), 0);
				out.append(" : ");
				this.write(last, 2);
			}
			case COMMA -> this.list(first, 2);
			case LIST -> {
				out.append('{');
				this.list(first, 2);
				out.append('}');
			}
			case BLOCK -> this.block(node);
			case EXPRESSION -> {
				this.write(first, 0);
				out.append(';');
			}
			case IF -> {
				this.head("if (", first);
				Node then = first.next();
				this.write(then);
				if (then != last) {
					if (then.kind == Kind.BLOCK) {
						out.append(' ');
					} else {
						this.line();
					}
					out.append("else ");
					this.write(last);
				}
			}
			case FOR -> {
				out.append("for (");
				this.write(first);
				for (Node part = first.next(); part != last; part = part.next()) {
					if (part.kind != Kind.EMPTY) {
						out.append(' ');
						this.condition(part);
					}
					out.append(part.next() == last ? ") " : ";");
				}
				this.write(last);
			}
			case WHILE -> {
				this.head("while (", first);
				this.write(last);
			}
			case DO -> {
				out.append("do ");
				this.write(first);
				out.append(" while (");
				this.write(last, 0);
				out.append(");");
			}
			case SWITCH -> {
				this.head("switch (", first);
				this.block(last);
			}
			case CASE -> {
				out.append("case ");
				this.write(first, 0);
				out.append(':');
			}
			case DEFAULT -> out.append("default:");
			case RETURN -> {
				out.append("return");
				if (first != null) {
					out.append(' ');
					this.write(first, 0);
				}
				out.append(';');
			}
			case JUMP -> out.append(node.text()).append(';');
			case MARKED -> {
				out.append("[[").append(node.text()).append("]] ");
				this.write(first);
			}
		}
	}

	/** an expression at a place that asks for a binding */
	private void write(Node node, int binding) {
		boolean open = Words.binding(node) < binding;
		if (open) {
			this.out.append('(');
		}
		this.write(node);
		if (open) {
			this.out.append(')');
		}
	}

	private void head(String word, Node condition) {
		this.out.append(word);
		this.condition(condition);
		this.out.append(") ");
	}

	private void condition(Node node) {
		if (node.kind == Kind.VARIABLES) {
			this.variables(node);
		} else {
			this.write(node, 0);
		}
	}

	private void block(Node node) {
		this.out.append('{');
		this.depth++;
		for (Node child = node.first(); child != null; child = child.next()) {
			this.line();
			this.write(child);
		}
		this.depth--;
		this.line();
		this.out.append('}');
	}

	private void members(Node holder) {
		this.out.append('{');
		this.depth++;
		for (Node child = holder.first(); child != null; child = child.next()) {
			if (child.kind == Kind.MEMBERS) {
				this.line();
				this.write(child);
			}
		}
		this.depth--;
		this.line();
		this.out.append('}');
	}

	/** qualifiers, type and the names behind it */
	private void variables(Node node) {
		Node child = node.first();
		if (child.kind == Kind.QUALIFIERS) {
			this.write(child);
			if (!child.isEmpty()) {
				this.out.append(' ');
			}
			child = child.next();
		}
		this.write(child);
		if (child.next() != null) {
			this.out.append(' ');
			this.list(child.next(), 0);
		}
	}

	private void prototype(Node node) {
		Node child = this.typed(node);
		this.out.append(' ').append(node.text());
		this.arguments(child);
	}

	private void declared(Node parameter) {
		this.typed(parameter);
		if (parameter.text() != null) {
			this.out.append(' ').append(parameter.text());
		}
		this.arrays(parameter);
	}

	/** qualifiers and type, gives what follows them */
	private Node typed(Node node) {
		Node child = node.first();
		if (child.kind == Kind.QUALIFIERS) {
			this.write(child);
			if (!child.isEmpty()) {
				this.out.append(' ');
			}
			child = child.next();
		}
		this.write(child);
		return child.next();
	}

	private void arguments(Node first) {
		this.out.append('(');
		this.list(first, 2);
		this.out.append(')');
	}

	/** a node and those behind it, with commas */
	private void list(Node first, int binding) {
		for (Node node = first; node != null; node = node.next()) {
			if (node != first) {
				this.out.append(", ");
			}
			this.write(node, binding);
		}
	}

	private void arrays(Node node) {
		for (Node child = node.first(); child != null; child = child.next()) {
			if (child.kind == Kind.ARRAY) {
				this.write(child);
			}
		}
	}
}
