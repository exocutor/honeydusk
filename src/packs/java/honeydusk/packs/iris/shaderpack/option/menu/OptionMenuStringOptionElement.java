package honeydusk.packs.iris.shaderpack.option.menu;

import honeydusk.packs.iris.shaderpack.option.StringOption;
import honeydusk.packs.iris.shaderpack.option.values.OptionValues;
import honeydusk.packs.iris.shaderpack.properties.ShaderProperties;

public class OptionMenuStringOptionElement extends OptionMenuOptionElement {
	public final StringOption option;

	public OptionMenuStringOptionElement(String elementString, OptionMenuContainer container, ShaderProperties shaderProperties,
		OptionValues values, StringOption option) {
		super(elementString, container, shaderProperties, values);
		this.option = option;
	}
}
