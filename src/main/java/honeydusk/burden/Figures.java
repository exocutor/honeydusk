package honeydusk.burden;

import honeydusk.render.WindowLibrary;
import net.minecraft.client.Minecraft;

// milliseconds a frame takes, on the processor, on the card and in all
final class Figures {
    enum Pace { PROCESSOR, CARD, LIMIT }

    // when both take about as long, the one that set the pace so far goes on doing so
    private static final double NEAR = 1.08;
    // so far apart nobody doubts which one is the slow one
    private static final double FAR = 1.25;

    // the whole frame, and what of it the processor worked and waited, all without the view itself
    double frame, processor, waits, limits, card, own, ownCard;
    boolean cardKnown;
    Pace pace = Pace.PROCESSOR;
    private Pace leaning = Pace.PROCESSOR;
    private int leans;
    // how far the frames followed thing by thing are from the others
    private double scale, cardScale;

    void read() {
        if (Ledger.calmFrames < 1.0 || Ledger.frames < 1.0) return;
        double sum = 0.0;
        for (int each = 0; each < Ledger.ACCOUNTS.length; each++) sum += Ledger.CALM[each] / Ledger.calmFrames + Ledger.ACCOUNTS[each].ticks / Ledger.frames;
        double followed = Ledger.THINGS.frames + Ledger.PARTICLES.frames + Ledger.SHARED.frames, ticks = 0.0;
        for (Thing thing : Ledger.ALL) {
            followed += thing.frames;
            ticks += thing.ticks;
        }
        sum += ticks / Ledger.frames;
        own = account(Ledger.OWN);
        waits = account(Ledger.WAIT);
        limits = account(Ledger.LIMIT);
        double calm = (calm(Ledger.THINGS) + calm(Ledger.PARTICLES) + calm(Ledger.SHARED)) / Ledger.calmFrames;
        scale = Ledger.fineFrames < 0.5 || followed <= 0.0 ? 0.0 : calm / (followed / Ledger.fineFrames) / 1.0e6;
        processor = sum / 1.0e6 - own - waits - limits;

        cardKnown = CardClock.known();
        if (cardKnown) {
            double drawn = Ledger.THINGS.card + Ledger.PARTICLES.card;
            for (Thing thing : Ledger.ALL) drawn += thing.card;
            double calmDrawn = (calmCard(Ledger.THINGS) + calmCard(Ledger.PARTICLES)) / Ledger.cardFrames;
            cardScale = Ledger.fineCardFrames < 0.5 || drawn <= 0.0 ? 0.0 : calmDrawn / (drawn / Ledger.fineCardFrames) / 1.0e6;
            ownCard = calmCard(Ledger.OWN) / Ledger.cardFrames / 1.0e6;
            card = CardClock.whole / Ledger.cardFrames / 1.0e6 - ownCard;
        }
        // the view lengthens a frame by what it adds to the longer side, and not at all while the frame limit holds it
        double whole = sum / 1.0e6, added = Math.max(processor + own, cardKnown ? card + ownCard : 0.0) - Math.max(processor, cardKnown ? card : 0.0);
        weigh(whole, whole - added);
        frame = pace == Pace.LIMIT ? whole : whole - added;
    }

    // which of the two holds the frame back. once it is told, it changes when it stays so for a while or when the two are far apart
    private void weigh(double whole, double bare) {
        boolean told = Marks.known();
        double near = told ? NEAR : 1.0;
        boolean cardBusy = cardKnown && card > bare * 0.93, waited = waits > whole * 0.05, held = limits > whole * 0.05 || waited && synced();
        double let = shortest();
        Ledger.allowed = 0;
        Pace seen;
        // a card that may take its time slows its clock and looks busy, then the frames still come as often as they are let
        if (held && (!cardBusy || whole < let * 1.06)) seen = Pace.LIMIT;
        else if (cardBusy) seen = Pace.CARD;
        else seen = (cardKnown ? card * (pace == Pace.CARD ? near : 1.0) > processor * (pace == Pace.PROCESSOR ? near : 1.0) : waited) ? Pace.CARD : Pace.PROCESSOR;
        if (seen == pace) leans = 0;
        else if (seen != leaning) leans = 1;
        else leans++;
        leaning = seen;
        double most = Math.max(processor, card), least = Math.min(processor, card);
        if (leans >= 2 || !told || cardKnown && seen != Pace.LIMIT && most > least * FAR) {
            pace = seen;
            leans = 0;
        }
    }

    // milliseconds a frame lasts at least under the frame limit and before the screen
    private static double shortest() {
        double limit = Ledger.allowed > 0 ? 1000.0 / Ledger.allowed : 0.0;
        float screen = synced() ? WindowLibrary.screenRate() : 0.0f;
        return screen < 20.0f ? limit : Math.max(limit, 1000.0 / screen);
    }

    private static boolean synced() { return Minecraft.getInstance().options.enableVsync().get(); }

    // whether the figures of places are those of the card
    boolean onCard() { return cardKnown && (pace == Pace.CARD || pace == Pace.LIMIT && card > processor); }

    private static int index(Thing account) {
        for (int each = 0; each < Ledger.ACCOUNTS.length; each++) if (Ledger.ACCOUNTS[each] == account) return each;
        throw new IllegalArgumentException(account.name);
    }

    private static double calm(Thing account) { return Ledger.CALM[index(account)]; }

    private static double calmCard(Thing account) { return Ledger.CALM_CARD[index(account)]; }

    double processor(Thing thing) { return thing.given + (Ledger.frames < 1.0 ? 0.0 : thing.ticks / Ledger.frames / 1.0e6) + (Ledger.fineFrames < 0.5 ? 0.0 : thing.frames / Ledger.fineFrames * scale); }

    double card(Thing thing) { return thing.givenCard + (Ledger.fineCardFrames < 0.5 ? 0.0 : thing.card / Ledger.fineCardFrames * cardScale); }

    double cost(Thing thing) { return onCard() ? card(thing) : processor(thing); }

    // what an account takes on the processor
    double account(Thing account) { return (calm(account) / Math.max(1.0, Ledger.calmFrames) + account.ticks / Math.max(1.0, Ledger.frames)) / 1.0e6; }

    double accountCard(Thing account) { return calmCard(account) / Math.max(1.0, Ledger.cardFrames) / 1.0e6; }
}
