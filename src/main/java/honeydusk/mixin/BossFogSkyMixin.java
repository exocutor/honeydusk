package honeydusk.mixin;

import honeydusk.visuals.EndSky;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.fog.FogData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LevelRenderer.class)
abstract class BossFogSkyMixin {
    @Redirect(require = 0, method = "shouldRenderSky", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/fog/FogData;shouldCreateBossFog:Z"))
    private boolean honeydusk$leftOut(FogData fog) {
        boolean boss = fog.shouldCreateBossFog;
        return !EndSky.behindFog(boss) && boss;
    }
}
