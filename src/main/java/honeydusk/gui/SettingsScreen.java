package honeydusk.gui;

import honeydusk.HoneyduskOptions;
import honeydusk.Lacks;
import honeydusk.packs.ShaderPacks;
import honeydusk.Words;
import honeydusk.render.LandAgain;
import honeydusk.render.Picture;
import java.util.ArrayList;
import java.util.List;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

public final class SettingsScreen extends Screen {
    // one dark ground under everything, and the colours the plates are made in
    private static final int GROUND = 0xFF151B2B, CHECK = 0xFF182033, BLUE = 0xFF7CA8E6, HONEY = 0xFFFFC55C, HONEY_LIP = 0xFF96601E, ROSE = 0xFFEE9CA0, CREAM = 0xFFFFF3DA,
            INK = 0xFF2C1E3A, PALE = 0xFFE8F0FF, GROOVE = 0xFF5A4A70, ACCENT = 0xFFFFB84D, WARM = 0xFFD9892A,
            KNOB = 0xFFFFFFFF, ASLEEP = 0xFFB9A9BE, GOOD = 0xFF4FB866, WARN = 0xFFE0A030, BAD = 0xFFE0605A;
    private static final int MARK = 7, CROSS = 8, SCREEN = 9, EXTRAS = 10, TUNING = 11, INTERFACE = 12, PILE = 13, GROWING = 14;
    // the numbers the game gives the two mouse buttons
    private static final int LEFT = InputConstants.MOUSE_BUTTON_LEFT, RIGHT = InputConstants.MOUSE_BUTTON_RIGHT;
    // how wide the sheet of drawings is, in pixels
    private static final int SHEET = 240;

    // the first page has the honey mark, those after it have the drawings of the sheet in their order
    // how many bands a card is cut into to bend as jelly
    private static final int BANDS = 16;
    // set while the game's own video settings are being opened from here, so they are let through
    public static boolean openingGameSettings;

    private enum Takes { NOTHING, LAND, SHADERS, RESTART }

    private enum Cost { NONE, LOW, MEDIUM, HIGH }

    private record Switch(String key, Cost cost, Takes takes) {}

    // what a switch costs as it was measured on this PC, and the guess until then
    private static Cost weighed(String key, Cost guess) {
        int weight = honeydusk.budget.Costs.weight(key);
        return weight < 0 ? guess : Cost.values()[weight];
    }

    // each page's pastel and its drawing in the sheet
    private static final java.util.Map<String, int[]> DRESS = java.util.Map.ofEntries(java.util.Map.entry("home", new int[] {0xFFB69EEA, MARK}),
            java.util.Map.entry("general", new int[] {0xFFF0D480, 0}), java.util.Map.entry("quality", new int[] {0xFFF6B68C, 1}), java.util.Map.entry("renderer", new int[] {0xFF88BAEE, 2}), java.util.Map.entry("upscaler", new int[] {0xFF7ECCC8, GROWING}),
            java.util.Map.entry("sky_and_weather", new int[] {0xFFB69EEA, 3}), java.util.Map.entry("shaders", new int[] {0xFFEE9CC4, 4}), java.util.Map.entry("packs", new int[] {0xFFA6B4F6, PILE}),
            java.util.Map.entry("light", new int[] {0xFFF0D480, 5}), java.util.Map.entry("nature", new int[] {0xFF96D6AC, 6}), java.util.Map.entry("interface", new int[] {0xFFF6B68C, INTERFACE}),
            java.util.Map.entry("extras", new int[] {0xFFEE9CC4, EXTRAS}), java.util.Map.entry("tuning", new int[] {0xFF7ECCC8, TUNING}));

    private record Page(String name, int tint, int drawing, List<Switch> switches, List<Shelf> options) {
        Page(String name, List<Switch> switches, List<Shelf> options) { this(name, DRESS.get(name)[0], DRESS.get(name)[1], switches, options); }
    }

    // some of the game's own options under one heading
    private record Shelf(String group, List<OptionInstance<?>> options) {}

    // the names of the first page, of the page of Honeydusk's numbers, of the one for shader packs and of the upscaler's
    private static final String HOME = "home", NUMBERS = "tuning", PACKS = "packs", UPSCALER = "upscaler";

    private abstract class Row {
        // where the row lies in the list and how tall it is, set as the page is laid out
        int top, height, left, right;
        // the page it belongs to, which it takes its colour from wherever it is shown
        final int home;
        // how far it has sunk into waiting for a switch it needs, 0 to 1
        float asleep = -1.0f;

        Row(int home) { this.home = home; }

        int tint() { return pages.get(home).tint; }

        // what the row is known by, the same wherever it is listed
        abstract String id();

        // whether it is there to be pressed
        boolean answers() { return true; }

        // what the game lacks for it, in words that stand on it, or null. it can be looked at then but not switched
        String lacks() { return null; }

        // what it would do more with, in words that stand on it while it works, or null
        String partly() { return null; }

        // whether a press or a key does anything to it
        final boolean turns() { return answers() && lacks() == null; }

        // whether a card spans more than one column and tells about itself beside its picture, and whether all it has to tell found room there
        boolean broad, told;
        // whether the row was in sight in the last frame
        boolean seen;
        // where it stood before the list was laid out anew, and how far it still is from its new place
        float fromX = Float.NaN, fromY;
        final Spring glideX = new Spring(), glideY = new Spring();

        // takes the place and the state of the row that stood for the same thing
        void follow(Row before, float scrolled) {
            fromX = before.left + before.glideX.at;
            fromY = before.top + before.glideY.at - scrolled;
            slid = before.slid;
            asleep = before.asleep;
            lift.at = before.lift.at;
            glides = true;
        }

        boolean glides;

        // the key of the switch that keeps this one from showing, or null
        String waits() { return null; }

        private String waiting;
        private int waitingSince = -1;

        // the same, asked anew only once an option has changed
        final String waiting() {
            if (waitingSince != HoneyduskOptions.changes()) {
                waitingSince = HoneyduskOptions.changes();
                waiting = waits();
            }
            return waiting;
        }

        // the number that stands by its slider, or null
        String reading() { return null; }

        // moves a slider by one step, says whether there is a slider
        boolean nudge(int way) { return false; }

        List<String> lines = List.of();
        // the words beside a broad card's picture, broken to these widths
        List<String> title, says = List.of();
        int besideWide = -1, besideTall;
        // where the pointer stood as it was last pressed
        int pressedAt = Integer.MIN_VALUE;
        // how far the row's switch has slid on, and how far its highlight has come up, each 0 to 1
        float slid = -1.0f, lifted;
        // how fast the switch is sliding
        float sliding;
        final Spring lift = new Spring(), squash = new Spring();
        // how far the row is pulled out of shape by the pointer that holds it, across and down
        final Spring pullX = new Spring(), pullY = new Spring();
        // how long the pointer has been on the row, in seconds, for the gleam that crosses it
        float gleamed;
        Spring[] jellyX, jellyY;
        float heldAt = 0.5f;
        // a card out of shape lies over its neighbours
        boolean bent;

        boolean jelly(float seconds, boolean held) {
            if (jellyX == null) {
                if (!held) return false;
                jellyX = new Spring[BANDS + 1];
                jellyY = new Spring[BANDS + 1];
                for (int line = 0; line <= BANDS; line++) {
                    jellyX[line] = new Spring();
                    jellyY[line] = new Spring();
                }
            }
            boolean moving = false;
            for (int line = 0; line <= BANDS; line++) {
                float far = line / (float) BANDS - heldAt, near = (float) Math.exp(-far * far / 0.4f);
                float lag = 1.0f + Math.abs(far) * 1.6f;
                jellyX[line].move(held ? pullX.at * (0.5f + 0.5f * near) : 0.0f, seconds, (held ? 620.0f : 250.0f) / lag, held ? 22.0f : 6.0f);
                jellyY[line].move(held ? pullY.at * (0.35f + 0.65f * near) : 0.0f, seconds, (held ? 620.0f : 250.0f) / lag, held ? 22.0f : 6.0f);
                moving |= Math.abs(jellyX[line].at) + Math.abs(jellyY[line].at) > 0.4f || Math.abs(jellyX[line].speed) + Math.abs(jellyY[line].speed) > 4.0f;
            }
            return moving || held;
        }

        void quiver(float by) {
            jelly(0.0f, true);
            for (int line = 0; line <= BANDS; line++) {
                // one wave from the top of the card to its foot, so the bands stay in line with each other
                jellyX[line].speed += by * (float) Math.sin(line * Math.PI * 2.0 / BANDS);
            }
        }
        // whether the row's switch has just been set on, and owes the screen a burst of sparks
        boolean burst;

        abstract String name();

        String about() { return ""; }

        String value() { return null; }

        String picture() { return null; }

        Cost cost() { return null; }

        Takes takes() { return Takes.NOTHING; }

        int controlWidth() { return 24; }

        // how long its slider is, longer in a row that spans more than its column
        final int groove() { return control + Math.max(0, right - left - column); }

        boolean lit() { return true; }

        // whether its card stands in full colour
        boolean bright() { return lit(); }

        // what is drawn at the row's end needs so much room
        int box() { return 0; }

        abstract void drawControl(GuiGraphicsExtractor graphics, int left, int middle, int right, boolean hovered, float seconds);

        abstract void click(double across, int button);

        void drag(double across) {}

        void release() {}

        void slide(GuiGraphicsExtractor graphics, int right, int middle, boolean on, boolean hovered, float seconds) {
            float goal = on ? 1.0f : 0.0f;
            spring(this, goal, seconds);
            lever(graphics, right - 24, middle, slid, sliding, hovered, 0.0f);
        }
    }

    private record Group(String name, List<String> keys) {}

    // Honeydusk's pages: each its name, then the switches that stand on it
    private static final String[][] SHELVES = {
            {"renderer", "terrain-batching", "face-culling", "leaf-culling", "far-leaf-culling", "detail-culling", "ground-occlusion", "land-sight", "translucent-face-culling",
                    "creature-pace", "quick-response", "even-frames", "keep-frames", "menu-panorama"},
            {UPSCALER, "world-scale"},
            {"sky_and_weather", "cloud-layers", "cloud-stroke", "cloud-shadows", "sky-glow", "starry-sky", "shooting-stars", "aurora", "aurora-everywhere", "end-nebula",
                    "morning-mist", "slanted-rain", "lightning-flash", "sandstorms"},
            {"shaders", "shaders", "fast-shaders", "sun-shadows", "bloom", "light-shafts", "ambient-occlusion", "color-grading", "underwater", "heat-haze", "antialiasing", "depth-of-field"},
            {"light", "dynamic-lights", "breathing-light", "colored-light", "lamp-life", "shining-ores", "fireflies", "lava-bubbles", "portal-motes", "end-motes"},
            {"nature", "biome-atmosphere", "biome-tints", "waving-plants", "waving-leaves", "waving-water", "lantern-sway", "falling-leaves", "floating-petals", "leaf-litter", "drifting-seeds",
                    "shore-lines", "water-murk", "marsh-life", "water-ripples", "splashes", "boat-wake", "waterfall-foam", "sea-glow", "cave-dust", "nether-mist", "crumbs", "creature-crumbs"},
            {"interface", "look-plate", "pickup-notes", "gear-plate", "effect-timers", "low-health", "peek-food", "peek-map", "smooth-scroll", "item-play", "hotbar-glide", "window-pop", "shulker-peek", "chat-arrival", "chat-style", "chat-sound", "pointer-theme", "pointer-style", "pointer-trail", "pointer-sound", "tab-heads"},
            {"extras", "skin-layers", "flowing-cape", "lid-swing", "door-swing", "resting-items", "soft-glint", "cat-eyes", "zoom-level", "zoom-scroll", "zoom-smooth", "camera-motion", "photo-mode", "model-gap-fix"}};

    private static final java.util.Map<String, int[]> CHOICES = java.util.Map.of("zoom-level", new int[] {2, 3, 4, 6, 8, 10}, "chat-style", new int[] {1, 2, 3, 4, 5}, "pointer-style", new int[] {1, 2}, "tab-heads", new int[] {1, 2, 3});

    // the buttons and numbers for this very PC, and the switches that go by them right below
    private static final String THIS_PC = "this_pc", FRAME_RATE = "frame_rate";

    // the groups, in the order they are listed, a page shows those it has switches of
    private static final List<Group> GROUPS = List.of(
            new Group(FRAME_RATE, List.of("keep-frames", "quick-response", "even-frames")),
            new Group("base", List.of("terrain-batching")),
            new Group("culling", List.of("face-culling", "leaf-culling", "far-leaf-culling", "detail-culling", "ground-occlusion", "land-sight", "translucent-face-culling")),
            new Group("creatures", List.of("creature-pace")),
            new Group("players", List.of("skin-layers", "flowing-cape")),
            new Group("chests", List.of("lid-swing")),
            new Group("doors", List.of("door-swing")),
            new Group("items", List.of("resting-items")),
            new Group("enchantments", List.of("soft-glint")),
            new Group("play_screen", List.of("look-plate", "pickup-notes", "gear-plate", "effect-timers", "low-health")),
            new Group("inventory", List.of("shulker-peek", "peek-map", "peek-food", "item-play", "hotbar-glide", "window-pop", "smooth-scroll")),
            new Group("sight", List.of("cat-eyes")),
            new Group("chat", List.of("chat-arrival", "chat-style", "chat-sound")),
            new Group("pointer", List.of("pointer-theme", "pointer-style", "pointer-trail", "pointer-sound")),
            new Group("player_list", List.of("tab-heads")),
            new Group("zoom", List.of("zoom-level", "zoom-scroll", "zoom-smooth")),
            new Group("camera", List.of("camera-motion", "photo-mode")),
            new Group("fixes", List.of("model-gap-fix")),
            new Group("menu", List.of("menu-panorama")),
            new Group("clouds", List.of("cloud-layers", "cloud-stroke", "cloud-shadows")),
            new Group("day_sky", List.of("sky-glow")),
            new Group("night_sky", List.of("starry-sky", "shooting-stars", "aurora", "aurora-everywhere", "end-nebula")),
            new Group("weather", List.of("morning-mist", "slanted-rain", "lightning-flash", "sandstorms")),
            new Group("pipeline", List.of("shaders", "fast-shaders")),
            new Group("light_and_glow", List.of("sun-shadows", "bloom", "light-shafts", "ambient-occlusion")),
            new Group("colour", List.of("color-grading", "underwater", "heat-haze")),
            new Group("lens", List.of("antialiasing", "depth-of-field")),
            new Group("lamps", List.of("dynamic-lights", "breathing-light", "colored-light", "lamp-life")),
            new Group("sparks_and_glints", List.of("shining-ores", "fireflies", "lava-bubbles")),
            new Group("other_worlds", List.of("portal-motes", "end-motes")),
            new Group("air_and_colour", List.of("biome-atmosphere", "biome-tints")),
            new Group("wind", List.of("waving-plants", "waving-leaves", "waving-water", "lantern-sway")),
            new Group("leaves", List.of("falling-leaves", "floating-petals", "leaf-litter", "drifting-seeds")),
            new Group("water", List.of("shore-lines", "water-murk", "marsh-life", "water-ripples", "splashes", "boat-wake", "waterfall-foam", "sea-glow")),
            new Group("caves_and_the_nether", List.of("cave-dust", "nether-mist")),
            new Group("breaking", List.of("crumbs", "creature-crumbs")));

    // what came with this version of the mod, marked on its card and on its page
    private static final java.util.Set<String> FRESH = java.util.Set.of("quick-response", "even-frames", "door-swing", "soft-glint", "lantern-sway", "hotbar-glide", "window-pop", "tab-heads",
            "photo-mode", "look-plate", "pickup-notes", "gear-plate", "effect-timers", "low-health", "peek-food", "peek-map", "smooth-scroll", "sun-shadows", "drifting-seeds", "sea-glow",
            "keep-frames", "world-scale", "land-sight", "crumbs", "creature-crumbs", "lamp-life", "end-nebula");
    // the switch each switch and each number works through
    private static final java.util.Map<String, String> THROUGH = through();

    private static java.util.Map<String, String> through() {
        var through = new java.util.HashMap<String, String>();
        String[][] sets = {{"terrain-batching", "face-culling", "ground-occlusion", "land-sight"}, {"face-culling", "far-leaf-culling", "translucent-face-culling"},
                {"cloud-layers", "cloud-stroke", "cloud-count", "cloud-speed"}, {"cloud-shadows", "cloud-shadow-strength"}, {"aurora", "aurora-everywhere", "aurora-brightness"},
                {"starry-sky", "star-brightness"}, {"shooting-stars", "meteor-rate"}, {"shaders", "fast-shaders", "sun-shadows", "cloud-shadows", "light-shafts", "color-grading", "heat-haze", "antialiasing", "depth-of-field", "breathing-light"},
                {"sun-shadows", "sun-shadow-strength", "sun-shadow-distance"}, {"bloom", "bloom-strength"}, {"light-shafts", "shaft-strength"}, {"ambient-occlusion", "crease-strength"}, {"color-grading", "grade-strength", "vignette-strength"},
                {"heat-haze", "haze-strength"}, {"depth-of-field", "focus-strength"}, {"colored-light", "lamp-strength"}, {"dynamic-lights", "carried-strength"},
                {"waving-water", "wave-strength"}, {"slanted-rain", "rain-amount"}, {"splashes", "splash-size"}, {"lantern-sway", "lantern-strength"}, {"chat-arrival", "chat-style", "chat-sound", "chat-speed"},
                {"pointer-theme", "pointer-style", "pointer-trail", "pointer-sound", "pointer-size"}, {"pointer-trail", "trail-length"},
                {"hotbar-glide", "hotbar-speed"}, {"window-pop", "window-speed"}, {"door-swing", "door-speed"}, {"lid-swing", "lid-speed"}, {"flowing-cape", "cape-strength"},
                {"soft-glint", "glint-strength"}, {"camera-motion", "camera-strength"}, {"world-scale", "world-share"}};
        for (String[] set : sets) for (int at = 1; at < set.length; at++) through.put(set[at], set[0]);
        return java.util.Map.copyOf(through);
    }
    // the pages whose switches work through the switch for all of Sweet Visuals
    private static final java.util.Set<String> SWEET = java.util.Set.of("sky_and_weather", "shaders", "light", "nature");
    // the numbers that have no switch of their own and work through the one for all of Sweet Visuals
    private static final java.util.Set<String> SWEET_NUMBERS = java.util.Set.of("wind-strength", "ambience-amount");
    // what only the full shaders do
    private static final java.util.Set<String> FULL = java.util.Set.of("bloom", "light-shafts", "heat-haze", "antialiasing", "depth-of-field");

    // the nearest switch that keeps this one from showing, or null where nothing does
    private static String waitsFor(String key, boolean sweet) {
        String held = HoneyduskOptions.heldBy(key);
        if (held != null) return held;
        if (sweet && !HoneyduskOptions.visuals()) return "visuals";
        String needed = THROUGH.get(key);
        if (needed != null && !HoneyduskOptions.get(needed)) return needed;
        if (FULL.contains(key) && HoneyduskOptions.get("shaders") && HoneyduskOptions.get("fast-shaders")) return "fast-shaders";
        return needed == null ? null : waitsFor(needed, false);
    }

    private final class HeaderRow extends Row {
        private final String group, name;
        final List<Row> under = new ArrayList<>();
        // plates of words under its rows
        final List<NoteRow> notes = new ArrayList<>();
        // how many of the group's switches are on, and how many it has
        int on, all;
        // where its plate stands, the dots run from it to either end of the row
        int middle;

        HeaderRow(String group, String name, int home) {
            super(home);
            this.group = group;
            this.name = name;
        }

        @Override String name() { return name; }

        void count() {
            on = all = 0;
            for (var row : under) {
                if (!(row instanceof SwitchRow) || row.value() != null || row.lacks() != null || row.home == packsAt && packsAt > 0) continue;
                all++;
                if (row.lit()) on++;
            }
        }

        @Override String id() { return "group " + group + " " + name; }

        @Override boolean answers() { return false; }

        @Override void drawControl(GuiGraphicsExtractor graphics, int left, int middle, int right, boolean hovered, float seconds) {}

        @Override void click(double across, int button) {}
    }

    // one of the looks as a large plate with a picture of what it makes of the world
    private final class LookRow extends Row {
        private final int look;

        LookRow(int look) {
            super(0);
            this.look = look;
        }

        @Override int tint() { return LOOK_TINTS[look]; }

        @Override String id() { return "look " + look; }

        @Override String name() { return Words.say("honeydusk.look." + LOOKS[look]); }

        @Override String about() { return Words.say("honeydusk.look." + LOOKS[look] + ".about"); }

        @Override String picture() { return "look-" + LOOKS[look]; }

        @Override Cost cost() { return Cost.values()[look]; }

        @Override boolean lit() { return wornLook == look; }

        @Override void drawControl(GuiGraphicsExtractor graphics, int left, int middle, int right, boolean hovered, float seconds) {}

        @Override void click(double across, int button) {
            wear(look);
            burst(listLeft() + (left + this.right) / 2.0f, listTop() + top - scroll + lookTall / 2.0f, blend(DUSK, look * 0.21f));
        }
    }

    private class SwitchRow extends Row {
        final Switch each;

        SwitchRow(Switch each, int home) {
            super(home);
            this.each = each;
        }

        @Override String id() { return each.key; }

        @Override String lacks() {
            String lacks = Lacks.of(each.key);
            return lacks == null ? null : Words.say("honeydusk.lacks." + lacks);
        }

        @Override String partly() {
            String lacks = Lacks.partly(each.key);
            return lacks == null ? null : Words.say("honeydusk.partly." + lacks);
        }

        @Override String waits() { return waitsFor(each.key, SWEET.contains(pages.get(home).name)); }

        @Override String name() { return Words.say("honeydusk.option." + each.key); }

        @Override String about() {
            String text = Words.say("honeydusk.option." + each.key + ".about");
            String lacks = waiting() == null ? Lacks.partly(each.key) : null;
            if (lacks != null) text += " " + Words.say("honeydusk.partly." + lacks + ".about");
            return each.key.equals("photo-mode") ? text.formatted(honeydusk.Keys.photoKey()) : text;
        }

        @Override String picture() { return each.key; }

        @Override Cost cost() { return each.cost == null ? null : weighed(each.key, each.cost); }

        @Override Takes takes() { return each.takes; }

        @Override boolean lit() { return Lacks.of(each.key) == null && (CHOICES.containsKey(each.key) || HoneyduskOptions.get(each.key)); }

        @Override String value() { return !CHOICES.containsKey(each.key) ? null
                    : (each.key.equals("chat-style") || each.key.equals("pointer-style") || each.key.equals("tab-heads")) ? Words.say("honeydusk.option." + each.key + "." + HoneyduskOptions.number(each.key)) : HoneyduskOptions.number(each.key) + "×"; }

        @Override void drawControl(GuiGraphicsExtractor graphics, int left, int middle, int right, boolean hovered, float seconds) {
            slide(graphics, right, middle, lit(), hovered, seconds);
        }

