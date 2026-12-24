package honeydusk.packs.iris.platform;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

public class IrisFabricHelpers implements IrisPlatformHelpers {
	@Override
	public boolean isModLoaded(String modId) {
		return FabricLoader.getInstance().isModLoaded(modId);
	}

	@Override
	public boolean isDevelopmentEnvironment() {
		return FabricLoader.getInstance().isDevelopmentEnvironment();
	}

	@Override
	public Path getGameDir() {
		return FabricLoader.getInstance().getGameDir();
	}

	@Override
	public Path getConfigDir() {
		return FabricLoader.getInstance().getConfigDir();
	}

	@Override
	public boolean useELS() {
		return false;
	}

}
