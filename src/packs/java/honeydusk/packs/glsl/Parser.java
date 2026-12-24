package honeydusk.packs.glsl;

import java.util.ArrayList;
import java.util.List;

/** reads a preprocessed source into a tree, a method for every rule of the grammar */
public final class Parser {
	private static final int DEFAULT_VERSION = 110;

	private final Lexer lexer;
	private final int[] kinds;
	private final String[] texts;
	private int at;

	private Parser(String source) {
		this.lexer = new Lexer(source);
		this.kinds = this.lexer.kinds;
		this.texts = this.lexer.texts;
	}

	/** a whole source with its version */
	public static Shader shader(String source) {
		var parser = new Parser(source);
		int version = DEFAULT_VERSION;
		String profile = null;
		if (parser.sees(Lexer.DIRECTIVE) && isDirective(parser.texts[0], "version")) {
			version = parser.lexer.version();
			String[] words = parser.next().replaceFirst("#\\s*", "").split("\\s+");
			profile = words.length > 2 ? words[2] : null;
		}
		var shader = new Shader(version, profile);
		while (!parser.sees(Lexer.END)) {
			shader.add(parser.declaration());
		}
		return shader;
	}

	/** declarations, functions and directives without a version */
	public static List<Node> declarations(String source) {
		var parser = new Parser(source);
		var list = new ArrayList<Node>();
		while (!parser.sees(Lexer.END)) {
			list.add(parser.declaration());
		}
		return list;
	}

	public static Node declaration(String source) {
		var list = declarations(source);
		if (list.size() != 1) {
			throw new GlslException(1, "one declaration is expected");
		}
		return list.getFirst();
	}

	public static List<Node> statements(String source) {
		var parser = new Parser(source);
		var list = new ArrayList<Node>();
		while (!parser.sees(Lexer.END)) {
			list.add(parser.statement());
		}
		return list;
	}

	public static Node expression(String source) {
		var parser = new Parser(source);
		Node expression = parser.expression();
		if (!parser.sees(Lexer.END)) {
			throw parser.expected("the end of the expression");
		}
		return expression;
	}

	private boolean sees(int kind) {
		return this.kinds[this.at] == kind;
	}

	private int peek(int ahead) {
		int at = this.at + ahead;
		return at < this.lexer.count ? this.kinds[at] : Lexer.END;
	}

	private String next() {
		return this.texts[this.at++];
	}

	private boolean take(int kind) {
		boolean seen = this.kinds[this.at] == kind;
		if (seen) {
			this.at++;
		}
		return seen;
	}

	private void need(char mark) {
		if (!this.take(mark)) {
			throw this.expected("'" + mark + "'");
		}
	}

	private String word() {
		if (!this.sees(Lexer.WORD)) {
			throw this.expected("a name");
		}
		return this.next();
	}

	private Node node(Kind kind) {
		return this.node(kind, null);
	}

	private Node node(Kind kind, String text) {
		return new Node(kind, text, this.lexer.lines[this.at]);
	}

	private Node node(Kind kind, String text, Node child) {
		var node = new Node(kind, text, child.line);
		node.add(child);
		return node;
	}

	private GlslException expected(String what) {
		return this.wrong(what + " is expected before " + (this.sees(Lexer.END) ? this.texts[this.at] : "'" + this.texts[this.at] + "'"));
	}

	private GlslException wrong(String message) {
		int line = this.lexer.lines[this.at];
		String code = this.lexer.source.lines().skip(line - 1).findFirst().orElse("").strip();
		return new GlslException(line, message + (code.isEmpty() ? "" : ", in: " + code));
	}

	private static boolean isDirective(String text, String name) {
		String word = text.substring(1).stripLeading();
		return word.startsWith(name) && (word.length() == name.length() || !Character.isLetterOrDigit(word.charAt(name.length())));
	}

