package honeydusk.packs.glsl;

import java.util.Arrays;

/** cuts a source into words, numbers, operators and directives */
final class Lexer {
	// marks that are one character long have that character as their kind
	static final int END = 0;
	static final int WORD = 256;
	static final int NUMBER = 257;
	static final int DIRECTIVE = 258;
	static final int TYPE = 259;
	static final int QUALIFIER = 260;
	static final int LAYOUT = 261;
	static final int STRUCT = 262;
	static final int PRECISION = 263;
	static final int IF = 264;
	static final int ELSE = 265;
	static final int FOR = 266;
	static final int WHILE = 267;
	static final int DO = 268;
	static final int SWITCH = 269;
	static final int CASE = 270;
	static final int DEFAULT = 271;
	static final int RETURN = 272;
	static final int JUMP = 273;
	/** an operator that only stands between two values, plus and minus are not among them */
	static final int OPERATOR = 274;
	/** ++ and -- */
	static final int STEP = 275;
	/** += and its like */
	static final int ASSIGN = 276;

	final String source;
	int[] kinds;
	int[] lines;
	String[] texts;
	int count;
	private int at;
	private int line = 1;

	Lexer(String source) {
		this.source = source;
		int guess = source.length() / 4 + 16;
		this.kinds = new int[guess];
		this.lines = new int[guess];
		this.texts = new String[guess];
		this.run();
	}

	private void run() {
		int length = this.source.length();
		boolean start = true;
		while (this.at < length) {
			char c = this.source.charAt(this.at);
			if (c == '\n') {
				this.line++;
				this.at++;
				start = true;
			} else if (c <= ' ' || c == '\u00a0' || c == '\ufeff') {
				this.at++;
			} else if (c == '\\' && this.lineEnds(this.at + 1)) {
				this.at++;
			} else if (c == '/' && this.peek(1) == '/') {
				this.at = this.lineEnd(this.at);
			} else if (c == '/' && this.peek(1) == '*') {
				this.comment();
			} else if (c == '#' && start) {
				this.directive();
			} else {
				start = false;
				if (isLetter(c)) {
					int from = this.at;
					this.skipWord();
					String word = this.source.substring(from, this.at);
					this.put(Words.kind(word), word);
				} else if (isDigit(c) || c == '.' && isDigit(this.peek(1))) {
					this.number();
				} else if (c == '"') {
					this.string();
				} else {
					this.operator(c);
				}
			}
		}
		this.put(END, "the end of the source");
		this.count--;
		this.free();
	}

	/** makes names of the words that the version does not reserve, unless another word follows */
	private void free() {
		int version = this.version();
		for (int i = 0; i < this.count; i++) {
			int kind = this.kinds[i];
			if ((kind == QUALIFIER || kind == TYPE) && Words.isFree(this.texts[i], version)) {
				int next = this.kinds[i + 1];
				boolean word = next == WORD || kind == QUALIFIER && (next == QUALIFIER || next == TYPE || next == LAYOUT || next == STRUCT);
				if (!word) {
					this.kinds[i] = WORD;
				}
			}
		}
	}

	/** the number behind #version, the highest there is without one */
	int version() {
		if (this.kinds[0] != DIRECTIVE) {
			return Integer.MAX_VALUE;
		}
		var words = this.texts[0].replaceFirst("#\\s*", "").split("\\s+");
		if (!words[0].equals("version")) {
			return Integer.MAX_VALUE;
		}
		try {
			return Integer.parseInt(words[1]);
		} catch (RuntimeException exception) {
			throw new GlslException(this.lines[0], "#version needs a number");
		}
	}

	private void put(int kind, String text) {
		if (this.count == this.kinds.length) {
			int size = this.count * 2;
			this.kinds = Arrays.copyOf(this.kinds, size);
			this.lines = Arrays.copyOf(this.lines, size);
			this.texts = Arrays.copyOf(this.texts, size);
		}
		this.kinds[this.count] = kind;
		this.lines[this.count] = this.line;
		this.texts[this.count++] = text;
	}

	private char peek(int ahead) {
		int at = this.at + ahead;
		return at < this.source.length() ? this.source.charAt(at) : 0;
	}

	private static boolean isDigit(char c) {
		return c >= '0' && c <= '9';
	}

