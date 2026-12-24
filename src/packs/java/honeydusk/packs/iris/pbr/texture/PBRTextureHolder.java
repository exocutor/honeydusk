package honeydusk.packs.iris.pbr.texture;

import net.minecraft.client.renderer.texture.TextureHandle;
import org.jspecify.annotations.NonNull;

public interface PBRTextureHolder {
	@NonNull TextureHandle normalTexture();

	@NonNull TextureHandle specularTexture();
}
