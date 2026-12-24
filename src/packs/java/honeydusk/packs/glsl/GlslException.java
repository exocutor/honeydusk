package honeydusk.packs.glsl;

/** a mistake in a shader, with the line it is on */
public final class GlslException extends IllegalArgumentException {
	private final int line;

	public GlslException(int line, String message) {
		super("line " + line + ": " + message);
		this.line = line;
	}

	public int line() {
		return this.line;
	}
}
