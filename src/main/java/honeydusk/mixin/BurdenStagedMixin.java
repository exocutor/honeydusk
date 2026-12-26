package honeydusk.mixin;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import honeydusk.burden.CardClock;
import honeydusk.burden.Ledger;
import honeydusk.burden.Shares;
import net.minecraft.client.renderer.StagedVertexBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StagedVertexBuffer.class)
abstract class BurdenStagedMixin {
    @Shadow private StagedVertexBuffer.Draw lastBuildingDraw;
    @Shadow private BufferBuilder lastVertexBuilder;
    @Unique private Object honeydusk$before;

    @Inject(require = 0, method = "getVertexBuilder", at = @At("HEAD"))
    private void honeydusk$written(StagedVertexBuffer.Draw draw, CallbackInfoReturnable<VertexConsumer> result) {
        if (!CardClock.fine()) return;
        int before = lastVertexBuilder == null ? 0 : ((BurdenVerticesAccess) lastVertexBuilder).honeydusk$written();
        Shares.written(lastBuildingDraw, before, draw, Ledger.owner());
    }

    @Inject(require = 0, method = "upload", at = @At("HEAD"))
    private void honeydusk$uploads(CallbackInfo info) {
        if (!CardClock.on()) return;
        if (CardClock.fine()) Shares.written(lastBuildingDraw, lastVertexBuilder == null ? 0 : ((BurdenVerticesAccess) lastVertexBuilder).honeydusk$written(), null, null);
        honeydusk$before = CardClock.turn(CardClock.fine() ? Shares.sent() : Ledger.owner() == Ledger.SCREEN ? Ledger.SCREEN : Ledger.THINGS);
    }

    @Inject(require = 0, method = "upload", at = @At("RETURN"))
    private void honeydusk$uploaded(CallbackInfo info) { if (CardClock.on() && honeydusk$before != null) CardClock.turn(honeydusk$before); }

    @Inject(require = 0, method = "getExecuteInfo", at = @At("HEAD"))
    private void honeydusk$drawn(StagedVertexBuffer.Draw draw, CallbackInfoReturnable<StagedVertexBuffer.ExecuteInfo> result) { if (CardClock.fine()) CardClock.turn(Shares.of(draw)); }
}
