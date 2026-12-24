package honeydusk.mixin;

import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.SectionSight;

@Mixin(SectionOcclusionGraph.class)
abstract class SectionSightMixin {
    @Shadow private ViewArea viewArea;

    @Inject(require = 1, method = "update", at = @At("HEAD"))
    private void honeydusk$found(CallbackInfo info) { SectionSight.take((SectionOcclusionGraph) (Object) this, viewArea); }

    @Redirect(require = 1, method = "runUpdates", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;getSectionMesh()Lnet/minecraft/client/renderer/chunk/SectionMesh;"))
    private SectionMesh honeydusk$sight(RenderSection section) { return SectionSight.of(section); }
}
