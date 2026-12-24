package honeydusk.packs.iris.pbr.loader;

import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jspecify.annotations.NonNull;

public interface PBRTextureLoader<T> {
	/**
	 * This method must not modify global GL state except the texture binding for {@code GL_TEXTURE_2D}.
	 *
	 * @param texture            The base texture.
	 * @param resourceManager    The resource manager.
	 * @param pbrTextureConsumer The consumer that accepts resulting PBR textures.
	 */
	void load(T texture, ResourceManager resourceManager, PBRTextureConsumer pbrTextureConsumer);

	interface PBRTextureConsumer {
		void acceptNormalTexture(@NonNull TextureHandle texture);

		void acceptSpecularTexture(@NonNull TextureHandle texture);
	}
}
