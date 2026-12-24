package honeydusk.packs.iris.pbr.texture;

import org.jspecify.annotations.Nullable;

public interface SpriteContentsExtension {
	@Nullable PBRSpriteHolder getPBRHolder();

	PBRSpriteHolder getOrCreatePBRHolder();
}
