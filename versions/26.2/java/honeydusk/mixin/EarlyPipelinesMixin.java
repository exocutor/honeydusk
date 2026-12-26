package honeydusk.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.ShaderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.render.EarlyShaders;
import honeydusk.render.FarLand;
import honeydusk.render.LandSight;
import honeydusk.render.PipelineCopy;

@Mixin(ShaderManager.class)
abstract class EarlyPipelinesMixin {
    @Redirect(require = 0, method = "apply(Lnet/minecraft/client/renderer/ShaderManager$Configs;Lnet/minecraft/server/packs/resources/ResourceManager;"
            + "Lnet/minecraft/util/profiling/ProfilerFiller;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/RenderPipelines;getStaticPipelines()Ljava/util/List;"))
    private List<RenderPipeline> honeydusk$early() {
        var all = new ArrayList<>(RenderPipelines.getStaticPipelines());
        for (var own : EarlyShaders.own()) if (!all.contains(own)) all.add(own);
        all.addAll(LandSight.pipelines());
        for (var land : List.copyOf(all)) if (PipelineCopy.land(land)) all.add(FarLand.of(land));
        return all;
    }
}
