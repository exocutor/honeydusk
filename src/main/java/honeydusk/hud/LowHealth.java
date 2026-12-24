package honeydusk.hud;

import com.mojang.blaze3d.platform.NativeImage;
import honeydusk.HoneyduskOptions;
import honeydusk.render.Picture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

// the edges of the screen breathe a soft rose when there is little health left
public final class LowHealth {
    private static final int SIDE = 128, ROSE = 0xFFE2526A;
    // the share of the health it begins at
    private static final float FROM = 0.35f, SHOWS = 9.0f;
    private static final Soft.Beat BEAT = new Soft.Beat();
    private static final Soft NEED = new Soft(0.0f);
    private static Identifier name;
    private static boolean failed;
    private static float clock, shown;

    private LowHealth() {}

    static String test() {
        shown = SHOWS;
        return "honeydusk.command.the_edges_breathe";
    }

    public static void draw(GuiGraphicsExtractor graphics) {
        if (!HoneyduskOptions.lowHealth() && NEED.at <= 0.0f) return;
        float seconds = BEAT.seconds();
        shown = Math.max(0.0f, shown - seconds);
        var game = Minecraft.getInstance();
        float need = 0.0f;
        if (HoneyduskOptions.lowHealth() && game.player != null && game.gameMode.canHurtPlayer() && game.player.isAlive()) {
            float share = (game.player.getHealth() + game.player.getAbsorptionAmount()) / Math.max(1.0f, game.player.getMaxHealth());
            if (share < FROM) need = 0.35f + 0.65f * (1.0f - share / FROM);
        }
        if (shown > 0.0f) need = Math.max(need, 0.8f);
        if (NEED.toward(need, seconds, 3.5f) <= 0.004f) {
            clock = 0.0f;
            return;
        }
        if (!ready()) return;
        // slow at first and a little quicker near the end, two beats close together and then a rest
        clock += seconds * (0.55f + 0.3f * NEED.at);
        float beat = clock - (float) Math.floor(clock), pulse = swell(beat, 0.2f, 0.13f) + 0.6f * swell(beat, 0.48f, 0.15f);
        int alpha = Math.round(255.0f * Soft.hold(NEED.at * (0.42f + 0.38f * pulse), 0.0f, 0.85f));
        graphics.blit(GuiPipeline.TEXTURED, name, 0, 0, 0.0f, 0.0f, graphics.guiWidth(), graphics.guiHeight(), graphics.guiWidth(), graphics.guiHeight(), alpha << 24 | ROSE & 0xFFFFFF);
    }

    private static float swell(float at, float middle, float wide) {
        float off = (at - middle) / wide;
        return (float) Math.exp(-off * off);
    }

    private static boolean ready() {
        if (name != null || failed) return name != null;
        try {
            var made = Identifier.fromNamespaceAndPath("honeydusk", "soft_edges");
            var picture = Picture.blank("Honeydusk soft edges", made, SIDE, SIDE, true);
            try (var image = new NativeImage(NativeImage.Format.RGBA, SIDE, SIDE, false)) {
                for (int y = 0; y < SIDE; y++) {
                    for (int x = 0; x < SIDE; x++) {
                        float across = Math.abs((x + 0.5f) / SIDE * 2.0f - 1.0f), down = Math.abs((y + 0.5f) / SIDE * 2.0f - 1.0f);
                        float out = (float) Math.cbrt(across * across * across + down * down * down), share = Soft.hold((out - 0.62f) / 0.6f, 0.0f, 1.0f);
                        image.setPixel(x, y, Math.round(255.0f * share * share) << 24 | 0xFFFFFF);
                    }
                }
                picture.write(image);
            }
            name = made;
        } catch (RuntimeException unmade) {
            failed = true;
        }
        return name != null;
    }
}
