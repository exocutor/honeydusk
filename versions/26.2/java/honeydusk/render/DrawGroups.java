package honeydusk.render;

import com.mojang.blaze3d.IndexType;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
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
import honeydusk.visuals.SunShadows;

public final class DrawGroups {
    private static final ChunkSectionLayer[] LAYERS = ChunkSectionLayer.values();

    public record Group(GpuBuffer vertex, GpuBuffer index, IndexType type, List<IndexedDraw> draws, boolean far) {}

    // the land made for this frame, until the game hands it on
    private static ChunkSectionsToRender made;

    private DrawGroups() {}

    public static void make(ChunkSectionsToRender land) { made = land; }

    public static boolean made() { return made != null; }

    public static ChunkSectionsToRender take() {
        var land = made;
        made = null;
        return land;
    }

    public static ChunkSectionsToRender sections(SectionRenderDispatcher dispatcher, List<SectionRenderDispatcher.RenderSection> visible, Matrix4fc modelView,
                                                 TextureManager textures) {
        var groups = groups();
        var sections = new ArrayList<ChunkSectionInfo>();
        int largest = TerrainBatches.extract(dispatcher, visible, 0.0, true, sections, groups, Group::new);
        return packed(sections, groups, largest, modelView, textures);
    }

    // the land that casts into the part of the sun's map being drawn
    static ChunkSectionsToRender casters(SectionRenderDispatcher dispatcher, Matrix4fc light, TextureManager textures) {
        var groups = groups();
        var sections = new ArrayList<ChunkSectionInfo>();
        int largest = TerrainBatches.casters(dispatcher, SunShadows.casting(), SunShadows.light(0), SunShadows.light(1), SunShadows.light(2), sections, groups, Group::new);
        return packed(sections, groups, largest, light, textures);
    }

    static void draw(ChunkSectionsToRender land, RenderPass pass, ChunkSectionLayer layer, RenderPipeline pipeline) {
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        var index = land.maxIndicesRequired() == 0 ? null : indices.getBuffer(land.maxIndicesRequired());
        var type = land.maxIndicesRequired() == 0 ? null : indices.type();
        pass.bindTexture("Sampler0", land.textureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
        pass.setPipeline(pipeline);
        for (var draws : land.drawGroupsPerLayer().get(layer).values()) {
            if (draws instanceof SectionRuns runs) runs.draw(pass, index, type, land.chunkSectionInfos());
        }
    }

    static EnumMap<ChunkSectionLayer, List<Group>> groups() {
        var groups = new EnumMap<ChunkSectionLayer, List<Group>>(ChunkSectionLayer.class);
        for (var layer : LAYERS) groups.put(layer, new ArrayList<>());
        return groups;
    }

    static ChunkSectionsToRender packed(List<ChunkSectionInfo> sections, EnumMap<ChunkSectionLayer, List<Group>> groups, int largest, Matrix4fc modelView,
                                                TextureManager textures) {
        var atlas = textures.getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView();
        int wide = atlas.getWidth(0), tall = atlas.getHeight(0);
        var view = new Matrix4f(modelView);
        var infos = new DynamicUniforms.ChunkSectionInfo[sections.size()];
        for (int at = 0; at < infos.length; at++) {
            var section = sections.get(at);
            infos[at] = new DynamicUniforms.ChunkSectionInfo(view, section.x(), section.y(), section.z(), section.visibility(), wide, tall);
        }
        var uniforms = RenderSystem.getDynamicUniforms().writeChunkSections(infos);
        return new ChunkSectionsToRender(atlas, perLayer(groups), largest, uniforms);
    }

    static EnumMap<ChunkSectionLayer, Int2ObjectOpenHashMap<List<RenderPass.Draw<GpuBufferSlice[]>>>> perLayer(EnumMap<ChunkSectionLayer, List<Group>> groups) {
        var perLayer = new EnumMap<ChunkSectionLayer, Int2ObjectOpenHashMap<List<RenderPass.Draw<GpuBufferSlice[]>>>>(ChunkSectionLayer.class);
        for (var layer : LAYERS) {
            var lists = new Int2ObjectOpenHashMap<List<RenderPass.Draw<GpuBufferSlice[]>>>();
            var made = groups.get(layer);
            // the game draws a translucent list from its far end
            if (!made.isEmpty()) lists.put(0, new SectionRuns(made, false));
            perLayer.put(layer, lists);
        }
        return perLayer;
    }
}
