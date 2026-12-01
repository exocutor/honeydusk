package honeydusk.mixin;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.render.ItemBounds;

@Mixin(ItemStackRenderState.class)
abstract class ItemBoundsMixin {
    @Shadow ItemDisplayContext displayContext;
    @Shadow private int activeLayerCount;
    @Shadow private AABB cachedModelBoundingBox;
    @Shadow private ItemStackRenderState.LayerRenderState[] layers;
    @Unique private Vector3fc[] honeydusk$working;

    @Inject(require = 1, method = "getModelBoundingBox", at = @At("HEAD"), cancellable = true)
    private void honeydusk$kept(CallbackInfoReturnable<AABB> info) {
        honeydusk$working = null;
        if (cachedModelBoundingBox != null) return;
        var corners = ItemBounds.corners(layers, activeLayerCount);
        if (corners == null) return;
        var box = ItemBounds.kept(corners, layers, displayContext.leftHand());
        if (box != null) {
            cachedModelBoundingBox = box;
            info.setReturnValue(box);
        } else {
            honeydusk$working = corners;
        }
    }

    @Inject(require = 1, method = "getModelBoundingBox", at = @At("RETURN"))
    private void honeydusk$keep(CallbackInfoReturnable<AABB> info) {
        if (honeydusk$working == null) return;
        ItemBounds.keep(honeydusk$working, layers, displayContext.leftHand(), info.getReturnValue());
        honeydusk$working = null;
    }
}