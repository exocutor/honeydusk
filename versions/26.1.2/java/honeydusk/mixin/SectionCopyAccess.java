package honeydusk.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "net.minecraft.client.renderer.chunk.SectionCopy")
public interface SectionCopyAccess {
    @Invoker("getBlockState") BlockState honeydusk$state(BlockPos pos);
}
