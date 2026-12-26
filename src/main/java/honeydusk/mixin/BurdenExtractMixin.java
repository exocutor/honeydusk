package honeydusk.mixin;

import honeydusk.burden.Bearer;
import honeydusk.burden.Ledger;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelExtractor.class)
abstract class BurdenExtractMixin {
    @Inject(require = 0, method = "extract", at = @At("HEAD"))
    private void honeydusk$land(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.LAND); }

    @Inject(require = 0, method = "extract", at = @At("RETURN"))
    private void honeydusk$over(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.REST); }

    @Inject(require = 0, method = {"extractVisibleEntities", "extractVisibleBlockEntities"}, at = @At("HEAD"))
    private void honeydusk$things(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.THINGS); }

    @Inject(require = 0, method = {"extractVisibleEntities", "extractVisibleBlockEntities"}, at = @At("RETURN"))
    private void honeydusk$back(CallbackInfo info) { if (Ledger.on) Ledger.turn(Ledger.LAND); }

    @Inject(require = 0, method = "isEntityVisible", at = @At("HEAD"))
    private void honeydusk$next(Entity entity, Frustum frustum, double x, double y, double z, float partialTicks, long fade, CallbackInfoReturnable<Boolean> result) {
        if (Ledger.fine) Ledger.turn(entity);
    }

    @Inject(require = 0, method = "extractEntity", at = @At("RETURN"))
    private void honeydusk$state(Entity entity, float partialTicks, CallbackInfoReturnable<EntityRenderState> result) {
        if (Ledger.fine) ((Bearer) result.getReturnValue()).honeydusk$thing(Ledger.of(entity));
    }
}
