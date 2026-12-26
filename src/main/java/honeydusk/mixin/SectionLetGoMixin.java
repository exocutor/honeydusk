package honeydusk.mixin;

import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// a section without a mesh of its own has nothing in the land's buffers to look for
@Mixin(SectionRenderDispatcher.RenderSection.class)
abstract class SectionLetGoMixin {
    @Inject(require = 1, method = "releaseSectionMesh", at = @At("HEAD"), cancellable = true)
    private void honeydusk$bare(SectionMesh mesh, CallbackInfo info) {
        if (mesh == CompiledSectionMesh.UNCOMPILED || mesh == CompiledSectionMesh.EMPTY) info.cancel();
    }
}
