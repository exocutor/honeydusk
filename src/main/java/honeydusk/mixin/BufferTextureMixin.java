package honeydusk.mixin;

import org.lwjgl.opengl.GL33C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.render.BufferTextures;

@Mixin(targets = "com.mojang.renderpearl.backend.opengl.GlCommandEncoder")
abstract class BufferTextureMixin {
    private static final int BUFFER_TEXTURE = 0x8C2A;

    @Redirect(require = 1, method = "setupDraw", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL33C;glTexBuffer(III)V"))
    private void honeydusk$attach(int target, int format, int buffer) {
        if (target == BUFFER_TEXTURE && BufferTextures.KEEP) BufferTextures.bind(format, buffer);
        else GL33C.glTexBuffer(target, format, buffer);
    }
}