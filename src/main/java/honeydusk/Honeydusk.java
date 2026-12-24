package honeydusk;

import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Honeydusk {
    public static final Logger LOG = LoggerFactory.getLogger("Honeydusk");
    private static volatile Path configDirectory = Path.of("config");

    private Honeydusk() {}

    public static void start(Path configDirectory) {
        Honeydusk.configDirectory = configDirectory;
        if (Platform.SODIUM) LOG.info("Sodium draws the land and the creatures, Honeydusk adds its effects and its interface");
        LOG.info("Honeydusk renderer: terrain batching {}, face culling {}, leaf culling {}, dynamic lights {}",
                state(HoneyduskOptions.terrainBatching()), state(HoneyduskOptions.faceCulling()),
                state(HoneyduskOptions.leafCulling()), state(HoneyduskOptions.dynamicLights()));
    }

    public static Path configDirectory() { return configDirectory; }

    private static String state(boolean on) { return on ? "on" : "off"; }
}
