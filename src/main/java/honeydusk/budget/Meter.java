package honeydusk.budget;

import honeydusk.HoneyduskOptions;
import honeydusk.visuals.PostShaders;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

// finds what each effect costs here and now: it is left out of a few frames and taken in again, over and over,
// and the frames with it are held against their neighbours without it
public final class Meter {
    // the shaders with every pass in them, loaded beside the ones in use
    public static final Identifier FULL = Identifier.fromNamespaceAndPath("honeydusk", "measure"), FAST = Identifier.fromNamespaceAndPath("honeydusk", "measure_fast");
    // the sprites of all the small effects share one draw
    static final String SPRITES = "sprites";
    private static final long SECOND = 1_000_000_000L;
    private static final int WARM = 45, ROUNDS = 5;
    // how small the world is drawn to see what that saves
    static final float TRIAL_SHARE = 0.5f;

    private static long least() { return Long.getLong("honeydusk.measure-seconds", 15L) * SECOND; }

    // where an effect's work is done: anywhere in the frame, in the last pass over the picture, in passes of its own as well, or in the light's map
    private enum Place { FRAME, SHADE, PASSES, CAST, PIPELINE, SCALE }

    private record Item(String key, Place place, boolean full, boolean on, boolean lent, Set<String> passes) {}

    static final class Slot {
        final Item item;
        final boolean full;
        int frames, skip = 1;
        double gpu, cpu, shade, gauge, cast, post;
        final double[] passes = new double[Timing.MOST_PASSES];
        Slot before, after;

        Slot(Item item, boolean full) {
            this.item = item;
            this.full = full;
        }

        double over(double sum) { return frames == 0 ? 0.0 : sum / frames; }
    }

    private static final Map<Boolean, List<String>> STAGES = new HashMap<>();
    private static Meter now;
    private static String muted;

    private final List<Item> items = new ArrayList<>();
    private final List<Slot> slots = new ArrayList<>();
    private final Random random = new Random(7L);
    private final boolean own;
    private final long began = System.nanoTime();
    private long measured;
    private final long least = least();
    private int warm, round, at, left, times = 1, length = 3;
    private List<Slot> plan = List.of();
    private Slot slot;
    private double pace = 10.0;
    private final Runnable done;

    private Meter(Runnable done) {
        this.done = done;
        own = !HoneyduskOptions.fastShaders() && HoneyduskOptions.shaders();
        gather();
        slot = new Slot(null, own);
    }

    // the chains the measuring runs, with every pass built in
    public static String chain(boolean fast) {
        String json = PostShaders.chain(fast, true);
        var names = new ArrayList<String>();
        for (var found = Pattern.compile("honeydusk:post/([a-z]+)\"").matcher(json); found.find(); ) names.add(found.group(1));
        STAGES.put(!fast, names);
        return json;
    }

    // a fixed piece of work, by how long it takes the clock the graphics card runs at is known
    public static String gaugeChain() {
        return "{\"targets\":{\"g\":{\"width\":384,\"height\":384,\"persistent\":true}},\"passes\":[{\"vertex_shader\":\"" + PostShaders.QUAD
                + "\",\"fragment_shader\":\"honeydusk:post/gauge\",\"inputs\":[],\"output\":\"g\"}]}";
    }

    public static boolean running() { return now != null; }

    public static boolean start(Runnable done) {
        if (now != null || Minecraft.getInstance().level == null) return false;
        Steady.rest();
        now = new Meter(done);
        return true;
    }

    // everything goes back to where the player has it, whether the measuring came to its end or not
    public static void stop() {
        if (now == null) return;
        now = null;
        muted = null;
        HoneyduskOptions.giveBack();
        Timing.stop();
    }

    // how far it has come, 0 to 1
    public static float progress() {
        var meter = now;
        if (meter == null) return 1.0f;
        return meter.measured == 0L ? 0.02f : Math.min(1.0f, 0.05f + 0.95f * (System.nanoTime() - meter.measured) / meter.least);
    }

    static String current() { return now == null || now.slot.item == null ? null : now.slot.item.key; }

