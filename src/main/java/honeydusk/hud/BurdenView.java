package honeydusk.hud;

import honeydusk.Words;
import honeydusk.burden.Ledger;
import honeydusk.burden.Marks;
import honeydusk.gui.Canvas;
import honeydusk.gui.Plate;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;

// what eats frames: a label over each place that weighs something, and the list of them at the edge of the screen
final class BurdenView {
    private static final int CALM = 0xFF8ED8B0, HONEY = 0xFFFFC55C, RED = 0xFFF4837A;
    private static final Soft.Beat BEAT = new Soft.Beat();

    private BurdenView() {}

    static boolean wanted() { return Marks.visible(); }

    static void draw(GuiGraphicsExtractor graphics, Space space) {
        var before = Ledger.on ? Ledger.turn(Ledger.OWN) : null;
        float seconds = BEAT.seconds();
        var canvas = new Canvas(graphics, -1, -1, Ledger.OWN);
        int bottom = BurdenList.draw(canvas, space, seconds);
        BurdenLabels.draw(canvas, space, seconds, bottom);
        canvas.settle();
        if (before != null && Ledger.on) Ledger.turn(before);
    }

    static int tint(float heat) { return heat < 0.5f ? Plate.toward(CALM, HONEY, heat * 2.0f) : Plate.toward(HONEY, RED, heat * 2.0f - 1.0f); }

    // milliseconds with as many places behind the point as the size of the frame calls for
    static String told(double cost, boolean fine) { return String.format(Locale.ROOT, fine ? "%.2f" : "%.1f", cost); }

    static boolean fine() { return Marks.frame < 5.0; }

    static String count(int count) {
        if (count < 10_000) return Integer.toString(count);
        return Words.say("honeydusk.burden.thousands").formatted(count / 1000);
    }

    static String unit() { return Words.say("honeydusk.burden.ms"); }
}
