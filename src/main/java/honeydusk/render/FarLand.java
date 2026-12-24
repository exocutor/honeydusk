package honeydusk.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import honeydusk.light.DynamicLights;
import honeydusk.packs.PackState;
import honeydusk.visuals.Gusts;
import honeydusk.visuals.SunShadows;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;

// land beyond the wind, the carried lights and the shadows is drawn by a short program of the same shaders
public final class FarLand {
    // set in the shaders, which leave out all that only land near by can show
    public static final String FLAG = "HONEYDUSK_FAR";
    private static final double SPARE = 2.0;
    private static final Map<RenderPipeline, RenderPipeline> SHORT = new IdentityHashMap<>();
    // a far group is told by the slice it holds, one for each buffer
    private static final Map<GpuBuffer, GpuBufferSlice> SLICES = new IdentityHashMap<>();
    private static RenderPipeline near;
    private static boolean turned;

    private FarLand() {}

    // how far from the camera anything but the haze touches the land, squared, below zero when nothing does
    static double reachSquared() {
        // a shader pack has one program for all land
        if (PackState.drawing) return Double.MAX_VALUE;
        float reach = Math.max(Gusts.reach(), SunShadows.reach()), lights = DynamicLights.reach();
        // the lights move with every frame, so theirs goes in steps
        if (lights > 0.0f) reach = Math.max(reach, (float) Math.ceil(lights / 16.0f) * 16.0f);
        return reach <= 0.0f ? -1.0 : (reach + SPARE) * (reach + SPARE);
    }

    static boolean beyond(BlockPos section, int blockX, int blockY, int blockZ, double reachSquared) {
        double x = off(blockX - section.getX()), y = off(blockY - section.getY()), z = off(blockZ - section.getZ());
        return x * x + y * y + z * z > reachSquared;
    }

    private static double off(int inside) { return inside < 0 ? -inside : Math.max(0, inside - 15); }

    static GpuBufferSlice slice(GpuBuffer vertex, boolean far) {
        if (!far) return vertex.slice();
        var slice = SLICES.get(vertex);
        if (slice == null) {
            SLICES.keySet().removeIf(GpuBuffer::isClosed);
            SLICES.put(vertex, slice = vertex.slice());
        }
        return slice;
    }

    public static boolean far(GpuBufferSlice slice) { return SLICES.get(slice.buffer()) == slice; }

    // the pipeline the game has just chosen for a layer
    public static RenderPipeline chosen(RenderPipeline pipeline) {
        near = pipeline;
        turned = false;
        return pipeline;
    }

    public static void turn(RenderPass pass, boolean far) {
        if (far == turned || near == null) return;
        turned = far;
        var pipeline = far ? of(near) : near;
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
    }

    public static synchronized RenderPipeline of(RenderPipeline pipeline) { return SHORT.computeIfAbsent(pipeline, known -> PipelineCopy.with(known, FLAG, "_far")); }
}
