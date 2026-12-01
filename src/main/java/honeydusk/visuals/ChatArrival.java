package honeydusk.visuals;

import honeydusk.HoneyduskOptions;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;

public final class ChatArrival {
    public static final int SLIDE = 1, RISE = 2, POP = 3, TYPED = 4, SWING = 5;
    // how long a line takes to settle, in seconds
    private static final float SETTLE = 0.32f;
    // a typed line shows a letter every so many seconds, within these bounds for the whole line
    private static final float LETTER = 0.02f, TYPED_LEAST = 0.25f, TYPED_MOST = 0.9f;
    private static final int KEPT = 64;
    // when the messages of each recent tick came, by the tick they carry
    private static final int[] TICKS = new int[KEPT];
    private static final long[] WHENS = new long[KEPT];
    private static boolean fresh;
    private static int drawn = Integer.MIN_VALUE;

    private ChatArrival() {}

    public static boolean on() { return HoneyduskOptions.chatArrival(); }

    // a message is new while the chat takes it in, and not when the chat lays its old lines out again
    public static void taking(boolean now) { fresh = now; }

    public static void arrived(int tick) {
        if (!fresh || !on()) return;
        int slot = Math.floorMod(tick, KEPT);
        if (TICKS[slot] == tick && WHENS[slot] != 0L) return;
        TICKS[slot] = tick;
        WHENS[slot] = System.nanoTime();
        if (HoneyduskOptions.chatSound()) honeydusk.gui.Sounds.line();
    }

    public static void line(int addedTick) { drawn = addedTick; }

    private static float age() {
        int slot = Math.floorMod(drawn, KEPT);
        if (TICKS[slot] != drawn || WHENS[slot] == 0L) return Float.MAX_VALUE;
        return (System.nanoTime() - WHENS[slot]) / 1.0e9f;
    }

    public static void draw(ActiveTextCollector text, TextAlignment alignment, int x, int y, ActiveTextCollector.Parameters parameters, FormattedCharSequence message) {
        // a faster chat is the same motion with its clock running quicker
        float age = on() ? age() * HoneyduskOptions.chatSpeed() : Float.MAX_VALUE;
        int style = HoneyduskOptions.chatStyle();
        if (style == TYPED) {
            int letters = count(message);
            float whole = Math.max(TYPED_LEAST, Math.min(TYPED_MOST, letters * LETTER));
            if (age < whole) message = cut(message, (int) (letters * age / whole));
            text.accept(alignment, x, y, parameters, message);
            return;
        }
        if (age >= SETTLE) {
            text.accept(alignment, x, y, parameters, message);
            return;
        }
        float left = 1.0f - age / SETTLE, eased = 1.0f - left * left * left, away = 1.0f - eased;
        // the middle of the line's height, which a pop and a swing turn about
        float middle = y + 4.5f;
        var pose = new Matrix3x2f(parameters.pose());
        switch (style) {
            case RISE -> pose.translate(0.0f, away * 7.0f);
            case POP -> pose.translate(0.0f, middle).scale(1.0f + 0.2f * away).translate(0.0f, -middle);
            case SWING -> pose.translate(0.0f, middle).rotate(-0.1f * away).translate(0.0f, -middle);
            default -> pose.translate(-28.0f * away, 0.0f);
        }
        text.accept(alignment, x, y, parameters.withPose(pose).withOpacity(parameters.opacity() * eased), message);
    }

    private static int count(FormattedCharSequence message) {
        int[] letters = {0};
        message.accept((position, style, codePoint) -> {
            letters[0]++;
            return true;
        });
        return letters[0];
    }

    private static FormattedCharSequence cut(FormattedCharSequence message, int shown) {
        return sink -> {
            int[] at = {0};
            return message.accept((position, style, codePoint) -> at[0]++ < shown && sink.accept(position, style, codePoint));
        };
    }
}
