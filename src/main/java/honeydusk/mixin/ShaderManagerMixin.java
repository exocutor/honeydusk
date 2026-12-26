package honeydusk.mixin;

import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.Set;
import honeydusk.shader.AirShader;
import honeydusk.shader.BodyFog;
import honeydusk.shader.CloudShader;
import honeydusk.shader.Glint;
import honeydusk.shader.HerdShader;
import honeydusk.shader.TerrainShader;
import honeydusk.visuals.PostShaders;

@Mixin(ShaderManager.class)
abstract class ShaderManagerMixin {
    @ModifyArg(method = "loadShader", at = @At(value = "INVOKE", target = "Lcom/google/common/collect/ImmutableMap$Builder;"
            + "put(Ljava/lang/Object;Ljava/lang/Object;)Lcom/google/common/collect/ImmutableMap$Builder;"), index = 1)
    private static Object honeydusk$source(Object shader, Object source) {
        if (!(source instanceof String text)) return source;
        String name = String.valueOf(shader);
        return CloudShader.source(name, AirShader.land(name, TerrainShader.source(name, HerdShader.source(name, BodyFog.source(name, Glint.source(name, text))))));
    }

    // shared pieces of shader text are read apart from the shaders that take them in
    @ModifyArg(method = "loadInclude", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/pipeline/ShaderSource$CachedIncludeSource;create(Lnet/minecraft/resources/Identifier;Ljava/lang/String;)Lcom/mojang/blaze3d/pipeline/ShaderSource$CachedIncludeSource;"), index = 1)
    private static String honeydusk$include(String source) { return TerrainShader.globals(source); }

    @Inject(method = "isPostEffectValid", at = @At("HEAD"), cancellable = true, require = 0)
    private void honeydusk$trusted(Identifier effect, Set<Identifier> allowedTargets, CallbackInfoReturnable<Boolean> result) {
        if (PostShaders.ours(effect)) result.setReturnValue(true);
    }
}
