package honeydusk.packs;

import honeydusk.HoneyduskOptions;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

// shader packs of the OptiFine and Iris format, as the settings screen sees them
public final class ShaderPacks {
    // RESTART waits for the game to start again, OTHER leaves packs to an Iris or Sodium that is installed, ABSENT is a game without the part that runs them
    public enum State { OFF, RESTART, OTHER, ABSENT, READY }

    private ShaderPacks() {}

    // whether this build carries the part that runs packs, the settings show their page only then
    public static boolean here() { return PackState.HERE; }

    public static State state() {
        if (!PackState.HERE) return State.ABSENT;
        if (PackState.running) return HoneyduskOptions.shaderPacks() ? State.READY : State.RESTART;
        if (!HoneyduskOptions.shaderPacks()) return State.OFF;
        return PackState.OTHER ? State.OTHER : State.RESTART;
    }

    // the packs that lie in the folder, by file name
    public static List<String> names() { return PackState.runner == null ? List.of() : PackState.runner.names(); }

    // the pack that is worn, or null
    public static String worn() { return PackState.runner == null ? null : PackState.runner.worn(); }

    // puts a pack on at once, null takes it off
    public static void wear(String name) { if (PackState.runner != null) PackState.runner.wear(name); }

    // the pack's own settings, or null where it has none
    public static Screen settings(Screen parent) { return PackState.runner == null ? null : PackState.runner.settings(parent); }

    public static Path folder() {
        return PackState.runner == null ? Minecraft.getInstance().gameDirectory.toPath().resolve("shaderpacks") : PackState.runner.folder();
    }

    // why the last pack could not be put on, in a few words, or null
    public static String trouble() { return PackState.runner == null ? null : PackState.runner.trouble(); }
}
