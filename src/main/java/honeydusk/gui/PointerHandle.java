package honeydusk.gui;

import java.nio.ByteOrder;
import org.lwjgl.sdl.SDLMouse;
import org.lwjgl.sdl.SDLPixels;
import org.lwjgl.sdl.SDLSurface;
import org.lwjgl.system.MemoryUtil;

final class PointerHandle {
    private PointerHandle() {}

    // a pointer of the windowing system from a square of colours with alpha first, zero where it cannot be made
    static long make(int[] pixels, int side, int hotX, int hotY) {
        var bytes = MemoryUtil.memAlloc(side * side * 4).order(ByteOrder.nativeOrder());
        try {
            bytes.asIntBuffer().put(pixels);
            var surface = SDLSurface.SDL_CreateSurfaceFrom(side, side, SDLPixels.SDL_PIXELFORMAT_ARGB8888, bytes, side * 4);
            if (surface == null) return 0L;
            try {
                return SDLMouse.SDL_CreateColorCursor(surface, hotX, hotY);
            } finally {
                SDLSurface.SDL_DestroySurface(surface);
            }
        } finally {
            MemoryUtil.memFree(bytes);
        }
    }
}