        @Override void click(double across, int button) {
            int[] choices = CHOICES.get(each.key);
            if (choices != null) {
                // on to the next number, or back to the one before with the right button
                int at = 0;
                for (int choice = 0; choice < choices.length; choice++) if (choices[choice] == HoneyduskOptions.number(each.key)) at = choice;
                int next = Math.floorMod(at + (button == RIGHT ? -1 : 1), choices.length);
                remember(kept(List.of(each.key)), false);
                HoneyduskOptions.number(each.key, choices[next]);
                squash.speed -= 6.0f;
                Sounds.step(next / (float) (choices.length - 1));
                return;
            }
            remember(kept(List.of(each.key)), false);
            HoneyduskOptions.set(each.key, !HoneyduskOptions.get(each.key));
            noteChange(each.takes);
            burst = HoneyduskOptions.get(each.key);
            Sounds.set(burst);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private final class OptionRow extends Row {
        private final OptionInstance option;
        private final OptionView view;
        private final Takes takes;
        // the value under the slider while it is held, set on the option when it is let go
        private Object held;

        OptionRow(OptionInstance<?> option, int home) {
            super(home);
            this.option = option;
            view = (OptionView) (Object) option;
            var options = Minecraft.getInstance().options;
            takes = option == gameOption(options, "mipmapLevels") || option == gameOption(options, "textureFiltering")
                    || option == gameOption(options, "maxAnisotropyBit") ? Takes.SHADERS
                    : option == gameOption(options, "preferredGraphicsBackend") ? Takes.RESTART : Takes.NOTHING;
        }

        @Override String id() { return "game " + name(); }

        @Override String name() { return view.honeydusk$caption().getString(); }

        @Override Takes takes() { return takes; }

        @Override boolean lit() { return !(option.get() instanceof Boolean on) || on; }

        @Override int controlWidth() { return option.get() instanceof Boolean ? 24 : view.honeydusk$slides() ? groove() : Math.max(Math.max(control, box()), Math.min(boxed, right - left - written(name()) - 18)); }

        // the box is as wide as its longest value needs
        @Override int box() {
            if (option.get() instanceof Boolean || view.honeydusk$slides()) return 0;
            int most = written(brief(valueText()));
            for (Object choice : view.honeydusk$choices()) most = Math.max(most, written(brief(text(choice))));
            return most + 26;
        }

        // a value that would push the option's name out goes without what it says in brackets
        private String brief(String text) {
            int bracket = text.indexOf(" (");
            return bracket > 0 && written(text) + 26 + written(name()) + 20 > column ? text.substring(0, bracket) : text;
        }

        @Override String reading() { return option.get() instanceof Boolean || !view.honeydusk$slides() ? null : valueText(); }

        @Override boolean nudge(int way) {
            if (option.get() instanceof Boolean || !view.honeydusk$slides()) return false;
            double from = view.honeydusk$share(option.get());
            // on to the first value the slider holds that way
            for (int step = 1; step <= 200; step++) {
                Object there = view.honeydusk$valueAt(Math.max(0.0, Math.min(1.0, from + way * step / 200.0)));
                if (there == null || there.equals(option.get())) continue;
                set(there);
                Sounds.step((float) Math.max(0.0, Math.min(1.0, view.honeydusk$share(there))));
                break;
            }
            return true;
        }

        private Object shownValue() { return held != null ? held : option.get(); }

        private String valueText() { return text(shownValue()); }

        private String text(Object value) {
            String full = view.honeydusk$text(value).getString();
            String lead = name() + ": ";
            if (full.startsWith(lead)) return full.substring(lead.length());
            // some values come with a shorter name of their option before them
            int colon = full.indexOf(": ");
            return colon < 0 ? full : full.substring(colon + 2);
        }

        @Override void drawControl(GuiGraphicsExtractor graphics, int left, int middle, int right, boolean hovered, float seconds) {
            if (option.get() instanceof Boolean on) {
                slide(graphics, right, middle, on, hovered, seconds);
            } else if (view.honeydusk$slides()) {
                slider(graphics, left, middle, right, view.honeydusk$share(shownValue()), valueText(), hovered, held != null || turning && keyedRow == this, 0.0f);
            } else {
                String text = brief(valueText());
                left = right - controlWidth();
                Plate.tinted(graphics, left, middle - 8, right, middle + 6, hovered ? HONEY : mix(tint(), KNOB, 0.7f), hovered ? HONEY_LIP : darker(tint(), 0.35f), 1);
                write(graphics, text, (left + right - written(text)) / 2, middle - 4, INK);
                write(graphics, "‹", left + 5, middle - 4, hovered ? INK : darker(tint(), 0.4f));
                write(graphics, "›", right - 5 - written("›"), middle - 4, hovered ? INK : darker(tint(), 0.4f));
            }
        }

        private void set(Object value) {
            if (value == null || value.equals(option.get())) return;
            var before = standing(option);
            // a slide of the hand is one change, however many values it runs over
            if (noted != this) remember(() -> setGame(before), false);
            if (grabbed == this) noted = this;
            setGame(java.util.Map.of(option, value));
            noteChange(takes());
        }

        @Override void click(double across, int button) {
            if (option.get() instanceof Boolean on) {
                set(!on);
                Sounds.set(!on);
            } else if (view.honeydusk$slides()) {
                if (button == LEFT && across >= 0.0) drag(across);
            } else {
                List<Object> list = view.honeydusk$choices();
                int at = list.indexOf(option.get());
                boolean back = button == RIGHT || across >= 0.0 && across < controlWidth() / 4.0;
                if (!list.isEmpty()) {
                    int next = Math.floorMod(at + (back ? -1 : 1), list.size());
                    set(list.get(next));
                    Sounds.step(list.size() > 1 ? next / (float) (list.size() - 1) : 0.5f);
                }
            }
        }

        @Override void drag(double across) {
            if (grabButton != LEFT || !view.honeydusk$slides()) return;
            Object under = view.honeydusk$valueAt(Math.max(0.0, Math.min(1.0, (across - 4.0) / (controlWidth() - 8))));
            if (held != null && !held.equals(under) && Util.getMillis() - ticked > 40L) {
                ticked = Util.getMillis();
                Sounds.tick((float) Math.max(0.0, Math.min(1.0, view.honeydusk$share(under))));
            }
            held = under;
        }

        @Override void release() {
            if (held == null) return;
            var value = held;
            held = null;
            set(value);
            Sounds.step((float) Math.max(0.0, Math.min(1.0, view.honeydusk$share(value))));
        }
    }

    private void slider(GuiGraphicsExtractor graphics, int left, int middle, int right, double value, String text, boolean hovered, boolean held, float asleep) {
        double share = Math.max(0.0, Math.min(1.0, value));
        boolean live = hovered || held;
        if (!stacked) write(graphics, text, left - 8 - written(text), middle - 4, held ? HONEY_LIP : INK);
        int groove = middle - 3;
        graphics.fill(left, groove, right, groove + 6, INK);
        graphics.fill(left + 1, groove + 1, right - 1, groove + 5, GROOVE);
        int travel = right - left - 8, knob = left + (int) Math.round(travel * share);
        int honey = mix(live ? mix(HONEY, KNOB, 0.15f) : HONEY, ASLEEP, asleep);
        if (knob + 3 > left + 1) {
            graphics.fill(left + 1, groove + 1, knob + 4, groove + 5, honey);
            graphics.fill(left + 1, groove + 1, knob + 4, groove + 2, mix(honey, KNOB, 0.4f));
            graphics.fill(left + 1, groove + 4, knob + 4, groove + 5, darker(honey, 0.25f));
        }
        for (int quarter = 1; quarter < 4; quarter++) {
            int mark = left + 4 + travel * quarter / 4;
            graphics.fill(mark, groove + 1, mark + 1, groove + 5, mark < knob ? darker(honey, 0.2f) : mix(GROOVE, KNOB, 0.15f));
        }
        int wide = held ? 10 : 8, tall = held ? 8 : 10, handleLeft = knob + 4 - wide / 2, handleTop = groove + 3 - tall / 2 - (hovered && !held ? 1 : 0);
        graphics.fill(handleLeft - 1, handleTop - 1, handleLeft + wide + 1, handleTop + tall + 1, INK);
        graphics.fill(handleLeft, handleTop, handleLeft + wide, handleTop + tall, held ? CREAM : KNOB);
        graphics.fill(handleLeft, handleTop + tall - 2, handleLeft + wide, handleTop + tall, 0xFFD8CCE0);
    }

    private record Tune(String group, String key, int step, String unit) {
        int low() { return HoneyduskOptions.lowest(key); }

        int high() { return HoneyduskOptions.highest(key); }
    }

    // Honeydusk's numbers, in the order the page of numbers lists them
    private static final List<Tune> TUNES = List.of(
            new Tune(THIS_PC, "frame-goal", 5, ""),
            new Tune(UPSCALER, "world-share", 10, "%"),
            new Tune("clouds", "cloud-count", 1, ""),
            new Tune("clouds", "cloud-speed", 25, "%"),
            new Tune("clouds", "cloud-shadow-strength", 25, "%"),
            new Tune("light_and_glow", "sun-shadow-strength", 25, "%"),
            new Tune("light_and_glow", "sun-shadow-distance", 16, ""),
            new Tune("light_and_glow", "bloom-strength", 25, "%"),
            new Tune("light_and_glow", "shaft-strength", 25, "%"),
            new Tune("light_and_glow", "crease-strength", 25, "%"),
            new Tune("colour", "grade-strength", 25, "%"),
            new Tune("colour", "vignette-strength", 25, "%"),
            new Tune("colour", "haze-strength", 25, "%"),
            new Tune("wind", "wind-strength", 25, "%"),
            new Tune("wind", "lantern-strength", 25, "%"),
            new Tune("wind", "wave-strength", 25, "%"),
            new Tune("weather", "rain-amount", 25, "%"),
            new Tune("water", "splash-size", 25, "%"),
            new Tune("night_sky", "aurora-brightness", 25, "%"),
            new Tune("night_sky", "star-brightness", 25, "%"),
            new Tune("night_sky", "meteor-rate", 25, "%"),
            new Tune("lens", "focus-strength", 25, "%"),
            new Tune("lamps", "lamp-strength", 25, "%"),
            new Tune("lamps", "carried-strength", 25, "%"),
            new Tune("air_and_colour", "ambience-amount", 25, "%"),
            new Tune("inventory", "hotbar-speed", 25, "%"),
            new Tune("inventory", "window-speed", 25, "%"),
            new Tune("chat", "chat-speed", 25, "%"),
            new Tune("pointer", "pointer-size", 1, "×"),
            new Tune("pointer", "trail-length", 25, "%"),
            new Tune("enchantments", "glint-strength", 25, "%"),
            new Tune("doors", "door-speed", 25, "%"),
            new Tune("chests", "lid-speed", 25, "%"),
            new Tune("players", "cape-strength", 25, "%"),
            new Tune("camera", "camera-strength", 25, "%"));

    private final class TuneRow extends Row {
        private final Tune tune;
        private boolean held;

        TuneRow(Tune tune, int home) {
            super(home);
            this.tune = tune;
        }

        @Override String id() { return tune.key; }

        @Override String name() { return Words.say("honeydusk.option." + tune.key); }

        @Override String about() { return Words.say("honeydusk.option." + tune.key + ".about"); }

        @Override Takes takes() { return Takes.NOTHING; }

        @Override int controlWidth() { return groove(); }

        @Override String reading() { return HoneyduskOptions.number(tune.key) + tune.unit; }

        @Override String waits() {
            String through = THROUGH.get(tune.key);
            if (through == null) return SWEET_NUMBERS.contains(tune.key) && !HoneyduskOptions.visuals() ? "visuals" : null;
            for (var each : pages) if (each.switches != null) for (var known : each.switches) if (known.key.equals(through)) return waitsFor(tune.key, SWEET.contains(each.name));
            return waitsFor(tune.key, false);
        }

        private double share() { return shareOf(HoneyduskOptions.number(tune.key)); }

        private double shareOf(int number) { return (number - tune.low()) / (double) (tune.high() - tune.low()); }

        @Override void drawControl(GuiGraphicsExtractor graphics, int left, int middle, int right, boolean hovered, float seconds) {
            // a small mark over the groove shows where the mod sets the number, once it stands elsewhere
            if (HoneyduskOptions.moved(tune.key)) {
                int mark = left + 3 + (int) Math.round((right - left - 8) * shareOf(HoneyduskOptions.standard(tune.key)));
                graphics.fill(mark, middle - 7, mark + 2, middle - 5, darker(tint(), 0.45f));
            }
            slider(graphics, left, middle, right, share(), reading(), hovered, held || turning && keyedRow == this, Math.max(0.0f, asleep));
        }

        private void put(int number) {
            number = Math.max(tune.low(), Math.min(tune.high(), number));
            if (number == HoneyduskOptions.number(tune.key)) return;
            // a slide of the hand is one change, however many numbers it runs over
            if (noted != this) remember(kept(List.of(tune.key)), false);
            if (grabbed == this) noted = this;
            HoneyduskOptions.number(tune.key, number);
            noteChange(tune.key);
        }

        void standard() {
            put(HoneyduskOptions.standard(tune.key));
            Sounds.step((float) share());
        }

        @Override boolean nudge(int way) {
            put(HoneyduskOptions.number(tune.key) + way * tune.step);
            Sounds.step((float) share());
            return true;
        }

        @Override void click(double across, int button) {
            if (button == RIGHT) standard();
            else if (across >= 0.0) drag(across);
        }

        @Override void drag(double across) {
            if (grabButton != LEFT) return;
            int steps = (tune.high() - tune.low()) / tune.step, before = HoneyduskOptions.number(tune.key);
            put(tune.low() + (int) Math.round(Math.max(0.0, Math.min(1.0, (across - 4.0) / (controlWidth() - 8))) * steps) * tune.step);
            if (before != HoneyduskOptions.number(tune.key) && Util.getMillis() - ticked > 40L) {
                ticked = Util.getMillis();
                Sounds.tick((float) share());
            }
            held = true;
        }

        @Override void release() {
            if (held) Sounds.step((float) share());
            held = false;
        }
    }

    // a button that opens something in the world, so it rests while there is none. it stands in a plain row or, with a picture, as a card
    private final class PressRow extends Row {
        private final String what;
        private final boolean card;
        private final Runnable does;

        PressRow(String what, int home, boolean card, Runnable does) {
            super(home);
            this.what = what;
            this.card = card;
            this.does = does;
        }

        @Override String id() { return what; }

        @Override String name() { return Words.say("honeydusk.option." + what); }

        @Override String about() { return Words.say("honeydusk.option." + what + ".about"); }

        @Override boolean lit() { return minecraft.level != null; }

        @Override boolean bright() { return true; }

        @Override String picture() { return card ? what : null; }

        @Override String value() { return card ? says() : null; }

        // what a press does now
        private String says() {
            boolean runs = what.equals("frames") && honeydusk.burden.Burden.on();
            return Words.say(!lit() ? "honeydusk.screen.in_a_world" : runs ? "honeydusk.screen.stop" : "honeydusk.screen.start");
        }

        @Override int box() { return written(Words.say("honeydusk.screen.start")) + 16; }

        @Override int controlWidth() { return Math.max(control, box()); }

        @Override void drawControl(GuiGraphicsExtractor graphics, int left, int middle, int right, boolean hovered, float seconds) {
            boolean live = lit(), over = hovered && live;
            String text = says();
            left = right - controlWidth();
            Plate.tinted(graphics, left, middle - 8, right, middle + 6, over ? HONEY : mix(tint(), KNOB, 0.7f), over ? HONEY_LIP : darker(tint(), 0.35f), 1);
            write(graphics, text, (left + right - written(text)) / 2, middle - 4, live ? INK : mix(INK, tint(), 0.4f));
        }

        @Override void click(double across, int button) {
            if (!lit()) return;
            Sounds.press();
            does.run();
        }
    }

    // puts a set of switches and numbers back as the mod comes, at the second press
    private final class ResetRow extends Row {
        private final String what;
        private final java.util.Collection<String> keys;
        // how much longer a second press is waited for, in seconds
        private float sure;

        ResetRow(String what, java.util.Collection<String> keys, int home) {
            super(home);
            this.what = what;
            this.keys = keys;
        }

        @Override String id() { return what; }

        @Override String name() { return Words.say("honeydusk.option." + what); }

        @Override String about() { return Words.say("honeydusk.option." + what + ".about"); }

        @Override boolean lit() {
            for (String key : keys) if (HoneyduskOptions.moved(key)) return true;
            return false;
        }

        @Override int box() { return Math.max(written(Words.say("honeydusk.screen.reset")), written(Words.say("honeydusk.screen.sure"))) + 16; }

        @Override int controlWidth() { return Math.max(control, box()); }

        @Override void drawControl(GuiGraphicsExtractor graphics, int left, int middle, int right, boolean hovered, float seconds) {
            sure = Math.max(0.0f, sure - seconds);
            boolean asks = sure > 0.0f, live = lit();
            String text = Words.say(asks ? "honeydusk.screen.sure" : "honeydusk.screen.reset");
            left = right - controlWidth();
            int fill = asks ? ROSE : hovered && live ? HONEY : mix(tint(), KNOB, 0.7f);
            Plate.tinted(graphics, left, middle - 8, right, middle + 6, fill, asks ? darker(ROSE, 0.4f) : hovered && live ? HONEY_LIP : darker(tint(), 0.35f), 1);
            if (asks) graphics.fill(left + 1, middle + 4, left + 1 + Math.round((right - left - 2) * sure / 3.0f), middle + 5, darker(ROSE, 0.4f));
            write(graphics, text, (left + right - written(text)) / 2, middle - 4, live ? INK : mix(INK, tint(), 0.4f));
        }

        @Override void click(double across, int button) {
            if (!lit()) return;
            if (sure <= 0.0f) {
                sure = 3.0f;
                Sounds.step(0.2f);
                return;
            }
            sure = 0.0f;
            remember(kept(keys), true);
            for (String key : keys) {
                if (!HoneyduskOptions.moved(key)) continue;
                HoneyduskOptions.reset(key);
                noteChange(key);
            }
            for (var row : rows) row.squash.speed -= 9.0f;
            Sounds.all(true);
        }
    }

    // words on a plate of their own over the whole width: a heading, a tag, and what there is to say
    private final class NoteRow extends Row {
        private final String key, heading, tag;
        private final List<String> words;
        private final int fill, drawing;
        // each part of the words, broken to lines
        private final List<List<String>> parts = new ArrayList<>();

        NoteRow(String key, String heading, String tag, int fill, int drawing, int home, String... words) {
            super(home);
            this.key = key;
            this.heading = heading;
            this.tag = tag;
            this.fill = fill;
            this.drawing = drawing;
            this.words = List.of(words);
        }

        @Override String id() { return "note " + key; }

        @Override boolean answers() { return false; }

        @Override String name() { return heading; }

        // where its words begin, right of the drawing where there is one
        int from() { return drawing < 0 || laidOutWidth < 300 ? 12 : 58; }

        void lay(int wide) {
            parts.clear();
            height = 12 + (heading == null ? 0 : 20);
            for (int part = 0; part < words.size(); part++) {
                // the tag stands in front of the last of the words
                parts.add(Type.BODY.wrap(words.get(part), wide - from() - 14 - (tagged(part) ? written(tag) + 16 : 0)));
                height += parts.get(part).size() * 10 + (part > 0 ? 7 : 0);
            }
            if (drawing >= 0) height = Math.max(height, 52);
            height += 4;
        }

        boolean tagged(int part) { return tag != null && part == words.size() - 1; }

        @Override void drawControl(GuiGraphicsExtractor graphics, int left, int middle, int right, boolean hovered, float seconds) {}

        @Override void click(double across, int button) {}
    }

    // a plain row with a button at its end
    private final class DoorRow extends Row {
        private final String key;
        private final Runnable opens;

        DoorRow(String key, Runnable opens, int home) {
            super(home);
            this.key = key;
            this.opens = opens;
        }

        @Override String id() { return key; }

        @Override String name() { return Words.say("honeydusk.option." + key); }

        @Override String about() { return Words.say("honeydusk.option." + key + ".about"); }

        @Override int controlWidth() { return written(Words.say("honeydusk.screen.open")) + 16; }

        @Override void drawControl(GuiGraphicsExtractor graphics, int left, int middle, int right, boolean hovered, float seconds) {
            left = right - controlWidth();
            Plate.tinted(graphics, left, middle - 8, right, middle + 6, hovered ? HONEY : mix(tint(), KNOB, 0.7f), hovered ? HONEY_LIP : darker(tint(), 0.35f), 1);
            write(graphics, Words.say("honeydusk.screen.open"), left + 8, middle - 4, INK);
        }

        @Override void click(double across, int button) {
            Sounds.press();
            opens.run();
        }
    }

    // a shader pack of the folder, or none of them
    private final class PackRow extends Row {
        private final String pack;
        private String shown;
        private int shownIn = -1;

        PackRow(String pack, int home) {
            super(home);
            this.pack = pack;
        }

        @Override String id() { return "pack " + pack; }

        @Override String name() { return pack == null ? Words.say("honeydusk.packs.none") : pack.endsWith(".zip") ? pack.substring(0, pack.length() - 4) : pack; }

        @Override String about() { return Words.say(pack == null ? "honeydusk.packs.none.about" : lit() ? "honeydusk.packs.worn.about" : "honeydusk.packs.pack.about"); }

        // a pack that could not be put on is not worn, though it is the one that was chosen
        @Override boolean lit() { return java.util.Objects.equals(pack, wornPack) && (pack == null || packTrouble == null); }

        // its name in so much room, a long one keeps its end, where the version stands
        String shown(int room) {
            if (shownIn == room) return shown;
            shownIn = room;
            shown = name();
            for (int kept = shown.length() - 1; kept > 8 && written(shown) > room; kept--) shown = name().substring(0, kept - 7).replaceAll("[ ._+-]+$", "") + "..." + name().substring(name().length() - 7).replaceAll("^[ ._+-]+", "");
            return shown;
        }

        @Override void drawControl(GuiGraphicsExtractor graphics, int left, int middle, int right, boolean hovered, float seconds) {}

        @Override void click(double across, int button) {
            if (lit() || putting) {
                Sounds.end();
                return;
            }
            Sounds.press();
            putting = true;
            toPut = pack;
            putFor = 0;
        }
    }

    // ---- the upscaler

    // the sizes the world can be drawn at, in hundredths of the screen's width and height, the largest first
    private static final int[] SHARES = {80, 70, 60, 50};

    private final class ShareRow extends Row {
        private final int share;

        ShareRow(int share, int home) {
            super(home);
            this.share = share;
        }

        @Override String id() { return "share " + share; }

        @Override String name() { return Words.say("honeydusk.share." + share); }

        @Override String about() { return Words.say("honeydusk.share." + share + ".about").formatted(Math.round(100.0f - share * share / 100.0f)); }

        @Override String waits() { return HoneyduskOptions.heldBy("world-scale"); }

        // the size in pixels, as the world is drawn in this window
        String pixels() {
            var window = minecraft.getWindow();
            return Math.max(16, Math.round(window.getWidth() * share / 100.0f)) + " × " + Math.max(16, Math.round(window.getHeight() * share / 100.0f));
        }

        @Override boolean lit() { return HoneyduskOptions.get("world-scale") && HoneyduskOptions.number("world-share") == share; }

        @Override void drawControl(GuiGraphicsExtractor graphics, int left, int middle, int right, boolean hovered, float seconds) {}

        // a size that is picked is used at once
        @Override void click(double across, int button) {
            if (lit()) {
                Sounds.end();
                return;
            }
            remember(kept(List.of("world-scale", "world-share")), false);
            HoneyduskOptions.number("world-share", share);
            if (!HoneyduskOptions.get("world-scale")) HoneyduskOptions.set("world-scale", true);
            Sounds.step((80 - share) / 30.0f);
            burst(listLeft() + this.right - 16.0f, listTop() + top - scroll + height / 2.0f, HONEY);
        }
    }

    private void upscaler(int index) {
        under(head(UPSCALER, index), new SwitchRow(pages.get(index).switches.get(0), index));
        var header = head("world_size", index);
        for (var row : shares(index)) under(header, row);
        if (HoneyduskOptions.get("keep-frames")) header.notes.add(new NoteRow("kept", null, null, pages.get(index).tint, -1, index, Words.say("honeydusk.share.kept")));
        rows.addAll(header.notes);
        under(head("start_over", index), new ResetRow("reset-page", List.of("world-scale", "world-share"), index));
    }

    private List<Row> shares(int index) {
        var found = new ArrayList<Row>();
        for (int share : SHARES) found.add(new ShareRow(share, index));
        return found;
    }

    private void shareFace(GuiGraphicsExtractor graphics, ShareRow row, int left, int y, int right, int bottom, int lip, float arrived, float seconds) {
        spring(row, row.lit() ? 1.0f : 0.0f, seconds);
        float worn = Math.max(0.0f, Math.min(1.0f, row.slid));
        int tint = row.tint(), middle = (y + bottom - 2) / 2, ink = risen(mix(INK, tint, 0.35f * Math.max(0.0f, row.asleep)), arrived);
        rising(graphics, left, y, right, bottom - 2, mix(mix(mix(tint, KNOB, 0.45f), HONEY, worn), KNOB, 0.3f * row.lifted), mix(darker(tint, 0.45f), HONEY_LIP, worn), lip, arrived);
        // the screen as a frame, and in it the picture of the world at its own size
        int from = left + 5, top = middle - 8, wide = Math.round(20 * row.share / 100.0f), tall = Math.round(12 * row.share / 100.0f);
        graphics.fill(from, top + 1, from + 24, top + 15, ink);
        graphics.fill(from + 1, top + 2, from + 23, top + 14, risen(mix(tint, KNOB, 0.75f), arrived));
        graphics.fill(from + 2, top + 13 - tall, from + 2 + wide, top + 13, risen(mix(darker(tint, 0.35f), HONEY_LIP, worn), arrived));
        write(graphics, row.name(), left + 35, middle - 4, ink);
        // the pixels are told where the name leaves room for them
        String percent = row.share + "%", pixels = row.pixels();
        int end = right - 24, room = end - left - 35 - written(row.name()) - 12;
        String told = written(pixels) + 8 + written(percent) <= room ? pixels : "";
        int soft = risen(mix(mix(darker(tint, 0.62f), INK, 0.35f), INK, worn), arrived);
        write(graphics, percent, end - written(percent), middle - 4, ink);
        if (!told.isEmpty()) write(graphics, told, end - written("80%") - 8 - written(told), middle - 4, soft);
        if (arrived < 0.6f || worn < 0.05f) return;
        int size = Math.round(14.0f * overshoot(worn)), x = right - 12 - size / 2, at = middle - size / 2;
        Plate.tinted(graphics, x, at, x + size, at + size, mix(HONEY, KNOB, 0.55f), HONEY_LIP, 1);
        if (size >= 12) tick(graphics, x + 3, at + 2);
    }

    // ---- shader packs

    // what the packs' page was laid out from: whether packs run, those in the folder and the one that is worn
    private ShaderPacks.State packsState;
    private List<String> packsFound = List.of();
    private String wornPack, packTrouble;
    // the pack that is to be put on, once a frame has shown that it is being done
    private boolean putting, watched = true;
    private String toPut;
    private int putFor;

    // packs run from Minecraft 26.3 on
    private static final boolean TOO_OLD = tooOld();

    private static boolean tooOld() {
        var numbers = net.minecraft.SharedConstants.getCurrentVersion().name().split("[^0-9]+");
        return numbers.length > 1 && Integer.parseInt(numbers[0]) == 26 && Integer.parseInt(numbers[1]) < 3;
    }

    private void packs(int index) {
        if (TOO_OLD) {
            rows.add(new NoteRow("old", Words.say("honeydusk.page.packs"), null, pages.get(index).tint, PILE, index, Words.say("honeydusk.packs.old")));
            return;
        }
        rows.add(new NoteRow("notice", Words.say("honeydusk.packs.notice.heading"), Words.say("honeydusk.packs.unstable"), pages.get(index).tint, PILE, index,
                Words.say("honeydusk.packs.notice"), Words.say("honeydusk.packs.support")));
        askPacks();
        var header = head("packs_use", index);
        for (var row : packDoors(index)) under(header, row);
        String line = packsState == ShaderPacks.State.OFF ? "off" : packsState == ShaderPacks.State.RESTART ? HoneyduskOptions.shaderPacks() ? "restart" : "leaving" : packsState == ShaderPacks.State.OTHER ? "other" : null;
        if (line != null) header.notes.add(new NoteRow(line, null, null, packsState == ShaderPacks.State.RESTART ? HONEY : pages.get(index).tint, -1, index, Words.say("honeydusk.packs." + line)));
        if (packTrouble != null) header.notes.add(new NoteRow("trouble", null, Words.say("honeydusk.packs.trouble"), ROSE, -1, index, packTrouble));
        rows.addAll(header.notes);
        if (packsState != ShaderPacks.State.READY) return;
        header = head("packs_found", index);
        if (packsFound.isEmpty()) {
            header.notes.add(new NoteRow("empty", null, null, pages.get(index).tint, -1, index, Words.say("honeydusk.packs.empty")));
            rows.addAll(header.notes);
            return;
        }
        for (var row : packRows(index)) under(header, row);
    }

    private void askPacks() {
        packsState = ShaderPacks.state();
        boolean runs = packsState == ShaderPacks.State.READY;
        packsFound = runs ? List.copyOf(ShaderPacks.names()) : List.of();
        wornPack = runs ? ShaderPacks.worn() : null;
        packTrouble = runs && ShaderPacks.trouble() != null ? firstLine(ShaderPacks.trouble()) : null;
    }

    // the first line of what went wrong, a shader's own report can be pages long
    private static String firstLine(String trouble) {
        String line = trouble.strip().lines().findFirst().orElse("").replaceAll("\\s+", " ").strip();
        return line.length() <= 160 ? line : line.substring(0, 160).stripTrailing() + "...";
    }

    // the switch for packs, the folder, and the settings of the worn pack where it has some
    private List<Row> packDoors(int index) {
        var doors = new ArrayList<Row>();
        doors.add(new SwitchRow(pages.get(index).switches.get(0), index) {
            @Override String picture() { return null; }
        });
        if (packsState != ShaderPacks.State.READY) return doors;
        doors.add(new DoorRow("packs-folder", () -> {
            try {
                java.nio.file.Files.createDirectories(ShaderPacks.folder());
                com.mojang.blaze3d.Blaze3D.openPath(ShaderPacks.folder());
            } catch (java.io.IOException unwritable) {
                Sounds.end();
            }
        }, index));
        if (wornPack != null && ShaderPacks.settings(this) != null) doors.add(new DoorRow("packs-settings", () -> {
            var settings = ShaderPacks.settings(this);
            if (settings != null) minecraft.gui.setScreen(settings);
        }, index));
        return doors;
    }

    private List<Row> packRows(int index) {
        var found = new ArrayList<Row>();
        found.add(new PackRow(null, index));
        for (String pack : packsFound) found.add(new PackRow(pack, index));
        return found;
    }

    private boolean onPacks() { return pages.get(page).name.equals(PACKS) && !TOO_OLD && !seeking(); }

    // puts on the pack that was pressed, and looks into the folder again when the player comes back to the game
    private void watchPacks() {
        boolean here = minecraft.isWindowActive(), back = here && !watched;
        watched = here;
        if (putting && putFor++ > 1) {
            ShaderPacks.wear(toPut);
            putting = false;
            askPacks();
            if (packTrouble != null) Sounds.end();
            else Sounds.all(toPut != null);
            for (var row : rows) if (row instanceof PackRow && row.lit()) burst(listLeft() + row.right - 16.0f, listTop() + row.top - scroll + 12.0f, HONEY);
            again();
        } else if (onPacks() && !putting && (ShaderPacks.state() != packsState || back && !ShaderPacks.names().equals(packsFound))) again();
    }

    // lays the page out anew where it stands
    private void again() {
        float kept = scrollGoal, stood = scroll;
        String held = keyed == Held.LIST && keyedRow != null ? keyedRow.id() : null;
        fill(stood);
        scroll = stood;
        scrollGoal = kept;
        if (held == null) return;
        for (var row : rows) if (row.turns() && (keyedRow == null || row.id().equals(held))) keyedRow = row;
        if (keyedRow != null) keyed = Held.LIST;
    }

    private void noteFace(GuiGraphicsExtractor graphics, NoteRow note, int left, int y, int right, float arrived, float seconds) {
        int bottom = y + note.height - 2, tint = note.fill, ink = risen(INK, arrived), at = left + note.from(), line = y + (note.heading == null ? 9 : 7);
        boolean centred = note.heading == null && note.drawing < 0;
        if (centred) {
            // words by themselves stand in the middle of their plate
            int widest = 0;
            for (var part : note.parts) for (String each : part) widest = Math.max(widest, written(each));
            at = (left + right - widest - (note.tag == null ? 0 : written(note.tag) + 16)) / 2;
        }
        rising(graphics, left, y, right, bottom, mix(tint, KNOB, 0.3f), darker(tint, 0.45f), 2, arrived);
        if (note.drawing >= 0 && note.from() > 20) {
            // the drawing in a darker square, on an old game it sleeps
            int top = y + 7, lit = risen(mix(tint, KNOB, 0.65f), arrived);
            Plate.draw(graphics, left + 8, top, left + 48, top + 36, risen(darker(tint, 0.42f), arrived), risen(darker(tint, 0.2f), arrived), 0, 0);
            var pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(left + 28, top + 18);
            pose.scale(2.0f, 2.0f);
            plain = true;
            sign(graphics, note.drawing, -8, -8, lit, !TOO_OLD);
            plain = false;
            pose.popMatrix();
            if (TOO_OLD) snore(graphics, left + 36, top + 12, lit);
        }
        if (note.heading != null) {
            Type.TITLE.draw(graphics, note.heading, at, line - 1, ink);
            line += 20;
        }
        for (int part = 0; part < note.parts.size(); part++) {
            int from = at;
            if (part > 0) line += 7;
            if (note.tagged(part)) {
                int wide = written(note.tag) + 10, color = mix(ROSE, KNOB, tint == ROSE ? 0.6f : 0.1f);
                Plate.tinted(graphics, from, line - 3, from + wide, line + 9, risen(color, arrived), risen(darker(ROSE, 0.45f), arrived), 1);
                write(graphics, note.tag, from + 5, line - 1, ink);
                from += wide + 6;
            }
            for (String each : note.parts.get(part)) {
                write(graphics, each, centred && note.tag == null ? (left + right - written(each)) / 2 : from, line - 1, ink);
                line += 10;
            }
        }
    }

    // small letters that rise from a sleeper one after another
    private void snore(GuiGraphicsExtractor graphics, int x, int y, int color) {
        float time = Util.getMillis() % 1_000_000L / 1000.0f;
        for (int each = 0; each < 3; each++) {
            float part = time * 0.4f + each / 3.0f;
            part -= (float) Math.floor(part);
            write(graphics, "z", x + Math.round(part * 6.0f + (float) Math.sin(part * 7.0f) * 1.5f), y - Math.round(part * 12.0f), faded(color, Math.min(1.0f, 4.0f * part) * Math.min(1.0f, 3.0f * (1.0f - part))));
        }
    }

    private static final int[] PILES = {0xFF88BAEE, 0xFFB69EEA, 0xFFEE9CC4, 0xFFF0D480, 0xFF96D6AC, 0xFFF6B68C, 0xFF7ECCC8};

    private void packFace(GuiGraphicsExtractor graphics, PackRow row, int left, int y, int right, int bottom, int lip, float arrived, boolean hovered, float seconds) {
        spring(row, row.lit() ? 1.0f : 0.0f, seconds);
        float worn = Math.max(0.0f, Math.min(1.0f, row.slid));
        int tint = row.tint(), middle = (y + bottom - 2) / 2;
        rising(graphics, left, y, right, bottom - 2, mix(mix(mix(tint, KNOB, 0.45f), HONEY, worn), KNOB, 0.3f * row.lifted), mix(darker(tint, 0.45f), HONEY_LIP, worn), lip, arrived);
        // every pack has a parcel in a colour of its own
        int color = row.pack == null ? HONEY : PILES[Math.floorMod(row.pack.hashCode(), PILES.length)], tile = left + 4;
        Plate.draw(graphics, tile, middle - 8, tile + 18, middle + 8, risen(darker(color, 0.45f), arrived), risen(darker(color, 0.25f), arrived), 0, 0);
        plain = true;
        sign(graphics, row.pack == null ? MARK : PILE, tile + 1, middle - 8, risen(mix(color, KNOB, 0.55f), arrived), hovered || row.lit());
        plain = false;
        write(graphics, row.shown(right - left - 52), tile + 24, middle - 4, risen(INK, arrived));
        if (arrived < 0.6f) return;
        if (putting && java.util.Objects.equals(row.pack, toPut)) {
            for (int dot = 0; dot < 3; dot++) graphics.fill(right - 19 + dot * 5, middle - 1, right - 16 + dot * 5, middle + 2, INK);
            return;
        }
        if (worn < 0.05f) return;
        int size = Math.round(14.0f * overshoot(worn)), x = right - 13 - size / 2, top = middle - size / 2;
        Plate.tinted(graphics, x, top, x + size, top + size, mix(HONEY, KNOB, 0.55f), HONEY_LIP, 1);
        if (size >= 12) tick(graphics, x + 3, top + 2);
    }

    private static void tick(GuiGraphicsExtractor graphics, int x, int y) {
        for (int step = 0; step < 3; step++) graphics.fill(x + step, y + 4 + step, x + 1 + step, y + 7 + step, INK);
        for (int step = 0; step < 5; step++) graphics.fill(x + 3 + step, y + 5 - step, x + 4 + step, y + 8 - step, INK);
    }

    private final Screen parent;
    // how wide a card's control is and the widest box of the page, set as it is laid out
    private int control = 88, column, boxed;
    private Row shownRow;
    private float shownFor, sincePage;
    // how far the switch for all of Sweet Visuals has slid on
    private final Spring master = new Spring();
    { master.at = HoneyduskOptions.visuals() ? 1.0f : 0.0f; }
    private Identifier signsTexture;
    private boolean signsMissing;
    private final List<Page> pages = new ArrayList<>();
    private final List<Row> rows = new ArrayList<>();
    private int page;
    // which page is the one for shader packs, or 0 where the game goes without it
    private int packsAt;
    private float scroll, scrollGoal;
    private int laidOutWidth = -1;
    // whether the numbers of this page's sliders stand under their names, where a line cannot hold both
    private boolean stacked;
    private Row grabbed;
    private long lastFrame;
    // how far each page's plate stands out to the right
    private Spring[] shifts;
    // how long the screen has been open, in seconds, how high each page's drawing has hopped
    private float sinceOpen;
    private boolean dusk;
    private final Spring realm = new Spring();
    private float warp, drifted;
    private double grabX, grabY;
    private float pulledMost;
    private int squelched, grabButton;
    private Spring[] hops;
    private int pointedPage = -1;
    private int pointedHead = -1;
    // when a slider last ticked, in milliseconds
    private long ticked;
    private float pageWay = 1.0f;
    private boolean landChanged, shadersChanged, restartNeeded;

    // what the keyboard has hold of: the head, the pages or the list, and which of its parts
    private enum Held { NOTHING, HEAD, PAGES, LIST }
    private Held keyed = Held.NOTHING;
    private int keyedHead;
    private Row keyedRow;
    // whether the slider the keyboard has hold of is being turned by the arrows
    private boolean turning;
    private int mouseWasX = Integer.MIN_VALUE, mouseWasY;
    // where along the scroll bar it is held, or below zero
    private float barHeld = -1.0f;

    // what is looked for over all the pages, or null, how far the field has unfolded
    private String sought;
    private final Spring unfolded = new Spring();
    private float typedAgo;

    // what a graphics preset of the game sets
    private static final List<String> PRESET = List.of("ambientOcclusion", "biomeBlendRadius", "cloudRange", "cloudStatus", "cutoutLeaves", "entityDistanceScaling",
            "entityShadows", "improvedFog", "improvedTransparency", "maxAnisotropyBit", "menuBackgroundBlurriness", "mipmapLevels", "particles",
            "prioritizeChunkUpdates", "renderDistance", "simulationDistance", "textureFiltering", "weatherRadius");

    private static List<OptionInstance<?>> gameOptions(Options options, String... names) {
        var found = new ArrayList<OptionInstance<?>>();
        for (String name : names) {
            var option = gameOption(options, name);
            if (option != null) found.add(option);
        }
        return found;
    }

    private static OptionInstance<?> gameOption(Options options, String name) {
        try {
            return options.getClass().getMethod(name).invoke(options) instanceof OptionInstance<?> option ? option : null;
        } catch (ReflectiveOperationException absent) {
            return null;
        }
    }

    public SettingsScreen(Screen parent) {
        super(Component.literal("Sweet Visuals"));
        this.parent = parent;
        Author.arrive();
        Sounds.open();
        var game = Minecraft.getInstance();
        var options = game.options;
        var declared = new ArrayList<Switch>();
        pages.add(new Page(HOME, null, null));
        pages.add(new Page("general", null, List.of(
                new Shelf("distance", gameOptions(options, "renderDistance", "simulationDistance")),
                new Shelf("frames", gameOptions(options, "framerateLimit", "enableVsync", "inactivityFpsLimit", "preferredGraphicsBackend")),
                new Shelf("view", gameOptions(options, "gamma", "guiScale", "fov", "bobView")))));
        pages.add(new Page("quality", null, List.of(
                new Shelf("picture", gameOptions(options, "graphicsPreset", "graphicsMode", "ambientOcclusion", "vignette", "improvedTransparency")),
                new Shelf("air", gameOptions(options, "cloudStatus", "cloudRange", "weatherRadius", "particles", "improvedFog")),
                new Shelf("land", gameOptions(options, "cutoutLeaves", "biomeBlendRadius", "chunkSectionFadeInTime", "prioritizeChunkUpdates")),
                new Shelf("creatures", gameOptions(options, "entityDistanceScaling", "entityShadows")),
                new Shelf("textures", gameOptions(options, "mipmapLevels", "textureFiltering", "maxAnisotropyBit")))));
        declared.addAll(List.of(
                toggle("terrain-batching", Cost.NONE, Takes.RESTART),
                toggle("face-culling", Cost.NONE, Takes.NOTHING),
                toggle("leaf-culling", Cost.NONE, Takes.LAND),
                toggle("far-leaf-culling", Cost.NONE, Takes.NOTHING),
                toggle("detail-culling", Cost.NONE, Takes.NOTHING),
                toggle("ground-occlusion", Cost.NONE, Takes.NOTHING),
                toggle("land-sight", Cost.NONE, Takes.LAND),
                toggle("creature-pace", Cost.NONE, Takes.NOTHING),
                toggle("quick-response", Cost.LOW, Takes.NOTHING),
                toggle("even-frames", Cost.NONE, Takes.NOTHING),
                toggle("keep-frames", Cost.NONE, Takes.NOTHING),
                toggle("world-scale", null, Takes.NOTHING),
                toggle("skin-layers", Cost.LOW, Takes.NOTHING),
                toggle("flowing-cape", Cost.NONE, Takes.NOTHING),
                toggle("lid-swing", Cost.NONE, Takes.NOTHING),
                toggle("door-swing", Cost.NONE, Takes.NOTHING),
                toggle("soft-glint", Cost.NONE, Takes.SHADERS),
                toggle("resting-items", Cost.NONE, Takes.NOTHING),
                toggle("shulker-peek", Cost.NONE, Takes.NOTHING),
                toggle("item-play", Cost.NONE, Takes.NOTHING),
                toggle("look-plate", Cost.NONE, Takes.NOTHING),
                toggle("pickup-notes", Cost.NONE, Takes.NOTHING),
                toggle("gear-plate", Cost.NONE, Takes.NOTHING),
                toggle("effect-timers", Cost.NONE, Takes.NOTHING),
                toggle("low-health", Cost.NONE, Takes.NOTHING),
                toggle("peek-map", Cost.NONE, Takes.NOTHING),
                toggle("peek-food", Cost.NONE, Takes.NOTHING),
                toggle("smooth-scroll", Cost.NONE, Takes.NOTHING),
                toggle("hotbar-glide", Cost.NONE, Takes.NOTHING),
                toggle("window-pop", Cost.NONE, Takes.NOTHING),
                toggle("cat-eyes", Cost.NONE, Takes.NOTHING),
                toggle("chat-arrival", Cost.NONE, Takes.NOTHING),
                toggle("chat-style", Cost.NONE, Takes.NOTHING),
                toggle("chat-sound", Cost.NONE, Takes.NOTHING),
                toggle("pointer-theme", Cost.NONE, Takes.NOTHING),
                toggle("pointer-style", Cost.NONE, Takes.NOTHING),
                toggle("pointer-trail", Cost.NONE, Takes.NOTHING),
                toggle("pointer-sound", Cost.NONE, Takes.NOTHING),
                toggle("tab-heads", Cost.NONE, Takes.NOTHING),
                toggle("zoom-level", Cost.NONE, Takes.NOTHING),
                toggle("zoom-scroll", Cost.NONE, Takes.NOTHING),
                toggle("zoom-smooth", Cost.NONE, Takes.NOTHING),
                toggle("model-gap-fix", Cost.NONE, Takes.SHADERS),
                toggle("translucent-face-culling", Cost.NONE, Takes.LAND)));
        declared.addAll(List.of(
                toggle("biome-atmosphere", Cost.NONE, Takes.NOTHING),
                toggle("shore-lines", Cost.NONE, Takes.LAND),
                toggle("water-murk", Cost.NONE, Takes.LAND),
                toggle("marsh-life", Cost.NONE, Takes.NOTHING),
                toggle("biome-tints", Cost.NONE, Takes.LAND),
                toggle("cloud-layers", Cost.LOW, Takes.SHADERS),
                toggle("cloud-stroke", Cost.NONE, Takes.NOTHING),
                toggle("cloud-shadows", Cost.LOW, Takes.NOTHING),
                toggle("morning-mist", Cost.LOW, Takes.NOTHING),
                toggle("sky-glow", Cost.NONE, Takes.NOTHING),
                toggle("starry-sky", Cost.NONE, Takes.NOTHING),
                toggle("shooting-stars", Cost.NONE, Takes.NOTHING),
                toggle("aurora", Cost.LOW, Takes.NOTHING),
                toggle("aurora-everywhere", Cost.NONE, Takes.NOTHING),
                toggle("end-nebula", Cost.NONE, Takes.NOTHING)));

        declared.addAll(List.of(
                toggle("shaders", Cost.HIGH, Takes.LAND),
                toggle("fast-shaders", Cost.NONE, Takes.NOTHING),
                toggle("sun-shadows", Cost.HIGH, Takes.SHADERS),
                toggle("bloom", Cost.MEDIUM, Takes.SHADERS),
                toggle("light-shafts", Cost.LOW, Takes.SHADERS),
                toggle("ambient-occlusion", Cost.LOW, Takes.SHADERS),
                toggle("color-grading", Cost.LOW, Takes.NOTHING),
                toggle("underwater", Cost.LOW, Takes.NOTHING),
                toggle("heat-haze", Cost.LOW, Takes.NOTHING),
                toggle("antialiasing", Cost.LOW, Takes.NOTHING),
                toggle("depth-of-field", Cost.LOW, Takes.SHADERS)));

        declared.addAll(List.of(
                toggle("dynamic-lights", Cost.LOW, Takes.NOTHING),
                toggle("breathing-light", Cost.NONE, Takes.NOTHING),
                toggle("colored-light", Cost.LOW, Takes.LAND)));
        declared.addAll(List.of(
                toggle("waving-plants", Cost.NONE, Takes.SHADERS),
                toggle("waving-leaves", Cost.NONE, Takes.SHADERS),
                toggle("lantern-sway", Cost.NONE, Takes.SHADERS),
                toggle("waving-water", Cost.NONE, Takes.SHADERS),
                toggle("falling-leaves", Cost.NONE, Takes.NOTHING),
                toggle("floating-petals", Cost.NONE, Takes.NOTHING),
                toggle("water-ripples", Cost.NONE, Takes.NOTHING),
                toggle("boat-wake", Cost.NONE, Takes.NOTHING),
                toggle("slanted-rain", Cost.NONE, Takes.NOTHING),
                toggle("shining-ores", Cost.NONE, Takes.NOTHING),
                toggle("lightning-flash", Cost.NONE, Takes.NOTHING),
                toggle("waterfall-foam", Cost.NONE, Takes.NOTHING),
                toggle("nether-mist", Cost.NONE, Takes.NOTHING),
                toggle("camera-motion", Cost.NONE, Takes.NOTHING),
                toggle("photo-mode", Cost.NONE, Takes.NOTHING),
                toggle("portal-motes", Cost.NONE, Takes.NOTHING),
                toggle("end-motes", Cost.NONE, Takes.NOTHING),
                toggle("leaf-litter", Cost.NONE, Takes.NOTHING),
                toggle("splashes", Cost.NONE, Takes.NOTHING),
                toggle("cave-dust", Cost.NONE, Takes.NOTHING),
                toggle("lava-bubbles", Cost.NONE, Takes.NOTHING),
                toggle("fireflies", Cost.NONE, Takes.NOTHING),
                toggle("sandstorms", Cost.LOW, Takes.NOTHING),
                toggle("sea-glow", Cost.LOW, Takes.NOTHING),
                toggle("drifting-seeds", Cost.NONE, Takes.NOTHING),
                toggle("crumbs", Cost.NONE, Takes.NOTHING),
                toggle("creature-crumbs", Cost.NONE, Takes.NOTHING),
                toggle("lamp-life", Cost.NONE, Takes.NOTHING),
                toggle("menu-panorama", Cost.NONE, Takes.NOTHING)));
        declared.removeIf(each -> !built(each.key));
        for (String[] shelf : SHELVES) {
            var held = new ArrayList<Switch>();
            for (int at = 1; at < shelf.length; at++) for (var each : declared) if (each.key.equals(shelf[at])) held.add(each);
            declared.removeAll(held);
            pages.add(new Page(shelf[0], held, null));
        }
        pages.get(pages.size() - 1).switches.addAll(declared);
        pages.add(new Page(NUMBERS, null, null));
        if (TOO_OLD || ShaderPacks.here()) for (int index = 0; index < pages.size(); index++) if (pages.get(index).name.equals("shaders")) packsAt = index + 1;
        if (packsAt > 0) pages.add(packsAt, new Page(PACKS, List.of(toggle("shader-packs", null, Takes.RESTART)), null));
        hops = java.util.stream.Stream.generate(Spring::new).limit(pages.size()).toArray(Spring[]::new);
        showPage(0);
    }

    // the class each switch needs, for builds of older games that leave it out
    private static final java.util.Map<String, String> NEEDS = java.util.Map.ofEntries(
            java.util.Map.entry("terrain-batching", "render/TerrainBatches"), java.util.Map.entry("face-culling", "render/TerrainBatches"),
            java.util.Map.entry("far-leaf-culling", "render/TerrainBatches"), java.util.Map.entry("detail-culling", "render/TerrainBatches"),
            java.util.Map.entry("translucent-face-culling", "render/TerrainBatches"), java.util.Map.entry("creature-pace", "render/EntityPace"),
            java.util.Map.entry("skin-layers", "visuals/SkinLayers"), java.util.Map.entry("lid-swing", "mixin/ChestLidMixin"),
            java.util.Map.entry("shulker-peek", "gui/BoxPeek"), java.util.Map.entry("shore-lines", "mixin/FluidShoreMixin"),
            java.util.Map.entry("water-murk", "mixin/FluidMurkMixin"),
            java.util.Map.entry("item-play", "gui/ItemPlay"), java.util.Map.entry("chat-arrival", "visuals/ChatArrival"), java.util.Map.entry("chat-style", "visuals/ChatArrival"),
            java.util.Map.entry("chat-sound", "visuals/ChatArrival"),
            java.util.Map.entry("pointer-theme", "gui/Pointers"), java.util.Map.entry("pointer-style", "gui/Pointers"),
            java.util.Map.entry("pointer-trail", "gui/Pointers"), java.util.Map.entry("pointer-sound", "gui/Pointers"));

    private static boolean built(String key) {
        String needed = NEEDS.get(key);
        return needed == null || SettingsScreen.class.getClassLoader().getResource("honeydusk/" + needed + ".class") != null;
    }

    private static Switch toggle(String key, Cost cost, Takes takes) {
        return new Switch(key, cost, takes);
    }

    // the least room the screen needs, in its own units, the room it has everything in, and how much smaller than the game's interface it is drawn
    private static final int ROOM_WIDE = 640, ROOM_TALL = 360, EASY_WIDE = 840, EASY_TALL = 480;
    private float fit = 1.0f;
    // how many pixels of the screen one of its own units takes
    private int grain = 1;

    @Override
    protected void init() {
        Type.forget();
        var window = minecraft.getWindow();
        int game = Math.max(1, Math.round(window.getWidth() / (float) Math.max(1, window.getGuiScaledWidth())));
        int own = game;
        while (own > 1 && (window.getWidth() / own < ROOM_WIDE || window.getHeight() / own < ROOM_TALL)) own--;
        // smaller still where the letters stay two pixels fine, so the figure and whole rows of cards have their room
        while (own > 2 && (window.getWidth() / own < EASY_WIDE || window.getHeight() / own < EASY_TALL)) own--;
        fit = own / (float) game;
        grain = own;
        width = (int) Math.ceil(window.getWidth() / (double) own);
        height = (int) Math.ceil(window.getHeight() / (double) own);
        float kept = scrollGoal;
        fill();
        scroll = scrollGoal = kept;
        // another screen over this one takes the typed letters away
        if (sought != null) listen(true);
    }

    private void showPage(int which) {
        if (sought != null) listen(false);
        sought = null;
        if (which != page) {
            pageWay = which > page ? 1.0f : -1.0f;
            hops[which].speed += 16.0f;
        }
        page = which;
        fill();
    }

    // lays the open page's rows out anew, or those that answer what is looked for
    private void fill() { fill(scroll); }

    private void fill(float scrolled) {
        var stood = new java.util.HashMap<String, Row>();
        for (var row : rows) if (row.seen) stood.put(row.id(), row);
        scroll = scrollGoal = 0.0f;
        grabbed = null;
        keyedRow = null;
        turning = false;
        if (keyed == Held.LIST) keyed = Held.PAGES;
        laidOutWidth = -1;
        rows.clear();
        shownRow = null;
        sincePage = 0.0f;
        list();
        for (var row : rows) if (row instanceof HeaderRow header) header.count();
        // what was in sight and is listed again goes over to its new place
        for (var row : rows) if (stood.containsKey(row.id())) row.follow(stood.get(row.id()), scrolled);
    }

    private void list() {
        if (seeking()) {
            for (int index = 0; index < pages.size(); index++) seek(index);
            return;
        }
        var shown = pages.get(page);
        if (shown.name.equals(HOME)) {
            var looks = head("looks", page);
            for (int look = 0; look < LOOKS.length; look++) under(looks, new LookRow(look));
            var brought = head("brought", page);
            for (int index = 0; index < pages.size(); index++) {
                var known = pages.get(index).switches;
                if (known == null) continue;
                if (forThisPc(known)) under(brought, new PressRow("frames", index, true, this::watchFrames));
                for (var each : known) if (FRESH.contains(each.key)) under(brought, new SwitchRow(each, index));
            }
            return;
        }
        if (shown.name.equals(PACKS)) {
            packs(page);
            return;
        }
        if (shown.name.equals(UPSCALER)) {
            upscaler(page);
            return;
        }
        if (shown.options != null) {
            for (var shelf : shown.options) {
                if (shelf.options.isEmpty()) continue;
                var header = head(shelf.group, page);
                for (var option : shelf.options) under(header, new OptionRow(option, page));
            }
            return;
        }
        if (shown.name.equals(NUMBERS)) {
            HeaderRow header = null;
            for (var tune : TUNES) {
                if (header == null || !header.group.equals(tune.group)) header = head(tune.group, page);
                under(header, new TuneRow(tune, page));
            }
            header = head("start_over", page);
            for (var row : resets(page)) under(header, row);
            return;
        }
        var left = new ArrayList<>(shown.switches);
        for (var group : GROUPS) {
            HeaderRow header = null;
            for (var each : shown.switches) {
                if (!group.keys.contains(each.key) || !left.remove(each)) continue;
                if (header == null) {
                    if (group.name.equals(FRAME_RATE)) thisPc(head(THIS_PC, page));
                    header = head(group.name, page);
                }
                under(header, new SwitchRow(each, page));
            }
        }
        if (!left.isEmpty()) {
            var header = head("others", page);
            for (var each : left) under(header, new SwitchRow(each, page));
        }
        var keys = new ArrayList<String>();
        for (var each : shown.switches) keys.add(each.key);
        under(head("start_over", page), new ResetRow("reset-page", keys, page));
    }

    private List<Row> presses(int home) {
        return List.of(new PressRow("measure", home, false, () -> measure(false)), new PressRow("pick-look", home, false, () -> measure(true)), new PressRow("frames", home, false, this::watchFrames));
    }

    // whether the buttons for this PC stand on the page with these switches
    private static boolean forThisPc(List<Switch> switches) { return switches.stream().anyMatch(each -> each.key.equals("keep-frames")); }

    private void thisPc(HeaderRow header) {
        for (var row : presses(page)) under(header, row);
        for (var tune : TUNES) if (tune.group.equals(THIS_PC)) under(header, new TuneRow(tune, page));
    }

    private List<Row> resets(int home) {
        return List.of(new ResetRow("reset-numbers", TUNES.stream().map(Tune::key).toList(), home), new ResetRow("reset", HoneyduskOptions.keys(), home));
    }

    // back into the world with the view of what eats frames on, or off again
    private void watchFrames() {
        honeydusk.burden.Burden.show(!honeydusk.burden.Burden.on());
        if (!honeydusk.burden.Burden.on()) return;
        finish();
        minecraft.gui.setScreen(null);
    }

    private void measure(boolean picks) {
        if (minecraft.level == null) return;
        finish();
        minecraft.gui.setScreen(new honeydusk.budget.MeterScreen(this, picks));
    }

    // puts on a set of switches, as a look does
    public void dress(java.util.Map<String, Boolean> sets) {
        var turned = sets.keySet().stream().filter(key -> HoneyduskOptions.get(key) != sets.get(key)).toList();
        if (!turned.isEmpty()) remember(kept(turned), true);
        for (var set : sets.entrySet()) {
            if (HoneyduskOptions.get(set.getKey()) == set.getValue()) continue;
            HoneyduskOptions.set(set.getKey(), set.getValue());
            for (var each : pages) if (each.switches != null) for (var known : each.switches) if (known.key.equals(set.getKey())) noteChange(known.takes);
        }
        HoneyduskOptions.save();
    }

    private HeaderRow head(String group, int home) {
        var header = new HeaderRow(group, Words.say("honeydusk.group." + group), home);
        rows.add(header);
        return header;
    }

    private void under(HeaderRow header, Row row) {
        header.under.add(row);
        rows.add(row);
    }

    private boolean seeking() { return sought != null && !sought.isBlank(); }

    // what a page has that answers what is looked for, under the page's own name
    private void seek(int index) {
        var shown = pages.get(index);
        var found = new ArrayList<Row>();
        if (shown.name.equals(HOME)) for (int look = 0; look < LOOKS.length; look++) found.add(new LookRow(look));
        if (shown.options != null) for (var shelf : shown.options) for (var option : shelf.options) found.add(new OptionRow(option, index));
        if (shown.name.equals(PACKS)) {
            if (!TOO_OLD) {
                askPacks();
                found.addAll(packDoors(index));
                if (packsState == ShaderPacks.State.READY) found.addAll(packRows(index));
            }
            found.add(new DoorRow("packs-page", () -> showPage(index), index));
        } else if (shown.switches != null) for (var each : shown.switches) found.add(new SwitchRow(each, index));
        if (shown.name.equals(UPSCALER)) answering("honeydusk.group.world_size", index, shares(index));
        if (shown.name.equals(NUMBERS)) {
            for (var tune : TUNES) found.add(new TuneRow(tune, index));
            found.addAll(resets(index));
        }
        // buttons do not stand among cards, so those for this PC have a heading of their own
        if (shown.switches != null && forThisPc(shown.switches)) answering("honeydusk.group." + THIS_PC, index, presses(index));
        answering("honeydusk.page." + shown.name, index, found);
    }

    private void answering(String name, int index, List<Row> asked) {
        var found = asked.stream().filter(this::answers).toList();
        if (found.isEmpty()) return;
        var header = new HeaderRow("page", Words.say(name), index);
        rows.add(header);
        for (var row : found) under(header, row);
    }

    private boolean answers(Row row) {
        String key = row instanceof SwitchRow || row instanceof TuneRow || row instanceof PressRow || row instanceof ResetRow ? row.id() : "";
        String group = row instanceof TuneRow known ? Words.say("honeydusk.group." + known.tune.group) : row instanceof LookRow ? Words.say("honeydusk.group.looks")
                : row instanceof PressRow ? Words.say("honeydusk.group." + THIS_PC) : row instanceof ResetRow ? Words.say("honeydusk.group.start_over") + " " + Words.say("honeydusk.screen.reset")
                : row.home == packsAt ? Words.say("honeydusk.page.packs") : pages.get(row.home).name.equals(UPSCALER) ? Words.say("honeydusk.page.upscaler") : "";
        for (var each : GROUPS) if (each.keys.contains(key)) group = Words.say("honeydusk.group." + each.name);
        String all = plainly(row.name() + " " + key.replace('-', ' ') + " " + group + " " + row.about());
        for (String word : plainly(sought).split(" +")) if (!word.isEmpty() && !all.contains(word)) return false;
        return true;
    }

    private static String plainly(String text) { return text.toLowerCase(java.util.Locale.ROOT).replace('ё', 'е').strip(); }

    // opens the field, or changes what stands in it
    private void look(String text) {
        boolean was = seeking();
        sought = text;
        typedAgo = 0.0f;
        listen(text != null);
        if (!was && !seeking()) return;
        fill();
    }

    // the game's window hands over typed letters only while someone asks for them
    private void listen(boolean on) { minecraft.onTextInputFocusChange(this, on); }

    private static void spring(Row row, float goal, float seconds) {
        if (row.slid < 0.0f) {
            row.slid = goal;
            return;
        }
        for (float left = Math.min(seconds, 0.05f); left > 0.0f; left -= 0.004f) {
            float step = Math.min(left, 0.004f);
            row.sliding += ((goal - row.slid) * 520.0f - row.sliding * 30.0f) * step;
            row.slid += row.sliding * step;
        }
    }

    static void lever(GuiGraphicsExtractor graphics, int left, int middle, float slid, float sliding, boolean hovered, float asleep) {
        int right = left + 24, groove = middle - 3;
        graphics.fill(left, groove, right, groove + 6, INK);
        graphics.fill(left + 1, groove + 1, right - 1, groove + 5, GROOVE);
        float way = Math.max(-0.1f, Math.min(1.1f, slid)), on = Math.max(0.0f, Math.min(1.0f, slid));
        int reach = Math.min(5, Math.round(Math.abs(sliding) * 0.5f)), wide = 8 + reach, tall = 10 - Math.min(2, reach / 2);
        int knob = left + Math.round(16.0f * way) - (sliding > 0.0f ? reach : 0);
        int honey = mix(GROOVE, mix(hovered ? mix(HONEY, KNOB, 0.2f) : HONEY, ASLEEP, asleep), on);
        if (knob + 4 > left + 1) {
            graphics.fill(left + 1, groove + 1, knob + 4, groove + 5, honey);
            graphics.fill(left + 1, groove + 1, knob + 4, groove + 2, mix(honey, KNOB, 0.35f * on));
            graphics.fill(left + 1, groove + 4, knob + 4, groove + 5, darker(honey, 0.25f));
        }
        int top = middle - tall / 2 - (hovered && reach == 0 ? 1 : 0);
        graphics.fill(knob - 1, top - 1, knob + wide + 1, top + tall + 1, INK);
        graphics.fill(knob, top, knob + wide, top + tall, KNOB);
        graphics.fill(knob, top + tall - 2, knob + wide, top + tall, 0xFFD8CCE0);
        graphics.fill(knob + wide / 2 - 1, top + 3, knob + wide / 2 + 1, top + tall - 4, mix(0xFFD8CCE0, mix(HONEY, ASLEEP, asleep), on));
    }

    private static final class Spring {
        float at, speed;

        void move(float goal, float seconds, float pull, float drag) {
            for (float left = Math.min(seconds, 0.05f); left > 0.0f; left -= 0.004f) {
                float step = Math.min(left, 0.004f);
                speed += ((goal - at) * pull - speed * drag) * step;
                at += speed * step;
            }
        }
    }

    private static float overshoot(float share) {
        float t = Math.max(0.0f, Math.min(1.0f, share)) - 1.0f;
        return 1.0f + 2.9f * t * t * t + 1.9f * t * t;
    }

    private static int faded(int color, float share) {
        return Math.round((color >>> 24) * Math.max(0.0f, Math.min(1.0f, share))) << 24 | color & 0xFFFFFF;
    }

    private final List<float[]> sparks = new ArrayList<>();

    private void burst(float x, float y, int color) {
        var random = java.util.concurrent.ThreadLocalRandom.current();
        for (int each = 0; each < 9; each++) {
            double way = random.nextDouble(Math.PI * 2.0);
            float speed = 60.0f + random.nextFloat() * 90.0f;
            sparks.add(new float[] {x, y, (float) Math.cos(way) * speed, (float) Math.sin(way) * speed - 50.0f, 0.35f + random.nextFloat() * 0.3f,
                    each % 3 == 0 ? KNOB : each % 3 == 1 ? color : WARM});
        }
    }

    private void sparks(GuiGraphicsExtractor graphics, float seconds) {
        for (var each = sparks.iterator(); each.hasNext(); ) {
            float[] spark = each.next();
            spark[4] -= seconds;
            if (spark[4] <= 0.0f) {
                each.remove();
                continue;
            }
            spark[3] += 320.0f * seconds;
            spark[0] += spark[2] * seconds;
            spark[1] += spark[3] * seconds;
            int x = Math.round(spark[0]), y = Math.round(spark[1]), color = faded((int) spark[5] | 0xFF000000, spark[4] * 4.0f);
            graphics.fill(x, y, x + 1, y + 1, color);
            if (spark[4] > 0.2f) {
                graphics.fill(x - 1, y, x + 2, y + 1, color);
                graphics.fill(x, y - 1, x + 1, y + 2, color);
            }
        }
    }

    private void motes(GuiGraphicsExtractor graphics, int tint, float there, float seconds) {
        float time = Util.getMillis() % 10_000_000L / 1000.0f;
        drifted += seconds * (there * 1.4f - 0.4f);
        for (int each = 0; each < 30; each++) {
            float across = each * 0.618034f + time * 0.004f * (1 + each % 3), up = each * 0.371f + drifted * 0.011f * (1 + each % 4);
            int x = Math.round((across - (float) Math.floor(across)) * width + (float) Math.sin(time * 0.7f + each) * 6.0f);
            int y = height - Math.round((up - (float) Math.floor(up)) * (height + 20)) + 10, size = 1 + each % 3;
            int color = faded(mix(each % 4 == 0 ? 0xFFFFFFFF : 0xFFCFF5B8, each % 4 == 0 ? tint : each % 2 == 0 ? WARM : 0xFFC9A8FF, there), 0.05f + 0.05f * (each % 3));
            graphics.fill(x, y, x + size, y + size, color);
            if (size == 3) graphics.fill(x - 1, y + 1, x + 4, y + 2, color);
        }
    }
    // ---- taking back

    // what brings back how things were before each change, the last one first
    private final java.util.ArrayDeque<Runnable> changed = new java.util.ArrayDeque<>();
    private boolean takingBack;
    // the row that is being slid, once its change has been noted
    private Row noted;
    // how much longer the plate that offers it stays, in seconds, and how far it has risen
    private float offered;
    private final Spring offer = new Spring();

    // offers tells whether the change was so large that a plate offers to take it back
    private void remember(Runnable back, boolean offers) {
        if (takingBack) return;
        changed.push(back);
        if (changed.size() > 60) changed.removeLast();
        offered = offers ? 6.0f : 0.0f;
    }

    private static boolean counts(String key) {
        if (CHOICES.containsKey(key)) return true;
        for (var tune : TUNES) if (tune.key.equals(key)) return true;
        return false;
    }

    // where the game's own options stand, the preset last, since every other option moves it when it changes
    private static java.util.Map<OptionInstance<?>, Object> gameValues() {
        var options = Minecraft.getInstance().options;
        var values = new java.util.LinkedHashMap<OptionInstance<?>, Object>();
        for (String name : PRESET) {
            var option = gameOption(options, name);
            if (option != null) values.put(option, option.get());
        }
        values.put(options.graphicsPreset(), options.graphicsPreset().get());
        return values;
    }

    // where one of them stands and the preset with it, or all of them for the preset itself
    private static java.util.Map<OptionInstance<?>, Object> standing(OptionInstance<?> option) {
        var preset = Minecraft.getInstance().options.graphicsPreset();
        if (option == preset) return gameValues();
        var values = new java.util.LinkedHashMap<OptionInstance<?>, Object>();
        values.put(option, option.get());
        values.put(preset, preset.get());
        return values;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void setGame(java.util.Map<OptionInstance<?>, Object> values) {
        var options = minecraft.options;
        int levels = options.mipmapLevels().get(), bit = options.maxAnisotropyBit().get(), scale = options.guiScale().get();
        var filtering = options.textureFiltering().get();
        values.forEach((option, value) -> {
            if (!value.equals(option.get())) ((OptionInstance) option).set(value);
        });
        if (scale != options.guiScale().get()) minecraft.resizeGui();
        if (levels != options.mipmapLevels().get()) minecraft.updateMaxMipLevel(options.mipmapLevels().get());
        // a preset brings its own textures along
        if (levels != options.mipmapLevels().get() || bit != options.maxAnisotropyBit().get() || filtering != options.textureFiltering().get()) noteChange(Takes.SHADERS);
    }

    // sets these switches and numbers back to how they stand now
    private Runnable kept(java.util.Collection<String> keys) {
        var numbers = new java.util.HashMap<String, Integer>();
        var switches = new java.util.HashMap<String, Boolean>();
        for (String key : keys) if (counts(key)) numbers.put(key, HoneyduskOptions.number(key)); else switches.put(key, HoneyduskOptions.get(key));
        return () -> {
            numbers.forEach((key, was) -> {
                if (HoneyduskOptions.number(key) == was) return;
                HoneyduskOptions.number(key, was);
                noteChange(key);
            });
            switches.forEach((key, was) -> {
                if (HoneyduskOptions.get(key) == was) return;
                HoneyduskOptions.set(key, was);
                noteChange(key);
            });
        };
    }

    private void takeBack() {
        offered = 0.0f;
        if (changed.isEmpty()) {
            Sounds.end();
            return;
        }
        takingBack = true;
        changed.pop().run();
        takingBack = false;
        for (var row : rows) if (!(row instanceof HeaderRow)) row.squash.speed -= 7.0f;
        Sounds.step(0.1f);
    }

    private int offerWide() { return written(Words.say("honeydusk.screen.undo")) + written("Ctrl Z") + 34; }

    private int offerLeft() { return (listLeft() + listRight() - offerWide()) / 2; }

    private int offerTop() { return listBottom() - Math.round(24.0f * offer.at); }

    private boolean overOffer(double x, double y) { return offered > 0.0f && x >= offerLeft() && x < offerLeft() + offerWide() && y >= offerTop() && y < offerTop() + 20; }

    private void offer(GuiGraphicsExtractor graphics, boolean hovered, float seconds) {
        // the plate waits while the pointer is on it
        if (!hovered) offered = Math.max(0.0f, offered - seconds);
        offer.move(offered > 0.0f ? 1.0f : 0.0f, seconds, 380.0f, 26.0f);
        if (offer.at < 0.02f) return;
        String text = Words.say("honeydusk.screen.undo"), key = "Ctrl Z";
        int left = offerLeft(), top = offerTop(), right = left + offerWide();
        graphics.enableScissor(0, 0, width, listBottom() + 4);
        Plate.tinted(graphics, left, top, right, top + 18, hovered ? mix(HONEY, KNOB, 0.3f) : HONEY, HONEY_LIP, 2);
        write(graphics, text, left + 9, top + 5, INK);
        Plate.tinted(graphics, right - written(key) - 17, top + 3, right - 6, top + 14, mix(HONEY, KNOB, 0.55f), HONEY_LIP, 1);
        write(graphics, key, right - written(key) - 11, top + 5, INK);
        graphics.fill(left + 3, top + 16, left + 3 + Math.round((right - left - 6) * Math.min(1.0f, offered / 6.0f)), top + 17, HONEY_LIP);
        graphics.disableScissor();
    }

    private void noteChange(String key) {
        if (key.equals("visuals") || key.equals("lamp-strength") && !HoneyduskOptions.shaders()) noteChange(Takes.LAND);
        for (var each : pages) if (each.switches != null) for (var known : each.switches) if (known.key.equals(key)) noteChange(known.takes);
    }

    private void noteChange(Takes takes) {
        landChanged |= takes == Takes.LAND || takes == Takes.SHADERS;
        shadersChanged |= takes == Takes.SHADERS;
        restartNeeded |= takes == Takes.RESTART;
    }

    private static int mix(int from, int to, float share) {
        float t = Math.max(0.0f, Math.min(1.0f, share));
        int red = Math.round((from >> 16 & 255) + ((to >> 16 & 255) - (from >> 16 & 255)) * t);
        int green = Math.round((from >> 8 & 255) + ((to >> 8 & 255) - (from >> 8 & 255)) * t);
        int blue = Math.round((from & 255) + ((to & 255) - (from & 255)) * t);
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }

    private static int darker(int color, float share) { return mix(color, 0xFF000000, share); }

    // a plate that is coming up out of the ground, its rim with it
    private static void rising(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, int fill, int lipColor, int lip, float share) {
        Plate.draw(graphics, left, top, right, bottom, risen(fill, share), risen(mix(fill, KNOB, 0.45f), share), risen(lipColor, share), lip);
    }

    // a colour as it shows while it comes up out of the ground
    private static int risen(int color, float share) { return mix(GROUND, color, share); }

    private static void pill(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, int color) {
        graphics.fill(left + 1, top, right - 1, bottom, color);
        graphics.fill(left, top + 1, right, bottom - 1, color);
    }

    private int write(GuiGraphicsExtractor graphics, String label, int x, int y, int color) {
        return (int) Math.ceil(Type.BODY.draw(graphics, label, x, y, color));
    }

    private static int written(String label) { return (int) Math.ceil(Type.BODY.width(label)); }

    // where things lie on the screen
    private static final int HEAD = 34, CARD = 24, GAP = 6, HEADING = 16;
    // how tall a card's picture stands, set as the page is laid out
    private int pictureTall = PICTURE_HEIGHT;
    // the same for the plates of the looks
    private int lookTall = PICTURE_HEIGHT;
    // where the list comes to rest as it is rolled: the tops of its headings and of its rows
    private final List<Integer> stops = new ArrayList<>();
    // whether what a look costs takes a line of its own under the drops
    private boolean costApart;

    private int margin() { return Math.max(8, width / 60); }

    private int navWidth() { return width < 520 ? 24 : 120; }

    private int listLeft() { return margin() + navWidth() + 14; }

    private int listTop() { return HEAD + 10; }

    // the list reaches the banner's end where all of it is in sight, and leaves room for the scroll bar where it is not
    private int listRight() { return width - margin() - (barred ? 14 : 0); }

    private boolean barred;

    private int listBottom() { return height - margin() - 4; }

    // a line of the list: one long group, or several short ones side by side
    private static final class Line {
        final List<HeaderRow> groups = new ArrayList<>();
        final boolean pictured;
        int taken;

        Line(boolean pictured) { this.pictured = pictured; }
    }

    private static int cardColumns(int wide) { return wide < 226 ? 1 : wide < 340 ? 2 : wide < 440 ? 3 : wide < 980 ? 4 : wide < 1300 ? 5 : 6; }

    private int columnsOf(boolean pictured, int wide) {
        if (pictured) return cardColumns(wide);
        boolean numbers = false;
        for (var row : rows) numbers |= row instanceof TuneRow || row instanceof PackRow || row instanceof DoorRow;
        return numbers && wide >= 640 ? 3 : wide >= 330 ? 2 : 1;
    }

    private static int cellOf(int columns, int wide) { return (wide - GAP * (columns - 1)) / columns; }

    private void layOut() {
        if (laidOutWidth >= 0) return;
        barred = false;
        arrange();
        if (mostScroll() > 0.0f) {
            barred = true;
            arrange();
        }
        // what stood elsewhere before sets out from there
        for (var row : rows) {
            if (Float.isNaN(row.fromX)) continue;
            if (!(row instanceof HeaderRow)) row.glideX.at = row.fromX - row.left;
            row.glideY.at = row.fromY - row.top + scroll;
            row.fromX = Float.NaN;
        }
    }

    private void arrange() {
        laidOutWidth = listRight() - listLeft();
        int wide = laidOutWidth, cards = cardColumns(wide), card = cellOf(cards, wide), plains = columnsOf(false, wide), plain = cellOf(plains, wide), looks = wide < 330 ? 2 : LOOKS.length, look = cellOf(looks, wide);
        // the picture sits inside the card's plate, a frame's width in from its edge
        pictureTall = Math.round((card - 6) * PICTURE_HEIGHT / (float) PICTURE_WIDTH);
        lookTall = Math.round((look - 6) * 5 / 6.0f);
        int said = 0;
        costApart = false;
        for (var row : rows) {
            if (row instanceof LookRow) {
                said = Math.max(said, (row.lines = Type.BODY.wrap(row.about(), look - 14)).size());
                costApart |= 28 + written(costs(row.cost())) > look - 12;
            } else if (row.picture() != null) row.lines = Type.BODY.wrap(row.name(), card - 8);
        }
        column = plain;
        control = Math.max(56, Math.min(88, plain * 42 / 100));
        stacked = false;
        for (var row : rows) if (row.reading() != null) stacked |= written(row.name()) + written(row.reading()) + control + 32 > plain;
        if (stacked) for (var row : rows) if (row.reading() != null) while (control > 64 && written(row.name()) + control + 18 > plain) control -= 4;
        // sliders are as wide as the widest box where the names leave room, so their edges stand in one line
        boxed = 0;
        int beside = 0;
        for (var row : rows) {
            boxed = Math.max(boxed, row.box());
            if (row.reading() != null || row.box() > 0) beside = Math.max(beside, written(row.name()) + (stacked || row.reading() == null ? 18 : written(row.reading()) + 32));
        }
        if (boxed + beside <= plain) control = Math.max(control, boxed);

        // each group goes to the first line that still has room for it, so small groups share a line
        var lines = new ArrayList<Line>();
        for (var row : rows) {
            if (!(row instanceof HeaderRow header)) continue;
            boolean pictured = !header.under.isEmpty() && header.under.get(0).picture() != null, packs = !header.under.isEmpty() && header.under.get(0) instanceof PackRow;
            int columns = pictured ? cards : plains, cell = pictured ? card : plain, count = header.under.size();
            Line place = null;
            // a heading wider than its cards needs a line of its own
            boolean shares = count > 0 && !packs && header.notes.isEmpty() && count < columns && written(header.name()) + 14 <= count * cell + (count - 1) * GAP && !header.group.equals("start_over") && !(header.under.get(0) instanceof LookRow);
            // what was looked for keeps the order of the pages
            if (shares) for (var line : seeking() && !lines.isEmpty() ? lines.subList(lines.size() - 1, lines.size()) : lines) if (place == null && line.pictured == pictured && line.taken > 0 && line.taken + count <= columns) place = line;
            if (place == null) lines.add(place = new Line(pictured));
            place.groups.add(header);
            place.taken = shares ? place.taken + count : 0;
        }
        stops.clear();
        int top = 0;
        boolean leads = true;
        // plates of words without a heading over them come first
        if (!rows.isEmpty() && rows.get(0) instanceof NoteRow note) {
            top = place(note, 0, wide);
            stops.add(0);
        }
        for (var line : lines) {
            boolean dressed = line.pictured && line.groups.get(0).under.get(0) instanceof LookRow;
            int columns = dressed ? looks : line.pictured ? cards : !line.groups.get(0).under.isEmpty() && line.groups.get(0).under.get(0) instanceof PackRow ? Math.min(2, plains) : plains, alone = cellOf(columns, wide);
            if (top > 0) top += 6;
            stops.add(top);
            for (var header : line.groups) {
                header.top = top;
                header.height = HEADING;
            }
            var all = new ArrayList<Row>();
            for (var header : line.groups) all.addAll(header.under);
            int below = top + HEADING + 6, deep = (all.size() + columns - 1) / columns, next = 0;
            // the rows of a group hold as many as one another as near as can be
            for (int down = 0; down < deep; down++) {
                int across = all.size() / deep + (down < all.size() % deep ? 1 : 0);
                var row = all.subList(next, next + across);
                next += across;
                if (dressed && across < columns) {
                    // looks that are found without the others keep their size and stand in the middle
                    for (int at = 0; at < across; at++) {
                        row.get(at).left = (wide + GAP - across * (alone + GAP)) / 2 + at * (alone + GAP);
                        row.get(at).right = row.get(at).left + alone;
                    }
                } else if (line.pictured) leads ^= stand(row, columns, wide, leads);
                else for (int at = 0; at < across; at++) {
                    row.get(at).left = Math.round(at * (wide + GAP) / (float) across);
                    row.get(at).right = Math.round((at + 1) * (wide + GAP) / (float) across) - GAP;
                }
                // a button or a switch by itself stands in the middle, as wide as a column
                if (across == 1 && !line.pictured && row.get(0).reading() == null) {
                    row.get(0).left = (wide - alone) / 2;
                    row.get(0).right = row.get(0).left + alone;
                }
                int tall = stacked ? 30 : CARD, names = 1;
                // cards side by side are as tall as the longest of their names needs
                for (var each : row) if (!each.broad) names = Math.max(names, Math.min(2, each.lines.size()));
                if (line.pictured) tall = dressed ? lookTall + (costApart ? 59 : 48) + said * 10 : pictureTall + 10 + 10 * names;
                for (var each : row) {
                    each.top = below;
                    each.height = tall;
                }
                if (down > 0) stops.add(below - 2);
                below += tall + GAP;
            }
            if (all.isEmpty()) {
                line.groups.get(0).right = wide;
                line.groups.get(0).middle = wide / 2;
            }
            for (var note : line.groups.get(0).notes) below = place(note, below, wide);
            for (int index = 0; index < line.groups.size() && !all.isEmpty(); index++) {
                var header = line.groups.get(index);
                Row first = header.under.get(0), last = header.under.get(header.under.size() - 1);
                boolean whole = line.groups.size() == 1;
                header.left = index == 0 ? 0 : first.left - GAP / 2 + 2;
                header.right = index == line.groups.size() - 1 ? wide : last.right + GAP / 2 - 2;
                header.middle = whole ? wide / 2 : (first.left + last.right) / 2;
            }
            top = below;
        }
        rows.sort(java.util.Comparator.<Row>comparingInt(row -> row.top).thenComparingInt(row -> row.left));
    }

    // a plate of words takes the whole width, says where the next may stand
    private static int place(NoteRow note, int top, int wide) {
        note.top = top;
        note.left = 0;
        note.right = wide;
        note.lay(wide);
        return top + note.height + GAP;
    }

    // stands cards side by side over the whole width: where there are fewer than columns some span more, a single one the first or the last by turns,
    // several from both ends towards the middle, says whether a single one did
    private static boolean stand(List<Row> row, int columns, int wide, boolean leads) {
        int count = row.size(), spare = columns - count, cell = cellOf(columns, wide), at = 0;
        for (int index = 0; index < count; index++) {
            int most = spare / count, left = spare % count, turned = Math.min(index, count - 1 - index);
            boolean more = left == 1 ? index == (leads ? 0 : count - 1) : left % 2 == 1 && index == count / 2 || turned < left / 2;
            int span = 1 + most + (more ? 1 : 0);
            var each = row.get(index);
            each.left = columns == 1 ? 0 : Math.round(at * (wide - cell) / (float) (columns - 1));
            at += span;
            each.right = columns == 1 ? wide : Math.round((at - 1) * (wide - cell) / (float) (columns - 1)) + cell;
            each.broad = span > 1;
        }
        return spare % count == 1;
    }

    private int contentHeight() {
        int most = 0;
        for (var row : rows) most = Math.max(most, row.top + row.height);
        return most;
    }

    // the list can be rolled until its end is in sight and a row stands at its top
    private float mostScroll() {
        int most = contentHeight() - (listBottom() - listTop());
        return most <= 0 ? 0.0f : stopFrom(most);
    }

    private int stopFrom(float where) {
        for (int stop : stops) if (stop >= where) return stop;
        return Math.max(0, contentHeight() - (listBottom() - listTop()));
    }

    private int stopUpTo(float where) {
        int found = 0;
        for (int stop : stops) if (stop <= where) found = stop;
        return found;
    }

    private float nearestStop(float where) {
        float up = stopUpTo(where), down = Math.min(mostScroll(), stopFrom(where));
        return where - up < down - where ? up : down;
    }

    // how long the list has not been rolled, in seconds
    private float stillFor;

    private Row rowAt(double x, double y) {
        if (x < listLeft() || x >= listRight() || y < listTop() || y >= listBottom()) return null;
        double across = x - listLeft(), down = y - listTop() + scroll;
        for (var row : rows) {
            if (row.answers() && across >= row.left && across < row.right && down >= row.top && down < row.top + row.height) return row;
        }
        return null;
    }

    private int pageAt(double x, double y) {
        if (x < margin() || x >= margin() + navWidth()) return -1;
        for (int index = 0; index < pages.size(); index++) if (y >= pageTop(index) && y < pageTop(index) + pageTall(index) + 2) return index;
        return -1;
    }

    private int ownPages() {
        for (int index = 0; index < pages.size(); index++) if (pages.get(index).switches != null) return index;
        return pages.size();
    }

    // the pages stand a little closer where the screen is short, so the figure under them keeps its room
    private boolean low() { return height < 530; }

    // how far apart the pages stand, nearer where the screen is too short for all of them
    private int pace() {
        int taken = margin() + pagesFrom() + halfGap() + (packsAt > 0 ? pageTall(packsAt) - 19 : 0), gaps = pages.size() - 2;
        // with room for the figure and three lines of what he says, where the screen is tall enough for both
        int beside = (height - taken - Author.TALL - 81) / gaps;
        return Math.max(20, Math.min(low() ? 23 : 25, beside >= 21 ? beside : (height - taken - 21) / gaps));
    }

    // whether the author stands under the pages
    private boolean figured() { return navWidth() > 30 && height - margin() - Author.TALL - 54 > pageTop(pages.size() - 1) + 26; }

    private int pagesFrom() { return HEAD + (height < 400 ? 48 : low() ? 50 : 54); }

    // the room between the game's own pages and Honeydusk's
    private int halfGap() { return height < 400 ? 24 : low() ? 28 : 36; }

    // the page for shader packs has a second line, which says that they are unstable
    private int pageTall(int index) { return index == packsAt && index > 0 && !TOO_OLD && navWidth() > 30 && height >= 384 ? 31 : 19; }

    private int pageTop(int index) {
        if (index == 0) return listTop() - (low() ? 2 : 0);
        return pagesFrom() + (index - 1) * pace() + (index >= ownPages() ? halfGap() : 0) + (packsAt > 0 && index > packsAt ? pageTall(packsAt) - 19 : 0);
    }

    // the looks: each a name and what it sets, so one press dresses Sweet Visuals whole
    private static final String[] LOOKS = {"speed", "balanced", "pretty", "cinema"};
    private static final int[] LOOK_TINTS = {0xFF88BAEE, 0xFF96D6AC, 0xFFEE9CC4, 0xFFB69EEA};
    // what costs the frame nothing and stays on in every look: colour worked into the land and the fog
    private static final String[] LOOK_FREE = {"biome-atmosphere", "biome-tints", "shore-lines", "water-murk", "starry-sky"};
    // what Balanced adds: everything that moves, glows or drifts without the shaders
    private static final String[] LOOK_LIVELY = {"cloud-layers", "cloud-stroke", "sky-glow", "shooting-stars", "aurora", "marsh-life",
            "dynamic-lights", "breathing-light", "colored-light", "waving-plants", "waving-leaves", "falling-leaves", "floating-petals",
            "water-ripples", "boat-wake", "slanted-rain", "shining-ores", "lightning-flash", "waterfall-foam", "nether-mist", "portal-motes", "end-motes",
            "leaf-litter", "splashes", "cave-dust", "lava-bubbles", "fireflies", "sandstorms"};
    // what Pretty adds over the shaders' fast pipeline, and Cinema keeps over the full one
    private static final String[] LOOK_SHADED = {"bloom", "light-shafts", "ambient-occlusion", "color-grading", "underwater", "heat-haze", "antialiasing"};
    // what Cinema alone has
    private static final String[] LOOK_CINEMA = {"morning-mist", "cloud-shadows", "sun-shadows", "depth-of-field"};
    // what the player adds to a look himself, Speed goes without it
    private static final String[] LOOK_OWN = {"aurora-everywhere", "end-nebula", "waving-water", "lantern-sway", "sea-glow", "drifting-seeds", "crumbs", "creature-crumbs", "lamp-life"};
    private static final String[][] LOOK_SETS = lookSets();

    private static String[][] lookSets() {
        var sets = new String[LOOKS.length][];
        for (int look = 0; look < LOOKS.length; look++) {
            var set = new ArrayList<String>();
            for (String key : LOOK_FREE) set.add(key + "=true");
            for (String key : LOOK_LIVELY) set.add(key + "=" + (look >= 1));
            set.add("shaders=" + (look >= 2));
            set.add("fast-shaders=" + (look <= 2));
            for (String key : LOOK_SHADED) set.add(key + "=" + (look >= 2));
            for (String key : LOOK_CINEMA) set.add(key + "=" + (look == 3));
            if (look == 0) for (String key : LOOK_OWN) set.add(key + "=false");
            sets[look] = set.toArray(String[]::new);
        }
        return sets;
    }
    // the switches that weigh nothing while the shaders are off
    private static final java.util.Set<String> SHADED = java.util.Set.of("cloud-shadows", "sun-shadows", "bloom", "light-shafts", "ambient-occlusion", "color-grading", "underwater", "heat-haze", "antialiasing", "depth-of-field");
    private final Spring[] lookRise = {new Spring(), new Spring(), new Spring(), new Spring()};
    // how full the measure of load stands, eased towards what is switched on
    private float loadShown;

    private int looksLeft() { return margin() + 30 + (int) Type.TITLE.width("Honeydusk") + 18; }

    private int lookWidth(int look) { return written(Words.say("honeydusk.look." + LOOKS[look])) + 14; }

    private int looksRight() {
        int right = looksLeft();
        for (int look = 0; look < LOOKS.length; look++) right += lookWidth(look) + 4;
        return right;
    }

    private boolean looksFit() { return looksRight() + 8 < searchLeft(); }

    private int searchLeft() { return masterLeft() - 34; }

    // the field unfolds to the left out of the button that opens it
    private int fieldLeft() {
        int right = searchLeft() + 20, most = Math.min(230, right - looksLeft());
        return right - 20 - Math.round((most - 20) * Math.max(0.0f, Math.min(1.0f, unfolded.at)));
    }

    // whether what ends here in the banner is clear of the field
    private boolean clear(int right) { return right + 6 <= fieldLeft(); }

    // the parts of the banner that can be pressed, from the left, the looks are 0 to 3
    private static final int MASTER = 10, CLOSE = 11, GAME = 12, SEARCH = 13;

    private List<Integer> headParts() {
        var parts = new ArrayList<Integer>();
        if (looksFit()) for (int look = 0; look < LOOKS.length; look++) parts.add(look);
        parts.addAll(List.of(SEARCH, MASTER, GAME, CLOSE));
        return parts;
    }

    private int headAt(double x, double y) {
        if (y < 7 || y >= 27) return -1;
        if (x >= fieldLeft() && x < searchLeft() + 20) return SEARCH;
        return overMaster(x, y) ? MASTER : overClose(x, y) ? CLOSE : overGame(x, y) ? GAME : lookAt(x, y);
    }

    private void press(int part) {
        switch (part) {
            case SEARCH -> {
                Sounds.press();
                look(sought == null ? "" : null);
                keyed = Held.NOTHING;
            }
            case MASTER -> {
                remember(kept(List.of("visuals")), false);
                HoneyduskOptions.set("visuals", !HoneyduskOptions.visuals());
                noteChange(Takes.LAND);
                Sounds.all(HoneyduskOptions.visuals());
                Author.remark(HoneyduskOptions.visuals() ? "on" : "off");
            }
            case CLOSE -> onClose();
            case GAME -> {
                Sounds.press();
                openingGameSettings = true;
                try {
                    var sodium = SodiumSettings.over(parent);
                    minecraft.gui.setScreen(sodium != null ? sodium : new VideoSettingsScreen(parent, minecraft, minecraft.options));
                } finally {
                    openingGameSettings = false;
                }
            }
            default -> {
                int left = looksLeft();
                for (int look = 0; look < part; look++) left += lookWidth(look) + 4;
                wear(part);
                burst(left + lookWidth(part) / 2.0f, 18.0f, blend(DUSK, part * 0.21f));
            }
        }
    }

    // a small magnifying glass
    private static final String[] GLASS = {"..####...", ".#....#..", "#......#.", "#......#.", "#......#.", "#......#.", ".#....##.", "..####.##", ".......##"};

    private static void glass(GuiGraphicsExtractor graphics, int x, int y, int color) {
        for (int row = 0; row < GLASS.length; row++) {
            for (int at = 0; at < GLASS[row].length(); at++) if (GLASS[row].charAt(at) == '#') graphics.fill(x + at, y + row, x + at + 1, y + row + 1, color);
        }
    }

    // the button that opens the field, or the field with what has been typed
    private void searchField(GuiGraphicsExtractor graphics, float seconds, boolean hovered, int mouseX, int tab, int tabLip) {
        unfolded.move(sought == null ? 0.0f : 1.0f, seconds, 460.0f, 38.0f);
        typedAgo += seconds;
        int left = fieldLeft(), right = searchLeft() + 20;
        if (right - left < 40) {
            Plate.tinted(graphics, left, 7, right, 25, hovered ? darker(BLUE, 0.16f) : tab, tabLip, 2);
            glass(graphics, left + 6, 12, PALE);
            return;
        }
        Plate.draw(graphics, left, 7, right, 25, CREAM, KNOB, 0xFFC8A88C, 2);
        glass(graphics, left + 6, 12, WARM);
        boolean overEnd = hovered && mouseX >= right - 17;
        for (int step = 0; step < 7; step++) {
            int ink = overEnd ? BAD : 0xFF8A7A8E;
            graphics.fill(right - 14 + step, 13 + step, right - 13 + step, 14 + step, ink);
            graphics.fill(right - 8 - step, 13 + step, right - 7 - step, 14 + step, ink);
        }
        if (sought == null) return;
        int from = left + 20, room = right - 20 - from;
        String shown = sought;
        // the end of a long text stays in sight
        while (!shown.isEmpty() && written(shown) > room) shown = shown.substring(1);
        if (sought.isEmpty()) {
            graphics.enableScissor(from, 7, right - 18, 25);
            write(graphics, Words.say("honeydusk.screen.search"), from + 3, 13, 0xFF7E6E84);
            graphics.disableScissor();
        }
        int pen = from + write(graphics, shown, from, 13, INK);
        if (keyed == Held.NOTHING && typedAgo % 1.0f < 0.55f) graphics.fill(pen, 11, pen + 1, 22, INK);
    }

    // a light line round what the keyboard has hold of
    private static void ring(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, int color) {
        graphics.fill(left + 1, top, right - 1, top + 2, color);
        graphics.fill(left + 1, bottom - 2, right - 1, bottom, color);
        graphics.fill(left, top + 1, left + 2, bottom - 1, color);
        graphics.fill(right - 2, top + 1, right, bottom - 1, color);
    }

    private int lookAt(double x, double y) {
        if (!looksFit() || y < 7 || y >= 27) return -1;
        int left = looksLeft();
        for (int look = 0; look < LOOKS.length; look++) {
            if (x >= left && x < left + lookWidth(look)) return clear(left + lookWidth(look)) ? look : -1;
            left += lookWidth(look) + 4;
        }
        return -1;
    }

    static String lookName() {
        int worn = look();
        return worn < 0 ? "Own" : Character.toUpperCase(LOOKS[worn].charAt(0)) + LOOKS[worn].substring(1);
    }

    private static int look() {
        if (lookKnown == HoneyduskOptions.changes()) return lookWorn;
        lookKnown = HoneyduskOptions.changes();
        lookWorn = -1;
        for (int look = 0; look < LOOKS.length && lookWorn < 0; look++) {
            boolean worn = true;
            for (String set : LOOK_SETS[look]) {
                String key = set.substring(0, set.indexOf('='));
                worn &= Lacks.of(key) != null || HoneyduskOptions.get(key) == set.endsWith("=true");
            }
            if (worn) lookWorn = look;
        }
        return lookWorn;
    }

    // the look last found worn, and the count of changes it was found at
    private static int lookWorn = -1, lookKnown = -1;

    private void wear(int look) {
        var keys = new ArrayList<>(List.of("visuals"));
        for (String set : LOOK_SETS[look]) keys.add(set.substring(0, set.indexOf('=')));
        if (look() != look || !HoneyduskOptions.visuals()) remember(kept(keys), true);
        // a look shows only while Sweet Visuals is on
        if (!HoneyduskOptions.visuals()) {
            HoneyduskOptions.set("visuals", true);
            noteChange(Takes.LAND);
        }
        for (String set : LOOK_SETS[look]) {
            String key = set.substring(0, set.indexOf('='));
            boolean on = set.endsWith("=true");
            if (HoneyduskOptions.get(key) == on) continue;
            HoneyduskOptions.set(key, on);
            noteChange(key);
        }
        for (var row : rows) if (!(row instanceof HeaderRow)) row.squash.speed -= 9.0f;
        lookRise[look].speed += 16.0f;
        Sounds.look(look);
        Author.remark("look." + LOOKS[look]);
    }

    // the look that is worn, how much all that is on weighs and how much of each page is on, counted anew once an option has changed
    private int countedAt = -1, wornLook;
    private float weight;
    private String[] counts = {};

    private void count() {
        if (countedAt == HoneyduskOptions.changes()) return;
        countedAt = HoneyduskOptions.changes();
        wornLook = look();
        weight = load();
        counts = new String[pages.size()];
        for (int index = 0; index < counts.length; index++) {
            if (pages.get(index).switches == null || index == packsAt && index > 0) continue;
            int on = 0, all = 0;
            for (var each : pages.get(index).switches) {
                if (CHOICES.containsKey(each.key) || Lacks.of(each.key) != null) continue;
                all++;
                if (HoneyduskOptions.get(each.key)) on++;
            }
            counts[index] = on + "/" + all;
        }
        for (var row : rows) if (row instanceof HeaderRow header) header.count();
    }

    private float load() {
        if (!HoneyduskOptions.visuals()) return 0.0f;
        boolean shaders = HoneyduskOptions.get("shaders"), fast = HoneyduskOptions.get("fast-shaders");
        float sum = 0.0f, most = 0.0f;
        for (var each : pages) {
            if (each.switches == null) continue;
            for (var known : each.switches) {
                var cost = weighed(known.key, known.cost);
                float weight = cost == Cost.HIGH ? 4.0f : cost == Cost.MEDIUM ? 3.0f : cost == Cost.LOW ? 1.0f : 0.0f;
                most += weight;
                if (!HoneyduskOptions.get(known.key) || SHADED.contains(known.key) && !shaders) continue;
                sum += SHADED.contains(known.key) && fast ? weight * 0.5f : weight;
            }
        }
        return most > 0.0f ? sum / most : 0.0f;
    }

    private int closeLeft() { return width - margin() - 25; }

    private int gameLeft() { return closeLeft() - 24; }

    private int masterLeft() {
        String key = honeydusk.Keys.switchKey();
        return gameLeft() - 12 - 24 - 8 - (key.isEmpty() ? 0 : written(key) + 16) - written(Words.say("honeydusk.screen.visuals"));
    }

    private boolean overMaster(double x, double y) {
        return x >= masterLeft() - 4 && x < gameLeft() - 8 && y >= 7 && y < 27;
    }

    private boolean overClose(double x, double y) {
        return x >= closeLeft() && x < closeLeft() + 20 && y >= 7 && y < 27;
    }

    private boolean overGame(double x, double y) {
        return x >= gameLeft() && x < gameLeft() + 20 && y >= 7 && y < 27;
    }

    private static void soft(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, int color) {
        graphics.fill(left + 3, top, right - 3, top + 1, color);
        graphics.fill(left + 1, top + 1, right - 1, top + 3, color);
        graphics.fill(left, top + 3, right, bottom - 3, color);
        graphics.fill(left + 1, bottom - 3, right - 1, bottom - 1, color);
        graphics.fill(left + 3, bottom - 1, right - 3, bottom, color);
    }

    // honey into dusk and back, the colours the looks burst in
    private static final int[] DUSK = Shimmer.DUSK;

    private static int blend(int[] ring, float at) { return Shimmer.blend(ring, at); }

    private Identifier groundTexture;

    // the ground: night blue in large pixel checks, laid in tiles of one small picture
    private void ground(GuiGraphicsExtractor graphics) {
        if (groundTexture == null) {
            var image = new NativeImage(NativeImage.Format.RGBA, 64, 64, false);
            for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) image.setPixel(x, y, ((x / 4 + y / 4) & 1) == 0 ? GROUND : CHECK);
            groundTexture = Identifier.fromNamespaceAndPath("honeydusk", "gui_ground");
            Picture.show("Honeydusk ground", groundTexture, image);
        }
        for (int y = 0; y < height; y += 96) for (int x = 0; x < width; x += 96) {
            graphics.blit(GuiPipeline.TEXTURED, groundTexture, x, y, 0.0f, 0.0f, 96, 96, 64, 64, 64, 64, 0xFFFFFFFF);
        }
    }

    private Identifier logoTexture;
    private boolean logoMissing;

    private Identifier logo() {
        if (logoTexture == null && !logoMissing) {
            try (var stream = SettingsScreen.class.getResourceAsStream("/assets/honeydusk/textures/gui/logo.png")) {
                var id = Identifier.fromNamespaceAndPath("honeydusk", "gui_logo");
                Picture.show("Honeydusk logo", id, NativeImage.read(stream));
                logoTexture = id;
            } catch (java.io.IOException | RuntimeException unreadable) {
                logoMissing = true;
            }
        }
        return logoTexture;
    }

    private Identifier signs() {
        if (signsTexture == null && !signsMissing) {
            try (var stream = SettingsScreen.class.getResourceAsStream("/assets/honeydusk/textures/gui/icons.png")) {
                var id = Identifier.fromNamespaceAndPath("honeydusk", "gui_icons");
                Picture.show("Honeydusk drawings", id, NativeImage.read(stream));
                signsTexture = id;
            } catch (java.io.IOException | RuntimeException unreadable) {
                signsMissing = true;
            }
        }
        return signsTexture;
    }

    // set while a drawing is drawn large as a picture, where the dark line round it would be too heavy
    private boolean plain;

    private void layer(GuiGraphicsExtractor graphics, Identifier sheet, int which, int row, int color) {
        if (!plain && (color >> 16 & 255) + (color >> 8 & 255) + (color & 255) > 200) {
            int line = faded(0xFF120F0C, (color >>> 24) / 255.0f);
            for (int side = 0; side < 4; side++) {
                graphics.blit(GuiPipeline.TEXTURED, sheet, -8 + (side == 0 ? -1 : side == 1 ? 1 : 0), -8 + (side == 2 ? -1 : side == 3 ? 1 : 0), which * 16.0f, row * 16.0f, 16, 16, 16, 16, SHEET, 32, line);
            }
            graphics.blit(GuiPipeline.TEXTURED, sheet, -7, -6, which * 16.0f, row * 16.0f, 16, 16, 16, 16, SHEET, 32, line);
        }
        graphics.blit(GuiPipeline.TEXTURED, sheet, -8, -8, which * 16.0f, row * 16.0f, 16, 16, 16, 16, SHEET, 32, color);
    }

    private void sign(GuiGraphicsExtractor graphics, int which, int x, int y, int color, boolean alive) {
        var sheet = signs();
        if (sheet == null) return;
        float time = alive ? Util.getMillis() % 1_000_000L / 1000.0f : 0.0f;
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x + 8, y + 8);
        switch (which) {
            case 0 -> {
                pose.rotate(time * 1.7f);
                layer(graphics, sheet, which, 0, color);
            }
            case 1 -> {
                pose.rotate((float) Math.sin(time * 3.0f) * 0.12f);
                layer(graphics, sheet, which, 0, color);
                float lit = (float) Math.max(0.0, Math.sin(time * 4.2f));
                if (lit > 0.05f) {
                    pose.translate(4.5f, -4.5f);
                    pose.scale(lit * 1.2f, lit * 1.2f);
                    pose.rotate(time * 2.0f);
                    pose.translate(-4.5f, 4.5f);
                    layer(graphics, sheet, which, 1, color);
                }
            }
            case 2, 9 -> {
                // a hop: up, down, and flat for a moment where it lands
                float up = alive ? (float) Math.abs(Math.sin(time * 4.6f)) : 1.0f, flat = alive ? (1.0f - up) * (1.0f - up) * (1.0f - up) * 0.22f : 0.0f;
                pose.translate(0.0f, alive ? -up * 3.0f + 1.0f : 0.0f);
                pose.translate(0.0f, 7.0f);
                pose.scale(1.0f + flat, 1.0f - flat);
                pose.translate(0.0f, -7.0f);
                layer(graphics, sheet, which, 0, color);
            }
            case 3 -> {
                pose.pushMatrix();
                pose.translate(-2.5f, -2.5f);
                pose.rotate(time * 0.9f);
                float swell = 1.0f + 0.08f * (float) Math.sin(time * 5.0f);
                pose.scale(swell, swell);
                pose.translate(2.5f, 2.5f);
                layer(graphics, sheet, which, 1, color);
                pose.popMatrix();
                pose.translate((float) Math.sin(time * 1.6f) * 1.3f, 0.0f);
                layer(graphics, sheet, which, 0, color);
            }
            case 4 -> {
                float pulse = alive ? 0.5f + 0.5f * (float) Math.sin(time * 6.0f) : 1.0f;
                pose.pushMatrix();
                pose.translate((pulse - 0.5f) * 1.2f, 0.0f);
                layer(graphics, sheet, which, 1, faded(color, 0.45f + 0.55f * pulse));
                pose.popMatrix();
                layer(graphics, sheet, which, 0, color);
            }
            case 5 -> {
                layer(graphics, sheet, which, 0, color);
                pose.translate((float) Math.sin(time * 9.0f) * 0.4f, 4.0f);
                pose.scale(1.0f + 0.12f * (float) Math.sin(time * 13.0f), 1.0f + 0.2f * (float) Math.sin(time * 17.0f + 1.0f));
                pose.translate(0.0f, -4.0f);
                layer(graphics, sheet, which, 1, color);
            }
            case 6 -> {
                pose.translate(-6.5f, 5.5f + (float) Math.sin(time * 2.2f) * 1.2f);
                pose.rotate((float) Math.sin(time * 2.7f) * 0.3f);
                pose.translate(6.5f, -5.5f);
                layer(graphics, sheet, which, 0, color);
            }
            case GROWING -> {
                // the picture grows until it fills the corners, which give way a little
                float part = time * 0.8f - (float) Math.floor(time * 0.8f), grown = alive ? overshoot(Math.min(1.0f, part / 0.5f)) : 1.0f, wide = alive ? 1.0f + 0.07f * grown : 1.0f;
                pose.pushMatrix();
                pose.scale(wide, wide);
                layer(graphics, sheet, which, 0, color);
                pose.popMatrix();
                float size = alive ? 0.5f + 0.5f * grown : 1.0f;
                pose.scale(size, size);
                layer(graphics, sheet, which, 1, color);
            }
            case PILE -> {
                // the pile sinks and springs back, and a star flares over it
                float pressed = alive ? 0.5f - 0.5f * (float) Math.cos(time * 5.2f) : 0.0f, lit = alive ? (float) Math.max(0.0, Math.sin(time * 2.6f)) : 0.0f;
                pose.pushMatrix();
                pose.translate(0.0f, 6.0f);
                pose.scale(1.0f + 0.06f * pressed, 1.0f - 0.14f * pressed);
                pose.translate(0.0f, -6.0f);
                layer(graphics, sheet, which, 0, color);
                pose.popMatrix();
                if (lit > 0.05f) {
                    pose.translate(4.5f, -4.5f);
                    pose.scale(lit * 1.2f, lit * 1.2f);
                    pose.rotate(time * 2.0f);
                    pose.translate(-4.5f, 4.5f);
                    layer(graphics, sheet, which, 1, color);
                }
            }
            case 7 -> {
                layer(graphics, sheet, which, 0, color);
                float turn = time * 0.75f, part = turn - (float) Math.floor(turn);
                if (alive && part < 0.45f) {
                    float grown = overshoot(part / 0.45f);
                    pose.scale(grown, grown);
                    layer(graphics, sheet, which, 1, color);
                } else if (alive && part < 0.85f) {
                    float fallen = (part - 0.45f) / 0.4f;
                    pose.translate(0.0f, fallen * fallen * 7.0f);
                    pose.scale(1.0f - 0.25f * fallen, 1.0f + 0.3f * fallen);
                    layer(graphics, sheet, which, 1, faded(color, 1.0f - fallen * fallen * fallen));
                }
            }
            default -> {
                pose.rotate((float) Math.sin(time * 7.0f) * 0.22f);
                float beat = 1.0f + 0.09f * (float) Math.sin(time * 7.0f + 1.0f);
                pose.scale(beat, beat);
                layer(graphics, sheet, which, 0, color);
            }
        }
        pose.popMatrix();
    }
    private static final int PICTURE_WIDTH = 96, PICTURE_HEIGHT = 64;
    private final CardPictures pictures = new CardPictures();
    private final LivePictures living = new LivePictures();