	private Node directive() {
		String text = this.texts[this.at];
		if (isDirective(text, "version")) {
			throw this.wrong("#version has to come first");
		}
		if (!isDirective(text, "extension") && !isDirective(text, "pragma")) {
			throw this.wrong("only #extension and #pragma may be left after preprocessing");
		}
		var node = this.node(Kind.DIRECTIVE, text);
		this.at++;
		return node;
	}

	private Node declaration() {
		if (this.sees(Lexer.DIRECTIVE)) {
			return this.directive();
		}
		if (this.sees(';')) {
			var empty = this.node(Kind.EMPTY);
			this.at++;
			return empty;
		}
		if (this.sees(Lexer.PRECISION)) {
			return this.precision();
		}

		var qualifiers = this.qualifiers();
		if (qualifiers != null) {
			if (this.sees(';') || this.sees(Lexer.WORD) && (this.peek(1) == ';' || this.peek(1) == ',')) {
				return this.defaults(qualifiers);
			}
			if (this.sees(Lexer.WORD) && this.peek(1) == '{') {
				return this.block(qualifiers);
			}
		}

		var type = this.type();
		if (this.sees(Lexer.WORD) && this.peek(1) == '(') {
			var prototype = this.prototype(qualifiers, type);
			if (this.take(';')) {
				return prototype;
			}
			var function = this.node(Kind.FUNCTION, null, prototype);
			function.add(this.body());
			return function;
		}
		return this.variables(qualifiers, type);
	}

	private Node precision() {
		var node = this.node(Kind.PRECISION);
		this.at++;
		if (!this.sees(Lexer.QUALIFIER)) {
			throw this.expected("highp, mediump or lowp");
		}
		node.text = this.next();
		node.add(this.type());
		this.need(';');
		return node;
	}

	private Node defaults(Node qualifiers) {
		var node = this.node(Kind.DEFAULTS, null, qualifiers);
		if (!this.take(';')) {
			do {
				node.add(this.node(Kind.ID, this.word()));
			} while (this.take(','));
			this.need(';');
		}
		return node;
	}

	private Node block(Node qualifiers) {
		var node = this.node(Kind.INTERFACE, this.word(), qualifiers);
		this.members(node);
		if (this.sees(Lexer.WORD)) {
			var instance = this.node(Kind.INSTANCE, this.texts[this.at]);
			this.at++;
			this.arrays(instance);
			node.add(instance);
		}
		this.need(';');
		return node;
	}

	private void members(Node holder) {
		this.need('{');
		while (!this.take('}')) {
			var members = this.node(Kind.MEMBERS);
			var qualifiers = this.qualifiers();
			if (qualifiers != null) {
				members.add(qualifiers);
			}
			members.add(this.type());
			do {
				var member = this.node(Kind.MEMBER, this.word());
				this.arrays(member);
				members.add(member);
			} while (this.take(','));
			this.need(';');
			holder.add(members);
		}
	}

	private Node prototype(Node qualifiers, Node type) {
		var node = this.node(Kind.PROTOTYPE, this.word());
		if (qualifiers != null) {
			node.add(qualifiers);
		}
		node.add(type);
		this.need('(');
		if (this.takeVoid() || this.take(')')) {
			return node;
		}
		do {
			var parameter = this.node(Kind.PARAMETER);
			var own = this.qualifiers();
			if (own != null) {
				parameter.add(own);
			}
			parameter.add(this.type());
			if (this.sees(Lexer.WORD)) {
				parameter.text = this.next();
			}
			this.arrays(parameter);
			node.add(parameter);
		} while (this.take(','));
		this.need(')');
		return node;
	}

	/** void as the only thing between parentheses, with the closing one */
	private boolean takeVoid() {
		boolean seen = this.sees(Lexer.TYPE) && this.peek(1) == ')' && this.texts[this.at].equals("void");
		if (seen) {
			this.at += 2;
		}
		return seen;
	}

	/** what follows the type of a declaration, with the semicolon */
	private Node variables(Node qualifiers, Node type) {
		var node = new Node(Kind.VARIABLES, null, type.line);
		if (qualifiers != null) {
			node.add(qualifiers);
		}
		node.add(type);
		if (this.take(';')) {
			return node;
		}
		do {
			node.add(this.variable());
		} while (this.take(','));
		this.need(';');
		return node;
	}

