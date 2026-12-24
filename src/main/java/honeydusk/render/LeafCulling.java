package honeydusk.render;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import honeydusk.HoneyduskOptions;

public final class LeafCulling {
    private static final ThreadLocal<BlockPos.MutableBlockPos> BEHIND = ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);

    private LeafCulling() {}

    // the block beside a face, or a solid one where the face is buried two leaves deep
    public static BlockState beside(BlockAndTintGetter level, BlockState state, Direction face, BlockPos neighbor) {
        var beside = level.getBlockState(neighbor);
        return hidden(level, state, beside, face, neighbor) ? Blocks.BEDROCK.defaultBlockState() : beside;
    }

    private static boolean hidden(BlockAndTintGetter level, BlockState state, BlockState beside, Direction face, BlockPos neighbor) {
        if (!(state.getBlock() instanceof LeavesBlock) || !HoneyduskOptions.leafCulling() || !(level instanceof RenderSectionRegion)
                || !state.getFluidState().isEmpty() || !sameDryLeaves(state, beside)) return false;
        var behind = BEHIND.get().setWithOffset(neighbor, face);
        return sameDryLeaves(state, level.getBlockState(behind));
    }

    private static boolean sameDryLeaves(BlockState current, BlockState other) {
        return current.getBlock() == other.getBlock() && other.getFluidState().isEmpty();
    }
}
