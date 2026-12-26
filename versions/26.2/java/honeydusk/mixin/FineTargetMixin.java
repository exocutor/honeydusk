package honeydusk.mixin;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import honeydusk.budget.WorldScale;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostChainConfig;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// what is gathered over the frames is written finer than a colour
@Mixin(PostChain.class)
abstract class FineTargetMixin {
    @Unique private static RenderPipeline.Snippet honeydusk$finer;
    @Unique private static boolean honeydusk$fine;

    @Inject(method = "createPass", at = @At("HEAD"))
    private static void honeydusk$markFine(TextureManager textures, PostChainConfig.Pass pass, Identifier chain, CallbackInfoReturnable<PostPass> info) {
        honeydusk$fine = WorldScale.fine(pass.outputTarget());
    }

    @ModifyArg(method = "createPass", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/pipeline/RenderPipeline;builder([Lcom/mojang/blaze3d/pipeline/RenderPipeline$Snippet;)Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;"))
    private static RenderPipeline.Snippet[] honeydusk$state(RenderPipeline.Snippet[] parts) {
        if (!honeydusk$fine) return parts;
        if (honeydusk$finer == null) {
            honeydusk$finer = RenderPipeline.builder().withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA16_FLOAT, ColorTargetState.WRITE_ALL)).buildSnippet();
        }
        var finer = Arrays.copyOf(parts, parts.length + 1);
        finer[parts.length] = honeydusk$finer;
        return finer;
    }
}
