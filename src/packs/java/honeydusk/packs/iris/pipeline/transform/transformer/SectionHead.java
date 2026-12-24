package honeydusk.packs.iris.pipeline.transform.transformer;

import com.mojang.blaze3d.vertex.VertexFormat;
import honeydusk.packs.glsl.Place;
import honeydusk.packs.glsl.Shader;
import honeydusk.packs.iris.gl.shader.ShaderType;
import honeydusk.packs.iris.pipeline.transform.parameter.VanillaParameters;
import honeydusk.packs.land.LandFormat;

import java.util.ArrayList;
import java.util.List;

/**
 * The head that gives a program the land's sections: where a section stands, how far it has faded in and the matrices, under the names the
 * programs of everything else use.
 */
public final class SectionHead {
	private static final String TRANSFORMS = """
		struct iris_SectionTransforms {
		    mat4 ModelViewMat;
		    mat4 TextureMat;
		    vec4 ColorModulator;
		    vec3 ModelOffset;
		};
		""";

	private SectionHead() {
	}

	public static void inject(Shader tree, VanillaParameters parameters) {
		boolean vertex = parameters.type.glShaderType == ShaderType.VERTEX;
		boolean fades = vertex && !CommonTransformer.isShadowPass(parameters, parameters.name);
		var head = new ArrayList<String>(LandFormat.uniforms("iris_"));
		if (vertex) {
			head.addAll(LandFormat.places("iris_"));
		}
		head.add(TRANSFORMS);
		head.add("iris_SectionTransforms iris_transforms = iris_SectionTransforms(iris_terrain.ModelViewMat, mat4(1.0), vec4(1.0), " + (vertex
			? "vec3(iris_ChunkPosition - iris_globalInfo.CameraBlockPos) + iris_globalInfo.CameraOffset" : "vec3(0.0)") + ");");
		head.add(fades ? "float mc_chunkFade = iris_ChunkVisibility;" : "const float mc_chunkFade = -1.0;");
		tree.put(Place.DECLARATIONS, head.toArray(String[]::new));
	}

	/** What stands in for the block of matrices in a program made for a pack that has none for the land. */
	public static String fallback() {
		return String.join("\n", LandFormat.uniforms("")) + String.join("\n", LandFormat.places("")) + """

			const mat4 TextureMat = mat4(1.0);
			const vec4 ColorModulator = vec4(1.0);
			mat4 ModelViewMat = terrain.ModelViewMat;
			vec3 ModelOffset = vec3(ChunkPosition - CameraBlockPos) + CameraOffset;
			""";
	}

	public static List<VertexFormat> formats(VertexFormat corners) {
		return LandFormat.formats(corners);
	}
}
