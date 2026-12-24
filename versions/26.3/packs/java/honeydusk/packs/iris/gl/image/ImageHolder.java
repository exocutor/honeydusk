package honeydusk.packs.iris.gl.image;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import honeydusk.packs.iris.backend.IrisImage;
import honeydusk.packs.iris.gl.texture.InternalTextureFormat;

import java.util.function.Supplier;

public interface ImageHolder {
	boolean hasImage(String name);

	void addTextureImage(Supplier<GpuTextureView> texture, InternalTextureFormat format, String name);

	void addImage(Supplier<IrisImage> image, InternalTextureFormat format, String name);
}
