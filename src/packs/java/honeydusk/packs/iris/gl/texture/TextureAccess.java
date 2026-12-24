package honeydusk.packs.iris.gl.texture;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import honeydusk.packs.iris.gl.sampler.GlSampler;
import honeydusk.packs.iris.gl.sampler.SamplerHolder;

import java.util.function.IntSupplier;

public interface TextureAccess {
	TextureType getType();

	default GpuTextureView getTextureView() {
		throw new UnsupportedOperationException("texture has not been ported to Vulkan: " + this.getClass().getSimpleName());
	}

	default SamplerHolder.TextureBinding samplerBinding() {
		return new SamplerHolder.TextureBinding(this, this::getTextureView, this::getSampling);
	}

	IntSupplier getTextureId();

	GlSampler getSampling();
}
