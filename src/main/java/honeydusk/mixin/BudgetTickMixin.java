package honeydusk.mixin;

import honeydusk.budget.Timing;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class BudgetTickMixin {
    @Inject(method = "runTick", at = @At("HEAD"))
    private void honeydusk$turn(CallbackInfo info) { Timing.turn(); }
}
