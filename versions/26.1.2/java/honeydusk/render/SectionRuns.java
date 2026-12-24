package honeydusk.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;

// the draws of the land, made as they are asked for: a run of the section drawn right before it finds its place bound already
public final class SectionRuns extends AbstractList<RenderPass.Draw<GpuBufferSlice[]>> {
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

    // the same draws in stretches of near and of far land
    public List<SectionRuns> parts() {
        var parts = new ArrayList<SectionRuns>();
        for (int from = 0, at = 1; at <= groups.size(); at++) {
            if (at < groups.size() && groups.get(at).far() == groups.get(from).far()) continue;
            parts.add(new SectionRuns(groups.subList(from, at), backward));
            from = at;
        }
        return backward ? parts.reversed() : parts;
    }

    public boolean far() { return groups.getFirst().far(); }

    @Override public int size() { return size; }

    @Override public List<RenderPass.Draw<GpuBufferSlice[]>> reversed() { return new SectionRuns(groups, !backward); }

    private static <T> T at(List<T> list, int index, boolean backward) { return list.get(backward ? list.size() - 1 - index : index); }

    @Override
    public RenderPass.Draw<GpuBufferSlice[]> get(int index) {
        int left = java.util.Objects.checkIndex(index, size);
        for (int each = 0; ; each++) {
            var group = at(groups, each, backward);
            var draws = group.draws();
            if (left >= draws.size()) {
                left -= draws.size();
                continue;
            }
            var draw = at(draws, left, backward);
            int section = draw.baseInstance();
            boolean bound = left > 0 && at(draws, left - 1, backward).baseInstance() == section;
            return new RenderPass.Draw<>(0, group.vertex(), group.index(), group.type(), draw.firstIndex(), draw.indexCount(), draw.baseVertex(),
                    bound ? null : (places, uploader) -> uploader.upload("ChunkSection", places[section]));
        }
    }
}