    // the screen lays its own ground over everything, so the game's blurred world is never drawn under it
    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX(), mouseY = graphics.mouseY();
        var canvas = new Canvas(graphics, mouseX, mouseY);
        canvas.pose().scale(fit, fit);
        draw(canvas, Math.round(mouseX / fit), Math.round(mouseY / fit));
        canvas.settle();
    }

    private void draw(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        long now = Util.getMillis();
        float seconds = lastFrame == 0L ? 0.016f : Math.min(0.1f, (now - lastFrame) / 1000.0f);
        lastFrame = now;
        watchPacks();
        layOut();
        count();
        pictures.frame();
        living.frame();
        pointerX = mouseX;
        if (mouseWasX != Integer.MIN_VALUE && (mouseX != mouseWasX || mouseY != mouseWasY) && keyed != Held.NOTHING) {
            // the pointer takes over from the keyboard as soon as it moves
            keyed = Held.NOTHING;
            keyedRow = null;
            turning = false;
        }
        mouseWasX = mouseX;
        mouseWasY = mouseY;
        scrollGoal = Math.max(0.0f, Math.min(mostScroll(), scrollGoal));
        // a list that was left between two rows comes to rest at the nearer one
        stillFor = barHeld >= 0.0f ? 0.0f : stillFor + seconds;
        if (stillFor > 0.18f && scrollGoal > 0.0f) scrollGoal = nearestStop(scrollGoal);
        scroll += (scrollGoal - scroll) * (1.0f - (float) Math.exp(-seconds * 18.0f));
        if (Math.abs(scrollGoal - scroll) < 0.3f) scroll = scrollGoal;
        sincePage += seconds;
        int margin = margin(), tint = pages.get(page).tint;
        boolean inDusk = page == 0 || page >= ownPages();
        if (sinceOpen == 0.0f) {
            dusk = inDusk;
            realm.at = dusk ? 1.0f : 0.0f;
        } else if (inDusk != dusk) {
            dusk = inDusk;
            warp = 1.0f;
            Sounds.cross(dusk);
            for (int flare = 0; flare < 4; flare++) burst(width * (0.2f + 0.2f * flare), height * (0.3f + 0.1f * (flare % 2)), dusk ? 0xFFA98BFF : 0xFF9BE08A);
        }
        sinceOpen += seconds;
        realm.move(dusk ? 1.0f : 0.0f, seconds, 70.0f, 15.0f);
        warp *= (float) Math.exp(-seconds * 3.6f);
        float there = Math.max(0.0f, Math.min(1.0f, realm.at)), shine = Util.getMillis() % 1_000_000L / 1000.0f;
        super.extractRenderState(graphics);
        // one dark ground, so the plates stand out and nothing glares
        ground(graphics);
        motes(graphics, tint, there, seconds);
        var pose = graphics.pose();
        float headIn = overshoot(sinceOpen / 0.34f), sideIn = overshoot((sinceOpen - 0.05f) / 0.36f);

        // the head: one blue banner with a line run round inside it, the mark and the name, the looks, the switch for everything, the way out
        pose.pushMatrix();
        pose.translate(0.0f, Math.round((headIn - 1.0f) * 44.0f));
        int tab = darker(BLUE, 0.28f), tabLip = darker(BLUE, 0.55f), inner = mix(BLUE, KNOB, 0.25f);
        Plate.tinted(graphics, margin, 3, width - margin, 31, BLUE, darker(BLUE, 0.38f), 2);
        graphics.fill(margin + 3, 5, width - margin - 3, 6, inner);
        graphics.fill(margin + 3, 28, width - margin - 3, 29, inner);
        graphics.fill(margin + 2, 6, margin + 3, 28, inner);
        graphics.fill(width - margin - 3, 6, width - margin - 2, 28, inner);
        var logo = logo();
        if (logo != null) {
            // the logo floats: it rises and sinks a little and leans with it
            pose.pushMatrix();
            pose.translate(margin + 15, 17.0f + (float) Math.sin(shine * 2.1f) * 1.2f);
            pose.rotate((float) Math.sin(shine * 1.3f) * 0.06f);
            graphics.blit(GuiPipeline.TEXTURED, logo, -9, -7, 0.0f, 0.0f, 20, 16, 20, 16, 20, 16, 0x80000000 | darker(BLUE, 0.5f) & 0xFFFFFF);
            graphics.blit(GuiPipeline.TEXTURED, logo, -10, -8, 0.0f, 0.0f, 20, 16, 20, 16, 20, 16, 0xFFFFFFFF);
            pose.popMatrix();
        }
        // the name runs from cream into honey and stands on a shadow of the banner's own blue
        String title = "Honeydusk";
        float pen = margin + 30;
        for (int letter = 0; letter < title.length(); letter++) {
            String one = title.substring(letter, letter + 1);
            float swell = (float) Math.max(0.0, Math.sin(sinceOpen * 7.0f - letter * 0.55f)) * (float) Math.exp(-Math.max(0.0f, sinceOpen - 0.3f) * 1.6f);
            int lifted = 10 - Math.round(swell * 5.0f);
            Type.TITLE.draw(graphics, one, pen + 1, lifted + 1, darker(BLUE, 0.45f));
            Type.TITLE.draw(graphics, one, pen, lifted, mix(mix(0xFFFFF8DE, 0xFFFFCE6C, letter / (float) (title.length() - 1)), KNOB, swell * 0.6f));
            pen += Type.TITLE.width(one);
        }
        int overHead = keyed == Held.HEAD ? keyedHead : keyed != Held.NOTHING || grabbed != null || barHeld >= 0.0f ? -1 : headAt(mouseX, mouseY);
        boolean visuals = HoneyduskOptions.visuals(), masterHover = overHead == MASTER;
        if (overHead >= 0 && keyed == Held.NOTHING) graphics.requestCursor(overHead == SEARCH && sought != null && mouseX < searchLeft() + 3 ? CursorTypes.IBEAM : CursorTypes.POINTING_HAND);
        if (overHead != pointedHead) {
            pointedHead = overHead;
            if (overHead >= 0) Sounds.point();
        }
        master.move(visuals ? 1.0f : 0.0f, seconds, 520.0f, 30.0f);
        int at = masterLeft();
        int masterFrom = at;
        at += write(graphics, Words.say("honeydusk.screen.visuals"), at, 13, masterHover ? KNOB : PALE) + 6;
        String key = honeydusk.Keys.switchKey();
        if (!key.isEmpty()) {
            // the key that does the same, drawn as a key
            Plate.tinted(graphics, at, 9, at + written(key) + 10, 24, tab, tabLip, 2);
            write(graphics, key, at + 5, 13, PALE);
            at += written(key) + 16;
        }
        lever(graphics, at, 17, master.at, master.speed, masterHover, 0.0f);
        searchField(graphics, seconds, overHead == SEARCH, mouseX, tab, tabLip);
        plain = true;
        boolean closeHover = overHead == CLOSE;
        Plate.tinted(graphics, closeLeft(), 7, closeLeft() + 20, 25, closeHover ? mix(ROSE, KNOB, 0.2f) : ROSE, darker(ROSE, 0.4f), 2);
        sign(graphics, CROSS, closeLeft() + 2, 8, INK, closeHover);
        // the game's own screen, beside the way out
        boolean gameHover = overHead == GAME;
        Plate.tinted(graphics, gameLeft(), 7, gameLeft() + 20, 25, gameHover ? darker(BLUE, 0.16f) : tab, tabLip, 2);
        sign(graphics, SCREEN, gameLeft() + 2, 8, PALE, gameHover);
        plain = false;
        if (looksFit()) {
            // the looks: the one that is worn is a honey plate, the others wait in the banner's darker blue
            int worn = wornLook, pointed = overHead, left = looksLeft();
            for (int look = 0; look < LOOKS.length; look++) {
                String name = Words.say("honeydusk.look." + LOOKS[look]);
                int wide = lookWidth(look);
                lookRise[look].move(look == pointed ? 1.0f : 0.0f, seconds, 500.0f, 14.0f);
                int top = 8 - Math.round(lookRise[look].at * 2.0f);
                if (!clear(left + wide)) break;
                boolean on = look == worn;
                Plate.tinted(graphics, left, top, left + wide, top + 17, on ? HONEY : look == pointed ? darker(BLUE, 0.16f) : tab, on ? HONEY_LIP : tabLip, 2);
                write(graphics, name, left + 7, top + 5, on ? INK : PALE);
                left += wide + 4;
            }
            int jar = looksRight() + 22;
            if (jar + 116 < searchLeft() && clear(jar + 110)) {
                loadShown += (weight - loadShown) * Math.min(1.0f, seconds * 6.0f);
                sign(graphics, MARK, jar - 20, 9, HONEY, true);
                Plate.draw(graphics, jar, 10, jar + 58, 24, darker(BLUE, 0.5f), mix(BLUE, KNOB, 0.2f), tabLip, 1);
                int level = jar + 3 + Math.round(52.0f * loadShown);
                for (int y = 12; y < 22; y++) {
                    int wave = Math.round((float) Math.sin(shine * 4.0f + y * 0.9f) * 1.3f * Math.min(1.0f, loadShown * 8.0f));
                    int honey = mix(mix(GOOD, ACCENT, Math.min(1.0f, loadShown * 2.2f)), BAD, Math.max(0.0f, loadShown * 2.2f - 1.2f));
                    if (level + wave > jar + 3) graphics.fill(jar + 3, y, Math.min(jar + 55, level + wave), y + 1, y < 14 ? mix(honey, KNOB, 0.35f) : y > 19 ? darker(honey, 0.2f) : honey);
                }
                write(graphics, minecraft.getFps() + " " + Words.say("honeydusk.screen.fps"), jar + 64, 13, PALE);
            }
        }
        if (keyed == Held.HEAD) {
            int from = keyedHead == SEARCH ? fieldLeft() : keyedHead == MASTER ? masterFrom - 4 : keyedHead == GAME ? gameLeft() : closeLeft(), wide = 20;
            if (keyedHead == SEARCH) wide = searchLeft() + 20 - from;
            if (keyedHead == MASTER) wide = at + 28 - from;
            if (keyedHead < LOOKS.length) {
                from = looksLeft();
                for (int look = 0; look < keyedHead; look++) from += lookWidth(look) + 4;
                wide = lookWidth(keyedHead);
            }
            ring(graphics, from - 2, keyedHead < LOOKS.length ? 4 : 5, from + wide + 2, 29, KNOB);
        }
        pose.popMatrix();

        // the pages, down the left: each a plate in its own pastel, the open one honey and standing out to the right
        int overPage = keyed != Held.NOTHING || grabbed != null || barHeld >= 0.0f ? -1 : pageAt(mouseX, mouseY), navLeft = margin, navRight = margin + navWidth();
        if (overPage != pointedPage) {
            pointedPage = overPage;
            if (overPage >= 0 && overPage != page) Sounds.point();
        }
        if (overPage >= 0) graphics.requestCursor(CursorTypes.POINTING_HAND);
        if (shifts == null || shifts.length != pages.size()) {
            shifts = new Spring[pages.size()];
            for (int index = 0; index < shifts.length; index++) shifts[index] = new Spring();
            shifts[page].at = 6.0f;
        }
        pose.pushMatrix();
        // the swing past the resting place is kept short of the list
        int navSlid = Math.round((sideIn - 1.0f) * (sideIn > 1.0f ? 30.0f : navWidth() + margin + 20));
        pose.translate(navSlid, 0.0f);
        boolean named = navWidth() > 30;
        if (named) {
            write(graphics, Words.say("honeydusk.half.game"), navLeft + 2, pageTop(1) - 13, 0xFFC8EEC4);
            write(graphics, Words.say("honeydusk.half.own"), navLeft + 2, pageTop(ownPages()) - 15, 0xFFFFD696);
        }
        for (int index = 0; index < pages.size(); index++) {
            int y = pageTop(index), pageTint = pages.get(index).tint, pageBottom = y + pageTall(index);
            boolean open = index == page && !seeking(), pointed = index == overPage;
            var shift = shifts[index];
            shift.move(open ? 6.0f : pointed ? 2.0f : 0.0f, seconds, 420.0f, 20.0f);
            // a page's drawing hops under the pointer and when its page is opened
            var hop = hops[index];
            hop.move(pointed ? 1.0f : 0.0f, seconds, 520.0f, 13.0f);
            int hopped = Math.round(Math.max(-1.5f, hop.at) * 3.0f);
            int x0 = navLeft + Math.round(shift.at), x1 = (named ? navRight - 6 : navLeft + 22) + Math.round(shift.at);
            // a page this game goes without sleeps
            boolean sleeps = TOO_OLD && index == packsAt;
            int fill = open ? HONEY : pointed ? mix(pageTint, KNOB, 0.2f) : pageTint;
            if (sleeps) fill = mix(fill, GROUND, open ? 0.25f : pointed ? 0.35f : 0.45f);
            Plate.tinted(graphics, x0, y, x1, pageBottom, fill, open ? HONEY_LIP : darker(pageTint, 0.4f), 2);
            plain = true;
            sign(graphics, pages.get(index).drawing, x0 + 3, y + 2 - hopped, darker(fill, 0.55f), !sleeps && (open || pointed));
            plain = false;
            if (keyed == Held.PAGES && index == page) ring(graphics, x0 - 2, y - 2, x1 + 2, pageBottom + 4, KNOB);
            if (sleeps && (open || pointed)) snore(graphics, x0 + 14, y + 4, KNOB);
            if (index == packsAt && index > 0 && pageTall(index) == 19 && !sleeps || fresh(index)) {
                // a page with something this version brought carries a small rose bead at its corner
                graphics.fill(x1 - 5, y - 2, x1 + 1, y + 4, darker(ROSE, 0.5f));
                graphics.fill(x1 - 4, y - 1, x1, y + 3, ROSE);
                graphics.fill(x1 - 4, y - 1, x1 - 2, y + 1, mix(ROSE, KNOB, 0.6f));
            }
            if (!named) continue;
            String name = Words.say("honeydusk.page." + pages.get(index).name);
            write(graphics, name, x0 + 22, y + 6, INK);
            if (pageBottom > y + 19) {
                String unstable = Words.say("honeydusk.packs.unstable");
                Plate.tinted(graphics, x0 + 21, y + 16, x0 + 29 + written(unstable), y + 28, ROSE, darker(ROSE, 0.45f), 1);
                write(graphics, unstable, x0 + 25, y + 18, INK);
            }
            String count = counts[index];
            if (count != null) {
                // how many of the page's switches are on, small at the plate's end, where the name leaves room for it
                if (x0 + 25 + written(name) < x1 - 5 - written(count)) write(graphics, count, x1 - 5 - written(count), y + 6, darker(fill, 0.6f));
            }
        }

        // the author, at the foot of the pages, where there is room for him
        if (figured()) {
            Author.draw(graphics, navLeft + navWidth() / 2, height - margin, navLeft, navRight, seconds, mouseX, mouseY, navSlid);
        }
        pose.popMatrix();

        // the page: its settings group by group under honey headings, a page comes up into place as it opens
        int listLeft = listLeft(), listTop = listTop(), listRight = listRight(), listBottom = listBottom();
        boolean overBar = barHeld >= 0.0f || overBar(mouseX, mouseY);
        var hovered = grabbed != null ? grabbed : keyed != Held.NOTHING ? keyedRow : barHeld >= 0.0f ? null : rowAt(mouseX, mouseY);
        if (hovered != null && hovered.turns() && keyed == Held.NOTHING) graphics.requestCursor(CursorTypes.POINTING_HAND);
        else if (overBar && keyed == Held.NOTHING) graphics.requestCursor(CursorTypes.RESIZE_NS);
        if (hovered != shownRow) {
            shownRow = hovered;
            shownFor = 0.0f;
            if (hovered != null && grabbed == null) Sounds.point();
        }
        shownFor += seconds;
        graphics.enableScissor(0, HEAD + 6, width, listBottom + 2);
        int order = 0;
        Runnable above = null;
        for (var row : rows) {
            float coming = row.glides ? 1.0f : Math.max(0.0f, Math.min(1.0f, (sincePage - Math.min(20, order++) * 0.01f) / 0.22f));
            row.seen = false;
            row.glideX.move(0.0f, seconds, 260.0f, 25.0f);
            row.glideY.move(0.0f, seconds, 260.0f, 25.0f);
            if (coming <= 0.0f) continue;
            float arrived = 1.0f - (1.0f - coming) * (1.0f - coming) * (1.0f - coming), popped = overshoot(coming);
            int y = listTop + row.top - Math.round(scroll) + Math.round((1.0f - arrived) * 12.0f * pageWay + row.glideY.at);
            int left = listLeft + row.left + Math.round(row.glideX.at), right = left + row.right - row.left, bottom = y + row.height;
            if (bottom <= listTop - 4 || y > listBottom) continue;
            row.seen = true;
            if (row instanceof HeaderRow header) {
                heading(graphics, header, listLeft, y, arrived);
                continue;
            }
            if (row instanceof NoteRow note) {
                noteFace(graphics, note, left, y, right, arrived, seconds);
                continue;
            }
            int shade = row.tint();
            float rest = row.waiting() == null ? 0.0f : 1.0f;
            row.asleep = row.asleep < 0.0f ? rest : row.asleep + (rest - row.asleep) * (1.0f - (float) Math.exp(-seconds * 12.0f));
            // a plate comes up under the pointer and goes down under a press
            boolean pressed = row == grabbed && pulledMost < 5.0f;
            row.lift.move(row != hovered || !row.turns() ? 0.0f : pressed ? -0.5f : 1.0f, seconds, 460.0f, 24.0f);
            row.squash.move(0.0f, seconds, 620.0f, 13.0f);
            row.lifted = Math.max(0.0f, Math.min(1.0f, row.lift.at));
            int up = Math.max(-1, Math.min(3, Math.round(row.lift.at * 2.0f)));
            boolean ringed = keyed == Held.LIST && row == keyedRow;
            if (row.picture() != null) {
                int cardTop = y - up, lip = 2 + up;
                Runnable face = () -> card(graphics, row, left, right, cardTop, lip, shade, arrived, popped, row == hovered, ringed, seconds);
                if (row == grabbed || row.bent && above == null) {
                    if (above != null) above.run();
                    above = face;
                } else {
                    face.run();
                }
                continue;
            }
            up = Math.min(1, up);
            y -= up;
            bottom = y + row.height;
            if (row instanceof PackRow pack) {
                packFace(graphics, pack, left, y, right, bottom, 2 + up, arrived, row == hovered, seconds);
                if (ringed) ring(graphics, left - 2, y - 2, right + 2, bottom + 2 + up, KNOB);
                continue;
            }
            if (row instanceof ShareRow share) {
                shareFace(graphics, share, left, y, right, bottom, 2 + up, arrived, seconds);
                if (ringed) ring(graphics, left - 2, y - 2, right + 2, bottom + 2 + up, KNOB);
                continue;
            }
            rising(graphics, left, y, right, bottom - 2, mix(mix(shade, KNOB, 0.45f), KNOB, 0.3f * row.lifted), darker(shade, 0.45f), 2 + up, arrived);
            boolean two = stacked && row.reading() != null;
            int middle = (y + bottom - 2) / 2, ink = risen(mix(row.lit() ? INK : mix(INK, shade, 0.3f), shade, 0.35f * row.asleep), arrived);
            graphics.enableScissor(left, y, right - 6 - row.controlWidth() - 4, bottom);
            write(graphics, row.name(), left + 6, two ? middle - 10 : middle - 4, ink);
            if (two) write(graphics, row.reading(), left + 6, middle + 2, risen(mix(darker(shade, 0.62f), INK, 0.35f), arrived));
            graphics.disableScissor();
            if (arrived > 0.6f) row.drawControl(graphics, right - 6 - row.controlWidth(), middle, right - 6, row == hovered, seconds);
            if (ringed) ring(graphics, left - 2, y - 2, right + 2, bottom + 2 + up, turning ? HONEY : KNOB);
        }
        if (above != null) above.run();
        graphics.disableScissor();
        float most = mostScroll();
        // nothing is dimmed at the top while a row rests there
        float past = Math.min(1.0f, Math.max(0.0f, scroll - stopUpTo(scroll) - 1.0f) / 10.0f);
        if (past > 0.0f) graphics.fillGradient(listLeft - 6, HEAD + 5, width - margin, HEAD + 22, faded(GROUND, 0.95f * past), faded(GROUND, 0.0f));
        if (scroll < most - 1.0f) graphics.fillGradient(listLeft - 6, listBottom - 16, width - margin, listBottom + 2, faded(GROUND, 0.0f), faded(GROUND, 0.95f));
        if (most > 0.0f) {
            // a groove with a small plate in it that can be dragged
            int from = listTop + barTop(), tall = barTall(), hue = seeking() ? HONEY : tint;
            graphics.fill(listRight + 7, listTop, listRight + 13, listBottom, INK);
            graphics.fill(listRight + 8, listTop + 1, listRight + 12, listBottom - 1, mix(GROUND, GROOVE, 0.45f));
            Plate.tinted(graphics, listRight + 6, from, listRight + 14, from + tall - 2, overBar ? mix(hue, KNOB, 0.35f) : hue, darker(hue, 0.45f), 2);
        }
        if (seeking() && rows.isEmpty()) {
            String none = Words.say("honeydusk.screen.nothing_found");
            int wide = written(none) + 20, from = (listLeft + listRight - wide) / 2;
            Plate.draw(graphics, from, listTop + 30, from + wide, listTop + 50, CREAM, KNOB, 0xFFC8A88C, 2);
            write(graphics, none, from + 10, listTop + 36, INK);
        }

        sparks(graphics, seconds);
        boolean offerHover = keyed == Held.NOTHING && overOffer(mouseX, mouseY);
        if (offerHover) graphics.requestCursor(CursorTypes.POINTING_HAND);
        if (shownRow != null && grabbed == null && !turning && !shownRow.told && !offerHover) about(graphics, shownRow, shownRow.tint(), shownRow.picture() != null);
        else if (restartNeeded) {
            // a change that waits for a restart is told in a honey plate at the page's foot
            String told = Words.say("honeydusk.screen.restart_to_finish");
            int wide = written(told) + 14;
            Plate.tinted(graphics, listRight - wide, listBottom - 16, listRight, listBottom - 2, HONEY, HONEY_LIP, 2);
            write(graphics, told, listRight - wide + 7, listBottom - 12, INK);
        }
        offer(graphics, offerHover, seconds);
    }

