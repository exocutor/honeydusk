package honeydusk.packs.iris.pbr.texture;

import net.minecraft.client.renderer.texture.AbstractTexture;
import org.jspecify.annotations.NonNull;

public interface PBRTextureHolder {
	@NonNull AbstractTexture normalTexture();

	@NonNull AbstractTexture specularTexture();
}
