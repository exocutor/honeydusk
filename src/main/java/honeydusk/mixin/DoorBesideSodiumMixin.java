package honeydusk.mixin;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.visuals.Doors;

// Sodium builds the land from its own view of the world, a door that is swinging is left out of it
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice", remap = false)
abstract class DoorBesideSodiumMixin {
    @Inject(method = "getBlockState(III)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("RETURN"), cancellable = true, require = 0)
    private void honeydusk$swinging(int x, int y, int z, CallbackInfoReturnable<BlockState> state) {
        if (Doors.hides(x, y, z, state.getReturnValue())) state.setReturnValue(Blocks.AIR.defaultBlockState());
    }
}
