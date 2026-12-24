package honeydusk.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import java.nio.IntBuffer;
import java.util.AbstractList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.DynamicGpuData.IndexedDraw;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.lwjgl.BufferUtils;
import org.lwjgl.PointerBuffer;

// the draws of the land for a card that binds every section by itself: all runs of one section go out in a single call
public final class SectionRuns extends AbstractList<RenderPass.Draw<GpuBufferSlice[]>> {
    private static final int MOST = 64;
    // the runs joined into a call all begin at the first index
    private static final PointerBuffer FIRST = BufferUtils.createPointerBuffer(MOST);
    private static final IntBuffer COUNTS = BufferUtils.createIntBuffer(MOST), VERTICES = BufferUtils.createIntBuffer(MOST);

    private final List<DrawGroups.Group> groups;
    private final boolean backward;
    private final int size;

    SectionRuns(List<DrawGroups.Group> groups, boolean backward) {
        this.groups = groups;
        this.backward = backward;
        int all = 0;
        for (var group : groups) all += group.draws().size();
        size = all;
    }

    // what is seen through is drawn from the far end when its order counts
    static Map<ChunkSectionLayer, List<RenderPass.Draw<GpuBufferSlice[]>>> perLayer(Map<ChunkSectionLayer, List<DrawGroups.Group>> groups, boolean ordered) {
        var all = new EnumMap<ChunkSectionLayer, List<RenderPass.Draw<GpuBufferSlice[]>>>(ChunkSectionLayer.class);
        groups.forEach((layer, made) -> all.put(layer, new SectionRuns(made, ordered && layer.translucent())));
        return all;
    }

    @Override public int size() { return size; }

    @Override public List<RenderPass.Draw<GpuBufferSlice[]>> reversed() { return new SectionRuns(groups, !backward); }

    private static <T> T at(List<T> list, int index, boolean backward) { return list.get(backward ? list.size() - 1 - index : index); }

    @Override
    public RenderPass.Draw<GpuBufferSlice[]> get(int index) {
        int left = java.util.Objects.checkIndex(index, size);
        for (int each = 0; ; each++) {
            var group = at(groups, each, backward);
            if (left >= group.draws().size()) {
                left -= group.draws().size();
                continue;
            }
            var draw = at(group.draws(), left, backward);
            int section = draw.baseInstance();
            return new RenderPass.Draw<>(0, group.vertex(), group.index(), group.type(), draw.firstIndex(), draw.indexCount(), draw.baseVertex(),
                    (places, uploader) -> uploader.setUniform("ChunkSection", places[section]));
        }
    }

    public void draw(RenderPass pass, GpuBuffer sharedIndices, IndexType sharedType, GpuBufferSlice[] places) {
        int most = RenderSystem.getDevice().getDeviceInfo().features().multiDrawDirectSeparate() ? MOST : 1;
        int bound = -1;
        for (int each = 0; each < groups.size(); each++) {
            var group = at(groups, each, backward);
            var draws = group.draws();
            int held = 0;
            FarLand.turn(pass, group.far());
            pass.setVertexBuffer(0, group.vertex().slice());
            pass.setIndexBuffer(group.index() == null ? sharedIndices : group.index(), group.type() == null ? sharedType : group.type());
            for (int index = 0; index < draws.size(); index++) {
                var draw = at(draws, index, backward);
                boolean joins = draw.firstIndex() == 0;
                if (held > 0 && (!joins || held == most || draw.baseInstance() != bound)) {
                    send(pass, held);
                    held = 0;
                }
                if (draw.baseInstance() != bound) {
                    bound = draw.baseInstance();
                    pass.setUniform("ChunkSection", places[bound]);
                }
                if (!joins) {
                    pass.drawIndexed(draw.indexCount(), 1, draw.firstIndex(), draw.baseVertex(), 0);
                    continue;
                }
                COUNTS.put(held, draw.indexCount());
                VERTICES.put(held++, draw.baseVertex());
            }
            if (held > 0) send(pass, held);
        }
    }

    private static void send(RenderPass pass, int runs) {
        if (runs == 1) pass.drawIndexed(COUNTS.get(0), 1, 0, VERTICES.get(0), 0);
        else pass.multiDrawIndexed(FIRST, COUNTS, VERTICES, runs);
    }
}
