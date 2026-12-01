package honeydusk.gui;

import honeydusk.HoneyduskOptions;
import honeydusk.Words;
import java.util.ArrayList;
import java.util.List;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

public final class SettingsScreen extends Screen {
    private static final int GROUND = 0xFF161616, WINDOW = 0xFF1F1F1F, ITEM = 0xFF242424, HOVER = 0xFF2D2D2D, EDGE = 0xFF313131,
            TEXT = 0xFFF2F2F2, BODY = 0xFFC9C9C9, MUTED = 0xFFA3A3A3, FAINT = 0xFF747474, ACCENT = 0xFFFFB13B, WARM = 0xFFFFD08A,
            KNOB = 0xFFFFFFFF, GOOD = 0xFF7BD88F, WARN = 0xFFF0C050, BAD = 0xFFF07060;
    // the colour of each page's drawing and of what is chosen on it
    private static final int[] PAGE_TINTS = {0xFFE6E6E6, 0xFFFFCF70, 0xFF6DB3FF, 0xFF8FA4FF, 0xFFC08BFF, 0xFFFFB85C, 0xFF79DB86, 0xFFFFA07A, 0xFFFF8FB8, 0xFF74DDD0};
    private static final int MARK = 7, CROSS = 8, SCREEN = 9, EXTRAS = 10, TUNING = 11, INTERFACE = 12;
    // the numbers the game gives the two mouse buttons
    private static final int LEFT = com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, RIGHT = com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT;
    // how wide the sheet of drawings is, in pixels
    private static final int SHEET = 208;

    private static int drawingOf(int page) { return page < MARK ? page : page == MARK ? INTERFACE : page == MARK + 1 ? EXTRAS : TUNING; }
    // how many bands a card is cut into to bend as jelly
    private static final int BANDS = 16;
    // set while the game's own video settings are being opened from here, so they are let through
    public static boolean openingGameSettings;

    private enum Takes { NOTHING, LAND, SHADERS, RESTART }

    private enum Cost { NONE, LOW, MEDIUM, HIGH }

    private record Switch(String key, Cost cost, Takes takes) {}

    private record Page(String name, List<Switch> switches, List<OptionInstance<?>> options) {}

    // the name of the page of Honeydusk's numbers
    private static final String NUMBERS = "tuning";

