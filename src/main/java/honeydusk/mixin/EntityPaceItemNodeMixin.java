package honeydusk.mixin;

import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import honeydusk.render.EntityPace;

@Mixin(ItemFeatureRenderer.Submit.class)
abstract class EntityPaceItemNodeMixin implements EntityPace.Paced {
    @Unique private EntityPace.Share honeydusk$share;

    @Override public EntityPace.Share honeydusk$share() { return honeydusk$share; }

    @Override public void honeydusk$share(EntityPace.Share share) { honeydusk$share = share; }
}