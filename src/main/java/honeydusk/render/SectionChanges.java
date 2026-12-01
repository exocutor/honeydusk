package honeydusk.render;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;

public final class SectionChanges {
    private static final ObjectArrayList<RenderSection> NONE = new ObjectArrayList<>(0);
    private static int events, eventsLooked = -1;
    private static int changedSeen, changedTaken;

    private SectionChanges() {}

    public static void happened() { events++; }

    public static ObjectArrayList<RenderSection> toLookThrough(ObjectArrayList<RenderSection> visible) {
        if (events == eventsLooked && changedSeen == changedTaken) return NONE;
        eventsLooked = events;
        changedSeen = changedTaken = 0;
        return visible;
    }

    public static void seen() { changedSeen++; }

    public static void taken() { changedTaken++; }
}