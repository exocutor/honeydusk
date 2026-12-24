package honeydusk.render;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.client.Minecraft;

// what the frame loop needs of the library that keeps the game's window
public final class WindowLibrary {
    private WindowLibrary() {}

    public static void sleep(long nanos) {
        // a set interrupt flag would let the thread run on without any sleep
        Thread.interrupted();
        LockSupport.parkNanos(nanos);
    }

    // how many pictures a second the window's screen shows, or zero where it does not say
    public static float screenRate() { return Minecraft.getInstance().getWindow().getRefreshRate(); }

    public static void readInput() { RenderSystem.pollEvents(); }
}
