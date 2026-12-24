package honeydusk.packs.iris.pipeline.fallback;

import honeydusk.packs.iris.gl.blending.AlphaTest;
import honeydusk.packs.iris.gl.blending.AlphaTests;
import honeydusk.packs.iris.gl.state.FogMode;
import honeydusk.packs.iris.gl.state.ShaderAttributeInputs;
import honeydusk.packs.iris.pipeline.transform.transformer.SectionHead;

public class ShaderSynthesizer {
	public static String vsh(boolean hasChunkOffset, ShaderAttributeInputs inputs, FogMode fogMode, boolean entityLighting,
		boolean isLeash, boolean section) {
		StringBuilder shader = new StringBuilder();
		StringBuilder main = new StringBuilder();

		shader.append("#version 150 core\n");

		// Vertex Position
		shader.append("""
			layout(std140) uniform Projection {
			    mat4 ProjMat;
			};
			""");
		if (!section) shader.append("""
			layout(std140) uniform DynamicTransforms {
			    mat4 ModelViewMat;
			    mat4 TextureMat;
			    vec4 ColorModulator;
			    vec3 ModelOffset;
			};
			""");
		shader.append("""
			layout(std140) uniform Globals {
			    ivec3 CameraBlockPos;
			    float GlintAlpha;
			    vec3 CameraOffset;
			    float GameTime;
			    vec2 ScreenSize;
			    int MenuBlurRadius;
			    int UseRgss;
			};
			""");
		if (section) shader.append(SectionHead.fallback());
		shader.append("in vec3 Position;\n");

		String position;

		if (hasChunkOffset) {
			position = "Position + ModelOffset";
		} else {
			position = "Position";
		}

		if (inputs.isNewLines()) {
			shader.append("in float LineWidth;\n");
			shader.append(
				"const float VIEW_SHRINK = 1.0 - (1.0 / 256.0);\n" + "const mat4 VIEW_SCALE = mat4(\n" + "    VIEW_SHRINK, 0.0, 0.0, 0.0,\n" + "    0.0, VIEW_SHRINK, 0.0, 0.0,\n" + "    0.0, 0.0, VIEW_SHRINK, 0.0,\n" + "    0.0, 0.0, 0.0, 1.0\n" + ");\n");

			main.append(
				"vec4 linePosStart = ProjMat * VIEW_SCALE * ModelViewMat * vec4(" + position + ", 1.0);\n" + "    vec4 linePosEnd = ProjMat * VIEW_SCALE * ModelViewMat * vec4(" + position + " + Normal, 1.0);\n" + "\n" + "    vec3 ndc1 = linePosStart.xyz / linePosStart.w;\n" + "    vec3 ndc2 = linePosEnd.xyz / linePosEnd.w;\n" + "\n" + "    vec2 lineScreenDirection = normalize((ndc2.xy - ndc1.xy) * ScreenSize);\n" + "    vec2 lineOffset = vec2(-lineScreenDirection.y, lineScreenDirection.x) * LineWidth / ScreenSize;\n" + "\n" + "    if (lineOffset.x < 0.0) {\n" + "        lineOffset *= -1.0;\n" + "    }\n" + "\n" + "    if (gl_VertexID % 2 == 0) {\n" + "        gl_Position = vec4((ndc1 + vec3(lineOffset, 0.0)) * linePosStart.w, linePosStart.w);\n" + "    } else {\n" + "        gl_Position = vec4((ndc1 - vec3(lineOffset, 0.0)) * linePosStart.w, linePosStart.w);\n" + "    }\n");
		} else {
			main.append("    gl_Position = ProjMat * ModelViewMat * vec4(");
			main.append(position);
			main.append(", 1.0);\n");
		}

		// Vertex Color
		if (isLeash) {
			shader.append("flat ");
		}
		shader.append("out vec4 iris_vertexColor;\n");

		// Vertex Normal
		if (inputs.hasNormal() && inputs.hasColor()) {
			shader.append("in vec4 Color;\n");

			// TODO: Entity lighting without color? Only a theoretical possibility since all
			//       entity shaders use vertex color.
			if (entityLighting) {
				shader.append("""
					layout(std140) uniform Lighting {
					    vec3 Light0_Direction;
					    vec3 Light1_Direction;
					};""");

				shader.append("in vec3 Normal;\n");

				// two lamps over an even ground light, never brighter than the color itself
				main.append("""
					    float iris_lamps = max(dot(Normal, Light0_Direction), 0.0) + max(dot(Normal, Light1_Direction), 0.0);
					    iris_vertexColor = Color * ColorModulator * vec4(vec3(clamp(0.4 + 0.6 * iris_lamps, 0.0, 1.0)), 1.0);
					""");
			} else if (inputs.isNewLines()) {
				shader.append("in vec3 Normal;\n");
				main.append("    iris_vertexColor = Color * ColorModulator;\n");
			} else {
				main.append("    iris_vertexColor = Color * ColorModulator;\n");
			}
		} else if (inputs.hasColor()) {
			shader.append("in vec4 Color;\n");

			main.append("    iris_vertexColor = Color * ColorModulator;\n");
		} else {
			main.append("    iris_vertexColor = ColorModulator;\n");
		}

		// Overlay Color
		if (inputs.hasOverlay()) {
			shader.append("uniform sampler2D Sampler1;\n");
			shader.append("in ivec2 UV1;\n");
			shader.append("out vec4 overlayColor;\n");

			main.append("    overlayColor = texelFetch(Sampler1, UV1, 0);\n");
		}

		// Vertex Texture
		if (inputs.hasTex()) {
			shader.append("in vec2 UV0;\n");
			shader.append("out vec2 texCoord;\n");

			main.append("    texCoord = (TextureMat * vec4(UV0, 0.0, 1.0)).xy;\n");
		}

		// Fog
		if (fogMode == FogMode.PER_VERTEX) {
			shader.append("out float vertexDistance;\n");

			main.append("    vertexDistance = length((ModelViewMat * vec4(");
			main.append(position);
			main.append(", 1.0)).xyz);\n");
		}

		// Vertex Light
		if (inputs.hasLight()) {
			shader.append("in ivec2 UV2;\n");
			shader.append("out vec2 lightCoord;\n");

			main.append("    lightCoord = clamp(vec2(UV2 + 8) / 256.0, vec2(0.5 / 16.0), vec2(15.5 / 16.0));\n");
		}


		// void main
		shader.append("void main() {\n");
		shader.append(main);
		shader.append("}\n");

		return shader.toString();
	}

