package honeydusk.packs.iris.uniforms;

import honeydusk.packs.iris.mixin.LevelRendererAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.fog.FogData;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

// what the game draws the level with this frame
public class WorldView {
	private static final Matrix4f projection = new Matrix4f();

	public static FogData fog() {
		return ((LevelRendererAccessor) Minecraft.getInstance().levelRenderer).getLevelRenderState().cameraRenderState.fogData;
	}

	public static Matrix4fc projection() {
		return projection;
	}

	public static void setProjection(Matrix4fc matrix) {
		projection.set(matrix);
	}
}
