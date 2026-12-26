package honeydusk.mixin;

import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.Cover;
import honeydusk.render.GroundOcclusion;

@Mixin(LevelExtractor.class)
abstract class SectionDirtyMixin {
    @Inject(method = "setSectionDirty(IIIZ)V", at = @At("HEAD"))
    private void honeydusk$changed(int sectionX, int sectionY, int sectionZ, boolean playerChanged, CallbackInfo info) {
        GroundOcclusion.invalidate(sectionX, sectionZ);
        Cover.changed(sectionX, sectionY, sectionZ);
    }
}
