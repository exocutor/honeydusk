package honeydusk.mixin;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.state.OptionsRenderState;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.HoneyduskOptions;
import honeydusk.packs.PackState;
import honeydusk.render.DrawGroups;
import honeydusk.render.SunCast;
import honeydusk.render.TerrainBatches;
import honeydusk.visuals.SunShadows;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @Shadow private SectionRenderDispatcher sectionRenderDispatcher;
    @Shadow @Final private ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections;
    @Shadow @Final private OptionsRenderState optionsRenderState;

    @Inject(method = "extractSectionDrawGroups", at = @At("HEAD"), cancellable = true)
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void honeydusk$extract(boolean orderedTranslucency, List<DynamicGpuData.ChunkSectionInfo> sections, Map groups,
                                 CallbackInfoReturnable<Integer> result) {
        if (!honeydusk$gathers()) return;
        DrawGroups.way(false);
        result.setReturnValue(honeydusk$gather(orderedTranslucency, sections, groups, DrawGroups::create));
    }

    // on a card that draws the sections one by one
    @Inject(method = "prepareChunkRenders", at = @At("HEAD"), cancellable = true)
    private void honeydusk$separate(Matrix4fc modelView, boolean orderedTranslucency, CallbackInfoReturnable<ChunkSectionsToRender> result) {
        if (!honeydusk$gathers()) return;
        DrawGroups.way(true);
        result.setReturnValue(DrawGroups.separate(modelView, orderedTranslucency,
                (sections, groups) -> honeydusk$gather(orderedTranslucency, sections, groups, DrawGroups.Group::new)));
    }

    // the shadow map of a shader pack has a list of its own
    @Unique private static boolean honeydusk$gathers() { return !PackState.casting && (SunCast.casting() || HoneyduskOptions.terrainBatching()); }

    @Unique
    private <G> int honeydusk$gather(boolean orderedTranslucency, List<DynamicGpuData.ChunkSectionInfo> sections, Map<ChunkSectionLayer, List<G>> groups,
                                     TerrainBatches.GroupFactory<G> factory) {
        if (SunCast.casting()) return TerrainBatches.casters(sectionRenderDispatcher, SunShadows.casting(), SunShadows.light(0), SunShadows.light(1),
                SunShadows.light(2), sections, groups, factory);
        return TerrainBatches.extract(sectionRenderDispatcher, visibleSections, optionsRenderState.chunkSectionFadeInTime, orderedTranslucency,
                sections, groups, factory);
    }
}
