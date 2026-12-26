package honeydusk.burden;

import com.mojang.renderpearl.api.commands.RenderPass;
import java.util.ArrayList;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;

// books every nanosecond of the render thread to whoever has it at work
public final class Ledger {
    // whether anybody asks for figures, and whether this frame is followed thing by thing
    public static boolean on, fine;

    public static final Thing REST = new Thing("rest"), LAND = new Thing("land"), CHANGES = new Thing("changes"), THINGS = new Thing("things"), PARTICLES = new Thing("particles"),
            SHARED = new Thing("shared"), EFFECTS = new Thing("effects"), SCREEN = new Thing("screen"), OWN = new Thing("own"), WAIT = new Thing("wait"), LIMIT = new Thing("limit");
    static final Thing[] ACCOUNTS = {REST, LAND, CHANGES, THINGS, PARTICLES, SHARED, EFFECTS, SCREEN, OWN, WAIT, LIMIT};
    // nanoseconds in the frames without a clock for every thing, one for each account, and on the card in frames with a few marks only
    static final double[] CALM = new double[ACCOUNTS.length], CALM_CARD = new double[ACCOUNTS.length];
    // frames the sums hold: all, those without fine clocks, those with, and the same two for the card
    static double frames, calmFrames, fineFrames, cardFrames, fineCardFrames;
    // how much of the sums is left after each stretch
    static double fade = 0.72;
    // frames since the places were sorted last
    private static int passed;
    // a frame longer than this and far longer than the others is a hitch and says nothing of a place
    private static final long HITCH = 250_000_000L;
    private static final long STRETCH = 500_000_000L;
    // where frames are slow they are kept for longer, until there are about so many
    private static final double WANTED = 32.0;
    // as many corners take as long to send up as a part takes to be set in its place
    private static final double PART = 24.0;
    // how many frames a second are followed thing by thing
    private static final double LOOKS = 12.0;

    static final ArrayList<Thing> ALL = new ArrayList<>();
    private static final ArrayList<Thing> TOUCHED = new ArrayList<>();
    private static Thing owner = REST;
    private static boolean ticking, fineBefore;
    private static long since, began, collected;
    private static double usual = 1.0e7, read = 25.0;
    static long number;
    static int era = 1;
    // how many frames a second the frame limit has let through since the last look, or zero where it was not asked
    static int allowed;

    private Ledger() {}

    static void open() {
        forget();
        long from = System.nanoTime(), last = from;
        for (int time = 0; time < 20_000; time++) last = System.nanoTime();
        read = (last - from) / 20_000.0;
        owner = REST;
        since = collected = System.nanoTime();
        began = 0L;
        ticking = fine = fineBefore = false;
        on = true;
    }

    // from here on the frame limit holds the frame
    public static void limited(int rate) {
        allowed = rate;
        turn(LIMIT);
    }

    static void close() {
        on = fine = false;
        CardClock.stop();
        forget();
    }

    // a world left behind takes its things with it
    static void forget() {
        era++;
        Ground.forget();
        Ticks.forget();
        Places.forget();
        ALL.clear();
        TOUCHED.clear();
        java.util.Arrays.fill(CALM, 0.0);
        java.util.Arrays.fill(CALM_CARD, 0.0);
        frames = calmFrames = fineFrames = cardFrames = fineCardFrames = 0.0;
        for (Thing account : ACCOUNTS) {
            account.ticked = account.drawn = 0L;
            account.carded = account.ticks = account.frames = account.card = 0.0;
        }
    }

    public static Thing turn(Thing to) {
        long time = System.nanoTime();
        Thing from = owner;
        if (ticking) {
            from.ticked += time - since;
            from.reads++;
        } else {
            from.drawn += time - since;
            from.turns++;
        }
        since = time;
        owner = to;
        return from;
    }

    public static Thing owner() { return owner; }

    public static void turn(Entity entity) { turn(touch(of(entity))); }

    public static void turn(BlockEntity block) { turn(touch(of(block))); }

    // goes over to the thing a state or a node belongs to
    public static void follow(Object part) {
        Thing thing = part instanceof Bearer bearer ? bearer.honeydusk$thing() : null;
        turn(thing == null || thing.kind != null && thing.era != era ? THINGS : thing.kind == null ? thing : touch(thing));
    }

    public static Thing of(Object body) {
        var bearer = (Bearer) body;
        Thing thing = bearer.honeydusk$thing();
        if (thing == null || thing.era != era) {
            thing = new Thing(Kind.of(body), body, era);
            bearer.honeydusk$thing(thing);
            ALL.add(thing);
        }
        return thing;
    }

    private static Thing touch(Thing thing) {
        if (thing.met != number) {
            thing.met = number;
            thing.parts = 0;
            thing.corners = 0.0;
            thing.pixels = -1.0f;
            TOUCHED.add(thing);
        }
        return thing;
    }

    public static void goOver(Object body) { turn(touch(of(body))); }

