package honeydusk.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.budget.Timing;
import honeydusk.budget.WorldScale;
import honeydusk.visuals.PhotoPass;
import honeydusk.visuals.PostShaders;

@Mixin(GameRenderer.class)
abstract class WorldPostMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private RenderTarget mainRenderTarget;
    @Shadow @Final private CrossFrameResourcePool resourcePool;

    @Inject(require = 1, method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render3dHud("
            + "Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;"
            + "Lnet/minecraft/client/renderer/state/OptionsRenderState;Z)V"))
    private void honeydusk$world(CallbackInfo info) {
        Timing.gauge(resourcePool);
        honeydusk$visuals();
        PhotoPass.run(mainRenderTarget, resourcePool);
        WorldScale.finish(resourcePool);
    }

    @Unique
    private void honeydusk$visuals() {
        if (!PostShaders.wanted()) return;
        PostShaders.prepare();
        var chain = minecraft.getShaderManager().getPostChain(PostShaders.effect(), LevelTargetBundle.MAIN_TARGETS);
        if (chain == null || !PostShaders.usable(chain)) return;
        PostShaders.feed(chain);
        Timing.process(chain, mainRenderTarget, resourcePool);
    }
}
