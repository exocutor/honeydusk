package honeydusk.photo;

import honeydusk.gui.Plate;
import honeydusk.gui.Sounds;
import honeydusk.gui.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

// the slim panel at the right edge: five pages of settings over one big button
final class PhotoPanel {
    static final int WIDE = 146, TALL = 228;
    private static final int GAP = 6, PAD = 7, HEAD = 44, FOOT = 33;

    private static final int GROUND = 0xF01B2338, EDGE = 0xFFB69EEA, LIP = 0xFF4C3F78, CREAM = 0xFFFFF3DA, PALE = 0xFFD8E2F8, QUIET = 0xFF8792B4, INK = 0xFF2C1E3A,
            GROOVE = 0xFF5A4A70, HONEY = 0xFFFFC55C, HONEY_LIP = 0xFF96601E, KNOB = 0xFFFFFFFF, KNOB_SHADE = 0xFFD8CCE0, CHIP = 0xFF2F3A58, CHIP_LIP = 0xFF111726, ROSE = 0xFFEE9CA0;
    private static final int[] TINTS = {0xFF88BAEE, 0xFFF0D480, 0xFFEE9CC4, 0xFF96D6AC, 0xFFF6B68C};
    private static final String[] PAGES = {"camera", "light", "colour", "frame", "figure"};
    private static final String[][] ICONS = {PhotoIcons.CAMERA, PhotoIcons.SUN, PhotoIcons.DROPS, PhotoIcons.FRAME, PhotoIcons.FIGURE};

    private static int page = Math.clamp(Integer.getInteger("honeydusk.photo.page", 0), 0, PAGES.length - 1);

    private final List<List<Row>> pages;
    private final PhotoScreen owner;
    private final int left, top;
    private Row held;
    private final float[] raised = new float[PAGES.length];
    private boolean writing;

    PhotoPanel(PhotoScreen owner, int screenWide, int screenTall, IntAction place) {
        this.owner = owner;
        left = screenWide - WIDE - GAP;
        top = Math.max(2, (screenTall - TALL - 2) / 2);
        BooleanSupplier framed = () -> PhotoLook.FRAME.value() == PhotoLook.POLAROID, filtered = () -> PhotoLook.FILTER.value() != PhotoLook.NO_FILTER;
        var camera = new ArrayList<Row>(List.of(new Chips(PhotoLook.PLACE, "place", 3, 13, place, "behind", "front", "eyes"),
                new Slide(PhotoLook.FIELD, "field", value -> value + "°"), new Slide(PhotoLook.ROLL, "roll", value -> value > 0 ? "+" + value + "°" : value + "°"),
                new Slide(PhotoLook.FOCUS, "focus", value -> metres(PhotoLook.blocks(value))), new Slide(PhotoLook.BLUR, "blur", value -> value + "%")));
        if (PhotoScreen.canFreeze()) camera.add(new Lever(PhotoLook.FREEZE, "freeze", () -> true));
        var light = new ArrayList<Row>();
        if (PhotoSky.overSky(Minecraft.getInstance().level)) {
            light.add(new Slide(PhotoLook.TIME, "time", value -> clock()));
            light.add(new Chips(PhotoLook.WEATHER, "weather", 2, 13, null, "as_it_is", "clear", "rain", "storm"));
        }
        light.addAll(List.of(new Slide(PhotoLook.EXPOSURE, "exposure", value -> signed(value / 10.0f)), new Slide(PhotoLook.WARMTH, "warmth", PhotoPanel::signed),
                new Slide(PhotoLook.CONTRAST, "contrast", PhotoPanel::signed), new Slide(PhotoLook.COLOUR, "saturation", PhotoPanel::signed)));
        pages = List.of(camera, light,
                List.of(new Chips(PhotoLook.FILTER, "filter", 3, 20, null, "none", "honey", "dusk", "cold", "film", "mono"),
                        new Slide(PhotoLook.STRENGTH, "strength", value -> value + "%", filtered), new Slide(PhotoLook.VIGNETTE, "vignette", value -> value + "%"),
                        new Slide(PhotoLook.GRAIN, "grain", value -> value + "%")),
                List.of(new Chips(PhotoLook.FRAME, "frame", 2, 13, null, "no_frame", "cinema", "square", "polaroid"), new Writing(framed),
                        new Lever(PhotoLook.MARK, "mark", framed), new Lever(PhotoLook.GRID, "grid", () -> true),
                        new Chips(PhotoLook.SIZE, "size", 3, 13, null, "size1", "size2", "size4")),
                List.of(new Chips(PhotoLook.POSE, "pose", 2, 13, null, "as_it_is", "hidden", "wave", "cheer", "sit", "stride", "point", "bow"),
                        new Lever(PhotoLook.FACING, "facing", () -> PhotoLook.POSE.value() != PhotoFigure.HIDDEN)));
    }

