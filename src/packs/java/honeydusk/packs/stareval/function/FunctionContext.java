package honeydusk.packs.stareval.function;

import honeydusk.packs.stareval.expression.Expression;

public interface FunctionContext {
	Expression getVariable(String name);

	boolean hasVariable(String name);
}
