package honeydusk.render;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.client.renderer.chunk.VisibilitySet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.status.ChunkStatus;

// which sides of a section see each other, known from its blocks before its mesh is there:
// the walk from the camera finds all the land in sight at once, and not one ring of it after another
public final class SectionSight {
    // the blocks of a section, which keep what was found out about them
    public interface Blocks {
        SectionMesh honeydusk$sight();

        // counts the arrivals, a look at blocks that have been replaced since is worth nothing
        int honeydusk$arrived();

        void honeydusk$foreseen(SectionMesh sight, int arrival);
    }

    // stands in for the mesh on the walk, a bit for each two sides
    private record Sight(long sides) implements SectionMesh {
        @Override
        public boolean facesCanSeeEachother(Direction one, Direction other) { return (sides >>> bit(one, other) & 1L) != 0L; }
    }

    private record Asked(long node, Blocks blocks, int arrival, PalettedContainer<BlockState> states) {}

    private static final Direction[] SIDES = Direction.values();
    private static final Sight OPEN = new Sight((1L << SIDES.length * SIDES.length) - 1L), SHUT = new Sight(0L);
    private static final ConcurrentLinkedQueue<Long> FOUND = new ConcurrentLinkedQueue<>();
    private static final BlockPos.MutableBlockPos PLACE = new BlockPos.MutableBlockPos();

    private SectionSight() {}

    private static int bit(Direction one, Direction other) { return one.ordinal() + other.ordinal() * SIDES.length; }

    // the workers look at a copy, the blocks themselves can change at any time
    public static void arrived(LevelChunk chunk) {
        if (chunk == null) return;
        var asked = new ArrayList<Asked>();
        var sections = chunk.getSections();
        for (int at = 0; at < sections.length; at++) {
            var blocks = sections[at];
            int arrival = ((Blocks) blocks).honeydusk$arrived();
            if (blocks.hasOnlyAir()) continue;
            long node = SectionPos.asLong(chunk.getPos().x(), chunk.getSectionYFromSectionIndex(at), chunk.getPos().z());
            // the kinds of blocks alone tell it where none of them is solid, or all are
            var plain = !blocks.maybeHas(BlockState::isSolidRender) ? OPEN : !blocks.maybeHas(state -> !state.isSolidRender()) ? SHUT : null;
            if (plain == null) {
                asked.add(new Asked(node, (Blocks) blocks, arrival, blocks.getStates().copy()));
                continue;
            }
            ((Blocks) blocks).honeydusk$foreseen(plain, arrival);
            FOUND.add(node);
        }
        if (!asked.isEmpty()) Util.backgroundExecutor().execute(() -> find(asked));
    }

    private static void find(List<Asked> asked) {
        var place = new BlockPos.MutableBlockPos();
        for (var one : asked) {
            var graph = new VisGraph();
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) if (one.states.get(x, y, z).isSolidRender()) graph.setOpaque(place.set(x, y, z));
                }
            }
            one.blocks.honeydusk$foreseen(sight(graph.resolve()), one.arrival);
            FOUND.add(one.node);
        }
    }

    private static Sight sight(VisibilitySet seen) {
        long sides = 0L;
        for (var from : SIDES) for (var to : SIDES) if (seen.visibilityBetween(from, to)) sides |= 1L << bit(from, to);
        return new Sight(sides);
    }

    private static Blocks blocks(long node) {
        var level = Minecraft.getInstance().level;
        if (level == null) return null;
        int at = level.getSectionIndexFromSectionY(SectionPos.y(node));
        var chunk = level.getChunkSource().getChunk(SectionPos.x(node), SectionPos.z(node), ChunkStatus.FULL, false);
        return chunk == null || at < 0 || at >= chunk.getSections().length || chunk.getSection(at).hasOnlyAir() ? null : (Blocks) chunk.getSection(at);
    }

    // a section the walk has stopped at already is walked on from
    public static void take(SectionOcclusionGraph graph, ViewArea area) {
        for (Long node; (node = FOUND.poll()) != null; ) {
            if (area == null) continue;
            var section = area.getRenderSectionAt(PLACE.set(SectionPos.x(node) << 4, SectionPos.y(node) << 4, SectionPos.z(node) << 4));
            if (section != null && section.getSectionNode() == node && section.getSectionMesh() == CompiledSectionMesh.UNCOMPILED) graph.schedulePropagationFrom(section);
        }
    }

    // what the walk goes by, until a section is built its blocks answer for it
    public static SectionMesh of(RenderSection section) {
        var mesh = section.getSectionMesh();
        if (mesh != CompiledSectionMesh.UNCOMPILED) return mesh;
        var blocks = blocks(section.getSectionNode());
        var sight = blocks == null ? null : blocks.honeydusk$sight();
        return sight == null ? mesh : sight;
    }
}
