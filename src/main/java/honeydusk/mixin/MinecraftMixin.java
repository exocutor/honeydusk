package honeydusk.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.light.LightVolume;
import honeydusk.light.DynamicLights;
import honeydusk.render.GroundOcclusion;
import honeydusk.Keys;
import honeydusk.visuals.Ambience;
import honeydusk.visuals.Atmosphere;
import honeydusk.visuals.CameraMotion;
import honeydusk.visuals.WaterAir;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void honeydusk$tick(CallbackInfo info) {
        Keys.tick((Minecraft) (Object) this);
        DynamicLights.tick((Minecraft) (Object) this);
        LightVolume.tick((Minecraft) (Object) this);
        GroundOcclusion.tick((Minecraft) (Object) this);
        Atmosphere.tick((Minecraft) (Object) this);
        Ambience.tick((Minecraft) (Object) this);
        WaterAir.tick((Minecraft) (Object) this);
        CameraMotion.tick((Minecraft) (Object) this);
    }
}
