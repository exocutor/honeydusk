package honeydusk.render;

import com.mojang.blaze3d.IndexType;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.client.renderer.DynamicUniforms;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

public final class DrawGroups {
    private static final ChunkSectionLayer[] LAYERS = ChunkSectionLayer.values();

    public record Group(GpuBuffer vertex, GpuBuffer index, IndexType type, List<IndexedDraw> draws) {}

    private DrawGroups() {}

    public static ChunkSectionsToRender sections(SectionRenderDispatcher dispatcher, List<SectionRenderDispatcher.RenderSection> visible, Matrix4fc modelView,
                                                 TextureManager textures) {
        var groups = new EnumMap<ChunkSectionLayer, List<Group>>(ChunkSectionLayer.class);
        for (var layer : LAYERS) groups.put(layer, new ArrayList<>());
        var sections = new ArrayList<ChunkSectionInfo>();
        int largest = TerrainBatches.extract(dispatcher, visible, 0.0, true, sections, groups, Group::new);
        var atlas = textures.getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView();
        int wide = atlas.getWidth(0), tall = atlas.getHeight(0);
        var infos = new DynamicUniforms.ChunkSectionInfo[sections.size()];
        for (int at = 0; at < infos.length; at++) {
            var section = sections.get(at);
            infos[at] = new DynamicUniforms.ChunkSectionInfo(new Matrix4f(modelView), section.x(), section.y(), section.z(), section.visibility(), wide, tall);
        }
        var uniforms = RenderSystem.getDynamicUniforms().writeChunkSections(infos);
        var perLayer = new EnumMap<ChunkSectionLayer, Int2ObjectOpenHashMap<List<RenderPass.Draw<GpuBufferSlice[]>>>>(ChunkSectionLayer.class);
        for (var layer : LAYERS) {
            var lists = new Int2ObjectOpenHashMap<List<RenderPass.Draw<GpuBufferSlice[]>>>();
            var made = groups.get(layer);
            // the game draws a translucent list back to front, so all of it goes into one list in the order it was found
            List<RenderPass.Draw<GpuBufferSlice[]>> one = layer.translucent() && !made.isEmpty() ? new ArrayList<>() : null;
            if (one != null) lists.put(0, one);
            for (int group = 0; group < made.size(); group++) {
                var batch = made.get(group);
                var draws = one != null ? one : new ArrayList<RenderPass.Draw<GpuBufferSlice[]>>(batch.draws().size());
                if (one == null) lists.put(group, draws);
                for (var draw : batch.draws()) {
                    int section = draw.baseInstance();
                    draws.add(new RenderPass.Draw<>(0, batch.vertex(), batch.index(), batch.type(), draw.firstIndex(), draw.indexCount(), draw.baseVertex(),
                            (slices, uploader) -> uploader.upload("ChunkSection", slices[section])));
                }
            }
            perLayer.put(layer, lists);
        }
        return new ChunkSectionsToRender(atlas, perLayer, largest, uniforms);
    }
}
