package honeydusk.hud;

import honeydusk.HoneyduskOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.SubtitleOverlay;
import net.minecraft.world.scores.Objective;

// the small helpers on the play screen, drawn over the hotbar and under the chat
public final class Helpers {
    private static final Space SPACE = new Space();

    private Helpers() {}

    public static void tick(Minecraft game) {
        if (game.player == null || game.level == null) {
            LookPlate.forget();
            PickupNotes.forget();
            GearPlate.forget();
            return;
        }
        if (HoneyduskOptions.pickupNotes()) Space.tick();
        LookPlate.tick(game);
        GearPlate.tick(game);
    }

    public static void draw(GuiGraphicsExtractor graphics, BossHealthOverlay bosses, SubtitleOverlay subtitles, ChatComponent chat, int ticks) {
        if (!LookPlate.wanted() && !GearPlate.wanted() && !PickupNotes.wanted() && !BurdenView.wanted()) return;
        var game = Minecraft.getInstance();
        if (game.player == null || game.level == null) return;
        SPACE.read(game, graphics.guiWidth(), graphics.guiHeight(), bosses, subtitles, chat, ticks);
        graphics.nextStratum();
        if (BurdenView.wanted()) {
            BurdenView.draw(graphics, SPACE);
            graphics.nextStratum();
        }
        GearPlate.draw(graphics, SPACE);
        PickupNotes.draw(graphics, SPACE);
        LookPlate.draw(graphics, SPACE);
    }

    public static void sidebar(Objective objective) { Space.sidebar(objective); }

    // shows one of the helpers on request: the key of what to answer, or null for a name it does not know
    public static String test(String what, Minecraft game) {
        return switch (what) {
            case "pickup" -> !HoneyduskOptions.pickupNotes() ? "honeydusk.command.pickup_notes_off" : PickupNotes.test();
            case "gear" -> !HoneyduskOptions.gearPlate() ? "honeydusk.command.gear_plate_off" : GearPlate.test();
            case "low_health" -> !HoneyduskOptions.lowHealth() ? "honeydusk.command.low_health_off" : LowHealth.test();
            default -> null;
        };
    }
}
