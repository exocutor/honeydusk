package honeydusk.packs.glsl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** a whole shader stage, knows where every name is used */
public final class Shader extends Node {
	private final Map<String, Uses> names = new HashMap<>();
	private int version;
	private String profile;

	Shader(int version, String profile) {
		super(Kind.SHADER, null, 1);
		this.version = version;
		this.profile = profile;
	}

	public int version() {
		return this.version;
	}

	/** core, compatibility, es or null */
	public String profile() {
		return this.profile;
	}

	public void setVersion(int version, String profile) {
		this.version = version;
		this.profile = profile;
	}

	public boolean has(String name) {
		var uses = this.names.get(name);
		return uses != null && uses.first != null;
	}

	/** every node with a name, whatever it is */
	public List<Node> named(String name) {
		var list = new ArrayList<Node>();
		var uses = this.names.get(name);
		for (Node node = uses == null ? null : uses.first; node != null; node = node.nameNext) {
			list.add(node);
		}
		return list;
	}

	public List<Node> named(String name, Kind kind) {
		var list = new ArrayList<Node>();
		var uses = this.names.get(name);
		for (Node node = uses == null ? null : uses.first; node != null; node = node.nameNext) {
			if (node.kind == kind) {
				list.add(node);
			}
		}
		return list;
	}

	/** the names in use that start with a prefix */
	public List<String> names(String prefix) {
		var list = new ArrayList<String>();
		this.names.forEach((name, uses) -> {
			if (uses.first != null && name.startsWith(prefix)) {
				list.add(name);
			}
		});
		list.sort(null);
		return list;
	}

	/** gives everything with a name another one */
	public void rename(String from, String to) {
		for (Node node : this.named(from)) {
			node.setText(to);
		}
	}

	/** puts an expression in the place of every value read or written by a name */
	public void replace(String name, String expression) {
		var uses = this.named(name, Kind.NAME);
		if (uses.isEmpty()) {
			return;
		}
		Node value = Parser.expression(expression);
		for (Node node : uses) {
			node.replace(value.copy());
		}
	}

	/** true when a variable, a function without a body or a block outside of the functions has the name */
	public boolean declares(String name) {
		for (Node node : this.named(name)) {
			Node declaration = switch (node.kind) {
				case VARIABLE, ID -> node.parent();
				case PROTOTYPE, INTERFACE -> node;
				default -> null;
			};
			if (declaration != null && declaration.parent() == this) {
				return true;
			}
		}
		return false;
	}

	/** the first struct of a name or null */
	public Node struct(String name) {
		var list = this.named(name, Kind.STRUCT);
		return list.isEmpty() ? null : list.getFirst();
	}

	/** adds declarations, those of one call stay in their order */
	public void put(Place place, String... code) {
		var list = new ArrayList<Node>();
		for (String piece : code) {
			list.addAll(Parser.declarations(piece));
		}
		this.put(place, list);
	}

	public void put(Place place, Node declaration) {
		this.put(place, List.of(declaration));
	}

	public void put(Place place, List<Node> declarations) {
		Node behind = switch (place) {
			case TOP -> this.first();
			case DECLARATIONS -> this.find(false);
			case FUNCTIONS -> this.find(true);
			case END -> null;
		};
		for (Node node : declarations) {
			if (behind == null) {
				this.add(node);
			} else {
				behind.before(node);
			}
		}
	}

	private Node find(boolean function) {
		Node node = this.first();
		while (node != null && (function ? node.kind != Kind.FUNCTION : node.kind == Kind.DIRECTIVE)) {
			node = node.next();
		}
		return node;
	}

	/** the statements of the main function */
	public Node main() {
		for (Node node : this.named("main", Kind.PROTOTYPE)) {
			if (node.parent().kind == Kind.FUNCTION) {
				return node.parent().last();
			}
		}
		throw new GlslException(1, "the shader has no main function");
	}

	/** puts statements at the start of the main function */
	public void begin(String... code) {
		Node main = this.main();
		Node behind = main.first();
		for (String piece : code) {
			for (Node node : Parser.statements(piece)) {
				if (behind == null) {
					main.add(node);
				} else {
					behind.before(node);
				}
			}
		}
	}

	/** puts statements at the end of the main function */
	public void finish(String... code) {
		Node main = this.main();
		for (String piece : code) {
			Parser.statements(piece).forEach(main::add);
		}
	}

	/** the source, a statement on every line */
	public String print() {
		return new Printer(true).print(this);
	}

	void learnAll(Node top) {
		for (Node node = top; node != null; node = node.step(top)) {
			if (node.kind.named) {
				this.learn(node);
			}
		}
	}

	void forgetAll(Node top) {
		for (Node node = top; node != null; node = node.step(top)) {
			if (node.kind.named) {
				this.forget(node);
			}
		}
	}

	void learn(Node node) {
		if (node.text == null) {
			return;
		}
		var uses = this.names.computeIfAbsent(node.text, name -> new Uses());
		node.namePrev = uses.last;
		if (uses.last == null) {
			uses.first = node;
		} else {
			uses.last.nameNext = node;
		}
		uses.last = node;
	}

	void forget(Node node) {
		if (node.text == null) {
			return;
		}
		var uses = this.names.get(node.text);
		if (node.namePrev == null) {
			uses.first = node.nameNext;
		} else {
			node.namePrev.nameNext = node.nameNext;
		}
		if (node.nameNext == null) {
			uses.last = node.namePrev;
		} else {
			node.nameNext.namePrev = node.namePrev;
		}
		node.namePrev = null;
		node.nameNext = null;
	}

	private static final class Uses {
		private Node first;
		private Node last;
	}
}
