package honeydusk.mixin;

import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.util.List;
import java.util.Set;
import honeydusk.render.EarlyShaders;
import honeydusk.shader.CloudShader;
import honeydusk.shader.TerrainShader;
import honeydusk.visuals.PostShaders;

@Mixin(ShaderManager.class)
abstract class ShaderManagerMixin {
    @ModifyArg(method = "loadShader", at = @At(value = "INVOKE", target = "Lcom/google/common/collect/ImmutableMap$Builder;"
            + "put(Ljava/lang/Object;Ljava/lang/Object;)Lcom/google/common/collect/ImmutableMap$Builder;"), index = 1)
    private static Object honeydusk$source(Object shader, Object source) {
        if (!(source instanceof String text)) return source;
        String name = String.valueOf(shader);
        return CloudShader.source(name, TerrainShader.source(name, text));
    }

    @ModifyVariable(method = "compilePipelines", at = @At("HEAD"), argsOnly = true, require = 0)
    private static List<RenderPipeline> honeydusk$early(List<RenderPipeline> pipelines) {
        return EarlyShaders.with(pipelines);
    }

    @Inject(method = "isPostEffectValid", at = @At("HEAD"), cancellable = true, require = 0)
    private void honeydusk$trusted(Identifier effect, Set<Identifier> allowedTargets, CallbackInfoReturnable<Boolean> result) {
        if (PostShaders.ours(effect)) result.setReturnValue(true);
    }
}
