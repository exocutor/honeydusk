package honeydusk.mixin;

import honeydusk.visuals.RestingItems;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemEntityRenderState.class)
abstract class RestingItemStateMixin implements RestingItems.Rest {
    @Unique private float honeydusk$landedAge = -1.0f;

    @Override public float honeydusk$landed() { return honeydusk$landedAge; }

    @Override public void honeydusk$landed(float age) { honeydusk$landedAge = age; }
}
