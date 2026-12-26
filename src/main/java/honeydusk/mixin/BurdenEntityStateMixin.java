package honeydusk.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import honeydusk.burden.Ledger;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
abstract class BurdenEntityStateMixin {
    @Inject(require = 0, method = "submit", at = @At("HEAD"))
    private void honeydusk$submits(EntityRenderState state, CameraRenderState camera, double x, double y, double z, PoseStack poses, SubmitNodeCollector nodes, CallbackInfo info) {
        if (Ledger.fine) Ledger.follow(state);
    }
}
