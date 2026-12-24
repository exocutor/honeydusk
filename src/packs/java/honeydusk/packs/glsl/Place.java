package honeydusk.packs.glsl;

/** where a shader takes added declarations */
public enum Place {
	/** right behind the version */
	TOP,
	/** in front of the first declaration, behind the directives at the top */
	DECLARATIONS,
	/** in front of the first function with a body */
	FUNCTIONS,
	END
}
