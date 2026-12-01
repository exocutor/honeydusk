package honeydusk.mixin;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.HoneyduskOptions;
import honeydusk.render.DrawGroups;
import honeydusk.render.SectionCulling;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @Shadow @Final private ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections;
    @Shadow private SectionRenderDispatcher sectionRenderDispatcher;

    @Inject(method = "prepareChunkRenders", at = @At("HEAD"), cancellable = true)
    private void honeydusk$batches(Matrix4fc modelView, CallbackInfoReturnable<ChunkSectionsToRender> result) {
        if (!HoneyduskOptions.terrainBatching() || sectionRenderDispatcher == null) return;
        result.setReturnValue(DrawGroups.sections(sectionRenderDispatcher, visibleSections, modelView, net.minecraft.client.Minecraft.getInstance().getTextureManager()));
    }

    // with the batches switched off the game builds its own list, from the sections that are not hidden
    @ModifyVariable(method = "prepareChunkRenders", ordinal = 0, at = @At(value = "INVOKE_ASSIGN",
            target = "Lit/unimi/dsi/fastutil/objects/ObjectArrayList;listIterator(I)Lit/unimi/dsi/fastutil/objects/ObjectListIterator;"))
    private ObjectListIterator<SectionRenderDispatcher.RenderSection> honeydusk$shown(ObjectListIterator<SectionRenderDispatcher.RenderSection> all) {
        return SectionCulling.shown(visibleSections);
    }
}
