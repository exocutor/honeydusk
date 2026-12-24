package honeydusk.render;

import net.minecraft.client.renderer.chunk.SectionMesh;

public interface SectionOrder {
    // gives back the mesh to be let go: the one before, or this one if it comes too late
    SectionMesh honeydusk$show(SectionMesh mesh, long asked);
}
