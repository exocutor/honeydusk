package honeydusk.packs.iris.parsing;

import honeydusk.packs.stareval.Util;
import honeydusk.packs.stareval.expression.Expression;
import honeydusk.packs.stareval.function.AbstractTypedFunction;
import honeydusk.packs.stareval.function.FunctionContext;
import honeydusk.packs.stareval.function.FunctionReturn;
import honeydusk.packs.stareval.function.Type;

import java.util.Arrays;

public class VectorConstructor extends AbstractTypedFunction {

	public VectorConstructor(Type inner, int size) {
		super(new VectorType.ArrayVector(inner, size), Util.make(new Type[size], params -> Arrays.fill(params, inner)));
	}

	@Override
	public VectorType.ArrayVector getReturnType() {
		return (VectorType.ArrayVector) super.getReturnType();
	}

	@Override
	public void evaluateTo(Expression[] params, FunctionContext context, FunctionReturn functionReturn) {
		VectorType.ArrayVector vectorType = this.getReturnType();
		vectorType.map(params, context, functionReturn, (i, p, ctx, fr) -> p[i].evaluateTo(ctx, fr));
	}
}
