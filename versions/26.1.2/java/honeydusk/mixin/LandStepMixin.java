package honeydusk.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// the lock of the land's buffers is taken once for all the sections a step moves, the workers want it as well
@Mixin(LevelRenderer.class)
abstract class LandStepMixin {
    @Shadow private SectionRenderDispatcher sectionRenderDispatcher;

    @Redirect(require = 1, method = "cullTerrain", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ViewArea;repositionCamera(Lnet/minecraft/core/SectionPos;)V"))
    private void honeydusk$together(ViewArea area, SectionPos center) {
        sectionRenderDispatcher.lock();
        try {
            area.repositionCamera(center);
        } finally {
            sectionRenderDispatcher.unlock();
        }
    }
}
