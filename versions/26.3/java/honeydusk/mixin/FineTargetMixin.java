package honeydusk.mixin;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import honeydusk.budget.WorldScale;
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
    @Unique private static final ColorTargetState honeydusk$FINE = new ColorTargetState(Optional.empty(), GpuFormat.RGBA16_FLOAT, ColorTargetState.WRITE_ALL);
    @Unique private static boolean honeydusk$fine;

    @Inject(method = "createPass", at = @At("HEAD"))
    private static void honeydusk$markFine(TextureManager textures, PostChainConfig.Pass pass, Identifier chain, CallbackInfoReturnable<PostPass> info) {
        honeydusk$fine = WorldScale.fine(pass.outputTarget());
    }

    @ModifyArg(method = "createPass", at = @At(value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/pipeline/RenderPipeline$Builder;withColorTargetState(Lcom/mojang/renderpearl/api/pipeline/ColorTargetState;)Lcom/mojang/renderpearl/api/pipeline/RenderPipeline$Builder;"))
    private static ColorTargetState honeydusk$state(ColorTargetState state) { return honeydusk$fine ? honeydusk$FINE : state; }
}
