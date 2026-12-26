package honeydusk.burden;

import honeydusk.Clock;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import net.minecraft.world.item.ItemStack;

// what the view shows: the places that weigh something, the list of them, and how far each has come in
public final class Marks {
    public enum Pace { UNKNOWN, PROCESSOR, CARD, LIMIT }

    // a place as it is shown, which follows the place it stands for softly
    public static final class Mark {
        public String words = "";
        public int count, rank;
        // milliseconds, and the part of the frame that is
        public double cost, share;
        public boolean about;
        // land known by whole sections only
        public boolean dense;
        public ItemStack picture = ItemStack.EMPTY;
        // how far it has come in, and how heavy it looks from 0 to 1
        public float shown, heat;
        // the low corner and the high one, in world axes
        public final double[] box = new double[6];
        // the state of its label belongs to whoever draws it
        public Object label;
        private final double[] goal = new double[6];
        private float heatGoal;
        private boolean wanted;

        private void follow(Place place, double frame, boolean onCard) {
            words = place.words();
            picture = place.picture();
            // land is counted in faces, which say nothing to a player
            count = place.family == Kind.Family.LAND ? 0 : place.count;
            cost = place.cost(onCard);
            share = cost / frame;
            dense = place.family == Kind.Family.LAND;
            about = dense || Shares.ROUGH;
            heatGoal = heat(share);
            // heads and backs stand out of the box a creature has
            double out = place.family == Kind.Family.CREATURES ? 0.4 : 0.0;
            goal[0] = place.minX - out;
            goal[1] = place.minY;
            goal[2] = place.minZ - out;
            goal[3] = place.maxX + out;
            goal[4] = place.maxY + out;
            goal[5] = place.maxZ + out;
        }
    }

    // a line of the list: a place, or work that stands nowhere
    public static final class Row {
        public final Mark mark;
        public String words = "";
        public int count;
        public double cost, share;
        private final Object key;

        private Row(Object key, Mark mark) {
            this.key = key;
            this.mark = mark;
        }
    }

    // a place is marked from this part of the frame on, and stays marked above the second one
    private static final double WORTH = 0.02, STILL_WORTH = 0.011;
    // work that stands nowhere gets a line of its own from this part of the frame on
    private static final double LINE = 0.06, STILL_LINE = 0.04;
    public static final int MOST = 12;
    // a line climbs past another when it weighs so much more
    private static final double PASS = 1.12;
    private static final float COME = 1.1f, GO = 0.55f, MARK_COMES = 0.45f, MARK_GOES = 0.3f;

    public static final ArrayList<Mark> ALL = new ArrayList<>();
    public static final ArrayList<Row> ROWS = new ArrayList<>();
    private static final IdentityHashMap<Place, Mark> BY_PLACE = new IdentityHashMap<>();
    // milliseconds of the whole frame and of its two halves
    public static double frame, processor, card;
    public static boolean cardKnown;
    public static Pace pace = Pace.UNKNOWN;
    // how far the whole view has come in, and the seconds it has been there
    public static float open, age;
    private static long last;

    private Marks() {}

    public static boolean visible() { return Ledger.on || open > 0.0f; }

    // whether the figures are there yet
    public static boolean known() { return pace != Pace.UNKNOWN; }

    // from nothing at a fiftieth of the frame to full at a third of it
    static float heat(double share) { return (float) Math.max(0.0, Math.min(1.0, Math.log(Math.max(share, 1.0e-6) / 0.02) / Math.log(0.34 / 0.02))); }

    static void leave(boolean closed) {
        float before = open;
        begin();
        open = closed ? 0.0f : before;
    }

    static void begin() {
        ALL.clear();
        ROWS.clear();
        BY_PLACE.clear();
        pace = Pace.UNKNOWN;
        age = 0.0f;
        last = 0L;
    }

