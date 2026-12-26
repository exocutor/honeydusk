package honeydusk.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.textures.GpuSampler;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.client.renderer.texture.TextureManager;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

// the land seen lately is drawn first, then of every other section what the graphics card finds in sight. every section
// is bound by itself here, so the first part is drawn outright and only what the card chooses from goes by commands
public final class LandDraws {
    private static final LandCommands BEHIND = new LandCommands("behind"), SHEER = new LandCommands("translucent");

    // the frame being drawn
    private static ChunkSectionsToRender first, behind;
    private static GpuBufferSlice view;
    private static TerrainBatches.Rows rows;
    private static boolean asking;

    private LandDraws() {}

    public static ChunkSectionsToRender prepare(Matrix4fc modelView, SectionRenderDispatcher dispatcher, List<RenderSection> visible, TextureManager textures) {
        LandSight.next();
        var shown = DrawGroups.groups();
        var hidden = DrawGroups.groups();
        var sections = new ArrayList<ChunkSectionInfo>();
        int longest = TerrainBatches.extract(dispatcher, visible, 0.0, true, sections, shown, hidden, DrawGroups.Group::new);
        rows = TerrainBatches.rows();
        BEHIND.write(rows.stamp, hidden, false, false);
        SHEER.write(rows.sheerStamp, shown, true, true);
        view = Draw.transform(new Matrix4f(modelView), 1.0f, 1.0f, 1.0f, 1.0f);
        first = DrawGroups.packed(sections, shown, longest, modelView, textures);
        behind = new ChunkSectionsToRender(first.textureView(), DrawGroups.perLayer(hidden), longest, first.chunkSectionInfos());
        asking = !sections.isEmpty() && LandSight.asks();
        return first;
    }

    // called once a group of the land is drawn, draws what is to come after it
    public static void judged(ChunkSectionsToRender land, ChunkSectionLayerGroup group, GpuSampler sampler) {
        if (land != first || group != ChunkSectionLayerGroup.OPAQUE) return;
        var rest = behind;
        first = behind = null;
        if (asking && LandSight.judge(rows, group.outputTarget().getDepthTextureView(), view, BEHIND, SHEER)) {
            choose(rest, BEHIND, false);
            choose(land, SHEER, true);
        }
        if (!BEHIND.empty()) rest.renderGroup(group, sampler);
    }

    private static void choose(ChunkSectionsToRender land, LandCommands commands, boolean translucent) {
        land.drawGroupsPerLayer().forEach((layer, lists) -> {
            if (layer.translucent() != translucent) return;
            lists.replaceAll((key, draws) -> draws instanceof SectionRuns runs ? new ChosenRuns(runs.groups, runs.backward, commands.chosen(), commands.from(layer)) : draws);
        });
    }
}
