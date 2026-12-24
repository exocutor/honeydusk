package honeydusk.packs;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;

// where the rest of the mod meets the part that runs shader packs, a build without that part leaves everything here as it is
public final class PackState {
    public interface Runner {
        List<String> names();
        String worn();
        void wear(String name);
        Screen settings(Screen parent);
        Path folder();
        String trouble();
        // the sections in sight, and with them a few that only the light sees, so that those are built as well
        ObjectArrayList<RenderSection> withUnbuilt(ObjectArrayList<RenderSection> visible);
    }

    public static final boolean HERE = found("honeydusk/packs/game.open");
    // another mod that runs packs or draws the terrain keeps this one out
    public static final boolean OTHER = found("net/irisshaders/iris/Iris.class") || found("net/caffeinemc/mods/sodium/client/SodiumClientMod.class");
    // set before the game's classes load, once the mixins of the packs are let in
    public static boolean running;
    // set while a pack draws the world
    public static volatile boolean drawing;
    // set while the land is drawn from the light for the shadow map of a pack
    public static boolean casting;
    public static Runner runner;

    private PackState() {}

    private static boolean found(String file) { return PackState.class.getClassLoader().getResource(file) != null; }
}
