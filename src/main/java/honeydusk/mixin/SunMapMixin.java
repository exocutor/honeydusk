package honeydusk.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.budget.Timing;
import honeydusk.visuals.SunShadows;

@Mixin(LevelRenderer.class)
abstract class SunMapMixin {
    @Shadow private SectionRenderDispatcher sectionRenderDispatcher;

    @Inject(method = "render", at = @At("HEAD"))
    private void honeydusk$sunMap(CallbackInfo info) {
        Timing.mark(Timing.CAST);
        SunShadows.update((LevelRenderer) (Object) this, sectionRenderDispatcher);
        Timing.mark(Timing.CASTED);
    }
}
