// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform;

import java.util.List;
import java.util.Comparator;
import java.util.Map;

public class VulkanPushConstants {
	public static final int UNIFORM_SIZE = 20;
	public static final int NATIVE_OFFSET = 32;
	public static final int MAX_SIZE = 128;
	public static final Map<String, ShaderResourceLayout.Uniform> UNIFORMS = Map.of(
		"atlasSize", uniform(0, "ivec2", 2),
		"entityId", uniform(8, "int", 1),
		"iris_currentAlphaTest", uniform(12, "float", 1),
		"renderStage", uniform(16, "int", 1));

	public static final String MEMBERS = """
		ivec2 iris_draw_atlasSize;
		int iris_draw_entityId;
		float iris_draw_iris_currentAlphaTest;
		int iris_draw_renderStage;
		""";

	public static String members(ShaderResourceLayout layout) {
		var members = new StringBuilder(MEMBERS);
		layout.pushUniforms().entrySet().stream().filter(entry -> !UNIFORMS.containsKey(entry.getKey()))
			.sorted(Comparator.comparingInt(entry -> entry.getValue().offset()))
			.forEach(entry -> members.append(entry.getValue().type().declaration("iris_draw_" + entry.getKey())));
		return members.toString();
	}

	private static ShaderResourceLayout.Uniform uniform(int offset, String glsl, int rows) {
		return new ShaderResourceLayout.Uniform(offset, new Std140Type(glsl, 4, 1, rows, List.of()));
	}

}
