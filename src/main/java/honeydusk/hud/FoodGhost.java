package honeydusk.hud;

import honeydusk.HoneyduskOptions;
import honeydusk.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;

// on the hunger bar, while a food is held: what eating it would fill, breathing, and a thread of honey for the saturation
public final class FoodGhost {
    private static final int THREAD = 0xFFEE941A;
    private static final Soft.Beat BEAT = new Soft.Beat();
    private static final Soft.Presence SHOWN = new Soft.Presence(0.25f, 0.2f);
    private static FoodProperties last;
    private static float clock;

    private FoodGhost() {}

    public static void draw(GuiGraphicsExtractor graphics, Player player, int y, int right) {
        boolean on = HoneyduskOptions.peekFood() && !Platform.APPLE_SKIN;
        if (!on && SHOWN.at <= 0.0f) return;
        float seconds = BEAT.seconds();
        var food = player.getMainHandItem().get(DataComponents.FOOD);
        if (food == null) food = player.getOffhandItem().get(DataComponents.FOOD);
        int level = player.getFoodData().getFoodLevel();
        boolean here = on && food != null && (level < 20 || food.canAlwaysEat()) && !Minecraft.getInstance().debugEntries.isOverlayVisible();
        if (here) last = food;
        if (SHOWN.step(here, seconds) <= 0.0f || last == null) {
            clock = 0.0f;
            return;
        }
        clock += seconds;
        float breath = Soft.ease(SHOWN.at) * (0.42f - 0.2f * (float) Math.cos(clock * 3.4f));
        int then = Math.min(20, level + last.nutrition());
        for (int at = level / 2; at * 2 < then; at++) {
            graphics.blitSprite(GuiPipeline.TEXTURED, at * 2 + 1 < then ? FoodPeek.FULL : FoodPeek.HALF, right - at * 8 - 9, y, 9, 9, Signs.faded(0xFFFFFFFF, breath));
        }
        // the thread runs along the foot of the bar, eight units for two points
        float now = Math.min(20.0f, player.getFoodData().getSaturationLevel()), full = Math.min(then, now + last.saturation());
        int solid = Math.round(now * 4.0f), whole = Math.round(full * 4.0f);
        float come = Soft.ease(SHOWN.at);
        if (solid > 0) graphics.fill(right - solid, y + 9, right, y + 10, Signs.faded(THREAD, come));
        if (whole > solid) graphics.fill(right - whole, y + 9, right - solid, y + 10, Signs.faded(Signs.HONEY, 0.35f * come + breath));
    }
}
