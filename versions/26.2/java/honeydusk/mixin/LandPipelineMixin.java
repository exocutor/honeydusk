package honeydusk.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import honeydusk.render.FarLand;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ChunkSectionsToRender.class)
abstract class LandPipelineMixin {
    @ModifyArg(method = "renderGroup", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;setPipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;)V"))
    private RenderPipeline honeydusk$chosen(RenderPipeline pipeline) { return FarLand.chosen(pipeline); }
}
