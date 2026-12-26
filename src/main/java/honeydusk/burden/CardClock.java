package honeydusk.burden;

import com.mojang.renderpearl.api.commands.RenderPass;
import honeydusk.Honeydusk;
import honeydusk.budget.GpuClock;
import java.util.concurrent.ThreadLocalRandom;

// marks in the card's line of work, each the moment it goes over to another owner
public final class CardClock {
    // frames that may be on their way through the card at once, and the marks one of them can hold
    private static final int KEPT = 6, MARKS = 640;

    private static final class Frame {
        final int first;
        final Object[] owners = new Object[MARKS];
        int count;
        boolean waiting, fine;

        Frame(int first) { this.first = first; }
    }

    private static final Frame[] RING = new Frame[KEPT];
    private static GpuClock clock;
    private static boolean unusable;
    private static Frame now;
    private static boolean wanted;
    private static int turn;
    private static Object owner = Ledger.REST;
    // the pass that is being filled, marks inside of it have to go through it
    private static RenderPass pass;
    // nanoseconds of whole frames on the card
    static double whole;

    private CardClock() {}

    public static boolean on() { return now != null; }

    // whether single draws are told apart in this frame
    public static boolean fine() { return now != null && now.fine; }

    static boolean known() { return !unusable && Ledger.cardFrames > 0.5; }

    // a frame begins, some of them carry marks
    static void next() {
        wanted = !unusable && (Ledger.fine || ThreadLocalRandom.current().nextInt(4) == 0);
        collect();
    }

    public static void begin() {
        now = null;
        Shares.sent();
        if (!wanted) return;
        Thing before = Ledger.turn(Ledger.OWN);
        try {
            if (clock == null) {
                clock = new GpuClock(KEPT * MARKS);
                for (int each = 0; each < KEPT; each++) RING[each] = new Frame(each * MARKS);
            }
            var next = RING[turn];
            // the card is more frames behind than are kept, so this one goes without
            if (!next.waiting) {
                turn = (turn + 1) % KEPT;
                next.count = 0;
                next.fine = Ledger.fine;
                now = next;
                owner = null;
                pass = null;
                turn(Ledger.REST);
            }
        } catch (RuntimeException refused) {
            unusable = true;
            now = null;
            Honeydusk.LOG.warn("The graphics card's clock cannot be read: {}", refused.toString());
        }
        Ledger.turn(before);
    }

    public static void enter(RenderPass filled) { pass = filled; }

    public static void leave() { pass = null; }

    // the game draws creatures, blocks and particles from here on, and up to there
    public static void things(RenderPass filled) {
        if (now == null) return;
        pass = filled;
        turn(Ledger.THINGS);
    }

    public static void rest(RenderPass filled) {
        if (now == null) return;
        pass = filled;
        turn(Ledger.REST);
        pass = null;
    }

    // from here on the card works for somebody else
    public static Object turn(Object to) {
        Object from = owner;
        if (now == null || to == from || now.count >= MARKS - 1) return from;
        owner = to;
        write(to);
        return from;
    }

    private static void write(Object to) {
        Thing before = Ledger.turn(Ledger.OWN);
        now.owners[now.count] = to;
        clock.write(pass, now.first + now.count++);
        Ledger.turn(before);
    }

    public static void end() {
        if (now == null) return;
        pass = null;
        write(null);
        now.waiting = true;
        now = null;
    }

    // takes in the frames the card is done with, the oldest first
    private static void collect() {
        if (clock == null) return;
        for (int each = 0; each < KEPT; each++) {
            var frame = RING[(turn + each) % KEPT];
            if (!frame.waiting) continue;
            if (clock.read(frame.first + frame.count - 1) < 0L) return;
            frame.waiting = false;
            take(frame);
        }
    }

    private static void take(Frame frame) {
        long from = clock.read(frame.first), first = from;
        for (int mark = 0; mark < frame.count - 1; mark++) {
            long to = clock.read(frame.first + mark + 1);
            double length = Math.max(0L, to - from);
            from = to;
            Object held = frame.owners[mark];
            frame.owners[mark] = null;
            if (held instanceof Shares shares) {
                if (!shares.give(length)) Ledger.THINGS.carded += length;
            } else if (held instanceof Thing thing) {
                thing.carded += length;
            }
        }
        boolean usable = from > first && from - first < 1_000_000_000L;
        if (usable) {
            if (frame.fine) {
                Ledger.fineCardFrames++;
            } else {
                Ledger.cardFrames++;
                whole += from - first;
            }
        }
        for (int each = 0; each < Ledger.ACCOUNTS.length; each++) {
            Thing account = Ledger.ACCOUNTS[each];
            if (usable) {
                if (frame.fine) account.card += account.carded;
                else Ledger.CALM_CARD[each] += account.carded;
            }
            account.carded = 0.0;
        }
        if (!frame.fine) return;
        for (Thing thing : Ledger.ALL) {
            if (usable) thing.card += thing.carded;
            thing.carded = 0.0;
        }
    }

    static void fade(double fade) {
        Ledger.cardFrames *= fade;
        Ledger.fineCardFrames *= fade;
        whole *= fade;
        for (int each = 0; each < Ledger.CALM_CARD.length; each++) Ledger.CALM_CARD[each] *= fade;
        for (Thing account : Ledger.ACCOUNTS) account.card *= fade;
        for (Thing thing : Ledger.ALL) thing.card *= fade;
    }

    static void stop() {
        now = null;
        whole = 0.0;
        if (clock != null) clock.close();
        clock = null;
    }
}
