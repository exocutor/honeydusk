package honeydusk.packs.glsl;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A scalar, vector or matrix type of the language.
 *
 * @param name    the shortest name of the type
 * @param scalar  float, int, uint or bool
 * @param bits    width of a component, 1 for bool
 * @param columns 1 for scalars and vectors
 */
public record Type(String name, Scalar scalar, int bits, int columns, int rows) {
	private static final Map<String, Type> TYPES = new HashMap<>();

	static {
		for (var scalar : List.of("float", "double", "int", "uint", "bool")) {
			String letter = switch (scalar) {
				case "float" -> "";
				case "uint" -> "u";
				default -> scalar.substring(0, 1);
			};
			add(scalar, letter, scalar, letter);
		}
		for (int bits : new int[]{8, 16, 32, 64}) {
			for (var scalar : List.of("float", "int", "uint")) {
				String letter = scalar.substring(0, 1);
				if (bits > 8 || letter.charAt(0) != 'f') {
					boolean plain = bits == 32 || bits == 64 && letter.charAt(0) == 'f';
					String own = bits == 64 ? "double" : scalar;
					String name = scalar + bits + "_t";
					String prefix = letter + bits;
					add(name, prefix, plain ? own : name, !plain ? prefix : bits == 64 ? "d" : letter.charAt(0) == 'f' ? "" : letter);
				}
			}
		}
	}

	private static void add(String word, String prefix, String name, String letter) {
		var scalar = word.startsWith("f") || word.startsWith("d") ? Scalar.FLOAT : word.startsWith("i") ? Scalar.INT
			: word.startsWith("u") ? Scalar.UINT : Scalar.BOOL;
		int bits = word.contains("8") ? 8 : word.contains("16") ? 16 : word.contains("64") || word.equals("double") ? 64
			: scalar == Scalar.BOOL ? 1 : 32;
		TYPES.put(word, new Type(name, scalar, bits, 1, 1));
		for (int rows = 2; rows <= 4; rows++) {
			TYPES.put(prefix + "vec" + rows, new Type(letter + "vec" + rows, scalar, bits, 1, rows));
			for (int columns = 2; columns <= 4 && scalar == Scalar.FLOAT; columns++) {
				var matrix = new Type(letter + "mat" + (columns == rows ? columns : columns + "x" + rows), scalar, bits, columns, rows);
				TYPES.put(prefix + "mat" + columns + "x" + rows, matrix);
				if (columns == rows) {
					TYPES.put(prefix + "mat" + columns, matrix);
				}
			}
		}
	}

	/** the type a word names, null for anything that is not a number type */
	public static Type of(String word) {
		return TYPES.get(word);
	}

	/** the type a node names, whether it is an array or not */
	public static Type of(Node type) {
		return type.kind == Kind.TYPE ? TYPES.get(type.text) : null;
	}

	public static boolean isSampler(Node type) {
		return type.kind == Kind.TYPE && type.text.contains("sampler");
	}

	public static boolean isImage(Node type) {
		return type.kind == Kind.TYPE && type.text.contains("image");
	}

	static Collection<String> names() {
		return TYPES.keySet();
	}

	public boolean isScalar() {
		return this.columns == 1 && this.rows == 1;
	}

	public boolean isVector() {
		return this.columns == 1 && this.rows > 1;
	}

	public boolean isMatrix() {
		return this.columns > 1;
	}

	/** a literal of the scalar type that is zero or false */
	public String zero() {
		return switch (this.scalar) {
			case BOOL -> "false";
			case INT -> "0";
			case UINT -> "0u";
			case FLOAT -> this.bits == 64 ? "0.0lf" : "0.0";
		};
	}

	public enum Scalar {
		FLOAT,
		INT,
		UINT,
		BOOL
	}
}