    private int barTall() {
        int track = listBottom() - listTop();
        return Math.max(20, Math.round(track * track / (track + mostScroll())));
    }

    private int barTop() { return mostScroll() <= 0.0f ? 0 : Math.round((listBottom() - listTop() - barTall()) * scroll / mostScroll()); }

    private boolean overBar(double x, double y) {
        return mostScroll() > 0.0f && x >= listRight() + 4 && x < listRight() + 16 && y >= listTop() && y < listBottom();
    }

    // whether a page has a switch this version brought
    private boolean fresh(int index) {
        var known = pages.get(index).switches;
        if (known != null) for (var each : known) if (FRESH.contains(each.key)) return true;
        return false;
    }

    // a group's name on a honey plate over the middle of its rows, with dots running out to either side
    private void heading(GuiGraphicsExtractor graphics, HeaderRow header, int listLeft, int y, float arrived) {
        String count = header.all > 0 ? header.on + "/" + header.all : "";
        if (written(header.name()) + written(count) + 20 > header.right - header.left) count = "";
        int wide = written(header.name()) + 14 + (count.isEmpty() ? 0 : written(count) + 6), plateLeft = listLeft + header.middle - wide / 2;
        // a line of less than four dots says nothing
        if (plateLeft - listLeft - header.left >= 24) {
            Plate.dots(graphics, listLeft + header.left + 4, plateLeft - 6, y + 6, faded(header.tint(), arrived), true);
            Plate.dots(graphics, plateLeft + wide + 6, listLeft + header.right - 4, y + 6, faded(HONEY, arrived), false);
        }
        rising(graphics, plateLeft, y, plateLeft + wide, y + 14, HONEY, HONEY_LIP, 2, arrived);
        int at = plateLeft + 7 + write(graphics, header.name(), plateLeft + 7, y + 3, risen(INK, arrived));
        if (!count.isEmpty()) write(graphics, count, at + 6, y + 3, risen(darker(HONEY, 0.6f), arrived));
    }

