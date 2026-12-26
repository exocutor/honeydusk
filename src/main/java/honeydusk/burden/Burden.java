package honeydusk.burden;

import honeydusk.Honeydusk;
import java.util.Locale;
import net.minecraft.client.Minecraft;

// the view that colours the world by what it costs
public final class Burden {
    // seconds between two lines in the log, none at zero
    private static final int LOG = Integer.getInteger("honeydusk.burden-log", 0);
    private static long logged;

    private Burden() {}

    public static boolean on() { return Ledger.on; }

    public static void show(boolean shown) {
        if (shown == Ledger.on) return;
        if (shown) {
            Marks.begin();
            Ledger.open();
        }
        else Ledger.close();
    }

    // the player is in another world now, or in none
    public static void moved(boolean left) {
        if (left) show(false);
        else if (Ledger.on) Ledger.forget();
        Marks.leave(left);
    }

    // how long the figures reach back, 1 for all the time since the view was opened
    public static void fade(double fade) { Ledger.fade = fade; }

    static void sorted() {
        if (LOG <= 0 || Minecraft.getInstance().level == null) return;
        long time = System.nanoTime();
        if (time - logged < LOG * 1_000_000_000L) return;
        logged = time;
        for (String line : report().split("\n")) Honeydusk.LOG.info("burden {}", line);
    }

    public static String report() {
        var figures = Places.figures;
        var text = new StringBuilder(String.format(Locale.ROOT, "frame %.3f processor %.3f waits %.3f limits %.3f card %.3f own %.3f ownCard %.3f pace %s frames %.0f calm %.0f fine %.0f card %.0f fineCard %.0f read %.1f%n",
                figures.frame, figures.processor, figures.waits, figures.limits, figures.card, figures.own, figures.ownCard, figures.pace, Ledger.frames, Ledger.calmFrames, Ledger.fineFrames,
                Ledger.cardFrames, Ledger.fineCardFrames, Ledger.read()));
        for (Thing account : Ledger.ACCOUNTS) text.append(String.format(Locale.ROOT, " %s %.3f/%.3f", account.name, figures.account(account), figures.accountCard(account)));
        if (Ticks.late) text.append(String.format(Locale.ROOT, "%n step %.1f of %.1f, %s %.1f at %.0f %.0f", Ticks.length, Ticks.limit, Ticks.words, Ticks.cost, Ticks.x, Ticks.z));
        int shown = 0;
        for (Place place : Places.all) {
            if (shown++ == 14) break;
            text.append(String.format(Locale.ROOT, "%n %-40s %5d processor %.3f card %.3f at %.0f %.0f %.0f", place.kinds, place.count, place.processor, place.card, place.x, place.y, place.z));
        }
        return text.toString();
    }
}
