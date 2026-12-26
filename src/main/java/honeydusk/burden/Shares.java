package honeydusk.burden;

import java.util.Arrays;

// the things one draw holds, each with what it gave to it
public final class Shares {
    public interface Holder {
        Shares honeydusk$shares();

        void honeydusk$shares(Shares shares);
    }

    // whether what a thing takes is a guess only
    static final boolean ROUGH = false;
    // how many corners a covered pixel weighs
    private static final double PIXEL = 0.2;

    private Thing[] things = new Thing[16];
    private double[] weights = new double[16];
    private int count;
    private double sum;

    // what goes up to the card before the draws, by its size alone
    private static Shares sent = new Shares();
    // whoever wrote into the last buffer, and how much was in it when it began
    private static Thing writer;
    private static int from;

    // the writing goes over to another draw or another thing
    public static void written(Object last, int now, Object next, Thing owner) { written(last, now, next, last == next ? now : 0, owner); }

    public static void written(Object last, int now, Object next, int there, Thing owner) {
        if (last instanceof Holder holder && holder.honeydusk$shares() != null && now > from) {
            holder.honeydusk$shares().add(writer, now - from);
            sent.weigh(writer, now - from);
            if (writer != null) writer.corners += now - from;
        }
        from = there;
        writer = owner == Ledger.SHARED ? Ledger.THINGS : owner;
        if (next instanceof Holder holder && holder.honeydusk$shares() == null) holder.honeydusk$shares(new Shares());
    }

    public static Shares sent() {
        Shares all = sent;
        sent = new Shares();
        return all;
    }

    public static Object of(Object draw) {
        Shares shares = draw instanceof Holder holder ? holder.honeydusk$shares() : null;
        return shares == null ? Ledger.THINGS : shares;
    }

    public void add(Thing thing, int corners) {
        if (thing == null) return;
        weigh(thing, count > 0 && things[count - 1] == thing ? corners : corners + thing.pixels() * PIXEL);
    }

    public void weigh(Thing thing, double weight) {
        if (thing == null) return;
        sum += weight;
        if (count > 0 && things[count - 1] == thing) {
            weights[count - 1] += weight;
            return;
        }
        if (count == things.length) {
            things = Arrays.copyOf(things, count * 2);
            weights = Arrays.copyOf(weights, count * 2);
        }
        things[count] = thing;
        weights[count++] = weight;
    }

    public void add(Shares other) {
        for (int at = 0; at < other.count; at++) {
            if (count == things.length) {
                things = Arrays.copyOf(things, count * 2);
                weights = Arrays.copyOf(weights, count * 2);
            }
            things[count] = other.things[at];
            weights[count++] = other.weights[at];
        }
        sum += other.sum;
    }

    boolean give(double nanos) {
        if (!(sum > 0.0)) return false;
        for (int at = 0; at < count; at++) things[at].carded += nanos * weights[at] / sum;
        return true;
    }
}
