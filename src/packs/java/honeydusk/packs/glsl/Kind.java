package honeydusk.packs.glsl;

/**
 * What a node is. The text of a node and its children, in their order, are noted for every kind,
 * a question mark stands for a child that may be missing and a star for any number of them.
 */
public enum Kind {
	/** directives and declarations * */
	SHADER,

	/** text: the whole line */
	DIRECTIVE,
	/** a lone semicolon, outside of functions and in them */
	EMPTY,
	/** PROTOTYPE, BLOCK */
	FUNCTION,
	/** text: name. QUALIFIERS ?, type, PARAMETER * */
	PROTOTYPE(true),
	/** text: name or null. QUALIFIERS ?, type, ARRAY * */
	PARAMETER(true),
	/** QUALIFIERS ?, type, VARIABLE * */
	VARIABLES,
	/** text: name. ARRAY *, value ? */
	VARIABLE(true),
	/** text: name of the block. QUALIFIERS, MEMBERS *, INSTANCE ? */
	INTERFACE(true),
	/** text: name. ARRAY * */
	INSTANCE(true),
	/** text: name or null. MEMBERS *, ARRAY * */
	STRUCT(true),
	/** QUALIFIERS ?, type, MEMBER * */
	MEMBERS,
	/** text: name. ARRAY * */
	MEMBER(true),
	/** qualifiers that stand alone or in front of names. QUALIFIERS, ID * */
	DEFAULTS,
	/** text: highp, mediump or lowp. TYPE */
	PRECISION,

	/** text: name of a type of the language. ARRAY * */
	TYPE,
	/** text: name of a struct. ARRAY * */
	TYPE_NAME(true),
	/** size ? */
	ARRAY,
	/** QUALIFIER and LAYOUT * */
	QUALIFIERS,
	/** text: the word. ID *, only for subroutine */
	QUALIFIER,
	/** text: a name that is neither declared nor used as a value */
	ID(true),
	/** LAYOUT_ID * */
	LAYOUT,
	/** text: name. value ? */
	LAYOUT_ID(true),

	/** text: name */
	NAME(true),
	/** text: a number, true, false or a string as it is written */
	LITERAL,
	/** text: name of the function or struct. arguments * */
	CALL(true),
	/** type, arguments * */
	MAKE,
	/** the array or vector */
	LENGTH,
	/** text: name of the member or the swizzle. value */
	FIELD(true),
	/** array, index */
	INDEX,
	/** text: operator. value */
	PREFIX,
	/** text: operator. value */
	POSTFIX,
	/** value in parentheses */
	GROUP,
	/** text: operator. left, right */
	BINARY,
	/** text: operator. target, value */
	ASSIGN,
	/** condition, then, else */
	CHOICE,
	/** values * */
	COMMA,
	/** values in braces * */
	LIST,

	/** statements * */
	BLOCK,
	/** value */
	EXPRESSION,
	/** condition, statement, statement ? */
	IF,
	/** VARIABLES, EXPRESSION or EMPTY, condition or EMPTY, step or EMPTY, statement */
	FOR,
	/** condition, statement */
	WHILE,
	/** statement, condition */
	DO,
	/** value, BLOCK */
	SWITCH,
	/** value */
	CASE,
	DEFAULT,
	/** value ? */
	RETURN,
	/** text: break, continue, discard and their like */
	JUMP,
	/** text: attribute between double brackets. statement */
	MARKED;

	/** true when a shader keeps the node in its list of names */
	final boolean named;

	Kind() {
		this(false);
	}

	Kind(boolean named) {
		this.named = named;
	}

	public boolean isType() {
		return this == TYPE || this == TYPE_NAME || this == STRUCT;
	}

	public boolean isExpression() {
		return this.compareTo(NAME) >= 0 && this.compareTo(LIST) <= 0;
	}
}
