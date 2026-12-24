// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform.parameter;

import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import honeydusk.packs.iris.gl.texture.TextureType;
import honeydusk.packs.iris.helpers.Tri;
import honeydusk.packs.iris.pipeline.transform.Patch;
import honeydusk.packs.iris.shaderpack.texture.TextureStage;

import java.util.Set;

public class ComputeParameters extends TextureStageParameters {
	// WARNING: adding new fields requires updating hashCode and equals methods!

	public ComputeParameters(Patch patch, TextureStage stage, Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap,
		Set<String> textureOverrides) {
		super(patch, stage, textureMap, textureOverrides);
	}

	// since this class has no fields, hashCode() and equals() are inherited from
	// TextureStageParameters
}
