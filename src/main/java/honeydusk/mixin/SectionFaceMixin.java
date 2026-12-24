package honeydusk.mixin;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import honeydusk.render.Corners;
import honeydusk.render.Faces;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

// fills the bytes of a face the game leaves as they were: the mark effects know it by and the tints of its corners
@Mixin(SectionBufferBuilder.class)
abstract class SectionFaceMixin {
    @Unique private int honeydusk$mark = Faces.PLAIN;
    @Unique private long honeydusk$tints;

    @ModifyVariable(require = 1, method = "addQuad(FFFLnet/minecraft/client/resources/model/geometry/BakedQuad;Lcom/mojang/blaze3d/vertex/QuadInstance;)V",
            at = @At("HEAD"), argsOnly = true)
    private QuadInstance honeydusk$block(QuadInstance instance) {
        honeydusk$mark = Faces.PLAIN;
        honeydusk$tints = ((Corners.Tinted) instance).honeydusk$tints();
        return instance;
    }

    // the alpha of a fluid's colour is its mark, or how thick the murk is
    @ModifyVariable(require = 1, method = "addFluidQuad", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int honeydusk$fluid(int color) {
        honeydusk$mark = color >>> 24 == 0 ? Faces.PLAIN : color >>> 24;
        honeydusk$tints = 0L;
        return color;
    }

    @Redirect(require = 1, method = "addQuad(Lnet/minecraft/client/resources/model/geometry/BakedQuad;FFFIIJ)V", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/ByteBufferBuilder;reserve(I)J"))
    private long honeydusk$fill(ByteBufferBuilder buffer, int bytes) {
        long at = buffer.reserve(bytes);
        MemoryUtil.memPutByte(at + 4L, (byte) honeydusk$mark);
        MemoryUtil.memPutLong(at + 24L, honeydusk$tints);
        return at;
    }
}
