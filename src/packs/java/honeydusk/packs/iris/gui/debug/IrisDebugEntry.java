package honeydusk.packs.iris.gui.debug;

import honeydusk.packs.iris.Iris;
import honeydusk.packs.iris.gui.option.IrisVideoSettings;
import honeydusk.packs.land.LightLand;
import net.minecraft.client.gui.components.debug.DebugGroup;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

public class IrisDebugEntry implements DebugScreenEntry {
	private static final DebugGroup GROUP = DebugGroup.Builder.titled("Shader packs").build();
	public static final DebugGroup GROUP_SHADOW = DebugGroup.Builder.titled("Shadows").build();

	@Override
	public void display(DebugScreenDisplayer debugScreenDisplayer, @Nullable Level level, @Nullable LevelChunk levelChunk,
		@Nullable LevelChunk levelChunk2) {
		debugScreenDisplayer.addFactToGroup(GROUP,
			"Version", f -> f.text("from Iris " + Iris.IRIS_VERSION));

		if (Iris.getIrisConfig().areShadersEnabled()) {
			debugScreenDisplayer.addFactToGroup(GROUP,
				"Shader Pack", fact -> fact.text(Iris.getCurrentPackName() + (Iris.isFallback() ? " (fallback)" : "")));
			Iris.getCurrentPack().ifPresent(pack -> debugScreenDisplayer.addFactToGroup(GROUP,
				"Profile", f -> f.text(pack.getProfileInfo())));
			debugScreenDisplayer.addFactToGroup(GROUP,
				"Color Space", f -> f.text(IrisVideoSettings.colorSpace.name()));
			if (level != null) {
				debugScreenDisplayer.addFactToGroup(GROUP_SHADOW, "Land", f -> f.text(LightLand.statistics()));
			}
		} else {
			debugScreenDisplayer.addToGroup(GROUP, "Shaders are disabled");
		}

	}
}
