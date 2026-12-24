package honeydusk.budget;

import java.util.Arrays;

// a middle value of many, and how far the true one may lie from it nineteen times out of twenty
record Spread(double middle, double give) {
    // so wide a span that nothing is known
    static final double UNKNOWN = 1.0e6;
    // how much wider the span is for few values, by their number less one
    private static final double[] FEW = {12.7, 12.7, 4.30, 3.18, 2.78, 2.57, 2.45, 2.36, 2.31, 2.26, 2.23, 2.20, 2.18, 2.16, 2.14, 2.13};

    // a tenth of the values at either end counts as its neighbour, so one hitch does not carry the result
    static Spread of(double[] values, int count) {
        if (count < 2) return new Spread(count == 1 ? values[0] : 0.0, UNKNOWN);
        var sorted = Arrays.copyOf(values, count);
        Arrays.sort(sorted);
        int cut = count < 5 ? 0 : Math.max(1, count / 10);
        for (int each = 0; each < cut; each++) {
            sorted[each] = sorted[cut];
            sorted[count - 1 - each] = sorted[count - 1 - cut];
        }
        double middle = Arrays.stream(sorted).average().orElse(0.0), off = 0.0;
        for (double each : sorted) off += (each - middle) * (each - middle);
        int free = count - 1 - 2 * cut;
        double wide = Math.sqrt(off / (count - 1)) * (count - 1) / Math.max(1, free) / Math.sqrt(count);
        return new Spread(middle, wide * (free < FEW.length ? FEW[Math.max(0, free)] : 2.1));
    }

    static double middleOf(double[] values, int count) {
        if (count == 0) return 0.0;
        var sorted = Arrays.copyOf(values, count);
        Arrays.sort(sorted);
        return count % 2 == 1 ? sorted[count / 2] : (sorted[count / 2 - 1] + sorted[count / 2]) * 0.5;
    }

    Spread plus(Spread other) { return new Spread(middle + other.middle, Math.hypot(give, other.give)); }

    boolean sure() { return Math.abs(middle) > give; }
}
