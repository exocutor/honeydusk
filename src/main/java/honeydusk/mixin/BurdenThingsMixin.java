package honeydusk.mixin;

import honeydusk.burden.Bearer;
import honeydusk.burden.Thing;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin({Entity.class, BlockEntity.class, EntityRenderState.class, BlockEntityRenderState.class})
abstract class BurdenThingsMixin implements Bearer {
    @Unique private Thing honeydusk$thing;

    @Override public Thing honeydusk$thing() { return honeydusk$thing; }

    @Override public void honeydusk$thing(Thing thing) { honeydusk$thing = thing; }
}
