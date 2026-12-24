package honeydusk.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GuiFitMixin {
    // a window that was made smaller from code tells the interface only a frame later, and cuts laid out for the old size crash the game
    @Inject(method = "extract", at = @At("HEAD"))
    private void honeydusk$fit(DeltaTracker time, boolean advance, CallbackInfo info) {
        var game = Minecraft.getInstance();
        var window = game.getWindow();
        int scale = window.getGuiScale();
        if (scale <= 0 || Math.ceilDiv(window.getWidth(), scale) == window.getGuiScaledWidth() && Math.ceilDiv(window.getHeight(), scale) == window.getGuiScaledHeight()) return;
        game.resizeGui();
    }
}
