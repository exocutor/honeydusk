package honeydusk.packs.iris.pbr.texture;

import org.jspecify.annotations.Nullable;

public interface TextureAtlasExtension {
	@Nullable PBRAtlasHolder getPBRHolder();

	PBRAtlasHolder getOrCreatePBRHolder();
}
