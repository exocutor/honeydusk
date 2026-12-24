package honeydusk.budget;

import honeydusk.HoneyduskOptions;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// the richest look that still keeps to a frame rate on this PC, worked out from what was measured
public final class Fit {
    // which switches to set, the frame rate they should give, and how small the world would have to be drawn where even the leanest look falls short, else 0
    public record Look(Map<String, Boolean> sets, long frames, boolean fits, int share) {}

    // what each effect gives the picture, by which it is weighed against its cost
    private static final Map<String, Double> WORTH = Map.ofEntries(Map.entry("ambient-occlusion", 9.0), Map.entry("bloom", 8.0), Map.entry("light-shafts", 7.0), Map.entry("color-grading", 6.0),
            Map.entry("sun-shadows", 10.0), Map.entry("cloud-shadows", 5.0), Map.entry("antialiasing", 4.0), Map.entry("heat-haze", 2.0), Map.entry("depth-of-field", 2.0),
            Map.entry("colored-light", 7.0), Map.entry("dynamic-lights", 7.0), Map.entry("cloud-layers", 6.0), Map.entry("cloud-stroke", 2.0), Map.entry("sky-glow", 6.0),
            Map.entry("starry-sky", 4.0), Map.entry("aurora", 4.0), Map.entry("skin-layers", 3.0), Map.entry(Meter.SPRITES, 9.0));
    // what the shaders bring by themselves, whole and lean
    private static final double WORTH_FULL = 22.0, WORTH_FAST = 16.0;
    // what only the shaders draw, and what only the full ones do
    private static final Set<String> SHADED = Set.of("ambient-occlusion", "bloom", "light-shafts", "color-grading", "sun-shadows", "cloud-shadows", "antialiasing", "heat-haze", "depth-of-field", "colored-light");
    private static final Set<String> FULL = Set.of("bloom", "light-shafts", "antialiasing", "heat-haze", "depth-of-field");
    // the part of a frame's time that is planned with, the rest is for what comes along
    private static final double PLANNED = 0.92;

    private enum Pipe { FULL, FAST, NONE }

    private Fit() {}

    private static double card(String key) {
        var cost = Costs.of(key);
        return cost != null && cost.cardSure() ? cost.card() : 0.0;
    }

    private static double hand(String key) {
        var cost = Costs.of(key);
        return cost != null && cost.handSure() ? cost.hand() : 0.0;
    }

    private static boolean on(String key) { return key.equals(Meter.SPRITES) || Costs.was(key); }

    private static boolean runs(String key, Pipe pipe) { return !SHADED.contains(key) || pipe == Pipe.FULL || pipe == Pipe.FAST && !FULL.contains(key); }

    // whether an effect that was measured is at work right now, the shaders as a whole left out for their parts are told one by one
    static boolean seen(String key) {
        if (key.equals(Meter.SPRITES)) return HoneyduskOptions.visuals();
        return HoneyduskOptions.keys().contains(key) && HoneyduskOptions.get(key) && !key.equals("shaders") && !key.equals("world-scale")
                && runs(key, !HoneyduskOptions.shaders() ? Pipe.NONE : HoneyduskOptions.fastShaders() ? Pipe.FAST : Pipe.FULL);
    }

    private static double shaders(Pipe pipe) { return pipe == Pipe.NONE ? 0.0 : Math.max(0.0, card(pipe == Pipe.FULL ? Costs.FULL_BASE : Costs.FAST_BASE)); }

    private static Pipe worn() { return !Costs.was("shaders") ? Pipe.NONE : Costs.was("fast-shaders") ? Pipe.FAST : Pipe.FULL; }

    // the time a frame takes with a set of effects, on the card and on the processor
    private static double[] time(Set<String> kept, Pipe pipe) {
        double card = Costs.card() - shaders(worn()) + shaders(pipe), hand = Costs.hand();
        for (String key : WORTH.keySet()) {
            boolean now = on(key) && runs(key, worn()), then = kept.contains(key) && runs(key, pipe);
            if (now == then) continue;
            card += then ? card(key) : -card(key);
            hand += then ? hand(key) : -hand(key);
        }
        return new double[] {Math.max(0.1, card), Math.max(0.1, hand)};
    }

    public static Look pick(int goal) {
        double budget = 1000.0 / goal * PLANNED;
        Set<String> best = null;
        Pipe pipe = Pipe.NONE;
        double most = -1.0;
        for (var each : Pipe.values()) {
            var kept = new HashSet<String>();
            // what was never measured stays as the player has it
            for (String key : WORTH.keySet()) if (Costs.of(key) != null && runs(key, each)) kept.add(key);
            double[] took = time(kept, each);
            while (Math.max(took[0], took[1]) > budget && !kept.isEmpty()) {
                int side = took[0] >= took[1] ? 0 : 1;
                String worst = null;
                double dearest = 0.0;
                for (String key : kept) {
                    double dear = (side == 0 ? card(key) : hand(key)) / WORTH.get(key);
                    if (dear > dearest) {
                        dearest = dear;
                        worst = key;
                    }
                }
                if (worst == null) break;
                kept.remove(worst);
                took = time(kept, each);
            }
            if (Math.max(took[0], took[1]) > budget && (each != Pipe.NONE || best != null)) continue;
            double worth = each == Pipe.FULL ? WORTH_FULL : each == Pipe.FAST ? WORTH_FAST : 0.0;
            for (String key : kept) worth += WORTH.get(key);
            if (worth <= most) continue;
            most = worth;
            best = kept;
            pipe = each;
        }
        var sets = new LinkedHashMap<String, Boolean>();
        sets.put("shaders", pipe != Pipe.NONE);
        if (pipe != Pipe.NONE) sets.put("fast-shaders", pipe == Pipe.FAST);
        for (String key : WORTH.keySet()) {
            if (key.equals(Meter.SPRITES)) {
                if (!best.contains(key)) for (String each : Costs.SPRITES) sets.put(each, false);
            } else if (Costs.of(key) != null && runs(key, pipe)) {
                sets.put(key, best.contains(key));
            }
        }
        double[] took = time(best, pipe);
        double frame = Math.max(took[0], took[1]);
        return new Look(sets, Math.round(1000.0 / frame), frame <= budget * 1.001, frame > budget && took[0] > took[1] && took[1] <= budget ? share(took[0], budget) : 0);
    }

    // the share of its size the world would have to be drawn at, from what drawing it smaller was measured to save
    private static int share(double took, double budget) {
        double saved = -card("world-scale") / (1.0 - Meter.TRIAL_SHARE * Meter.TRIAL_SHARE);
        if (saved <= 0.0) return 0;
        double left = 1.0 - (took - budget) / saved;
        int share = left <= 0.0 ? 0 : (int) Math.floor(Math.sqrt(left) * 20.0) * 5;
        return share < 50 ? 0 : Math.min(95, share);
    }

    static List<String> changed(Look look) { return look.sets.entrySet().stream().filter(each -> HoneyduskOptions.get(each.getKey()) != each.getValue()).map(Map.Entry::getKey).toList(); }
}