    // a card as it moves: it pops up as its page opens, wobbles as it is pointed at and bends as it is pulled
    private void card(GuiGraphicsExtractor graphics, Row row, int left, int right, int y, int lip, int tint, float arrived, float popped, boolean hovered, boolean ringed, float seconds) {
        var pose = graphics.pose();
        int plateBottom = y + row.height - 2;
        spring(row, row.bright() ? 1.0f : 0.0f, seconds);
        float middleX = (left + right) / 2.0f, middleY = (y + plateBottom) / 2.0f;
        float size = 0.5f + 0.5f * popped, flat = row.squash.at * 0.11f, turn = row.lift.speed * 0.0022f + row.squash.speed * 0.0012f;
        // what is left of a wobble too small to see is dropped, so a card at rest stands on whole pixels
        if (Math.abs(flat) < 0.004f) flat = 0.0f;
        if (Math.abs(turn) < 0.0015f) turn = 0.0f;
        boolean wobbly = row.bent = row.jelly(seconds, row == grabbed && pulledMost >= 5.0f);
        row.gleamed = hovered && !wobbly ? row.gleamed + seconds : 0.0f;
        pose.pushMatrix();
        pose.translate(middleX, middleY);
        pose.rotate(turn);
        pose.scale(size * (1.0f - flat * 0.6f), size * (1.0f + flat));
        pose.translate(-middleX, -middleY);
        if (!wobbly) {
            if (row.lifted > 0.04f) {
                // a glow in the page's colour gathers round the card under the pointer
                for (int ring = 3; ring >= 2; ring--) soft(graphics, left - ring, y - ring, right + ring, plateBottom + lip + ring, faded(tint, 0.12f * row.lifted * (4 - ring)));
            }
            cardFace(graphics, row, left, right, y, lip, tint, arrived, hovered, seconds);
            if (ringed) ring(graphics, left - 2, y - 2, right + 2, plateBottom + lip + 2, KNOB);
            pose.popMatrix();
            return;
        }
        // pulled, the whole card bends as a slab of jelly: it is cut across into bands, each carried by its own spring
        // and slanted to meet the next, and a band drawn out grows thinner as one pressed together grows fatter
        float tall = row.height;
        for (int band = 0; band < BANDS; band++) {
            float top = y + tall * band / BANDS, bottom = y + tall * (band + 1) / BANDS;
            float fromX = row.jellyX[band].at, toX = row.jellyX[band + 1].at, fromY = row.jellyY[band].at, toY = row.jellyY[band + 1].at;
            float slant = (toX - fromX) / (bottom - top), stretch = Math.max(0.2f, (bottom - top + toY - fromY) / (bottom - top));
            float thin = (float) Math.min(1.25, 1.0 / Math.sqrt(stretch));
            pose.pushMatrix();
            pose.mul(new org.joml.Matrix3x2f(thin, 0.0f, slant, stretch, fromX - slant * top + middleX * (1.0f - thin), top + fromY - stretch * top));
            // each band reaches a unit into its neighbours, so no seam opens where the clipping rounds
            graphics.enableScissor(left - 80, (int) Math.floor(top) - 1, right + 80, (int) Math.ceil(bottom) + 1);
            // the first band moves the picture on for all of them
            cardFace(graphics, row, left, right, y, lip, tint, arrived, hovered, band == 0 ? seconds : 0.0f);
            graphics.disableScissor();
            pose.popMatrix();
        }
        pose.popMatrix();
    }

