package honeydusk.mixin;

import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import honeydusk.render.MeshOrder;
import honeydusk.render.SectionOrder;

@Mixin(targets = "net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection$CompileTask")
abstract class CompileOrderMixin {
    @Shadow @Final @Mutable private RenderSectionRegion region;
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

    // a section keeps the last task it had, the blocks around it are not needed once it is built
    @Inject(require = 1, method = "doTask", at = @At("RETURN"))
    private void honeydusk$built(CallbackInfoReturnable<Object> result) { region = null; }
}
