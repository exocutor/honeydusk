package honeydusk.packs.stareval.element.tree;

import honeydusk.packs.stareval.element.ExpressionElement;
import honeydusk.packs.stareval.parser.UnaryOp;

public record UnaryExpressionElement(UnaryOp op, ExpressionElement inner) implements ExpressionElement {


	@Override
	public String toString() {
		return "UnaryExpr{" + this.op + " {" + this.inner + "} }";
	}
}
