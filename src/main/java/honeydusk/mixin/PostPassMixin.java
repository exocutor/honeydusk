package honeydusk.mixin;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import java.util.Map;
import net.minecraft.client.renderer.PostPass;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.visuals.PostShaders;

@Mixin(PostPass.class)
abstract class PostPassMixin implements PostShaders.Pass {
    @Shadow @Final private Map<String, GpuBuffer> customUniforms;

    @Override public Map<String, GpuBuffer> honeydusk$uniforms() { return customUniforms; }

    @Inject(method = "close", at = @At("HEAD"))
    private void honeydusk$keepFrame(CallbackInfo info) {
        customUniforms.values().removeIf(PostShaders::shared);
    }
}
