package honeydusk.mixin;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import java.util.Collection;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.render.SectionRuns;

@Mixin(ChunkSectionsToRender.DrawSeparate.class)
abstract class SectionRunsMixin {
    @Redirect(require = 0, method = "render", at = @At(value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/commands/RenderPass;drawMultipleIndexed(Ljava/util/Collection;Lcom/mojang/renderpearl/api/buffers/GpuBuffer;"
                    + "Lcom/mojang/renderpearl/api/pipeline/IndexType;Ljava/util/Collection;Ljava/lang/Object;)V"))
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void honeydusk$runs(RenderPass pass, Collection draws, GpuBuffer indices, IndexType type, Collection<String> uniforms, Object places) {
        if (draws instanceof SectionRuns runs) runs.draw(pass, indices, type, (GpuBufferSlice[]) places);
        else pass.drawMultipleIndexed(draws, indices, type, uniforms, places);
    }
}
