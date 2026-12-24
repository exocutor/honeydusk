// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform.transformer;

import honeydusk.packs.glsl.Place;
import honeydusk.packs.glsl.Shader;
import honeydusk.packs.iris.pipeline.transform.Patch;
import honeydusk.packs.iris.pipeline.transform.PatchShaderType;
import honeydusk.packs.iris.pipeline.transform.parameter.VanillaParameters;

public class VanillaCoreTransformer {
	public static void transform(Shader tree, VanillaParameters parameters) {

		if (parameters.inputs.hasOverlay()) {
			if (!parameters.inputs.isText()) {
				EntityPatcher.patchOverlayColor(tree, parameters);
			}
			EntityPatcher.patchEntityId(tree, parameters);
		}

		tree.put(Place.DECLARATIONS, """
				layout(std140) uniform iris_Fog {
				    vec4 FogColor;
				    float FogEnvironmentalStart;
				    float FogEnvironmentalEnd;
				    float FogRenderDistanceStart;
				    float FogRenderDistanceEnd;
				    float FogSkyEnd;
				    float FogCloudsEnd;
				} iris_fogP;
				""", "struct iris_FogParameters {" + "vec4 color;" + "float density;" + "float start;" + "float end;" + "float scale;" + "};",
			"iris_FogParameters irisInt_Fog = iris_FogParameters(iris_fogP.FogColor, 0.0, iris_fogP.FogEnvironmentalStart, iris_fogP.FogEnvironmentalEnd, 1.0 / (iris_fogP.FogEnvironmentalEnd - iris_fogP.FogEnvironmentalStart));");

		if (parameters.patch == Patch.SECTION) {
			SectionHead.inject(tree, parameters);
		} else {
			tree.put(Place.DECLARATIONS, "const float mc_chunkFade = -1.0;", """
			layout(std140) uniform iris_DynamicTransforms {
			    mat4 ModelViewMat;
			    mat4 TextureMat;
			    vec4 ColorModulator;
			    vec3 ModelOffset;
			} iris_transforms;
			""");
		}

		tree.put(Place.DECLARATIONS, """
			layout(std140) uniform iris_Projection {
			    mat4 iris_ProjMat;
			};
			""", """
			layout(std140) uniform iris_Globals {
			ivec3 CameraBlockPos;
			float GlintAlpha;
			vec3 CameraOffset;
			float GameTime;
			vec2 ScreenSize;
			int MenuBlurRadius;
			int UseRgss;
			} iris_globalInfo;
			""");

		CommonTransformer.transform(tree, parameters, true);
		CommonTransformer.replaceMidBlock(tree, parameters);
		tree.rename("alphaTestRef", "iris_currentAlphaTest");
		tree.replace("modelViewMatrix", "iris_transforms.ModelViewMat");
		tree.replace("gl_ModelViewMatrix", "iris_transforms.ModelViewMat");
		tree.rename("modelViewMatrixInverse", "iris_ModelViewMatInverse");
		tree.rename("gl_ModelViewMatrixInverse", "iris_ModelViewMatInverse");
		CommonTransformer.injectForwardZProjection(tree);
		tree.replace("projectionMatrix", "iris_undoRevZ(iris_ProjMat)");
		tree.replace("gl_ProjectionMatrix", "iris_undoRevZ(iris_ProjMat)");
		tree.rename("projectionMatrixInverse", "iris_ProjMatInverse");
		tree.rename("gl_ProjectionMatrixInverse", "iris_ProjMatInverse");

		String textureMatrix = parameters.inputs.isGlint() && parameters.inputs.hasOverlay() ? "mat4(1.0)" : "iris_transforms.TextureMat";
		tree.replace("textureMatrix", textureMatrix);
		CommonTransformer.replaceElement(tree, "gl_TextureMatrix", 0, textureMatrix);

		CommonTransformer.replaceElement(tree, "gl_TextureMatrix", 1,
			"mat4(vec4(0.00390625, 0.0, 0.0, 0.0), vec4(0.0, 0.00390625, 0.0, 0.0), vec4(0.0, 0.0, 0.00390625, 0.0), vec4(0.03125, 0.03125, 0.03125, 1.0))");
		CommonTransformer.replaceElement(tree, "gl_TextureMatrix", 2,
			"mat4(vec4(0.00390625, 0.0, 0.0, 0.0), vec4(0.0, 0.00390625, 0.0, 0.0), vec4(0.0, 0.0, 0.00390625, 0.0), vec4(0.03125, 0.03125, 0.03125, 1.0))");
		tree.rename("normalMatrix", "iris_NormalMat");
		tree.rename("gl_NormalMatrix", "iris_NormalMat");
		CommonTransformer.addIfNotExists(tree, "iris_NormalMat", "uniform mat3");
		tree.replace("chunkOffset", "iris_transforms.ModelOffset");

		CommonTransformer.upgradeStorageQualifiers(tree, parameters);

		if (parameters.type == PatchShaderType.VERTEX) {
			CommonTransformer.patchIntegerAttribute(tree, "mc_Entity", "iris_Entity", parameters.inputs.getEntityComponents(),
				parameters.inputs.isEntityUnsigned());

			tree.replace("gl_Vertex",
				parameters.patch == Patch.SECTION ? "vec4(iris_Position + iris_transforms.ModelOffset, 1.0)" : "vec4(iris_Position, 1.0)");
			tree.rename("vaPosition", "iris_Position");
			if (parameters.inputs.hasColor()) {
				tree.replace("vaColor", "iris_Color * iris_transforms.ColorModulator");
				tree.replace("gl_Color", "iris_Color * iris_transforms.ColorModulator");
			} else {
				tree.replace("vaColor", "iris_transforms.ColorModulator");
				tree.replace("gl_Color", "iris_transforms.ColorModulator");
			}
			tree.rename("vaNormal", "iris_Normal");
			tree.rename("gl_Normal", "iris_Normal");
			tree.rename("vaUV0", "iris_UV0");
			tree.replace("gl_MultiTexCoord0", "vec4(iris_UV0, 0.0, 1.0)");
			if (parameters.inputs.hasLight()) {
				tree.replace("gl_MultiTexCoord1", "vec4(iris_UV2, 0.0, 1.0)");
				tree.replace("gl_MultiTexCoord2", "vec4(iris_UV2, 0.0, 1.0)");
				tree.rename("vaUV2", "iris_UV2");
			} else {
				tree.replace("gl_MultiTexCoord1", "vec4(240.0, 240.0, 0.0, 1.0)");
				tree.replace("gl_MultiTexCoord2", "vec4(240.0, 240.0, 0.0, 1.0)");
				tree.rename("vaUV2", "iris_UV2");
			}
			tree.rename("vaUV1", "iris_UV1");

			CommonTransformer.addIfNotExists(tree, "iris_Color", "in vec4");
			CommonTransformer.addIfNotExists(tree, "iris_Position", "in vec3");
			CommonTransformer.addIfNotExists(tree, "iris_Normal", "in vec3");
			CommonTransformer.addIfNotExists(tree, "iris_UV0", "in vec2");
			CommonTransformer.addIfNotExists(tree, "iris_UV1", "in vec2");
			CommonTransformer.addIfNotExists(tree, "iris_UV2", "in vec2");
		}

	}
}
