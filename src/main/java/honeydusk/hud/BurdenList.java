package honeydusk.hud;

import honeydusk.Words;
import honeydusk.burden.Marks;
import honeydusk.burden.Ticks;
import honeydusk.gui.Plate;
import honeydusk.gui.Type;
import honeydusk.visuals.FrameCamera;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;

// the list at the left edge: the whole frame, its two halves, which of them is the slow one, and what weighs most
final class BurdenList {
    private static final int GROUND = 0xF01B2338, EDGE = 0xFFB69EEA, LIP = 0xFF4C3F78, CREAM = 0xFFFFF3DA, PALE = 0xFFD8E2F8, QUIET = 0xFF93A0C6, GROOVE = 0xFF2B3654, IDLE = 0xFF6F86BC;
    private static final int LEFT = 4, TOP = 4, PAD = 6, STEP = 12, BAR = 11, ARROW = 11;
    private static final Soft.Presence SHOWN = new Soft.Presence(0.36f, 0.24f);
    private static final Soft TALL = new Soft(0.0f), PROCESSOR = new Soft(0.0f), CARD = new Soft(0.0f), DOWN = new Soft(TOP);
    private static final int WARM = 0xFFF0836B, DEEP = 0xFF6B3444;
    private static final Soft.Presence LATE = new Soft.Presence(0.36f, 0.24f);
    private static final Soft LATE_TALL = new Soft(0.0f);
    private static final Line LATE_LINE = new Line();
    private static List<String> late = List.of();
    private static final Map<Object, Line> LINES = new IdentityHashMap<>();
    private static final Object REST = new Object(), WAITING = new Object();
    // what is said under the two halves, and the advice after it
    private static List<String> said = List.of(), advice = List.of();
    private static String saying = "";
    private static int sayingWide;
    private static float time;

    // a line as it glides to its place
    private static final class Line {
        final Soft y = new Soft(Float.NaN), wide = new Soft(0.0f);
        float come;
        boolean used;
    }

    private BurdenList() {}

    // draws the list and tells where it ends, 0 when there is none
    static int draw(GuiGraphicsExtractor graphics, Space space, float seconds) {
        time += seconds;
        int across = space.wide >= 400 ? 148 : 128, top = TOP + space.debugBottom;
        int most = Math.min(space.tall - 6, space.chatTop - 4) - top;
        boolean known = Marks.known(), tight = space.tall < 230;
        int head = PAD + 18 + 2 * STEP + 3;
        String pace = Marks.pace.name().toLowerCase(Locale.ROOT), words = Words.say(known ? "honeydusk.burden.pace." + pace : "honeydusk.burden.counting");
        if (!words.equals(saying) || across != sayingWide) {
            saying = words;
            sayingWide = across;
            said = Type.BODY.wrap(words, across - 2 * PAD);
            advice = known ? Type.BODY.wrap(Words.say("honeydusk.burden.help." + pace), across - 2 * PAD) : List.of();
        }
        head += (said.size() + (tight ? 0 : advice.size())) * 9 + 3;
        int room = Math.max(0, (most - head - PAD - 2) / STEP);
        boolean here = Marks.age > 0.0f && Marks.open > 0.12f && space.open && most >= head + PAD && burdenOn();
        if (SHOWN.step(here, seconds) <= 0.0f) {
            LINES.clear();
            return 0;
        }

        int rows = known ? lay(room, seconds) : 0, tall = head + (rows > 0 ? rows * STEP + 5 : 0) + PAD - 3;
        if (SHOWN.at < 0.05f) {
            TALL.set(tall);
            DOWN.set(top);
        }
        float goes = here ? Soft.land(SHOWN.at) : Soft.ease(SHOWN.at);
        int left = LEFT - Math.round((across + LEFT + 6) * (1.0f - goes)), right = left + across, y = Math.round(DOWN.toward(top, seconds, 18.0f));
        int bottom = y + Math.round(TALL.toward(tall, seconds, 20.0f));
        Plate.draw(graphics, left, y, right, bottom, GROUND, EDGE, LIP, 2);
        if (right <= 2) return 0;
        graphics.enableScissor(Math.max(0, left + 2), y + 2, right - 2, bottom - 2);
        int pen = y + PAD;
        boolean fine = BurdenView.fine();
        String whole = known ? BurdenView.told(Marks.frame, fine) : ".".repeat(1 + (int) (time * 3.0f) % 3);
        // the dots run while it counts, the words after them stand still
        float end = left + PAD + Math.max(Type.TITLE.draw(graphics, whole, left + PAD, pen, CREAM), known ? 0.0f : Type.TITLE.width("..."));
        String unit = Words.say("honeydusk.burden.frame"), rate = known ? Words.say("honeydusk.burden.rate").formatted(Math.round(1000.0 / Marks.frame)) : "";
        float wide = Type.BODY.width(rate);
        if (end + 9 + Type.BODY.width(unit) + wide > right - PAD) unit = BurdenView.unit();
        Type.BODY.draw(graphics, unit, end + 3, pen + 7, QUIET);
        Type.BODY.draw(graphics, rate, right - PAD - wide + 1, pen + 7, PALE);
        pen += 18;
        double frame = Math.max(Marks.frame, 1.0e-3);
        half(graphics, "processor", Marks.processor, frame, known, Marks.pace == Marks.Pace.PROCESSOR, left, right, pen, PROCESSOR, seconds, fine);
        half(graphics, "card", Marks.cardKnown ? Marks.card : -1.0, frame, known, Marks.pace == Marks.Pace.CARD, left, right, pen + STEP, CARD, seconds, fine);
        pen += 2 * STEP + 3;
        for (String line : said) {
            Type.BODY.draw(graphics, line, left + PAD, pen, known ? CREAM : QUIET);
            pen += 9;
        }
        if (!tight) {
            for (String line : advice) {
                Type.BODY.draw(graphics, line, left + PAD, pen, QUIET);
                pen += 9;
            }
        }
        pen += 3;
        if (rows > 0) {
            Plate.dots(graphics, left + PAD, right - PAD, pen - 1, EDGE, false);
            rows(graphics, left, right, pen + 5, rows, seconds, fine);
        }
        graphics.disableScissor();
        int under = late(graphics, left, right, bottom + 6, Math.min(space.tall - 6, space.chatTop - 4), seconds, here);
        return SHOWN.at > 0.3f ? Math.max(under, Math.max(bottom, y + tall)) + 2 : 0;
    }

