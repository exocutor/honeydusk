package honeydusk.render;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.IndexType;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import net.minecraft.client.renderer.DynamicGpuData.IndexedDraw;
import net.minecraft.client.renderer.LevelRenderer;

public final class DrawGroups {
    private static final MethodHandle CREATE = constructor();

    private DrawGroups() {}

    public static Object create(GpuBuffer vertex, GpuBuffer index, IndexType type, List<IndexedDraw> draws) {
        try {
            GpuBufferSlice vertices = vertex.slice();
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
