package honeydusk.mixin;

import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.render.LandAgain;

@Mixin(TextureAtlas.class)
abstract class PicturesLaidMixin {
    @Shadow @Final private Identifier location;

    @Inject(require = 1, method = "upload", at = @At("HEAD"))
    private void honeydusk$laid(SpriteLoader.Preparations preparations, CallbackInfo info) {
        if (location.equals(TextureAtlas.LOCATION_BLOCKS)) LandAgain.laid(preparations.regions());
    }
}
