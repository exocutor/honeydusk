package honeydusk.render;

import net.minecraft.world.level.chunk.LevelChunk;

// the chunks the client holds, by their place in the store
public interface ChunkPlaces {
    // the chunk at that place, none where the store ends before it
    LevelChunk honeydusk$at(int place);
}
