package honeydusk.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import java.nio.IntBuffer;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.DynamicGpuData.IndexedDraw;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender.DrawSeparateDrawGroup;
import org.lwjgl.BufferUtils;
import org.lwjgl.PointerBuffer;

// the draws of the land for a card that binds every section by itself: all runs of one section go out in a single call
public final class SectionRuns extends AbstractList<RenderPass.Draw<GpuBufferSlice[]>> {
    private static final int MOST = 64;
    // the runs joined into a call all begin at the first index
    private static final PointerBuffer FIRST = BufferUtils.createPointerBuffer(MOST);
    private static final IntBuffer COUNTS = BufferUtils.createIntBuffer(MOST), VERTICES = BufferUtils.createIntBuffer(MOST);

    private final List<IndexedDraw> draws;
    private final boolean backward, far;

    private SectionRuns(List<IndexedDraw> draws, boolean backward, boolean far) {
        this.far = far;
        this.draws = draws;
        this.backward = backward;
    }

    // what is seen through is drawn from the far end when its order counts
    static Map<ChunkSectionLayer, List<DrawSeparateDrawGroup>> perLayer(Map<ChunkSectionLayer, List<DrawGroups.Group>> groups, boolean ordered) {
        var all = new EnumMap<ChunkSectionLayer, List<DrawSeparateDrawGroup>>(ChunkSectionLayer.class);
        groups.forEach((layer, made) -> {
            boolean backward = ordered && layer.translucent();
            var lists = new ArrayList<DrawSeparateDrawGroup>(made.size());
            for (var group : backward ? made.reversed() : made) {
                lists.add(new DrawSeparateDrawGroup(group.vertex().slice(), group.index() == null ? null : group.index().slice(), group.type(),
                        new SectionRuns(group.draws(), backward, group.far())));
            }
            all.put(layer, lists);
        });
        return all;
    }

    @Override public int size() { return draws.size(); }

    private IndexedDraw at(int index) { return draws.get(backward ? draws.size() - 1 - index : index); }

    @Override
    public RenderPass.Draw<GpuBufferSlice[]> get(int index) {
        var draw = at(index);
        int section = draw.baseInstance();
        return new RenderPass.Draw<>(draw.firstIndex(), draw.indexCount(), draw.baseVertex(),
                (places, uploader) -> uploader.setUniform("ChunkSection", places[section]));
    }

    public void draw(RenderPass pass, GpuBufferSlice[] places) {
        FarLand.turn(pass, far);
        int most = RenderSystem.getDevice().getDeviceInfo().features().multiDrawDirectSeparate() ? MOST : 1;
        int held = 0, bound = -1;
        for (int index = 0; index < draws.size(); index++) {
            var draw = at(index);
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

    private static void send(RenderPass pass, int runs) {
        if (runs == 1) pass.drawIndexed(COUNTS.get(0), 1, 0, VERTICES.get(0), 0);
        else pass.multiDrawIndexed(FIRST, COUNTS, VERTICES, runs);
    }
}