    // a world of one's own that cannot keep up gets a plate under the list, which is where its length is told and not in the frame
    private static int late(GuiGraphicsExtractor graphics, int left, int right, int top, int most, float seconds, boolean here) {
        if (Ticks.late) late = Type.BODY.wrap(Words.say("honeydusk.burden.late").formatted(Math.round(Ticks.length), Math.round(Ticks.limit)), right - left - 2 * PAD);
        boolean named = Ticks.late && !Ticks.words.isEmpty();
        int tall = PAD + late.size() * 9 + (named ? STEP + 2 : 0) + PAD - 1;
        if (LATE.step(here && Ticks.late && top + tall <= most, seconds) <= 0.0f) return 0;
        if (LATE.at < 0.05f) LATE_TALL.set(tall);
        int away = Math.round((right - left + LEFT + 6) * (1.0f - (Ticks.late ? Soft.land(LATE.at) : Soft.ease(LATE.at))));
        int from = left - away, to = right - away, bottom = top + Math.round(LATE_TALL.toward(tall, seconds, 20.0f));
        Plate.draw(graphics, from, top, to, bottom, GROUND, WARM, DEEP, 2);
        if (to <= 2) return 0;
        graphics.enableScissor(Math.max(0, from + 2), top + 2, to - 2, bottom - 2);
        int pen = top + PAD;
        for (String line : late) {
            Type.BODY.draw(graphics, line, from + PAD, pen, CREAM);
            pen += 9;
        }
        if (named) {
            row(graphics, LATE_LINE, Ticks.words, 0, "~" + Math.round(Ticks.cost), Ticks.share, WARM, way(Ticks.x, Ticks.z), from, to, pen + 2, seconds);
        }
        graphics.disableScissor();
        return bottom;
    }

    static int across(Space space) { return LEFT + (space.wide >= 400 ? 148 : 128); }

    private static boolean burdenOn() { return honeydusk.burden.Burden.on(); }

    // how many lines there are to be, the rest and the waiting among them
    private static int lay(int room, float seconds) {
        int others = 1 + (Marks.pace == Marks.Pace.LIMIT ? 1 : 0);
        if (room < others + 1) return 0;
        return Math.min(room, Math.min(9, Marks.ROWS.size()) + others);
    }

    private static void rows(GuiGraphicsExtractor graphics, int left, int right, int top, int count, float seconds, boolean fine) {
        for (Line line : LINES.values()) line.used = false;
        boolean limited = Marks.pace == Marks.Pace.LIMIT;
        int own = Math.min(Marks.ROWS.size(), count - (limited ? 2 : 1));
        double grain = fine ? 100.0 : 10.0, left_ = Math.round(Marks.frame * grain) / grain;
        for (int at = 0; at < own; at++) {
            var row = Marks.ROWS.get(at);
            double cost = Math.round(row.cost * grain) / grain;
            left_ -= cost;
            line(graphics, row, row.words, row.count, cost, row.mark != null && row.mark.about, row.share, BurdenView.tint(row.mark == null ? 0.0f : row.mark.heat), row.mark, left, right, top, at, seconds, fine);
        }
        if (limited) {
            double waits = Math.round(Math.max(0.0, Marks.frame - Math.max(Marks.processor, Marks.cardKnown ? Marks.card : 0.0)) * grain) / grain;
            left_ -= waits;
            line(graphics, WAITING, Words.say("honeydusk.burden.row.waiting"), 0, waits, false, waits / Marks.frame, IDLE, null, left, right, top, own, seconds, fine);
        }
        double rest = Math.max(0.0, left_);
        line(graphics, REST, Words.say("honeydusk.burden.row.rest"), 0, rest, false, rest / Marks.frame, IDLE, null, left, right, top, own + (limited ? 1 : 0), seconds, fine);
        LINES.values().removeIf(line -> !line.used);
    }

