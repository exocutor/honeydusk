package honeydusk.mixin;

import com.mojang.blaze3d.vertex.VertexSorting;
import java.util.List;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.light.LampTints;

@Mixin(SectionCompiler.class)
abstract class LampSectionMixin {
    private static final String COMPILE = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;"
            + "Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;";
    private static final String RESULTS = ")Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";

    @Inject(require = 1, method = COMPILE + RESULTS, at = @At("HEAD"))
    private void honeydusk$begin(SectionPos section, RenderSectionRegion region, VertexSorting sorting, SectionBufferBuilderPack buffers,
                               CallbackInfoReturnable<SectionCompiler.Results> results) {
        LampTints.begin(section);
    }

    @Inject(require = 1, method = COMPILE + RESULTS, at = @At("RETURN"))
    private void honeydusk$end(SectionPos section, RenderSectionRegion region, VertexSorting sorting, SectionBufferBuilderPack buffers,
                             CallbackInfoReturnable<SectionCompiler.Results> results) {
        LampTints.end();
    }

    @Inject(require = 0, method = COMPILE + "Ljava/util/List;" + RESULTS, at = @At("HEAD"))
    private void honeydusk$beginWithAdditions(SectionPos section, RenderSectionRegion region, VertexSorting sorting, SectionBufferBuilderPack buffers,
                                            List<?> additions, CallbackInfoReturnable<SectionCompiler.Results> results) {
        LampTints.begin(section);
    }
}