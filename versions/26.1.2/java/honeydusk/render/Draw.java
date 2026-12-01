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
        var builder = RenderPipeline.builder()
                .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                .withUniform("Projection", UniformType.UNIFORM_BUFFER);
        if (fog) builder.withUniform("Fog", UniformType.UNIFORM_BUFFER);
        if (textured) builder.withSampler("Sampler0").withSampler("Sampler2");
        builder.withLocation(location).withVertexShader(vertexShader).withFragmentShader(fragmentShader)
                .withColorTargetState(new ColorTargetState(blend)).withCull(false)
                .withVertexFormat(format, quads ? VertexFormat.Mode.QUADS : VertexFormat.Mode.TRIANGLES);
        if (overWorld) builder.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false));
        var made = builder.build();
        MADE.add(made);
        return made;
    }

    public static String device() {
        return RenderSystem.getDevice().getRenderer().toLowerCase(java.util.Locale.ROOT);
    }

    public static BlendFunction multiplying() {
        return new BlendFunction(SourceFactor.DST_COLOR, DestFactor.SRC_COLOR);
    }

    public static BufferBuilder builder(ByteBufferBuilder bytes, VertexFormat format, boolean quads) {
        return new BufferBuilder(bytes, quads ? VertexFormat.Mode.QUADS : VertexFormat.Mode.TRIANGLES, format);
    }

    public static GpuBufferSlice transform(Matrix4f modelView, float red, float green, float blue, float alpha) {
        return RenderSystem.getDynamicUniforms().writeTransform(modelView, new Vector4f(red, green, blue, alpha), new Vector3f(), new Matrix4f());
    }

    public static void begin(RenderPass pass, RenderPipeline pipeline, GpuBufferSlice transform) {
        pass.setPipeline(pipeline);
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transform);
    }

    public static void texture(RenderPass pass, String name, GpuTextureView view, boolean smooth) {
        pass.bindTexture(name, view, RenderSystem.getSamplerCache().getClampToEdge(smooth ? FilterMode.LINEAR : FilterMode.NEAREST));
    }

    public static GpuBuffer buffer(String name, int usage, int size) {
        return RenderSystem.getDevice().createBuffer(() -> name, usage, (long) size);
    }

    public static void triangles(RenderPass pass, GpuBuffer vertices, int vertexSize, int first, int count) {
        pass.setVertexBuffer(0, vertices);
        pass.draw(first, count);
    }

    public static void quads(RenderPass pass, GpuBuffer vertices, int vertexSize, int quads) {
        var indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        int indexCount = quads * 6;
        pass.setVertexBuffer(0, vertices);
        pass.setIndexBuffer(indices.getBuffer(indexCount), indices.type());
        pass.drawIndexed(0, 0, indexCount, 1);
    }
}