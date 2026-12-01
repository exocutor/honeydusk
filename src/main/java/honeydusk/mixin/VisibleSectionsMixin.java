package honeydusk.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.SectionChanges;

@Mixin(LevelRenderer.class)
abstract class VisibleSectionsMixin {
    @Inject(require = 1, method = "clearVisibleSections", at = @At("HEAD"))
    private void honeydusk$listed(CallbackInfo info) { SectionChanges.happened(); }
}