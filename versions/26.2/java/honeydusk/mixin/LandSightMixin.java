package honeydusk.mixin;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.render.DrawGroups;
import honeydusk.render.LandDraws;
import honeydusk.render.LandSight;

@Mixin(LevelRenderer.class)
abstract class LandSightMixin {
    @Shadow @Final private ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections;
    @Shadow private SectionRenderDispatcher sectionRenderDispatcher;

    @Inject(method = "prepareChunkRenders", at = @At("HEAD"))
    private void honeydusk$part(Matrix4fc modelView, CallbackInfoReturnable<ChunkSectionsToRender> result) {
        if (sectionRenderDispatcher != null && LandSight.on()) {
            DrawGroups.make(LandDraws.prepare(modelView, sectionRenderDispatcher, visibleSections, Minecraft.getInstance().getTextureManager()));
        }
    }
}