    private abstract class Row {
        // where the row lies in the list and how tall it is, set as the page is laid out
        int top, height, left, right;
        List<String> lines = List.of();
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
                jellyX[line].speed += by * (float) Math.sin(line * 1.4f);
                jellyY[line].speed += by * 0.5f * (float) Math.cos(line * 0.9f);
            }
        }
        // whether the row's switch has just been set on, and owes the screen a burst of sparks
        boolean burst;
        // the name of the group the row opens, written above it, null on every other row
        String group;
        // on the row that opens a group: how many of the group's switches are on, and how many it has
        int groupOn, groupAll;

        abstract String name();

        String about() { return ""; }

        String value() { return null; }

        String picture() { return null; }

        Cost cost() { return null; }

        Takes takes() { return Takes.NOTHING; }

        int controlWidth() { return 24; }

        boolean lit() { return true; }

        abstract void drawControl(GuiGraphicsExtractor graphics, int left, int middle, int right, boolean hovered, float seconds);

        abstract void click(double across, int button);

        void drag(double across) {}

        void release() {}

        void slide(GuiGraphicsExtractor graphics, int right, int middle, boolean on, boolean hovered, float seconds) {
            float goal = on ? 1.0f : 0.0f;
            spring(this, goal, seconds);
            lever(graphics, right - 24, middle, slid, sliding, hovered);
        }
    }

    private record Group(String name, List<String> keys) {}

    // Honeydusk's pages: each its name, then the switches that stand on it
    private static final String[][] SHELVES = {
            {"renderer", "terrain-batching", "face-culling", "leaf-culling", "far-leaf-culling", "detail-culling", "ground-occlusion", "translucent-face-culling",
                    "creature-pace", "menu-panorama"},
            {"sky_and_weather", "cloud-layers", "cloud-stroke", "cloud-shadows", "sky-glow", "starry-sky", "shooting-stars", "aurora", "aurora-everywhere",
                    "morning-mist", "slanted-rain", "lightning-flash", "sandstorms"},
            {"shaders", "shaders", "fast-shaders", "bloom", "light-shafts", "ambient-occlusion", "color-grading", "underwater", "heat-haze", "antialiasing", "depth-of-field"},
            {"light", "dynamic-lights", "breathing-light", "colored-light", "shining-ores", "fireflies", "lava-bubbles", "portal-motes", "end-motes"},
            {"nature", "biome-atmosphere", "biome-tints", "waving-plants", "waving-leaves", "waving-water", "falling-leaves", "floating-petals", "leaf-litter",
                    "shore-lines", "water-murk", "marsh-life", "water-ripples", "splashes", "boat-wake", "waterfall-foam", "cave-dust", "nether-mist"},
            {"interface", "item-play", "shulker-peek", "chat-arrival", "chat-style", "chat-sound", "pointer-theme", "pointer-style", "pointer-trail", "pointer-sound"},
            {"extras", "skin-layers", "lid-swing", "cat-eyes", "zoom-level", "zoom-scroll", "zoom-smooth", "camera-motion", "model-gap-fix"}};

    private static final java.util.Map<String, int[]> CHOICES = java.util.Map.of("zoom-level", new int[] {2, 3, 4, 6, 8, 10}, "chat-style", new int[] {1, 2, 3, 4, 5}, "pointer-style", new int[] {1, 2});

    // the groups, in the order they are listed, a page shows those it has switches of
    private static final List<Group> GROUPS = List.of(
            new Group("base", List.of("terrain-batching")),
            new Group("culling", List.of("face-culling", "leaf-culling", "far-leaf-culling", "detail-culling", "ground-occlusion", "translucent-face-culling")),
            new Group("creatures_and_chests", List.of("creature-pace")),
            new Group("players", List.of("skin-layers")),
            new Group("chests", List.of("lid-swing")),
            new Group("inventory", List.of("shulker-peek", "item-play")),
            new Group("sight", List.of("cat-eyes")),
            new Group("chat", List.of("chat-arrival", "chat-style", "chat-sound")),
            new Group("pointer", List.of("pointer-theme", "pointer-style", "pointer-trail", "pointer-sound")),
            new Group("zoom", List.of("zoom-level", "zoom-scroll", "zoom-smooth")),
            new Group("camera", List.of("camera-motion")),
            new Group("fixes", List.of("model-gap-fix")),
            new Group("menu", List.of("menu-panorama")),
            new Group("clouds", List.of("cloud-layers", "cloud-stroke", "cloud-shadows")),
            new Group("day_sky", List.of("sky-glow")),
            new Group("night_sky", List.of("starry-sky", "shooting-stars", "aurora", "aurora-everywhere")),
            new Group("weather", List.of("morning-mist", "slanted-rain", "lightning-flash", "sandstorms")),
            new Group("pipeline", List.of("shaders", "fast-shaders")),
            new Group("light_and_glow", List.of("bloom", "light-shafts", "ambient-occlusion")),
            new Group("colour", List.of("color-grading", "underwater", "heat-haze")),
            new Group("lens", List.of("antialiasing", "depth-of-field")),
            new Group("lamps", List.of("dynamic-lights", "breathing-light", "colored-light")),
            new Group("sparks_and_glints", List.of("shining-ores", "fireflies", "lava-bubbles", "portal-motes", "end-motes")),
            new Group("air_and_colour", List.of("biome-atmosphere", "biome-tints")),
            new Group("wind", List.of("waving-plants", "waving-leaves", "waving-water")),
            new Group("leaves", List.of("falling-leaves", "floating-petals", "leaf-litter")),
            new Group("water", List.of("shore-lines", "water-murk", "marsh-life", "water-ripples", "splashes", "boat-wake", "waterfall-foam")),
            new Group("caves_and_the_nether", List.of("cave-dust", "nether-mist")));
    private final class HeaderRow extends Row {
        private final String name;

        HeaderRow(String name) { this.name = name; }

        @Override String name() { return name; }

        @Override void drawControl(GuiGraphicsExtractor graphics, int left, int middle, int right, boolean hovered, float seconds) {}

        @Override void click(double across, int button) {}
    }

    private final class SwitchRow extends Row {
        private final Switch each;

        SwitchRow(Switch each) { this.each = each; }

        @Override String name() { return Words.say("honeydusk.option." + each.key); }

        @Override String about() { return Words.say("honeydusk.option." + each.key + ".about"); }

        @Override String picture() { return each.key; }

        @Override Cost cost() { return each.cost; }

        @Override Takes takes() { return each.takes; }

        @Override boolean lit() { return CHOICES.containsKey(each.key) || HoneyduskOptions.get(each.key); }

        @Override String value() { return !CHOICES.containsKey(each.key) ? null
                    : (each.key.equals("chat-style") || each.key.equals("pointer-style")) ? Words.say("honeydusk.option." + each.key + "." + HoneyduskOptions.number(each.key)) : HoneyduskOptions.number(each.key) + "×"; }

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
                HoneyduskOptions.number(each.key, choices[next]);
                squash.speed -= 6.0f;
                Sounds.step(next / (float) (choices.length - 1));
                return;
            }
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

        OptionRow(OptionInstance<?> option) {
            this.option = option;
            view = (OptionView) (Object) option;
            var options = Minecraft.getInstance().options;
            takes = option == gameOption(options, "mipmapLevels") || option == gameOption(options, "textureFiltering")
                    || option == gameOption(options, "maxAnisotropyBit") ? Takes.SHADERS
                    : option == gameOption(options, "preferredGraphicsBackend") ? Takes.RESTART : Takes.NOTHING;
        }

        @Override String name() { return view.honeydusk$caption().getString(); }

        @Override Takes takes() { return takes; }

        @Override boolean lit() { return !(option.get() instanceof Boolean on) || on; }

        @Override int controlWidth() { return option.get() instanceof Boolean ? 24 : control; }

        private Object shownValue() { return held != null ? held : option.get(); }

        private String valueText() {
            String full = view.honeydusk$text(shownValue()).getString();
            String lead = name() + ": ";
            return full.startsWith(lead) ? full.substring(lead.length()) : full;
        }

        @Override void drawControl(GuiGraphicsExtractor graphics, int left, int middle, int right, boolean hovered, float seconds) {
            if (option.get() instanceof Boolean on) {
                slide(graphics, right, middle, on, hovered, seconds);
            } else if (view.honeydusk$slides()) {
                slider(graphics, left, middle, right, view.honeydusk$share(shownValue()), valueText(), hovered, held != null);
            } else {
                String text = valueText();
                // the box is as wide as its longest value needs
                left = Math.min(left, right - written(text) - 26);
                soft(graphics, left, middle - 8, right, middle + 8, hovered ? 0xFF3D3D3D : 0xFF323232);
                write(graphics, text, (left + right - written(text)) / 2, middle - 4, TEXT);
                write(graphics, "‹", left + 5, middle - 4, hovered ? ACCENT : FAINT);
                write(graphics, "›", right - 5 - written("›"), middle - 4, hovered ? ACCENT : FAINT);
            }
        }

        private void set(Object value) {
            if (value == null || value.equals(option.get())) return;
            option.set(value);
            var options = minecraft.options;
            if (option == options.guiScale()) minecraft.resizeGui();
            if (option == options.mipmapLevels()) minecraft.updateMaxMipLevel(options.mipmapLevels().get());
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
                boolean back = button == RIGHT || across >= 0.0 && across < control / 4.0;
                if (!list.isEmpty()) {
                    int next = Math.floorMod(at + (back ? -1 : 1), list.size());
                    set(list.get(next));
                    Sounds.step(list.size() > 1 ? next / (float) (list.size() - 1) : 0.5f);
                }
            }
        }

        @Override void drag(double across) {
            if (grabButton != LEFT || !view.honeydusk$slides()) return;
            Object under = view.honeydusk$valueAt(Math.max(0.0, Math.min(1.0, (across - 4.0) / (control - 8))));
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

    private void slider(GuiGraphicsExtractor graphics, int left, int middle, int right, double value, String text, boolean hovered, boolean held) {
        double share = Math.max(0.0, Math.min(1.0, value));
        boolean live = hovered || held;
        write(graphics, text, left - 8 - written(text), middle - 4, held ? WARM : live ? TEXT : MUTED);
        int groove = middle - 3;
        graphics.fill(left, groove, right, groove + 6, 0xFF0B0B0B);
        graphics.fill(left + 1, groove + 1, right - 1, groove + 5, 0xFF1C1C1C);
        graphics.fill(left + 1, groove + 1, right - 1, groove + 2, 0xFF141414);
        int travel = right - left - 8, knob = left + (int) Math.round(travel * share);
        int honey = live ? ACCENT : mix(0xFF1C1C1C, ACCENT, 0.72f);
        if (knob + 3 > left + 1) {
            graphics.fill(left + 1, groove + 1, knob + 4, groove + 5, honey);
            graphics.fill(left + 1, groove + 1, knob + 4, groove + 2, mix(honey, KNOB, 0.4f));
            graphics.fill(left + 1, groove + 4, knob + 4, groove + 5, mix(honey, 0xFF000000, 0.28f));
        }
        for (int quarter = 1; quarter < 4; quarter++) {
            int mark = left + 4 + travel * quarter / 4;
            graphics.fill(mark, groove + 1, mark + 1, groove + 5, mark < knob ? mix(honey, 0xFF000000, 0.3f) : 0xFF2C2C2C);
        }
        int wide = held ? 10 : 8, tall = held ? 8 : 10, handleLeft = knob + 4 - wide / 2, handleTop = groove + 3 - tall / 2 - (hovered && !held ? 1 : 0);
        graphics.fill(handleLeft - 1, handleTop - 1, handleLeft + wide + 1, handleTop + tall + 1, 0xFF0B0B0B);
        graphics.fill(handleLeft, handleTop, handleLeft + wide, handleTop + tall, held ? WARM : 0xFFDCDCDC);
        graphics.fill(handleLeft, handleTop, handleLeft + wide, handleTop + 1, KNOB);
        graphics.fill(handleLeft, handleTop, handleLeft + 1, handleTop + tall - 1, KNOB);
        graphics.fill(handleLeft, handleTop + tall - 2, handleLeft + wide, handleTop + tall, 0xFF8E8E8E);
        graphics.fill(handleLeft + wide - 1, handleTop + 1, handleLeft + wide, handleTop + tall, 0xFF8E8E8E);
    }

    private record Tune(String group, String key, int low, int high, int step, String unit) {}

    // Honeydusk's numbers, in the order the page of numbers lists them
    private static final List<Tune> TUNES = List.of(
            new Tune("clouds", "cloud-count", 1, 3, 1, ""),
            new Tune("clouds", "cloud-speed", 25, 400, 25, "%"),
            new Tune("clouds", "cloud-shadow-strength", 25, 200, 25, "%"),
            new Tune("light_and_glow", "bloom-strength", 25, 200, 25, "%"),
            new Tune("light_and_glow", "shaft-strength", 25, 200, 25, "%"),
            new Tune("light_and_glow", "crease-strength", 25, 200, 25, "%"),
            new Tune("colour", "grade-strength", 25, 200, 25, "%"),
            new Tune("colour", "vignette-strength", 0, 300, 25, "%"),
            new Tune("colour", "haze-strength", 25, 200, 25, "%"),
            new Tune("lens", "focus-strength", 25, 200, 25, "%"),
            new Tune("lamps", "lamp-strength", 25, 200, 25, "%"),
            new Tune("air_and_colour", "ambience-amount", 25, 300, 25, "%"),
            new Tune("chat", "chat-speed", 50, 300, 25, "%"),
            new Tune("night_sky", "aurora-brightness", 25, 200, 25, "%"),
            new Tune("night_sky", "star-brightness", 25, 200, 25, "%"));

    private final class TuneRow extends Row {
        private final Tune tune;
        private boolean held;

        TuneRow(Tune tune) { this.tune = tune; }

        @Override String name() { return Words.say("honeydusk.option." + tune.key); }

        @Override String about() { return Words.say("honeydusk.option." + tune.key + ".about"); }

        @Override int controlWidth() { return control; }

        private double share() { return (HoneyduskOptions.number(tune.key) - tune.low) / (double) (tune.high - tune.low); }

        @Override void drawControl(GuiGraphicsExtractor graphics, int left, int middle, int right, boolean hovered, float seconds) {
            slider(graphics, left, middle, right, share(), HoneyduskOptions.number(tune.key) + tune.unit, hovered, held);
        }

        @Override void click(double across, int button) {
            if (button == RIGHT) {
                HoneyduskOptions.number(tune.key, HoneyduskOptions.standard(tune.key));
                Sounds.step((float) share());
            } else if (across >= 0.0) {
                drag(across);
            }
        }

        @Override void drag(double across) {
            if (grabButton != LEFT) return;
            int steps = (tune.high - tune.low) / tune.step;
            int under = tune.low + (int) Math.round(Math.max(0.0, Math.min(1.0, (across - 4.0) / (control - 8))) * steps) * tune.step;
            if (under != HoneyduskOptions.number(tune.key)) {
                HoneyduskOptions.number(tune.key, under);
                if (Util.getMillis() - ticked > 40L) {
                    ticked = Util.getMillis();
                    Sounds.tick((float) share());
                }
            }
            held = true;
        }

        @Override void release() {
            if (held) Sounds.step((float) share());
            held = false;
        }
    }

    private final class ResetRow extends Row {
        @Override String name() { return Words.say("honeydusk.option.reset"); }

        @Override String about() { return Words.say("honeydusk.option.reset.about"); }

        @Override int controlWidth() { return control; }

        @Override void drawControl(GuiGraphicsExtractor graphics, int left, int middle, int right, boolean hovered, float seconds) {
            String text = Words.say("honeydusk.screen.reset");
            left = Math.min(left, right - written(text) - 16);
            soft(graphics, left, middle - 8, right, middle + 8, hovered ? 0xFF3D3D3D : 0xFF323232);
            write(graphics, text, (left + right - written(text)) / 2, middle - 4, hovered ? ACCENT : TEXT);
        }

        @Override void click(double across, int button) {
            boolean batched = HoneyduskOptions.get("terrain-batching");
            HoneyduskOptions.reset();
            noteChange(Takes.SHADERS);
            if (batched != HoneyduskOptions.get("terrain-batching")) noteChange(Takes.RESTART);
            for (var row : rows) if (!(row instanceof HeaderRow)) row.squash.speed -= 9.0f;
            Sounds.all(true);
        }
    }

    private final Screen parent;
    // how wide a card's control is, set as the page is laid out
    private int control = 88;
    // how many times its own size a drawing stands on the open page
    private int zoom = 1;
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
    private float scroll, scrollGoal;
    private int laidOutWidth = -1;
    private Row grabbed;
    private long lastFrame;
    private float marker, markerSpeed;
    // how long the screen has been open, in seconds, how high each page's drawing has hopped
    private float sinceOpen;
    private boolean dusk;
    private final Spring realm = new Spring();
    private float warp, drifted;
    private double grabX, grabY;
    private float pulledMost;
    private int squelched, grabButton;
    private final Spring[] hops = {new Spring(), new Spring(), new Spring(), new Spring(), new Spring(), new Spring(), new Spring(), new Spring()};
    private int pointedPage = -1;
    private int pointedHead = -1;
    // when a slider last ticked, in milliseconds
    private long ticked;
    private float pageWay = 1.0f;
    private boolean landChanged, shadersChanged, restartNeeded;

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
        pages.add(new Page("general", null, gameOptions(options, "renderDistance", "simulationDistance", "gamma", "framerateLimit",
                "enableVsync", "inactivityFpsLimit", "guiScale", "fov", "bobView", "preferredGraphicsBackend")));
        pages.add(new Page("quality", null, gameOptions(options, "graphicsPreset", "graphicsMode", "cloudStatus", "cloudRange",
                "weatherRadius", "particles", "ambientOcclusion", "biomeBlendRadius", "entityDistanceScaling", "entityShadows", "cutoutLeaves",
                "improvedTransparency", "vignette", "mipmapLevels", "textureFiltering", "maxAnisotropyBit", "chunkSectionFadeInTime",
                "prioritizeChunkUpdates")));
        declared.addAll(List.of(
                toggle("terrain-batching", Cost.NONE, Takes.RESTART),
                toggle("face-culling", Cost.NONE, Takes.NOTHING),
                toggle("leaf-culling", Cost.NONE, Takes.LAND),
                toggle("far-leaf-culling", Cost.NONE, Takes.NOTHING),
                toggle("detail-culling", Cost.NONE, Takes.NOTHING),
                toggle("ground-occlusion", Cost.NONE, Takes.NOTHING),
                toggle("creature-pace", Cost.NONE, Takes.NOTHING),
                toggle("skin-layers", Cost.LOW, Takes.NOTHING),
                toggle("lid-swing", Cost.NONE, Takes.NOTHING),
                toggle("shulker-peek", Cost.NONE, Takes.NOTHING),
                toggle("item-play", Cost.NONE, Takes.NOTHING),
                toggle("cat-eyes", Cost.NONE, Takes.NOTHING),
                toggle("chat-arrival", Cost.NONE, Takes.NOTHING),
                toggle("chat-style", Cost.NONE, Takes.NOTHING),
                toggle("chat-sound", Cost.NONE, Takes.NOTHING),
                toggle("pointer-theme", Cost.NONE, Takes.NOTHING),
                toggle("pointer-style", Cost.NONE, Takes.NOTHING),
                toggle("pointer-trail", Cost.NONE, Takes.NOTHING),
                toggle("pointer-sound", Cost.NONE, Takes.NOTHING),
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
                toggle("cloud-stroke", Cost.LOW, Takes.NOTHING),
                toggle("cloud-shadows", Cost.NONE, Takes.NOTHING),
                toggle("morning-mist", Cost.LOW, Takes.NOTHING),
                toggle("sky-glow", Cost.NONE, Takes.NOTHING),
                toggle("starry-sky", Cost.NONE, Takes.NOTHING),
                toggle("shooting-stars", Cost.NONE, Takes.NOTHING),
                toggle("aurora", Cost.NONE, Takes.NOTHING),
                toggle("aurora-everywhere", Cost.NONE, Takes.NOTHING)));

        declared.addAll(List.of(
                toggle("shaders", Cost.MEDIUM, Takes.LAND),
                toggle("fast-shaders", Cost.NONE, Takes.NOTHING),
                toggle("bloom", Cost.MEDIUM, Takes.SHADERS),
                toggle("light-shafts", Cost.MEDIUM, Takes.SHADERS),
                toggle("ambient-occlusion", Cost.HIGH, Takes.SHADERS),
                toggle("color-grading", Cost.LOW, Takes.NOTHING),
                toggle("underwater", Cost.LOW, Takes.NOTHING),
                toggle("heat-haze", Cost.LOW, Takes.NOTHING),
                toggle("antialiasing", Cost.LOW, Takes.NOTHING),
                toggle("depth-of-field", Cost.MEDIUM, Takes.SHADERS)));

        declared.addAll(List.of(
                toggle("dynamic-lights", Cost.LOW, Takes.NOTHING),
                toggle("breathing-light", Cost.NONE, Takes.NOTHING),
                toggle("colored-light", Cost.LOW, Takes.LAND)));
        declared.addAll(List.of(
                toggle("waving-plants", Cost.NONE, Takes.SHADERS),
                toggle("waving-leaves", Cost.NONE, Takes.SHADERS),
                toggle("waving-water", Cost.NONE, Takes.SHADERS),
                toggle("falling-leaves", Cost.NONE, Takes.NOTHING),
                toggle("floating-petals", Cost.NONE, Takes.NOTHING),
                toggle("water-ripples", Cost.NONE, Takes.NOTHING),
                toggle("boat-wake", Cost.NONE, Takes.NOTHING),
                toggle("slanted-rain", Cost.LOW, Takes.NOTHING),
                toggle("shining-ores", Cost.NONE, Takes.NOTHING),
                toggle("lightning-flash", Cost.NONE, Takes.NOTHING),
                toggle("waterfall-foam", Cost.NONE, Takes.NOTHING),
                toggle("nether-mist", Cost.NONE, Takes.NOTHING),
                toggle("camera-motion", Cost.NONE, Takes.NOTHING),
                toggle("portal-motes", Cost.NONE, Takes.NOTHING),
                toggle("end-motes", Cost.NONE, Takes.NOTHING),
                toggle("leaf-litter", Cost.NONE, Takes.NOTHING),
                toggle("splashes", Cost.NONE, Takes.NOTHING),
                toggle("cave-dust", Cost.NONE, Takes.NOTHING),
                toggle("lava-bubbles", Cost.NONE, Takes.NOTHING),
                toggle("fireflies", Cost.NONE, Takes.NOTHING),
                toggle("sandstorms", Cost.LOW, Takes.NOTHING),
                toggle("menu-panorama", Cost.NONE, Takes.NOTHING)));
        declared.removeIf(each -> !built(each.key));
        for (String[] shelf : SHELVES) {
            var held = new ArrayList<Switch>();
            for (int at = 1; at < shelf.length; at++) for (var each : declared) if (each.key.equals(shelf[at])) held.add(each);
            declared.removeAll(held);
            pages.add(new Page(shelf[0], held, null));
        }
        pages.get(pages.size() - 1).switches.addAll(declared);
        pages.add(new Page(NUMBERS, null, List.of()));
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

    // the least room the screen needs, in its own units, and how much smaller than the game's interface it is drawn
    private static final int ROOM_WIDE = 640, ROOM_TALL = 360, FIGURE_TALL = 496;
    private float fit = 1.0f;

    @Override
    protected void init() {
        var window = minecraft.getWindow();
        int game = Math.max(1, Math.round(window.getWidth() / (float) Math.max(1, window.getGuiScaledWidth())));
        int own = game;
        while (own > 1 && (window.getWidth() / own < ROOM_WIDE || window.getHeight() / own < ROOM_TALL)) own--;
        // one step smaller when that gives the figure under the pages its room
        if (own > 2 && window.getHeight() / own < FIGURE_TALL && window.getHeight() / (own - 1) >= FIGURE_TALL) own--;
        fit = own / (float) game;
        width = (int) Math.ceil(window.getWidth() / (double) own);
        height = (int) Math.ceil(window.getHeight() / (double) own);
        float kept = scrollGoal;
        showPage(page);
        scroll = scrollGoal = kept;
    }

    private void showPage(int which) {
        if (which != page) {
            pageWay = which > page ? 1.0f : -1.0f;
            hops[which % hops.length].speed += 16.0f;
        }
        page = which;
        scroll = scrollGoal = 0.0f;
        grabbed = null;
        laidOutWidth = -1;
        rows.clear();
        var shown = pages.get(which);
        shownRow = null;
        sincePage = 0.0f;
        if (shown.options != null) for (var option : shown.options) rows.add(new OptionRow(option));
        if (shown.name.equals(NUMBERS)) {
            rows.add(new ResetRow());
            String group = null;
            for (var tune : TUNES) {
                if (!tune.group.equals(group)) rows.add(new HeaderRow(Words.say("honeydusk.group." + tune.group)));
                group = tune.group;
                rows.add(new TuneRow(tune));
            }
        }
        if (shown.switches != null) {
            var ungrouped = new ArrayList<>(shown.switches);
            for (var group : GROUPS) {
                boolean named = false;
                for (var each : shown.switches) {
                    if (!group.keys.contains(each.key) || !ungrouped.remove(each)) continue;
                    var row = new SwitchRow(each);
                    if (!named) row.group = Words.say("honeydusk.group." + group.name);
                    named = true;
                    rows.add(row);
                }
            }
            for (var each : ungrouped) rows.add(new SwitchRow(each));
        }
    }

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

    private static void lever(GuiGraphicsExtractor graphics, int left, int middle, float slid, float sliding, boolean hovered) {
        int right = left + 24, groove = middle - 3;
        graphics.fill(left, groove, right, groove + 6, 0xFF0B0B0B);
        graphics.fill(left + 1, groove + 1, right - 1, groove + 5, 0xFF1C1C1C);
        graphics.fill(left + 1, groove + 1, right - 1, groove + 2, 0xFF141414);
        float way = Math.max(-0.1f, Math.min(1.1f, slid)), on = Math.max(0.0f, Math.min(1.0f, slid));
        int reach = Math.min(5, Math.round(Math.abs(sliding) * 0.5f)), wide = 8 + reach, tall = 10 - Math.min(2, reach / 2);
        int knob = left + Math.round(16.0f * way) - (sliding > 0.0f ? reach : 0);
        int honey = mix(0xFF1C1C1C, hovered ? ACCENT : mix(0xFF1C1C1C, ACCENT, 0.8f), on);
        if (knob + 4 > left + 1) {
            graphics.fill(left + 1, groove + 1, knob + 4, groove + 5, honey);
            graphics.fill(left + 1, groove + 1, knob + 4, groove + 2, mix(honey, KNOB, 0.4f * on));
            graphics.fill(left + 1, groove + 4, knob + 4, groove + 5, mix(honey, 0xFF000000, 0.28f));
        }
        int top = middle - tall / 2 - (hovered && reach == 0 ? 1 : 0);
        graphics.fill(knob - 1, top - 1, knob + wide + 1, top + tall + 1, 0xFF0B0B0B);
        graphics.fill(knob, top, knob + wide, top + tall, mix(0xFFB4B4B4, 0xFFE6E6E6, on));
        graphics.fill(knob, top, knob + wide, top + 1, KNOB);
        graphics.fill(knob, top, knob + 1, top + tall - 1, KNOB);
        graphics.fill(knob, top + tall - 2, knob + wide, top + tall, 0xFF8E8E8E);
        graphics.fill(knob + wide - 1, top + 1, knob + wide, top + tall, 0xFF8E8E8E);
        graphics.fill(knob + wide / 2 - 1, top + 3, knob + wide / 2 + 1, top + tall - 4, mix(0xFF8E8E8E, WARM, on));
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

    private static void pill(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, int color) {
        graphics.fill(left + 1, top, right - 1, bottom, color);
        graphics.fill(left, top + 1, right, bottom - 1, color);
    }

    private int write(GuiGraphicsExtractor graphics, String label, int x, int y, int color) {
        return (int) Math.ceil(Type.BODY.draw(graphics, label, x, y, color));
    }

    private int written(String label) { return (int) Math.ceil(Type.BODY.width(label)); }

    // where things lie on the screen
    private static final int HEAD = 34, CARD = 24, BAR = 58, LABEL = 13;

    private int margin() { return Math.max(8, width / 60); }

    private int navWidth() { return width < 520 ? 24 : 120; }

    private int listLeft() { return margin() + navWidth() + 14; }

    private int listTop() { return HEAD + 6; }

    private int listRight() { return width - margin() - 6; }

    private int barTop() { return height - margin() - BAR; }

    private int listBottom() { return barTop() - 8; }

    private boolean pictured() { return pages.get(page).switches != null; }

    private void layOut() {
        if (laidOutWidth == listRight() - listLeft()) return;
        laidOutWidth = listRight() - listLeft();
        int wide = laidOutWidth, gap = 6;
        boolean pictured = pictured();
        zoom = pictured ? Math.max(1, Math.min(3, (wide - 3 * gap) / 4 / PICTURE_WIDTH)) : 1;
        int columns = pictured ? Math.max(1, (wide + gap) / (PICTURE_WIDTH * zoom + gap)) : wide >= 690 && pages.get(page).name.equals(NUMBERS) ? 3 : wide >= 330 ? 2 : 1;
        int card = pictured ? PICTURE_WIDTH * zoom : (wide - gap * (columns - 1)) / columns;
        int tall = pictured ? LABEL + PICTURE_HEIGHT * zoom + (zoom == 1 ? 24 : 16) : CARD;
        float step = columns > 1 ? (wide - card) / (float) (columns - 1) : 0.0f;
        control = Math.max(56, Math.min(88, card * 42 / 100));
        int top = 0, column = 0;
        for (var row : rows) {
            if (row instanceof HeaderRow) {
                if (column > 0) top += tall + gap;
                column = 0;
                row.left = 0;
                row.right = wide;
                row.top = top + (top > 0 ? 4 : 0);
                row.height = 15;
                top = row.top + row.height + 3;
                continue;
            }
            row.left = Math.round(column * step);
            row.right = row.left + card;
            row.top = top;
            row.height = tall;
            row.lines = pictured ? Type.BODY.wrap(row.name(), card - 4) : List.of();
            if (++column == columns) {
                column = 0;
                top += tall + gap;
            }
        }
    }

    private int contentHeight() {
        int most = 0;
        for (var row : rows) most = Math.max(most, row.top + row.height);
        return most;
    }

    private float mostScroll() { return Math.max(0, contentHeight() - (listBottom() - listTop())); }

    private Row rowAt(double x, double y) {
        if (x < listLeft() || x >= listRight() || y < listTop() || y >= listBottom()) return null;
        double across = x - listLeft(), down = y - listTop() + scroll;
        for (var row : rows) {
            if (!(row instanceof HeaderRow) && across >= row.left && across < row.right && down >= row.top && down < row.top + row.height) return row;
        }
        return null;
    }

    private int pageAt(double x, double y) {
        if (x < margin() || x >= margin() + navWidth()) return -1;
        for (int index = 0; index < pages.size(); index++) if (y >= pageTop(index) && y < pageTop(index) + 22) return index;
        return -1;
    }

    private int ownPages() {
        for (int index = 0; index < pages.size(); index++) if (pages.get(index).switches != null) return index;
        return pages.size();
    }

    // the pages stand a little closer where the screen is short, so the figure under them keeps its room
    private int pagePitch() { return height < 530 ? 24 : 26; }

    private int pageTop(int index) { return listTop() + 24 + index * pagePitch() + (index >= ownPages() ? 38 : 0); }

    // the looks: each a name and what it sets, so one press dresses Sweet Visuals whole
    private static final String[] LOOKS = {"speed", "balanced", "pretty", "cinema"};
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
    private static final String[] LOOK_CINEMA = {"morning-mist", "cloud-shadows", "depth-of-field"};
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
            sets[look] = set.toArray(String[]::new);
        }
        return sets;
    }
    // the switches that weigh nothing while the shaders are off
    private static final java.util.Set<String> SHADED = java.util.Set.of("cloud-shadows", "bloom", "light-shafts", "ambient-occlusion", "color-grading", "underwater", "heat-haze", "antialiasing", "depth-of-field");
    private final Spring[] lookRise = {new Spring(), new Spring(), new Spring(), new Spring()};
    // how full the measure of load stands, eased towards what is switched on
    private float loadShown;

    private int looksLeft() { return margin() + 26 + (int) Type.TITLE.width("Honeydusk") + 18; }

    private int lookWidth(int look) { return written(Words.say("honeydusk.look." + LOOKS[look])) + 14; }

    private int looksRight() {
        int right = looksLeft();
        for (int look = 0; look < LOOKS.length; look++) right += lookWidth(look) + 4;
        return right;
    }

    private boolean looksFit() { return looksRight() + 8 < masterLeft(); }

    private int lookAt(double x, double y) {
        if (!looksFit() || y < 7 || y >= 27) return -1;
        int left = looksLeft();
        for (int look = 0; look < LOOKS.length; look++) {
            if (x >= left && x < left + lookWidth(look)) return look;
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
            for (String set : LOOK_SETS[look]) worn &= HoneyduskOptions.get(set.substring(0, set.indexOf('='))) == set.endsWith("=true");
            if (worn) lookWorn = look;
        }
        return lookWorn;
    }

    // the look last found worn, and the count of changes it was found at
    private static int lookWorn = -1, lookKnown = -1;

    private void wear(int look) {
        for (String set : LOOK_SETS[look]) {
            String key = set.substring(0, set.indexOf('='));
            boolean on = set.endsWith("=true");
            if (HoneyduskOptions.get(key) == on) continue;
            HoneyduskOptions.set(key, on);
            for (var each : pages) if (each.switches != null) for (var known : each.switches) if (known.key.equals(key)) noteChange(known.takes);
        }
        for (var row : rows) if (!(row instanceof HeaderRow)) row.squash.speed -= 9.0f;
        lookRise[look].speed += 16.0f;
        Sounds.look(look);
        Author.remark("look." + LOOKS[look]);
    }

    private float load() {
        if (!HoneyduskOptions.visuals()) return 0.0f;
        boolean shaders = HoneyduskOptions.get("shaders"), fast = HoneyduskOptions.get("fast-shaders");
        float sum = 0.0f, most = 0.0f;
        for (var each : pages) {
            if (each.switches == null) continue;
            for (var known : each.switches) {
                float weight = known.cost == Cost.HIGH ? 4.0f : known.cost == Cost.MEDIUM ? 3.0f : known.cost == Cost.LOW ? 1.0f : 0.0f;
                most += weight;
                if (!HoneyduskOptions.get(known.key) || SHADED.contains(known.key) && !shaders) continue;
                sum += SHADED.contains(known.key) && fast ? weight * 0.5f : weight;
            }
        }
        return most > 0.0f ? sum / most : 0.0f;
    }

    private int closeLeft() { return width - margin() - 20; }

    private int gameLeft() { return closeLeft() - 24; }

    private int masterLeft() {
        String key = honeydusk.Keys.switchKey();
        return gameLeft() - 12 - 24 - 8 - (key.isEmpty() ? 0 : written(key) + 16) - written(Words.say("honeydusk.screen.visuals"));
    }

    private boolean overMaster(double x, double y) {
        return x >= masterLeft() - 4 && x < gameLeft() - 8 && y >= 7 && y < 27;
    }

    private boolean overClose(double x, double y) {
        return x >= closeLeft() && x < width - margin() && y >= 7 && y < 27;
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

    private static void corners(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, int behind, boolean lower) {
        graphics.fill(left, top, left + 3, top + 1, behind);
        graphics.fill(left, top + 1, left + 1, top + 3, behind);
        graphics.fill(right - 3, top, right, top + 1, behind);
        graphics.fill(right - 1, top + 1, right, top + 3, behind);
        if (!lower) return;
        graphics.fill(left, bottom - 1, left + 3, bottom, behind);
        graphics.fill(left, bottom - 3, left + 1, bottom - 1, behind);
        graphics.fill(right - 3, bottom - 1, right, bottom, behind);
        graphics.fill(right - 1, bottom - 3, right, bottom - 1, behind);
    }
    // colours that run through a line of letters: honey into dusk and back, and the greens of a meadow
    private static final int[] DUSK = Shimmer.DUSK, MEADOW = {0xFF8EE07A, 0xFFD5F28A, 0xFF7ED6A5, 0xFFB8EE8E};

    private static int blend(int[] ring, float at) { return Shimmer.blend(ring, at); }

    private void half(GuiGraphicsExtractor graphics, int top, int bottom, int left, int right, int[] ring, String name, int drawing, float time) {
        soft(graphics, left, top, right, bottom, 0x8A0C0A14);
        graphics.fill(left + 3, top, right - 3, top + 1, 0x1EFFFFFF);
        soft(graphics, left + 1, top + 1, right - 1, bottom - 1, faded(blend(ring, time * 0.05f), 0.07f));
        sign(graphics, drawing, left + 6, top + 3, blend(ring, time * 0.12f), true);
        shimmer(graphics, Type.BODY, name, left + 27, top + 8, ring, time);
        int slices = 24, from = left + 6, wide = right - left - 12;
        for (int slice = 0; slice < slices; slice++) {
            graphics.fill(from + wide * slice / slices, top + 20, from + wide * (slice + 1) / slices, top + 21, blend(ring, slice * 0.035f - time * 0.22f));
        }
    }
    private static void shimmer(GuiGraphicsExtractor graphics, Type type, String text, float x, float y, int[] ring, float time) {
        for (int letter = 0; letter < text.length(); letter++) {
            String one = text.substring(letter, letter + 1);
            type.draw(graphics, one, x, y, blend(ring, letter * 0.07f - time * 0.3f));
            x += type.width(one);
        }
    }

    private Identifier logoTexture;
    private boolean logoMissing;

    private Identifier logo() {
        if (logoTexture == null && !logoMissing) {
            try (var stream = SettingsScreen.class.getResourceAsStream("/assets/honeydusk/textures/gui/logo.png")) {
                var id = Identifier.fromNamespaceAndPath("honeydusk", "gui_logo");
                minecraft.getTextureManager().register(id, new DynamicTexture(() -> "Honeydusk logo", NativeImage.read(stream)));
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
                minecraft.getTextureManager().register(id, new DynamicTexture(() -> "Sweet Visuals drawings", NativeImage.read(stream)));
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
                graphics.blit(RenderPipelines.GUI_TEXTURED, sheet, -8 + (side == 0 ? -1 : side == 1 ? 1 : 0), -8 + (side == 2 ? -1 : side == 3 ? 1 : 0), which * 16.0f, row * 16.0f, 16, 16, 16, 16, SHEET, 32, line);
            }
            graphics.blit(RenderPipelines.GUI_TEXTURED, sheet, -7, -6, which * 16.0f, row * 16.0f, 16, 16, 16, 16, SHEET, 32, line);
        }
        graphics.blit(RenderPipelines.GUI_TEXTURED, sheet, -8, -8, which * 16.0f, row * 16.0f, 16, 16, 16, 16, SHEET, 32, color);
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
    private final java.util.Map<String, java.util.Optional<Identifier>> pictures = new java.util.HashMap<>();
    private static final int PICTURE_WIDTH = 96, PICTURE_HEIGHT = 64;
    // how many times its laid-out size each picture read so far is
    private final java.util.Map<String, Integer> pictureScale = new java.util.HashMap<>();

    private Identifier picture(String key) {
        return pictures.computeIfAbsent(key, wanted -> {
            try (var stream = SettingsScreen.class.getResourceAsStream("/assets/honeydusk/textures/gui/preview/" + wanted + ".png")) {
                if (stream == null) return java.util.Optional.empty();
                var image = NativeImage.read(stream);
                if (image.getWidth() * PICTURE_HEIGHT != image.getHeight() * PICTURE_WIDTH || image.getWidth() % PICTURE_WIDTH != 0) {
                    image.close();
                    return java.util.Optional.empty();
                }
                pictureScale.put(wanted, image.getWidth() / PICTURE_WIDTH);
                var id = Identifier.fromNamespaceAndPath("honeydusk", "gui_preview/" + wanted.replace('-', '_'));
                minecraft.getTextureManager().register(id, new DynamicTexture(() -> "Sweet Visuals drawing " + wanted, image));
                return java.util.Optional.of(id);
            } catch (java.io.IOException | RuntimeException unreadable) {
                return java.util.Optional.empty();
            }
        }).orElse(null);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        var fitted = graphics.pose();
        fitted.pushMatrix();
        fitted.scale(fit, fit);
        draw(graphics, Math.round(mouseX / fit), Math.round(mouseY / fit), partialTick);
        fitted.popMatrix();
    }

    private void draw(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        long now = Util.getMillis();
        float seconds = lastFrame == 0L ? 0.016f : Math.min(0.1f, (now - lastFrame) / 1000.0f);
        lastFrame = now;
        layOut();
        scrollGoal = Math.max(0.0f, Math.min(mostScroll(), scrollGoal));
        scroll += (scrollGoal - scroll) * Math.min(1.0f, seconds * 16.0f);
        sincePage += seconds;
        int margin = margin(), tint = PAGE_TINTS[page];
        boolean inDusk = page >= ownPages();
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
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, faded(0xFF07060C, 0.6f));
        graphics.fillGradient(0, 0, width, height, faded(mix(0xFF6FB6FF, 0xFF8B6BFF, there), 0.16f), faded(mix(0xFF5FBF7A, 0xFFFF8A5C, there), 0.10f));
        graphics.fillGradient(0, 0, width, 110, faded(tint, 0.10f), faded(tint, 0.0f));
        motes(graphics, tint, there, seconds);
        soft(graphics, listLeft() - 6, HEAD + 4, width - margin, listBottom() + 2, faded(0xFF0C0A14, 0.5f));
        graphics.fill(listLeft() - 3, HEAD + 4, width - margin - 3, HEAD + 5, faded(0xFFFFFFFF, 0.10f));        var pose = graphics.pose();
        float headIn = overshoot(sinceOpen / 0.34f), sideIn = overshoot((sinceOpen - 0.05f) / 0.36f), footIn = overshoot((sinceOpen - 0.1f) / 0.36f);

        // the head: the mark and the name, the switch for everything with its key, the way out
        pose.pushMatrix();
        pose.translate(0.0f, Math.round((headIn - 1.0f) * 44.0f));
        var logo = logo();
        if (logo != null) {
            // the logo floats: it rises and sinks a little and leans with it
            pose.pushMatrix();
            pose.translate(margin + 10, 17.0f + (float) Math.sin(shine * 2.1f) * 1.2f);
            pose.rotate((float) Math.sin(shine * 1.3f) * 0.06f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, logo, -9, -7, 0.0f, 0.0f, 20, 16, 20, 16, 20, 16, 0xFF120F0C);
            graphics.blit(RenderPipelines.GUI_TEXTURED, logo, -10, -8, 0.0f, 0.0f, 20, 16, 20, 16, 20, 16, 0xFFFFFFFF);
            pose.popMatrix();
        }
        String title = "Honeydusk";
        float pen = margin + 26;
        for (int letter = 0; letter < title.length(); letter++) {
            String one = title.substring(letter, letter + 1);
            float swell = (float) Math.max(0.0, Math.sin(sinceOpen * 7.0f - letter * 0.55f)) * (float) Math.exp(-Math.max(0.0f, sinceOpen - 0.3f) * 1.6f);
            Type.TITLE.draw(graphics, one, pen, 10 - Math.round(swell * 5.0f), mix(blend(DUSK, letter * 0.085f - shine * 0.28f), KNOB, swell * 0.6f));
            pen += Type.TITLE.width(one);
        }
        graphics.fill(margin, HEAD, width - margin, HEAD + 1, EDGE);
        boolean visuals = HoneyduskOptions.visuals(), masterHover = overMaster(mouseX, mouseY);
        int overHead = lookAt(mouseX, mouseY) >= 0 ? lookAt(mouseX, mouseY) : masterHover ? 10 : overClose(mouseX, mouseY) ? 11 : overGame(mouseX, mouseY) ? 12 : -1;
        if (overHead != pointedHead) {
            pointedHead = overHead;
            if (overHead >= 0) Sounds.point();
        }
        master.move(visuals ? 1.0f : 0.0f, seconds, 520.0f, 30.0f);
        int at = masterLeft();
        at += write(graphics, Words.say("honeydusk.screen.visuals"), at, 13, masterHover ? TEXT : MUTED) + 6;
        String key = honeydusk.Keys.switchKey();
        if (!key.isEmpty()) {
            // the key that does the same, drawn as a key
            soft(graphics, at, 9, at + written(key) + 10, 25, 0xFF2B2B2B);
            graphics.fill(at + 1, 23, at + written(key) + 9, 24, 0xFF1A1A1A);
            write(graphics, key, at + 5, 13, BODY);
            at += written(key) + 16;
        }
        lever(graphics, at, 17, master.at, master.speed, masterHover);
        boolean closeHover = overClose(mouseX, mouseY);
        soft(graphics, closeLeft(), 7, width - margin, 27, closeHover ? HOVER : ITEM);
        sign(graphics, CROSS, closeLeft() + 2, 9, closeHover ? TEXT : MUTED, closeHover);
        // the game's own screen, beside the way out
        boolean gameHover = overGame(mouseX, mouseY);
        soft(graphics, gameLeft(), 7, gameLeft() + 20, 27, gameHover ? HOVER : ITEM);
        sign(graphics, SCREEN, gameLeft() + 2, 9, gameHover ? TEXT : MUTED, gameHover);
        if (looksFit()) {
            // the looks: the one that is worn stands in running colours, the others wait as plain tabs
            int worn = look(), pointed = lookAt(mouseX, mouseY), left = looksLeft();
            for (int look = 0; look < LOOKS.length; look++) {
                String name = Words.say("honeydusk.look." + LOOKS[look]);
                int wide = lookWidth(look);
                lookRise[look].move(look == pointed ? 1.0f : 0.0f, seconds, 500.0f, 14.0f);
                int top = 8 - Math.round(lookRise[look].at * 2.0f);
                if (look == worn) {
                    for (int slice = 0; slice < 8; slice++) {
                        boolean end = slice == 0 || slice == 7;
                        graphics.fill(left + wide * slice / 8, top + (end ? 2 : 0), left + wide * (slice + 1) / 8, top + 18 - (end ? 2 : 0), blend(DUSK, look * 0.21f + slice * 0.03f - shine * 0.2f));
                    }
                    write(graphics, name, left + 7, top + 5, 0xFF201812);
                } else {
                    soft(graphics, left, top, left + wide, top + 18, look == pointed ? HOVER : ITEM);
                    write(graphics, name, left + 7, top + 5, look == pointed ? TEXT : BODY);
                }
                left += wide + 4;
            }
            int jar = left + 26;
            if (jar + 120 < masterLeft()) {
                loadShown += (load() - loadShown) * Math.min(1.0f, seconds * 6.0f);
                sign(graphics, MARK, jar - 20, 9, ACCENT, true);
                pill(graphics, jar, 10, jar + 58, 24, 0xFF0B0B0B);
                pill(graphics, jar + 1, 11, jar + 57, 23, 0xFF1C1C1C);
                int level = jar + 3 + Math.round(52.0f * loadShown);
                for (int y = 12; y < 22; y++) {
                    int wave = Math.round((float) Math.sin(shine * 4.0f + y * 0.9f) * 1.3f * Math.min(1.0f, loadShown * 8.0f));
                    int honey = mix(mix(GOOD, ACCENT, Math.min(1.0f, loadShown * 2.2f)), BAD, Math.max(0.0f, loadShown * 2.2f - 1.2f));
                    if (level + wave > jar + 3) graphics.fill(jar + 3, y, Math.min(jar + 55, level + wave), y + 1, y < 14 ? mix(honey, KNOB, 0.35f) : y > 19 ? mix(honey, 0xFF000000, 0.2f) : honey);
                }
                write(graphics, minecraft.getFps() + " " + Words.say("honeydusk.screen.fps"), jar + 64, 13, MUTED);
            }
        }
        pose.popMatrix();

        // the pages, down the left: each a drawing in its own colour on a small tile, with its name
        int overPage = pageAt(mouseX, mouseY), navLeft = margin, navRight = margin + navWidth();
        if (overPage != pointedPage) {
            pointedPage = overPage;
            if (overPage >= 0 && overPage != page) Sounds.point();
        }
        // the marker of the open page slides to it as a spring does
        for (float left = Math.min(seconds, 0.05f); left > 0.0f; left -= 0.004f) {
            float step = Math.min(left, 0.004f);
            markerSpeed += ((page - marker) * 480.0f - markerSpeed * 34.0f) * step;
            marker += markerSpeed * step;
        }
        pose.pushMatrix();
        int navSlid = Math.round((sideIn - 1.0f) * (navWidth() + margin + 20));
        pose.translate(navSlid, 0.0f);
        if (navWidth() > 30) {
            int own = ownPages();
            half(graphics, HEAD + 4, pageTop(own - 1) + 25, navLeft, navRight, MEADOW, Words.say("honeydusk.half.game"), SCREEN, shine);
            half(graphics, pageTop(own) - 24, pageTop(pages.size() - 1) + 25, navLeft, navRight, DUSK, Words.say("honeydusk.half.own"), MARK, shine);
        }
        int under = Math.max(0, Math.min(pages.size() - 1, (int) Math.floor(marker))), over = Math.min(pages.size() - 1, under + 1);
        int markerTop = Math.round(pageTop(under) + (pageTop(over) - pageTop(under)) * (marker - under)), stretch = Math.min(12, Math.round(Math.abs(markerSpeed) * 1.4f));
        int markerFrom = markerTop - (markerSpeed < 0.0f ? stretch : 0), markerTo = markerTop + 22 + (markerSpeed > 0.0f ? stretch : 0);
        if (navWidth() > 30) soft(graphics, navLeft + 3 + stretch / 4, markerFrom, navRight - 3 - stretch / 4, markerTo, HOVER);
        graphics.fill(navLeft + 3, markerFrom + 5, navLeft + 5, markerTo - 5, mix(PAGE_TINTS[Math.max(0, Math.min(pages.size() - 1, Math.round(marker)))], tint, 0.5f));
        boolean named = navWidth() > 30;

        for (int index = 0; index < pages.size(); index++) {
            int y = pageTop(index);
            boolean open = index == page, lit = open || index == overPage;
            if (named && lit && !open) soft(graphics, navLeft + 3, y, navRight - 3, y + 22, ITEM);
            // a page's drawing hops under the pointer and when its page is opened
            var hop = hops[index % hops.length];
            hop.move(index == overPage ? 1.0f : 0.0f, seconds, 520.0f, 13.0f);
            int hopped = Math.round(Math.max(-1.5f, hop.at) * 3.0f);
            soft(graphics, navLeft + 7, y + 1, navLeft + 27, y + 21, mix(0xFF1B1B1B, PAGE_TINTS[index], open ? 0.5f : lit ? 0.34f : 0.2f));
            sign(graphics, drawingOf(index), navLeft + 9, y + 3 - hopped, lit ? mix(PAGE_TINTS[index], KNOB, 0.3f) : PAGE_TINTS[index], lit);
            if (named) write(graphics, Words.say("honeydusk.page." + pages.get(index).name), navLeft + 32, y + 7, open ? TEXT : lit ? BODY : MUTED);
            if (named && pages.get(index).switches != null) {
                // how many of the page's switches are on, small at the row's end
                int on = 0;
                int counted = 0;
                for (var each : pages.get(index).switches) {
                    if (CHOICES.containsKey(each.key)) continue;
                    counted++;
                    if (HoneyduskOptions.get(each.key)) on++;
                }
                String count = on + "/" + counted;
                // only where the page's name leaves room for it
                if (navLeft + 38 + written(Words.say("honeydusk.page." + pages.get(index).name)) < navRight - 8 - written(count)) write(graphics, count, navRight - 8 - written(count), y + 7, open ? MUTED : FAINT);
            }
        }

        // the author, at the foot of the pages, where there is room for him
        if (named && height - margin - Author.TALL - 44 > pageTop(pages.size() - 1) + 26) {
            Author.draw(graphics, navLeft + navWidth() / 2, height - margin, navLeft, navRight, seconds, mouseX, mouseY, navSlid);
        }
        pose.popMatrix();

        // the page: its settings group by group, a page comes up into place as it opens
        int listLeft = listLeft(), listTop = listTop(), listRight = listRight(), listBottom = listBottom();
        boolean pictured = pictured();
        var hovered = grabbed != null ? grabbed : rowAt(mouseX, mouseY);
        if (hovered != null && hovered != shownRow) {
            shownRow = hovered;
            shownFor = 0.0f;
            if (grabbed == null) Sounds.point();
        }
        shownFor += seconds;
        graphics.enableScissor(0, HEAD + 5, width, listBottom + 2);
        Row opener = null;
        for (var row : rows) {
            if (row instanceof HeaderRow) continue;
            if (row.group != null) {
                opener = row;
                opener.groupOn = opener.groupAll = 0;
            }
            if (opener == null) continue;
            if (row.value() != null) continue;
            opener.groupAll++;
            if (row.lit()) opener.groupOn++;
        }
        int order = 0;
        for (var row : rows) {
            float coming = Math.max(0.0f, Math.min(1.0f, (sincePage - order++ * 0.014f) / 0.26f));
            float arrived = 1.0f - (1.0f - coming) * (1.0f - coming) * (1.0f - coming), popped = overshoot(coming);
            int y = listTop + row.top - Math.round(scroll) + Math.round((1.0f - arrived) * 12.0f * pageWay);
            int left = listLeft + row.left, right = listLeft + row.right, bottom = y + row.height;
            if (bottom < listTop - 4 || y > listBottom) continue;
            if (row instanceof HeaderRow) {
                graphics.fill(left + 1, y + 6, left + 5, y + 10, mix(GROUND, tint, arrived));
                int name = write(graphics, row.name().toUpperCase(java.util.Locale.ROOT), left + 10, y + 4, mix(GROUND, MUTED, arrived));
                graphics.fill(left + 16 + name, y + 8, right, y + 9, mix(GROUND, EDGE, arrived));
                continue;
            }
            row.lift.move(row == hovered ? 1.0f : 0.0f, seconds, 460.0f, 17.0f);
            row.squash.move(0.0f, seconds, 620.0f, 13.0f);
            row.lifted = Math.max(0.0f, Math.min(1.0f, row.lift.at));
            if (pictured) {
                if (row.group != null) {
                    // the group it opens is named above it, up to where the next group's name begins
                    graphics.enableScissor(left, y, right, y + LABEL);
                    graphics.fill(left + 1, y + 3, left + 4, y + 6, mix(GROUND, tint, arrived));
                    int labelled = write(graphics, row.group, left + 8, y + 1, mix(GROUND, MUTED, arrived));
                    // how many of the group are on, where the card is wide enough to hold it whole
                    String count = row.groupOn + "/" + row.groupAll;
                    if (left + 14 + labelled + written(count) <= right) write(graphics, count, left + 14 + labelled, y + 1, mix(GROUND, row.groupOn > 0 ? mix(FAINT, tint, 0.5f) : FAINT, arrived));
                    graphics.disableScissor();
                }
                y += LABEL;
                int pictureBottom = y + PICTURE_HEIGHT * zoom;
                float goal = row.lit() ? 1.0f : 0.0f;
                spring(row, goal, seconds);
                float middleX = (left + right) / 2.0f, middleY = (y + pictureBottom) / 2.0f;
                float size = (0.5f + 0.5f * popped) * (1.0f + 0.028f * row.lift.at), flat = row.squash.at * 0.11f;
                boolean wobbly = row.jelly(seconds, row == grabbed && pulledMost >= 5.0f);
                pose.pushMatrix();
                pose.translate(middleX, middleY);
                pose.rotate(row.lift.speed * 0.0035f + row.squash.speed * 0.0012f);
                pose.scale(size * (1.0f - flat * 0.6f), size * (1.0f + flat));
                pose.translate(-middleX, -middleY);
                int behind = mix(GROUND, tint, row.lifted * arrived);
                if (!wobbly) soft(graphics, left + 1, y + 3, right + 1, pictureBottom + 3, faded(0xFF000000, 0.35f * arrived));
                if (row.lifted > 0.04f && !wobbly) {
                    // a glow in the page's colour gathers round the card under the pointer
                    for (int ring = 4; ring >= 2; ring--) soft(graphics, left - ring, y - ring, right + ring, pictureBottom + ring, faded(tint, 0.07f * row.lifted * (5 - ring)));
                    soft(graphics, left - 1, y - 1, right + 1, pictureBottom + 1, behind);
                }
                var shows = row.picture() == null ? null : picture(row.picture());
                int shade = Math.round(255.0f * Math.min(1.0f, 0.32f + 0.58f * row.slid + 0.10f * row.lifted) * arrived);
                if (shows != null) {
                    int fine = pictureScale.getOrDefault(row.picture(), 1);
                    int ink = 0xFF000000 | shade << 16 | shade << 8 | shade;
                    if (wobbly) {
                        int tall = pictureBottom - y;
                        soft(graphics, left + 1 + Math.round(row.jellyX[BANDS / 2].at), y + 3 + Math.round(row.jellyY[0].at), right + 1 + Math.round(row.jellyX[BANDS / 2].at),
                                pictureBottom + 3 + Math.round(row.jellyY[BANDS].at), faded(0xFF000000, 0.3f * arrived));
                        float shifted = row.jellyY[0].at;
                        for (int line = 0; line < tall; line++) {
                            float along = (line + 1) * BANDS / (float) tall;
                            int band = Math.min(BANDS - 1, (int) along);
                            float part = along - band, eased = part * part * (3.0f - 2.0f * part);
                            float next = row.jellyY[band].at + (row.jellyY[band + 1].at - row.jellyY[band].at) * eased;
                            int from = y + line + Math.round(shifted), to = y + line + 1 + Math.round(next);
                            int aside = Math.round(row.jellyX[band].at + (row.jellyX[band + 1].at - row.jellyX[band].at) * eased);
                            int bulge = Math.round((shifted - next) * BANDS * 0.3f) - (line == 0 || line == tall - 1 ? 2 : line == 1 || line == tall - 2 ? 1 : 0);
                            shifted = next;
                            if (to <= from) continue;
                            graphics.blit(RenderPipelines.GUI_TEXTURED, shows, left + aside - bulge, from, 0.0f, PICTURE_HEIGHT * fine * line / (float) tall, right - left + 2 * bulge, to - from,
                                    PICTURE_WIDTH * fine, Math.max(1, PICTURE_HEIGHT * fine / tall), PICTURE_WIDTH * fine, PICTURE_HEIGHT * fine, ink);
                            // a wet light along its top and a shade along its foot
                            if (line == 1) graphics.fill(left + aside - bulge + 2, from, right + aside + bulge - 2, to, 0x48FFFFFF);
                            if (line >= tall - 3 && line < tall - 1) graphics.fill(left + aside - bulge + 1, from, right + aside + bulge - 1, to, 0x38000000);
                        }
                    } else {
                        graphics.blit(RenderPipelines.GUI_TEXTURED, shows, left, y, 0.0f, 0.0f, right - left, pictureBottom - y, PICTURE_WIDTH * fine, PICTURE_HEIGHT * fine,
                                PICTURE_WIDTH * fine, PICTURE_HEIGHT * fine, ink);
                    }
                } else {
                    graphics.fillGradient(left, y, right, pictureBottom, mix(ITEM, tint, 0.34f * arrived * (0.5f + 0.5f * row.slid)), mix(ITEM, tint, 0.1f * arrived));
                    pose.pushMatrix();
                    pose.translate((left + right) / 2.0f, (y + pictureBottom) / 2.0f);
                    pose.scale(3.0f * zoom, 3.0f * zoom);
                    plain = true;
                    sign(graphics, drawingOf(page), -8, -8, faded(mix(tint, KNOB, 0.25f), arrived * (0.45f + 0.55f * row.slid)), row == hovered);
                    plain = false;
                    pose.popMatrix();
                }
                row.gleamed = row == hovered ? row.gleamed + seconds : 0.0f;
                if (row.gleamed > 0.0f && row.gleamed < 0.5f && !wobbly) {
                    // a slanted band of light runs across the picture once
                    int tall = pictureBottom - y, run = Math.round((right - left + tall) * row.gleamed / 0.5f) - tall / 2;
                    for (int step = 0; step < 8; step++) {
                        int from = Math.max(left, left + run + (7 - step) * tall / 16), to = Math.min(right, from + 14);
                        if (to > from) graphics.fill(from, y + tall * step / 8, to, y + tall * (step + 1) / 8, faded(0xFFFFFFFF, 0.22f * (1.0f - row.gleamed / 0.5f)));
                    }
                }
                if (!wobbly) {
                    graphics.fill(left + 3, y, right - 3, y + 1, 0x38FFFFFF);
                    graphics.fill(left + 3, pictureBottom - 2, right - 3, pictureBottom, 0x38000000);
                }
                if (!wobbly) corners(graphics, left, y, right, pictureBottom, behind, true);
                // the switch rides the card's top line, the name its bottom line
                pose.pushMatrix();
                if (wobbly) pose.translate(row.jellyX[0].at, row.jellyY[0].at);
                if (arrived > 0.6f) {
                    // it stands on a dark plate, so it reads on any picture
                    int switchLeft = right - 31, switchTop = y + 4;
                    soft(graphics, switchLeft - 3, switchTop - 1, switchLeft + 27, switchTop + 13, 0xD0101010);
                    if (row.value() == null) lever(graphics, switchLeft, switchTop + 6, row.slid, row.sliding, row == hovered);
                    else write(graphics, row.value(), switchLeft + 12 - written(row.value()) / 2, switchTop + 2, row == hovered ? WARM : TEXT);
                    if (row.burst) {
                        row.burst = false;
                        burst(switchLeft + 18, switchTop + 6, tint);
                    }
                }
                pose.popMatrix();
                pose.pushMatrix();
                if (wobbly) pose.translate(row.jellyX[BANDS].at, row.jellyY[BANDS].at);
                int ink = mix(GROUND, mix(row.lit() ? BODY : FAINT, TEXT, row.lifted), arrived);
                for (int line = 0; line < Math.min(zoom == 1 ? 2 : 1, row.lines.size()); line++) {
                    write(graphics, row.lines.get(line), left + 2, pictureBottom + 5 + line * 10, ink);
                }
                pose.popMatrix();
                pose.popMatrix();
                continue;
            }
            // a row leans towards the pointer and dips under a press
            int nudge = Math.round(row.lift.at * 3.0f);
            left += nudge;
            right += nudge;
            y += Math.round(row.squash.at * -3.0f);
            bottom = y + row.height;
            int face = mix(GROUND, mix(ITEM, HOVER, row.lifted), arrived);
            soft(graphics, left + 1, y + 2, right + 1, bottom + 2, faded(0xFF000000, 0.28f * arrived));
            soft(graphics, left, y, right, bottom, face);
            int middle = (y + bottom) / 2;
            graphics.enableScissor(left, y, right - 6 - row.controlWidth() - 5, bottom);
            write(graphics, row.name(), left + 6, middle - 4, mix(face, row.lit() ? TEXT : MUTED, arrived));
            graphics.disableScissor();
            if (arrived > 0.6f) row.drawControl(graphics, right - 6 - control, middle, right - 6, row == hovered, seconds);
        }
        graphics.disableScissor();
        float most = mostScroll();
        if (scroll > 1.0f) graphics.fillGradient(listLeft - 6, HEAD + 5, width - margin, HEAD + 26, faded(0xFF0C0A14, 0.92f), 0x000C0A14);
        if (scroll < most - 1.0f) graphics.fillGradient(listLeft - 6, listBottom - 20, width - margin, listBottom + 2, 0x000C0A14, faded(0xFF0C0A14, 0.92f));
        if (most > 0.0f) {
            int track = listBottom - listTop, bar = Math.max(14, Math.round(track * track / (track + most)));
            int from = listTop + Math.round((track - bar) * scroll / most);
            pill(graphics, listRight + 3, from, listRight + 6, from + bar, mix(0xFF3E3E3E, tint, 0.5f));
        }

        sparks(graphics, seconds);

        pose.pushMatrix();
        pose.translate(0.0f, Math.round((1.0f - footIn) * 70.0f));
        int barTop = barTop(), inner = listLeft + 4, innerRight = width - margin - 8;
        soft(graphics, listLeft - 6, barTop, width - margin, height - margin, 0xE61A1820);
        graphics.fill(listLeft - 3, barTop, width - margin - 3, barTop + 1, 0x1EFFFFFF);
        graphics.fill(listLeft - 6, barTop + 6, listLeft - 4, height - margin - 6, tint);
        if (shownRow == null) {
            sign(graphics, drawingOf(page), inner - 1, barTop + 6, tint, true);
            Type.TITLE.draw(graphics, Words.say("honeydusk.page." + pages.get(page).name), inner + 20, barTop + 7, TEXT);
            if (pictured) {
                // what the hand can do with a card, each on the key that does it
                int at3 = inner;
                for (String hint : new String[] {"click", "pull"}) {
                    String cap = Words.say("honeydusk.hint." + hint + ".key"), does = Words.say("honeydusk.hint." + hint);
                    soft(graphics, at3, barTop + 28, at3 + written(cap) + 10, barTop + 43, 0xFF34323C);
                    graphics.fill(at3 + 1, barTop + 41, at3 + written(cap) + 9, barTop + 43, 0xFF1C1A22);
                    write(graphics, cap, at3 + 5, barTop + 31, TEXT);
                    at3 += written(cap) + 16;
                    at3 += write(graphics, does, at3, barTop + 31, MUTED) + 14;
                }
            } else {
                write(graphics, Words.say(pages.get(page).name.equals(NUMBERS) ? "honeydusk.screen.the_numbers" : "honeydusk.screen.the_games_own_options"), inner, barTop + 31, MUTED);
            }
            pose.popMatrix();
            return;
        }
        float risen = Math.min(1.0f, shownFor / 0.15f);
        pose.translate(0.0f, Math.round((1.0f - overshoot(shownFor / 0.22f)) * 8.0f));
        int at2 = inner + (int) Math.ceil(Type.TITLE.draw(graphics, shownRow.name(), inner, barTop + 7, mix(WINDOW, TEXT, risen))) + 12;
        if (shownRow.cost() != null) {
            int color = shownRow.cost() == Cost.HIGH ? BAD : shownRow.cost() == Cost.MEDIUM ? WARN : shownRow.cost() == Cost.LOW ? GOOD : FAINT;
            int drops = shownRow.cost() == Cost.HIGH ? 3 : shownRow.cost() == Cost.MEDIUM ? 2 : shownRow.cost() == Cost.LOW ? 1 : 0;
            String cost = switch (shownRow.cost()) {
                case NONE -> Words.say("honeydusk.screen.costs_nothing");
                case LOW -> Words.say("honeydusk.screen.light");
                case MEDIUM -> Words.say("honeydusk.screen.medium_cost");
                case HIGH -> Words.say("honeydusk.screen.heavy");
            };
            for (int drop = 0; drop < 3; drop++) {
                int x = at2 + drop * 8, shade = drop < drops ? color : 0xFF3A3A3A;
                graphics.fill(x + 2, barTop + 9, x + 4, barTop + 11, shade);
                pill(graphics, x, barTop + 11, x + 6, barTop + 18, shade);
            }
            at2 += 28 + write(graphics, cost, at2 + 28, barTop + 11, mix(WINDOW, MUTED, risen)) + 10;
        }
        String takes = restartNeeded ? Words.say("honeydusk.screen.restart_to_finish") : switch (shownRow.takes()) {
            case NOTHING -> Words.say("honeydusk.screen.takes_effect_at_once");
            case LAND -> Words.say("honeydusk.screen.the_land_is_drawn_again_on");
            case SHADERS -> Words.say("honeydusk.screen.shaders_are_read_again_on_closing");
            case RESTART -> Words.say("honeydusk.screen.takes_a_restart_of_the_game");
        };
        if (innerRight - written(takes) - 14 > at2) {
            boolean grave = restartNeeded || shownRow.takes() == Takes.RESTART;
            soft(graphics, innerRight - written(takes) - 14, barTop + 6, innerRight, barTop + 21, grave ? mix(WINDOW, WARN, 0.25f) : 0xFF2C2C2C);
            write(graphics, takes, innerRight - written(takes) - 7, barTop + 10, grave ? WARN : MUTED);
        }
        String about = shownRow.about().isEmpty() ? Words.say("honeydusk.screen.one_of_the_games_own_options") : shownRow.about();
        var told = Type.BODY.wrap(about, innerRight - inner);
        for (int line = 0; line < Math.min(2, told.size()); line++) {
            write(graphics, told.get(line), inner, barTop + 30 + line * 11, mix(WINDOW, BODY, risen));
        }
        pose.popMatrix();
    }
    private void click() { Sounds.press(); }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        double x = (event.x() / fit), y = (event.y() / fit);
        int overPage = pageAt(x, y);
        if (overPage >= 0) {
            if (overPage != page) {
                showPage(overPage);
                Sounds.page();
            }
            return true;
        }
        if (navWidth() > 30 && Author.over(x, y, margin() + navWidth() / 2, height - margin())) {
            Author.poke();
            Sounds.hello();
            burst(margin() + navWidth() / 2.0f, height - margin() - Author.TALL * 0.6f, ACCENT);
            return true;
        }
        int look = lookAt(x, y);
        if (look >= 0) {
            wear(look);
            burst((float) x, 18.0f, blend(DUSK, look * 0.21f));
            return true;
        }
        if (overMaster(x, y)) {
            HoneyduskOptions.set("visuals", !HoneyduskOptions.visuals());
            noteChange(Takes.LAND);
            Sounds.all(HoneyduskOptions.visuals());
            Author.remark(HoneyduskOptions.visuals() ? "on" : "off");
            return true;
        }
        if (overClose(x, y)) {
            onClose();
            return true;
        }
        if (overGame(x, y)) {
            click();
            finish();
            openingGameSettings = true;
            try {
                minecraft.gui.setScreen(new VideoSettingsScreen(parent, minecraft, minecraft.options));
            } finally {
                openingGameSettings = false;
            }
            return true;
        }
        var row = rowAt(x, y);
        if (row == null) return super.mouseClicked(event, doubled);
        grabbed = row;
        grabX = x;
        grabY = y;
        pulledMost = 0.0f;
        squelched = 0;
        grabButton = event.button();
        row.heldAt = (float) Math.max(0.0, Math.min(1.0, (y - (listTop() + row.top - scroll + LABEL)) / (double) (PICTURE_HEIGHT * zoom)));
        if (!pictured()) {
            row.click(x - (listLeft() + row.right - 6 - control), event.button());
            row.squash.speed -= 11.0f;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (grabbed == null) return super.mouseDragged(event, dx, dy);
        if (pictured()) {
            // the further it is pulled the harder it holds back, and it never comes away altogether
            double awayX = (event.x() / fit) - grabX, awayY = (event.y() / fit) - grabY;
            grabbed.pullX.at = (float) (70.0 * Math.tanh(awayX / 90.0));
            grabbed.pullY.at = (float) (48.0 * Math.tanh(awayY / 70.0));
            grabbed.pullX.speed = grabbed.pullY.speed = 0.0f;
            float pulled = (float) Math.hypot(grabbed.pullX.at, grabbed.pullY.at);
            pulledMost = Math.max(pulledMost, pulled);
            if ((int) (pulled / 13.0f) != squelched) {
                squelched = (int) (pulled / 13.0f);
                Sounds.stretch(pulled / 100.0f);
            }
            return true;
        }
        grabbed.drag((event.x() / fit) - (listLeft() + grabbed.right - 6 - control));
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (grabbed == null) return super.mouseReleased(event);
        if (pictured()) {
            if (pulledMost < 5.0f) {
                grabbed.click(0.0, grabButton);
                grabbed.squash.speed -= 11.0f;
                grabbed.quiver(90.0f);
                Sounds.tap();
            } else {
                Sounds.snap(Math.min(1.0f, pulledMost / 100.0f));
                if (pulledMost > 62.0f) Author.remark("slime");
            }
            grabbed.pullX.at = grabbed.pullY.at = 0.0f;
            grabbed = null;
            return true;
        }
        grabbed.release();
        grabbed = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double across, double along) {
        float most = mostScroll(), goal = Math.max(0.0f, Math.min(most, scrollGoal - (float) along * 28.0f));
        if (goal != scrollGoal) Sounds.roll(most > 0.0f ? goal / most : 0.0f);
        else if (most > 0.0f) Sounds.end();
        scrollGoal = goal;
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        // left and right step through the pages, as do up and down
        if (event.key() == 265 || event.key() == 264 || event.key() == 263 || event.key() == 262) {
            showPage(Math.floorMod(page + (event.key() == 264 || event.key() == 262 ? 1 : -1), pages.size()));
            Sounds.page();
            return true;
        }
        return super.keyPressed(event);
    }

    private void finish() {
        if (grabbed != null) grabbed.release();
        grabbed = null;
        HoneyduskOptions.save();
        minecraft.options.save();
        if (shadersChanged) minecraft.reloadResourcePacks();
        else if (landChanged && minecraft.level != null) minecraft.levelExtractor.allChanged();
        landChanged = shadersChanged = false;
    }

    @Override
    public void onClose() {
        Sounds.shut();
        finish();
        minecraft.gui.setScreen(parent);
    }
}