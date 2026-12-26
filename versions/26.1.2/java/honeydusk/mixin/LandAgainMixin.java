package honeydusk.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.LandAgain;

// where the land stays, its sections, what is seen of them and the list of those in sight stay as well. All count as changed and are built anew
@Mixin(LevelRenderer.class)
abstract class LandAgainMixin {
    @Shadow private ClientLevel level;
    @Shadow private ViewArea viewArea;
    @Shadow private void clearVisibleSections() {}
    @Unique private boolean honeydusk$stays;

    @Inject(require = 1, method = "allChanged", at = @At("HEAD"))
    private void honeydusk$look(CallbackInfo info) {
        LandAgain.called();
        honeydusk$stays = level != null && LandAgain.stays() && viewArea != null;
    }

    @Redirect(require = 1, method = "allChanged", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ViewArea;releaseAllBuffers()V"))
    private void honeydusk$release(ViewArea area) {
        if (honeydusk$stays) for (var section : area.sections) section.setDirty(false);
        else area.releaseAllBuffers();
    }

    @Redirect(require = 1, method = "allChanged", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher;clearCompileQueue()V"))
    private void honeydusk$clear(SectionRenderDispatcher dispatcher) { if (!honeydusk$stays) dispatcher.clearCompileQueue(); }

    @Redirect(require = 1, method = "allChanged", at = @At(value = "NEW", target = "net/minecraft/client/renderer/ViewArea"))
    private ViewArea honeydusk$area(SectionRenderDispatcher dispatcher, Level level, int distance, LevelRenderer renderer) {
        return honeydusk$stays ? viewArea : new ViewArea(dispatcher, level, distance, renderer);
    }

    @Redirect(require = 1, method = "allChanged", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SectionOcclusionGraph;waitAndReset(Lnet/minecraft/client/renderer/ViewArea;)V"))
    private void honeydusk$reset(SectionOcclusionGraph graph, ViewArea area) { if (!honeydusk$stays) graph.waitAndReset(area); }

    @Redirect(require = 1, method = "allChanged", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;clearVisibleSections()V"))
    private void honeydusk$list(LevelRenderer renderer) { if (!honeydusk$stays) clearVisibleSections(); }
}
