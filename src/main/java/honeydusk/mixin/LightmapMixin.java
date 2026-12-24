package honeydusk.mixin;

import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.HoneyduskOptions;
import honeydusk.visuals.Atmosphere;

@Mixin(LightmapRenderStateExtractor.class)
abstract class LightmapMixin {
    // how bright the dark is to a cat's eyes, where the brightness slider ends at 1
    private static final float CAT_EYES = 9.0f;

    @Inject(method = "extract", at = @At("TAIL"))
    private void honeydusk$air(LightmapRenderState state, float partialTick, CallbackInfo info) {
        // cat's eyes: the game's own brightness setting, carried far past where its slider ends
        if (HoneyduskOptions.catEyes()) state.brightness = CAT_EYES;
        Atmosphere.frame(partialTick);
        if (!Atmosphere.ready() || state.skyLightColor == null || state.ambientColor == null || state.blockLightTint == null) return;
        var sky = new Vector3f(state.skyLightColor);
        var ambient = new Vector3f(state.ambientColor);
        var block = new Vector3f(state.blockLightTint);
        state.skyFactor = Atmosphere.lightmap(sky, state.skyFactor, ambient, block);
        state.skyLightColor = sky;
        state.ambientColor = ambient;
        state.blockLightTint = block;
    }
}