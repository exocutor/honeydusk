package honeydusk.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.visuals.Crumbs;
import honeydusk.visuals.Husks;

@Mixin(LivingEntity.class)
abstract class CrumbsCreatureMixin {
    @Inject(require = 0, method = "handleDamageEvent", at = @At("TAIL"))
    private void honeydusk$hurt(DamageSource source, CallbackInfo info) { Husks.hurt((LivingEntity) (Object) this, source); }

    @Inject(require = 0, method = "makePoofParticles", at = @At("HEAD"), cancellable = true)
    private void honeydusk$falls(CallbackInfo info) { if (Husks.falls((LivingEntity) (Object) this)) info.cancel(); }

    @Inject(require = 0, method = "spawnItemParticles", at = @At("HEAD"), cancellable = true)
    private void honeydusk$used(ItemStack stack, int count, CallbackInfo info) { if (Crumbs.used((LivingEntity) (Object) this, stack, count)) info.cancel(); }
}
