package honeydusk.mixin;

import honeydusk.render.EntityPace;
import net.minecraft.client.renderer.feature.BlockModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BlockModelFeatureRenderer.Submit.class)
abstract class EntityPaceBlockModelNodeMixin implements EntityPace.Paced {
    @Unique private EntityPace.Share honeydusk$share;

    @Override public EntityPace.Share honeydusk$share() { return honeydusk$share; }

    @Override public void honeydusk$share(EntityPace.Share share) { honeydusk$share = share; }
}
