package honeydusk.budget;

import com.mojang.blaze3d.systems.RenderSystem;
import honeydusk.Honeydusk;
import honeydusk.HoneyduskOptions;
import honeydusk.Words;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import net.minecraft.client.Minecraft;

// what was measured on this PC, kept beside the settings
public final class Costs {
    // milliseconds on the graphics card and on the processor, each with how far the true value may lie from it
    public record Cost(double card, double cardGive, double hand, double handGive) {
        boolean cardSure() { return Math.abs(card) > cardGive && Math.abs(card) >= LEAST; }

        boolean handSure() { return Math.abs(hand) > handGive && Math.abs(hand) >= LEAST; }
    }

    // less than this many milliseconds is never told
    private static final double LEAST = 0.02;
    // the effects that are drawn as sprites and share one measured cost
    static final Set<String> SPRITES = Set.of("falling-leaves", "floating-petals", "leaf-litter", "drifting-seeds", "marsh-life", "water-ripples", "splashes", "boat-wake",
            "waterfall-foam", "sea-glow", "cave-dust", "nether-mist", "shining-ores", "fireflies", "lava-bubbles", "portal-motes", "end-motes", "morning-mist", "slanted-rain", "sandstorms", "lamp-life");
    // the full and the lean shaders with nothing switched on in them
    static final String FULL_BASE = "full-base", FAST_BASE = "fast-base";

    private static Map<String, Cost> costs;
    private static double card, hand;
    // the switches that were on while the frame was measured
    private static Set<String> on = Set.of();
    private static String device = "";
    private static int width, height;
    // counts up with every measuring, so what is built from the costs knows when to build again
    private static int measured;

    private Costs() {}

    private static Path file() { return Honeydusk.configDirectory().resolve("honeydusk-costs.properties"); }

    private static String device() { return RenderSystem.getDevice().getDeviceInfo().name(); }

    static void keep(Map<String, Cost> found, double frameCard, double frameHand) {
        costs = Map.copyOf(found);
        card = Math.max(0.0, frameCard);
        hand = frameHand;
        device = device();
        width = Minecraft.getInstance().getWindow().getWidth();
        height = Minecraft.getInstance().getWindow().getHeight();
        measured++;
        on = HoneyduskOptions.keys().stream().filter(HoneyduskOptions::get).collect(java.util.stream.Collectors.toUnmodifiableSet());
        var values = new Properties();
        values.setProperty("device", device);
        values.setProperty("size", width + "x" + height);
        values.setProperty("frame", card + " " + hand);
        values.setProperty("on", String.join(" ", on));
        for (var each : costs.entrySet()) {
            var cost = each.getValue();
            values.setProperty("cost." + each.getKey(), cost.card + " " + cost.cardGive + " " + cost.hand + " " + cost.handGive);
        }
        try (var output = Files.newOutputStream(file())) {
            values.store(output, "What Honeydusk's effects cost on this PC, in milliseconds");
        } catch (IOException unwritable) {
            Honeydusk.LOG.warn("Could not write {}: {}", file(), unwritable.toString());
        }
    }

    private static Map<String, Cost> known() {
        if (costs != null) return costs;
        costs = Map.of();
        if (!Files.isRegularFile(file())) return costs;
        var values = new Properties();
        var read = new HashMap<String, Cost>();
        try (var input = Files.newInputStream(file())) {
            values.load(input);
            // what another graphics card took says nothing about this one
            if (!device().equals(values.getProperty("device"))) return costs;
            double[] frame = numbers(values.getProperty("frame", "0 0"));
            for (String name : values.stringPropertyNames()) {
                if (!name.startsWith("cost.")) continue;
                double[] four = numbers(values.getProperty(name));
                read.put(name.substring(5), new Cost(four[0], four[1], four[2], four[3]));
            }
            String[] size = values.getProperty("size", "0x0").split("x");
            width = Integer.parseInt(size[0]);
            height = Integer.parseInt(size[1]);
            card = frame[0];
            hand = frame[1];
            on = Set.of(values.getProperty("on", "").split(" "));
            device = device();
            costs = Map.copyOf(read);
        } catch (IOException | RuntimeException unreadable) {
            Honeydusk.LOG.warn("Could not read {}: {}", file(), unreadable.toString());
        }
        return costs;
    }