    // the places were gathered anew
    static void sorted() {
        var figures = Places.figures;
        if (Ledger.calmFrames < 8.0 || Ledger.fineFrames < 3.0 || !(figures.frame > 0.0)) return;
        // the card's figures come a few frames later, some cards tell none
        if ((!figures.cardKnown || Ledger.fineCardFrames < 1.0) && age < 2.5f) return;
        boolean onCard = figures.onCard();
        frame = figures.frame;
        processor = figures.processor;
        card = figures.card;
        cardKnown = figures.cardKnown;
        pace = switch (figures.pace) {
            case PROCESSOR -> Pace.PROCESSOR;
            case CARD -> Pace.CARD;
            case LIMIT -> Pace.LIMIT;
        };
        for (Mark mark : ALL) mark.wanted = false;
        var weighed = new ArrayList<Place>();
        for (Place place : Places.all) {
            double share = place.cost(onCard) / frame;
            var mark = BY_PLACE.get(place);
            if (share >= (mark == null ? WORTH : STILL_WORTH)) weighed.add(place);
        }
        weighed.sort((one, other) -> Double.compare(other.cost(onCard), one.cost(onCard)));
        double land = 0.0;
        for (int at = 0; at < Math.min(MOST, weighed.size()); at++) {
            Place place = weighed.get(at);
            var mark = BY_PLACE.get(place);
            boolean fresh = mark == null;
            if (fresh) {
                BY_PLACE.put(place, mark = new Mark());
                ALL.add(mark);
            }
            mark.follow(place, frame, onCard);
            mark.rank = at;
            mark.wanted = true;
            if (fresh) {
                System.arraycopy(mark.goal, 0, mark.box, 0, 6);
                mark.heat = mark.heatGoal;
            }
            if (place.family == Kind.Family.LAND) land += mark.cost;
        }
        BY_PLACE.values().removeIf(mark -> !mark.wanted);
        list(figures, onCard, land);
    }

    private static void list(Figures figures, boolean onCard, double landShown) {
        var before = new ArrayList<>(ROWS);
        ROWS.clear();
        for (Mark mark : ALL) if (mark.wanted) put(before, mark, mark, mark.words, mark.count, mark.cost);
        general(before, Ledger.LAND, "land", amount(figures, Ledger.LAND, onCard) - landShown);
        general(before, Ledger.EFFECTS, "effects", amount(figures, Ledger.EFFECTS, onCard));
        general(before, Ledger.SCREEN, "screen", amount(figures, Ledger.SCREEN, onCard));
        // what was in the list keeps its order until another weighs clearly more
        ROWS.sort((one, other) -> {
            int here = place(before, one), there = place(before, other);
            return here >= 0 && there >= 0 ? Integer.compare(here, there) : Double.compare(other.cost, one.cost);
        });
        for (int round = 0; round < ROWS.size(); round++) {
            for (int at = ROWS.size() - 1; at > 0; at--) {
                Row lower = ROWS.get(at), upper = ROWS.get(at - 1);
                boolean known = place(before, lower) >= 0 && place(before, upper) >= 0;
                if (lower.cost <= upper.cost * (known ? PASS : 1.0)) continue;
                ROWS.set(at, upper);
                ROWS.set(at - 1, lower);
            }
        }
    }

    private static double amount(Figures figures, Thing account, boolean onCard) { return onCard ? figures.accountCard(account) : figures.account(account); }

    private static int place(List<Row> rows, Row row) {
        for (int at = 0; at < rows.size(); at++) if (rows.get(at).key == row.key) return at;
        return -1;
    }

    private static void general(List<Row> before, Thing account, String name, double cost) {
        boolean there = before.stream().anyMatch(row -> row.key == account);
        if (cost / frame >= (there ? STILL_LINE : LINE)) put(before, account, null, honeydusk.Words.say("honeydusk.burden.row." + name), 0, cost);
    }

    private static void put(List<Row> before, Object key, Mark mark, String words, int count, double cost) {
        Row row = null;
        for (Row each : before) if (each.key == key) row = each;
        if (row == null) row = new Row(key, mark);
        row.words = words;
        row.count = count;
        row.cost = cost;
        row.share = cost / frame;
        ROWS.add(row);
    }

    // moves everything on by the time that went by, once a frame
    public static void step() {
        long now = Clock.nanos();
        float seconds = last == 0L ? 0.0f : Math.max(0.0f, Math.min(0.1f, (now - last) / 1.0e9f));
        last = now;
        boolean on = Ledger.on;
        open = Math.max(0.0f, Math.min(1.0f, open + (on ? seconds / COME : -seconds / GO)));
        age += seconds;
        float follow = 1.0f - (float) Math.exp(-5.0f * seconds);
        for (var each = ALL.iterator(); each.hasNext(); ) {
            Mark mark = each.next();
            mark.shown = Math.max(0.0f, Math.min(1.0f, mark.shown + (on && mark.wanted ? seconds / MARK_COMES : -seconds / MARK_GOES)));
            if (mark.shown == 0.0f && !(on && mark.wanted)) {
                each.remove();
                continue;
            }
            mark.heat += (mark.heatGoal - mark.heat) * follow;
            for (int side = 0; side < 6; side++) mark.box[side] += (mark.goal[side] - mark.box[side]) * follow;
        }
        if (open == 0.0f && !on) begin();
    }
}
