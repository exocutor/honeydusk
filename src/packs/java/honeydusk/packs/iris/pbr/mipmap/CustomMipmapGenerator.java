package honeydusk.packs.iris.pbr.mipmap;

import com.mojang.blaze3d.platform.NativeImage;
import org.jspecify.annotations.Nullable;

public interface CustomMipmapGenerator {
	NativeImage[] generateMipLevels(NativeImage[] image, int mipLevel);

	interface Provider {
		@Nullable CustomMipmapGenerator getMipmapGenerator();
	}
}
