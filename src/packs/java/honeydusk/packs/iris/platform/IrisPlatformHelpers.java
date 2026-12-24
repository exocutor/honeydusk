package honeydusk.packs.iris.platform;


import honeydusk.Platform;
import java.nio.file.Path;

public interface IrisPlatformHelpers {
	IrisPlatformHelpers INSTANCE = Platform.NEOFORGE ? new IrisForgeHelpers() : new IrisFabricHelpers();

	static IrisPlatformHelpers getInstance() {
		return INSTANCE;
	}

	boolean isModLoaded(String modId);

	boolean isDevelopmentEnvironment();

	Path getGameDir();

	Path getConfigDir();

	boolean useELS();

}
