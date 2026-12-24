package honeydusk.mixin;

import com.mojang.renderpearl.api.pipeline.ShaderType;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.render.LandSight;
import honeydusk.visuals.PostShaders;

@Mixin(targets = {"net.minecraft.client.renderer.GameRenderer$1", "net.minecraft.client.renderer.ShaderManager$Configs"})
abstract class PackShaderSourceMixin {
    @Inject(method = "getShader", at = @At("HEAD"), cancellable = true, require = 0)
    private void honeydusk$own(Identifier shader, ShaderType type, CallbackInfoReturnable<String> source) {
        String own = PostShaders.own(shader, type == ShaderType.FRAGMENT);
        if (own == null && type == ShaderType.FRAGMENT) own = LandSight.source(shader);
        if (own != null) source.setReturnValue(own);
    }
}