	private Node variable() {
		var node = this.node(Kind.VARIABLE, this.word());
		this.arrays(node);
		if (this.take('=')) {
			node.add(this.initializer());
		}
		return node;
	}

	private Node initializer() {
		if (!this.sees('{')) {
			return this.assignment();
		}
		var list = this.node(Kind.LIST);
		this.at++;
		while (!this.take('}')) {
			list.add(this.initializer());
			if (!this.take(',') && !this.sees('}')) {
				throw this.expected("'}'");
			}
		}
		return list;
	}

	/** null where no qualifier is written */
	private Node qualifiers() {
		if (!this.sees(Lexer.QUALIFIER) && !this.sees(Lexer.LAYOUT)) {
			return null;
		}
		var node = this.node(Kind.QUALIFIERS);
		while (true) {
			if (this.sees(Lexer.QUALIFIER)) {
				var qualifier = this.node(Kind.QUALIFIER, this.texts[this.at]);
				this.at++;
				if (qualifier.text.equals("subroutine") && this.take('(')) {
					do {
						qualifier.add(this.node(Kind.ID, this.word()));
					} while (this.take(','));
					this.need(')');
				}
				node.add(qualifier);
			} else if (this.sees(Lexer.LAYOUT)) {
				node.add(this.layout());
			} else {
				return node;
			}
		}
	}

	private Node layout() {
		var node = this.node(Kind.LAYOUT);
		this.at++;
		this.need('(');
		do {
			// shared is an id here and a qualifier elsewhere
			if (!this.sees(Lexer.WORD) && !this.sees(Lexer.QUALIFIER)) {
				throw this.expected("a layout id");
			}
			var id = this.node(Kind.LAYOUT_ID, this.texts[this.at]);
			this.at++;
			if (this.take('=')) {
				id.add(this.choice());
			}
			node.add(id);
		} while (this.take(','));
		this.need(')');
		return node;
	}

	private Node type() {
		Node node;
		if (this.sees(Lexer.TYPE)) {
			var number = Type.of(this.texts[this.at]);
			node = this.node(Kind.TYPE, number == null ? this.texts[this.at] : number.name());
			this.at++;
		} else if (this.sees(Lexer.STRUCT)) {
			node = this.node(Kind.STRUCT);
			this.at++;
			if (this.sees(Lexer.WORD)) {
				node.text = this.next();
			}
			this.members(node);
		} else if (this.sees(Lexer.WORD)) {
			node = this.node(Kind.TYPE_NAME, this.texts[this.at]);
			this.at++;
		} else {
			throw this.expected("a type");
		}
		this.arrays(node);
		return node;
	}

	private void arrays(Node holder) {
		while (this.sees('[')) {
			var array = this.node(Kind.ARRAY);
			this.at++;
			if (!this.sees(']')) {
				array.add(this.expression());
			}
			this.need(']');
			holder.add(array);
		}
	}

	private Node body() {
		var block = this.node(Kind.BLOCK);
		this.need('{');
		while (!this.take('}')) {
			if (this.sees(Lexer.END)) {
				throw this.expected("'}'");
			}
			block.add(this.statement());
		}
		return block;
	}

