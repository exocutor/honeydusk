package honeydusk.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.level.MoonPhase;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.HoneyduskOptions;
import honeydusk.visuals.Atmosphere;
import honeydusk.visuals.EndFlash;
import honeydusk.visuals.EndSky;
import honeydusk.visuals.NightLights;
import honeydusk.visuals.NightSky;
import honeydusk.visuals.SkyDome;

@Mixin(SkyRenderer.class)
abstract class SkyRendererMixin {

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void honeydusk$air(ClientLevel level, float partialTick, Camera camera, SkyRenderState state, CallbackInfo info) {
        Atmosphere.frame(partialTick);
        if (!EndFlash.asked(level)) EndSky.flare(state.endFlashXAngle, state.endFlashYAngle);
        EndSky.frame(state);
        state.rainBrightness = Math.min(state.rainBrightness, Atmosphere.unveiled(Mth.cos(state.sunAngle) > 0.0f ? state.sunAngle : state.moonAngle));
        Atmosphere.sun(state.sunriseAndSunsetColor == null ? 0.0f : state.sunriseAndSunsetColor.w(), state.sunAngle);
        var glow = state.sunriseAndSunsetColor;
        if (glow != null) Atmosphere.sunrise(glow.x(), glow.y(), glow.z());
        if (state.skyColor != null) {
            state.skyColor = Atmosphere.sky(state.skyColor);
            SkyDome.take(state.skyColor.x(), state.skyColor.y(), state.skyColor.z(), state.starBrightness, state.rainBrightness, state.moonPhase == null ? 0 : state.moonPhase.index());
        }
    }

    @Inject(method = "renderEndSky", at = @At("HEAD"), cancellable = true)
    private void honeydusk$endSky(RenderPass pass, CallbackInfo info) {
        if (!EndSky.ready()) return;
        EndSky.render(pass);
        info.cancel();
    }

    @Inject(method = "prepare", at = @At("HEAD"))
    private void honeydusk$prepare(SkyRenderState state, CallbackInfo info) {
        SkyDome.prepare();
        NightLights.prepare(state);
    }

    @Inject(method = "renderSkyDisc", at = @At("HEAD"), cancellable = true)
    private void honeydusk$dome(RenderPass pass, Vector3fc color, CallbackInfo info) {
        if (!SkyDome.ready()) return;
        SkyDome.behind(pass);
        info.cancel();
    }

    // the dome has the glow of the low sun in it and closes the sky under the land
    @Inject(method = {"renderSunriseAndSunset", "renderSkyOccluder"}, at = @At("HEAD"), cancellable = true)
    private void honeydusk$inDome(CallbackInfo info) { if (SkyDome.shown()) info.cancel(); }

    @Inject(method = "renderStars", at = @At("HEAD"), cancellable = true)
    private void honeydusk$stars(RenderPass pass, float brightness, PoseStack pose, CallbackInfo info) {
        if (!HoneyduskOptions.starrySky()) return;
        NightSky.place(brightness, pose);
        NightSky.renderStars(pass);
        info.cancel();
    }

    @Inject(method = "renderSunMoonAndStars", at = @At("HEAD"))
    private void honeydusk$skyAir(RenderPass pass, PoseStack pose, float sunAngle, float moonAngle, float starAngle,
                             MoonPhase moonPhase, float rainBrightness, float starBrightness, CallbackInfo info) {
        NightLights.place();
    }

    @Inject(method = "renderSunMoonAndStars", at = @At("TAIL"))
    private void honeydusk$lights(RenderPass pass, PoseStack pose, float sunAngle, float moonAngle, float starAngle,
                                MoonPhase moonPhase, float rainBrightness, float starBrightness, CallbackInfo info) {
        SkyDome.before(pass);
        NightLights.render(pass);
    }
}