    interface IntAction { void take(int value); }

    private static String signed(float value) {
        String text = value == Math.round(value) ? Integer.toString(Math.round(value)) : Float.toString(Math.round(value * 10.0f) / 10.0f);
        return value > 0.0f ? "+" + text : text;
    }

    private static String metres(float blocks) {
        return (blocks < 10.0f ? Float.toString(Math.round(blocks * 10.0f) / 10.0f) : Integer.toString(Math.round(blocks))) + " " + PhotoFrame.say("blocks");
    }

    private static String clock() {
        int minutes = PhotoSky.minutes(Minecraft.getInstance().level);
        return String.format(java.util.Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }

    boolean writing() { return writing; }

    private abstract static class Row {
        final int tall;

        Row(int tall) { this.tall = tall; }

        abstract void draw(GuiGraphicsExtractor graphics, int left, int top, int right, int mouseX, int mouseY);

        // true when the pointer now holds the row
        abstract boolean press(int left, int top, int right, double x, double y);

        void drag(int left, int right, double x) {}

        void scroll(int steps) {}

        void reset() {}
    }

    private final class Slide extends Row {
        final PhotoLook.Setting setting;
        final String label;
        final Function<Integer, String> shown;
        final BooleanSupplier live;

        Slide(PhotoLook.Setting setting, String label, Function<Integer, String> shown) { this(setting, label, shown, () -> true); }

        Slide(PhotoLook.Setting setting, String label, Function<Integer, String> shown, BooleanSupplier live) {
            super(21);
            this.setting = setting;
            this.label = label;
            this.shown = shown;
            this.live = live;
        }

        private int low() { return setting == PhotoLook.TIME ? 0 : setting.low; }

        private float share() {
            if (setting == PhotoLook.TIME) return PhotoSky.minutes(Minecraft.getInstance().level) / 1440.0f;
            return (setting.eased() - low()) / (setting.high - low());
        }

        @Override
        void draw(GuiGraphicsExtractor graphics, int left, int top, int right, int mouseX, int mouseY) {
            boolean lit = live.getAsBoolean(), over = lit && within(mouseX, mouseY, left, top, right, top + tall), mine = held == this;
            Type.BODY.draw(graphics, PhotoFrame.say(label), left, top, lit ? PALE : QUIET);
            String text = shown.apply(setting.value());
            Type.BODY.draw(graphics, text, right - Type.BODY.width(text) + 1, top, !lit ? QUIET : setting.changed() ? HONEY : CREAM);
            int groove = top + 11, travel = right - left - 7, knob = left + Math.round(travel * Math.clamp(share(), 0.0f, 1.0f));
            graphics.fill(left, groove, right, groove + 5, INK);
            graphics.fill(left + 1, groove + 1, right - 1, groove + 4, GROOVE);
            int honey = lit ? HONEY : 0xFF7E7088;
            // a scale with its rest in the middle fills from there
            int rest = low() < 0 ? left + travel * -low() / (setting.high - low()) + 3 : left + 1;
            int from = Math.min(rest, knob + 3), to = Math.max(rest, knob + 3);
            if (to > from) {
                graphics.fill(from, groove + 1, to, groove + 4, honey);
                graphics.fill(from, groove + 1, to, groove + 2, Plate.toward(honey, KNOB, 0.4f));
            }
            if (low() < 0) graphics.fill(rest, groove - 1, rest + 1, groove + 6, Plate.toward(GROOVE, KNOB, 0.4f));
            int rise = over && !mine ? 1 : 0, handle = groove - 2 - rise;
            graphics.fill(knob - 1, handle - 1, knob + 8, handle + 10, INK);
            graphics.fill(knob, handle, knob + 7, handle + 9, mine ? CREAM : lit ? KNOB : 0xFFB9AFC4);
            graphics.fill(knob, handle + 7, knob + 7, handle + 9, KNOB_SHADE);
        }

        @Override
        boolean press(int left, int top, int right, double x, double y) {
            if (!live.getAsBoolean()) return false;
            drag(left, right, x);
            return true;
        }

        @Override
        void drag(int left, int right, double x) {
            double share = Math.clamp((x - left - 3.5) / (right - left - 7), 0.0, 1.0);
            if (setting.set((int) Math.round(low() + share * (setting.high - low())))) Sounds.tick((float) share);
        }

        @Override
        void scroll(int steps) {
            if (!live.getAsBoolean()) return;
            int from = setting == PhotoLook.TIME && !setting.changed() ? PhotoSky.minutes(Minecraft.getInstance().level) / 10 : setting.value();
            int wanted = setting == PhotoLook.TIME ? Math.floorMod(from + steps, 144) : from + steps * setting.step;
            if (setting.set(wanted)) Sounds.tick(share());
        }

        @Override
        void reset() { setting.reset(); }
    }

    private final class Lever extends Row {
        final PhotoLook.Setting setting;
        final String label;
        final BooleanSupplier live;

        Lever(PhotoLook.Setting setting, String label, BooleanSupplier live) {
            super(16);
            this.setting = setting;
            this.label = label;
            this.live = live;
        }

        @Override
        void draw(GuiGraphicsExtractor graphics, int left, int top, int right, int mouseX, int mouseY) {
            boolean lit = live.getAsBoolean(), over = lit && within(mouseX, mouseY, left, top, right, top + 13);
            float slid = setting.eased() * (lit ? 1.0f : 0.0f);
            Type.BODY.draw(graphics, PhotoFrame.say(label), left, top + 2, lit ? PALE : QUIET);
            int start = right - 24, groove = top + 3, knob = start + Math.round(16.0f * slid);
            graphics.fill(start, groove, right, groove + 6, INK);
            graphics.fill(start + 1, groove + 1, right - 1, groove + 5, GROOVE);
            int honey = Plate.toward(GROOVE, HONEY, slid);
            graphics.fill(start + 1, groove + 1, knob + 4, groove + 5, honey);
            graphics.fill(start + 1, groove + 1, knob + 4, groove + 2, Plate.toward(honey, KNOB, 0.35f * slid));
            int handle = groove - 2 - (over ? 1 : 0);
            graphics.fill(knob - 1, handle - 1, knob + 9, handle + 11, INK);
            graphics.fill(knob, handle, knob + 8, handle + 10, lit ? KNOB : 0xFFB9AFC4);
            graphics.fill(knob, handle + 8, knob + 8, handle + 10, KNOB_SHADE);
            graphics.fill(knob + 3, handle + 3, knob + 5, handle + 6, Plate.toward(KNOB_SHADE, HONEY, slid));
        }

        @Override
        boolean press(int left, int top, int right, double x, double y) {
            if (!live.getAsBoolean() || y >= top + 13) return false;
            setting.set(setting.on() ? 0 : 1);
            Sounds.set(setting.on());
            return false;
        }

        @Override
        void reset() { setting.reset(); }
    }

    private static final int[][] SWATCHES = {{0xFF6B7A8C, 0xFFA9B7C4, 0xFFE8EEF2}, {0xFF6A4522, 0xFFD99A3E, 0xFFFFE9B4}, {0xFF43306E, 0xFFB56A93, 0xFFFFC9A2},
            {0xFF274A78, 0xFF6FA6CE, 0xFFDDF3FF}, {0xFF3F4A44, 0xFFA3936F, 0xFFEFE2C2}, {0xFF2B2B2E, 0xFF85858A, 0xFFEDEDED}};

    private final class Chips extends Row {
        final PhotoLook.Setting setting;
        final String label;
        final int across, high;
        final IntAction chosen;
        final String[] names;

        Chips(PhotoLook.Setting setting, String label, int across, int high, IntAction chosen, String... names) {
            super(10 + (names.length + across - 1) / across * (high + 2) + 5);
            this.setting = setting;
            this.label = label;
            this.across = across;
            this.high = high;
            this.chosen = chosen;
            this.names = names;
        }

        private PhotoFrame.Box chip(int left, int top, int right, int each) {
            int wide = right - left + 2, column = each % across, row = each / across, from = left + wide * column / across;
            return new PhotoFrame.Box(from, top + 10 + row * (high + 2), left + wide * (column + 1) / across - 2, top + 10 + row * (high + 2) + high);
        }

        @Override
        void draw(GuiGraphicsExtractor graphics, int left, int top, int right, int mouseX, int mouseY) {
            Type.BODY.draw(graphics, PhotoFrame.say(label), left, top, PALE);
            if (setting == PhotoLook.SIZE) {
                var window = Minecraft.getInstance().getWindow();
                String size = PhotoFrame.savedSize(window.getGuiScaledWidth(), window.getGuiScaledHeight());
                Type.BODY.draw(graphics, size, right - Type.BODY.width(size) + 1, top, QUIET);
            }
            for (int each = 0; each < names.length; each++) {
                var box = chip(left, top, right, each);
                boolean mine = setting.value() == each, over = within(mouseX, mouseY, box.left(), box.top(), box.right(), box.bottom());
                int rise = over && !mine ? 1 : 0, fill = mine ? HONEY : over ? Plate.toward(CHIP, KNOB, 0.14f) : CHIP;
                Plate.draw(graphics, box.left(), box.top() - rise, box.right(), box.bottom() - 1 - rise, fill, Plate.toward(fill, KNOB, mine ? 0.45f : 0.16f), mine ? HONEY_LIP : CHIP_LIP, 1 + rise);
                String name = PhotoFrame.say(names[each]);
                Type.BODY.draw(graphics, name, box.left() + (box.wide() - Type.BODY.width(name) + 1) / 2.0f, box.top() + 2 - rise, mine ? INK : PALE);
                if (setting != PhotoLook.FILTER) continue;
                int from = box.left() + 3, room = box.wide() - 6, y = box.bottom() - 8 - rise;
                for (int part = 0; part < 3; part++) graphics.fill(from + room * part / 3, y, from + room * (part + 1) / 3, y + 4, SWATCHES[each][part]);
            }
        }

        @Override
        boolean press(int left, int top, int right, double x, double y) {
            for (int each = 0; each < names.length; each++) {
                var box = chip(left, top, right, each);
                if (!within(x, y, box.left(), box.top(), box.right(), box.bottom())) continue;
                boolean moved = setting.set(each);
                if (moved || chosen != null) Sounds.look(each % 6);
                if (chosen != null) chosen.take(each);
            }
            return false;
        }

        @Override
        void reset() {
            boolean moved = setting.changed();
            setting.reset();
            if (moved && chosen != null) chosen.take(setting.value());
        }
    }

    private final class Writing extends Row {
        final BooleanSupplier live;

        Writing(BooleanSupplier live) {
            super(28);
            this.live = live;
        }

        @Override
        void draw(GuiGraphicsExtractor graphics, int left, int top, int right, int mouseX, int mouseY) {
            boolean lit = live.getAsBoolean(), over = lit && within(mouseX, mouseY, left, top + 9, right, top + 23), mine = writing && lit;
            Type.BODY.draw(graphics, PhotoFrame.say("caption"), left, top, lit ? PALE : QUIET);
            graphics.fill(left, top + 9, right, top + 23, mine ? HONEY : over ? EDGE : INK);
            graphics.fill(left + 1, top + 10, right - 1, top + 22, lit ? 0xFFFFF7E6 : GROOVE);
            boolean own = !PhotoLook.caption.isEmpty();
            String text = own || mine ? PhotoLook.caption : PhotoFrame.land();
            int room = right - left - 10;
            // the end of a long caption stays in sight while it is written
            while (!text.isEmpty() && Type.BODY.width(text) > room) text = mine ? text.substring(1) : text.substring(0, text.length() - 1);
            Type.BODY.draw(graphics, text, left + 5, top + 12, !lit ? 0xFF8A7C98 : own || mine ? INK : 0xFFA394A8);
            if (mine && net.minecraft.util.Util.getMillis() / 500L % 2L == 0L) {
                int at = left + 5 + (int) Type.BODY.width(text);
                graphics.fill(at, top + 12, at + 1, top + 20, INK);
            }
        }

        @Override
        boolean press(int left, int top, int right, double x, double y) {
            if (live.getAsBoolean() && y >= top + 9 && y < top + 23) write(true);
            return false;
        }

        @Override
        void reset() { PhotoLook.caption = ""; }
    }

    void write(boolean on) {
        if (writing == on) return;
        writing = on;
        Minecraft.getInstance().onTextInputFocusChange(owner, on);
        if (on) Sounds.press();
    }

    static boolean within(double x, double y, int left, int top, int right, int bottom) { return x >= left && x < right && y >= top && y < bottom; }

    boolean over(double x, double y) { return within(x, y, left - 2, top, left + WIDE + GAP, top + TALL + 3); }

    private PhotoFrame.Box tab(int each) { return new PhotoFrame.Box(left + PAD + each * 27, top + 7, left + PAD + each * 27 + 24, top + 7 + 19); }

    private PhotoFrame.Box button(int which) {
        int bottom = top + TALL - 8, right = left + WIDE - PAD;
        return switch (which) {
            case 0 -> new PhotoFrame.Box(left + PAD, bottom - 20, right - 40, bottom);
            case 1 -> new PhotoFrame.Box(right - 37, bottom - 20, right - 20, bottom);
            default -> new PhotoFrame.Box(right - 17, bottom - 20, right, bottom);
        };
    }

    private PhotoFrame.Box resetter() {
        int right = left + WIDE - PAD, wide = (int) Type.BODY.width(PhotoFrame.say("reset"));
        return new PhotoFrame.Box(right - wide - 1, top + 29, right + 1, top + 41);
    }

    void draw(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float out, float seconds) {
        if (out <= 0.0f) return;
        int shift = Math.round((1.0f - out) * (WIDE + 2 * GAP + 4));
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(shift, 0);
        if (shift > 1) mouseX = mouseY = -1000;
        Plate.draw(graphics, left, top, left + WIDE, top + TALL, GROUND, EDGE, LIP, 2);
        for (int each = 0; each < PAGES.length; each++) {
            var box = tab(each);
            boolean mine = page == each, over = within(mouseX, mouseY, box.left(), box.top(), box.right(), box.bottom());
            raised[each] += ((mine ? 2.0f : over ? 1.0f : 0.0f) - raised[each]) * Math.min(1.0f, seconds * 18.0f);
            int rise = Math.round(raised[each]), fill = mine ? HONEY : TINTS[each];
            Plate.tinted(graphics, box.left(), box.top() - rise, box.right(), box.bottom() - rise, fill, mine ? HONEY_LIP : Plate.toward(fill, 0xFF000000, 0.4f), 1 + rise);
            String[] icon = ICONS[each];
            PhotoIcons.draw(graphics, icon, box.left() + (box.wide() - PhotoIcons.wide(icon)) / 2, box.top() - rise + (box.tall() - icon.length) / 2, 1, 0xFF3A2A4C, 0xFFFFF7E6);
        }
        Type.BODY.draw(graphics, PhotoFrame.say("page." + PAGES[page]), left + PAD, top + 31, HONEY);
        var reset = resetter();
        boolean overReset = within(mouseX, mouseY, reset.left(), reset.top(), reset.right(), reset.bottom());
        Type.BODY.draw(graphics, PhotoFrame.say("reset"), reset.left() + 1, top + 31, overReset ? ROSE : QUIET);
        int y = top + HEAD;
        for (var row : pages.get(page)) {
            row.draw(graphics, left + PAD, y, left + WIDE - PAD, mouseX, mouseY);
            y += row.tall;
        }
        for (int which = 0; which < 3; which++) {
            var box = button(which);
            boolean over = within(mouseX, mouseY, box.left(), box.top(), box.right(), box.bottom());
            int rise = over ? 1 : 0, fill = which == 0 ? over ? Plate.toward(HONEY, KNOB, 0.2f) : HONEY : which == 1 ? 0xFFB69EEA : ROSE;
            Plate.tinted(graphics, box.left(), box.top() - rise, box.right(), box.bottom() - rise, fill, which == 0 ? HONEY_LIP : Plate.toward(fill, 0xFF000000, 0.42f), 2 + rise);
            if (which == 0) {
                String take = PhotoFrame.say("take");
                int text = (int) Type.BODY.width(take), all = text + 14;
                boolean pictured = all <= box.wide() - 6;
                int from = box.left() + (box.wide() - (pictured ? all : text) + 1) / 2;
                if (pictured) PhotoIcons.draw(graphics, PhotoIcons.CAMERA, from - 1, box.top() + 6 - rise, 1, INK, 0xFFFFF7E6);
                Type.BODY.draw(graphics, take, pictured ? from + 13 : from, box.top() + 5 - rise, INK);
            } else {
                String[] icon = which == 1 ? PhotoIcons.EYE : PhotoIcons.CROSS;
                PhotoIcons.draw(graphics, icon, box.left() + (box.wide() - PhotoIcons.wide(icon)) / 2, box.top() + (box.tall() - icon.length) / 2 - rise, 1, INK, INK);
            }
        }
        pose.popMatrix();
    }

    // what a press on the panel asks the screen to do
    enum Ask { NOTHING, TAKE, HIDE, LEAVE }

    Ask press(double x, double y, boolean second) {
        held = null;
        boolean wasWriting = writing;
        for (int each = 0; each < PAGES.length; each++) {
            var box = tab(each);
            if (!within(x, y, box.left(), box.top(), box.right(), box.bottom())) continue;
            turn(each);
            return Ask.NOTHING;
        }
        var reset = resetter();
        if (within(x, y, reset.left(), reset.top(), reset.right(), reset.bottom())) {
            for (var row : pages.get(page)) row.reset();
            Sounds.all(false);
            return Ask.NOTHING;
        }
        for (int which = 0; which < 3; which++) {
            var box = button(which);
            if (within(x, y, box.left(), box.top(), box.right(), box.bottom())) return Ask.values()[which + 1];
        }
        int from = left + PAD, to = left + WIDE - PAD, at = top + HEAD;
        boolean written = false;
        for (var row : pages.get(page)) {
            if (within(x, y, from - 2, at, to + 2, at + row.tall)) {
                if (second) {
                    row.reset();
                    Sounds.point();
                } else {
                    if (row.press(from, at, to, x, y)) held = row;
                    written = row instanceof Writing;
                }
                break;
            }
            at += row.tall;
        }
        if (wasWriting && !written) write(false);
        return Ask.NOTHING;
    }

    void turn(int to) {
        write(false);
        if (to == page) return;
        page = Math.floorMod(to, PAGES.length);
        Sounds.page();
    }

    void step(int by) { turn(Math.floorMod(page + by, PAGES.length)); }

    boolean drag(double x) {
        if (held == null) return false;
        held.drag(left + PAD, left + WIDE - PAD, x);
        return true;
    }

    void release() { held = null; }

    void scroll(double x, double y, int steps) {
        int at = top + HEAD;
        for (var row : pages.get(page)) {
            if (within(x, y, left, at, left + WIDE, at + row.tall)) {
                row.scroll(steps);
                return;
            }
            at += row.tall;
        }
    }
}
