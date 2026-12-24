package honeydusk.packs.land;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import honeydusk.packs.iris.mixin.land.BufferBuilderAccessor;
import honeydusk.packs.iris.shaderpack.materialmap.BlockRenderType;
import honeydusk.packs.iris.shaderpack.materialmap.WorldRenderingSettings;
import honeydusk.packs.iris.vertices.BufferBuilderPolygonView;
import honeydusk.packs.iris.vertices.ExtendedDataHelper;
import honeydusk.packs.iris.vertices.ImmediateState;
import honeydusk.packs.iris.vertices.IrisVertexFormats;
import honeydusk.packs.iris.vertices.NormI8;
import honeydusk.packs.iris.vertices.NormalHelper;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.Arrays;
import java.util.Map;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

// remembers while a section is built which block each run of faces comes from, and writes it into the finished corners
public final class LandMarks {
    private static final ThreadLocal<LandMarks> MINE = ThreadLocal.withInitial(LandMarks::new);
    private static final int LAYERS = ChunkSectionLayer.values().length;
    private static final int NORMAL = offset("Normal"), ENTITY = offset(IrisVertexFormats.ENTITY_ATTRIBUTE);
    private static final int MIDDLE = offset(IrisVertexFormats.MID_TEXTURE_ATTRIBUTE), TANGENT = offset(IrisVertexFormats.TANGENT_ATTRIBUTE);
    private static final int BLOCK_MIDDLE = offset(IrisVertexFormats.MID_BLOCK_ATTRIBUTE), TEXTURE = offset("UV0");
    // a block's place in its section and its light in the low bits, above them what it is
    private static final int LIQUID = 1 << 16;

    // for each layer: the first corner of a run, what it is, and its block's number in the pack
    private final int[][] starts = new int[LAYERS][], marks = new int[LAYERS][], ids = new int[LAYERS][];
    private final int[] runs = new int[LAYERS];
    private final long[] corners = new long[4];
    private final BufferBuilderPolygonView face = new BufferBuilderPolygonView();
    private final Vector3f normal = new Vector3f();
    private Object2IntMap<BlockState> numbers;
    private Map<Block, BlockRenderType> layers;
    private boolean building, hadSkipped, liquid;
    private BlockState state;
    private int place, mark, id;
    private ChunkSectionLayer moved;

    private LandMarks() {
        for (int layer = 0; layer < LAYERS; layer++) {
            starts[layer] = new int[256];
            marks[layer] = new int[256];
            ids[layer] = new int[256];
        }
    }

    private static int offset(String name) { return IrisVertexFormats.getOffset(IrisVertexFormats.TERRAIN, name); }

    public static LandMarks mine() { return MINE.get(); }

    public void begin() {
        Arrays.fill(runs, 0);
        if (!building) hadSkipped = ImmediateState.skipExtension.get();
        numbers = WorldRenderingSettings.INSTANCE.getBlockStateIds();
        layers = WorldRenderingSettings.INSTANCE.getBlockTypeIds();
        building = true;
        liquid = false;
        state = null;
        moved = null;
        ImmediateState.skipExtension.set(true);
    }

    public void end() {
        building = false;
        state = null;
        ImmediateState.skipExtension.set(hadSkipped);
    }

    public boolean building() { return building; }

    public void block(BlockPos pos, BlockState of) {
        if (of.isAir()) return;
        state = of;
        place = (pos.getX() & 15) | (pos.getY() & 15) << 4 | (pos.getZ() & 15) << 8;
        liquid(false);
    }

    // a block under water is drawn twice, once as the water it stands in
    public void liquid(boolean now) {
        liquid = now;
        var shown = now ? state.getFluidState().createLegacyBlock() : state;
        mark = place | Math.min(state.getLightEmission(), 15) << 12 | (now ? LIQUID : 0);
        id = numbers == null ? -1 : numbers.getOrDefault(shown, -1);
        var type = layers == null || layers.isEmpty() ? null : layers.get(shown.getBlock());
        moved = type == null ? null : switch (type) {
            case SOLID -> ChunkSectionLayer.SOLID;
            case CUTOUT, CUTOUT_MIPPED -> ChunkSectionLayer.CUTOUT;
            case TRANSLUCENT -> ChunkSectionLayer.TRANSLUCENT;
        };
    }