    private static double[] numbers(String line) {
        String[] parts = line.strip().split(" ");
        var found = new double[parts.length];
        for (int each = 0; each < parts.length; each++) found[each] = Double.parseDouble(parts[each]);
        return found;
    }

    public static boolean any() { return !known().isEmpty(); }

    public static int measured() { return measured; }

    public static double card() { return any() ? card : 0.0; }

    public static double hand() { return any() ? hand : 0.0; }

    // the frame as measured, in milliseconds
    public static double frame() { return Math.max(card(), hand()); }

    static Set<String> keys() { return known().keySet(); }

    public static Cost of(String key) { return known().get(key); }

    // the cost an effect is told by: its own, or that of all sprites for those that share it
    private static Cost told(String key) {
        var own = of(key);
        return own != null || !SPRITES.contains(key) ? own : of(Meter.SPRITES);
    }

    // whether an effect was on while the frame was measured
    static boolean was(String key) { return on.contains(key); }

    // where an effect weighs more, which is what the frame waits for
    private static boolean onCard(Cost cost) {
        if (cost.cardSure() != cost.handSure()) return cost.cardSure();
        return card >= hand;
    }

    // what is written on an effect's card once it was measured, or null while there is only the guess, in full with how sure it is and the frames it comes to
    public static String words(String key, boolean full) {
        if (HoneyduskOptions.visuals() && key.equals("shaders") && of(key) == null) return null;
        var cost = told(key);
        if (cost == null) return null;
        if (!cost.cardSure() && !cost.handSure()) return Words.say("honeydusk.budget.too_small");
        boolean onCard = onCard(cost);
        double took = onCard ? cost.card : cost.hand, give = onCard ? cost.cardGive : cost.handGive;
        String told = number(Math.abs(took), Math.abs(took) >= 9.95 ? 1 : 2) + (full ? " ± " + number(Math.max(0.01, give), 2) : "") + " " + Words.say("honeydusk.budget.ms");
        String line = Words.say(took < 0.0 ? "honeydusk.budget.saves" : onCard ? "honeydusk.budget.costs" : "honeydusk.budget.costs_hand").formatted(told);
        if (!full) return line;
        long frames = frames(took, was(key) || of(key) == null);
        if (frames != 0L && onCard == card >= hand) line += Words.say(took < 0.0 ? "honeydusk.budget.frames_more" : "honeydusk.budget.frames_less").formatted(Math.abs(frames));
        if (of(key) == null) line += Words.say("honeydusk.budget.together");
        return line;
    }

    // how many frames a second an effect takes, from the measured frame that had it or had it not
    private static long frames(double took, boolean had) {
        double with = had ? frame() : frame() + took, without = with - took;
        return with <= 0.1 || without <= 0.1 ? 0L : Math.round(1000.0 / without - 1000.0 / with);
    }

    // how much of the measured frame an effect takes, 0 nothing to 3 a lot, or -1 while there is only the guess
    public static int weight(String key) {
        var cost = told(key);
        if (cost == null) return -1;
        if (!cost.cardSure() && !cost.handSure()) return 0;
        double share = (onCard(cost) ? cost.card : cost.hand) / Math.max(0.1, frame());
        return share < 0.01 ? 0 : share < 0.05 ? 1 : share < 0.1 ? 2 : 3;
    }

    static String number(double value, int places) {
        String text = String.format(Locale.ROOT, "%." + places + "f", value);
        return Words.say("honeydusk.budget.comma").equals(",") ? text.replace('.', ',') : text;
    }

    // when and on what it was measured, for the line under the button
    static String where() { return any() ? device + ", " + width + "x" + height : ""; }
}