	private static boolean isLetter(char c) {
		return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '_';
	}

	private void skipWord() {
		while (isLetter(this.peek(0)) || isDigit(this.peek(0))) {
			this.at++;
		}
	}

	private boolean lineEnds(int at) {
		while (at < this.source.length() && this.source.charAt(at) == '\r') {
			at++;
		}
		return at >= this.source.length() || this.source.charAt(at) == '\n';
	}

	private int lineEnd(int from) {
		int end = this.source.indexOf('\n', from);
		return end < 0 ? this.source.length() : end;
	}

	private void comment() {
		int end = this.source.indexOf("*/", this.at + 2);
		if (end < 0) {
			throw new GlslException(this.line, "the comment is never closed");
		}
		for (; this.at < end + 2; this.at++) {
			if (this.source.charAt(this.at) == '\n') {
				this.line++;
			}
		}
	}

	private void directive() {
		int from = this.at;
		int first = this.line;
		int end = this.lineEnd(from);
		while (end < this.source.length() && this.source.substring(from, end).stripTrailing().endsWith("\\")) {
			end = this.lineEnd(end + 1);
			this.line++;
		}
		String text = this.source.substring(from, end).replaceAll("\\\\\\s*\\n|/\\*.*?\\*/", " ").replaceFirst("//.*", "").strip();
		this.put(DIRECTIVE, text);
		this.lines[this.count - 1] = first;
		this.at = end;
	}

	private void number() {
		int from = this.at;
		boolean hex = this.peek(0) == '0' && (this.peek(1) == 'x' || this.peek(1) == 'X');
		if (hex) {
			this.at += 2;
			while (Character.digit(this.peek(0), 16) >= 0) {
				this.at++;
			}
		} else {
			this.digits();
			if (this.peek(0) == '.') {
				this.at++;
				this.digits();
			}
			if (this.peek(0) == 'e' || this.peek(0) == 'E') {
				int sign = this.peek(1) == '+' || this.peek(1) == '-' ? 1 : 0;
				if (isDigit(this.peek(1 + sign))) {
					this.at += 1 + sign;
					this.digits();
				}
			}
		}
		int suffix = this.at;
		this.skipWord();
		String text = this.source.substring(from, this.at);
		if (hex && suffix == from + 2 || !isSuffix(this.source.substring(suffix, this.at))) {
			throw new GlslException(this.line, "'" + text + "' is not a number");
		}
		this.put(NUMBER, text);
	}

	private void digits() {
		while (isDigit(this.peek(0))) {
			this.at++;
		}
	}

	private static boolean isSuffix(String text) {
		return switch (text) {
			case "", "f", "F", "u", "U", "lf", "LF", "hf", "HF", "l", "L", "ul", "UL", "s", "S", "us", "US" -> true;
			default -> false;
		};
	}

	private void string() {
		int end = this.source.indexOf('"', this.at + 1);
		if (end < 0 || end > this.lineEnd(this.at)) {
			throw new GlslException(this.line, "the string is never closed");
		}
		this.put(NUMBER, this.source.substring(this.at, end + 1));
		this.at = end + 1;
	}

	private void operator(char c) {
		char d = this.peek(1);
		int kind;
		int size = 1;
		switch (c) {
			case '(', ')', '[', ']', '{', '}', ',', ';', ':', '?', '.', '~' -> kind = c;
			case '=', '!' -> {
				size = d == '=' ? 2 : 1;
				kind = size == 2 ? OPERATOR : c;
			}
			case '<', '>', '&', '|', '^', '+', '-', '*', '/', '%' -> {
				boolean twice = c == d && c != '*' && c != '/' && c != '%';
				boolean step = twice && (c == '+' || c == '-');
				boolean compare = c == '<' || c == '>';
				if (twice && compare && this.peek(2) == '=') {
					size = 3;
					kind = ASSIGN;
				} else if (d == '=') {
					size = 2;
					kind = compare ? OPERATOR : ASSIGN;
				} else {
					size = twice ? 2 : 1;
					kind = step ? STEP : c == '+' || c == '-' ? c : OPERATOR;
				}
			}
			default -> throw new GlslException(this.line, "'" + c + "' does not belong into a shader");
		}
		this.put(kind, this.source.substring(this.at, this.at + size));
		this.at += size;
	}
}
