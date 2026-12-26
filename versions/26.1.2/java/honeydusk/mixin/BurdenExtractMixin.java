package honeydusk.mixin;

import honeydusk.burden.Bearer;
import honeydusk.burden.Ledger;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelRenderer.class)
abstract class BurdenExtractMixin {
    @Inject(require = 0, method = {"extractLevel", "update"}, at = @At("HEAD"))
    private void honeydusk$land(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.LAND); }

    @Inject(require = 0, method = {"extractLevel", "update"}, at = @At("RETURN"))
    private void honeydusk$over(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.REST); }

    @Inject(require = 0, method = {"extractVisibleEntities", "extractVisibleBlockEntities"}, at = @At("HEAD"))
    private void honeydusk$things(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.THINGS); }

    @Inject(require = 0, method = {"extractVisibleEntities", "extractVisibleBlockEntities"}, at = @At("RETURN"))
    private void honeydusk$back(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.LAND); }

    @Inject(require = 0, method = "extractEntity", at = @At("RETURN"))
    private void honeydusk$state(Entity entity, float partialTicks, CallbackInfoReturnable<EntityRenderState> result) {
        if (Ledger.fine) ((Bearer) result.getReturnValue()).honeydusk$thing(Ledger.of(entity));
    }
}
