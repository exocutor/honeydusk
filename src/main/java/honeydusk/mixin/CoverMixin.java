package honeydusk.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.Cover;

@Mixin(LevelExtractor.class)
abstract class CoverMixin {
    @Shadow @Final private LevelRenderer levelRenderer;

    // the sections in sight are listed by now, nothing has been picked from them yet
    @Inject(require = 1, method = "extractVisibleEntities", at = @At("HEAD"))
    private void honeydusk$look(Camera camera, Frustum frustum, DeltaTracker time, LevelRenderState into, CallbackInfo info) {
        Cover.look(camera, levelRenderer.visibleSections());
    }
}