    public static boolean full() { return now != null && now.slot.full; }

    public static Identifier effect() { return full() ? FULL : FAST; }

    // a paused world keeps the sun still, so its map is drawn anew as often as a moving one asks for it
    public static boolean sunMoves(long since) { return now != null && since > 670_000_000L; }

    // whether an effect is left out of the frame being drawn, for those that would need a while to come and go by their switch
    public static boolean mutes(String key) { return muted != null && muted.equals(key); }

    static float share() { return now.slot.item != null && now.slot.item.place == Place.SCALE ? TRIAL_SHARE : 1.0f; }

    // how often the fixed piece of work is done in a frame
    static int times() { return now == null ? 1 : now.times; }

    private void gather() {
        boolean post = HoneyduskOptions.visuals();
        for (String key : List.of("face-culling", "far-leaf-culling", "detail-culling")) switched(key, Place.FRAME, own, Set.of());
        if (!post) return;
        for (String key : List.of("sky-glow", "starry-sky", "skin-layers")) switched(key, Place.FRAME, own, Set.of());
        for (String key : List.of("cloud-layers", "aurora")) if (HoneyduskOptions.get(key)) switched(key, Place.FRAME, own, Set.of());
        if (HoneyduskOptions.cloudLayers()) switched("cloud-stroke", Place.FRAME, own, Set.of());
        muted(SPRITES, Place.FRAME, own);
        if (HoneyduskOptions.dynamicLights()) muted("dynamic-lights", Place.FRAME, own);
        if (HoneyduskOptions.shaders() && HoneyduskOptions.coloredLight()) muted("colored-light", Place.SHADE, own);
        if (HoneyduskOptions.sunShadows()) muted("sun-shadows", Place.CAST, own);
        switched("cloud-shadows", Place.SHADE, own, Set.of());
        if (honeydusk.visuals.FrameCamera.medium == net.minecraft.world.level.material.FogType.WATER) switched("underwater", Place.SHADE, own, Set.of());
        switched("ambient-occlusion", Place.PASSES, own, Set.of("ssao", "aoblur"));
        switched("bloom", Place.PASSES, true, Set.of("glow", "down", "glowsum"));
        switched("light-shafts", Place.PASSES, true, Set.of("shaftcast", "shaftblur"));
        switched("depth-of-field", Place.PASSES, true, Set.of("dof"));
        for (String key : List.of("antialiasing", "color-grading")) switched(key, Place.SHADE, true, Set.of());
        if (HoneyduskOptions.get("heat-haze")) switched("heat-haze", Place.SHADE, true, Set.of());
        items.add(new Item("fast-shaders", Place.PIPELINE, !own, HoneyduskOptions.fastShaders(), false, Set.of()));
        items.add(new Item("world-scale", Place.SCALE, own, false, false, Set.of()));
    }

    private void switched(String key, Place place, boolean full, Set<String> passes) { items.add(new Item(key, place, full, HoneyduskOptions.get(key), true, passes)); }

    private void muted(String key, Place place, boolean full) { items.add(new Item(key, place, full, true, false, Set.of())); }

    // the slots of one round: each effect in a new order between frames as they are
    private List<Slot> deal() {
        var order = new ArrayList<>(items);
        Collections.shuffle(order, random);
        order.sort(java.util.Comparator.comparing(item -> item.full != own));
        var dealt = new ArrayList<Slot>();
        Slot last = null;
        for (var item : order) {
            boolean base = item.place == Place.PIPELINE ? own : item.full;
            if (last == null || last.full != base) {
                last = new Slot(null, base);
                last.skip = 2;
                dealt.add(last);
            }
            var tried = new Slot(item, item.full);
            var next = new Slot(null, base);
            if (item.place == Place.PIPELINE) tried.skip = next.skip = 2;
            tried.before = last;
            tried.after = next;
            dealt.add(tried);
            dealt.add(next);
            last = next;
        }
        return dealt;
    }

