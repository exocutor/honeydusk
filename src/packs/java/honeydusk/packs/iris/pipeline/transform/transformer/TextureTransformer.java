// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform.transformer;

import honeydusk.packs.glsl.Kind;
import honeydusk.packs.glsl.Node;
import honeydusk.packs.glsl.Shader;
import honeydusk.packs.iris.gl.texture.TextureType;
import honeydusk.packs.iris.helpers.Tri;
import honeydusk.packs.iris.shaderpack.texture.TextureStage;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;

public class TextureTransformer {
	public static void transform(Shader tree, TextureStage stage,
		Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap) {
		textureMap.forEach((stringTextureTypeTextureStageTri, s) -> {
			if (stringTextureTypeTextureStageTri.third() == stage) {
				String name = stringTextureTypeTextureStageTri.first();

				// check if the declaration has the right type and rename if one is found
				for (Node variable : tree.named(name, Kind.VARIABLE)) {
					Node declaration = variable.parent();
					if (declaration.parent() == tree && isTypeValid(stringTextureTypeTextureStageTri.second(), declaration.type())) {
						tree.rename(name, s);
						break;
					}
				}
			}
		});
	}

	private static boolean isTypeValid(TextureType expectedType, Node type) {
		String name = switch (expectedType) {
			case TEXTURE_1D -> "sampler1D";
			case TEXTURE_RECTANGLE -> "sampler2DRect";
			case TEXTURE_2D -> "sampler2D";
			case TEXTURE_3D -> "sampler3D";
		};
		return type.is(Kind.TYPE, name) || type.is(Kind.TYPE, "i" + name) || type.is(Kind.TYPE, "u" + name);
	}
}