    // the layer the pack wants the block in
    public ChunkSectionLayer layer(ChunkSectionLayer own) { return moved == null || !building ? own : moved; }

    // the next corner of this layer belongs to the block at hand
    public void faces(ChunkSectionLayer of, BufferBuilder builder) {
        if (!building || state == null) return;
        int layer = of.ordinal(), run = runs[layer];
        if (run > 0 && marks[layer][run - 1] == mark && ids[layer][run - 1] == id) return;
        if (run == starts[layer].length) {
            starts[layer] = Arrays.copyOf(starts[layer], run * 2);
            marks[layer] = Arrays.copyOf(marks[layer], run * 2);
            ids[layer] = Arrays.copyOf(ids[layer], run * 2);
        }
        starts[layer][run] = ((BufferBuilderAccessor) builder).packs$corners();
        marks[layer][run] = mark;
        ids[layer][run] = id;
        runs[layer] = run + 1;
    }

    public void write(Map<ChunkSectionLayer, MeshData> meshes) {
        for (var entry : meshes.entrySet()) {
            var mesh = entry.getValue();
            if (mesh.drawState().format() == IrisVertexFormats.TERRAIN) write(entry.getKey().ordinal(), mesh);
        }
    }

    private void write(int layer, MeshData mesh) {
        int stride = IrisVertexFormats.TERRAIN.getVertexSize(), count = mesh.drawState().vertexCount();
        long base = MemoryUtil.memAddress(mesh.vertexBuffer());
        int run = -1, next = runs[layer] > 0 ? starts[layer][0] : Integer.MAX_VALUE;
        int entity = 0xFFFF, x = 0, y = 0, z = 0, light = 0;
        for (int each = 0; each < 4; each++) corners[each] = (long) each * stride;
        for (int corner = 0; corner + 3 < count; corner += 4) {
            while (corner >= next) {
                run++;
                next = run + 1 < runs[layer] ? starts[layer][run + 1] : Integer.MAX_VALUE;
                int what = marks[layer][run];
                x = what & 15;
                y = what >> 4 & 15;
                z = what >> 8 & 15;
                light = what >> 12 & 15;
                entity = ids[layer][run] & 0xFFFF
                        | ((what & LIQUID) != 0 ? ExtendedDataHelper.FLUID_RENDER_TYPE : ExtendedDataHelper.BLOCK_RENDER_TYPE) << 16;
            }
            long at = base + (long) corner * stride;
            face.setup(at, corners, 0, TEXTURE);
            NormalHelper.computeFaceNormal(normal, face);
            int packed = NormI8.pack(normal), tangent = NormalHelper.computeTangent(normal.x, normal.y, normal.z, face);
            float u = (face.u(0) + face.u(1) + face.u(2) + face.u(3)) * 0.25f, v = (face.v(0) + face.v(1) + face.v(2) + face.v(3)) * 0.25f;
            for (int each = 0; each < 4; each++, at += stride) {
                MemoryUtil.memPutInt(at + NORMAL, packed);
                MemoryUtil.memPutInt(at + ENTITY, entity);
                MemoryUtil.memPutFloat(at + MIDDLE, u);
                MemoryUtil.memPutFloat(at + MIDDLE + 4L, v);
                MemoryUtil.memPutInt(at + TANGENT, tangent);
                MemoryUtil.memPutInt(at + BLOCK_MIDDLE, ExtendedDataHelper.computeMidBlock(face.x(each), face.y(each), face.z(each), x, y, z) | light << 24);
            }
        }
    }
}
