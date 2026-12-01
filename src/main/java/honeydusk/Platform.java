package honeydusk;

public final class Platform {
    public static final boolean TERRAIN_RENDERER = Platform.class.getClassLoader()
            .getResource("honeydusk/render/TerrainBatches.class") != null;
    public static final boolean NEOFORGE = Platform.class.getClassLoader()
            .getResource("net/neoforged/fml/common/Mod.class") != null;
}
