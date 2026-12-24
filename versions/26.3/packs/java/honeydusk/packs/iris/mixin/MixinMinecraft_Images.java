package honeydusk.packs.iris.mixin;

import honeydusk.packs.iris.Iris;
import honeydusk.packs.iris.platform.IrisPlatformHelpers;
import honeydusk.packs.iris.shaderpack.texture.CustomTextureData;
import honeydusk.packs.iris.shaderpack.texture.TextureFilteringData;
import honeydusk.packs.iris.targets.backed.NativeImageBackedCustomTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.main.GameConfig;
import net.minecraft.resources.Identifier;
import org.apache.commons.io.IOUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.IOException;

/**
 * This Mixin is responsible for registering the "widgets" texture used in Iris' GUI's.
 * Normally Fabric API would do this automatically, but we don't use it here, so it must be done manually.
 */
@Mixin(Minecraft.class)
public class MixinMinecraft_Images {
	@Inject(method = "<init>", at = @At("TAIL"))
	private void iris$setupImages(GameConfig arg, CallbackInfo ci) {
		if (!IrisPlatformHelpers.getInstance().isModLoaded("fabric-resource-loader-v0")) {
			try {
				Minecraft.getInstance().getTextureManager().register(Identifier.fromNamespaceAndPath("honeydusk_packs", "textures/gui/widgets.png"),
					new NativeImageBackedCustomTexture(new CustomTextureData.PngData(new TextureFilteringData(false, false),
						IOUtils.toByteArray(Iris.class.getResourceAsStream("/honeydusk/packs/textures/gui/widgets.png")))));
			} catch (IOException e) {
				throw new RuntimeException(e);
			}
		}
	}
}
