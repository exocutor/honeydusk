package honeydusk.budget;

import com.mojang.blaze3d.systems.RenderPass;
import org.lwjgl.opengl.GL33C;

// moments by the graphics card's own clock, written into its line of work and read once it has come past them
public final class GpuClock {
    private final int[] queries;
    private final boolean[] asked;

    public GpuClock(int size) {
        queries = new int[size];
        asked = new boolean[size];
        GL33C.glGenQueries(queries);
    }

    void write(int index) {
        GL33C.glQueryCounter(queries[index], GL33C.GL_TIMESTAMP);
        asked[index] = true;
    }

    public void write(RenderPass pass, int index) { write(index); }

    // nanoseconds, or below zero while the card has not come that far
    public long read(int index) {
        if (!asked[index] || GL33C.glGetQueryObjecti(queries[index], GL33C.GL_QUERY_RESULT_AVAILABLE) == 0) return -1L;
        return GL33C.glGetQueryObjecti64(queries[index], GL33C.GL_QUERY_RESULT);
    }

    public void close() { GL33C.glDeleteQueries(queries); }
}
