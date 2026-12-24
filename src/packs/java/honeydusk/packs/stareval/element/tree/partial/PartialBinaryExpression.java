package honeydusk.packs.stareval.element.tree.partial;

import honeydusk.packs.stareval.element.ExpressionElement;
import honeydusk.packs.stareval.element.PriorityOperatorElement;
import honeydusk.packs.stareval.element.tree.BinaryExpressionElement;
import honeydusk.packs.stareval.parser.BinaryOp;

public class PartialBinaryExpression extends PartialExpression implements PriorityOperatorElement {
	private final ExpressionElement left;
	private final BinaryOp op;

	public PartialBinaryExpression(ExpressionElement left, BinaryOp op) {
		this.left = left;
		this.op = op;
	}

	@Override
	public String toString() {
		return "PartialBinaryExpression{ {" + this.left + "} " + this.op + "}";
	}

	@Override
	public int getPriority() {
		return this.op.priority();
	}

	@Override
	public BinaryExpressionElement resolveWith(ExpressionElement right) {
		return new BinaryExpressionElement(this.op, this.left, right);
	}
}
