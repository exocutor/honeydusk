package honeydusk.mixin;

import java.util.function.Supplier;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import honeydusk.render.ItemBounds;

@Mixin(ItemStackRenderState.LayerRenderState.class)
abstract class ItemLayerMixin implements ItemBounds.Layer {
    @Shadow private Supplier<Vector3fc[]> extents;
    @Shadow private ItemTransform itemTransform;
    @Shadow @Final private Matrix4f localTransform;

    @Override public Supplier<Vector3fc[]> honeydusk$extents() { return extents; }

    @Override public Object honeydusk$transform() { return itemTransform; }

    @Override public Matrix4fc honeydusk$local() { return localTransform; }
}