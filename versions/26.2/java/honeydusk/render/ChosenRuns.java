package honeydusk.render;

import com.mojang.blaze3d.IndexType;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import java.util.List;

// runs whose commands the graphics card has gone over, those of sections out of sight draw nothing
final class ChosenRuns extends SectionRuns {
    private final GpuBuffer commands;
    private final long from;

    ChosenRuns(List<DrawGroups.Group> groups, boolean backward, GpuBuffer commands, long from) {
        super(groups, backward);
        this.commands = commands;
        this.from = from;
    }

    // the commands lie in the order they are drawn in, whichever that is
    @Override public List<RenderPass.Draw<GpuBufferSlice[]>> reversed() { return new ChosenRuns(groups, !backward, commands, from); }

    @Override
    public void draw(RenderPass pass, GpuBuffer sharedIndices, IndexType sharedType, GpuBufferSlice[] places) {
        long command = from;
        for (int each = 0; each < groups.size(); each++) {
            var group = at(groups, each, backward);
            var draws = group.draws();
            FarLand.turn(pass, group.far());
            pass.setVertexBuffer(0, group.vertex().slice());
            pass.setIndexBuffer(group.index() == null ? sharedIndices : group.index(), group.type() == null ? sharedType : group.type());
            for (int index = 0, end; index < draws.size(); index = end) {
                int section = at(draws, index, backward).baseInstance();
                end = index + 1;
                while (end < draws.size() && at(draws, end, backward).baseInstance() == section) end++;
                long bytes = (long) (end - index) * LandCommands.BYTES;
                pass.setUniform("ChunkSection", places[section]);
                pass.drawIndexedIndirect(commands.slice(command, bytes), end - index);
                command += bytes;
            }
        }
    }
}