    // creatures, blocks and particles are drawn from here on, and up to there
    public static void things(RenderPass pass) {
        turn(fine ? SHARED : THINGS);
        CardClock.things(pass);
    }

    public static void thingsDone(RenderPass pass) {
        CardClock.rest(pass);
        turn(LAND);
    }

    // the view's own passes
    public static void own() {
        if (!on) return;
        turn(OWN);
        CardClock.turn(OWN);
    }

    // our passes over the finished world
    public static void effects() {
        if (!on) return;
        turn(EFFECTS);
        CardClock.turn(EFFECTS);
    }

    public static void effectsDone() {
        if (!on) return;
        CardClock.turn(REST);
        turn(REST);
    }

    // the words and pictures of the screen
    public static void screen() {
        turn(SCREEN);
        CardClock.turn(SCREEN);
    }

    public static void screenDone() {
        CardClock.turn(REST);
        turn(REST);
    }

    // a node handed over now belongs to whoever is at work
    public static void note(Object node) {
        if (node instanceof Bearer bearer && owner != SHARED) bearer.honeydusk$thing(owner);
        owner.parts++;
    }

    // so many parts of a thing go into the frame once more
    public static void stands(Object body, int parts) { touch(of(body)).parts += parts; }

    // so many corners of a thing go up to the card
    public static void sends(Object body, double corners) { touch(of(body)).corners += corners; }

    // the ticks are over, what comes is the frame itself
    public static void draws() {
        turn(REST);
        ticking = false;
    }

    // a frame ends and the next begins
    public static void frame() {
        turn(REST);
        long length = since - began;
        boolean whole = began != 0L && length < Math.max(HITCH, usual * 3.0);
        if (began != 0L) usual += (Math.min(length, 4L * HITCH) - usual) * 0.05;
        began = since;
        if (whole) {
            close(!fine && !fineBefore);
        } else {
            for (Thing account : ACCOUNTS) account.ticked = account.drawn = 0L;
            for (Thing thing : TOUCHED) thing.ticked = thing.drawn = 0L;
        }
        for (Thing account : ACCOUNTS) account.turns = 0;
        for (Thing thing : TOUCHED) thing.reads = thing.turns = 0;
        TOUCHED.clear();
        number++;
        fineBefore = fine;
        var game = Minecraft.getInstance();
        // at most a quarter, the frame after a followed one is not calm either
        double chance = Math.max(1.0 / 16.0, Math.min(0.25, usual * LOOKS / 1.0e9));
        fine = game.level != null && !fineBefore && ThreadLocalRandom.current().nextDouble() < chance / (1.0 - chance);
        ticking = true;
        turn(OWN);
        if (Ticks.asked) Ticks.look();
        CardClock.next();
        if (since - collected > STRETCH) {
            collected = since;
            Ticks.sort();
            Places.sort();
            double fade = Math.max(Ledger.fade, 1.0 - passed / WANTED);
            passed = 0;
            frames *= fade;
            calmFrames *= fade;
            fineFrames *= fade;
            for (int each = 0; each < ACCOUNTS.length; each++) CALM[each] *= fade;
            for (Thing account : ACCOUNTS) {
                account.ticks *= fade;
                account.frames *= fade;
            }
            for (Thing thing : ALL) {
                thing.ticks *= fade;
                thing.frames *= fade;
            }
            CardClock.fade(fade);
        }
        turn(REST);
    }

    private static void close(boolean calm) {
        passed++;
        frames++;
        if (calm) calmFrames++;
        if (fine) {
            fineFrames++;
            share();
        }
        for (int each = 0; each < ACCOUNTS.length; each++) {
            Thing account = ACCOUNTS[each];
            account.ticks += account.ticked;
            if (calm) CALM[each] += account.drawn;
            if (fine) account.frames += account.drawn;
            account.ticked = account.drawn = 0L;
        }
        for (Thing thing : TOUCHED) {
            double clocks = Math.min(thing.ticked, thing.reads * read);
            thing.ticks += thing.ticked - clocks;
            OWN.ticks += clocks;
            if (fine) thing.frames += thing.drawn;
            thing.ticked = thing.drawn = 0L;
        }
    }

    // what is done for all things at once is shared out by the parts each of them has in the frame and by the corners it sent up
    private static void share() {
        for (Thing account : ACCOUNTS) unread(account);
        for (Thing thing : TOUCHED) unread(thing);
        double weight = 0.0;
        for (Thing thing : TOUCHED) weight += thing.parts + thing.corners / PART;
        if (weight <= 0.0) return;
        double each = SHARED.drawn / weight;
        for (Thing thing : TOUCHED) thing.drawn += (long) (each * (thing.parts + thing.corners / PART));
        SHARED.drawn = 0L;
    }

    // the calm frames hold no reads, so the followed ones may not weigh by them
    private static void unread(Thing thing) { thing.drawn -= Math.min(thing.drawn, (long) (thing.turns * read)); }

    static double read() { return read; }
}
