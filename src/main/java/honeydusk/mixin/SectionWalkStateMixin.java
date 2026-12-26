package honeydusk.mixin;

import honeydusk.render.Listing;
import honeydusk.render.SkySight;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.renderer.SectionOcclusionGraph$GraphState")
abstract class SectionWalkStateMixin implements SkySight.Walk, Listing.State {
    @Unique private ObjectArrayList<RenderSection> honeydusk$reached;
    @Unique private Listing.Walk honeydusk$walk;

    @Inject(method = "<init>(Lnet/minecraft/client/renderer/ViewArea;)V", at = @At("RETURN"))
    private void honeydusk$begun(ViewArea area, CallbackInfo info) {
        honeydusk$reached = SkySight.begun();
        honeydusk$walk = Listing.begun(honeydusk$reached);
    }

    @Override
    public ObjectArrayList<RenderSection> honeydusk$reached() { return honeydusk$reached; }

    @Override
    public Listing.Walk honeydusk$walk() { return honeydusk$walk; }
}
