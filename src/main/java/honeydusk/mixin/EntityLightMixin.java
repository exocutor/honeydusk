package honeydusk.mixin;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.light.DynamicLights;
import honeydusk.visuals.BodyShadows;

// a creature or a thing near a carried light, or carrying one, is lit by it, and one in the shade of the land is darker
@Mixin(EntityRenderer.class)
abstract class EntityLightMixin {
    @Inject(method = "getPackedLightCoords", at = @At("RETURN"), cancellable = true, require = 0)
    private void honeydusk$carried(Entity entity, float partial, CallbackInfoReturnable<Integer> coords) {
        int stored = coords.getReturnValueI();
        int raised = BodyShadows.shaded(DynamicLights.lightUp(stored, entity, partial), entity, partial);
        if (raised != stored) coords.setReturnValue(raised);
    }
}
