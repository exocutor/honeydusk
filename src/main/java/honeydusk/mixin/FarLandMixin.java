package honeydusk.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import honeydusk.render.FarLand;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ChunkSectionsToRender.DrawIndirect.class)
abstract class FarLandMixin {
    @Redirect(method = "render", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender$GpuMultiDrawIndexedIndirect;drawCount()I"))
    private int honeydusk$turn(ChunkSectionsToRender.GpuMultiDrawIndexedIndirect group, ChunkSectionLayer layer, RenderPass pass) {
        FarLand.turn(pass, FarLand.far(group.vertexBuffer()));
        return group.drawCount();
    }
}
