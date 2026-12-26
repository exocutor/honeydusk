package honeydusk.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import honeydusk.burden.CardClock;
import honeydusk.burden.Ledger;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class BurdenLevelMixin {
    @Inject(require = 0, method = "render", at = @At("HEAD"))
    private void honeydusk$land(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.LAND); }

    @Inject(require = 0, method = "render", at = @At("RETURN"))
    private void honeydusk$over(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.REST); }

    @Inject(require = 0, method = "submitFeatures", at = @At("HEAD"))
    private void honeydusk$things(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.fine ? Ledger.SHARED : Ledger.THINGS); }

    @Inject(require = 0, method = "submitFeatures", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/state/level/ParticlesRenderState;submit(Lnet/minecraft/client/renderer/SubmitNodeCollector;"
            + "Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
    private void honeydusk$particles(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.PARTICLES); }

    @Inject(require = 0, method = "submitFeatures", at = @At(value = "INVOKE", shift = At.Shift.AFTER, target = "Lnet/minecraft/client/renderer/state/level/ParticlesRenderState;"
            + "submit(Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
    private void honeydusk$others(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.THINGS); }

    @Inject(require = 0, method = "executeSolid", at = @At("HEAD"))
    private void honeydusk$solidLand(ChunkSectionsToRender land, ChunkSectionsToRender.ImprovedFogTextures fog, FeatureRenderDispatcher.PreparedFrame features, RenderPass pass, boolean waterMask, CallbackInfo info) {
        if (!CardClock.on()) return;
        CardClock.enter(pass);
        CardClock.turn(Ledger.LAND);
        CardClock.leave();
    }

    @Inject(require = 0, method = "executeSolid", at = @At("RETURN"))
    private void honeydusk$solidDone(ChunkSectionsToRender land, ChunkSectionsToRender.ImprovedFogTextures fog, FeatureRenderDispatcher.PreparedFrame features, RenderPass pass, boolean waterMask, CallbackInfo info) {
        if (!CardClock.on()) return;
        CardClock.enter(pass);
        CardClock.turn(Ledger.LAND);
        CardClock.leave();
    }

    @Inject(require = 0, method = "compileSections", at = @At("HEAD"))
    private void honeydusk$changes(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.CHANGES); }

    @Inject(require = 0, method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SectionOcclusionGraph;update(Lnet/minecraft/client/renderer/state/level/CameraRenderState;"
            + "ILnet/minecraft/client/renderer/state/level/ChunkLoadingRenderState;)V"))
    private void honeydusk$sight(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.LAND); }
}
