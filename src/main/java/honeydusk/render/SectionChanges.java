package honeydusk.render;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.util.Util;

public final class SectionChanges {
    private static final ObjectArrayList<RenderSection> NONE = new ObjectArrayList<>(0);
    private static int events, eventsLooked = -1;
    private static int changedSeen, changedTaken;
    private static long begun, room;
    private static boolean late;

    private SectionChanges() {}

    public static void happened() { events++; }

    public static ObjectArrayList<RenderSection> toLookThrough(ObjectArrayList<RenderSection> visible) {
        begun = 0L;
        late = false;
        if (events == eventsLooked && changedSeen == changedTaken) return NONE;
        eventsLooked = events;
        changedSeen = changedTaken = 0;
        return visible;
    }

    public static void seen() { changedSeen++; }

    public static void taken() { changedTaken++; }

    // the blocks around a changed section are copied on the render thread. What a frame has no time for stays changed and comes with the next
    public static boolean inTime() {
        if (late) return false;
        long now = Util.getNanos();
        if (begun == 0L) {
            begun = now;
            room = LandPace.room();
        }
        return !(late = now - begun > room);
    }
}
