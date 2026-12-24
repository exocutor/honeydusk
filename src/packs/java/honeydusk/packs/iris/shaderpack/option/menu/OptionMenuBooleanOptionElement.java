package honeydusk.packs.iris.shaderpack.option.menu;

import honeydusk.packs.iris.shaderpack.option.BooleanOption;
import honeydusk.packs.iris.shaderpack.option.values.OptionValues;
import honeydusk.packs.iris.shaderpack.properties.ShaderProperties;

public class OptionMenuBooleanOptionElement extends OptionMenuOptionElement {
	public final BooleanOption option;

	public OptionMenuBooleanOptionElement(String elementString, OptionMenuContainer container, ShaderProperties shaderProperties,
		OptionValues values, BooleanOption option) {
		super(elementString, container, shaderProperties, values);
		this.option = option;
	}
}
