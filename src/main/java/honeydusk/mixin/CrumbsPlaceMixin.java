package honeydusk.mixin;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.visuals.Crumbs;

@Mixin(BlockItem.class)
abstract class CrumbsPlaceMixin {
    @Inject(require = 0, method = "place", at = @At("RETURN"))
    private void honeydusk$placed(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> result) {
        if (result.getReturnValue().consumesAction()) Crumbs.placed(context.getLevel(), context.getClickedPos(), context.getClickedFace());
    }
}
