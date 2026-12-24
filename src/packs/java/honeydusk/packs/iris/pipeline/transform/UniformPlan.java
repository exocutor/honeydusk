// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform;

import java.util.Set;

/** Shader storage choices, independent of value suppliers and update frequency. */
public record UniformPlan(ShaderResourceLayout frame, Set<String> draw) {
	public static final UniformPlan LOCAL = new UniformPlan(null, Set.of());

	public UniformPlan {
		draw = Set.copyOf(draw);
	}

	public boolean isFrame(String name) {
		return this.frame != null && this.frame.uniforms().containsKey(name) && !this.draw.contains(name);
	}
}
