// based on Iris, LGPL-3.0, https://github.com/IrisShaders/Iris
package honeydusk.packs.iris.pipeline.transform.transformer;

import honeydusk.packs.glsl.Kind;
import honeydusk.packs.glsl.Literal;
import honeydusk.packs.glsl.Node;
import honeydusk.packs.glsl.Parser;
import honeydusk.packs.glsl.Place;
import honeydusk.packs.glsl.Shader;
import honeydusk.packs.glsl.Type;
import honeydusk.packs.iris.Iris;
import honeydusk.packs.iris.gl.shader.ShaderType;
import honeydusk.packs.iris.pipeline.transform.Glsl;
import honeydusk.packs.iris.pipeline.transform.PatchShaderType;
import honeydusk.packs.iris.pipeline.transform.parameter.Parameters;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class CompatibilityTransformer {
	private static final Logger LOGGER = LogManager.getLogger(CompatibilityTransformer.class);

	private static final Node sildursWaterFract = Parser.expression("fract(worldpos.y + 0.001)");
	private static final ShaderType[] pipeline = {ShaderType.VERTEX, ShaderType.TESSELATION_CONTROL, ShaderType.TESSELATION_EVAL, ShaderType.GEOMETRY, ShaderType.FRAGMENT};
	private static final String tagPrefix = "iris_template_";
	private static final String attachTargetPrefix = "outColor";
	private static final List<String> reservedWords = List.of("texture", "sample");

	public static void transformEach(Shader tree, Parameters parameters) {
		transformHash(tree);
		if (parameters.type == PatchShaderType.VERTEX) {
			boolean replaced = false;
			for (Node call : tree.named("fract", Kind.CALL)) {
				if (call.same(sildursWaterFract)) {
					call.replace(Parser.expression("fract(worldpos.y + 0.01)"));
					replaced = true;
				}
			}
			if (replaced) {
				Iris.logger.warn(
					"Patched fract(worldpos.y + 0.001) to fract(worldpos.y + 0.01) to fix " + "waving water disconnecting from other water blocks; See https://github.com/IrisShaders/Iris/issues/509");
			}
		}

		removeUnreachableFunctions(tree);
		if (removeFalseConstants(tree)) {
			LOGGER.warn("Removed the const keyword from declarations that use const parameters. See debugging.md for more information.");
		}

		// remove empty external declarations
		var empty = tree.children(Kind.EMPTY);
		empty.forEach(Node::remove);
		if (!empty.isEmpty()) {
			LOGGER.warn("Removed empty external declarations (\";\").");
		}

		// rename reserved words within files
		for (String reservedWord : reservedWords) {
			String newName = "iris_renamed_" + reservedWord;
			boolean renamed = false;
			for (Node use : tree.named(reservedWord)) {
				if (use.kind != Kind.CALL && use.kind != Kind.PROTOTYPE) {
					use.setText(newName);
					renamed = true;
				}
			}
			if (renamed) {
				LOGGER.warn("Renamed reserved word \"" + reservedWord + "\" to \"" + newName + "\".");
			}
		}

		moveUnsizedArrays(tree);
	}

	/*
	  Removes const storage qualifier from declarations in functions if they are
	  initialized with const parameters. Const parameters are immutable parameters
	  and can't be used to initialize const declarations because they expect
	  constant, not just immutable, expressions. This varies between drivers and
	  versions. Also removes the const qualifier from declarations that use the
	  identifiers from which the declaration was removed previously.
	  See https://wiki.shaderlabs.org/wiki/Compiler_Behavior_Notes
	 */
	private static boolean removeFalseConstants(Shader tree) {
		Map<Node, Set<String>> constFunctions = new HashMap<>();
		Set<String> processingSet = new HashSet<>();
		for (Node definition : tree.children(Kind.FUNCTION)) {
			// find the const parameters
			Set<String> names = new HashSet<>();
			for (Node parameter : definition.first().children(Kind.PARAMETER)) {
				if (parameter.text() != null && Glsl.has(parameter.qualifiers(), "const")) {
					names.add(parameter.text());
				}
			}
			if (!names.isEmpty()) {
				constFunctions.put(definition, names);
				processingSet.addAll(names);
			}
		}

		// find the reference expressions for the const parameters
		// and check that they are in the right function and are of the right type
		boolean constDeclarationHit = false;
		Deque<String> processingQueue = new ArrayDeque<>(processingSet);
		while (!processingQueue.isEmpty()) {
			String name = processingQueue.poll();
			processingSet.remove(name);
			// since this searches for values, this won't accidentally find
			// the name as the name of a declaration member
			for (Node reference : tree.named(name, Kind.NAME)) {
				Node declaration = reference.up(Kind.VARIABLES);
				Node inDefinition = declaration == null ? null : declaration.up(Kind.FUNCTION);
				Set<String> constIdsInFunction = inDefinition == null ? null : constFunctions.get(inDefinition);
				if (constIdsInFunction == null || !constIdsInFunction.contains(name)) {
					continue;
				}

				Node constQualifier = Glsl.word(declaration.qualifiers(), "const");
				if (constQualifier == null) {
					continue;
				}
				constQualifier.remove();
				constDeclarationHit = true;

				// add all members of the declaration to the list of const parameters to process
				for (Node member : declaration.children(Kind.VARIABLE)) {
					String memberName = member.text();

					// the name may not be the same as the parameter name
					if (constIdsInFunction.contains(memberName)) {
						throw new IllegalArgumentException("Illegal redefinition of const parameter " + name);
					}

					constIdsInFunction.add(memberName);

					// don't add to the queue twice if it's already been added by a different scope
					if (processingSet.add(memberName)) {
						processingQueue.add(memberName);
					}
				}
			}
		}
		return constDeclarationHit;
	}

	// transform that moves unsized array specifiers on struct members from the type
	// to the identifier of a type and init declaration. Some drivers appear to not
	// be able to detect the unsized array if it's on the type.
	private static void moveUnsizedArrays(Shader tree) {
		for (Node members : tree.all(Kind.MEMBERS)) {
			// check if the type specifier has an unsized array specifier
			var arrays = members.type().children(Kind.ARRAY);
			if (arrays.isEmpty() || arrays.stream().anyMatch(array -> !array.isEmpty())) {
				continue;
			}

			arrays.forEach(Node::remove);
			var names = members.children(Kind.MEMBER);
			for (Node member : names) {
				if (!member.isEmpty()) {
					throw new IllegalArgumentException("Member already has an array specifier");
				}
				arrays.forEach(array -> member.add(array.copy()));
			}

			LOGGER.warn("Moved unsized array specifier (of the form []) from the type to each of the the declaration member(s) " + names.stream()
				.map(Node::text).collect(Collectors.joining(", ")) + ". See debugging.md for more information.");
		}
	}

	public static void transformLate(Map<PatchShaderType, Shader> trees) {
		String samplerName = Glsl.uniqueName(trees.values(), "iris_legacySampler");

		for (var tree : trees.values()) {
			tree.rename("sampler", samplerName);
		}

		for (var tree : trees.values()) {
			// fixes miniature
			for (String name : List.of("tanh", "fma", "min3", "max3", "mid3", "round")) {
				boolean declared = tree.named(name, Kind.PROTOTYPE).stream().anyMatch(prototype -> prototype.parent().kind == Kind.FUNCTION);

				if (!declared) {
					continue;
				}

				tree.rename(name, Glsl.uniqueName(List.of(tree), "iris_legacy_" + name));
			}
		}

		trees.forEach((stage, tree) -> {
			removeUnreachableFunctions(tree);
			removeUnusedDeclarations(tree, stage);
			transformConstantDivision(tree);
			initializeLocalScalars(tree);
		});
		removeUnusedVertexOutputs(trees);
	}

	// this is needed for chocapic v6 which uses MORE THAN 128 COMPONENTS IF WE DON'T OPTIMIZE????
	private static void removeUnusedVertexOutputs(Map<PatchShaderType, Shader> trees) {
		var vertex = trees.get(PatchShaderType.VERTEX);
		var fragment = trees.get(PatchShaderType.FRAGMENT);

		if (vertex == null || fragment == null || trees.containsKey(PatchShaderType.TESS_CONTROL) || trees.containsKey(
			PatchShaderType.TESS_EVAL) || trees.containsKey(PatchShaderType.GEOMETRY)) {
			return;
		}

		var inputs = new HashSet<String>();

		for (Node declaration : fragment.children()) {
			if (!Glsl.has(declaration.qualifiers(), "in")) {
				continue;
			}
			if (declaration.kind == Kind.INTERFACE || declaration.kind == Kind.VARIABLES && Glsl.layout(declaration.qualifiers(),
				"location") != null) {
				return;
			}
			declaration.children(Kind.VARIABLE).forEach(variable -> inputs.add(variable.text()));
		}

		for (Node declaration : vertex.children(Kind.VARIABLES)) {
			Node qualifiers = declaration.qualifiers();

			if (!Glsl.has(qualifiers, "out") || Type.of(declaration.type()) == null || Glsl.layout(qualifiers, "location") != null
				|| Glsl.layout(qualifiers, "xfb_buffer") != null || Glsl.layout(qualifiers, "xfb_offset") != null) {
				continue;
			}

			for (Node variable : declaration.children(Kind.VARIABLE)) {
				String name = variable.text();

				if (name.startsWith("gl_") || inputs.contains(name)) {
					continue;
				}

				Node local = Node.of(Kind.VARIABLES, qualifiers.copy(), declaration.type().copy(), variable.copy());
				Glsl.keepPrecision(local.qualifiers());
				declaration.before(local);
				variable.remove();
			}

			if (declaration.child(Kind.VARIABLE) == null) {
				declaration.remove();
			}
		}
	}

	public static void removeUnreachableFunctions(Shader tree) {
		var calls = new HashMap<String, Set<String>>();
		var pending = new ArrayDeque<String>();
		pending.add("main");

		for (Node declaration : tree.children()) {
			for (Node call : declaration.all(Kind.CALL)) {
				if (declaration.kind == Kind.FUNCTION) {
					calls.computeIfAbsent(declaration.first().text(), ignored -> new HashSet<>()).add(call.text());
				} else {
					pending.add(call.text());
				}
			}
		}

		var reachable = new HashSet<String>();

		while (!pending.isEmpty()) {
			String name = pending.removeFirst();

			if (reachable.add(name)) {
				pending.addAll(calls.getOrDefault(name, Set.of()));
			}
		}

		for (Node declaration : tree.children()) {
			Node prototype = declaration.kind == Kind.FUNCTION ? declaration.first() : declaration;
			if (prototype.kind == Kind.PROTOTYPE && !reachable.contains(prototype.text())) {
				declaration.remove();
			}
		}
	}

	private static void removeUnusedDeclarations(Shader tree, PatchShaderType stage) {
		for (Node declaration : tree.children(Kind.VARIABLES)) {
			Node qualifiers = declaration.qualifiers();
			boolean input = stage != PatchShaderType.VERTEX && Glsl.has(qualifiers, "in");
			boolean opaqueUniform = Glsl.has(qualifiers, "uniform") && (Type.isSampler(declaration.type()) || Type.isImage(declaration.type()));

			if (!input && !opaqueUniform) {
				continue;
			}

			for (Node variable : declaration.children(Kind.VARIABLE)) {
				if (!variable.text().startsWith("gl_") && Glsl.references(tree, variable.text()).isEmpty()) {
					variable.remove();
				}
			}

			if (declaration.child(Kind.VARIABLE) == null) {
				declaration.remove();
			}
		}
	}

	// TODO: Remove this if you are reading this past mid-2027
	// This transformer is here to work around a ridiculous bug in spirv-opt that causes some shaders, such as Continuum 2.0 Redux, to just segfault. https://github.com/KhronosGroup/SPIRV-Tools/pull/6936
	private static void transformConstantDivision(Shader tree) {
		for (Node division : tree.all(Kind.BINARY)) {
			if (!division.text().equals("/")) {
				continue;
			}

			Node divisor = division.last();
			boolean negative = false;

			while (divisor.kind == Kind.GROUP || divisor.kind == Kind.PREFIX && "+-".contains(divisor.text())) {
				negative ^= divisor.is(Kind.PREFIX, "-");
				divisor = divisor.first();
			}

			if (!Literal.isFloating(divisor)) {
				continue;
			}

			int bits = Literal.bits(divisor);
			if (bits != 32 && bits != 64) {
				continue;
			}

			double value = Literal.floating(divisor);
			double magnitude = Math.abs(value);
			double reciprocal = 1.0 / value;
			double minimum = bits == 32 ? Float.MIN_NORMAL : Double.MIN_NORMAL;
			double maximum = bits == 32 ? Float.MAX_VALUE : Double.MAX_VALUE;

			if (magnitude < minimum || magnitude > maximum || Math.abs(reciprocal) < minimum || Math.abs(
				reciprocal) > maximum || Math.scalb(1.0, Math.getExponent(magnitude)) != magnitude) {
				continue;
			}

			Node multiplier = Node.literal(reciprocal + (bits == 64 ? "lf" : ""));
			division.last().replace(negative ? Node.of(Kind.PREFIX, "-", multiplier) : multiplier);
			division.setText("*");
		}
	}

	public static void transformConstTranspose(Shader tree) {
		for (Node call : tree.named("transpose", Kind.CALL)) {
			Node variable = call.up(Kind.VARIABLE);
			Node constQualifier = variable == null ? null : Glsl.word(variable.parent().qualifiers(), "const");
			if (constQualifier != null) {
				constQualifier.remove();
			}
		}
	}

	// This replaces the fract(sin(dot(input, vec2Constant)) * largeConstant) which is used to generate a random hash.
	// On NVIDIA Vulkan, this causes all sorts of issues (such as BSL's waving animation breaking), so it's replaced with an integer hash.
	private static void transformHash(Shader tree) {
		boolean replaced = false;
		for (Node call : tree.named("fract", Kind.CALL)) {
			Node input = hashInput(call);
			if (input == null) {
				continue;
			}
			call.replace(Node.of(Kind.CALL, "iris_hash21", input.remove()));
			replaced = true;
		}
		if (replaced) {
			tree.put(Place.DECLARATIONS, """
				float iris_hash21(vec2 p) {
				    uvec2 q = floatBitsToUint(p);
				    uint h = q.x * 3266489917u + q.y;
				    h = h * 747796405u + 2891336453u;
				    h = ((h >> 15u) ^ h) * 277803737u;
				    h = ((h >> 22u) ^ h);
				    return float(h) * (1.0 / 4294967295.0);
				}
				""");
		}
	}

	/** the input of fract(sin(dot(input, vec2(a, b))) * scale) or null */
	private static Node hashInput(Node fract) {
		Node product = fract.size() == 1 ? fract.first() : fract;
		if (!product.is(Kind.BINARY, "*") || !(number(product.last()) > 100.0)) {
			return null;
		}
		Node sine = product.first();
		Node dot = sine.is(Kind.CALL, "sin") && sine.size() == 1 ? sine.first() : sine;
		if (!dot.is(Kind.CALL, "dot") || dot.size() != 2 || dot.last().kind != Kind.MAKE) {
			return null;
		}
		var vector = dot.last().children();
		if (!vector.getFirst().is(Kind.TYPE, "vec2") || !vector.getFirst().isEmpty() || vector.size() < 2 || vector.size() > 3 || vector.stream()
			.skip(1).anyMatch(part -> !Double.isFinite(number(part)))) {
			return null;
		}
		return dot.first();
	}

	private static double number(Node expression) {
		return switch (expression.kind) {
			case LITERAL -> Literal.isFloating(expression) ? Literal.floating(expression)
				: Literal.isInteger(expression) ? Literal.integer(expression) : Double.NaN;
			case GROUP -> number(expression.first());
			case PREFIX -> switch (expression.text()) {
				case "+" -> number(expression.first());
				case "-" -> -number(expression.first());
				default -> Double.NaN;
			};
			default -> Double.NaN;
		};
	}

	public static void initializeGlobals(Shader tree) {
		boolean initialized = false;

		for (Node declaration : tree.children(Kind.VARIABLES)) {
			Node type = declaration.type();
			if (type.kind == Kind.TYPE && Type.of(type) == null || Glsl.hasStorage(declaration.qualifiers())) {
				continue;
			}

			for (Node variable : declaration.children(Kind.VARIABLE)) {
				if (variable.value() == null && !variable.text().startsWith("gl_")) {
					variable.add(Node.of(Kind.LIST));
					initialized = true;
				}
			}
		}

		if (initialized) {
			tree.put(Place.TOP, "#extension GL_EXT_null_initializer : require\n");
		}
	}

	// This fixes SEUS PTGI HRR 2.1 and 3, which have a loose `int x;` that's uninitialized on Vulkan and causes corruption.
	private static void initializeLocalScalars(Shader tree) {
		for (Node declaration : tree.all(Kind.VARIABLES)) {
			Node type = declaration.type();
			if (declaration.parent() == tree || !type.is(Kind.TYPE, "int") && !type.is(Kind.TYPE, "float") || !type.isEmpty() || Glsl.hasStorage(
				declaration.qualifiers())) {
				continue;
			}

			for (Node variable : declaration.children(Kind.VARIABLE)) {
				if (variable.isEmpty() && !variable.text().startsWith("gl_")) {
					variable.add(Node.literal(Type.of(type).zero()));
				}
			}
		}
	}

	/** the statement that gives a variable the value zero */
	private static String zero(String name, Type type) {
		return name + " = " + (type.isScalar() ? type.zero() : type.name() + "(" + type.zero() + ")") + ";";
	}

	private static Node makeQualifierOut(Node qualifiers) {
		for (Node qualifier : qualifiers.children()) {
			if (qualifier.is(Kind.QUALIFIER, "in")) {
				qualifier.setText("out");
			}
		}
		return qualifiers;
	}

	/** the global numbers with a qualifier */
	private static List<Node> numbers(Shader tree, String qualifier) {
		var list = tree.children(Kind.VARIABLES);
		list.removeIf(declaration -> !Glsl.has(declaration.qualifiers(), qualifier) || Type.of(declaration.type()) == null);
		return list;
	}

	// does transformations that require cross-shader type data
	public static void transformGrouped(Map<PatchShaderType, Shader> trees, Parameters parameters) {
		/*
		  find attributes that are declared as "in" in geometry or fragment but not
		  declared as "out" in the previous stage. The missing "out" declarations for
		  these attributes are added and initialized.

		  It doesn't bother with array specifiers because they are only legal in
		  geometry shaders, but then also only as an in declaration. The out
		  declaration in the vertex shader is still just a single value. Missing out
		  declarations in the geometry shader are also just normal.

		  TODO:
		  - fix issues where Iris' own declarations are detected and patched like
		  iris_FogFragCoord if there are geometry shaders present
		  - improved geometry shader support? They use funky declarations
		 */
		ShaderType prevType = null;
		for (ShaderType type : pipeline) {
			PatchShaderType currentType = PatchShaderType.fromGlShaderType(type)[0];
			Shader currentTree = trees.get(currentType);
			if (currentTree == null) {
				continue;
			}

			// if the current type has sources but the previous one doesn't, set the
			// previous one and continue
			if (prevType == null) {
				prevType = type;
				continue;
			}

			Shader prevTree = trees.get(PatchShaderType.fromGlShaderType(prevType)[0]);

			// test if the prefix tag is used for some reason
			if (!prevTree.names(tagPrefix).isEmpty()) {
				LOGGER.warn("The prefix tag " + tagPrefix + " is used in the shader, bailing compatibility transformation.");
				return;
			}

			connect(prevTree, currentTree, parameters, prevType, type);
			prevType = type;
		}
	}

	private static void connect(Shader prevTree, Shader currentTree, Parameters parameters, ShaderType prevType, ShaderType type) {
		// find out declarations, null for those that need no further care
		Map<String, Node> outDeclarations = new HashMap<>();
		for (Node declaration : numbers(prevTree, "out")) {
			for (Node member : declaration.children(Kind.VARIABLE)) {
				if (!member.text().startsWith("gl_")) {
					outDeclarations.put(member.text(), member);
				}
			}
		}

		// add out declarations that are missing for in declarations
		for (Node declaration : numbers(currentTree, "in")) {
			Node inSpecifier = declaration.type();
			Type inType = Type.of(inSpecifier);

			for (Node inMember : declaration.children(Kind.VARIABLE)) {
				String name = inMember.text();
				if (name.startsWith("gl_")) {
					continue;
				}

				// patch missing declarations with an initialization
				if (!outDeclarations.containsKey(name)) {
					// make sure the declared in is actually used
					if (currentTree.named(name, Kind.NAME).isEmpty()) {
						continue;
					}

					// insert the new out declaration but copy over the type qualifiers, except for
					// the in/out qualifier
					prevTree.put(Place.DECLARATIONS,
						Node.of(Kind.VARIABLES, makeQualifierOut(declaration.qualifiers().copy()), inSpecifier.copy(), Node.of(Kind.VARIABLE, name)));

					// add the initializer to the main function
					prevTree.begin(zero(name, inType));

					// update out declarations to prevent duplicates
					outDeclarations.put(name, null);

					LOGGER.warn(
						"The in declaration '" + name + "' in the " + parameters.name + " " + type.name() + " shader is missing a corresponding out declaration in the previous stage " + prevType.name() + " and has been compatibility-patched. See debugging.md for more information.");
					continue;
				}

				// there is an out declaration for this in declaration, check if the types match
				Node outMember = outDeclarations.get(name);

				// skip newly inserted out declarations
				if (outMember == null) {
					continue;
				}

				Node outDeclaration = outMember.parent();
				Node outSpecifier = outDeclaration.type();
				Type outType = Type.of(outSpecifier);

				// check if the out declaration is an array-type, if so, skip it.
				// this only checks the out declaration because it's the one that when it's an
				// array type means that both declarations are arrays and we're not just in the
				// case of a geometry shader where the in declaration is an array and the out
				// declaration is not
				if (!outSpecifier.isEmpty()) {
					LOGGER.warn(
						"The out declaration '" + name + "' in the " + parameters.name + " " + prevType.name() + " shader that has a missing corresponding in declaration in the next stage " + type.name() + " has an array type and could not be compatibility-patched. See debugging.md for more information.");
					continue;
				}

				// skip if the type matches, nothing has to be done
				if (inType.equals(outType)) {
					// if the types match but it's never assigned a value,
					// an initialization is added
					if (prevTree.named(name).size() > 1) {
						continue;
					}

					// add an initialization statement for this declaration
					prevTree.begin(zero(name, inType));
					outDeclarations.put(name, null);

					LOGGER.warn(
						"The in declaration '" + name + "' in the " + parameters.name + " " + type.name() + " shader that is never assigned to in the previous stage " + prevType.name() + " has been compatibility-patched by adding an initialization for it. See debugging.md for more information.");
					continue;
				}

				// bail and warn on mismatching dimensionality
				if (outType.isMatrix() != inType.isMatrix()) {
					LOGGER.warn(
						"The in declaration '" + name + "' in the " + parameters.name + " " + type.name() + " shader has a mismatching dimensionality (scalar/vector/matrix) with the out declaration in the previous stage " + prevType.name() + " and could not be compatibility-patched. See debugging.md for more information.");
					continue;
				}

				castOutput(prevTree, outMember, inSpecifier, outType.rows() < inType.rows() && !outType.isMatrix());

				// don't do the patch twice
				outDeclarations.put(name, null);

				LOGGER.warn(
					"The out declaration '" + name + "' in the " + parameters.name + " " + prevType.name() + " shader has a different type " + outType.name() + " than the corresponding in declaration of type " + inType.name() + " in the following stage " + type.name() + " and has been compatibility-patched. See debugging.md for more information.");
			}
		}
	}

	/** gives an output another type, the shader keeps writing to a global variable of the type it knows */
	private static void castOutput(Shader tree, Node output, Node specifier, boolean fill) {
		String name = output.text();
		String newName = tagPrefix + name;
		Node declaration = output.parent();

		// everything but the output itself moves to the new name
		tree.rename(name, newName);
		output.setText(name);

		// add a global variable with the new name and the old type
		Node variable = Node.of(Kind.VARIABLES, declaration.type().copy(), Node.of(Kind.VARIABLE, newName));

		// move the declaration member out of the declaration in case there is more than
		// one member to avoid changing the other member's type as well.
		if (declaration.children(Kind.VARIABLE).size() > 1) {
			Node qualifiers = makeQualifierOut(declaration.qualifiers().copy());
			tree.put(Place.DECLARATIONS, Node.of(Kind.VARIABLES, qualifiers, specifier.copy(), output.remove()));
		} else {
			// make the out declaration use the same type as the fragment shader
			declaration.type().replace(specifier.copy());
		}
		tree.put(Place.DECLARATIONS, variable);

		// insert a statement at the end of the main function that sets the value of the
		// out declaration to the value of the global variable and does a type cast
		tree.finish(name + " = " + specifier + "(" + newName + (fill ? ", vec4(0)" : "") + ");");
	}

	public static void transformFragmentCore(Shader tree) {
		// do layout attachment (attaches a location(layout = 4) to the out declaration
		// outColor4 for example)
		var attached = new ArrayList<Node>();
		for (Node declaration : numbers(tree, "out")) {
			Node qualifiers = declaration.qualifiers();
			if (qualifiers.child(Kind.LAYOUT) != null) {
				continue;
			}

			for (Node member : declaration.children(Kind.VARIABLE)) {
				String name = member.text();
				String number = name.startsWith(attachTargetPrefix) ? name.substring(attachTargetPrefix.length()) : "";
				if (!number.matches("0*[0-7]")) {
					continue;
				}

				Node own = qualifiers.copy();
				own.add(Node.of(Kind.LAYOUT, Node.of(Kind.LAYOUT_ID, "location", Node.literal(String.valueOf(Integer.parseInt(number))))));
				attached.add(Node.of(Kind.VARIABLES, own, declaration.type().copy(), member.remove()));
			}

			if (declaration.child(Kind.VARIABLE) == null) {
				declaration.remove();
			}
		}
		tree.put(Place.DECLARATIONS, attached);
	}
}
