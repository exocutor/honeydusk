package honeydusk.visuals;

/** Leave fog distances to Minecraft and Distant Horizons when the latter is installed. */
public final class DistantHorizonsFog {
    private DistantHorizonsFog() {}

    private static final class Detection {
        static final boolean INSTALLED = detect();

        private static boolean detect() {
            try {
                Class<?> loader = Class.forName("net.neoforged.fml.ModList");
                Object list = loader.getMethod("get").invoke(null);
                if (Boolean.TRUE.equals(loader.getMethod("isLoaded", String.class).invoke(list, "distanthorizons"))) return true;
            } catch (ReflectiveOperationException | LinkageError ignored) {
            }
            try {
                Class<?> loader = Class.forName("net.fabricmc.loader.api.FabricLoader");
                Object instance = loader.getMethod("getInstance").invoke(null);
                return Boolean.TRUE.equals(loader.getMethod("isModLoaded", String.class).invoke(instance, "distanthorizons"));
            } catch (ReflectiveOperationException | LinkageError ignored) {
                return false;
            }
        }
    }

    public static boolean installed() { return Detection.INSTALLED; }
}
