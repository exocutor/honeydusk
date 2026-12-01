package honeydusk.render;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import honeydusk.HoneyduskOptions;

public final class LeafCulling {
    private static final ThreadLocal<BlockPos.MutableBlockPos> BEHIND = ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);

    private LeafCulling() {}

    public static boolean hidden(BlockAndTintGetter level, BlockState state, Direction face, BlockPos neighbor) {
        if (!HoneyduskOptions.leafCulling() || !(level instanceof RenderSectionRegion)
                || !(state.getBlock() instanceof LeavesBlock) || !state.getFluidState().isEmpty()) return false;
        if (!sameDryLeaves(state, level.getBlockState(neighbor))) return false;
        var behind = BEHIND.get().setWithOffset(neighbor, face);
        return sameDryLeaves(state, level.getBlockState(behind));
    }

    private static boolean sameDryLeaves(BlockState current, BlockState other) {
        return current.getBlock() == other.getBlock() && other.getFluidState().isEmpty();
    }
}
