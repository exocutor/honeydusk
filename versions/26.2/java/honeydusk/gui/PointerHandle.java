package honeydusk.gui;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.system.MemoryUtil;

final class PointerHandle {
    private PointerHandle() {}

    // a pointer of the windowing system from a square of colours with alpha first, zero where it cannot be made
    static long make(int[] pixels, int side, int hotX, int hotY) {
        var bytes = MemoryUtil.memAlloc(side * side * 4);
        try (var image = GLFWImage.malloc()) {
            for (int pixel : pixels) bytes.put((byte) (pixel >> 16)).put((byte) (pixel >> 8)).put((byte) pixel).put((byte) (pixel >>> 24));
            bytes.flip();
            image.set(side, side, bytes);
            return GLFW.glfwCreateCursor(image, hotX, hotY);
        } finally {
            MemoryUtil.memFree(bytes);
        }
    }
}
