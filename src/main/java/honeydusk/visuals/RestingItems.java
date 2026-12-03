package honeydusk.visuals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import honeydusk.HoneyduskOptions;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;

// a dropped item that has come to the ground stops turning where it was and lies down: a flat one on its face, a block on its base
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

    // how many ticks an item takes to lie down
    private static final float SETTLE = 7.0f;
    // the item being drawn, set as its drawing begins
    private static ItemEntityRenderState drawn;

    private RestingItems() {}

    public static boolean on() { return HoneyduskOptions.restingItems(); }

    public static void tick(ItemEntity item, Ground ground) {
        if (!item.onGround()) ground.honeydusk$landed(-1);
        else if (ground.honeydusk$landed() < 0) ground.honeydusk$landed(item.tickCount);
    }

    public static void drawing(ItemEntityRenderState state) { drawn = state; }

    private static float settled() {
        if (!on() || !(drawn instanceof Rest rest) || rest.honeydusk$landed() < 0.0f) return -1.0f;
        return Math.max(0.0f, Math.min(1.0f, (drawn.ageInTicks - rest.honeydusk$landed()) / SETTLE));
    }

    private static boolean flat() { return drawn.item.getModelBoundingBox().getZsize() <= 0.0625; }

    // the lift the game gives a dropped item, bobbing, eased down to where the item rests on the ground
    public static void lift(PoseStack pose, float x, float y, float z) {
        float settled = settled();
        if (settled < 0.0f) {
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
        float eased = 1.0f - (1.0f - settled) * (1.0f - settled);
        pose.translate(x, from + (rest - from) * eased, z);
    }

    // a resting item keeps the turn it had as it landed and is laid down, in place of the game's turn
    public static boolean rest(PoseStack pose) {
        float settled = settled();
        if (settled < 0.0f) return false;
        pose.rotate(Axis.YP, ItemEntity.getSpin(((Rest) drawn).honeydusk$landed(), drawn.bobOffset));
        if (!flat()) return true;
        // it tips over a little past flat and settles back
        float t = settled - 1.0f, tipped = 1.0f + 2.2f * t * t * t + 1.2f * t * t;
        pose.rotate(Axis.XP, -Mth.HALF_PI * tipped);
        return true;
    }
}
