package honeydusk.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.GpuQueryPool;
import org.lwjgl.opengl.GL33C;

// how long it takes from the reading of the mouse to the finished picture, measured while the debug screen asks for it
public final class FrameDelay {
    private static final int FRAMES = 16, KEPT = 512;
    private static final long SECOND = 1_000_000_000L;
    // two notes of the card's own clock for each frame, as it begins to draw and as it is done
    private static GpuQueryPool notes;
    private static boolean open;
    private static long asked, read, finished, compared, apart, round;
    private static int frame, seen, kept;
    private static final long[] READ = new long[FRAMES], HANDED = new long[FRAMES], WHEN = new long[KEPT], TOOK = new long[KEPT];

    private FrameDelay() {}

    public static void read() { read = System.nanoTime(); }

    public static void begins() {
        if (asked == 0L || System.nanoTime() - asked > SECOND) {
            frame = seen = 0;
            return;
        }
        if (notes == null) notes = RenderSystem.getDevice().createTimestampQueryPool(FRAMES * 2);
        collect();
        open = frame - seen < FRAMES;
        if (open) RenderSystem.getDevice().createCommandEncoder().writeTimestamp(notes, frame % FRAMES * 2);
    }

    public static void ends() {
        if (!open) return;
        open = false;
        int slot = frame++ % FRAMES;
        RenderSystem.getDevice().createCommandEncoder().writeTimestamp(notes, slot * 2 + 1);
        READ[slot] = read;
        HANDED[slot] = System.nanoTime();
    }

    private static void collect() {
        var about = RenderSystem.getDevice().getDeviceInfo();
        // opengl tells its clock and may draw before the hand-over, vulkan begins with it or with the end of the frame before
        boolean tells = about.backendName().contains("OpenGL");
        if (tells && System.nanoTime() - compared > SECOND) {
            compared = System.nanoTime();
            apart = compared - GL33C.glGetInteger64(GL33C.GL_TIMESTAMP);
            // the clock of some cards has few digits and begins again after a minute
            if (round == 0L) round = -1L >>> 64 - GL33C.glGetQueryi(GL33C.GL_TIMESTAMP, GL33C.GL_QUERY_COUNTER_BITS);
        }
        while (seen < frame) {
            int slot = seen % FRAMES;
            var end = notes.getValue(slot * 2 + 1);
            if (end.isEmpty()) return;
            var start = notes.getValue(slot * 2);
            if (start.isEmpty()) return;
            seen++;
            if (tells) {
                long took = end.getAsLong() + apart - READ[slot] & round;
                // some drivers let the clock jump now and then, it is compared anew
                if (took > SECOND) {
                    compared = 0L;
                    continue;
                }
                finished = READ[slot] + took;
            } else if (end.getAsLong() < start.getAsLong()) {
                continue;
            } else {
                finished = Math.max(HANDED[slot], finished) + (long) ((end.getAsLong() - start.getAsLong()) * (double) about.timestampPeriod());
            }
            WHEN[kept % KEPT] = finished;
            TOOK[kept++ % KEPT] = finished - READ[slot];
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