	private Node statement() {
		var node = switch (this.kinds[this.at]) {
			case '{' -> this.body();
			case ';' -> this.closed(Kind.EMPTY);
			case Lexer.JUMP -> {
				var jump = this.node(Kind.JUMP, this.next());
				this.need(';');
				yield jump;
			}
			case Lexer.RETURN -> {
				var back = this.node(Kind.RETURN);
				this.at++;
				if (!this.sees(';')) {
					back.add(this.expression());
				}
				this.need(';');
				yield back;
			}
			case Lexer.IF -> {
				var branch = this.headed(Kind.IF);
				branch.add(this.statement());
				if (this.take(Lexer.ELSE)) {
					branch.add(this.statement());
				}
				yield branch;
			}
			case Lexer.WHILE -> {
				var loop = this.node(Kind.WHILE);
				this.at++;
				this.need('(');
				loop.add(this.condition(')'));
				loop.add(this.statement());
				yield loop;
			}
			case Lexer.FOR -> this.counting();
			case Lexer.DO -> {
				var loop = this.node(Kind.DO);
				this.at++;
				loop.add(this.statement());
				if (!this.take(Lexer.WHILE)) {
					throw this.expected("while");
				}
				this.need('(');
				loop.add(this.expression());
				this.need(')');
				this.need(';');
				yield loop;
			}
			case Lexer.SWITCH -> {
				var choice = this.headed(Kind.SWITCH);
				choice.add(this.body());
				yield choice;
			}
			case Lexer.CASE -> {
				var label = this.node(Kind.CASE);
				this.at++;
				label.add(this.expression());
				this.need(':');
				yield label;
			}
			case Lexer.DEFAULT -> {
				var label = this.node(Kind.DEFAULT);
				this.at++;
				this.need(':');
				yield label;
			}
			case Lexer.PRECISION -> this.precision();
			case Lexer.DIRECTIVE -> this.directive();
			case '[' -> this.marked();
			default -> null;
		};
		if (node != null) {
			return node;
		}
		if (this.seesDeclaration()) {
			var qualifiers = this.qualifiers();
			if (qualifiers != null && (this.sees(';') || this.sees(Lexer.WORD) && (this.peek(1) == ';' || this.peek(1) == ','))) {
				return this.defaults(qualifiers);
			}
			return this.variables(qualifiers, this.type());
		}
		var expression = this.expression();
		this.need(';');
		return this.node(Kind.EXPRESSION, null, expression);
	}

	private Node closed(Kind kind) {
		var node = this.node(kind);
		this.at++;
		return node;
	}

	/** a statement that starts with a value in parentheses */
	private Node headed(Kind kind) {
		var node = this.node(kind);
		this.at++;
		this.need('(');
		node.add(this.expression());
		this.need(')');
		return node;
	}

	private Node counting() {
		var loop = this.node(Kind.FOR);
		this.at++;
		this.need('(');
		if (this.sees(';')) {
			loop.add(this.closed(Kind.EMPTY));
		} else if (this.seesDeclaration()) {
			loop.add(this.variables(this.qualifiers(), this.type()));
		} else {
			loop.add(this.node(Kind.EXPRESSION, null, this.expression()));
			this.need(';');
		}
		loop.add(this.sees(';') ? this.closed(Kind.EMPTY) : this.condition(';'));
		if (this.sees(')')) {
			loop.add(this.closed(Kind.EMPTY));
		} else {
			loop.add(this.expression());
			this.need(')');
		}
		loop.add(this.statement());
		return loop;
	}

	/** an expression or a variable with a value, up to a mark */
	private Node condition(char end) {
		Node node;
		if (this.seesDeclaration()) {
			node = this.node(Kind.VARIABLES);
			var qualifiers = this.qualifiers();
			if (qualifiers != null) {
				node.add(qualifiers);
			}
			node.add(this.type());
			node.add(this.variable());
		} else {
			node = this.expression();
		}
		this.need(end);
		return node;
	}

	private Node marked() {
		if (this.peek(1) != '[') {
			throw this.expected("a statement");
		}
		var node = this.node(Kind.MARKED);
		this.at += 2;
		var text = new StringBuilder();
		for (int depth = 0; depth > 0 || !this.sees(']'); ) {
			if (this.sees(Lexer.END)) {
				throw this.expected("']]'");
			}
			depth += this.sees('(') ? 1 : this.sees(')') ? -1 : 0;
			text.append(this.next());
		}
		this.need(']');
		this.need(']');
		node.text = text.toString();
		node.add(this.statement());
		return node;
	}

