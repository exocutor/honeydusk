package honeydusk.mixin;

import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.frontend.FrontendCommandEncoder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.render.LandSight;

@Mixin(FrontendCommandEncoder.class)
abstract class SplitPassMixin {
    @Inject(method = "createRenderPass(Lcom/mojang/renderpearl/api/commands/RenderPassDescriptor;)Lcom/mojang/renderpearl/api/commands/RenderPass;",
            at = @At("RETURN"), cancellable = true, require = 0)
    private void honeydusk$splittable(RenderPassDescriptor descriptor, CallbackInfoReturnable<RenderPass> result) {
        var opened = LandSight.opened((CommandEncoder) this, descriptor, result.getReturnValue());
        if (opened != result.getReturnValue()) result.setReturnValue(opened);
    }
}
