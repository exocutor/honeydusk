package honeydusk.render;

import net.minecraft.core.BlockPos;

public interface BuriedBlocks {
    // whether the block stands between six solid ones, so that no side of it can be seen
    boolean honeydusk$buried(BlockPos pos);

    // the solid blocks of a row of the section from one before it to one behind it, a bit each. y and z count from the section
    int honeydusk$solid(int y, int z);
}
