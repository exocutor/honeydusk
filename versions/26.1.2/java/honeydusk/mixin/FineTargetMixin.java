package honeydusk.mixin;

import com.mojang.blaze3d.opengl.GlConst;
import com.mojang.blaze3d.textures.TextureFormat;
import honeydusk.budget.WorldImage;
import org.lwjgl.opengl.GL30;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// what is gathered over the frames is written finer than a colour
@Mixin(GlConst.class)
abstract class FineTargetMixin {
    @Inject(method = "toGlInternalId(Lcom/mojang/blaze3d/textures/TextureFormat;)I", at = @At("HEAD"), cancellable = true)
    private static void honeydusk$fine(TextureFormat format, CallbackInfoReturnable<Integer> id) {
        if (WorldImage.fine && format == TextureFormat.RGBA8) id.setReturnValue(GL30.GL_RGBA16F);
    }
}
