package honeydusk.packs.iris.gl.texture;

import org.lwjgl.opengl.GL20C;

public class TextureUploadHelper {
	// tightly packed pictures from their first corner on
	private static final int[] FROM_START = {GL20C.GL_UNPACK_ROW_LENGTH, GL20C.GL_UNPACK_IMAGE_HEIGHT, GL20C.GL_UNPACK_SKIP_PIXELS,
		GL20C.GL_UNPACK_SKIP_ROWS, GL20C.GL_UNPACK_SKIP_IMAGES};

	public static void resetTextureUploadState() {
		for (int setting : FROM_START) {
			GL20C.glPixelStorei(setting, 0);
		}
		GL20C.glPixelStorei(GL20C.GL_UNPACK_ALIGNMENT, 4);
	}
}
