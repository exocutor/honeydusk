package honeydusk.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.ShaderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.Herds;

// built apart from the game's own, so a pack whose shader does not go with ours costs nothing but the herds
@Mixin(ShaderManager.class)
abstract class EntityPacePipelinesMixin {
    @Inject(require = 0, method = "apply(Lnet/minecraft/client/renderer/ShaderManager$Configs;Lnet/minecraft/server/packs/resources/ResourceManager;"
            + "Lnet/minecraft/util/profiling/ProfilerFiller;)V", at = @At("TAIL"))
    private void honeydusk$herds(CallbackInfo info) {
        for (var pipeline : Herds.early(RenderPipelines.getStaticPipelines())) {
            if (!RenderSystem.getDevice().precompilePipeline(pipeline).isValid()) Herds.unbuilt(pipeline);
        }
    }
}
