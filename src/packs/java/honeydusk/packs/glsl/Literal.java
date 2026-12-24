package honeydusk.packs.glsl;

/** reads the numbers of LITERAL nodes */
public final class Literal {
	private Literal() {
	}

	private static boolean isNumber(Node node) {
		char first = node.kind == Kind.LITERAL ? node.text.charAt(0) : 0;
		return first == '.' || first >= '0' && first <= '9';
	}

	private static boolean isHex(String text) {
		return text.startsWith("0x") || text.startsWith("0X");
	}

	public static boolean isInteger(Node node) {
		return isNumber(node) && !isFloating(node);
	}

	public static boolean isFloating(Node node) {
		if (!isNumber(node) || isHex(node.text)) {
			return false;
		}
		for (int i = 0; i < node.text.length(); i++) {
			char c = Character.toLowerCase(node.text.charAt(i));
			if (c == '.' || c == 'e' || c == 'f') {
				return true;
			}
		}
		return false;
	}

	/** width of a floating point literal */
	public static int bits(Node node) {
		String text = node.text.toLowerCase();
		return text.endsWith("lf") ? 64 : text.endsWith("hf") ? 16 : 32;
	}

	public static long integer(Node node) {
		boolean hex = isHex(node.text);
		int from = hex ? 2 : 0;
		int to = from;
		while (to < node.text.length() && Character.digit(node.text.charAt(to), hex ? 16 : 10) >= 0) {
			to++;
		}
		String digits = node.text.substring(from, to);
		return Long.parseUnsignedLong(digits, hex ? 16 : digits.length() > 1 && digits.charAt(0) == '0' ? 8 : 10);
	}

	public static double floating(Node node) {
		int to = node.text.length();
		while (Character.isLetter(node.text.charAt(to - 1))) {
			to--;
		}
		return Double.parseDouble(node.text.substring(0, to));
	}
}
