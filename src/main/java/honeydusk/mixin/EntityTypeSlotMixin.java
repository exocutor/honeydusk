package honeydusk.mixin;

import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import honeydusk.render.RendererSlot;

@Mixin(EntityType.class)
abstract class EntityTypeSlotMixin implements RendererSlot {
    @Unique private Object honeydusk$table;
    @Unique private Object honeydusk$renderer;

    @Override public Object honeydusk$renderer(Object table) { return honeydusk$table == table ? honeydusk$renderer : null; }

    @Override
    public void honeydusk$renderer(Object table, Object renderer) {
        honeydusk$renderer = renderer;
        honeydusk$table = table;
    }
}