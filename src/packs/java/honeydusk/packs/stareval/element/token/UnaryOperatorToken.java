package honeydusk.packs.stareval.element.token;

import honeydusk.packs.stareval.element.ExpressionElement;
import honeydusk.packs.stareval.element.PriorityOperatorElement;
import honeydusk.packs.stareval.element.tree.UnaryExpressionElement;
import honeydusk.packs.stareval.parser.UnaryOp;

public class UnaryOperatorToken extends Token implements PriorityOperatorElement {
	private final UnaryOp op;

	public UnaryOperatorToken(UnaryOp op) {
		this.op = op;
	}

	@Override
	public String toString() {
		return "UnaryOp{" + this.op + "}";
	}

	@Override
	public int getPriority() {
		return -1;
	}

	@Override
	public UnaryExpressionElement resolveWith(ExpressionElement right) {
		return new UnaryExpressionElement(this.op, right);
	}
}
