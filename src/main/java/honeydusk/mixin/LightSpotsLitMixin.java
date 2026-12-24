package honeydusk.mixin;

import honeydusk.render.LightSpots;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientChunkCache.class)
abstract class LightSpotsLitMixin {
    @Inject(require = 1, method = "onLightUpdate", at = @At("HEAD"))
    private void honeydusk$lit(LightLayer layer, SectionPos section, CallbackInfo info) { LightSpots.changed(); }

    @Inject(require = 1, method = "replaceWithPacketData", at = @At("RETURN"))
    private void honeydusk$loaded(CallbackInfoReturnable<LevelChunk> info) { LightSpots.changed(); }

    // which chunks count as there hangs on the middle and the width of what is kept
    @Inject(require = 1, method = {"updateViewCenter", "updateViewRadius"}, at = @At("RETURN"))
    private void honeydusk$moved(CallbackInfo info) { LightSpots.changed(); }

    @Inject(require = 1, method = "drop", at = @At("RETURN"))
    private void honeydusk$dropped(CallbackInfo info) { LightSpots.changed(); }
}
