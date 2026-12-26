package honeydusk.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import honeydusk.burden.Ledger;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FeatureRenderDispatcher.PreparedFrame.class)
abstract class BurdenFeaturesMixin {
    @Inject(require = 0, method = {"executeSolid", "executeTranslucent", "executeTranslucentAfterTerrain", "executeWaterMask"}, at = @At("HEAD"))
    private void honeydusk$begins(RenderPass pass, CallbackInfo info) { if (Ledger.on) Ledger.things(pass); }

    @Inject(require = 0, method = {"executeSolid", "executeTranslucent", "executeTranslucentAfterTerrain", "executeWaterMask"}, at = @At("RETURN"))
    private void honeydusk$ends(RenderPass pass, CallbackInfo info) { if (Ledger.on) Ledger.thingsDone(pass); }

    @Inject(require = 0, method = "executeOit", at = @At("HEAD"))
    private void honeydusk$stageBegins(net.minecraft.client.renderer.oit.OitStage stage, RenderPass pass, CallbackInfo info) { if (Ledger.on) Ledger.things(pass); }

    @Inject(require = 0, method = "executeOit", at = @At("RETURN"))
    private void honeydusk$stageEnds(net.minecraft.client.renderer.oit.OitStage stage, RenderPass pass, CallbackInfo info) { if (Ledger.on) Ledger.thingsDone(pass); }
}
