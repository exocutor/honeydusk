package honeydusk.packs.iris.uniforms;

import net.minecraft.client.Minecraft;
import honeydusk.packs.iris.gl.uniform.UniformHolder;
import honeydusk.packs.iris.shaderpack.properties.PackDirectives;
import honeydusk.packs.iris.shadows.ShadowMatrices;
import honeydusk.packs.iris.shadows.ShadowRenderer;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import static honeydusk.packs.iris.gl.uniform.UniformUpdateFrequency.PER_FRAME;

/**
 * Internal Iris uniforms that are not directly accessible by shaders.
 */
public class IrisInternalUniforms {
	public static void addFrameUniforms(UniformHolder uniforms) {
		uniforms.uniform4f(PER_FRAME, "iris_FogColor", () -> {
			return new Vector4f(WorldView.fog().color);
		});

		uniforms.uniform1f(PER_FRAME, "iris_FogStart",
			() -> WorldView.fog().environmentalStart);
		uniforms.uniform1f(PER_FRAME, "iris_FogEnd",
			() -> WorldView.fog().environmentalEnd);

		uniforms.uniform1f(PER_FRAME, "iris_FogDensity", () -> {
			// ensure that the minimum value is 0.0
			return Math.max(0.0F, CapturedRenderingState.INSTANCE.getFogDensity());
		});

		uniforms.uniform1b(PER_FRAME, "iris_FogIsExp2", () -> {
			// ensure that the minimum value is 0.0
			return CapturedRenderingState.INSTANCE.getFogDensity() >= 0.0f;
		});
	}

	public static void addOtherUniforms(UniformHolder uniforms, FrameUpdateNotifier updateNotifier, PackDirectives directives) {
		uniforms.uniformMatrix3(PER_FRAME, "iris_DefaultNormalMat", () -> {
			return CapturedRenderingState.INSTANCE.getGbufferModelView().invert(new Matrix4f()).transpose3x3(new Matrix3f());
		});

		uniforms.uniformMatrix(PER_FRAME, "iris_DefaultProjectionMatrixInverse", () -> {
			return CapturedRenderingState.INSTANCE.getGbufferProjection().invert(new Matrix4f());
		});

		uniforms.uniformMatrix(PER_FRAME, "iris_DefaultModelViewMatrixInverse", () -> {
			return CapturedRenderingState.INSTANCE.getGbufferModelView().invert(new Matrix4f());
		});

		uniforms.uniformMatrix(PER_FRAME, "iris_ShadowModelViewMatrixInverse", () -> {
			return new Matrix4f(
				ShadowRenderer.createShadowModelView(directives.getSunPathRotation(), directives.getShadowDirectives().getIntervalSize(),
						Mth.equal(directives.getShadowDirectives().getNearPlane(),
							-1.0f) ? -Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 : directives.getShadowDirectives().getNearPlane(),
						Mth.equal(directives.getShadowDirectives().getFarPlane(),
							-1.0f) ? Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 : directives.getShadowDirectives().getFarPlane()).last()
					.pose()).invert();
		});

		uniforms.uniformMatrix(PER_FRAME, "iris_ShadowProjectionMatrixInverse", () -> {
			return ShadowMatrices.createOrthoMatrix(directives.getShadowDirectives().getDistance(),
				Mth.equal(directives.getShadowDirectives().getNearPlane(),
					-1.0f) ? -Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 : directives.getShadowDirectives().getNearPlane(),
				Mth.equal(directives.getShadowDirectives().getFarPlane(),
					-1.0f) ? Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 : directives.getShadowDirectives().getFarPlane()).invert();
		});
	}
}
