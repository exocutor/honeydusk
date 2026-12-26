package honeydusk.mixin;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// a creature that shows no name is not asked from how far its name can be read
@Mixin(LivingEntityRenderer.class)
abstract class NamelessMixin<T extends LivingEntity, S extends LivingEntityRenderState> extends EntityRenderer<T, S> {
    private NamelessMixin(EntityRendererProvider.Context context) { super(context); }

    @Inject(require = 0, method = "extractNameTags(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("HEAD"), cancellable = true)
    private void honeydusk$nameless(T entity, S state, float partialTicks, CallbackInfo info) {
        if (entityRenderDispatcher.camera == null) return;
        double apart = entityRenderDispatcher.distanceToSqr(entity);
        if (shouldShowName(entity, apart) || entity.belowNameDisplay() != null) return;
        state.distanceToCameraSq = apart;
        info.cancel();
    }
}