    // the card itself: a plate in the page's pastel, its picture set in a darker frame, its name under it and its switch on a tag at the top,
    // a broad one has its picture at its left and tells beside it what it does
    private void cardFace(GuiGraphicsExtractor graphics, Row row, int left, int right, int y, int lip, int tint, float arrived, boolean hovered, float seconds) {
        boolean dressed = row instanceof LookRow;
        int plateBottom = y + row.height - 2, tall = dressed ? lookTall : row.broad ? row.height - 8 : pictureTall;
        int wide = row.broad ? Math.min(Math.round(tall * PICTURE_WIDTH / (float) PICTURE_HEIGHT), (right - left) * 3 / 5) : right - left - 6;
        int pictureLeft = left + 3, pictureRight = pictureLeft + wide, pictureTop = y + 3, pictureBottom = pictureTop + tall;
        float worn = dressed ? Math.max(0.0f, Math.min(1.0f, row.slid)) : 0.0f;
        int plate = mix(tint, HONEY, worn), plateLip = mix(darker(tint, 0.45f), HONEY_LIP, worn);
        rising(graphics, left, y, right, plateBottom, mix(plate, KNOB, 0.2f * row.lifted), plateLip, lip, arrived);
        graphics.fill(pictureLeft - 1, pictureTop - 1, pictureRight + 1, pictureBottom + 1, risen(darker(plate, 0.4f), arrived));
        int light = Math.round(255.0f * arrived);
        if (arrived < 1.0f || !living.draw(graphics, row.picture(), pictureLeft, pictureTop, wide, tall, grain, hovered, parted(row, pictureLeft, wide), light, seconds)) {
            var shows = pictures.at(row.picture(), wide * grain, tall * grain);
            // the frame shows the page's own colour until the picture has been read, then the picture comes up over it
            float read = shows.name == null ? 0.0f : Math.min(1.0f, (Util.getMillis() - shows.since) / 160.0f);
            if (read < 1.0f) graphics.fillGradient(pictureLeft, pictureTop, pictureRight, pictureBottom, risen(darker(tint, 0.35f), arrived), risen(darker(tint, 0.55f), arrived));
            if (shows.name != null) graphics.blit(GuiPipeline.TEXTURED, shows.name, pictureLeft, pictureTop, 0.0f, 0.0f, wide, tall, wide, tall, wide, tall, Math.round(255.0f * read) << 24 | light << 16 | light << 8 | light);
        }
        if (row.gleamed > 0.0f && row.gleamed < 0.5f) {
            // a slanted band of light runs across the picture once
            int run = Math.round((wide + tall) * row.gleamed / 0.5f) - tall / 2;
            for (int step = 0; step < 8; step++) {
                int from = Math.max(pictureLeft, pictureLeft + run + (7 - step) * tall / 16), to = Math.min(pictureRight, from + 14);
                if (to > from) graphics.fill(from, pictureTop + tall * step / 8, to, pictureTop + tall * (step + 1) / 8, faded(0xFFFFFFFF, 0.22f * (1.0f - row.gleamed / 0.5f)));
            }
        }
        // a switched-off picture sinks into the dark and comes up again while it is looked at
        float dimmed = dressed ? 0.0f : Math.max(0.55f * (1.0f - Math.max(0.0f, Math.min(1.0f, row.slid))), 0.4f * row.asleep) * (1.0f - 0.9f * row.lifted);
        if (dimmed > 0.01f) graphics.fill(pictureLeft, pictureTop, pictureRight, pictureBottom, faded(GROUND, dimmed * arrived));
        graphics.fill(pictureLeft + 2, pictureTop, pictureRight - 2, pictureTop + 1, faded(0xFFFFFFFF, 0.22f * arrived));
        if (dressed) {
            lookFace(graphics, (LookRow) row, left, right, pictureRight, pictureTop, pictureBottom, plate, arrived, worn);
            return;
        }
        String value = row.value();
        // the switch stands on a tag at the picture's corner, honey once it is on
        int tagRight = pictureRight - 3, tagLeft = tagRight - (value == null ? 30 : Math.max(24, written(value) + 10)), tagTop = pictureTop + 3;
        if (arrived > 0.6f) {
            float on = Math.max(0.0f, Math.min(1.0f, row.slid));
            // what waits for another switch keeps its place but not its honey
            int pale = mix(tint, KNOB, 0.35f), paleLip = darker(tint, 0.45f);
            boolean rests = row instanceof PressRow && !row.lit();
            float honey = (value == null ? on : rests ? 0.0f : 1.0f) * (1.0f - row.asleep);
            Plate.tinted(graphics, tagLeft, tagTop, tagRight, tagTop + 14, mix(pale, HONEY, honey), mix(paleLip, HONEY_LIP, honey), 1);
            if (row.lacks() != null) padlock(graphics, (tagLeft + tagRight) / 2, tagTop + 7, darker(tint, 0.6f));
            else if (value == null) lever(graphics, tagLeft + 3, tagTop + 7, row.slid, row.sliding, hovered, row.asleep);
            else write(graphics, value, (tagLeft + tagRight - written(value)) / 2, tagTop + 3, rests ? mix(INK, pale, 0.25f) : INK);
            if (page != 0 && FRESH.contains(row.picture()) || seeking() && FRESH.contains(row.picture())) {
                String fresh = Words.say("honeydusk.screen.fresh");
                Plate.tinted(graphics, pictureLeft + 3, pictureTop + 3, pictureLeft + 11 + written(fresh), pictureTop + 17, ROSE, darker(ROSE, 0.45f), 1);
                write(graphics, fresh, pictureLeft + 7, pictureTop + 6, INK);
            }
            if (row.burst) {
                row.burst = false;
                burst(tagLeft + 21, tagTop + 7, tint);
            }
        }
        String note = row.lacks() != null ? row.lacks() : row.waiting() == null ? row.partly() : null;
        if (note != null) noted(graphics, note, pictureLeft, pictureRight, pictureTop + 19, pictureBottom, tint, arrived);
        int ink = risen(row.bright() && row.asleep < 0.5f ? INK : mix(INK, tint, 0.25f), arrived);
        if (row.broad) {
            beside(graphics, row, pictureRight + 8, right - 5, y + 5, plateBottom - 3, tint, ink, arrived);
            return;
        }
        for (int line = 0; line < Math.min(2, row.lines.size()); line++) write(graphics, row.lines.get(line), pictureLeft + 1, pictureBottom + 4 + line * 10, ink);
    }

