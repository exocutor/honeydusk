package honeydusk.budget;

import honeydusk.HoneyduskOptions;
import honeydusk.Words;
import java.util.StringJoiner;

// holds the frame rate the player names: lowers what is seen least in small steps while frames take too long, and gives it back once there is room
public final class Steady {
    // what can be lowered, each in steps, and how far each step takes it
    private enum Knob {
        FAR("far", 1.0f, 1.3f, 1.6f, 2.0f),
        SPRITES("sprites", 1.0f, 0.75f, 0.5f, 0.3f),
        SIZE("size", 1.0f, 0.85f, 0.7f, 0.5f),
        SHADE("shade", 1.0f, 0.8f, 0.6f, 0.45f),
        CLOUDS("clouds", 1.0f, 0.0f),
        WORLD("world", 1.0f, 0.7f, 0.6f, 0.5f);

        final String name;
        final float[] stops;

        Knob(String name, float... stops) {
            this.name = name;
            this.stops = stops;
        }
    }

    // the order things are lowered in, what is seen least first
    private static final Knob[] LADDER = {Knob.FAR, Knob.SPRITES, Knob.SIZE, Knob.SHADE, Knob.WORLD, Knob.FAR, Knob.SIZE, Knob.CLOUDS, Knob.SPRITES, Knob.SHADE, Knob.WORLD,
            Knob.SIZE, Knob.FAR, Knob.SHADE, Knob.WORLD, Knob.SPRITES};

    // seconds one look at the load lasts, how many of them in a row must be too long, and how long there must be room before anything comes back
    private static final double LOOK = 0.4;
    private static final int TOO_LONG = 2;
    private static final double ROOM = 3.0, MUCH_ROOM = 1.5, MOST_ROOM = 60.0;
    // the share of the time for a frame that is filled when things are lowered, and that must stay free to give something back
    private static final double FULL = 0.97, FREE = 0.88, EMPTY = 0.72;
    // seconds after which a lowered thing that brought nothing is tried again
    private static final double FUTILE = 60.0;

    private static boolean active;
    private static final int[] stop = new int[Knob.values().length];
    private static final float[] shown = new float[Knob.values().length];
    // the rungs taken, in their order, with the load each was seen to save
    private static final int[] taken = new int[LADDER.length];
    private static final double[] gain = new double[LADDER.length];
    private static final long[] futile = new long[LADDER.length];
    private static int depth;
    private static long lookedAt, eased, roomSince, lastFrame;
    private static int frames, longLooks;
    private static double card, hand, gauge, gauges, between;
    // the least time the fixed piece of work took lately, which it takes at the card's full clock
    private static double best;
    private static double patience = ROOM;
    private static long returnedAt;
    // the load right before the last thing was given back
    private static double returnedFrom;
    private static boolean spent;
    // the rung whose saving is being looked at, and the load before it was taken
    private static int judged = -1;
    private static long judgedSince;
    private static double loadBefore, loadNow;
    private static boolean handBound;

    static {
        java.util.Arrays.fill(shown, 1.0f);
        java.util.Arrays.fill(gain, 0.02);
    }

    private Steady() {}

    private static float at(Knob knob) { return active ? shown[knob.ordinal()] : 1.0f; }

    // how many times nearer plants and far leaves are left out
    public static double far() { return Math.round(at(Knob.FAR) * 20.0) / 20.0; }

    public static float sprites() { return at(Knob.SPRITES); }

    // the images the shaders work on in between, as a share of their size
    public static float size() { return at(Knob.SIZE); }

    // how far the sun's shadows reach, in whole steps so the map is not drawn anew all the time
    public static int shade(int distance) {
        if (!active) return distance;
        return Math.max(Math.min(distance, 32), Math.round(distance * at(Knob.SHADE) / 4.0f) * 4);
    }

    // how solid the layers above the main clouds are, 0 when they are gone
    public static float clouds() { return at(Knob.CLOUDS); }

