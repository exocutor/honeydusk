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
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

public final class Draw {
    private Draw() {}

    // every pipeline made here, in the order it was made
    private static final java.util.List<RenderPipeline> MADE = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static java.util.List<RenderPipeline> made() { return MADE; }

    public static RenderPipeline pipeline(String location, String vertexShader, Identifier fragmentShader, VertexFormat format, boolean quads,
                                          BlendFunction blend, boolean overWorld, boolean fog, boolean textured) {
        return pipeline(location, vertexShader, fragmentShader, format, quads, blend, overWorld, false, fog, textured);
    }

    // for solid things in the world, which hide what is behind them
    public static RenderPipeline solid(String location, String vertexShader, Identifier fragmentShader, VertexFormat format) {
        return pipeline(location, vertexShader, fragmentShader, format, true, BlendFunction.TRANSLUCENT, true, true, true, true);
    }

    private static RenderPipeline pipeline(String location, String vertexShader, Identifier fragmentShader, VertexFormat format, boolean quads,
                                           BlendFunction blend, boolean overWorld, boolean hides, boolean fog, boolean textured) {
        var builder = RenderPipeline.builder()
                .withBindGroupLayout(BindGroupLayouts.GLOBALS)
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS);
        if (fog) builder.withBindGroupLayout(BindGroupLayouts.FOG);
        if (textured) builder.withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER2);
        builder.withLocation(location).withVertexShader(Identifier.parse(vertexShader)).withFragmentShader(fragmentShader)
                .withColorTargetState(blend == null ? ColorTargetState.DEFAULT : new ColorTargetState(blend)).withCull(false)
                .withVertexBinding(0, format).withPrimitiveTopology(quads ? PrimitiveTopology.QUADS : PrimitiveTopology.TRIANGLES);
        if (overWorld) builder.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, hides));
        var made = builder.build();
        MADE.add(made);
        return made;
    }

    public static String device() {
        return RenderSystem.getDevice().getDeviceInfo().name().toLowerCase(java.util.Locale.ROOT);
    }

    // the colour is multiplied and the alpha stays
    public static BlendFunction multiplying() {
        return new BlendFunction(BlendFactor.DST_COLOR, BlendFactor.SRC_COLOR, BlendFactor.ZERO, BlendFactor.ONE);
    }

    public static BufferBuilder builder(ByteBufferBuilder bytes, VertexFormat format, boolean quads) {
        return new BufferBuilder(bytes, quads ? PrimitiveTopology.QUADS : PrimitiveTopology.TRIANGLES, format);
    }

    public static GpuBufferSlice transform(Matrix4f modelView, float red, float green, float blue, float alpha) {
        return RenderSystem.getDynamicUniforms().writeTransform(modelView, new Vector4f(red, green, blue, alpha));
    }

    // a draw with values of its own in the block's offset and texture matrix
    public static GpuBufferSlice transform(Matrix4f modelView, Vector4f color, Vector3f offset, Matrix4f values) {
        return RenderSystem.getDynamicUniforms().writeTransform(modelView, color, offset, values);
    }

    public static void begin(RenderPass pass, RenderPipeline pipeline, GpuBufferSlice transform) {
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transform);
    }

    public static void texture(RenderPass pass, String name, GpuTextureView view, boolean smooth) {
        var sampler = RenderSystem.getSamplerCache().getClampToEdge(smooth ? FilterMode.LINEAR : FilterMode.NEAREST);
        pass.setUniform(name, view, sampler);
    }

    // a picture that repeats past its edges
    public static void tile(RenderPass pass, String name, GpuTextureView view) {
        var sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR);
        pass.setUniform(name, view, sampler);
    }

    public static GpuBuffer buffer(String name, int usage, int size) {
        return RenderSystem.getDevice().createBuffer(() -> name, usage, (long) size);
    }

    public static void triangles(RenderPass pass, GpuBuffer vertices, int vertexSize, int first, int count) {
        pass.setVertexBuffer(0, vertices.slice((long) first * vertexSize, (long) count * vertexSize));
        pass.draw(count, 1, 0, 0);
    }

    public static void quads(RenderPass pass, GpuBuffer vertices, int vertexSize, int quads) { quads(pass, vertices, vertexSize, 0, quads); }

    public static void quads(RenderPass pass, GpuBuffer vertices, int vertexSize, int first, int quads) {
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        int indexCount = quads * 6;
        pass.setIndexBuffer(indices.getBuffer(indexCount), indices.type());
        pass.setVertexBuffer(0, vertices.slice((long) first * 4 * vertexSize, (long) quads * 4 * vertexSize));
        pass.drawIndexed(indexCount, 1, 0, 0, 0);
    }

    public static void mesh(RenderPass pass, GpuBuffer vertices, GpuBuffer indices, int first, int count) {
        pass.setIndexBuffer(indices, IndexType.SHORT);
        pass.setVertexBuffer(0, vertices.slice(0, vertices.size()));
        indexed(pass, first, count);
    }

    public static void indexed(RenderPass pass, int first, int count) {
        pass.drawIndexed(count, 1, first, 0, 0);
    }
}