    // what the game lacks for a switch, on a plate over the foot of its picture
    private void noted(GuiGraphicsExtractor graphics, String words, int left, int right, int top, int bottom, int tint, float arrived) {
        var lines = Type.BODY.wrap(words, right - left - 16);
        // on a small picture only as many whole sentences stand as have room
        for (int end = words.lastIndexOf(". "); end > 0 && lines.size() * 10 + 12 > bottom - top; end = words.lastIndexOf(". ")) lines = Type.BODY.wrap(words = words.substring(0, end), right - left - 16);
        int tall = lines.size() * 10 + 7, from = Math.max(top, bottom - tall - 5);
        Plate.tinted(graphics, left + 3, from, right - 3, from + tall, risen(mix(tint, KNOB, 0.45f), arrived), risen(darker(tint, 0.45f), arrived), 2);
        for (int line = 0; line < lines.size(); line++) write(graphics, lines.get(line), (left + right - written(lines.get(line))) / 2, from + 4 + line * 10, risen(INK, arrived));
    }

    private static void padlock(GuiGraphicsExtractor graphics, int middle, int y, int color) {
        graphics.fill(middle - 3, y - 5, middle + 3, y - 4, color);
        graphics.fill(middle - 4, y - 4, middle - 2, y - 1, color);
        graphics.fill(middle + 2, y - 4, middle + 4, y - 1, color);
        graphics.fill(middle - 5, y - 1, middle + 5, y + 5, color);
        graphics.fill(middle - 1, y + 1, middle + 1, y + 3, KNOB);
    }

    private int pointerX;

    // where the line in a card's picture is to stand: under the pointer, at one side right after a press, and running slowly to and fro where no pointer says
    private float parted(Row row, int left, int wide) {
        if (row.pressedAt != Integer.MIN_VALUE && Math.abs(pointerX - row.pressedAt) > 3) row.pressedAt = Integer.MIN_VALUE;
        if (row.pressedAt != Integer.MIN_VALUE) return row.bright() ? 0.0f : 1.0f;
        if (keyed == Held.NOTHING && pointerX >= left - 3 && pointerX <= left + wide + 3) return Math.max(0.0f, Math.min(1.0f, (pointerX - left) / (float) wide));
        return 0.5f - 0.36f * (float) Math.sin(shownFor * 1.5f);
    }

