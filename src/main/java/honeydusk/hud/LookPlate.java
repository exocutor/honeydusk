package honeydusk.hud;

import honeydusk.HoneyduskOptions;
import honeydusk.gui.Plate;
import honeydusk.gui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.world.item.ItemStack;

// a plate at the top of the screen that names what the crosshair rests on
final class LookPlate {
    private static final int TALL = 22, WINDOW = 18, WORDS = 25, BAR = 52, TOOL = 23, MOST = 220;
    // how many ticks the plate waits before it leaves when the crosshair slides off
    private static final int WAIT = 4;
    private static final Soft.Beat BEAT = new Soft.Beat();
    private static final Soft.Presence SHOWN = new Soft.Presence(0.26f, 0.18f);
    // how far the plate has turned from the thing before to the one it tells of now
    private static final Soft.Presence TURNED = new Soft.Presence(0.2f, 0.2f);
    private static final Soft WIDE = new Soft(0.0f), TOP = new Soft(4.0f), AMOUNT = new Soft(0.0f), TRAIL = new Soft(0.0f);
    private static Sight sight;
    private static String name = "", said = "", told = "";
    private static int nameWide, toldWide, room, tint, tintBefore, empty;
    private static boolean fresh;

    private LookPlate() {}

    static boolean wanted() { return HoneyduskOptions.lookPlate() || SHOWN.at > 0.0f; }

    static void forget() {
        sight = null;
        SHOWN.at = 0.0f;
        Sight.forget();
    }

    static void tick(Minecraft game) {
        if (!HoneyduskOptions.lookPlate()) return;
        var seen = Sight.of(game);
        if (seen == null) {
            if (empty < WAIT) empty++;
            else if (SHOWN.at <= 0.0f) sight = null;
            return;
        }
        empty = 0;
        boolean other = sight == null || !seen.key().equals(sight.key());
        if (other || !seen.name().equals(said)) {
            said = seen.name();
            room = 0;
        }
        if (other) {
            tintBefore = SHOWN.at > 0.0f ? tint : seen.tint();
            TURNED.at = 0.0f;
            fresh = true;
        }
        tint = seen.tint();
        String count = seen.told();
        if (!count.equals(told)) {
            told = count;
            toldWide = Signs.width(count);
        }
        sight = seen;
    }

