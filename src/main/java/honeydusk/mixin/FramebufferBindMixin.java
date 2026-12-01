package honeydusk.mixin;

import com.mojang.renderpearl.backend.opengl.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "com.mojang.renderpearl.backend.opengl.GlCommandEncoder")
abstract class FramebufferBindMixin {
    private static final boolean KEEP = !"false".equalsIgnoreCase(System.getProperty("honeydusk.keep-framebuffer"));

    @Redirect(require = 1, method = {"submitRenderPass", "finishRenderPass", "clearColorAndDepthTextures", "clearDepthTexture"},
            at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/opengl/GlStateManager;_glBindFramebuffer(II)V"))
    private void honeydusk$bind(int target, int framebuffer) {
        if (framebuffer != 0 || !KEEP) GlStateManager._glBindFramebuffer(target, framebuffer);
    }

    @Inject(require = 1, method = "presentTexture", at = @At("HEAD"))
    private void honeydusk$show(CallbackInfo info) {
        GlStateManager._glBindFramebuffer(36160, 0);
    }
}