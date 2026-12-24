package honeydusk.packs.iris.gl.image;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import honeydusk.packs.iris.backend.IrisImage;
import honeydusk.packs.iris.gl.texture.InternalTextureFormat;
import honeydusk.packs.iris.targets.RenderTarget;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

public interface ImageHolder {
	boolean hasImage(String name);

	void addTextureImage(Supplier<GpuTextureView> texture, InternalTextureFormat format, String name);

	default void addRenderTargetImage(RenderTarget target, BooleanSupplier alt, String name) {
		this.addTextureImage(() -> target.getTextureView(alt.getAsBoolean(), false), target.getInternalFormat(), name);
	}

	void addImage(Supplier<IrisImage> image, InternalTextureFormat format, String name);
}
