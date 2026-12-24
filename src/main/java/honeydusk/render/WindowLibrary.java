package honeydusk.render;

import honeydusk.mixin.MouseEventInvoker;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLEvents;
import org.lwjgl.sdl.SDLTimer;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.sdl.SDL_Event;

// what the frame loop needs of the library that keeps the game's window
public final class WindowLibrary {
    private static final int ROOM = 64;
    private static SDL_Event.Buffer events;

    private WindowLibrary() {}

    public static void sleep(long nanos) { SDLTimer.SDL_DelayNS(nanos); }

    // how many pictures a second the window's screen shows, or zero where it does not say
    public static float screenRate() {
        var mode = SDLVideo.SDL_GetCurrentDisplayMode(SDLVideo.SDL_GetDisplayForWindow(Minecraft.getInstance().getWindow().handle()));
        return mode == null ? 0.0f : mode.refresh_rate();
    }

    // hands the game the mouse movements at the head of the line, those behind a key or a button wait for their turn
    public static boolean readMouse(MouseEventInvoker reader) {
        if (events == null) events = SDL_Event.create(ROOM);
        SDLEvents.SDL_PumpEvents();
        boolean moved = false;
        while (true) {
            int waiting = SDLEvents.SDL_PeepEvents(events.clear(), SDLEvents.SDL_PEEKEVENT, SDLEvents.SDL_EVENT_FIRST, SDLEvents.SDL_EVENT_LAST), moves = 0;
            while (moves < waiting && events.get(moves).type() == SDLEvents.SDL_EVENT_MOUSE_MOTION) moves++;
            if (moves == 0) return moved;
            moves = SDLEvents.SDL_PeepEvents(events.limit(moves), SDLEvents.SDL_GETEVENT, SDLEvents.SDL_EVENT_MOUSE_MOTION, SDLEvents.SDL_EVENT_MOUSE_MOTION);
            for (int at = 0; at < moves; at++) reader.honeydusk$moved(events.get(at));
            moved = true;
            if (moves < ROOM) return true;
        }
    }
}
