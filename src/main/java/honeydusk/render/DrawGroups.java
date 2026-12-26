package honeydusk.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DynamicGpuData.ChunkSectionInfo;
import net.minecraft.client.renderer.DynamicGpuData.IndexedDraw;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.joml.Matrix4fc;

public final class DrawGroups {
    private static final MethodHandle CREATE = constructor();

    // the draws of one layer that share their buffers, without an index buffer the shared one is meant
    public record Group(GpuBuffer vertex, GpuBuffer index, IndexType type, List<IndexedDraw> draws, boolean far) {}

    @FunctionalInterface
    public interface Gatherer {
        int gather(List<ChunkSectionInfo> sections, Map<ChunkSectionLayer, List<Group>> groups);
    }

    // whether the land was last gathered for a card that binds every section by itself
    private static boolean apart;

    // the land made for this frame, until the game hands it on
    private static ChunkSectionsToRender made;

    private DrawGroups() {}

    public static void make(ChunkSectionsToRender land) { made = land; }

    public static boolean made() { return made != null; }

    public static ChunkSectionsToRender take() {
        var land = made;
        made = null;
        return land;
    }

    // the game can change the way it draws the land in play, and the groups kept from the other way are of another kind
    public static void way(boolean separate) {
        if (apart == separate) return;
        apart = separate;
        TerrainBatches.listChanged();
    }

    // the land for a card that binds every section by itself
    public static ChunkSectionsToRender separate(Matrix4fc modelView, boolean ordered, Gatherer gatherer) {
        var groups = new EnumMap<ChunkSectionLayer, List<Group>>(ChunkSectionLayer.class);
        for (var layer : ChunkSectionLayer.values()) groups.put(layer, new ArrayList<>());
        var sections = new ArrayList<ChunkSectionInfo>();
        int largest = gatherer.gather(sections, groups);
        var atlas = Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).textureView();
        var uniforms = RenderSystem.getDynamicUniforms();
        var place = uniforms.writeTerrainTransform(modelView, atlas.getWidth(0), atlas.getHeight(0));
        var places = uniforms.writeChunkSections(sections.toArray(new ChunkSectionInfo[0]));
        if (largest != 0) RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).requestIndexCount(largest);
        return new ChunkSectionsToRender.DrawSeparate(place, SectionRuns.perLayer(groups, ordered), largest, places);
    }

    public static Object create(GpuBuffer vertex, GpuBuffer index, IndexType type, List<IndexedDraw> draws, boolean far) {
        try {
            GpuBufferSlice vertices = FarLand.slice(vertex, far);
            GpuBufferSlice indices = index == null ? null : index.slice();
            return (Object) CREATE.invokeExact(vertices, indices, type, draws);
        } catch (RuntimeException | Error failure) {
            throw failure;
        } catch (Throwable failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static MethodHandle constructor() {
        try {
            var group = Class.forName("net.minecraft.client.renderer.LevelRenderer$ChunkDrawGroup", false,
                    LevelRenderer.class.getClassLoader());
            var constructor = group.getDeclaredConstructor(GpuBufferSlice.class, GpuBufferSlice.class, IndexType.class, List.class);
            constructor.setAccessible(true);
            return MethodHandles.lookup().unreflectConstructor(constructor).asType(MethodType.methodType(Object.class,
                    GpuBufferSlice.class, GpuBufferSlice.class, IndexType.class, List.class));
        } catch (ReflectiveOperationException changed) {
            throw new ExceptionInInitializerError(changed);
        }
    }
}
