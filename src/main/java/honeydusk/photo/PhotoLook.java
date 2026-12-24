package honeydusk.photo;

import honeydusk.Honeydusk;
import honeydusk.HoneyduskOptions;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

// everything that can be chosen in photo mode, kept in a file of its own
public final class PhotoLook {
    private static final Properties KEPT = read();
    private static final List<Setting> ALL = new ArrayList<>();

    static final int BEHIND = 0, FRONT = 1, EYES = 2;
    static final int NO_FILTER = 0, HONEY = 1, DUSK = 2, COLD = 3, FILM = 4, MONO = 5;
    static final int NO_FRAME = 0, CINEMA = 1, SQUARE = 2, POLAROID = 3;
    static final int LIVE = -1;
    static final int LONGEST_CAPTION = 26;

    static final Setting PLACE = new Setting("place", 0, 2, 1, BEHIND);
    static final Setting FIELD = new Setting("field", 20, 100, 1, 60);
    static final Setting ROLL = new Setting("roll", -45, 45, 1, 0);
    // the focus stands on a scale that is fine up close and coarse far away
    static final Setting FOCUS = new Setting("focus", 0, 200, 1, 69);
    static final Setting BLUR = new Setting("blur", 0, 100, 5, 0);
    static final Setting FREEZE = new Setting("freeze", 0, 1, 1, 1);

    // ten minutes a step, a day has 144 of them
    static final Setting TIME = new Setting("time", LIVE, 143, 1, LIVE);
    static final Setting WEATHER = new Setting("weather", 0, 3, 1, 0);
    static final Setting EXPOSURE = new Setting("exposure", -20, 20, 1, 0);
    static final Setting WARMTH = new Setting("warmth", -100, 100, 5, 0);
    static final Setting CONTRAST = new Setting("contrast", -100, 100, 5, 0);
    static final Setting COLOUR = new Setting("colour", -100, 100, 5, 0);

    static final Setting FILTER = new Setting("filter", 0, 5, 1, NO_FILTER);
    static final Setting STRENGTH = new Setting("strength", 0, 100, 5, 80);
    static final Setting VIGNETTE = new Setting("vignette", 0, 100, 5, 0);
    static final Setting GRAIN = new Setting("grain", 0, 100, 5, 0);

    static final Setting FRAME = new Setting("frame", 0, 3, 1, NO_FRAME);
    static final Setting MARK = new Setting("mark", 0, 1, 1, 1);
    static final Setting GRID = new Setting("grid", 0, 1, 1, 0);
    static final Setting SIZE = new Setting("size", 0, 2, 1, 0);

    static final Setting POSE = new Setting("pose", 0, 7, 1, 0);
    static final Setting FACING = new Setting("facing", 0, 1, 1, 0);

    static String caption = given("caption", "");

    private PhotoLook() {}

    static final class Setting {
        final String key;
        final int low, high, step, standard;
        private int value;
        // follows the value softly, so nothing in the picture jumps
        private float eased;

        Setting(String key, int low, int high, int step, int standard) {
            this.key = key;
            this.low = low;
            this.high = high;
            this.step = step;
            this.standard = standard;
            int kept = standard;
            try {
                kept = Integer.parseInt(given(key, Integer.toString(standard)).strip());
            } catch (NumberFormatException unreadable) {
                kept = standard;
            }
            value = Math.clamp(kept, low, high);
            eased = value;
            ALL.add(this);
        }

        int value() { return value; }

        boolean on() { return value != 0; }

        float eased() { return eased; }

        boolean changed() { return value != standard; }

        boolean set(int wanted) {
            int stepped = Math.clamp(low + Math.round((wanted - low) / (float) step) * step, low, high);
            if (stepped == value) return false;
            value = stepped;
            return true;
        }

        void reset() { value = standard; }
    }

    static void ease(float seconds) {
        float share = 1.0f - (float) Math.exp(-seconds * 11.0f);
        for (var setting : ALL) {
            setting.eased += (setting.value - setting.eased) * share;
            if (Math.abs(setting.value - setting.eased) < 0.002f) setting.eased = setting.value;
        }
    }

    static void settle() { for (var setting : ALL) setting.eased = setting.value; }

    static float focusBlocks() { return blocks(FOCUS.eased()); }

    static float blocks(float share) { return 0.5f * (float) Math.pow(256.0, share / 200.0); }

    static int focusFor(float blocks) { return Math.round((float) (Math.log(Math.max(0.5f, blocks) / 0.5) / Math.log(256.0)) * 200.0f); }

    static void save() {
        var values = new Properties();
        for (var setting : ALL) values.setProperty(setting.key, Integer.toString(setting.value));
        values.setProperty("caption", caption);
        try {
            HoneyduskOptions.write(values, Honeydusk.configDirectory().resolve("honeydusk-photo.properties"), "Honeydusk photo mode");
        } catch (IOException unwritable) {
            Honeydusk.LOG.warn("Honeydusk could not keep the photo mode's settings: {}", unwritable.toString());
        }
    }

    private static String given(String key, String standard) { return System.getProperty("honeydusk.photo." + key, KEPT.getProperty(key, standard)); }

    private static Properties read() {
        var values = new Properties();
        var file = Honeydusk.configDirectory().resolve("honeydusk-photo.properties");
        if (!Files.isRegularFile(file)) return values;
        try (var input = Files.newInputStream(file)) {
            values.load(input);
        } catch (IOException | IllegalArgumentException unreadable) {
            Honeydusk.LOG.warn("Honeydusk could not read the photo mode's settings: {}", unreadable.toString());
        }
        return values;
    }
}
