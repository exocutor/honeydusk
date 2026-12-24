package honeydusk.mixin;

import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.MeshOrder;
import honeydusk.render.SectionOrder;

// builds end and upload in any order, on several threads, and an empty one is shown without an upload
@Mixin(SectionRenderDispatcher.RenderSection.class)
abstract class SectionOrderMixin implements SectionOrder {
    @Shadow @Final public AtomicReference<SectionMesh> sectionMesh;
    @Unique private long honeydusk$shown;

    @Shadow private SectionMesh setSectionMesh(SectionMesh mesh) { return null; }

    @Override public SectionMesh honeydusk$show(SectionMesh mesh, long asked) {
        synchronized (sectionMesh) {
            if (asked < honeydusk$shown) return mesh;
            honeydusk$shown = asked;
            return setSectionMesh(mesh);
        }
    }

    // a section that moves elsewhere takes nothing that was asked for before
    @Inject(require = 1, method = "reset", at = @At("HEAD"))
    private void honeydusk$afresh(CallbackInfo info) {
        synchronized (sectionMesh) {
            honeydusk$shown = MeshOrder.ASKED.incrementAndGet();
        }
    }

    @Redirect(require = 1, method = "checkSectionMesh", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;setSectionMesh(Lnet/minecraft/client/renderer/chunk/SectionMesh;)Lnet/minecraft/client/renderer/chunk/SectionMesh;"))
    private SectionMesh honeydusk$latest(SectionRenderDispatcher.RenderSection section, SectionMesh mesh) {
        return honeydusk$show(mesh, ((MeshOrder) mesh).honeydusk$asked());
    }
}