    // gathering the world's detail costs the same at every size, so a picture nearly as large as the screen would gain nothing
    static float world() {
        float share = Math.max(HoneyduskOptions.worldShare(), Math.round(at(Knob.WORLD) * 20.0f) / 20.0f);
        return share > 0.81f ? 1.0f : share;
    }

    static void rest() {
        if (!active) return;
        active = false;
        java.util.Arrays.fill(stop, 0);
        java.util.Arrays.fill(shown, 1.0f);
        java.util.Arrays.fill(futile, 0L);
        depth = longLooks = frames = 0;
        spent = false;
        lookedAt = roomSince = eased = lastFrame = returnedAt = 0L;
        card = hand = gauge = gauges = between = best = 0.0;
        patience = ROOM;
        judged = -1;
    }

    // whether the fixed piece of work is timed in this frame
    static boolean gauging() { return active && frames % 8 == 3; }

    static void take(Timing.Frame frame) {
        long now = System.nanoTime();
        if (!active) {
            active = true;
            lookedAt = now;
        }
        ease(now);
        if (lastFrame != 0L) between += Math.min(0.25, (now - lastFrame) / 1.0e9);
        lastFrame = now;
        frames++;
        card += frame.between(Timing.BEGIN, Timing.END);
        hand += frame.cpu;
        double fixed = frame.between(Timing.GAUGE, Timing.GAUGED);
        if (fixed > 0.0) {
            gauge += fixed;
            gauges++;
        }
        if ((now - lookedAt) / 1.0e9 < LOOK || frames < 6) return;
        look(now);
        lookedAt = now;
        frames = 0;
        card = hand = gauge = gauges = between = 0.0;
    }

    // everything moves to its new place over a while, down faster than back, so no step is seen as one
    private static void ease(long now) {
        float seconds = eased == 0L ? 0.0f : Math.min(0.1f, (now - eased) / 1.0e9f);
        eased = now;
        for (var knob : Knob.values()) {
            float goal = knob.stops[stop[knob.ordinal()]], from = shown[knob.ordinal()];
            if (knob == Knob.SIZE || knob == Knob.WORLD) shown[knob.ordinal()] = goal;
            else shown[knob.ordinal()] = from + Math.clamp(goal - from, -seconds * (knob == Knob.FAR ? 0.5f : 2.0f), seconds * (knob == Knob.FAR ? 2.0f : 0.5f));
        }
    }

    private static void look(long now) {
        double budget = 1000.0 / HoneyduskOptions.frameGoal(), span = between * 1000.0 / Math.max(1, frames);
        double onCard = card / frames, onHand = hand / frames;
        if (gauges > 0) {
            double fixed = gauge / gauges;
            best = best == 0.0 || fixed < best ? fixed : best + (fixed - best) * 0.01;
            // a card with little to do lowers its clock and fills the time that way, so the load is taken at its full clock
            onCard *= Math.min(1.0, best / fixed);
        }
        handBound = onHand > onCard;
        double load = Math.max(onCard, onHand) / budget, busy = Math.max(card / frames, onHand) / Math.max(0.1, span);
        loadNow = load;
        if (judged >= 0) {
            // a step takes a while to be seen whole, but far too long a frame does not wait for it
            if ((now - judgedSince) / 1.0e9 < (load > 1.1 ? 0.7 : 1.1)) return;
            judge(now, load);
            if (load < 1.1) return;
        }
        boolean over = span > budget * 1.03 && busy > 0.85 && load > FULL * 0.93 || load > FULL && span > budget * 0.99;
        if (over) {
            roomSince = 0L;
            longLooks++;
            if (longLooks < TOO_LONG && load < 1.25) return;
            // what was given back too early is asked for later next time
            if (returnedAt != 0L && (now - returnedAt) / 1.0e9 < 10.0 && returnedFrom > EMPTY) patience = Math.min(MOST_ROOM, patience * 2.0);
            returnedAt = 0L;
            double need = load - FREE, saved = 0.0;
            spent = false;
            // far too long takes several steps at once
            for (int each = 0; each < (load > 1.25 ? 4 : load > 1.1 ? 2 : 1) && saved < need; each++) {
                int rung = lower(now);
                if (rung < 0) {
                    spent = true;
                    break;
                }
                saved += gain[rung];
                if (each == 0) judged = rung;
                else judged = -1;
            }
            loadBefore = load;
            judgedSince = now;
            longLooks = 0;
            return;
        }
        longLooks = 0;
        spent = false;
        if (returnedAt != 0L && (now - returnedAt) / 1.0e9 > 30.0) patience = ROOM;
        if (depth == 0) return;
        double back = load + gain[taken[depth - 1]];
        if (back > FREE) {
            roomSince = 0L;
            return;
        }
        if (roomSince == 0L) roomSince = now;
        if ((now - roomSince) / 1.0e9 < (back < EMPTY ? MUCH_ROOM : patience)) return;
        raise(--depth);
        roomSince = now;
        returnedAt = now;
        returnedFrom = back;
    }

