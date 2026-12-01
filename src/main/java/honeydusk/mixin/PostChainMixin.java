package honeydusk.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.RenderTargetDescriptor;
import java.util.List;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.visuals.PostShaders;

@Mixin(PostChain.class)
abstract class PostChainMixin implements PostShaders.Chain {
    @Shadow @Final private List<PostPass> passes;

    @Override public List<PostPass> honeydusk$passes() { return passes; }

    @Inject(method = "getOrCreatePersistentTarget", at = @At("RETURN"))
    private void honeydusk$copyScene(Identifier id, RenderTargetDescriptor descriptor, CallbackInfoReturnable<RenderTarget> result) {
        if (PostShaders.sceneCopy(id)) PostShaders.copyScene(result.getReturnValue());
    }
}