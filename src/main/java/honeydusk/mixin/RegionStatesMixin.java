package honeydusk.mixin;

import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCopy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.render.BuriedBlocks;

// the blocks of the section being built and a rim of two around it, each looked up once
@Mixin(RenderSectionRegion.class)
abstract class RegionStatesMixin implements BuriedBlocks {
    @Unique private static final int honeydusk$RIM = 2, honeydusk$WIDE = 16 + 2 * honeydusk$RIM;
    @Shadow @Final private int minSectionX;
    @Shadow @Final private int minSectionY;
    @Shadow @Final private int minSectionZ;
    @Unique private static final Direction[] honeydusk$SIDES = Direction.values();
    @Unique private BlockState[] honeydusk$states;
    @Unique private final BlockPos.MutableBlockPos honeydusk$beside = new BlockPos.MutableBlockPos();

    @Shadow public abstract BlockState getBlockState(BlockPos pos);

    @Unique
    private int honeydusk$slot(BlockPos pos) {
        int x = pos.getX() - (minSectionX + 1 << 4) + honeydusk$RIM, y = pos.getY() - (minSectionY + 1 << 4) + honeydusk$RIM;
        int z = pos.getZ() - (minSectionZ + 1 << 4) + honeydusk$RIM;
        if (x < 0 || y < 0 || z < 0 || x >= honeydusk$WIDE || y >= honeydusk$WIDE || z >= honeydusk$WIDE) return -1;
        return (y * honeydusk$WIDE + z) * honeydusk$WIDE + x;
    }

    @Redirect(require = 1, method = {"getBlockState", "getFluidState"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/SectionCopy;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState honeydusk$once(SectionCopy section, BlockPos pos) {
        int slot = honeydusk$slot(pos);
        if (slot < 0) return section.getBlockState(pos);
        var states = honeydusk$states;
        if (states == null) states = honeydusk$states = new BlockState[honeydusk$WIDE * honeydusk$WIDE * honeydusk$WIDE];
        var state = states[slot];
        if (state == null) state = states[slot] = section.getBlockState(pos);
        return state;
    }

    @Override
    public boolean honeydusk$buried(BlockPos pos) {
        for (var side : honeydusk$SIDES) if (!getBlockState(honeydusk$beside.setWithOffset(pos, side)).isSolidRender()) return false;
        return true;
    }

    @Override
    public int honeydusk$solid(int y, int z) {
        int cornerX = minSectionX + 1 << 4, row = 0;
        honeydusk$beside.set(cornerX, (minSectionY + 1 << 4) + y, (minSectionZ + 1 << 4) + z);
        for (int x = -1; x <= 16; x++) if (getBlockState(honeydusk$beside.setX(cornerX + x)).isSolidRender()) row |= 1 << x + 1;
        return row;
    }
}
