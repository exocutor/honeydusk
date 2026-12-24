package honeydusk.render;

import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.joml.Vector3f;

// a level face of one colour added to a section as a part of its fluids
public final class FluidFaces {
    private FluidFaces() {}

    // x, y and z name the block within its section, the rest is counted from there
    public static void level(FluidRenderer.Output output, ChunkSectionLayer layer, float x, float y, float z,
                             float x0, float z0, float x1, float z1, float height, int color, float u, float v, int light) {
        long at = UVPair.pack(u, v);
        output.put(layer, x, y, z, new BakedQuad(new Vector3f(x0, height, z0), new Vector3f(x0, height, z1), new Vector3f(x1, height, z1),
                new Vector3f(x1, height, z0), at, at, at, at, Direction.UP, null), color, 255, light);
    }
}
