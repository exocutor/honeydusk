package honeydusk.render;

import org.lwjgl.opengl.GL33C;

// how long it takes from the reading of the mouse to the finished picture, measured while the debug screen asks for it
public final class FrameDelay {
    private static final int FRAMES = 16, KEPT = 512;
    private static final long SECOND = 1_000_000_000L;
    // a note of the card's own clock for each frame as it is done
    private static int[] notes;
    private static boolean open;
    private static long asked, read, compared, apart, round;
    private static int frame, seen, kept;
    private static final long[] READ = new long[FRAMES], WHEN = new long[KEPT], TOOK = new long[KEPT];

    private FrameDelay() {}

    public static void read() { read = System.nanoTime(); }

    public static void begins() {
        if (asked == 0L || System.nanoTime() - asked > SECOND) {
            frame = seen = 0;
            return;
        }
        if (notes == null) GL33C.glGenQueries(notes = new int[FRAMES]);
        collect();
        open = frame - seen < FRAMES;
    }

    public static void ends() {
        if (!open) return;
        open = false;
        int slot = frame++ % FRAMES;
        GL33C.glQueryCounter(notes[slot], GL33C.GL_TIMESTAMP);
        READ[slot] = read;
    }

    private static void collect() {
        if (System.nanoTime() - compared > SECOND) {
            compared = System.nanoTime();
            apart = compared - GL33C.glGetInteger64(GL33C.GL_TIMESTAMP);
            // the clock of some cards has few digits and begins again after a minute
            if (round == 0L) round = -1L >>> 64 - GL33C.glGetQueryi(GL33C.GL_TIMESTAMP, GL33C.GL_QUERY_COUNTER_BITS);
        }
        while (seen < frame) {
            int slot = seen % FRAMES;
            if (GL33C.glGetQueryObjecti(notes[slot], GL33C.GL_QUERY_RESULT_AVAILABLE) == 0) return;
            long took = GL33C.glGetQueryObjecti64(notes[slot], GL33C.GL_QUERY_RESULT) + apart - READ[slot] & round;
            seen++;
            // some drivers let the clock jump now and then, it is compared anew
            if (took > SECOND) {
                compared = 0L;
                continue;
            }
            WHEN[kept % KEPT] = READ[slot] + took;
            TOOK[kept++ % KEPT] = took;
        }
    }

    // the usual delay and the longest of about the last second in milliseconds, or null before there is one
    public static double[] lately() {
        asked = System.nanoTime();
        double sum = 0.0, longest = 0.0;
        int counted = 0;
        for (int back = 1; back <= Math.min(kept, KEPT); back++) {
            int at = (kept - back) % KEPT;
            if (asked - WHEN[at] > SECOND) break;
            sum += TOOK[at];
            longest = Math.max(longest, TOOK[at]);
            counted++;
        }
        return counted == 0 ? null : new double[] {sum / counted / 1.0e6, longest / 1.0e6};
    }
}
