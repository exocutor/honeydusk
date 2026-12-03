package honeydusk.mixin;

import honeydusk.visuals.FlowingCape;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(CapeLayer.class)
abstract class FlowingCapeMixin {
    @ModifyArg(require = 0, method = "submit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel"), index = 0)
    private Model<?> honeydusk$flowing(Model<?> model) {
        return FlowingCape.on() ? FlowingCape.figure() : model;
    }
}
