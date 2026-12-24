package honeydusk.packs.glsl;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** a piece of a shader, linked to its parent and its neighbours */
public class Node {
	public final Kind kind;
	/** line of the source, 0 for a node made by hand */
	public final int line;
	String text;
	private Node parent;
	private Node first;
	private Node last;
	private Node next;
	private Node prev;
	// neighbours in the list of a shader's nodes with the same name
	Node nameNext;
	Node namePrev;

	Node(Kind kind, String text, int line) {
		this.kind = kind;
		this.text = text;
		this.line = line;
	}

	public static Node of(Kind kind, String text, Node... children) {
		var node = new Node(kind, text, 0);
		for (Node child : children) {
			node.add(child);
		}
		return node;
	}

	public static Node of(Kind kind, Node... children) {
		return of(kind, null, children);
	}

	public static Node name(String name) {
		return new Node(Kind.NAME, name, 0);
	}

	public static Node literal(String text) {
		return new Node(Kind.LITERAL, text, 0);
	}

	public String text() {
		return this.text;
	}

	public boolean is(Kind kind, String text) {
		return this.kind == kind && text.equals(this.text);
	}

	public void setText(String text) {
		Shader shader = this.kind.named ? this.shader() : null;
		if (shader != null) {
			shader.forget(this);
		}
		this.text = text;
		if (shader != null) {
			shader.learn(this);
		}
	}

	public Node parent() {
		return this.parent;
	}

	public Node first() {
		return this.first;
	}

	public Node last() {
		return this.last;
	}

	public Node next() {
		return this.next;
	}

	public Node prev() {
		return this.prev;
	}

	public boolean isEmpty() {
		return this.first == null;
	}

	public int size() {
		int size = 0;
		for (Node child = this.first; child != null; child = child.next) {
			size++;
		}
		return size;
	}

	/** the child at a place, null behind the last one */
	public Node get(int index) {
		Node child = this.first;
		while (child != null && index-- > 0) {
			child = child.next;
		}
		return child;
	}

	/** the place among its siblings */
	public int index() {
		int index = 0;
		for (Node node = this.prev; node != null; node = node.prev) {
			index++;
		}
		return index;
	}

	/** the children as they are now, the tree may change while the list is walked */
	public List<Node> children() {
		var list = new ArrayList<Node>();
		for (Node child = this.first; child != null; child = child.next) {
			list.add(child);
		}
		return list;
	}

	public List<Node> children(Kind kind) {
		var list = new ArrayList<Node>();
		for (Node child = this.first; child != null; child = child.next) {
			if (child.kind == kind) {
				list.add(child);
			}
		}
		return list;
	}

	/** the first child of a kind or null */
	public Node child(Kind kind) {
		for (Node child = this.first; child != null; child = child.next) {
			if (child.kind == kind) {
				return child;
			}
		}
		return null;
	}

	public Node qualifiers() {
		return this.child(Kind.QUALIFIERS);
	}

	/** the type of a declaration, a parameter, members or a constructor */
	public Node type() {
		for (Node child = this.first; child != null; child = child.next) {
			if (child.kind.isType()) {
				return child;
			}
		}
		return null;
	}

	/** the value a variable starts with or a layout id is set to, null without one */
	public Node value() {
		return this.last != null && this.last.kind.isExpression() ? this.last : null;
	}

	/** everything below this node of a kind, in the order of the source */
	public List<Node> all(Kind kind) {
		var list = new ArrayList<Node>();
		for (Node node = this.first; node != null; node = node.step(this)) {
			if (node.kind == kind) {
				list.add(node);
			}
		}
		return list;
	}

	/** the node that follows this one in the source, null at the end of the tree below top */
	final Node step(Node top) {
		if (this.first != null) {
			return this.first;
		}
		for (Node node = this; node != top; node = node.parent) {
			if (node.next != null) {
				return node.next;
			}
		}
		return null;
	}

	/** the nearest node of a kind that holds this one, or null */
	public Node up(Kind kind) {
		Node node = this.parent;
		while (node != null && node.kind != kind) {
			node = node.parent;
		}
		return node;
	}

	public boolean isIn(Node holder) {
		Node node = this;
		while (node != null && node != holder) {
			node = node.parent;
		}
		return node != null;
	}

	/** this expression without the parentheses around it */
	public Node bare() {
		Node node = this;
		while (node.kind == Kind.GROUP) {
			node = node.first;
		}
		return node;
	}

	/** the shader this node belongs to, null while it is not part of one */
	public Shader shader() {
		Node node = this;
		while (node.parent != null) {
			node = node.parent;
		}
		return node instanceof Shader shader ? shader : null;
	}

	public void add(Node child) {
		this.link(child, this.last, null);
	}

	public void addFirst(Node child) {
		this.link(child, null, this.first);
	}

	/** puts another node in front of this one */
	public void before(Node other) {
		this.parent.link(other, this.prev, this);
	}

	/** puts another node behind this one */
	public void after(Node other) {
		this.parent.link(other, this, this.next);
	}

	private void link(Node child, Node left, Node right) {
		if (child.parent != null) {
			throw new IllegalStateException("the node already has a place: " + child);
		}
		child.parent = this;
		child.prev = left;
		child.next = right;
		if (left == null) {
			this.first = child;
		} else {
			left.next = child;
		}
		if (right == null) {
			this.last = child;
		} else {
			right.prev = child;
		}
		Shader shader = this.shader();
		if (shader != null) {
			shader.learnAll(child);
		}
	}

	/** takes this node out of its parent, it can be put elsewhere */
	public Node remove() {
		if (this.parent == null) {
			return this;
		}
		Shader shader = this.shader();
		if (shader != null) {
			shader.forgetAll(this);
		}
		if (this.prev == null) {
			this.parent.first = this.next;
		} else {
			this.prev.next = this.next;
		}
		if (this.next == null) {
			this.parent.last = this.prev;
		} else {
			this.next.prev = this.prev;
		}
		this.parent = null;
		this.prev = null;
		this.next = null;
		return this;
	}

	/** puts another node in the place of this one */
	public Node replace(Node other) {
		Node parent = this.parent;
		Node left = this.prev;
		Node right = this.next;
		this.remove();
		parent.link(other, left, right);
		return other;
	}

	public Node copy() {
		var copy = new Node(this.kind, this.text, this.line);
		for (Node child = this.first; child != null; child = child.next) {
			copy.add(child.copy());
		}
		return copy;
	}

	/** true when both are the same code */
	public boolean same(Node other) {
		if (this.kind != other.kind || !Objects.equals(this.text, other.text)) {
			return false;
		}
		Node a = this.first;
		Node b = other.first;
		while (a != null && b != null && a.same(b)) {
			a = a.next;
			b = b.next;
		}
		return a == null && b == null;
	}

	/** the code on one line */
	@Override
	public String toString() {
		return new Printer(false).print(this);
	}
}
