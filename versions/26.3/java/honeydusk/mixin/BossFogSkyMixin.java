package honeydusk.mixin;

import honeydusk.visuals.EndSky;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LevelRenderer.class)
abstract class BossFogSkyMixin {
    // the second of its switches says whether to draw the sky, it is off in the fog of a boss
    @ModifyVariable(method = "render", ordinal = 1, argsOnly = true, at = @At("HEAD"))
    private boolean honeydusk$drawn(boolean sky) { return EndSky.behindFog(!sky) || sky; }
}