    private static void line(GuiGraphicsExtractor graphics, Object key, String words, int count, double cost, boolean about, double share, int tint, Marks.Mark mark,
                             int left, int right, int top, int at, float seconds, boolean fine) {
        var line = LINES.computeIfAbsent(key, made -> new Line());
        line.used = true;
        if (Float.isNaN(line.y.at)) line.y.set(at * STEP);
        row(graphics, line, words, count, (about ? "~" : "") + BurdenView.told(cost, fine), share, tint, mark == null ? 0 : way(mark), left, right, top + Math.round(line.y.toward(at * STEP, seconds, 16.0f)), seconds);
    }

    private static void row(GuiGraphicsExtractor graphics, Line line, String words, int count, String told, double share, int tint, char way, int left, int right, int y, float seconds) {
        line.come = Math.min(1.0f, line.come + seconds / 0.3f);
        int from = left + PAD, to = right - PAD;
        float come = Soft.ease(line.come);
        bar(graphics, from, y, to, line.wide.toward((float) share, seconds, 9.0f) * come, tint);
        int pen = from + 4 + Math.round(8.0f * (1.0f - come)), end = to - ARROW;
        float wide = Type.BODY.width(told);
        Type.BODY.draw(graphics, told, end - wide - 1, y + 2, Signs.faded(PALE, come));
        float room = end - wide - 5 - pen;
        String number = count > 1 ? BurdenView.count(count) : "";
        float numbered = number.isEmpty() ? 0.0f : Type.BODY.width(number) + 4;
        String name = Type.BODY.width(words) + numbered <= room ? words : Signs.fit(words, room - numbered);
        float drawn = Type.BODY.draw(graphics, name, pen, y + 2, Signs.faded(CREAM, come));
        if (!number.isEmpty()) Type.BODY.draw(graphics, number, pen + drawn + 3, y + 2, Signs.faded(QUIET, come));
        if (way != 0) Signs.draw(graphics, String.valueOf(way), to - 9, y + 2, Signs.faded(Plate.toward(tint, 0xFFFFFFFF, 0.25f), come));
    }

    // the processor or the card: a bar as long as its part of the frame, the slow one in honey
    private static void half(GuiGraphicsExtractor graphics, String which, double cost, double frame, boolean known, boolean slow, int left, int right, int y, Soft long_, float seconds, boolean fine) {
        int from = left + PAD, to = right - PAD;
        float share = long_.toward(known && cost > 0.0 ? (float) Math.min(1.0, cost / frame) : 0.0f, seconds, 9.0f);
        bar(graphics, from, y, to, share, slow ? Signs.HONEY : IDLE);
        Type.BODY.draw(graphics, Words.say("honeydusk.burden." + which), from + 4, y + 2, slow ? CREAM : PALE);
        String told = !known ? "" : cost < 0.0 ? "?" : BurdenView.told(cost, fine);
        Type.BODY.draw(graphics, told, to - Type.BODY.width(told) - 2, y + 2, slow ? CREAM : PALE);
    }

    private static void bar(GuiGraphicsExtractor graphics, int from, int y, int to, float share, int tint) {
        int split = from + Math.round((to - from) * Soft.hold(share, 0.0f, 1.0f));
        if (share > 0.0f) split = Math.max(split, from + 2);
        if (split < to) graphics.fill(split, y, to, y + BAR, GROOVE);
        if (split == from) return;
        graphics.fill(from, y, split, y + BAR - 2, Plate.toward(0xFF1B2338, tint, 0.45f));
        graphics.fill(from, y + BAR - 2, split, y + BAR, tint);
    }

    // which way the player would have to turn, or a square when it is right here
    private static char way(Marks.Mark mark) {
        boolean within = FrameCamera.x() > mark.box[0] && FrameCamera.x() < mark.box[3] && FrameCamera.z() > mark.box[2] && FrameCamera.z() < mark.box[5];
        if (within) return Signs.HERE;
        return way((mark.box[0] + mark.box[3]) / 2.0, (mark.box[2] + mark.box[5]) / 2.0);
    }

    private static char way(double x, double z) {
        return Signs.WAYS.charAt(Math.floorMod(Math.round(FrameCamera.turn(x - FrameCamera.x(), z - FrameCamera.z()) / 45.0f), 8));
    }
}
