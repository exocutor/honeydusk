package honeydusk.mixin;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(EntityRenderer.class)
public interface EntityBoxInvoker {
    @Invoker("getBoundingBoxForCulling")
    AABB honeydusk$box(Entity entity, float partialTicks);

    @Invoker("affectedByCulling")
    boolean honeydusk$culled(Entity entity);
}