    // what a rung saved is remembered, and one that saved nothing is given back
    private static void judge(long now, double load) {
        double saved = loadBefore - load;
        gain[judged] += (Math.max(0.0, saved) - gain[judged]) * 0.5;
        if (saved < 0.004 && gain[judged] < 0.006 && depth > 0 && taken[depth - 1] == judged) {
            futile[judged] = now;
            raise(--depth);
        }
        judged = -1;
    }

    private static boolean possible(int rung, long now) {
        var knob = LADDER[rung];
        if (futile[rung] != 0L && (now - futile[rung]) / 1.0e9 < FUTILE) return false;
        if (stop[knob.ordinal()] + 1 >= knob.stops.length) return false;
        // the processor gains nothing from smaller images
        boolean spares = !handBound || knob == Knob.SPRITES || knob == Knob.FAR || knob == Knob.SHADE;
        return spares && switch (knob) {
            case FAR -> HoneyduskOptions.detailCulling() || HoneyduskOptions.farLeafCulling();
            case SPRITES -> HoneyduskOptions.visuals();
            case SIZE -> HoneyduskOptions.shaders();
            case SHADE -> HoneyduskOptions.sunShadows();
            case CLOUDS -> HoneyduskOptions.cloudLayers() && HoneyduskOptions.cloudCount() > 1;
            case WORLD -> HoneyduskOptions.worldScale() && knob.stops[stop[knob.ordinal()]] > HoneyduskOptions.worldShare() + 0.001f;
        };
    }

    private static int lower(long now) {
        for (int rung = 0; rung < LADDER.length; rung++) {
            boolean held = false;
            for (int each = 0; each < depth; each++) held |= taken[each] == rung;
            if (held || !possible(rung, now)) continue;
            stop[LADDER[rung].ordinal()]++;
            taken[depth++] = rung;
            return rung;
        }
        return -1;
    }

    private static void raise(int place) {
        var knob = LADDER[taken[place]];
        stop[knob.ordinal()] = Math.max(0, stop[knob.ordinal()] - 1);
    }

    // the line of the debug screen, or null while nothing is held
    public static String line() {
        if (!active) return null;
        var parts = new StringJoiner(", ");
        for (var knob : Knob.values()) {
            float value = shown[knob.ordinal()];
            if (Math.abs(value - 1.0f) < 0.01f) continue;
            float share = knob == Knob.FAR ? 1.0f / value : value;
            parts.add(knob.name + " " + Math.round(share * 100.0f) + "%");
        }
        String load = "Keeping " + HoneyduskOptions.frameGoal() + " fps, " + (handBound ? "processor" : "graphics card") + " " + Math.round(loadNow * 100.0) + "% full";
        return load + (parts.length() == 0 ? ", nothing lowered" : ", lowered " + parts) + (spent ? ", nothing left to lower" : "");
    }
}
