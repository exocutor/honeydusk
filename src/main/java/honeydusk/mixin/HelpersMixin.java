package honeydusk.mixin;

import honeydusk.hud.EffectTimers;
import honeydusk.hud.FoodGhost;
import honeydusk.hud.Helpers;
import honeydusk.hud.LowHealth;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.SubtitleOverlay;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// each part is drawn right after the part of the play screen it belongs to, and is hidden along with it
@Mixin(Hud.class)
abstract class HelpersMixin {
    @Shadow @Final private BossHealthOverlay bossOverlay;
    @Shadow @Final private SubtitleOverlay subtitleOverlay;
    @Shadow @Final private ChatComponent chat;
    @Shadow private int tickCount;

    @Inject(require = 0, method = "extractCameraOverlays", at = @At("TAIL"))
    private void honeydusk$hudEdges(GuiGraphicsExtractor graphics, CallbackInfo info) { LowHealth.draw(graphics); }

    @Inject(require = 0, method = "extractEffects", at = @At("TAIL"))
    private void honeydusk$hudEffects(GuiGraphicsExtractor graphics, CallbackInfo info) { EffectTimers.draw(graphics); }

    @Inject(require = 0, method = "extractBossOverlay", at = @At("TAIL"))
    private void honeydusk$hudPlates(GuiGraphicsExtractor graphics, CallbackInfo info) { Helpers.draw(graphics, bossOverlay, subtitleOverlay, chat, tickCount); }

    @Inject(require = 0, method = "extractFood", at = @At("TAIL"))
    private void honeydusk$food(GuiGraphicsExtractor graphics, Player player, int y, int right, CallbackInfo info) { FoodGhost.draw(graphics, player, y, right); }

    @Inject(require = 0, method = "displayScoreboardSidebar", at = @At("HEAD"))
    private void honeydusk$sidebar(GuiGraphicsExtractor graphics, Objective objective, CallbackInfo info) { Helpers.sidebar(objective); }
}
