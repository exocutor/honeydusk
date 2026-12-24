package honeydusk.mixin;

import honeydusk.render.ChunkPlaces;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "net.minecraft.client.multiplayer.ClientChunkCache$Storage")
abstract class ChunkStorageMixin implements ChunkPlaces {
    @Shadow @Final private AtomicReferenceArray<LevelChunk> chunks;

    @Override
    public LevelChunk honeydusk$at(int place) { return place < chunks.length() ? chunks.get(place) : null; }
}
