package honeydusk.mixin;

import com.mojang.blaze3d.IndexType;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import java.util.Collection;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.render.SectionRuns;

@Mixin(ChunkSectionsToRender.class)
abstract class SectionRunsMixin {
    @Redirect(require = 0, method = "renderGroup", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;drawMultipleIndexed("
            + "Ljava/util/Collection;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/IndexType;Ljava/util/Collection;Ljava/lang/Object;)V"))
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void honeydusk$runs(RenderPass pass, Collection draws, GpuBuffer indices, IndexType type, Collection<String> uniforms, Object places) {
        if (draws instanceof SectionRuns runs) runs.draw(pass, indices, type, (GpuBufferSlice[]) places);
        else pass.drawMultipleIndexed(draws, indices, type, uniforms, places);
    }
}
