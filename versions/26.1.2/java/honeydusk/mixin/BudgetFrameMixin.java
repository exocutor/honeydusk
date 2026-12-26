package honeydusk.mixin;

import honeydusk.budget.Budget;
import honeydusk.budget.WorldScale;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class BudgetFrameMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void honeydusk$begin(CallbackInfo info) {
        Budget.begin();
        WorldScale.settle();
        WorldScale.plan();
    }

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void honeydusk$world(CallbackInfo info) { WorldScale.begin(false); }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void honeydusk$settle(CallbackInfo info) { WorldScale.settle(); }

    @Inject(method = "render", at = @At("TAIL"))
    private void honeydusk$end(CallbackInfo info) { Budget.end(); }
}
