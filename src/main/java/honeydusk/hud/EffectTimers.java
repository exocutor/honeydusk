package honeydusk.hud;

import com.google.common.collect.Ordering;
import honeydusk.Clock;
import honeydusk.HoneyduskOptions;
import honeydusk.gui.Plate;
import java.util.HashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;

// how long each status effect lasts and how strong it is, on the icons the game shows at the top right
public final class EffectTimers {
    private static final int ICON = 24, STEP = 25, TALL = 9;
    // when the time left begins to blink, in ticks
    private static final int ENDING = 200;
    private static final HashMap<Holder<MobEffect>, Tag> TAGS = new HashMap<>();
    private static final String[] LEVELS = {"", "", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

    private static final class Tag {
        int second = -1, wide;
        String time = "";
        long came, seen;
    }

    private EffectTimers() {}

    public static void draw(GuiGraphicsExtractor graphics) {
        if (!HoneyduskOptions.effectTimers()) return;
        var game = Minecraft.getInstance();
        if (game.player == null || game.debugEntries.isOverlayVisible()) return;
        var effects = game.player.getActiveEffects();
        var screen = game.gui.screen();
        if (effects.isEmpty() || screen != null && screen.showsActiveEffects()) return;
        graphics.nextStratum();
        int good = 0, bad = 0;
        // the icons stand in the order of the effects, the strongest hold nearest the edge
        for (var effect : effects.size() == 1 ? effects : Ordering.natural().reverse().sortedCopy(effects)) {
            if (!effect.showIcon()) continue;
            boolean helps = effect.getEffect().value().isBeneficial();
            int x = graphics.guiWidth() - STEP * (helps ? ++good : ++bad), y = (helps ? 1 : 27) + (game.isDemo() ? 15 : 0);
            tag(graphics, effect, x, y, helps);
        }
    }

    private static void tag(GuiGraphicsExtractor graphics, MobEffectInstance effect, int x, int y, boolean helps) {
        var tag = TAGS.computeIfAbsent(effect.getEffect(), made -> new Tag());
        long now = Clock.nanos();
        // an effect that was away for a moment comes in again
        if (tag.seen == 0L || now - tag.seen > 500_000_000L) tag.came = now;
        tag.seen = now;
        int ticks = effect.isInfiniteDuration() ? -2 : effect.getDuration(), second = ticks < 0 ? -2 : (ticks + 19) / 20;
        if (second != tag.second) {
            tag.second = second;
            tag.time = second < 0 ? String.valueOf(Signs.ENDLESS) : second >= 6000 ? "99+" : second >= 600 ? second / 60 + "M" : second / 60 + ":" + (second % 60 < 10 ? "0" : "") + second % 60;
            tag.wide = Signs.width(tag.time);
        }
        float come = Soft.ease((now - tag.came) / 0.25e9f);
        int tint = effect.isAmbient() ? Signs.BLUE : helps ? Signs.GREEN : Signs.ROSE, ink = Signs.INK;
        if (ticks >= 0 && ticks < ENDING) {
            // a breath a second that grows as the end comes near
            float breath = 0.5f - 0.5f * (float) Math.cos(ticks / 20.0f * Math.PI * 2.0), near = 0.45f + 0.55f * (1.0f - ticks / (float) ENDING);
            tint = Plate.toward(tint, 0xFFFFFFFF, breath * near * 0.85f);
            ink = Plate.toward(ink, Signs.BAD, breath * near);
        }
        int bottom = y + ICON + 1, top = bottom - TALL;
        Plate.draw(graphics, x, top, x + ICON, bottom, Signs.faded(tint, come), Signs.faded(Plate.toward(tint, Signs.INK, 0.55f), come), 0, 0);
        Signs.draw(graphics, tag.time, x + (ICON - tag.wide) / 2, top + 2, Signs.faded(ink, come));
        int level = effect.getAmplifier() + 1;
        if (level < 2) return;
        String told = level < LEVELS.length ? LEVELS[level] : String.valueOf(Math.min(level, 999));
        int wide = Signs.width(told) + 4;
        Plate.draw(graphics, x + ICON - wide, y, x + ICON, y + TALL, Signs.faded(Signs.HONEY, come), Signs.faded(Plate.toward(Signs.HONEY, Signs.INK, 0.55f), come), 0, 0);
        Signs.draw(graphics, told, x + ICON - wide + 2, y + 2, Signs.faded(Signs.INK, come));
    }
}
