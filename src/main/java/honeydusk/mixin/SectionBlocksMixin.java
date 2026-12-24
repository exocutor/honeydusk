package honeydusk.mixin;

import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import honeydusk.render.SectionSight;

@Mixin(LevelChunkSection.class)
abstract class SectionBlocksMixin implements SectionSight.Blocks {
    @Unique private volatile SectionMesh honeydusk$sight;
    @Unique private int honeydusk$arrivals;

    @Override
    public SectionMesh honeydusk$sight() { return honeydusk$sight; }

    @Override
    public synchronized int honeydusk$arrived() {
        honeydusk$sight = null;
        return ++honeydusk$arrivals;
    }

    @Override
    public synchronized void honeydusk$foreseen(SectionMesh sight, int arrival) { if (arrival == honeydusk$arrivals) honeydusk$sight = sight; }
}
