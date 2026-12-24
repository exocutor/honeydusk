package honeydusk.mixin;

import honeydusk.visuals.WaterAir;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.WaterFogEnvironment;
import net.minecraft.util.ARGB;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WaterFogEnvironment.class)
abstract class WaterFogEnvironmentMixin {
    @Inject(method = "getBaseColor", at = @At("RETURN"), cancellable = true)
    private void honeydusk$color(ClientLevel level, Camera camera, int renderDistance, float partialTick, CallbackInfoReturnable<Integer> color) {
        int packed = color.getReturnValueI();
        var plain = new Vector3f(ARGB.redFloat(packed), ARGB.greenFloat(packed), ARGB.blueFloat(packed));
        var mixed = WaterAir.color(plain, partialTick);
        if (mixed != plain) color.setReturnValue(ARGB.colorFromFloat(ARGB.alphaFloat(packed), mixed.x(), mixed.y(), mixed.z()));
    }

    @Inject(method = "setupFog", at = @At("RETURN"))
    private void honeydusk$murk(FogData fog, Camera camera, ClientLevel level, float renderDistance, DeltaTracker delta, CallbackInfo info) {
        float start = WaterAir.start();
        if (start < 0.0f) return;
        fog.environmentalEnd *= WaterAir.reach();
        fog.environmentalStart = fog.environmentalEnd * start;
    }
}