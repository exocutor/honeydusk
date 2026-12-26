package honeydusk.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.EntityRenderPipelineVariant;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.Herds;

// built apart from the game's own, so a pack whose shader does not go with ours costs nothing but the herds
@Mixin(ShaderManager.class)
abstract class EntityPacePipelinesMixin {
    @Inject(require = 0, method = "apply(Lcom/mojang/blaze3d/pipeline/PipelineBuilder;Lnet/minecraft/client/renderer/ShaderManager$PendingResults;)V", at = @At("TAIL"))
    private void honeydusk$herds(CallbackInfo info) {
        var game = EntityRenderPipelineVariant.values().stream().map(variant -> RenderPipelines.entity(new RenderPipelines.EntityParameters(variant, null))).toList();
        for (var pipeline : Herds.early(game)) {
            if (RenderSystem.getCompiledPipelineNullable(pipeline, RenderPassLayouts.COLOR_DEPTH.subpass(0)) == null) Herds.unbuilt(pipeline);
        }
    }
}
