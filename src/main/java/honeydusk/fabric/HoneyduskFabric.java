package honeydusk.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import honeydusk.Honeydusk;

public final class HoneyduskFabric implements ClientModInitializer {
    @Override public void onInitializeClient() {
        Honeydusk.start(FabricLoader.getInstance().getConfigDir());
    }
}
