package honeydusk.mixin;

import honeydusk.visuals.Splashes;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// marks the moment a body throws up its own drops, so the game's are left out just then
@Mixin(Entity.class)
abstract class EntitySplashMixin {
    @Inject(method = "doWaterSplashEffect", at = @At("HEAD"))
    private void honeydusk$splashing(CallbackInfo info) {
        if (((Entity) (Object) this).level().isClientSide()) Splashes.own(true);
    }

    @Inject(method = "doWaterSplashEffect", at = @At("RETURN"))
    private void honeydusk$splashed(CallbackInfo info) {
        if (((Entity) (Object) this).level().isClientSide()) Splashes.own(false);
    }
}
