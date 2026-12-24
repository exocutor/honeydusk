package honeydusk.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

// a level face of one colour added to a section as a part of its fluids
public final class FluidFaces {
    private FluidFaces() {}

    // x, y and z name the block within its section, the rest is counted from there
    public static void level(FluidRenderer.Output output, ChunkSectionLayer layer, float x, float y, float z,
                             float x0, float z0, float x1, float z1, float height, int color, float u, float v, int light) {
        var builder = output.getBuilder(layer);
        corner(builder, x + x0, y + height, z + z0, color, u, v, light);
        corner(builder, x + x0, y + height, z + z1, color, u, v, light);
        corner(builder, x + x1, y + height, z + z1, color, u, v, light);
        corner(builder, x + x1, y + height, z + z0, color, u, v, light);
    }

    private static void corner(VertexConsumer builder, float x, float y, float z, int color, float u, float v, int light) {
        builder.addVertex(x, y, z, color, u, v, OverlayTexture.NO_OVERLAY, light, 0.0f, 1.0f, 0.0f);
    }
}
