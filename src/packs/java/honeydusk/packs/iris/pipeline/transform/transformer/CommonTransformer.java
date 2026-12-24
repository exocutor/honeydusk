// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform.transformer;

import com.mojang.blaze3d.systems.RenderSystem;
import honeydusk.packs.glsl.Kind;
import honeydusk.packs.glsl.Literal;
import honeydusk.packs.glsl.Node;
import honeydusk.packs.glsl.Parser;
import honeydusk.packs.glsl.Place;
import honeydusk.packs.glsl.Shader;
import honeydusk.packs.glsl.Type;
import honeydusk.packs.iris.gl.blending.AlphaTest;
import honeydusk.packs.iris.gl.shader.ShaderType;
import honeydusk.packs.iris.pipeline.GraphicsBackend;
import honeydusk.packs.iris.pipeline.transform.Glsl;
import honeydusk.packs.iris.pipeline.transform.Patch;
import honeydusk.packs.iris.pipeline.transform.PatchShaderType;
import honeydusk.packs.iris.pipeline.transform.parameter.Parameters;
import honeydusk.packs.iris.pipeline.transform.parameter.TextureStageParameters;
import honeydusk.packs.iris.pipeline.transform.parameter.VanillaParameters;
import honeydusk.packs.iris.shaderpack.texture.TextureStage;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public class CommonTransformer {
	static void injectForwardZProjection(Shader tree) {
		DepthTransformer.injectForwardZProjection(tree, RenderSystem.getDevice().getDeviceInfo().isZZeroToOne());
	}

	public static void transformDepth(Shader tree, Parameters parameters) {
		Set<String> textureOverrides = new HashSet<>(parameters.getTextureOverrides());
		if (parameters.getTextureStage() != TextureStage.GBUFFERS_AND_SHADOW && (textureOverrides.contains(
			"depthtex0") || textureOverrides.contains("gdepthtex"))) {
			textureOverrides.add("depthtex0");
			textureOverrides.add("gdepthtex");
		}
		DepthTransformer.transform(tree, parameters.type, isShadowPass(parameters, parameters.name),
			RenderSystem.getDevice().getDeviceInfo().isZZeroToOne(), textureOverrides);

		if (parameters.patch == Patch.SECTION && parameters.type == PatchShaderType.FRAGMENT && parameters.name.contains("translucent")
			&& !isShadowPass(parameters, parameters.name)) {
			tree.put(Place.FUNCTIONS, "uniform sampler2D waterMaskSampler;");
			tree.begin("if (gl_FragCoord.z <= texelFetch(waterMaskSampler, ivec2(gl_FragCoord.xy), 0).r) discard;");
		}
	}

	public static void transformDepthPosition(Map<PatchShaderType, Shader> trees, Parameters parameters) {
		DepthTransformer.transformPosition(trees, RenderSystem.getDevice().getDeviceInfo().isZZeroToOne(),
			isShadowPass(parameters, parameters.name));
	}

	public static boolean isShadowPass(Parameters parameters, String name) {
		return parameters.getTextureStage() == TextureStage.GBUFFERS_AND_SHADOW && name != null && (name.equals(
			"shadow") || name.startsWith("shadow_") || name.endsWith("_shadow"));
	}

	static void renameFunctionCall(Shader tree, String oldName, String newName) {
		for (Node call : tree.named(oldName, Kind.CALL)) {
			call.setText(newName);
		}
	}

	static void renameAndWrapShadow(Shader tree, String oldName, String innerName) {
		for (Node call : tree.named(oldName, Kind.CALL)) {
			call.setText(innerName);
			Node wrapper = Node.of(Kind.MAKE, Node.of(Kind.TYPE, "vec4"));
			call.replace(wrapper);
			wrapper.add(call);
		}
	}

	/** puts an expression in the place of an array's element with a fixed index */
	static void replaceElement(Shader tree, String array, int index, String expression) {
		for (Node element : elements(tree, array)) {
			if (Literal.integer(element.last()) == index) {
				element.replace(Parser.expression(expression));
			}
		}
	}

	/** the places where an array is read or written with a literal index */
	static List<Node> elements(Shader tree, String array) {
		var elements = new ArrayList<Node>();
		for (Node name : tree.named(array, Kind.NAME)) {
			if (name.parent().kind == Kind.INDEX && name.next() != null && Literal.isInteger(name.next())) {
				elements.add(name.parent());
			}
		}
		return elements;
	}

	public static void patchMultiTexCoord3(Shader tree, Parameters parameters) {
		if (parameters.type.glShaderType == ShaderType.VERTEX && tree.has("gl_MultiTexCoord3") && !tree.has("mc_midTexCoord")) {
			// TODO: proper type conversion
			// gl_MultiTexCoord3 is a super legacy alias of mc_midTexCoord. We don't do this
			// replacement if we think mc_midTexCoord could be defined just we can't handle
			// an existing declaration robustly. But basically the proper way to do this is
			// to define mc_midTexCoord only if it's not defined, and if it is defined,
			// figure out its type, then replace all occurrences of gl_MultiTexCoord3 with
			// the correct conversion from mc_midTexCoord's declared type to vec4.
			tree.rename("gl_MultiTexCoord3", "mc_midTexCoord");
			tree.put(Place.DECLARATIONS, "attribute vec4 mc_midTexCoord;");
		}
	}

	/** takes the declaration of a global number away and gives its type, null when there is none */
	private static Type removeDeclaration(Shader tree, String name) {
		for (Node variable : tree.named(name, Kind.VARIABLE)) {
			Node declaration = variable.parent();
			Type type = declaration.parent() == tree ? Type.of(declaration.type()) : null;
			if (type != null) {
				declaration.remove();
				return type;
			}
		}
		return null;
	}

	// Packs declare mc_Entity as a float, but TERRAIN binds it as an integer attribute, so it reads
	// back as zero. Swap the pack's declaration for the integer type and hand it a converted alias.
	public static void patchIntegerAttribute(Shader tree, String name, String alias, int components) {
		if (components == 0) {
			return;
		}

		Type dimension = removeDeclaration(tree, name);

		// The pack never declared it, so there is nothing to redeclare.
		if (dimension == null) {
			return;
		}

		tree.replace(name, alias);

		String declaration = switch (dimension.name()) {
			case "float" -> "float " + alias + " = float(" + name + ".x);";
			case "int" -> "int " + alias + " = " + name + ".x;";
			case "vec2" -> "vec2 " + alias + " = vec2(" + swizzle(name, components, 2, true) + ");";
			case "vec3" -> "vec3 " + alias + " = vec3(" + swizzle(name, components, 3, true) + ");";
			case "vec4" -> "vec4 " + alias + " = vec4(" + swizzle(name, components, 4, true) + ");";
			case "ivec2" -> "ivec2 " + alias + " = ivec2(" + swizzle(name, components, 2, false) + ");";
			case "ivec3" -> "ivec3 " + alias + " = ivec3(" + swizzle(name, components, 3, false) + ");";
			case "ivec4" -> "ivec4 " + alias + " = ivec4(" + swizzle(name, components, 4, false) + ");";
			default -> throw new IllegalStateException("Got an invalid format for " + name + " (" + dimension.name() + ").");
		};

		tree.put(Place.DECLARATIONS, declaration);
		tree.put(Place.DECLARATIONS, "in ivec" + components + " " + name + ";");
	}

	// Pads the attribute out to the width the pack declared: zero, with one in the fourth slot.
	private static String swizzle(String name, int available, int declared, boolean floating) {
		StringBuilder builder = new StringBuilder();
		for (int i = 0; i < declared; i++) {
			if (i > 0) {
				builder.append(", ");
			}
			if (i < available) {
				builder.append(name).append('.').append("xyzw".charAt(i));
			} else if (i == 3) {
				builder.append(floating ? "1.0" : "1");
			} else {
				builder.append(floating ? "0.0" : "0");
			}
		}
		return builder.toString();
	}

	public static void replaceMidBlock(Shader tree, Parameters parameters) {
		if (parameters.type.glShaderType != ShaderType.VERTEX || !tree.has("at_midBlock")) {
			return;
		}

		Type dimension = removeDeclaration(tree, "at_midBlock");
		tree.replace("at_midBlock", "iris_MidBlock");

		tree.put(Place.DECLARATIONS, switch (dimension == null ? "vec4" : dimension.name()) {
			case "float" -> "float iris_MidBlock = at_midBlock.x * 127.0;";
			case "vec2" -> "vec2 iris_MidBlock = at_midBlock.xy * 127.0;";
			case "vec3" -> "vec3 iris_MidBlock = at_midBlock.xyz * 127.0;";
			case "vec4" -> "vec4 iris_MidBlock = at_midBlock * 127.0;";
			default -> throw new IllegalStateException("Got an invalid format at_midBlock (" + dimension.name() + ").");
		});

		tree.put(Place.DECLARATIONS, "in vec4 at_midBlock;");
	}

	public static void upgradeStorageQualifiers(Shader tree, Parameters parameters) {
		for (Node qualifier : tree.all(Kind.QUALIFIER)) {
			if (qualifier.text().equals("attribute")) {
				qualifier.setText("in");
			} else if (qualifier.text().equals("varying")) {
				qualifier.setText(parameters.type.glShaderType == ShaderType.VERTEX ? "out" : "in");
			}
		}
	}

	public static void transform(Shader tree, Parameters parameters, boolean core) {
		// TODO: What if the shader does gl_PerVertex.gl_FogFragCoord ?

		tree.rename("gl_FogFragCoord", "iris_FogFragCoord");

		// TODO: This doesn't handle geometry shaders... How do we do that?
		if (parameters.type.glShaderType == ShaderType.VERTEX) {
			tree.put(Place.DECLARATIONS, "out float iris_FogFragCoord;");
			tree.begin("iris_FogFragCoord = 0.0f;");
		} else if (parameters.type.glShaderType == ShaderType.FRAGMENT) {
			tree.put(Place.DECLARATIONS, "in float iris_FogFragCoord;");
		}

		if (parameters.type.glShaderType == ShaderType.VERTEX) {
			// TODO: This is incorrect and is just the bare minimum needed for SEUS v11 &
			// Renewed to compile. It works because they don't actually use gl_FrontColor
			// even though they write to it.

			tree.put(Place.DECLARATIONS, "vec4 iris_FrontColor;");
			tree.rename("gl_FrontColor", "iris_FrontColor");
		}

		if (GraphicsBackend.isVulkan() && !(parameters instanceof TextureStageParameters)
			&& parameters.type != PatchShaderType.FRAGMENT && parameters.type != PatchShaderType.COMPUTE) {
			makePositionInvariant(tree, parameters.type);
		}

		if (parameters.type.glShaderType == ShaderType.FRAGMENT) {
			// TODO: Find a way to properly support gl_FragColor
			tree.replace("gl_FragColor", "gl_FragData[0]");

			if (tree.has("gl_TexCoord")) {
				tree.rename("gl_TexCoord", "irs_texCoords");
				tree.put(Place.DECLARATIONS, "in vec4 irs_texCoords[3];");
			}

			if (tree.has("gl_Color")) {
				tree.rename("gl_Color", "irs_Color");
				tree.put(Place.DECLARATIONS, "in vec4 irs_Color;");
			}

			// change gl_FragData[i] to iris_FragDatai
			var indexes = new TreeSet<Long>();
			for (Node element : elements(tree, "gl_FragData")) {
				long index = Literal.integer(element.last());
				indexes.add(index);
				element.replace(Node.name("iris_FragData" + index));
			}
			for (long index : indexes) {
				tree.put(Place.DECLARATIONS, "layout (location = " + index + ") out vec4 iris_FragData" + index + ";");
			}

			// insert alpha test for iris_FragData0 in the fragment shader
			if ((parameters.getAlphaTest() != AlphaTest.ALWAYS && !core) && indexes.contains(0L)) {
				tree.put(Place.DECLARATIONS, "uniform float iris_currentAlphaTest;");
				tree.finish(parameters.getAlphaTest().toExpression("iris_FragData0.a", "iris_currentAlphaTest", "	"));
			}
		}

		if (parameters.type.glShaderType == ShaderType.VERTEX || parameters.type.glShaderType == ShaderType.FRAGMENT) {
			upgradeStorageQualifiers(tree, parameters);
		}

		renameMainTexture(tree);

		// This must be defined and valid in all shader passes, including composite
		// passes. A shader that relies on this behavior is SEUS v11 - it reads
		// gl_Fog.color and breaks if it is not properly defined.
		tree.rename("gl_Fog", "irisInt_Fog");
		if (!(parameters instanceof VanillaParameters)) {
			tree.put(Place.DECLARATIONS, "uniform float iris_FogDensity;",
				"uniform float iris_FogStart;", "uniform float iris_FogEnd;", "uniform vec4 iris_FogColor;",
				"struct iris_FogParameters {" + "vec4 color;" + "float density;" + "float start;" + "float end;" + "float scale;" + "};",
				"iris_FogParameters irisInt_Fog = iris_FogParameters(iris_FogColor, iris_FogDensity, iris_FogStart, iris_FogEnd, 1.0 / (iris_FogEnd - iris_FogStart));");
		}
	}

	// tl;dr of this: in geometry/tessellation, if a `gl_PerVertex` block is declared with `gl_Position`, we need to add `invariant` to that; otherwise, it can be global.
	private static void makePositionInvariant(Shader tree, PatchShaderType stage) {
		for (Node block : tree.named("gl_PerVertex", Kind.INTERFACE)) {
			for (Node members : Glsl.has(block.qualifiers(), "out") ? block.children(Kind.MEMBERS) : List.<Node>of()) {
				if (members.children(Kind.MEMBER).stream().noneMatch(member -> member.text().equals("gl_Position"))) {
					continue;
				}
				if (members.qualifiers() == null) {
					members.addFirst(Node.of(Kind.QUALIFIERS));
				}
				if (!Glsl.has(members.qualifiers(), "invariant")) {
					members.qualifiers().addFirst(Node.of(Kind.QUALIFIER, "invariant"));
				}
				return;
			}
		}

		if (stage == PatchShaderType.TESS_CONTROL) {
			// invariant gl_Position; is apparantly not valid in TCS
			tree.put(Place.TOP, """
				out gl_PerVertex {
					invariant vec4 gl_Position;
					float gl_PointSize;
				 	float gl_ClipDistance[];
				 	float gl_CullDistance[];
				} gl_out[];""");
		} else {
			tree.put(Place.TOP, "invariant gl_Position;");
		}
	}

	// addition: rename all uses of texture and gcolor to gtexture if it's *not*
	// used as a function call.
	// it only does this if they are declared as samplers and makes sure that there
	// is only one sampler declaration.
	private static void renameMainTexture(Shader tree) {
		Node kept = null;
		for (String name : List.of("gcolor", "texture")) {
			Node sampler = loneSampler(tree, name);
			if (sampler == null) {
				continue;
			}
			for (Node use : tree.named(name)) {
				if (use.kind != Kind.CALL && use != sampler) {
					use.setText("gtexture");
				}
			}
			if (kept == null) {
				kept = sampler;
				sampler.setText("gtexture");
			} else {
				Glsl.removeVariable(sampler);
			}
		}
	}

	/** the variable of a sampler when nothing else outside of functions has its name, else null */
	private static Node loneSampler(Shader tree, String name) {
		for (Node use : tree.named(name)) {
			boolean variable = use.kind == Kind.VARIABLE && use.parent().parent() == tree;
			if (variable && isPlainUniform(use.parent()) && Type.isSampler(use.parent().type())) {
				return use;
			}
			if (variable || (use.kind == Kind.INTERFACE || use.kind == Kind.INSTANCE || use.kind == Kind.PROTOTYPE && use.parent() == tree
				|| use.kind == Kind.ID && use.parent().parent() == tree)) {
				return null;
			}
		}
		return null;
	}

	/** true for a declaration with uniform as its only qualifier */
	static boolean isPlainUniform(Node variables) {
		Node qualifiers = variables.qualifiers();
		return qualifiers != null && qualifiers.size() == 1 && qualifiers.first().is(Kind.QUALIFIER, "uniform");
	}

	public static void transformTextureFunctions(Shader tree) {
		renameFunctionCall(tree, "texture2D", "texture");
		renameFunctionCall(tree, "texture3D", "texture");
		renameFunctionCall(tree, "texture2DLod", "textureLod");
		renameFunctionCall(tree, "texture3DLod", "textureLod");
		renameFunctionCall(tree, "texture2DProj", "textureProj");
		renameFunctionCall(tree, "texture3DProj", "textureProj");
		renameFunctionCall(tree, "texture2DGrad", "textureGrad");
		renameFunctionCall(tree, "texture2DGradARB", "textureGrad");
		renameFunctionCall(tree, "texture3DGrad", "textureGrad");
		renameFunctionCall(tree, "texelFetch2D", "texelFetch");
		renameFunctionCall(tree, "texelFetch3D", "texelFetch");
		renameFunctionCall(tree, "textureSize2D", "textureSize");

		renameAndWrapShadow(tree, "shadow2D", "texture");
		renameAndWrapShadow(tree, "shadow2DLod", "textureLod");
	}

	public static void applyIntelHd4000Workaround(Shader tree) {
		// This is a driver bug workaround that seems to be needed on HD 4000 and HD
		// 2500 drivers.
		//
		// Without this, they will see the call to ftransform() without taking into
		// account the fact that we've defined the function ourselves, and thus will
		// allocate attribute location 0 to gl_Vertex since the driver thinks that we
		// are referencing gl_Vertex by calling the compatibility-profile ftransform()
		// function - despite using a core profile shader version where that function
		// does not exist.
		//
		// Then, when we try to bind the attribute locations for our vertex format, the
		// shader will fail to link. By renaming the function, we avoid the driver bug
		// here, since it no longer thinks that we're trying to call the compatibility
		// profile fransform() function.
		//
		// See: https://github.com/IrisShaders/Iris/issues/441
		//
		// Note that this happens after we've added our ftransform function - so that
		// both all the calls and our function are renamed in one go.
		tree.rename("ftransform", "iris_ftransform");
	}

	public static void replaceGlMultiTexCoordBounded(Shader tree, int minimum, int maximum) {
		for (String name : tree.names("gl_MultiTexCoord")) {
			int index = Integer.parseInt(name.substring("gl_MultiTexCoord".length()));
			if (index >= minimum && index <= maximum) {
				tree.replace(name, "vec4(0.0, 0.0, 0.0, 1.0)");
			}
		}
	}

	/** adds a global variable unless the shader has something of that name outside of its functions */
	public static void addIfNotExists(Shader tree, String name, String declaration) {
		if (!tree.declares(name)) {
			tree.put(Place.DECLARATIONS, declaration + " " + name + ";");
		}
	}
}