	/** true at a qualifier, a struct or a type that a name follows */
	private boolean seesDeclaration() {
		return switch (this.kinds[this.at]) {
			case Lexer.QUALIFIER, Lexer.LAYOUT, Lexer.STRUCT -> true;
			case Lexer.TYPE, Lexer.WORD -> this.kinds[this.afterArrays(this.at + 1)] == Lexer.WORD;
			default -> false;
		};
	}

	/** the place behind any brackets that start at a place */
	private int afterArrays(int at) {
		int depth = 0;
		for (; at < this.lexer.count; at++) {
			int kind = this.kinds[at];
			if (kind == '[') {
				depth++;
			} else if (depth == 0 || kind == ';') {
				break;
			} else if (kind == ']') {
				depth--;
			}
		}
		return at;
	}

	private Node expression() {
		Node node = this.assignment();
		if (!this.sees(',')) {
			return node;
		}
		var list = this.node(Kind.COMMA, null, node);
		while (this.take(',')) {
			list.add(this.assignment());
		}
		return list;
	}

	private Node assignment() {
		Node node = this.choice();
		if (this.sees('=') || this.sees(Lexer.ASSIGN)) {
			node = this.node(Kind.ASSIGN, this.next(), node);
			node.add(this.assignment());
		}
		return node;
	}

	private Node choice() {
		Node node = this.binary(1);
		if (this.take('?')) {
			node = this.node(Kind.CHOICE, null, node);
			node.add(this.expression());
			this.need(':');
			node.add(this.assignment());
		}
		return node;
	}

	private Node binary(int least) {
		Node node = this.unary();
		while (this.sees(Lexer.OPERATOR) || this.sees('+') || this.sees('-')) {
			int binding = Words.binding(this.texts[this.at]);
			if (binding < least) {
				break;
			}
			node = this.node(Kind.BINARY, this.next(), node);
			node.add(this.binary(binding + 1));
		}
		return node;
	}

	private Node unary() {
		if (this.sees('-') || this.sees('+') || this.sees('!') || this.sees('~') || this.sees(Lexer.STEP)) {
			var node = this.node(Kind.PREFIX, this.texts[this.at]);
			this.at++;
			node.add(this.unary());
			return node;
		}

		Node node = this.primary();
		while (true) {
			if (this.take('[')) {
				node = this.node(Kind.INDEX, null, node);
				node.add(this.expression());
				this.need(']');
			} else if (this.take('.')) {
				String name = this.word();
				if (name.equals("length") && this.take('(')) {
					this.need(')');
					node = this.node(Kind.LENGTH, null, node);
				} else {
					node = this.node(Kind.FIELD, name, node);
				}
			} else if (this.sees(Lexer.STEP)) {
				node = this.node(Kind.POSTFIX, this.next(), node);
			} else {
				return node;
			}
		}
	}

	private Node primary() {
		if (this.sees(Lexer.NUMBER)) {
			var literal = this.node(Kind.LITERAL, this.texts[this.at]);
			this.at++;
			return literal;
		}
		if (this.take('(')) {
			var group = this.node(Kind.GROUP, null, this.expression());
			this.need(')');
			return group;
		}
		if (this.sees(Lexer.TYPE) || this.sees(Lexer.WORD) && this.peek(1) == '[' && this.kinds[this.afterArrays(this.at + 1)] == '(') {
			var type = this.type();
			if (!this.sees('(')) {
				throw this.expected("'('");
			}
			var make = this.node(Kind.MAKE, null, type);
			this.arguments(make);
			return make;
		}
		if (!this.sees(Lexer.WORD)) {
			throw this.expected("a value");
		}
		if (this.peek(1) == '(') {
			var call = this.node(Kind.CALL, this.texts[this.at]);
			this.at++;
			this.arguments(call);
			return call;
		}
		var name = this.node(Kind.NAME, this.texts[this.at]);
		this.at++;
		return name;
	}

	private void arguments(Node call) {
		this.need('(');
		if (this.takeVoid() || this.take(')')) {
			return;
		}
		do {
			call.add(this.assignment());
		} while (this.take(','));
		this.need(')');
	}
}
