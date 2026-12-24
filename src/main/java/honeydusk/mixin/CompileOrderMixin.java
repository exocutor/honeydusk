package honeydusk.mixin;

import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.render.MeshOrder;
import honeydusk.render.SectionOrder;

@Mixin(targets = "net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection$CompileTask")
abstract class CompileOrderMixin {
    @Unique private final long honeydusk$asked = MeshOrder.ASKED.incrementAndGet();

    @Redirect(require = 1, method = "doTask", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;setSectionMesh(Lnet/minecraft/client/renderer/chunk/SectionMesh;)Lnet/minecraft/client/renderer/chunk/SectionMesh;"))
    private SectionMesh honeydusk$empty(SectionRenderDispatcher.RenderSection section, SectionMesh mesh) {
        return ((SectionOrder) section).honeydusk$show(mesh, honeydusk$asked);
    }

    @ModifyArg(require = 1, method = "doTask", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;addSectionBuffersToUberBuffer(Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;Lnet/minecraft/client/renderer/chunk/CompiledSectionMesh;Ljava/nio/ByteBuffer;Ljava/nio/ByteBuffer;)Z"), index = 1)
    private CompiledSectionMesh honeydusk$signed(CompiledSectionMesh mesh) {
        ((MeshOrder) mesh).honeydusk$asked(honeydusk$asked);
        return mesh;
    }
}
