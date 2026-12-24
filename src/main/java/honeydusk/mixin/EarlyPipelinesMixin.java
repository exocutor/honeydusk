package honeydusk.mixin;

import com.mojang.blaze3d.pipeline.PipelineCache;
import honeydusk.render.EarlyShaders;
import honeydusk.render.FarLand;
import honeydusk.render.LandPasses;
import honeydusk.render.LandSight;
import honeydusk.render.PipelineCopy;
import java.util.stream.Stream;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// the mod's own pipelines are compiled with the game's as it loads, none of them holds a frame up later
@Mixin(RenderPipelines.class)
abstract class EarlyPipelinesMixin {
    @Inject(require = 0, method = "staticPipelinesToPrecompile", at = @At("RETURN"), cancellable = true)
    private static void honeydusk$early(CallbackInfoReturnable<Stream<PipelineCache.Key>> result) {
        var own = EarlyShaders.own();
        var inWorld = own.stream().map(pipeline -> new PipelineCache.Key(pipeline, RenderPassLayouts.COLOR_DEPTH.subpass(0)));
        // the sky may be drawn apart, on a target without depth
        var inSky = own.stream().filter(pipeline -> pipeline.getDepthStencilState() == null)
                .map(pipeline -> new PipelineCache.Key(pipeline, RenderPassLayouts.COLOR_ONLY.subpass(0)));
        var game = result.getReturnValue().toList();
        var far = game.stream().filter(key -> PipelineCopy.land(key.pipeline())).map(key -> new PipelineCache.Key(FarLand.of(key.pipeline()), key.subpass()));
        result.setReturnValue(Stream.concat(Stream.concat(Stream.concat(game.stream(), far), LandPasses.early(LandSight.pipelines())), Stream.concat(inWorld, inSky)));
    }
}
