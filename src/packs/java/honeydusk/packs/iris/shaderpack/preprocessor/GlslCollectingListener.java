package honeydusk.packs.iris.shaderpack.preprocessor;

import honeydusk.packs.lib.jcpp.DefaultPreprocessorListener;
import honeydusk.packs.lib.jcpp.LexerException;
import honeydusk.packs.lib.jcpp.Source;

public class GlslCollectingListener extends DefaultPreprocessorListener {
	public static final String VERSION_MARKER = "#warning IRIS_JCPP_GLSL_VERSION";
	public static final String EXTENSION_MARKER = "#warning IRIS_JCPP_GLSL_EXTENSION";

	private final StringBuilder builder;

	public GlslCollectingListener() {
		this.builder = new StringBuilder();
	}

	@Override
	public void handleWarning(Source source, int line, int column, String msg) throws LexerException {
		if (msg.startsWith(VERSION_MARKER)) {
			builder.append(msg.replace(VERSION_MARKER, "#version "));
			builder.append('\n');
		} else if (msg.startsWith(EXTENSION_MARKER)) {
			builder.append(msg.replace(EXTENSION_MARKER, "#extension "));
			builder.append('\n');
		} else {
			super.handleWarning(source, line, column, msg);
		}
	}

	public String collectLines() {
		return builder.toString();
	}
}
