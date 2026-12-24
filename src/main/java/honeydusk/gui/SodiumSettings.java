package honeydusk.gui;

import honeydusk.Honeydusk;
import honeydusk.Platform;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;

// Sodium's own settings screen, known by name
public final class SodiumSettings {
    private static Class<?> type;
    private static final MethodHandle OPEN = Platform.SODIUM ? find() : null;

    private SodiumSettings() {}

    private static MethodHandle find() {
        try {
            type = Class.forName("net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen");
            return MethodHandles.publicLookup().findStatic(type, "createScreen", MethodType.methodType(Screen.class, Screen.class));
        } catch (ReflectiveOperationException elsewhere) {
            Honeydusk.LOG.warn("Sodium's settings screen was not found: {}", elsewhere.toString());
            return null;
        }
    }

    // whether the screen is Sodium's and opens from the game's options, not on the way back from a page of its own
    public static boolean opensFromOptions(Screen screen) {
        return OPEN != null && screen != null && screen.getClass() == type && Minecraft.getInstance().gui.screen() instanceof OptionsScreen;
    }

    // Sodium's screen over the given one, null without Sodium
    public static Screen over(Screen parent) {
        if (OPEN == null) return null;
        try {
            return (Screen) OPEN.invokeExact(parent);
        } catch (Throwable failure) {
            Honeydusk.LOG.warn("Sodium's settings screen did not open: {}", failure.toString());
            return null;
        }
    }
}
