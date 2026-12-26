package honeydusk.mixin;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.render.FogReach;
import honeydusk.visuals.Atmosphere;
import honeydusk.visuals.WaterAir;

@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void honeydusk$reach(CallbackInfoReturnable<FogData> fog) {
        var made = fog.getReturnValue();
        if (made != null && !honeydusk.visuals.DistantHorizonsFog.installed()) made.renderDistanceStart = Atmosphere.edgeStart(made.renderDistanceStart, made.renderDistanceEnd);
        FogReach.update(made);
    }

    @Redirect(require = 0, method = "computeFogColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getWaterVision()F"))
    private float honeydusk$sight(LocalPlayer player) {
        return WaterAir.sight(player.getWaterVision());
    }
}
