package honeydusk.mixin;

import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.LandAgain;

@Mixin(LevelExtractor.class)
abstract class LandAskedMixin {
    @Inject(require = 1, method = "allChanged", at = @At("HEAD"))
    private void honeydusk$called(CallbackInfo info) { LandAgain.called(); }
}
