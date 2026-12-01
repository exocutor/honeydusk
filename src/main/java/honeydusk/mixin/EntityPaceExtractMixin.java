package honeydusk.mixin;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.render.EntityPace;

@Mixin(LevelExtractor.class)
abstract class EntityPaceExtractMixin {
    @Shadow
    private EntityRenderState extractEntity(Entity entity, float partialTicks) { throw new AssertionError(); }

    @Redirect(require = 1, method = "extractVisibleEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;isEntityVisible(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDDFJ)Z"))
    private boolean honeydusk$posedAnew(LevelExtractor extractor, Entity entity, Frustum frustum, double x, double y, double z, float partialTicks, long fade) {
        return extractor.isEntityVisible(entity, frustum, x, y, z, partialTicks, fade) && !EntityPace.keeps(entity, x, y, z);
    }

    @Redirect(require = 1, method = "extractVisibleEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extractEntity(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"))
    private EntityRenderState honeydusk$posed(LevelExtractor extractor, Entity entity, float partialTicks) {
        EntityRenderState state = extractEntity(entity, partialTicks);
        EntityPace.posed(entity, state);
        return state;
    }
}
