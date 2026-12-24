package honeydusk.mixin;

import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.render.SectionSight;

@Mixin(ClientChunkCache.class)
abstract class ChunkArrivalMixin {
    @Inject(require = 1, method = "replaceWithPacketData", at = @At("RETURN"))
    private void honeydusk$arrived(CallbackInfoReturnable<LevelChunk> chunk) { SectionSight.arrived(chunk.getReturnValue()); }
}
