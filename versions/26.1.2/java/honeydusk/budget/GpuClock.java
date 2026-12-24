package honeydusk.budget;

import org.lwjgl.opengl.GL33C;

// moments by the graphics card's own clock, written into its line of work and read once it has come past them
final class GpuClock {
    private final int[] queries;
    private final boolean[] asked;

    GpuClock(int size) {
        queries = new int[size];
        asked = new boolean[size];
        GL33C.glGenQueries(queries);
    }

    void write(int index) {
        GL33C.glQueryCounter(queries[index], GL33C.GL_TIMESTAMP);
        asked[index] = true;
    }

    // nanoseconds, or below zero while the card has not come that far
    long read(int index) {
        if (!asked[index] || GL33C.glGetQueryObjecti(queries[index], GL33C.GL_QUERY_RESULT_AVAILABLE) == 0) return -1L;
        return GL33C.glGetQueryObjecti64(queries[index], GL33C.GL_QUERY_RESULT);
    }

    void close() { GL33C.glDeleteQueries(queries); }
}
