package honeydusk.render;

import net.minecraft.core.BlockPos;

public interface BuriedBlocks {
    // whether the block stands between six solid ones, so that no side of it can be seen
    boolean honeydusk$buried(BlockPos pos);
}