	public static String fsh(ShaderAttributeInputs inputs, FogMode fogMode, AlphaTest alphaTest, boolean intensityTex, boolean isLeash) {
		StringBuilder shader = new StringBuilder();
		StringBuilder main = new StringBuilder();

		shader.append("#version 150 core\n");

		shader.append("out vec4 fragColor;\n");
		shader.append("uniform float AlphaTestValue;\n");
		if (isLeash) {
			shader.append("flat ");
		}
		shader.append("in vec4 iris_vertexColor;\n");
		shader.append("""
			layout(std140) uniform Projection {
			    mat4 ProjMat;
			};
			""");
		main.append("float iris_vertexColorAlpha = iris_vertexColor.a;");

		if (inputs.hasTex()) {
			shader.append("uniform sampler2D Sampler0;\n");
			shader.append("in vec2 texCoord;\n");

			main.append("    vec4 color = texture(Sampler0, texCoord)");

			if (intensityTex) {
				main.append(".rrrr");
			}

			if (alphaTest == AlphaTests.VERTEX_ALPHA) {
				main.append(" * vec4(iris_vertexColor.rgb, 1);\n");
			} else {
				main.append(" * iris_vertexColor;\n");
			}
		} else {
			if (alphaTest == AlphaTests.VERTEX_ALPHA) {
				main.append("vec4 color = vec4(iris_vertexColor.rgb, 1);\n");
			} else {
				main.append("vec4 color = iris_vertexColor;\n");
			}
		}

		if (inputs.hasOverlay()) {
			shader.append("in vec4 overlayColor;\n");

			main.append("    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);\n");
		}

		if (inputs.hasLight()) {
			shader.append("uniform sampler2D Sampler2;\n");
			shader.append("in vec2 lightCoord;\n");

			main.append("    color *= texture(Sampler2, lightCoord);\n");
		}

		if (fogMode == FogMode.PER_VERTEX || fogMode == FogMode.PER_FRAGMENT) {
			shader.append("""
				layout(std140) uniform Fog {
				    vec4 FogColor;
				    float FogEnvironmentalStart;
				    float FogEnvironmentalEnd;
				    float FogRenderDistanceStart;
				    float FogRenderDistanceEnd;
				    float FogSkyEnd;
				    float FogCloudsEnd;
				};""");

			if (fogMode == FogMode.PER_VERTEX) {
				// Use vertex distances, close enough
				shader.append("in float vertexDistance;\n");
				main.append("float fragmentDistance = vertexDistance;\n");
			} else /*if (fogMode == FogMode.PER_FRAGMENT)*/ {
				// Use fragment distances since beam vertices are very far apart
				main.append("float fragmentDistance = -ProjMat[3].z / ((gl_FragCoord.z) * -2.0 + 1.0 - ProjMat[2].z);\n");
			}

			// These are custom Iris uniforms implemented in FallbackShader.
			shader.append("uniform float iris_FogDensity = 1.0;\n");
			shader.append("uniform int iris_FogIsExp2 = 1;\n");

			main.append("    float fogFactor;\n");
			main.append("    if (iris_FogIsExp2 == 1) {\n");
			main.append("        float x = fragmentDistance * iris_FogDensity;\n");
			main.append("        fogFactor = exp(-x * x);\n");
			main.append("    } else {\n");
			main.append(
				"        fogFactor = (FogRenderDistanceEnd - fragmentDistance) / (FogRenderDistanceEnd - FogRenderDistanceStart);\n");
			main.append("    }\n");

			main.append("    fogFactor = clamp(fogFactor, 0.0, 1.0);\n");

			main.append("    color.rgb = mix(FogColor.rgb, color.rgb, fogFactor * FogColor.a);\n");
		}

		main.append("    fragColor = color;\n");

		// void main
		shader.append("void main() {\n");
		shader.append(main);
		shader.append(alphaTest.toExpression("fragColor.a", "AlphaTestValue", "    "));
		shader.append("}\n");

		return shader.toString();
	}
}
