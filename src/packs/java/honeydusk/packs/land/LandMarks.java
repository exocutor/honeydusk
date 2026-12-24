package honeydusk.packs.land;

import honeydusk.packs.iris.shaderpack.materialmap.BlockRenderType;
import honeydusk.packs.iris.shaderpack.materialmap.WorldRenderingSettings;
import honeydusk.packs.iris.vertices.ExtendedDataHelper;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.Map;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.lwjgl.system.MemoryUtil;

// knows while a section is built which block its faces come from, and writes that into the faces' free bytes
public final class LandMarks {
    private static final ThreadLocal<LandMarks> MINE = ThreadLocal.withInitial(LandMarks::new);

    private Object2IntMap<BlockState> numbers;
    private Map<Block, BlockRenderType> layers;
    private boolean building;
    private BlockState state;
    private int block, home, place;
    private ChunkSectionLayer moved;

    private LandMarks() {}

    public static LandMarks mine() { return MINE.get(); }

    public void begin() {
        var settings = WorldRenderingSettings.INSTANCE;
        numbers = settings.getBlockStateIds();
        layers = settings.getBlockTypeIds();
        building = true;
        state = null;
        moved = null;
        block = 0xFFFF;
        place = home = settings.shouldUseSeparateAo() ? LandFormat.APART : 0;
    }

    public void end() {
        building = false;
        state = null;
        moved = null;
    }

    public boolean building() { return building; }

    public void block(BlockPos pos, BlockState of) {
        if (of.isAir()) return;
        state = of;
        place = home | (pos.getX() & 15) | (pos.getY() & 15) << 4 | (pos.getZ() & 15) << 8 | Math.min(of.getLightEmission(), 15) << 12;
        liquid(false);
    }

    // a block under water is drawn twice, once as the water it stands in
    public void liquid(boolean now) {
        var shown = now ? state.getFluidState().createLegacyBlock() : state;
        block = (numbers == null ? -1 : numbers.getOrDefault(shown, -1)) & 0xFFFF
                | (now ? ExtendedDataHelper.FLUID_RENDER_TYPE : ExtendedDataHelper.BLOCK_RENDER_TYPE) << 16;
        var type = layers == null || layers.isEmpty() ? null : layers.get(shown.getBlock());
        moved = type == null ? null : switch (type) {
            case SOLID -> ChunkSectionLayer.SOLID;
            case CUTOUT, CUTOUT_MIPPED -> ChunkSectionLayer.CUTOUT;
            case TRANSLUCENT -> ChunkSectionLayer.TRANSLUCENT;
        };
    }

    // the layer the pack wants the block in
    public ChunkSectionLayer layer(ChunkSectionLayer own) { return moved == null ? own : moved; }

    public void write(long face) {
        MemoryUtil.memPutInt(face + LandFormat.BLOCK, block);
        MemoryUtil.memPutInt(face + LandFormat.PLACE, place);
    }
}