    // the slot the coming frame belongs to, with the effect of that slot turned over
    static Object next() {
        var meter = now;
        if (Timing.unusable()) {
            meter.leave();
            return null;
        }
        if (meter.measured == 0L) {
            if (++meter.warm < WARM * 2) return meter.slot = new Slot(null, meter.warm % 8 < 4 == meter.own);
            meter.measured = System.nanoTime();
            meter.length = (int) Math.max(2, Math.min(12, Math.round(30.0 / Math.max(1.0, meter.pace))));
        }
        if (--meter.left > 0) return meter.slot;
        if (meter.at >= meter.plan.size()) {
            long spent = System.nanoTime() - meter.measured;
            if (spent > meter.least && meter.round >= ROUNDS || spent > meter.least * 2L) {
                meter.finish();
                return null;
            }
            meter.plan = meter.deal();
            meter.at = 0;
            meter.round++;
        }
        meter.turn(meter.plan.get(meter.at++));
        return meter.slot;
    }

    private void turn(Slot coming) {
        HoneyduskOptions.giveBack();
        muted = null;
        slot = coming;
        left = coming.skip + length;
        slots.add(coming);
        var item = coming.item;
        if (item == null) return;
        if (item.lent) HoneyduskOptions.lend(item.key, !item.on);
        else if (item.place != Place.PIPELINE && item.place != Place.SCALE) muted = item.key;
    }

    static void take(Timing.Frame frame) {
        if (now == null || !(frame.tag instanceof Slot slot)) return;
        double gauge = frame.between(Timing.GAUGE, Timing.GAUGED);
        if (now.measured == 0L) {
            now.pace += (Math.max(frame.between(Timing.BEGIN, Timing.END), frame.cpu) - now.pace) * 0.2;
            // the fixed piece of work is long enough to be timed well on any card, and short beside the frame
            if (now.warm % 6 == 0 && gauge > 0.0 && gauge < 0.08 && now.times < 16) now.times *= 2;
            return;
        }
        if (slot.skip > 0) {
            slot.skip--;
            return;
        }
        slot.frames++;
        slot.gpu += frame.between(Timing.BEGIN, Timing.END);
        slot.cpu += frame.cpu;
        slot.gauge += gauge;
        slot.cast += frame.between(Timing.CAST, Timing.CASTED);
        slot.post += frame.between(Timing.POST, Timing.DONE);
        var stages = STAGES.get(slot.full);
        for (int place = 0; place < frame.passes; place++) {
            int index = frame.order[place];
            double took = frame.pass(index);
            slot.passes[index] += took;
            if (stages != null && index < stages.size() && (stages.get(index).equals("composite") || stages.get(index).equals("lite"))) slot.shade += took;
        }
    }

    // an effect against the frames before and after it, with the card's clock evened out
    private Spread against(Item item, java.util.function.ToDoubleFunction<Slot> what, double clock, boolean card) {
        var found = new double[slots.size()];
        int count = 0;
        for (var each : slots) {
            if (each.item != item || each.frames == 0 || each.before.frames == 0 || each.after.frames == 0) continue;
            double with = even(each, what, clock, card), without = (even(each.before, what, clock, card) + even(each.after, what, clock, card)) * 0.5;
            found[count++] = item.on ? without - with : with - without;
        }
        return Spread.of(found, count);
    }

    private static double even(Slot slot, java.util.function.ToDoubleFunction<Slot> what, double clock, boolean card) {
        double value = slot.over(what.applyAsDouble(slot));
        return card && clock > 0.0 && slot.gauge > 0.0 ? value * clock / slot.over(slot.gauge) : value;
    }

    // what a value came to in the frames as they are
    private Spread usual(boolean full, java.util.function.ToDoubleFunction<Slot> what, double clock, boolean card) {
        var found = new double[slots.size()];
        int count = 0;
        for (var each : slots) if ((each.item == null || each.item.place == Place.PIPELINE) && each.full == full && each.frames > 0) found[count++] = even(each, what, clock, card);
        return Spread.of(found, count);
    }

    // what a value came to in the frames with an effect turned over
    private Spread within(Item item, java.util.function.ToDoubleFunction<Slot> what, double clock) {
        var found = new double[slots.size()];
        int count = 0;
        for (var each : slots) if (each.item == item && each.frames > 0) found[count++] = even(each, what, clock, true);
        return Spread.of(found, count);
    }

