package honeydusk.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexFormat;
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
                .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                .withUniform("Projection", UniformType.UNIFORM_BUFFER);
        if (fog) builder.withUniform("Fog", UniformType.UNIFORM_BUFFER);
        if (textured) builder.withSampler("Sampler0").withSampler("Sampler2");
        builder.withLocation(location).withVertexShader(Identifier.parse(vertexShader)).withFragmentShader(fragmentShader)
                .withColorTargetState(blend == null ? ColorTargetState.DEFAULT : new ColorTargetState(blend)).withCull(false)
                .withVertexFormat(format, quads ? VertexFormat.Mode.QUADS : VertexFormat.Mode.TRIANGLES);
        if (overWorld) builder.withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, hides));
        var made = builder.build();
        MADE.add(made);
        return made;
    }

    public static String device() {
        return RenderSystem.getDevice().getRenderer().toLowerCase(java.util.Locale.ROOT);
    }

    // the colour is multiplied and the alpha stays
    public static BlendFunction multiplying() {
        return new BlendFunction(SourceFactor.DST_COLOR, DestFactor.SRC_COLOR, SourceFactor.ZERO, DestFactor.ONE);
    }

    public static BufferBuilder builder(ByteBufferBuilder bytes, VertexFormat format, boolean quads) {
        return new BufferBuilder(bytes, quads ? VertexFormat.Mode.QUADS : VertexFormat.Mode.TRIANGLES, format);
    }

    public static GpuBufferSlice transform(Matrix4f modelView, float red, float green, float blue, float alpha) {
        return RenderSystem.getDynamicUniforms().writeTransform(modelView, new Vector4f(red, green, blue, alpha), new Vector3f(), new Matrix4f());
    }

    // a draw with values of its own in the block's offset and texture matrix
    public static GpuBufferSlice transform(Matrix4f modelView, Vector4f color, Vector3f offset, Matrix4f values) {
        return RenderSystem.getDynamicUniforms().writeTransform(modelView, color, offset, values);
    }

    public static void begin(RenderPass pass, RenderPipeline pipeline, GpuBufferSlice transform) {
        pass.setPipeline(pipeline);
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transform);
    }

    public static void texture(RenderPass pass, String name, GpuTextureView view, boolean smooth) {
        pass.bindTexture(name, view, RenderSystem.getSamplerCache().getClampToEdge(smooth ? FilterMode.LINEAR : FilterMode.NEAREST));
    }

    // a picture that repeats past its edges
    public static void tile(RenderPass pass, String name, GpuTextureView view) {
        pass.bindTexture(name, view, RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR));
    }

    public static GpuBuffer buffer(String name, int usage, int size) {
        return RenderSystem.getDevice().createBuffer(() -> name, usage, (long) size);
    }

    public static void triangles(RenderPass pass, GpuBuffer vertices, int vertexSize, int first, int count) {
        pass.setVertexBuffer(0, vertices);
        pass.draw(first, count);
    }

    public static void quads(RenderPass pass, GpuBuffer vertices, int vertexSize, int quads) { quads(pass, vertices, vertexSize, 0, quads); }

    public static void quads(RenderPass pass, GpuBuffer vertices, int vertexSize, int first, int quads) {
        var indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        int indexCount = quads * 6;
        pass.setVertexBuffer(0, vertices);
        pass.setIndexBuffer(indices.getBuffer((first + quads) * 6), indices.type());
        pass.drawIndexed(0, first * 6, indexCount, 1);
    }

    public static void mesh(RenderPass pass, GpuBuffer vertices, GpuBuffer indices, int first, int count) {
        pass.setIndexBuffer(indices, VertexFormat.IndexType.SHORT);
        pass.setVertexBuffer(0, vertices);
        indexed(pass, first, count);
    }

    public static void indexed(RenderPass pass, int first, int count) {
        pass.drawIndexed(0, first, count, 1);
    }
}
