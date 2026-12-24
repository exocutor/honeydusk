package honeydusk.packs.stareval.element.tree;

import honeydusk.packs.stareval.element.ExpressionElement;
import honeydusk.packs.stareval.parser.BinaryOp;

public record BinaryExpressionElement(BinaryOp op, ExpressionElement left, ExpressionElement right) implements ExpressionElement {


	@Override
	public String toString() {
		return "BinaryExpr{ {" + this.left + "} " + this.op + " {" + this.right + "} }";
	}
}
