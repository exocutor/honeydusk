package honeydusk.mixin;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.EntityPace;
import honeydusk.render.OutOfSight;
import honeydusk.render.SeenSections;
import honeydusk.render.TerrainBatches;

@Mixin(LevelRenderer.class)
abstract class EntityCullMixin {
    @Shadow @Final private ObjectArrayList<RenderSection> visibleSections;

    @Shadow
    public boolean isSectionCompiledAndVisible(BlockPos pos) { throw new AssertionError(); }

    @Inject(require = 1, method = "applyFrustum", at = @At("TAIL"))
    private void honeydusk$listed(Frustum frustum, CallbackInfo info) {
        SeenSections.listed(visibleSections);
    }

    @Redirect(require = 1, method = "extractVisibleEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;shouldRender(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDD)Z"))
    private boolean honeydusk$inSight(EntityRenderDispatcher dispatcher, Entity entity, Frustum frustum, double x, double y, double z) {
        if (SeenSections.hides(entity) || !dispatcher.shouldRender(entity, frustum, x, y, z) || OutOfSight.hides(entity)) return false;
        var player = Minecraft.getInstance().player;
        if (player != null && entity.hasIndirectPassenger(player)) return true;
        // a creature the game is about to leave out anyway keeps no pose
        var at = entity.blockPosition();
        if (!entity.level().isOutsideBuildHeight(at.getY()) && !isSectionCompiledAndVisible(at)) return true;
        return !EntityPace.keeps(entity, x, y, z);
    }

    @Redirect(require = 1, method = "extractVisibleBlockEntities*", at = @At(value = "INVOKE",
            target = "Lit/unimi/dsi/fastutil/objects/ObjectArrayList;iterator()Lit/unimi/dsi/fastutil/objects/ObjectListIterator;"))
    private ObjectListIterator<RenderSection> honeydusk$holders(ObjectArrayList<RenderSection> visible) {
        return TerrainBatches.withBlockEntities(visible).iterator();
    }
}
