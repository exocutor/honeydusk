package honeydusk.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.GpuFence;
import honeydusk.HoneyduskOptions;
import honeydusk.burden.Ledger;
import net.minecraft.client.Minecraft;

// when a frame begins: at even steps, and never long before the graphics card can take it
public final class FramePace {
    // how long before the card falls idle a frame should be ready for it
    private static final long SPARE = 300_000L;
    private static final long LOOK = 1_000_000L, LEAD_MOST = 2_000_000L, CROWD = 500_000L;
    // the game counts its time in whole milliseconds
    private static final long TICK_GRAIN = 1_000_000L;

    // the frame handed over last, done when the card has drawn it
    private static GpuFence last, before;
    private static boolean waits;
    // when the frame in work began, when it was handed over, and when the card began to draw the one before it
    private static long begun, handed, drawing;
    private static int kind;
    // the processor's time from the reading of the input to the hand-over, for a frame without a tick of the game and for one with it
    private static final Span[] OWN = {new Span(), new Span()};
    private static final Span CARD = new Span();
    private static long step, lead = 100_000L;
    // how long the frame has waited for the screen, and since when it does
    private static long screen, screenSince;
    private static int crowded;
    private static long rateRead;
    private static float rate;

    private FramePace() {}

    // called before the game reads keys and mouse
    public static void beforeInput() {
        if (Ledger.on) Ledger.turn(Ledger.LIMIT);
        if (HoneyduskOptions.quickResponse() && Minecraft.getInstance().options.enableVsync().get()) belowScreen();
        if (Ledger.on) Ledger.turn(Ledger.WAIT);
        long tick = nextTick();
        if (HoneyduskOptions.quickResponse() && last != null && !last.awaitCompletion(0L)) {
            long due = due(0), left;
            // a frame with a tick begins earlier, and one that a tick would make late begins right before the tick is due
            if (tick <= due) due = tick <= due(1) ? due(1) : Math.max(due(1), tick - TICK_GRAIN);
            while ((left = due - System.nanoTime()) > 0L) {
                // now and then a look whether the card is done sooner, only the last stretch has to end on time
                if (left > LOOK + lead) WindowLibrary.sleep(LOOK);
                else until(due);
                if (last.awaitCompletion(0L)) {
                    CARD.take(System.nanoTime() - drawing);
                    break;
                }
            }
        }
        if (Ledger.on) Ledger.turn(Ledger.REST);
        begun = System.nanoTime();
        kind = tick <= begun ? 1 : 0;
        screen = screenSince = 0L;
    }

    // when a frame of this kind has to begin to be handed over just before the card falls idle
    private static long due(int kind) {
        return drawing + (long) (CARD.usual - CARD.swing - OWN[kind].usual - OWN[kind].swing) - SPARE;
    }

    // a little slower than the screen no finished pictures line up before it, and a line that is there runs dry
    private static void belowScreen() {
        long now = System.nanoTime();
        if (now - rateRead > 2_000_000_000L) {
            rateRead = now;
            rate = WindowLibrary.screenRate();
        }
        if (rate < 20.0f) return;
        crowded = screen > CROWD ? 20 : Math.max(0, crowded - 1);
        until(begun + (long) (1.0e9 / rate * (crowded > 0 ? 1.04 : 1.003)));
    }

    public static void screenAsked() {
        if (Ledger.on) Ledger.turn(Ledger.WAIT);
        screenSince = System.nanoTime();
    }

    public static void screenReady() {
        if (screenSince != 0L) screen += System.nanoTime() - screenSince;
        screenSince = 0L;
        if (Ledger.on) Ledger.turn(Ledger.REST);
    }

    public static void beforeSubmit() {
        handed = System.nanoTime();
        OWN[kind].take(handed - begun - screen);
        if (before != null) before.close();
        before = last;
        waits = before != null && !before.awaitCompletion(0L);
        last = HoneyduskOptions.quickResponse() ? RenderSystem.getDevice().createCommandEncoder().createFence() : null;
        if (Ledger.on) Ledger.turn(Ledger.WAIT);
    }

    // goes on once the frame before is drawn, so that one at most waits in line
    public static void afterSubmit() {
        screenReady();
        if (last == null) return;
        if (Ledger.on) Ledger.turn(Ledger.WAIT);
        if (waits) before.awaitCompletion(1_000_000_000L);
        long now = System.nanoTime();
        if (waits) CARD.take(now - drawing);
        else CARD.most(handed - drawing);
        drawing = waits ? now : handed;
        if (Ledger.on) Ledger.turn(Ledger.REST);
    }

    // keeps the frames at even steps, at so many a second
    public static void limit(int limit) {
        long length = 1_000_000_000L / limit, now = System.nanoTime();
        step = Math.max(step + length, now);
        if (step - now > length) step = now + length;
        // a frame with a tick has more to do, it begins earlier so that its picture is not late, but never before the tick is due
        until(step - (long) Math.max(0.0, Math.min(Math.min(sinceTick(step), length / 2.0), OWN[1].usual - OWN[0].usual)));
    }

    // how long before this moment the last tick is due, nothing if none is until then
    private static long sinceTick(long moment) {
        long since = moment - nextTick() - TICK_GRAIN;
        // at a very low limit several ticks fall into one frame
        return since <= 0L ? 0L : since % Math.max(1L, (long) (Minecraft.getInstance().level.tickRateManager().millisecondsPerTick() * 1.0e6));
    }

    // when the game will next find a tick due, never without a world
    private static long nextTick() {
        var game = Minecraft.getInstance();
        if (game.level == null) return begun + Long.MAX_VALUE / 2;
        return begun + (long) ((1.0 - game.getDeltaTracker().getGameTimeDeltaPartialTick(true)) * game.level.tickRateManager().millisecondsPerTick() * 1.0e6);
    }

    // waits for a moment to the point, asleep for nearly all of it
    private static void until(long moment) {
        long left;
        while ((left = moment - System.nanoTime()) > 0L) {
            if (left <= lead) {
                Thread.onSpinWait();
                continue;
            }
            long asked = left - lead, from = System.nanoTime();
            WindowLibrary.sleep(asked);
            // the thread wakes as much earlier as the system has lately woken it late
            long late = Math.max(0L, System.nanoTime() - from - asked) + 10_000L;
            lead = Math.min(LEAD_MOST, late > lead ? late : lead + (late - lead) / 32L);
        }
    }

    // a length of time that changes from frame to frame: the usual one, and how far it strays
    private static final class Span {
        double usual, swing;

        void take(double length) {
            if (usual == 0.0) usual = length;
            double off = Math.min(length, usual * 3.0 + 1.0e6) - usual;
            usual += off * 0.15;
            swing += (Math.abs(off) - swing) * 0.1;
        }

        void most(double length) { if (usual > length) usual = length; }
    }
}
