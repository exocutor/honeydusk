package honeydusk.budget;

import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import honeydusk.Honeydusk;
import net.minecraft.client.renderer.PostChain;

// how long the parts of a frame take, on the graphics card and on the processor
public final class Timing {
    public static final int CAST = 4, CASTED = 5;
    static final int BEGIN = 0, POST = 1, DONE = 2, END = 3, GAUGE = 6, GAUGED = 7, PASSES = 8, MOST_PASSES = 16;
    public static final net.minecraft.resources.Identifier GAUGE_EFFECT = net.minecraft.resources.Identifier.fromNamespaceAndPath("honeydusk", "gauge");
    private static final int MARKS = PASSES + MOST_PASSES;
    // frames that may be on their way through the graphics card at once
    private static final int KEPT = 8;

    static final class Frame {
        final int first;
        final boolean[] set = new boolean[MARKS];
        final long[] at = new long[MARKS];
        // the passes in the order they ran
        final int[] order = new int[MOST_PASSES];
        int passes;
        boolean waiting;
        double cpu;
        Object tag;

        Frame(int first) { this.first = first; }

        // milliseconds on the graphics card between two marks, 0 where one is missing
        double between(int from, int to) { return set[from] && set[to] && at[to] > at[from] ? (at[to] - at[from]) / 1.0e6 : 0.0; }

        double pass(int index) {
            for (int place = 0; place < passes; place++) if (order[place] == index) return between(place == 0 ? POST : PASSES + order[place - 1], PASSES + index);
            return 0.0;
        }
    }

    private static final Frame[] RING = new Frame[KEPT];
    private static GpuClock clock;
    private static boolean on, unusable;
    private static Frame now;
    private static long number, turned;

    private Timing() {}

    public static boolean on() { return now != null; }

    static boolean unusable() { return unusable; }

    // the processor's part of a frame counts from here
    public static void turn() { if (on) turned = System.nanoTime(); }

    static void begin(Object tag) {
        if (unusable) return;
        try {
            if (clock == null) {
                clock = new GpuClock(KEPT * MARKS);
                for (int each = 0; each < KEPT; each++) RING[each] = new Frame(each * MARKS);
            }
        } catch (RuntimeException refused) {
            unusable = true;
            Honeydusk.LOG.warn("The graphics card's clock cannot be read: {}", refused.toString());
            return;
        }
        on = true;
        var next = RING[(int) (number % KEPT)];
        // the card is more frames behind than are kept, so this one goes untimed
        if (next.waiting && clock.read(next.first + END) < 0L) {
            now = null;
            return;
        }
        number++;
        now = next;
        java.util.Arrays.fill(now.set, false);
        now.waiting = false;
        now.passes = 0;
        now.tag = tag;
        mark(BEGIN);
    }

    public static void mark(int which) {
        if (now == null) return;
        clock.write(now.first + which);
        now.set[which] = true;
    }

    // hands over the frames the graphics card is done with
    static void end(java.util.function.Consumer<Frame> taker) {
        if (now == null) return;
        mark(END);
        now.cpu = turned == 0L ? 0.0 : (System.nanoTime() - turned) / 1.0e6;
        now.waiting = true;
        now = null;
        for (long back = Math.max(0L, number - KEPT); back < number; back++) {
            var frame = RING[(int) (back % KEPT)];
            if (!frame.waiting) continue;
            if (clock.read(frame.first + END) < 0L) break;
            frame.waiting = false;
            for (int which = 0; which < MARKS; which++) if (frame.set[which]) frame.at[which] = clock.read(frame.first + which);
            taker.accept(frame);
        }
    }

    static void stop() {
        if (!on) return;
        on = false;
        now = null;
        turned = 0L;
        for (var frame : RING) frame.waiting = false;
        clock.close();
        clock = null;
    }

    private static final FrameGraphBuilder.Inspector EACH = new FrameGraphBuilder.Inspector() {
        @Override
        public void afterExecutePass(String name) {
            int index = numbered(name);
            if (now == null || index < 0 || now.passes >= MOST_PASSES) return;
            now.order[now.passes++] = index;
            mark(PASSES + index);
        }
    };

    // a pass is named after its chain and its place in it
    private static int numbered(String name) {
        try {
            int index = Integer.parseInt(name.substring(name.lastIndexOf('/') + 1));
            return index < MOST_PASSES ? index : -1;
        } catch (NumberFormatException other) {
            return -1;
        }
    }

    // a piece of work that never changes, timed beside the frame to know the clock the graphics card runs at
    public static void gauge(GraphicsResourceAllocator pool) {
        if (now == null || !Meter.running() && !Steady.gauging()) return;
        var game = net.minecraft.client.Minecraft.getInstance();
        var chain = game.getShaderManager().getPostChain(GAUGE_EFFECT, net.minecraft.client.renderer.LevelTargetBundle.MAIN_TARGETS);
        if (chain == null) return;
        mark(GAUGE);
        for (int time = Meter.times(); time > 0; time--) chain.process(net.minecraft.client.Minecraft.getInstance().gameRenderer.mainRenderTarget(), pool);
        mark(GAUGED);
    }

    // runs the shaders over the world, pass by pass under the clock while one is wanted
    public static void process(PostChain chain, RenderTarget main, GraphicsResourceAllocator pool) {
        if (now == null) {
            chain.process(main, pool);
            return;
        }
        var frame = new FrameGraphBuilder();
        var targets = PostChain.TargetBundle.of(PostChain.MAIN_TARGET_ID, frame.importExternal("main", main));
        chain.addToFrame(frame, main.width, main.height, targets);
        mark(POST);
        frame.execute(pool, EACH);
        mark(DONE);
    }
}
