package honeydusk.packs.iris.gui.debug;

import honeydusk.packs.iris.Iris;
import honeydusk.packs.iris.gui.option.IrisVideoSettings;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

public class IrisDebugEntry implements DebugScreenEntry {
	@Override
	public void display(DebugScreenDisplayer debugScreenDisplayer, @Nullable Level level, @Nullable LevelChunk levelChunk,
		@Nullable LevelChunk levelChunk2) {
		debugScreenDisplayer.addToGroup(Identifier.fromNamespaceAndPath("honeydusk_packs", "name"),
			"[" + Iris.MODNAME + "] from Iris " + Iris.IRIS_VERSION);

		if (Iris.getIrisConfig().areShadersEnabled()) {
			debugScreenDisplayer.addToGroup(Identifier.fromNamespaceAndPath("honeydusk_packs", "name"),
				"[" + Iris.MODNAME + "] Shaderpack: " + Iris.getCurrentPackName() + (Iris.isFallback() ? " (fallback)" : ""));
			Iris.getCurrentPack().ifPresent(pack -> debugScreenDisplayer.addToGroup(Identifier.fromNamespaceAndPath("honeydusk_packs", "name"),
				"[" + Iris.MODNAME + "] " + pack.getProfileInfo()));
			debugScreenDisplayer.addToGroup(Identifier.fromNamespaceAndPath("honeydusk_packs", "name"),
				"[" + Iris.MODNAME + "] Color space: " + IrisVideoSettings.colorSpace.name());
		} else {
			debugScreenDisplayer.addToGroup(Identifier.fromNamespaceAndPath("honeydusk_packs", "name"), "[" + Iris.MODNAME + "] Shaders are disabled");
		}

	}
}
