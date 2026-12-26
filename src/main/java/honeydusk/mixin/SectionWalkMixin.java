package honeydusk.mixin;

import honeydusk.render.Listing;
import honeydusk.render.SkySight;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SectionOcclusionGraph.class)
abstract class SectionWalkMixin implements SkySight.Walk, Listing.Graph {
    @Shadow @Final private AtomicReference<?> currentGraph;
    @Shadow @Final private AtomicBoolean needsFrustumUpdate;
    @Shadow private ViewArea viewArea;
    @Unique private Listing.Walk honeydusk$listing, honeydusk$goesOn;
    @Unique private int honeydusk$opened;

    @Override
    public ObjectArrayList<RenderSection> honeydusk$reached() {
        return currentGraph.get() instanceof SkySight.Walk state ? state.honeydusk$reached() : null;
    }

    @Inject(method = "addSectionsInFrustum", at = @At("HEAD"))
    private void honeydusk$listed(Frustum frustum, List<RenderSection> visible, List<RenderSection> nearby, CallbackInfo info) {
        if (viewArea != null) SkySight.listed(this, frustum, viewArea.getViewDistance());
        honeydusk$listing = honeydusk$walk();
    }

    // a walk that ends while the list is made leaves open which of the two it came from
    @Inject(require = 1, method = "addSectionsInFrustum", at = @At("TAIL"))
    private void honeydusk$made(Frustum frustum, List<RenderSection> visible, List<RenderSection> nearby, CallbackInfo info) {
        Listing.listed(this, honeydusk$walk() == honeydusk$listing ? honeydusk$listing : null);
    }

    // noted before the game does and after it, the walk may go on between the two
    @Inject(require = 1, method = "schedulePropagationFrom", at = {@At("HEAD"), @At("RETURN")})
    private void honeydusk$waits(RenderSection section, CallbackInfo info) {
        if (((Listing.Section) (Object) section).honeydusk$opens()) Listing.opened(section, honeydusk$walk());
    }

    @Inject(require = 1, method = "runPartialUpdate", at = @At("HEAD"))
    private void honeydusk$goesOn(CallbackInfo info) {
        honeydusk$goesOn = honeydusk$walk();
        honeydusk$opened = honeydusk$goesOn == null ? 0 : honeydusk$goesOn.opened().size();
    }

    @Inject(require = 1, method = "runPartialUpdate", at = @At("RETURN"))
    private void honeydusk$wentOn(CallbackInfo info) { if (honeydusk$goesOn != null) Listing.wentOn(honeydusk$goesOn, honeydusk$opened); }

    @Inject(require = 1, method = "scheduleFullUpdate", at = @At("HEAD"))
    private void honeydusk$setsOut(CallbackInfo info) { Listing.setsOut(); }

    @Override
    public Listing.Walk honeydusk$walk() { return currentGraph.get() instanceof Listing.State state ? state.honeydusk$walk() : null; }

    @Override
    public boolean honeydusk$behind() { return needsFrustumUpdate.get(); }
}
