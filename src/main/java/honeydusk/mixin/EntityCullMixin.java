package honeydusk.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.OutOfSight;
import honeydusk.render.SeenSections;
import honeydusk.render.TerrainBatches;

@Mixin(LevelExtractor.class)
abstract class EntityCullMixin {
    @Shadow @Final private LevelRenderer levelRenderer;

    @Inject(require = 1, method = "applyFrustum", at = @At("TAIL"))
    private void honeydusk$listed(Frustum frustum, CallbackInfo info) {
        SeenSections.listed(levelRenderer.visibleSections());
    }

    @Redirect(require = 1, method = "isEntityVisible", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;shouldRender(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDDF)Z"))
    private boolean honeydusk$inSight(EntityRenderDispatcher dispatcher, Entity entity, Frustum frustum, double x, double y, double z, float partialTicks) {
        // the few section lookups come first, so a creature hidden in the ground skips the frustum and its culling box
        return !SeenSections.hides(entity) && dispatcher.shouldRender(entity, frustum, x, y, z, partialTicks) && !OutOfSight.hides(entity);
    }

    @Redirect(require = 1, method = "extractVisibleBlockEntities*", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;visibleSections()Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"))
    private it.unimi.dsi.fastutil.objects.ObjectArrayList<net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection> honeydusk$holders(LevelRenderer renderer) {
        return TerrainBatches.withBlockEntities(renderer.visibleSections());
    }
}