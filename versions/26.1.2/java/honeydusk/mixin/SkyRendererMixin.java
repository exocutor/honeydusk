package honeydusk.mixin;

import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.MoonPhase;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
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
    @Unique private SkyRenderState honeydusk$sky;

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void honeydusk$air(ClientLevel level, float partialTick, Camera camera, SkyRenderState state, CallbackInfo info) {
        Atmosphere.frame(partialTick);
        if (!EndFlash.asked(level)) EndSky.flare(state.endFlashXAngle, state.endFlashYAngle);
        EndSky.frame(state);
        int glow = state.sunriseAndSunsetColor;
        state.rainBrightness = Math.min(state.rainBrightness, Atmosphere.unveiled(Mth.cos(state.sunAngle) > 0.0f ? state.sunAngle : state.moonAngle));
        Atmosphere.sun(ARGB.alphaFloat(glow), state.sunAngle);
        Atmosphere.sunrise(ARGB.redFloat(glow), ARGB.greenFloat(glow), ARGB.blueFloat(glow));
        var sky = Atmosphere.sky(new Vector3f(ARGB.redFloat(state.skyColor), ARGB.greenFloat(state.skyColor), ARGB.blueFloat(state.skyColor)));
        state.skyColor = ARGB.colorFromFloat(1.0f, sky.x(), sky.y(), sky.z());
        SkyDome.take(sky.x(), sky.y(), sky.z(), state.starBrightness, state.rainBrightness, state.moonPhase == null ? 0 : state.moonPhase.index());
        honeydusk$sky = state;
    }

    @Unique
    private static RenderPass honeydusk$pass(String name) {
        var target = Minecraft.getInstance().getMainRenderTarget();
        return RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> name, target.getColorTextureView(), OptionalInt.empty(),
                target.getDepthTextureView(), OptionalDouble.empty());
    }

    @Inject(method = "renderSkyDisc", at = @At("HEAD"), cancellable = true)
    private void honeydusk$dome(int color, CallbackInfo info) {
        SkyDome.prepare();
        if (!SkyDome.ready()) return;
        try (var pass = honeydusk$pass("Honeydusk sky")) {
            SkyDome.behind(pass);
        }
        info.cancel();
    }

    // the dome has the glow of the low sun in it and closes the sky under the land
    @Inject(method = {"renderSunriseAndSunset", "renderDarkDisc"}, at = @At("HEAD"), cancellable = true)
    private void honeydusk$inDome(CallbackInfo info) { if (SkyDome.shown()) info.cancel(); }

    @Inject(method = "renderEndSky", at = @At("HEAD"), cancellable = true)
    private void honeydusk$endSky(CallbackInfo info) {
        SkyDome.prepare();
        if (!EndSky.ready()) return;
        try (var pass = honeydusk$pass("Honeydusk End sky")) {
            EndSky.render(pass);
        }
        info.cancel();
    }

    @Inject(method = "renderStars", at = @At("HEAD"), cancellable = true)
    private void honeydusk$stars(float brightness, PoseStack pose, CallbackInfo info) {
        if (!HoneyduskOptions.starrySky()) return;
        NightSky.place(brightness, pose);
        try (var pass = honeydusk$pass("Honeydusk stars")) {
            NightSky.renderStars(pass);
        }
        info.cancel();
    }

    @Inject(method = "renderSunMoonAndStars", at = @At("HEAD"))
    private void honeydusk$skyAir(PoseStack pose, float sunAngle, float moonAngle, float starAngle, MoonPhase moonPhase, float rainBrightness,
                                  float starBrightness, CallbackInfo info) {
        if (honeydusk$sky == null) return;
        NightLights.prepare(honeydusk$sky);
        NightLights.place();
    }

    @Inject(method = "renderSunMoonAndStars", at = @At("TAIL"))
    private void honeydusk$lights(PoseStack pose, float sunAngle, float moonAngle, float starAngle, MoonPhase moonPhase, float rainBrightness,
                                  float starBrightness, CallbackInfo info) {
        if (honeydusk$sky == null) return;
        try (var pass = honeydusk$pass("Honeydusk sky lights")) {
            SkyDome.before(pass);
            NightLights.render(pass);
        }
    }
}