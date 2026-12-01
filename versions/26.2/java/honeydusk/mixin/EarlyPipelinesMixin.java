package honeydusk.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.List;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.ShaderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.render.EarlyShaders;

@Mixin(ShaderManager.class)
abstract class EarlyPipelinesMixin {
    @Redirect(require = 0, method = "apply(Lnet/minecraft/client/renderer/ShaderManager$Configs;Lnet/minecraft/server/packs/resources/ResourceManager;"
            + "Lnet/minecraft/util/profiling/ProfilerFiller;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/RenderPipelines;getStaticPipelines()Ljava/util/List;"))
    private List<RenderPipeline> honeydusk$early() {
        return EarlyShaders.with(RenderPipelines.getStaticPipelines());
    }
}
