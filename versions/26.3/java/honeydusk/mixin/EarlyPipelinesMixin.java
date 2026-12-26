package honeydusk.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import honeydusk.render.EarlyShaders;
import honeydusk.render.FarLand;
import honeydusk.render.Herds;
import honeydusk.render.LandSight;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// the mod's own pipelines are compiled with the game's as it loads, none of them holds a frame up later
@Mixin(RenderPipelines.class)
abstract class EarlyPipelinesMixin {
    @Inject(require = 0, method = "optionalPipelines", at = @At("RETURN"), cancellable = true)
    private static void honeydusk$early(CallbackInfoReturnable<List<RenderPipeline>> result) {
        var all = new ArrayList<>(result.getReturnValue());
        for (var own : EarlyShaders.own()) if (!all.contains(own)) all.add(own);
        all.addAll(LandSight.pipelines());
        for (var layer : ChunkSectionLayer.values()) {
            all.add(FarLand.of(layer.pipeline(false)));
            all.add(FarLand.of(layer.pipeline(true)));
        }
        all.addAll(Herds.early(RenderPipelines.requiredPipelines()));
        result.setReturnValue(all);
    }
}
