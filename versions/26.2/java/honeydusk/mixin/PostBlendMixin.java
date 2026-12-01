package honeydusk.mixin;

import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.Arrays;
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
import honeydusk.render.Draw;
import honeydusk.visuals.PostShaders;

@Mixin(PostChain.class)
abstract class PostBlendMixin {
    @Unique private static RenderPipeline.Snippet honeydusk$multiply;
    @Unique private static boolean honeydusk$multiplied;

    @Inject(method = "createPass", at = @At("HEAD"))
    private static void honeydusk$mark(TextureManager textures, PostChainConfig.Pass pass, Identifier chain, CallbackInfoReturnable<PostPass> info) {
        honeydusk$multiplied = PostShaders.multiplied(pass.fragmentShaderId());
    }

    @ModifyArg(method = "createPass", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/pipeline/RenderPipeline;builder([Lcom/mojang/blaze3d/pipeline/RenderPipeline$Snippet;)Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;"))
    private static RenderPipeline.Snippet[] honeydusk$blend(RenderPipeline.Snippet[] parts) {
        if (!honeydusk$multiplied) return parts;
        if (honeydusk$multiply == null) honeydusk$multiply = RenderPipeline.builder().withColorTargetState(new ColorTargetState(Draw.multiplying())).buildSnippet();
        var blended = Arrays.copyOf(parts, parts.length + 1);
        blended[parts.length] = honeydusk$multiply;
        return blended;
    }
}