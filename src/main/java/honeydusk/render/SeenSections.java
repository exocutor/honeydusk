package honeydusk.render;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import honeydusk.HoneyduskOptions;

public final class SeenSections {
    public interface Mark {
        int honeydusk$listing();

        void honeydusk$listing(int listing);
    }

    private static int listing;
    private static final BlockPos.MutableBlockPos PLACE = new BlockPos.MutableBlockPos();

    private SeenSections() {}

    public static void listed(List<RenderSection> visible) {
        listing++;
        for (int at = 0; at < visible.size(); at++) ((Mark) (Object) visible.get(at)).honeydusk$listing(listing);
    }

    public static boolean hides(Entity entity) {
        if (listing == 0 || !HoneyduskOptions.groundOcclusion()) return false;
        var area = Minecraft.getInstance().levelRenderer.viewArea();
        if (area == null) return false;
        var box = entity.getBoundingBox();
        int lowX = Mth.floor(box.minX - 0.5) >> 4, highX = Mth.floor(box.maxX + 0.5) >> 4;
        int lowY = Mth.floor(box.minY - 0.5) >> 4, highY = Mth.floor(box.maxY + 0.5) >> 4;
        int lowZ = Mth.floor(box.minZ - 0.5) >> 4, highZ = Mth.floor(box.maxZ + 0.5) >> 4;
        if ((highX - lowX + 1) * (highY - lowY + 1) * (highZ - lowZ + 1) > 8) return false;
        for (int x = lowX; x <= highX; x++) {
            for (int y = lowY; y <= highY; y++) {
                for (int z = lowZ; z <= highZ; z++) {
                    var section = area.getRenderSectionAt(PLACE.set(x << 4, y << 4, z << 4));
                    if (section == null || ((Mark) (Object) section).honeydusk$listing() == listing) return false;
                    if (!section.getSectionMesh().hasRenderableLayers()) return false;
                }
            }
        }
        return !entity.isCurrentlyGlowing();
    }
}