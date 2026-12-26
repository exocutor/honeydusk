package honeydusk.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import org.joml.Vector3fc;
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
                               CallbackInfoReturnable<Vector3fc> color) {
        var plain = color.getReturnValue();
        Atmosphere.frame(partialTick);
        var mixed = Atmosphere.fog(plain);
        if (mixed != plain) color.setReturnValue(mixed);
    }

    @Inject(method = "setupFog", at = @At("RETURN"))
    private void honeydusk$reach(FogData fog, Camera camera, ClientLevel level, float renderDistance, DeltaTracker delta,
                               CallbackInfo info) {
        if (honeydusk.visuals.DistantHorizonsFog.installed()) return;
        fog.environmentalStart = Atmosphere.hazeStart(renderDistance, fog.environmentalStart, fog.environmentalEnd);
        fog.environmentalEnd = Atmosphere.hazeEnd(renderDistance, fog.environmentalEnd);
    }
}
