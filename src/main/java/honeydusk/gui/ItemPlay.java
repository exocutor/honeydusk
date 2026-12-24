package honeydusk.gui;

import honeydusk.HoneyduskOptions;
import java.util.IdentityHashMap;
import net.minecraft.util.Util;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;

public final class ItemPlay {
    // how much larger an item under the pointer grows, and how far it rises, in pixels
    private static final float LIFT_SCALE = 0.12f, LIFT_RISE = 1.0f;
    // how deep an item squashes as it lands in a slot, and for how long it wobbles, in seconds
    private static final float SQUASH = 0.2f, WOBBLE = 0.45f;
    // a screen just opened lays its items out without any of them landing, for this long in milliseconds
    private static final long QUIET = 250L;
    // how far a carried item leans for each pixel a second of the pointer's speed, in radians, and the most it leans
    private static final float LEAN = 0.0009f, LEAN_MOST = 0.55f;
    private static final float GRAB = 0.28f;

    // what is remembered of a slot: a slot of a screen is told from another by itself, as some screens number theirs alike
    private static final class Held {
        float lift;
        long seen, landed;
        Item item;
        int count;
    }

    private static final IdentityHashMap<Slot, Held> SLOTS = new IdentityHashMap<>();
    private static Object screen;
    private static long opened;
    // many slots changing in one frame is a list being scrolled or a page turned, and nothing landing
    private static long burstAt, hushed;
    private static int burst;
    // the carried item: where it was, when, how far it leans, and when it was picked up
    private static float carriedX, lean;
    private static long carriedSeen, grabbed;

    private ItemPlay() {}

    public static boolean on() { return HoneyduskOptions.itemPlay(); }

    public static void forget() {
        SLOTS.clear();
        screen = null;
    }

    public static void slot(Object owner, Matrix3x2fStack pose, Slot slot, int x, int y, boolean hovered) {
        if (!on()) return;
        long now = Util.getMillis();
        if (owner != screen) {
            screen = owner;
            opened = now;
            SLOTS.clear();
        }
        ItemStack stack = slot.getItem();
        Item item = stack.isEmpty() ? null : stack.getItem();
        int count = stack.getCount();
        Held held = SLOTS.get(slot);
        if (held == null) {
            // a slot seen for the first time shows what it holds without it landing
            if (SLOTS.size() > 4096) SLOTS.clear();
            held = new Held();
            held.seen = now;
            SLOTS.put(slot, held);
        } else if (item != null && (item != held.item || count > held.count) && now - opened > QUIET) {
            // an item that was not there a frame ago, or more of it, has just been put down
            if (burstAt != now) {
                burstAt = now;
                burst = 0;
            }
            if (++burst > 2) hushed = now;
            held.landed = now;
        }
        held.item = item;
        held.count = count;
        float step = Math.min(0.1f, (now - held.seen) / 1000.0f);
        held.seen = now;
        held.lift += ((hovered && item != null ? 1.0f : 0.0f) - held.lift) * (1.0f - (float) Math.exp(-step * 18.0f));
        if (item == null) return;
        float middleX = x + 8.0f, bottom = y + 16.0f;
        float since = (now - held.landed) / 1000.0f;
        if (held.landed != 0L && held.landed != hushed && now > held.landed && since < WOBBLE) {
            float wave = (float) (Math.exp(-since * 9.0f) * Math.cos(since * 28.0f)) * SQUASH;
            pose.translate(middleX, bottom).scale(1.0f + wave, 1.0f - wave).translate(-middleX, -bottom);
        }
        if (held.lift > 0.005f) {
            float grown = 1.0f + LIFT_SCALE * held.lift;
            pose.translate(middleX, y + 8.0f - LIFT_RISE * held.lift).scale(grown, grown).translate(-middleX, -(y + 8.0f));
        }
    }

    public static void carried(Matrix3x2fStack pose, int x, int y) {
        if (!on()) return;
        long now = Util.getMillis();
        // a gap in the frames it was drawn in means it was picked up anew
        if (now - carriedSeen > 120L) {
            grabbed = now;
            carriedX = x;
            lean = 0.0f;
        }
        float step = Math.max(0.001f, Math.min(0.1f, (now - carriedSeen) / 1000.0f));
        carriedSeen = now;
        float speed = (x - carriedX) / step;
        carriedX = x;
        float wanted = Math.max(-LEAN_MOST, Math.min(LEAN_MOST, speed * LEAN));
        lean += (wanted - lean) * (1.0f - (float) Math.exp(-step * 10.0f));
        // it hangs from the pointer, so it turns about a point near its top
        float hangX = x + 8.0f, hangY = y + 3.0f;
        float since = (now - grabbed) / 1000.0f;
        float grown = 1.0f + GRAB * (float) Math.exp(-since * 11.0f);
        pose.translate(hangX, hangY).rotate(lean).scale(grown, grown).translate(-hangX, -hangY);
    }
}
