package honeydusk.mixin;

import com.mojang.renderpearl.api.pipeline.ColorTargetState;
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
    @Unique private static final ColorTargetState honeydusk$MULTIPLY = new ColorTargetState(Draw.multiplying());
    @Unique private static boolean honeydusk$multiplied;

    @Inject(method = "createPass", at = @At("HEAD"))
    private static void honeydusk$mark(TextureManager textures, PostChainConfig.Pass pass, Identifier chain, CallbackInfoReturnable<PostPass> info) {
        honeydusk$multiplied = PostShaders.multiplied(pass.fragmentShaderId());
    }

    @ModifyArg(method = "createPass", at = @At(value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/pipeline/RenderPipeline$Builder;withColorTargetState(Lcom/mojang/renderpearl/api/pipeline/ColorTargetState;)Lcom/mojang/renderpearl/api/pipeline/RenderPipeline$Builder;"))
    private static ColorTargetState honeydusk$blend(ColorTargetState state) {
        return honeydusk$multiplied ? honeydusk$MULTIPLY : state;
    }
}
