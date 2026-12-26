package honeydusk.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.util.ARGB;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.visuals.Atmosphere;

@Mixin(AtmosphericFogEnvironment.class)
abstract class AtmosphericFogEnvironmentMixin {
    @Inject(method = "getBaseColor", at = @At("RETURN"), cancellable = true)
    private void honeydusk$color(ClientLevel level, Camera camera, int renderDistance, float partialTick,
                               CallbackInfoReturnable<Integer> color) {
        int packed = color.getReturnValueI();
        var plain = new Vector3f(ARGB.redFloat(packed), ARGB.greenFloat(packed), ARGB.blueFloat(packed));
        Atmosphere.frame(partialTick);
        var mixed = Atmosphere.fog(plain);
        if (mixed != plain) color.setReturnValue(ARGB.colorFromFloat(ARGB.alphaFloat(packed), mixed.x(), mixed.y(), mixed.z()));
    }

    @Inject(method = "setupFog", at = @At("RETURN"))
    private void honeydusk$reach(FogData fog, Camera camera, ClientLevel level, float renderDistance, DeltaTracker delta,
                               CallbackInfo info) {
        if (honeydusk.visuals.DistantHorizonsFog.installed()) return;
        fog.environmentalStart = Atmosphere.hazeStart(renderDistance, fog.environmentalStart, fog.environmentalEnd);
        fog.environmentalEnd = Atmosphere.hazeEnd(renderDistance, fog.environmentalEnd);
    }
}
