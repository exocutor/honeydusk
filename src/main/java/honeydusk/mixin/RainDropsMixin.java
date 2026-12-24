package honeydusk.mixin;

import honeydusk.visuals.Rainfall;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// slanted rain and splashes bring drops of their own
@Mixin(ClientLevel.class)
abstract class RainDropsMixin {
    @Inject(method = "addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V", at = @At("HEAD"), cancellable = true)
    private void honeydusk$ownDrops(ParticleOptions particle, double x, double y, double z, double xd, double yd, double zd, CallbackInfo info) {
        if (particle.getType() == ParticleTypes.RAIN && Rainfall.falls((ClientLevel) (Object) this) || particle.getType() == ParticleTypes.SPLASH && honeydusk.visuals.Splashes.own()) info.cancel();
    }
}
