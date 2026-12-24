package honeydusk.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import honeydusk.visuals.Decals;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class WorldEffectsMixin {
    @Inject(method = "prepareTranslucents", at = @At("HEAD"))
    private void honeydusk$prepare(CallbackInfo info) {
        Decals.prepare();
    }

    @Inject(method = "executeOit", at = @At("TAIL"))
    private void honeydusk$decalsOverImage(ChunkSectionsToRender sections, FeatureRenderDispatcher.PreparedFrame frame, boolean masked, CallbackInfo info) {
        Decals.place();
        var target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Honeydusk sprites", RenderPassLayouts.COLOR_DEPTH,
                target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            Decals.render(pass);
        }
    }

    @Inject(method = "executeClassicTransparency", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/WeatherEffectRenderer;"
            + "render(Lnet/minecraft/client/renderer/state/level/WeatherRenderState;Lcom/mojang/renderpearl/api/commands/RenderPass;Lnet/minecraft/client/renderer/oit/OitStage;)V"))
    private void honeydusk$decals(ChunkSectionsToRender sections, ChunkSectionsToRender.ImprovedFogTextures fog,
                                   FeatureRenderDispatcher.PreparedFrame frame, RenderPass pass, boolean masked, CallbackInfo info) {
        Decals.place();
        Decals.render(pass);
    }
}