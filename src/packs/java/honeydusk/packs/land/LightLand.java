package honeydusk.packs.land;

import honeydusk.packs.iris.shadows.frustum.SectionFilter;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Matrix4fc;

// the sections the light sees, for the shadow map of a pack
public final class LightLand {
    // how many sections that only the light sees are looked at for building in a frame
    private static final int LOOKED_EACH_FRAME = 16;
    private static final ObjectArrayList<RenderSection> UNBUILT = new ObjectArrayList<>();
    private static int looked, seen;

    private LightLand() {}

    // fills the renderer's list with what stands between the light and the land in sight
    public static void gather(LevelRenderer renderer, Frustum frustum) {
        var into = renderer.visibleSections();
        into.clear();
        UNBUILT.clear();
        var area = renderer.viewArea();
        if (area == null || !(frustum instanceof SectionFilter filter)) return;
        for (RenderSection section : area.sections) {
            var origin = section.getRenderOrigin();
            if (!filter.seesSection(origin.getX(), origin.getY(), origin.getZ())) continue;
            var mesh = section.getSectionMesh();
            if (mesh == CompiledSectionMesh.UNCOMPILED) UNBUILT.add(section);
            else if (mesh != CompiledSectionMesh.EMPTY) into.add(section);
        }
        seen = into.size();
    }

    public static ObjectArrayList<RenderSection> withUnbuilt(ObjectArrayList<RenderSection> visible) {
        if (UNBUILT.isEmpty()) return visible;
        int count = Math.min(LOOKED_EACH_FRAME, UNBUILT.size());
        var both = new ObjectArrayList<RenderSection>(visible.size() + count);
        both.addAll(visible);
        for (int each = 0; each < count; each++) {
            looked = (looked + 1) % UNBUILT.size();
            both.add(UNBUILT.get(looked));
        }
        return both;
    }

    public static ChunkSectionsToRender draws(LevelRenderer renderer, Matrix4fc view) {
        return LandFormat.together() ? renderer.prepareChunkRendersIndirect(view, false) : renderer.prepareChunkRenders(view, false);
    }

    public static void extractBlockEntities(LevelRenderer renderer, float partial, boolean lightsOnly, List<BlockEntityRenderState> into) {
        for (RenderSection section : renderer.visibleSections()) {
            for (BlockEntity entity : section.getSectionMesh().getRenderableBlockEntities()) extract(renderer, entity, partial, lightsOnly, false, into);
        }
        for (BlockEntity entity : Minecraft.getInstance().level.getGloballyRenderedBlockEntities()) {
            if (!entity.isRemoved()) extract(renderer, entity, partial, lightsOnly, true, into);
        }
    }

    private static void extract(LevelRenderer renderer, BlockEntity entity, float partial, boolean lightsOnly, boolean everywhere,
                                List<BlockEntityRenderState> into) {
        if (lightsOnly && entity.getBlockState().getLightEmission() == 0) return;
        var state = renderer.blockEntityRenderDispatcher().tryExtractRenderState(entity, partial, null, everywhere);
        if (state != null) into.add(state);
    }


    public static String statistics() { return "sections " + seen + ", waiting " + UNBUILT.size(); }

    public static void forget() {
        UNBUILT.clear();
        seen = 0;
    }
}
