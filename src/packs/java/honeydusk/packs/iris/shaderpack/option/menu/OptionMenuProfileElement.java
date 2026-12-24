package honeydusk.packs.iris.shaderpack.option.menu;

import honeydusk.packs.iris.Iris;
import honeydusk.packs.iris.shaderpack.option.OptionSet;
import honeydusk.packs.iris.shaderpack.option.ProfileSet;
import honeydusk.packs.iris.shaderpack.option.values.MutableOptionValues;
import honeydusk.packs.iris.shaderpack.option.values.OptionValues;

public class OptionMenuProfileElement extends OptionMenuElement {
	public final ProfileSet profiles;
	public final OptionSet options;

	private final OptionValues packAppliedValues;

	public OptionMenuProfileElement(ProfileSet profiles, OptionSet options, OptionValues packAppliedValues) {
		this.profiles = profiles;
		this.options = options;
		this.packAppliedValues = packAppliedValues;
	}

	/**
	 * @return an {@link OptionValues} that also contains values currently
	 * pending application.
	 */
	public OptionValues getPendingOptionValues() {
		MutableOptionValues values = packAppliedValues.mutableCopy();
		values.addAll(Iris.getShaderPackOptionQueue());

		return values;
	}
}