    static void draw(GuiGraphicsExtractor graphics, Space space) {
        float seconds = BEAT.seconds();
        var game = Minecraft.getInstance();
        boolean here = HoneyduskOptions.lookPlate() && sight != null && empty < WAIT && space.open && !game.options.keyPlayerList.isDown();
        if (SHOWN.step(here, seconds) <= 0.0f || sight == null) return;

        boolean pictured = !sight.picture().isEmpty() || sight.face() != null, tooled = !sight.tool().isEmpty(), measured = sight.measure() != Sight.Measure.NONE;
        int before = pictured ? WORDS : 7, after = tooled ? TOOL + 4 : 7, most = Math.min(MOST, space.wide - 8) - before - after;
        if (room != most) {
            room = most;
            name = Signs.fit(said, most);
            nameWide = (int) Math.ceil(Type.BODY.width(name));
        }
        int across = before + Math.max(nameWide, measured ? BAR + 4 + toldWide : 0) + after;
        // even, so that the plate stands in the middle to the pixel
        across += across + space.wide & 1;
        if (fresh && SHOWN.at < 0.05f) WIDE.set(across);
        float wide = WIDE.toward(across, seconds, 26.0f);
        if (fresh) {
            AMOUNT.set(sight.share());
            TRAIL.set(sight.share());
            fresh = false;
        }

        int half = across / 2 + 3, top = 4;
        if (space.bossBottom > 0) top = space.bossBottom + 4;
        if (space.noticeBottom > 0) top = Math.max(top, space.noticeBottom + 5);
        if (space.effectsBottom > 0 && space.wide / 2 + half > space.effectsLeft && top < space.effectsBottom) top = space.effectsBottom + 3;
        if (space.toastsBottom > 0 && space.wide / 2 + half > space.toastsLeft && top < space.toastsBottom) top = space.toastsBottom + 3;
        if (SHOWN.at < 0.05f) TOP.set(top);
        float rest = TOP.toward(top, seconds, 16.0f), come = here ? Soft.land(SHOWN.at) : Soft.ease(SHOWN.at);
        int y = Math.round(rest - (rest + TALL + 4) * (1.0f - come));

        float turned = Soft.ease(TURNED.step(true, seconds));
        int left = Math.round((space.wide - wide) / 2.0f), right = space.wide - left;
        int face = Plate.toward(tintBefore, tint, turned);
        Signs.plate(graphics, left, y, right, y + TALL, face);
        graphics.enableScissor(left + 2, Math.max(0, y), right - 2, y + TALL);
        if (pictured) {
            Signs.window(graphics, left + 2, y + 2, left + 2 + WINDOW, y + 2 + WINDOW, Signs.GROUND);
            if (sight.face() != null) PlayerFaceExtractor.extractRenderState(graphics, sight.face(), left + 5, y + 5, 12);
            else grown(graphics, sight.picture(), left + 3, y + 3, 0.55f + 0.45f * Soft.land(TURNED.at));
        }
        int words = left + before + Math.round(3.0f * (1.0f - turned));
        Type.BODY.draw(graphics, name, words, y + (measured ? 3 : 7), Signs.faded(Signs.INK, 0.15f + 0.85f * turned));
        if (measured) {
            float amount = AMOUNT.toward(sight.share(), seconds, 22.0f), trail = TRAIL.toward(sight.share(), seconds, 6.0f);
            boolean growing = sight.measure() == Sight.Measure.GROWTH;
            int colour = growing ? amount >= 0.995f ? Signs.HONEY : Signs.GOOD : Signs.BAD;
            Signs.bar(graphics, left + before, y + 13, BAR, amount, growing ? 0.0f : trail, colour);
            Signs.draw(graphics, told, left + before + BAR + 4, y + 13, Signs.INK);
        }
        if (tooled) {
            int at = right - TOOL;
            graphics.fill(at - 1, y + 4, at, y + TALL - 4, Plate.toward(face, Signs.INK, 0.35f));
            grown(graphics, sight.tool(), at + 3, y + 3, 0.55f + 0.45f * Soft.land(TURNED.at));
        }
        graphics.disableScissor();
        if (tooled) verdict(graphics, sight.verdict(), right - 10, y + 12, Soft.land(TURNED.at));
    }

    // an item about its middle at some part of its size
    static void grown(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y, float size) {
        if (Math.abs(size - 1.0f) < 0.01f) {
            graphics.item(stack, x, y);
            return;
        }
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x + 8.0f, y + 8.0f);
        pose.scale(size, size);
        pose.translate(-8.0f, -8.0f);
        graphics.item(stack, 0, 0);
        pose.popMatrix();
    }

    private static void verdict(GuiGraphicsExtractor graphics, Sight.Verdict verdict, int x, int y, float size) {
        if (verdict == Sight.Verdict.NONE) return;
        int colour = switch (verdict) {
            case GOOD -> Signs.GOOD;
            case SLOW -> Signs.WARN;
            default -> Signs.BAD;
        };
        char sign = switch (verdict) {
            case GOOD -> Signs.TICK;
            case SLOW -> Signs.GLASS;
            default -> Signs.CROSS;
        };
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x + 4.5f, y + 4.5f);
        pose.scale(size, size);
        pose.translate(-4.5f, -4.5f);
        Plate.draw(graphics, 0, 0, 9, 9, colour, Signs.INK, 0, 0);
        Signs.draw(graphics, String.valueOf(sign), 2, 2, Signs.PALE);
        pose.popMatrix();
    }
}
