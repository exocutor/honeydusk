package honeydusk.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import honeydusk.burden.Ledger;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = EntityRenderDispatcher.class, priority = 900)
abstract class BurdenEntityStateMixin {
    @Inject(require = 0, method = "shouldRender", at = @At("HEAD"))
    private void honeydusk$next(Entity entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> result) { if (Ledger.fine) Ledger.turn(entity); }

    @Inject(require = 0, method = "submit", at = @At("HEAD"))
    private void honeydusk$submits(EntityRenderState state, CameraRenderState camera, double x, double y, double z, PoseStack poses, SubmitNodeCollector nodes, CallbackInfo info) {
        if (Ledger.fine) Ledger.follow(state);
    }
}
