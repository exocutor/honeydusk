package honeydusk.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.DynamicGpuData.ChunkSectionInfo;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.joml.Matrix4fc;

// the land seen lately is drawn first, then of every other section what the graphics card finds in sight
public final class LandDraws {
    private static final LandTable INFOS = new LandTable("sections", GpuBuffer.USAGE_VERTEX);
    private static final LandCommands FIRST = new LandCommands("first"), BEHIND = new LandCommands("behind"), SHEER = new LandCommands("translucent");

    // filled and emptied again while a frame is prepared
    private static final List<ChunkSectionInfo> LISTED = new ArrayList<>();
    private static final EnumMap<ChunkSectionLayer, List<DrawGroups.Group>> SHOWN = lists(), HIDDEN = lists();

    // the frame being drawn
    private static ChunkSectionsToRender first, behind;
    private static final EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect>> firstDraws = lists(), behindDraws = lists();
    private static GpuBufferSlice view;
    private static TerrainBatches.Rows rows;
    private static boolean splitting;

    private LandDraws() {}

    public static ChunkSectionsToRender prepare(Matrix4fc modelView, boolean ordered, SectionRenderDispatcher dispatcher, List<RenderSection> visible, double fadeSeconds) {
        LandSight.next();
        int longest = TerrainBatches.extract(dispatcher, visible, fadeSeconds, ordered, LISTED, SHOWN, HIDDEN, DrawGroups.Group::new);
        rows = TerrainBatches.rows();
        INFOS.write(rows.stamp, LISTED.size() * DynamicGpuData.CHUNK_SECTION_UBO_SIZE, into -> {
            for (int at = 0; at < LISTED.size(); at++) LISTED.get(at).write(into.slice(at * DynamicGpuData.CHUNK_SECTION_UBO_SIZE, DynamicGpuData.CHUNK_SECTION_UBO_SIZE).order(ByteOrder.nativeOrder()));
        });
        empty(firstDraws);
        empty(behindDraws);
        boolean written = FIRST.write(rows.stamp, SHOWN, false, false);
        written |= BEHIND.write(rows.stamp, HIDDEN, false, false);
        written |= SHEER.write(rows.sheerStamp, SHOWN, true, ordered);
        list(FIRST, SHOWN, false, false, firstDraws);
        list(BEHIND, HIDDEN, false, false, behindDraws);
        list(SHEER, SHOWN, true, ordered, firstDraws);
        // Mesa's Vulkan for Intel reads the draws of a whole command buffer before it runs the first of them
        if (written) LandPasses.cut(RenderSystem.getDevice().createCommandEncoder());
        var atlas = Picture.view(TextureAtlas.LOCATION_BLOCKS);
        view = RenderSystem.getDynamicUniforms().writeTerrainTransform(modelView, atlas.getWidth(0), atlas.getHeight(0));
        if (longest != 0) RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).requestIndexCount(longest);
        first = new ChunkSectionsToRender.DrawIndirect(view, firstDraws, longest, INFOS.slice());
        behind = new ChunkSectionsToRender.DrawIndirect(view, behindDraws, longest, INFOS.slice());
        splitting = !LISTED.isEmpty() && LandSight.asks();
        LISTED.clear();
        empty(SHOWN);
        empty(HIDDEN);
        return first;
    }

    private static <T> EnumMap<ChunkSectionLayer, List<T>> lists() {
        var lists = new EnumMap<ChunkSectionLayer, List<T>>(ChunkSectionLayer.class);
        for (var layer : ChunkSectionLayer.values()) lists.put(layer, new ArrayList<>());
        return lists;
    }

    private static <T> void empty(EnumMap<ChunkSectionLayer, List<T>> lists) {
        for (var list : lists.values()) list.clear();
    }

    private static void list(LandCommands commands, EnumMap<ChunkSectionLayer, List<DrawGroups.Group>> groups, boolean translucent, boolean backward,
                             EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect>> into) {
        for (var layer : ChunkSectionLayer.values()) {
            if (layer.translucent() != translucent) continue;
            var draws = into.get(layer);
            var each = groups.get(layer);
            long from = commands.from(layer);
            for (int at = 0; at < each.size(); at++) {
                var group = each.get(backward ? each.size() - 1 - at : at);
                long bytes = (long) group.draws().size() * LandCommands.BYTES;
                draws.add(new ChunkSectionsToRender.GpuMultiDrawIndexedIndirect(FarLand.slice(group.vertex(), group.far()), group.index() == null ? null : group.index().slice(),
                        group.type(), commands.listed().slice(from, bytes), group.draws().size()));
                from += bytes;
            }
        }
    }

    // the same draws with the commands the card has gone over
    private static void choose(LandCommands commands, EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect>> draws) {
        if (commands.empty()) return;
        var listed = commands.listed().buffer();
        for (var layer : draws.values()) {
            layer.replaceAll(draw -> draw.indirectCommandBuffer().buffer() != listed ? draw : new ChunkSectionsToRender.GpuMultiDrawIndexedIndirect(
                    draw.vertexBuffer(), draw.indexBuffer(), draw.indexType(),
                    commands.chosen().slice(draw.indirectCommandBuffer().offset(), draw.indirectCommandBuffer().length()), draw.drawCount()));
        }
    }

    // the main pass of a frame whose land is parted has to be one that can be left
    public static RenderPass opened(CommandEncoder encoder, RenderPassDescriptor descriptor, RenderPass pass) {
        if (!splitting) return pass;
        String name = descriptor.label().get();
        if (!name.equals("Main") && !name.equals("Solid")) return pass;
        splitting = false;
        return new SplitPass(encoder, descriptor, pass);
    }

    // called once the land seen lately is drawn, gives what is to be drawn after it
    public static ChunkSectionsToRender judged(ChunkSectionsToRender land, RenderPass pass) {
        if (land != first) return null;
        first = null;
        if (pass instanceof SplitPass split) {
            split.leave();
            if (LandSight.judge(rows, split.attachment(1), view, BEHIND, SHEER)) {
                choose(BEHIND, behindDraws);
                choose(SHEER, firstDraws);
            }
            split.enter();
        }
        return behind;
    }
}
