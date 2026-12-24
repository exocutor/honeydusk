package honeydusk;

public final class Platform {
    // Sodium draws the land and the creatures itself wherever it is installed
    public static final boolean SODIUM = present("net/caffeinemc/mods/sodium/client/SodiumClientMod.class");
    public static final boolean TERRAIN_RENDERER = !SODIUM && present("honeydusk/render/TerrainBatches.class");
    // Fabric API has a renderer of its own for the blocks of the land
    public static final boolean INDIGO = present("net/fabricmc/fabric/impl/client/indigo/renderer/render/AltModelBlockRendererImpl.class");
    public static final boolean NEOFORGE = present("net/neoforged/fml/common/Mod.class");
    // it shows on the hunger bar what the food in hand gives
    public static final boolean APPLE_SKIN = present("squeek/appleskin/ModConfig.class");

    private static boolean present(String file) { return Platform.class.getClassLoader().getResource(file) != null; }
}
