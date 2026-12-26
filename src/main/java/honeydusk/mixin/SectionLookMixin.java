package honeydusk.mixin;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import honeydusk.packs.PackState;
import honeydusk.render.SectionChanges;
import honeydusk.visuals.Doors;
import honeydusk.visuals.SunShadows;

@Mixin(LevelExtractor.class)
abstract class SectionLookMixin {
    @Redirect(require = 1, method = "extract", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;visibleSections()Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"))
    private ObjectArrayList<RenderSection> honeydusk$toLookThrough(LevelRenderer renderer) {
        var changed = SectionChanges.toLookThrough(renderer.visibleSections());
        return PackState.drawing ? PackState.runner.withUnbuilt(changed) : SunShadows.withUnseen(changed);
    }

    @Redirect(require = 1, method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/SectionUpdateTracker$SectionDirtyState;isDirty()Z"))
    private boolean honeydusk$seen(SectionUpdateTracker.SectionDirtyState state) {
        if (!state.isDirty()) return false;
        SectionChanges.seen();
        return SectionChanges.inTime() || state.isDirtyFromPlayer() || Doors.waitedFor(state.getSectionNode());
    }

    @Redirect(require = 1, method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/SectionUpdateTracker$SectionDirtyState;setNotDirty()V"))
    private void honeydusk$taken(SectionUpdateTracker.SectionDirtyState state) {
        state.setNotDirty();
        SectionChanges.taken();
    }
}