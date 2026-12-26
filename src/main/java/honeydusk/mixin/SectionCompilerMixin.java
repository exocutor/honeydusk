package honeydusk.mixin;

import com.mojang.blaze3d.vertex.VertexSorting;
import java.util.List;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.Platform;
import honeydusk.render.FarLeaves;
import honeydusk.render.Slabs;
import honeydusk.render.TranslucentFaces;
import honeydusk.shader.PlantSway;
import honeydusk.shader.WindMarks;

@Mixin(SectionCompiler.class)
abstract class SectionCompilerMixin {
    private static final String COMPILE = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;"
            + "Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;";
    private static final String RESULTS = ")Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";

    @Inject(method = COMPILE + RESULTS, at = @At("RETURN"))
    private void honeydusk$colour(SectionPos section, RenderSectionRegion region, VertexSorting sorting,
                                SectionBufferBuilderPack buffers, CallbackInfoReturnable<SectionCompiler.Results> results) {
        // on NeoForge this form only passes the work on to the one below
        if (!Platform.NEOFORGE) honeydusk$finish(section, region, results.getReturnValue());
    }

    @Inject(method = COMPILE + "Ljava/util/List;" + RESULTS, at = @At("RETURN"), require = 0)
    private void honeydusk$colourWithAdditions(SectionPos section, RenderSectionRegion region, VertexSorting sorting,
                                             SectionBufferBuilderPack buffers, List<?> additions,
                                             CallbackInfoReturnable<SectionCompiler.Results> results) {
        honeydusk$finish(section, region, results.getReturnValue());
    }

    @Unique
    private static void honeydusk$finish(SectionPos section, RenderSectionRegion region, SectionCompiler.Results results) {
        PlantSway.mark(section, region, results);
        WindMarks.mark(section, region, results);
        FarLeaves.mark(section, region, results);
        TranslucentFaces.mark(section, results);
        ((Slabs.Access) (Object) results).honeydusk$slabs(Slabs.of(region));
    }
}