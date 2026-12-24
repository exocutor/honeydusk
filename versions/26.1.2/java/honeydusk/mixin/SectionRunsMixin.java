package honeydusk.mixin;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.vertex.VertexFormat;
import honeydusk.render.FarLand;
import honeydusk.render.SectionRuns;
import java.util.Collection;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ChunkSectionsToRender.class)
abstract class SectionRunsMixin {
    @Redirect(method = "renderGroup", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;drawMultipleIndexed("
            + "Ljava/util/Collection;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/vertex/VertexFormat$IndexType;Ljava/util/Collection;Ljava/lang/Object;)V"))
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void honeydusk$runs(RenderPass pass, Collection draws, GpuBuffer indices, VertexFormat.IndexType type, Collection<String> uniforms, Object places) {
        if (!(draws instanceof SectionRuns runs)) {
            pass.drawMultipleIndexed(draws, indices, type, uniforms, places);
            return;
        }
        for (var part : runs.parts()) {
            FarLand.turn(pass, part.far());
            pass.drawMultipleIndexed((Collection) part, indices, type, uniforms, places);
        }
    }
}
