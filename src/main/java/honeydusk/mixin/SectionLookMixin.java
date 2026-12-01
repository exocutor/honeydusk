package honeydusk.mixin;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.render.SectionChanges;

@Mixin(LevelExtractor.class)
abstract class SectionLookMixin {
    @Redirect(require = 1, method = "extract", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;visibleSections()Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"))
    private ObjectArrayList<RenderSection> honeydusk$toLookThrough(LevelRenderer renderer) {
        return SectionChanges.toLookThrough(renderer.visibleSections());
    }

    @Redirect(require = 1, method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/SectionUpdateTracker$SectionDirtyState;isDirty()Z"))
    private boolean honeydusk$seen(SectionUpdateTracker.SectionDirtyState state) {
        boolean changed = state.isDirty();
        if (changed) SectionChanges.seen();
        return changed;
    }

    @Redirect(require = 1, method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/SectionUpdateTracker$SectionDirtyState;setNotDirty()V"))
    private void honeydusk$taken(SectionUpdateTracker.SectionDirtyState state) {
        state.setNotDirty();
        SectionChanges.taken();
    }
}