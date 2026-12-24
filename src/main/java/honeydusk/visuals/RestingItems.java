package honeydusk.visuals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import honeydusk.HoneyduskOptions;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;

// a dropped item that comes to the ground hops twice, stops turning and lies down: a flat one on its face, a block on its base
public final class RestingItems {
    // the tick the item touched the ground, kept on the item while it stays there
    public interface Ground {
        int honeydusk$landed();

        void honeydusk$landed(int tick);
    }

    // the same moment, carried into the item's render state
    public interface Rest {
        float honeydusk$landed();

        void honeydusk$landed(float age);
    }

    // how many ticks an item takes to lie down, and the two hops it does so in, each with its length and height
    private static final float SETTLE = 14.0f, FIRST = 6.0f, SECOND = 4.0f, HIGH = 0.17f, LOW = 0.05f;
    // an item that lay there before it came into sight touches the ground within so many ticks, and lies at once
    private static final int LAY = 3;
    // the item being drawn, set as its drawing begins
    private static ItemEntityRenderState drawn;

    private RestingItems() {}

    public static boolean on() { return HoneyduskOptions.restingItems(); }

    public static void tick(ItemEntity item, Ground ground) {
        if (!item.onGround()) ground.honeydusk$landed(-1);
        else if (ground.honeydusk$landed() < 0) {
            ground.honeydusk$landed(item.tickCount);
            if (on() && item.tickCount > LAY) Crumbs.landed(item);
        }
    }

    public static void drawing(ItemEntityRenderState state) { drawn = state; }

    // the ticks since it touched the ground, below nothing while it is in the air
    private static float lain() {
        if (!on() || !(drawn instanceof Rest rest) || rest.honeydusk$landed() < 0.0f) return -1.0f;
        return rest.honeydusk$landed() <= LAY ? SETTLE : Math.clamp(drawn.ageInTicks - rest.honeydusk$landed(), 0.0f, SETTLE);
    }

    private static float hop(float lain) {
        float second = lain - FIRST;
        if (second < 0.0f) return HIGH * 4.0f * lain / FIRST * (1.0f - lain / FIRST);
        return second < SECOND ? LOW * 4.0f * second / SECOND * (1.0f - second / SECOND) : 0.0f;
    }

    // a swing about the place it comes to rest in, dying away
    private static float swing(float lain) { return lain >= SETTLE ? 0.0f : (float) Math.exp(-lain * 0.28f) * Mth.cos(lain * 0.6f) * (1.0f - lain / SETTLE); }

    private static boolean flat() { return drawn.item.getModelBoundingBox().getZsize() <= 0.0625; }

    // the lift the game gives a dropped item, bobbing, eased down to where the item rests on the ground
    public static void lift(PoseStack pose, float x, float y, float z) {
        float lain = lain();
        if (lain < 0.0f) {
            pose.translate(x, y, z);
            return;
        }
        float landed = ((Rest) drawn).honeydusk$landed();
        var box = drawn.item.getModelBoundingBox();
        float bob = Mth.sin(drawn.ageInTicks / 10.0f + drawn.bobOffset) * 0.1f + 0.1f, bobLanded = Mth.sin(landed / 10.0f + drawn.bobOffset) * 0.1f + 0.1f;
        float from = y - bob + bobLanded, rest;
        if (flat()) {
            // a pile of flat items lies as a stack, its lowest one on the ground
            float depth = (float) box.getZsize() * 1.5f;
            rest = depth * Math.max(0, drawn.count - 1) / 2.0f + (float) box.getZsize() / 2.0f + 0.004f;
        } else {
            rest = (float) -box.minY;
        }
        // it drops the rest of the way at once, and hops from there
        float left = Math.max(0.0f, 1.0f - lain / 3.0f);
        pose.translate(x, rest + (from - rest) * left * left + hop(lain), z);
    }

    // a resting item keeps the turn it had as it landed and is laid down, in place of the game's turn
    public static boolean rest(PoseStack pose) {
        float lain = lain();
        if (lain < 0.0f) return false;
        // the first hop turns it a little further round
        float round = Math.min(1.0f, lain / (FIRST + SECOND)), spin = ItemEntity.getSpin(((Rest) drawn).honeydusk$landed(), drawn.bobOffset) + 0.7f * round * (2.0f - round);
        pose.rotate(Axis.YP, spin);
        // a flat one tips over and rocks until it lies, a block only rocks
        float tip = flat() ? -Mth.HALF_PI * (1.0f - swing(lain)) : 0.35f * swing(lain) * Math.min(1.0f, lain * 0.5f);
        if (tip != 0.0f) pose.rotate(Axis.XP, tip);
        return true;
    }
}
