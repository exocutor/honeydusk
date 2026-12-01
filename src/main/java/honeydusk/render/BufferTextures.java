package honeydusk.render;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import org.lwjgl.opengl.GL33C;

public final class BufferTextures {
    public static final boolean KEEP = !"false".equalsIgnoreCase(System.getProperty("honeydusk.keep-buffer-textures"));
    private static final int BUFFER_TEXTURE = 0x8C2A;

    // the texture that holds each buffer, by the buffer's format and name
    private static final Long2IntOpenHashMap HELD = new Long2IntOpenHashMap();

    private BufferTextures() {}

    public static void bind(int format, int buffer) {
        long key = (long) format << 32 | buffer & 0xFFFFFFFFL;
        int texture = HELD.get(key);
        if (texture == 0) {
            texture = GL33C.glGenTextures();
            GL33C.glBindTexture(BUFFER_TEXTURE, texture);
            GL33C.glTexBuffer(BUFFER_TEXTURE, format, buffer);
            HELD.put(key, texture);
        } else {
            GL33C.glBindTexture(BUFFER_TEXTURE, texture);
        }
    }

    public static void forget() {
        if (HELD.isEmpty()) return;
        for (int texture : HELD.values()) GL33C.glDeleteTextures(texture);
        HELD.clear();
    }
}