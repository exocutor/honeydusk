package honeydusk.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.MoonPhase;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.HoneyduskOptions;
import honeydusk.visuals.Atmosphere;
import honeydusk.visuals.NightLights;
import honeydusk.visuals.NightSky;

@Mixin(SkyRenderer.class)
abstract class SkyRendererMixin {
    @Shadow @Final private RenderTarget renderTarget;

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void honeydusk$air(ClientLevel level, float partialTick, Camera camera, SkyRenderState state, CallbackInfo info) {
        int glow = state.sunriseAndSunsetColor;
        Atmosphere.sun(ARGB.alphaFloat(glow), state.sunAngle);
        Atmosphere.sunrise(ARGB.redFloat(glow), ARGB.greenFloat(glow), ARGB.blueFloat(glow));
        var sky = Atmosphere.sky(new Vector3f(ARGB.redFloat(state.skyColor), ARGB.greenFloat(state.skyColor), ARGB.blueFloat(state.skyColor)));
        state.skyColor = ARGB.colorFromFloat(1.0f, sky.x(), sky.y(), sky.z());
    }

    private RenderPass honeydusk$pass(String name) {
        return RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> name, renderTarget.getColorTextureView(), Optional.empty(),
                renderTarget.getDepthTextureView(), OptionalDouble.empty());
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
        NightLights.prepare(Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.skyRenderState);
        NightLights.place();
        try (var pass = honeydusk$pass("Honeydusk sky air")) {
            NightLights.renderAir(pass);
        }
    }

    @Inject(method = "renderSunMoonAndStars", at = @At("TAIL"))
    private void honeydusk$lights(PoseStack pose, float sunAngle, float moonAngle, float starAngle, MoonPhase moonPhase, float rainBrightness,
                                  float starBrightness, CallbackInfo info) {
        try (var pass = honeydusk$pass("Honeydusk sky lights")) {
            NightLights.render(pass);
        }
    }
}