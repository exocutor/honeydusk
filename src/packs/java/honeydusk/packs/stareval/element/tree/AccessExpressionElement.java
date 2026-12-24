package honeydusk.packs.stareval.element.tree;

import honeydusk.packs.stareval.element.AccessibleExpressionElement;

public record AccessExpressionElement(AccessibleExpressionElement base, String index) implements AccessibleExpressionElement {


	@Override
	public String toString() {
		return "Access{" + this.base + "[" + this.index + "]}";
	}
}