    // what a broad card tells beside its picture: its name, large where all the rest still has room, what it costs, what it waits for and what it does
    private void beside(GuiGraphicsExtractor graphics, Row row, int from, int to, int top, int bottom, int tint, int ink, float arrived) {
        String waits = needs(row);
        boolean told = waits != null && written(waits) + 12 <= to - from;
        int under = (row.cost() == null ? 0 : 14) + (told ? 18 : 0);
        if (row.besideWide != to - from || row.besideTall != bottom - top - under) {
            row.besideWide = to - from;
            row.besideTall = bottom - top - under;
            row.says = Type.BODY.wrap(row.about(), row.besideWide);
            row.title = Type.TITLE.wrap(row.name(), row.besideWide);
            boolean fits = row.title.size() * 18 + 1 + row.says.size() * 10 <= row.besideTall;
            for (String each : row.title) fits &= Type.TITLE.width(each) <= row.besideWide;
            if (!fits) row.title = null;
            row.lines = Type.BODY.wrap(row.name(), row.besideWide);
        }
        int line = top;
        if (row.title != null) {
            for (String each : row.title) {
                Type.TITLE.draw(graphics, each, from, line - 1, ink);
                line += 18;
            }
            line++;
        } else {
            for (String each : row.lines) {
                write(graphics, each, from, line, ink);
                line += 10;
            }
            line += 3;
        }
        int quiet = risen(darker(tint, 0.62f), arrived);
        if (row.cost() != null) {
            cost(graphics, row.cost(), from, line, darker(tint, 0.3f), 1.0f, arrived);
            String costs = costs(row, false);
            if (28 + written(costs) <= to - from) write(graphics, costs, from + 28, line + 1, quiet);
            line += 14;
        }
        if (told) {
            Plate.tinted(graphics, from, line, from + written(waits) + 12, line + 13, risen(mix(ROSE, KNOB, 0.25f), arrived), risen(darker(ROSE, 0.4f), arrived), 1);
            write(graphics, waits, from + 6, line + 3, risen(INK, arrived));
            line += 18;
        }
        int shown = Math.min(Math.max(0, (bottom - line + 2) / 10), row.says.size());
        for (int each = 0; each < shown; each++) {
            String text = row.says.get(each);
            // what is cut short ends on a whole word and says so, the plate under the pointer has the rest
            if (each == shown - 1 && shown < row.says.size()) {
                text = text.replaceAll("[ .,]+$", "");
                while (text.contains(" ") && written(text + "...") > to - from) text = text.substring(0, text.lastIndexOf(' ')).replaceAll("[ .,]+$", "");
                while (!text.isEmpty() && written(text + "...") > to - from) text = text.substring(0, text.length() - 1);
                text += "...";
            }
            write(graphics, text, from, line + each * 10, ink);
        }
        row.told = shown == row.says.size() && (waits == null || told);
    }

    // under the picture of a look: its name, what it costs and what it is for, the worn one has a tick at its corner
    private void lookFace(GuiGraphicsExtractor graphics, LookRow row, int left, int right, int pictureRight, int pictureTop, int pictureBottom, int plate, float arrived, float worn) {
        int middle = (left + right) / 2, ink = risen(INK, arrived), quiet = risen(darker(plate, 0.62f), arrived), line = pictureBottom + 5;
        int named = (int) Math.ceil(Type.TITLE.width(row.name()));
        Type.TITLE.draw(graphics, row.name(), middle - (named - 2) / 2, line, ink);
        line += 19;
        String costs = costs(row.cost());
        int from = middle - (costApart ? 22 : 28 + written(costs)) / 2;
        cost(graphics, row.cost(), from, line, darker(plate, 0.3f), 1.0f, arrived);
        if (costApart) line += 11;
        write(graphics, costs, costApart ? middle - written(costs) / 2 : from + 28, line + 1, quiet);
        line += 16;
        for (int each = 0; each < row.lines.size(); each++) write(graphics, row.lines.get(each), middle - written(row.lines.get(each)) / 2, line + each * 10, ink);
        row.told = true;
        if (worn < 0.05f || arrived < 0.6f) return;
        int size = Math.round(16.0f * overshoot(worn)), x = pictureRight - 11 - size / 2, y = pictureTop + 11 - size / 2;
        Plate.tinted(graphics, x, y, x + size, y + size, HONEY, HONEY_LIP, 1);
        if (size < 12) return;
        tick(graphics, x + 4, y + 3);
    }

    // three drops, as many of them full as a thing costs
    private static void cost(GuiGraphicsExtractor graphics, Cost cost, int x, int y, int empty, float clear, float arrived) {
        int color = cost == Cost.HIGH ? BAD : cost == Cost.MEDIUM ? WARN : cost == Cost.LOW ? GOOD : empty;
        for (int drop = 0; drop < 3; drop++) {
            int left = x + drop * 8, filled = faded(risen(drop < cost.ordinal() ? color : empty, arrived), clear);
            graphics.fill(left + 2, y, left + 4, y + 2, filled);
            pill(graphics, left, y + 2, left + 6, y + 9, filled);
        }
    }

    private static String costs(Cost cost) {
        return Words.say(switch (cost) {
            case NONE -> "honeydusk.screen.costs_nothing";
            case LOW -> "honeydusk.screen.light";
            case MEDIUM -> "honeydusk.screen.medium_cost";
            case HIGH -> "honeydusk.screen.heavy";
        });
    }

    // the same for a row, in milliseconds where its switch was measured, with how sure that is where there is room for it
    private static String costs(Row row, boolean full) {
        String measured = row instanceof SwitchRow ? honeydusk.budget.Costs.words(row.picture(), full) : null;
        return measured == null ? costs(row.cost()) : measured;
    }

    // what keeps a row's switch from showing, in words, or null
    private static String needs(Row row) {
        String waits = row.waiting();
        // what the game lacks stands on the row itself
        if (waits == null || row.lacks() != null) return null;
        if (waits.equals("fast-shaders")) return Words.say("honeydusk.screen.rests");
        if (waits.equals("sodium") || waits.equals("iris") || waits.equals("pack")) return Words.say("honeydusk.screen.rests_" + waits);
        return Words.say("honeydusk.screen.waits") + " " + (waits.equals("visuals") ? Words.say("honeydusk.screen.visuals") : Words.say("honeydusk.option." + waits));
    }

    // what the row under the pointer does, on a cream plate that comes up beside it after a moment
    private void about(GuiGraphicsExtractor graphics, Row row, int tint, boolean pictured) {
        // a picture that has just come alive is watched for a while before words come up beside it
        float risen = Math.max(0.0f, Math.min(1.0f, (shownFor - (pictured ? 0.55f : 0.3f)) / 0.15f));
        if (risen <= 0.0f) return;
        int listLeft = listLeft(), listTop = listTop(), listRight = listRight(), listBottom = listBottom();
        String waits = needs(row), cost = row.cost() == null ? null : costs(row, true);
        // as wide as the row, and wider where its name or what it waits for needs it
        int least = Math.max(Math.min(330, (int) Type.TITLE.width(row.name()) + 14), Math.max(waits == null ? 0 : written(waits) + 28, cost == null ? 0 : written(cost) + 46));
        int wide = Math.min(listRight - listLeft, Math.max(Math.max(230, Math.min(300, row.right - row.left)), least)), room = wide - 14;
        var name = Type.TITLE.wrap(row.name(), room);
        boolean large = true;
        for (String each : name) large &= Type.TITLE.width(each) <= room;
        if (!large) name = broken(row.name(), room);
        int nameTall = large ? 18 : 11;
        // a button changes nothing by itself
        boolean door = row instanceof DoorRow || row instanceof PressRow;
        String takes = door ? "" : restartNeeded ? Words.say("honeydusk.screen.restart_to_finish") : switch (row.takes()) {
            case NOTHING -> Words.say("honeydusk.screen.takes_effect_at_once");
            case LAND -> Words.say("honeydusk.screen.the_land_is_drawn_again_on");
            case SHADERS -> Words.say("honeydusk.screen.shaders_are_read_again_on_closing");
            case RESTART -> Words.say("honeydusk.screen.takes_a_restart_of_the_game");
        };
        int costWide = cost == null ? 0 : 28 + written(cost) + 10, takesWide = written(takes) + 14;
        boolean apart = cost != null && costWide + takesWide > room;
        String about = row.about().isEmpty() ? Words.say("honeydusk.screen.one_of_the_games_own_options") : row.about();
        var told = Type.BODY.wrap(about, room);
        String[] hints = !pictured || !row.turns() ? new String[0] : door ? new String[] {"pull"} : new String[] {"click", "pull"};
        int hinted = 0;
        for (String hint : hints) hinted += written(Words.say("honeydusk.hint." + hint + ".key")) + 16 + written(Words.say("honeydusk.hint." + hint)) + 12;
        // the hints share a line where it holds them, else each has its own
        boolean stacked = hinted - 12 > room;
        int lines = Math.min(10, told.size()), tall = 7 + 1 + nameTall * name.size() + (door ? 0 : 16 * (apart ? 2 : 1) + 5) + lines * 10 + (waits == null ? 0 : 19) + (hints.length == 0 ? 0 : (stacked ? 16 : 0) + 19) + 5;
        int rowTop = listTop + row.top - Math.round(scroll), rowBottom = rowTop + row.height;
        int top = rowBottom + 4 + tall + 2 <= listBottom ? rowBottom + 4 : rowTop - 7 - tall;
        int left = Math.max(listLeft, Math.min(listRight - wide, listLeft + row.left));
        if (top < listTop) {
            // where there is no room under it or over it, the plate stands beside the row
            int beside = listLeft + row.right + 6, before = listLeft + row.left - 6 - wide;
            if (beside + wide <= listRight) left = beside;
            else if (before >= listLeft) left = before;
        }
        top = Math.max(listTop, Math.min(listBottom - tall - 2, top));
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(0.0f, Math.round((1.0f - overshoot(risen)) * 6.0f));
        Plate.draw(graphics, left, top, left + wide, top + tall, faded(CREAM, risen), faded(KNOB, risen), faded(0xFFC8A88C, risen), 2);
        int x = left + 7, line = top + 7, words = faded(INK, risen), soft = faded(0xFF6A5A78, risen);
        for (String each : name) {
            (large ? Type.TITLE : Type.BODY).draw(graphics, each, x, line, words);
            line += nameTall;
        }
        line++;
        if (cost != null) {
            cost(graphics, row.cost(), x, line + 2, 0xFFE2D2BE, risen, 1.0f);
            write(graphics, cost, x + 28, line + 3, soft);
            if (apart) line += 16;
        }
        boolean grave = restartNeeded || row.takes() == Takes.RESTART;
        int takesLeft = apart || cost == null ? x : left + wide - 7 - takesWide;
        if (!door) {
            Plate.tinted(graphics, takesLeft, line, takesLeft + takesWide, line + 13, faded(grave ? HONEY : mix(tint, KNOB, 0.45f), risen), faded(grave ? HONEY_LIP : darker(tint, 0.3f), risen), 1);
            write(graphics, takes, takesLeft + 7, line + 3, words);
            line += 21;
        }
        if (waits != null) {
            // what it needs before it shows, on a rose plate
            Plate.tinted(graphics, x, line - 2, x + written(waits) + 14, line + 11, faded(mix(ROSE, KNOB, 0.25f), risen), faded(darker(ROSE, 0.4f), risen), 1);
            write(graphics, waits, x + 7, line + 1, words);
            line += 19;
        }
        for (int each = 0; each < lines; each++) write(graphics, told.get(each), x, line + each * 10, words);
        // what the hand can do with a card, each on the key that does it
        int hintAt = x, hintTop = line + lines * 10 + 4;
        for (String hint : hints) {
            String cap = Words.say("honeydusk.hint." + hint + ".key"), does = Words.say("honeydusk.hint." + hint);
            Plate.tinted(graphics, hintAt, hintTop, hintAt + written(cap) + 10, hintTop + 12, faded(mix(tint, KNOB, 0.45f), risen), faded(darker(tint, 0.3f), risen), 1);
            write(graphics, cap, hintAt + 5, hintTop + 2, words);
            hintAt += written(cap) + 16;
            hintAt += write(graphics, does, hintAt, hintTop + 2, soft) + 12;
            if (stacked) {
                hintAt = x;
                hintTop += 16;
            }
        }
        pose.popMatrix();
    }

    // running text in lines that are cut inside a word where it is longer than a line
    private static List<String> broken(String text, int room) {
        var lines = new ArrayList<String>();
        for (String each : Type.BODY.wrap(text, room)) {
            while (written(each) > room) {
                int kept = each.length() - 1;
                while (kept > 1 && written(each.substring(0, kept)) > room) kept--;
                lines.add(each.substring(0, kept));
                each = each.substring(kept);
            }
            lines.add(each);
        }
        return lines;
    }

    // where along its control a row is touched
    private double across(Row row, double x) { return x - (listLeft() + row.right - 6 - row.controlWidth()); }

    private void press(Row row, double across, int button) {
        row.click(across, button);
        row.pressedAt = pointerX;
        row.squash.speed -= row.picture() == null ? 6.0f : 11.0f;
        if (row.picture() == null) return;
        row.quiver(34.0f);
        Sounds.tap();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        double x = event.x() / fit, y = event.y() / fit;
        keyed = Held.NOTHING;
        keyedRow = null;
        turning = false;
        if (overOffer(x, y)) {
            takeBack();
            return true;
        }
        int overPage = pageAt(x, y);
        if (overPage >= 0) {
            if (overPage != page || seeking()) {
                showPage(overPage);
                Sounds.page();
            }
            return true;
        }
        if (figured() && Author.over(x, y, margin() + navWidth() / 2, height - margin())) {
            Author.poke();
            Sounds.hello();
            burst(margin() + navWidth() / 2.0f, height - margin() - Author.TALL * 0.6f, ACCENT);
            return true;
        }
        int part = headAt(x, y);
        if (part >= 0) {
            // an open field folds up only at its own cross
            if (part != SEARCH || sought == null || x >= searchLeft() + 3) press(part);
            return true;
        }
        if (overBar(x, y)) {
            double within = y - listTop() - barTop();
            barHeld = within >= 0.0 && within < barTall() ? (float) within : barTall() / 2.0f;
            dragBar(y);
            return true;
        }
        var row = rowAt(x, y);
        if (row == null) return super.mouseClicked(event, doubled);
        if (!row.turns()) return true;
        grabbed = row;
        grabX = x;
        grabY = y;
        pulledMost = 0.0f;
        squelched = 0;
        grabButton = event.button();
        row.heldAt = (float) Math.max(0.0, Math.min(1.0, (y - (listTop() + row.top - scroll)) / (double) row.height));
        if (row.picture() == null) press(row, across(row, x), grabButton);
        return true;
    }

    private void dragBar(double y) {
        int free = listBottom() - listTop() - barTall();
        if (free > 0) scroll = scrollGoal = Math.max(0.0f, Math.min(1.0f, (float) (y - listTop() - barHeld) / free)) * mostScroll();
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        double x = event.x() / fit, y = event.y() / fit;
        if (barHeld >= 0.0f) {
            dragBar(y);
            return true;
        }
        if (grabbed == null) return super.mouseDragged(event, dx, dy);
        if (grabbed.picture() == null) {
            // a row pressed at its name is not slid
            if (across(grabbed, grabX) >= 0.0) grabbed.drag(across(grabbed, x));
            return true;
        }
        // the further it is pulled the harder it holds back, and it never comes away altogether
        grabbed.pullX.at = (float) (70.0 * Math.tanh((x - grabX) / 90.0));
        grabbed.pullY.at = (float) (48.0 * Math.tanh((y - grabY) / 70.0));
        grabbed.pullX.speed = grabbed.pullY.speed = 0.0f;
        float pulled = (float) Math.hypot(grabbed.pullX.at, grabbed.pullY.at);
        pulledMost = Math.max(pulledMost, pulled);
        if ((int) (pulled / 13.0f) != squelched) {
            squelched = (int) (pulled / 13.0f);
            Sounds.stretch(pulled / 100.0f);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        barHeld = -1.0f;
        if (grabbed == null) return super.mouseReleased(event);
        var row = grabbed;
        grabbed = null;
        noted = null;
        if (row.picture() == null) {
            row.release();
            return true;
        }
        if (pulledMost < 5.0f) press(row, 0.0, grabButton);
        else {
            Sounds.snap(Math.min(1.0f, pulledMost / 100.0f));
            if (pulledMost > 62.0f) Author.remark("slime");
        }
        row.pullX.at = row.pullY.at = 0.0f;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double across, double along) {
        // a notch of the wheel goes on to the next row, a pad rolls freely
        if (Math.abs(along) < 0.9) scrollTo(scrollGoal - (float) along * 40.0f);
        else scrollTo(along < 0.0 ? stopFrom(scrollGoal + 36.0f) : stopUpTo(scrollGoal - 36.0f));
        return true;
    }

    private void scrollTo(float where) {
        float most = mostScroll(), goal = Math.max(0.0f, Math.min(most, where));
        if (goal != scrollGoal) Sounds.roll(most > 0.0f ? goal / most : 0.0f);
        else if (most > 0.0f) Sounds.end();
        scrollGoal = goal;
        stillFor = 0.0f;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        // the key that opens the field may also hand over its own sign
        if (sought != null && sought.isEmpty() && !Character.isLetterOrDigit(event.codepoint())) return true;
        if (sought == null || !Character.isLetterOrDigit(event.codepoint()) && (keyed != Held.NOTHING || event.codepoint() < ' ')) return super.charTyped(event);
        keyed = Held.NOTHING;
        if (sought.length() < 40) look((sought + Character.toString(event.codepoint())).stripLeading());
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == InputConstants.KEY_F && event.hasControlDown() || key == InputConstants.KEY_SLASH && sought == null) {
            if (sought == null) press(SEARCH);
            keyed = Held.NOTHING;
            return true;
        }
        if (key == InputConstants.KEY_Z && event.hasControlDown()) {
            takeBack();
            return true;
        }
        if (event.isEscape() && turning) {
            turning = false;
            return true;
        }
        if (event.isEscape() && sought != null) {
            press(SEARCH);
            return true;
        }
        if (key == InputConstants.KEY_PAGEUP || key == InputConstants.KEY_PAGEDOWN) {
            float leaf = listBottom() - listTop() - 40;
            scrollTo(key == InputConstants.KEY_PAGEUP ? stopUpTo(scrollGoal - leaf) : stopUpTo(scrollGoal + leaf));
            return true;
        }
        if (sought != null && keyed == Held.NOTHING) {
            if (key == InputConstants.KEY_BACKSPACE) {
                if (!sought.isEmpty()) look(event.hasControlDown() ? "" : sought.substring(0, sought.offsetByCodePoints(sought.length(), -1)));
                return true;
            }
            if (event.isPaste()) {
                String pasted = (sought + minecraft.keyboardHandler.getClipboard()).replaceAll("\\p{Cntrl}", " ");
                look(pasted.substring(0, Math.min(40, pasted.length())));
                return true;
            }
            if (event.isDown() || event.isConfirmation()) {
                take(Held.LIST);
                return true;
            }
            // letters and spaces belong to the field
            if (!event.isCycleFocus()) return super.keyPressed(event);
        }
        if (key == InputConstants.KEY_HOME || key == InputConstants.KEY_END) {
            scrollTo(key == InputConstants.KEY_HOME ? 0.0f : mostScroll());
            return true;
        }
        if (event.isCycleFocus()) {
            // round the three parts of the screen: the pages, the list, the banner
            int way = event.hasShiftDown() ? 2 : 1, at = keyed == Held.LIST ? 1 : keyed == Held.HEAD ? 2 : keyed == Held.PAGES ? 0 : way == 1 ? 2 : 0;
            var parts = new Held[] {Held.PAGES, Held.LIST, Held.HEAD};
            int next = (at + way) % 3;
            if (parts[next] == Held.LIST && rows.stream().noneMatch(Row::turns)) next = (next + way) % 3;
            take(parts[next]);
            return true;
        }
        int across = event.isLeft() ? -1 : event.isRight() ? 1 : 0, along = event.isUp() ? -1 : event.isDown() ? 1 : 0;
        if (across != 0 || along != 0) {
            step(across, along);
            return true;
        }
        if (event.isSelection()) {
            if (keyed == Held.HEAD) press(keyedHead);
            else if (keyed == Held.PAGES) take(Held.LIST);
            else if (keyedRow != null && keyedRow.reading() != null) {
                turning = !turning;
                Sounds.press();
            } else if (keyedRow != null) press(keyedRow, -1.0, event.hasShiftDown() ? RIGHT : LEFT);
            return true;
        }
        if ((key == InputConstants.KEY_BACKSPACE || key == InputConstants.KEY_DELETE) && keyedRow instanceof TuneRow tuned) {
            tuned.standard();
            return true;
        }
        return super.keyPressed(event);
    }

    // hands the keyboard to a part of the screen
    private void take(Held part) {
        keyed = part;
        turning = false;
        keyedRow = null;
        if (part == Held.HEAD) keyedHead = headParts().get(0);
        if (part != Held.LIST) return;
        // the first row that is in sight
        layOut();
        for (var row : rows) if (keyedRow == null && row.turns() && row.top + row.height / 2 >= scrollGoal) keyedRow = row;
        if (keyedRow == null) keyed = Held.PAGES;
        else show(keyedRow);
    }

    private void show(Row row) {
        int room = listBottom() - listTop();
        // the heading over the first row of a group comes into sight with it
        if (row.top - 2 < scrollGoal || row.top - HEADING - 14 < scrollGoal && stops.contains(row.top - HEADING - 6)) scrollGoal = stopUpTo(row.top - 2);
        if (row.top + row.height > scrollGoal + room) scrollGoal = Math.min(mostScroll(), stopFrom(row.top + row.height - room));
    }

    private void step(int across, int along) {
        if (keyed == Held.NOTHING) keyed = Held.PAGES;
        switch (keyed) {
            case HEAD -> {
                if (along != 0) {
                    take(along > 0 ? Held.LIST : Held.HEAD);
                    return;
                }
                var parts = headParts();
                keyedHead = parts.get(Math.floorMod(parts.indexOf(keyedHead) + across, parts.size()));
            }
            case LIST -> {
                if (turning) {
                    keyedRow.nudge(across != 0 ? across : -along);
                    return;
                }
                var next = beside(keyedRow, across, along);
                if (next != null) {
                    keyedRow = next;
                    show(next);
                } else if (across < 0) take(Held.PAGES);
                else if (along < 0) take(Held.HEAD);
                else if (along > 0) scrollGoal = mostScroll();
            }
            default -> {
                if (across != 0) {
                    if (across > 0) take(Held.LIST);
                    return;
                }
                showPage(Math.floorMod(page + along, pages.size()));
                keyed = Held.PAGES;
                Sounds.page();
            }
        }
    }

    // the row that lies nearest on one side of another
    private Row beside(Row from, int across, int along) {
        Row best = null;
        float least = Float.MAX_VALUE, x = (from.left + from.right) / 2.0f, y = from.top + from.height / 2.0f;
        for (var row : rows) {
            if (row == from || !row.turns()) continue;
            float dx = (row.left + row.right) / 2.0f - x, dy = row.top + row.height / 2.0f - y;
            if (across != 0 ? dx * across <= 1.0f || Math.abs(dy) > from.height / 2.0f : dy * along <= from.height / 2.0f) continue;
            float far = across != 0 ? Math.abs(dx) : Math.abs(dy) * 8.0f + Math.abs(dx);
            if (far < least) {
                least = far;
                best = row;
            }
        }
        return best;
    }

    // whatever takes the screen's place, a key, a death or a lost connection, the changes are kept and nothing of the screen stays loaded
    @Override
    public void removed() {
        finish();
        pictures.close();
        living.close();
        if (sought != null) listen(false);
        super.removed();
    }

    private void finish() {
        if (grabbed != null) grabbed.release();
        grabbed = null;
        HoneyduskOptions.save();
        minecraft.options.save();
        if (shadersChanged) minecraft.reloadResourcePacks();
        else if (landChanged && minecraft.level != null) LandAgain.ask();
        landChanged = shadersChanged = false;
    }

    @Override
    public void onClose() {
        Sounds.shut();
        minecraft.gui.setScreen(parent);
    }
}