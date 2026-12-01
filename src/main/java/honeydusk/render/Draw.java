package honeydusk.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector4f;

public final class Draw {
    private Draw() {}

    // every pipeline made here, in the order it was made
    private static final java.util.List<RenderPipeline> MADE = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static java.util.List<RenderPipeline> made() { return MADE; }

    public static RenderPipeline pipeline(String location, String vertexShader, Identifier fragmentShader, VertexFormat format, boolean quads,
                                          BlendFunction blend, boolean overWorld, boolean fog, boolean textured) {
        var builder = RenderPipeline.builder()
                .withBindGroupLayout(BindGroupLayouts.GLOBALS)
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS);
        if (fog) builder.withBindGroupLayout(BindGroupLayouts.FOG);
        if (textured) builder.withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER2);
        builder.withLocation(location).withVertexShader(vertexShader).withFragmentShader(fragmentShader)
                .withColorTargetState(new ColorTargetState(blend)).withCull(false)
                .withVertexBinding(0, format).withPrimitiveTopology(quads ? PrimitiveTopology.QUADS : PrimitiveTopology.TRIANGLES);
        if (overWorld) builder.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false));
        var made = builder.build();
        MADE.add(made);
        return made;
    }

    public static String device() {
        return RenderSystem.getDevice().getDeviceInfo().name().toLowerCase(java.util.Locale.ROOT);
    }

    public static BlendFunction multiplying() {
        return new BlendFunction(BlendFactor.DST_COLOR, BlendFactor.SRC_COLOR);
    }

    public static BufferBuilder builder(ByteBufferBuilder bytes, VertexFormat format, boolean quads) {
        return new BufferBuilder(bytes, quads ? PrimitiveTopology.QUADS : PrimitiveTopology.TRIANGLES, format);
    }

    public static GpuBufferSlice transform(Matrix4f modelView, float red, float green, float blue, float alpha) {
        return RenderSystem.getDynamicUniforms().writeTransform(modelView, new Vector4f(red, green, blue, alpha));
    }

    public static void begin(RenderPass pass, RenderPipeline pipeline, GpuBufferSlice transform) {
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transform);
    }

    public static void texture(RenderPass pass, String name, GpuTextureView view, boolean smooth) {
        var sampler = RenderSystem.getSamplerCache().getClampToEdge(smooth ? FilterMode.LINEAR : FilterMode.NEAREST);
        pass.setUniform(name, view, sampler);
    }

    public static GpuBuffer buffer(String name, int usage, int size) {
        return RenderSystem.getDevice().createBuffer(() -> name, usage, (long) size);
    }

    public static void triangles(RenderPass pass, GpuBuffer vertices, int vertexSize, int first, int count) {
        pass.setVertexBuffer(0, vertices.slice((long) first * vertexSize, (long) count * vertexSize));
        pass.draw(count, 1, 0, 0);
    }

    public static void quads(RenderPass pass, GpuBuffer vertices, int vertexSize, int quads) {
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        int indexCount = quads * 6;
        pass.setIndexBuffer(indices.getBuffer(indexCount), indices.type());
        pass.setVertexBuffer(0, vertices.slice(0, (long) quads * 4 * vertexSize));
        pass.drawIndexed(indexCount, 1, 0, 0, 0);
    }
}