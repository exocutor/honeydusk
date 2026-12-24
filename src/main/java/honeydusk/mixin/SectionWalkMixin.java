package honeydusk.mixin;

import honeydusk.render.SkySight;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SectionOcclusionGraph.class)
abstract class SectionWalkMixin implements SkySight.Walk {
    @Shadow @Final private AtomicReference<?> currentGraph;
    @Shadow private ViewArea viewArea;

    @Override
    public ObjectArrayList<RenderSection> honeydusk$reached() {
        return currentGraph.get() instanceof SkySight.Walk state ? state.honeydusk$reached() : null;
    }

    @Inject(method = "addSectionsInFrustum", at = @At("HEAD"))
    private void honeydusk$listed(Frustum frustum, List<RenderSection> visible, List<RenderSection> nearby, CallbackInfo info) {
        if (viewArea != null) SkySight.listed(this, frustum, viewArea.getViewDistance());
    }
}
