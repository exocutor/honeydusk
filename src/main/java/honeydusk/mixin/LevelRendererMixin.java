package honeydusk.mixin;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.state.OptionsRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.HoneyduskOptions;
import honeydusk.render.DrawGroups;
import honeydusk.render.TerrainBatches;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @Shadow private SectionRenderDispatcher sectionRenderDispatcher;
    @Shadow @Final private ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections;
    @Shadow @Final private OptionsRenderState optionsRenderState;

    @Inject(method = "extractSectionDrawGroups", at = @At("HEAD"), cancellable = true)
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void honeydusk$extract(boolean orderedTranslucency, List<DynamicGpuData.ChunkSectionInfo> sections, Map groups,
                                 CallbackInfoReturnable<Integer> result) {
        if (!HoneyduskOptions.terrainBatching()) return;
        result.setReturnValue(TerrainBatches.extract(sectionRenderDispatcher, visibleSections,
                optionsRenderState.chunkSectionFadeInTime, orderedTranslucency, sections, groups, DrawGroups::create));
    }
}
