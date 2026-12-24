package honeydusk.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import honeydusk.visuals.SkinPixels;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import net.minecraft.core.ClientAsset;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SkinTextureDownloader.class)
abstract class SkinPixelsMixin {
    @Inject(method = "registerTextureInManager", at = @At("HEAD"))
    private void honeydusk$note(ClientAsset.Texture skin, NativeImage image, CallbackInfoReturnable<CompletableFuture<ClientAsset.Texture>> info) {
        SkinPixels.note(skin.texturePath(), image);
    }
}
