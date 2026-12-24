package honeydusk.packs.glsl;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** the reserved words of the language and the binding of its operators */
final class Words {
	private static final Map<String, Integer> WORDS = new HashMap<>();
	private static final Map<String, Integer> SINCE = new HashMap<>();

	private static final int CHOICE = 3;
	private static final int PREFIX = 15;

	static {
		put(Lexer.QUALIFIER, "const in out inout uniform buffer shared attribute varying centroid patch sample coherent volatile restrict readonly"
			+ " writeonly subroutine smooth flat noperspective invariant precise highp mediump lowp devicecoherent queuefamilycoherent"
			+ " workgroupcoherent subgroupcoherent shadercallcoherent nonprivate taskNV perprimitiveNV perviewNV taskPayloadSharedEXT"
			+ " perprimitiveEXT pervertexEXT rayPayloadEXT rayPayloadInEXT hitAttributeEXT callableDataEXT callableDataInEXT");
		put(Lexer.JUMP, "break continue discard demote ignoreIntersectionEXT terminateRayEXT");
		put(Lexer.NUMBER, "true false");
		put(Lexer.LAYOUT, "layout");
		put(Lexer.STRUCT, "struct");
		put(Lexer.PRECISION, "precision");
		put(Lexer.IF, "if");
		put(Lexer.ELSE, "else");
		put(Lexer.FOR, "for");
		put(Lexer.WHILE, "while");
		put(Lexer.DO, "do");
		put(Lexer.SWITCH, "switch");
		put(Lexer.CASE, "case");
		put(Lexer.DEFAULT, "default");
		put(Lexer.RETURN, "return");

		put(Lexer.TYPE, "void atomic_uint accelerationStructureEXT rayQueryEXT");
		Type.names().forEach(name -> WORDS.put(name, Lexer.TYPE));
		for (String sign : List.of("", "i", "u")) {
			for (String shape : List.of("1D", "2D", "3D", "2DRect", "Cube", "1DArray", "2DArray", "CubeArray", "Buffer", "2DMS", "2DMSArray")) {
				put(Lexer.TYPE, sign + "sampler" + shape + " " + sign + "image" + shape);
			}
		}
		for (String shape : List.of("1D", "2D", "2DRect", "Cube", "1DArray", "2DArray", "CubeArray")) {
			put(Lexer.TYPE, "sampler" + shape + "Shadow");
		}

		since(130, "coherent restrict readonly writeonly noperspective devicecoherent samplerBuffer isamplerBuffer usamplerBuffer");
		since(150, "sampler2DMS isampler2DMS usampler2DMS sampler2DMSArray isampler2DMSArray usampler2DMSArray");
		since(400, "sample patch subroutine");
		since(420, "atomic_uint");
		since(Integer.MAX_VALUE, "shadercallcoherent");
	}

	private Words() {
	}

	private static void put(int kind, String words) {
		for (String word : words.split(" ")) {
			WORDS.put(word, kind);
		}
	}

	private static void since(int version, String words) {
		for (String word : words.split(" ")) {
			SINCE.put(word, version);
		}
	}

	/** whether a reserved word may also be a name in this version */
	static boolean isFree(String word, int version) {
		return version < SINCE.getOrDefault(word, 0);
	}

	static int kind(String word) {
		return WORDS.getOrDefault(word, Lexer.WORD);
	}

	/** how tightly an operator between two values binds, 0 for anything else */
	static int binding(String operator) {
		return switch (operator) {
			case "*", "/", "%" -> 14;
			case "+", "-" -> 13;
			case "<<", ">>" -> 12;
			case "<", ">", "<=", ">=" -> 11;
			case "==", "!=" -> 10;
			case "&" -> 9;
			case "^" -> 8;
			case "|" -> 7;
			case "&&" -> 6;
			case "^^" -> 5;
			case "||" -> 4;
			default -> 0;
		};
	}

	/** how tightly an expression holds together */
	static int binding(Node expression) {
		return switch (expression.kind) {
			case COMMA -> 1;
			case ASSIGN -> 2;
			case CHOICE -> CHOICE;
			case BINARY -> binding(expression.text);
			case PREFIX -> PREFIX;
			default -> PREFIX + 1;
		};
	}
}
