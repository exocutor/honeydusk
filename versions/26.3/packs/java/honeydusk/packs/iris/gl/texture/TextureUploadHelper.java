package honeydusk.packs.iris.gl.texture;

import com.mojang.renderpearl.backend.opengl.GlStateManager;
import org.lwjgl.opengl.GL20C;

public class TextureUploadHelper {
	// tightly packed pictures from their first corner on
	private static final int[] FROM_START = {GL20C.GL_UNPACK_ROW_LENGTH, GL20C.GL_UNPACK_IMAGE_HEIGHT, GL20C.GL_UNPACK_SKIP_PIXELS,
		GL20C.GL_UNPACK_SKIP_ROWS, GL20C.GL_UNPACK_SKIP_IMAGES};

	public static void resetTextureUploadState() {
		for (int setting : FROM_START) {
			GlStateManager._pixelStore(setting, 0);
		}
		GlStateManager._pixelStore(GL20C.GL_UNPACK_ALIGNMENT, 4);
	}
}
