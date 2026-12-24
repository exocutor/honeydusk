package honeydusk.mixin;

import honeydusk.render.ChunkPlaces;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

// the land is built off the render thread and asks for biomes while a change of render distance puts a smaller store in place,
// a place counted for the larger one is then past its end
@Mixin(ClientChunkCache.class)
abstract class ChunkCacheMixin {
    @Redirect(method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/LevelChunk;", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientChunkCache$Storage;getChunk(I)Lnet/minecraft/world/level/chunk/LevelChunk;"))
    private LevelChunk honeydusk$within(@Coerce Object storage, int place) { return ((ChunkPlaces) storage).honeydusk$at(place); }
}
