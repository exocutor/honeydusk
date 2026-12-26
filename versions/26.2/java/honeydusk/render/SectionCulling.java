package honeydusk.render;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;

public final class SectionCulling {
    private static final ObjectArrayList<RenderSection> SHOWN = new ObjectArrayList<>();

    private SectionCulling() {}

    public static ObjectListIterator<RenderSection> shown(ObjectArrayList<RenderSection> visible) {
        SHOWN.clear();
        var camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
        boolean covering = Cover.ready();
        var hidden = covering ? null : GroundOcclusion.hidden(camera.x, camera.y, camera.z);
        var collector = covering ? null : GroundOcclusion.collector(camera.x, camera.y, camera.z);
        double covered = hidden == null ? 0.0 : GroundOcclusion.reach(visible, camera.x, camera.y, camera.z);
        long signature = 0;
        for (int section = 0; section < visible.size(); section++) {
            var renderSection = visible.get(section);
            var origin = renderSection.getRenderOrigin();
            long place = origin.asLong();
            long bounds = renderSection.getSectionMesh() instanceof SectionBounds.Access measured ? measured.honeydusk$bounds() : SectionBounds.WHOLE;
            signature += (place * 31 + 1) * (bounds + 7);
            int index = renderSection.index;
            if (collector != null) {
                collector.add(place);
                collector.add(bounds);
                collector.add(index);
            }
            if (hidden != null && index < hidden.length && hidden[index] == place && GroundOcclusion.apart(origin, camera.x, camera.y, camera.z) < covered) continue;
            if (covering && !Cover.shows(renderSection)) continue;
            if (FogReach.hides((float) (camera.x - origin.getX()), (float) (camera.y - origin.getY()), (float) (camera.z - origin.getZ()), bounds)) continue;
            SHOWN.add(renderSection);
        }
        GroundOcclusion.frame(signature);
        if (collector != null) GroundOcclusion.trace(collector, camera.x, camera.y, camera.z, signature);
        return SHOWN.listIterator(0);
    }
}