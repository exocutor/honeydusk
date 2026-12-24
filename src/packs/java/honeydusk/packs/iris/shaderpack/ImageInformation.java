package honeydusk.packs.iris.shaderpack;

import honeydusk.packs.iris.gl.texture.InternalTextureFormat;
import honeydusk.packs.iris.gl.texture.PixelFormat;
import honeydusk.packs.iris.gl.texture.PixelType;
import honeydusk.packs.iris.gl.texture.TextureType;

public record ImageInformation(String name, String samplerName, TextureType target, PixelFormat format, InternalTextureFormat internalTextureFormat, PixelType type, int width, int height, int depth, boolean clear, boolean isRelative, float relativeWidth, float relativeHeight) {
}