    private static java.util.function.ToDoubleFunction<Slot> passes(boolean full, Set<String> wanted) {
        var stages = STAGES.getOrDefault(full, List.of());
        return slot -> {
            double sum = 0.0;
            for (int index = 0; index < Math.min(stages.size(), slot.passes.length); index++) if (wanted.contains(stages.get(index))) sum += slot.passes[index];
            return sum;
        };
    }

    // what the passes of effects that are switched off take, which only the measuring runs
    private double idle(boolean full, double clock) {
        double sum = 0.0;
        for (var item : items) if (!item.on && !item.passes.isEmpty()) sum += usual(full, passes(full, item.passes), clock, true).middle();
        return sum;
    }

    private void finish() {
        var gauges = new double[slots.size()];
        int count = 0;
        for (var each : slots) if (each.frames > 0 && each.gauge > 0.0) gauges[count++] = each.over(each.gauge);
        double clock = Spread.middleOf(gauges, count);
        var costs = new HashMap<String, Costs.Cost>();
        for (var item : items) {
            Spread card;
            switch (item.place) {
                case SHADE -> card = against(item, slot -> slot.shade, clock, true);
                case PASSES -> card = against(item, slot -> slot.shade, clock, true).plus(
                        item.on ? usual(item.full, passes(item.full, item.passes), clock, true) : within(item, passes(item.full, item.passes), clock));
                case CAST -> card = against(item, slot -> slot.gpu - slot.cast, clock, true).plus(usual(item.full, slot -> slot.cast, clock, true));
                case PIPELINE -> card = against(item, slot -> slot.post, clock, true);
                default -> card = against(item, slot -> slot.gpu, clock, true);
            }
            var hand = against(item, slot -> slot.cpu, clock, false);
            costs.put(item.key, new Costs.Cost(card.middle(), card.give(), hand.middle(), hand.give()));
        }
        // the frame as the player has it is without the fixed work and without the passes only the measuring runs
        double idle = idle(own, clock);
        var shaders = usual(own, slot -> slot.post, clock, true);
        double card = usual(own, slot -> slot.gpu - slot.gauge, clock, true).middle() - (HoneyduskOptions.shaders() ? idle : shaders.middle());
        costs.put("shaders", new Costs.Cost(shaders.middle() - idle, shaders.give(), 0.0, Spread.UNKNOWN));
        for (boolean full : new boolean[] {true, false}) {
            var post = usual(full, slot -> slot.post, clock, true);
            double base = post.middle() - idle(full, clock);
            for (var item : items) if (item.on && item.place != Place.FRAME && item.place != Place.CAST && costs.get(item.key).cardSure() && (full || !item.full)) base -= costs.get(item.key).card();
            costs.put(full ? Costs.FULL_BASE : Costs.FAST_BASE, new Costs.Cost(Math.max(0.0, base), post.give(), 0.0, Spread.UNKNOWN));
        }
        // the lean shaders are held against the full ones as the player has those, not as the measuring runs them
        var lean = costs.get("fast-shaders");
        if (lean != null) costs.put("fast-shaders", new Costs.Cost(lean.card() + idle(true, clock) - idle(false, clock), lean.cardGive(), lean.hand(), lean.handGive()));
        Costs.keep(costs, card, usual(own, slot -> slot.cpu, clock, false).middle());
        honeydusk.Honeydusk.LOG.info("Measured {} effects in {} rounds, frame {} ms on the card, {} ms on the processor, fixed work {} ms from {} to {}", items.size(), round,
                Costs.number(card, 3), Costs.number(Costs.hand(), 3), Costs.number(clock, 4), Costs.number(java.util.Arrays.stream(gauges, 0, count).min().orElse(0.0), 4),
                Costs.number(java.util.Arrays.stream(gauges, 0, count).max().orElse(0.0), 4));
        leave();
    }

    private void leave() {
        stop();
        if (done != null) done.run();
    }
}
