package honeydusk.render;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.frontend.FrontendCommandEncoder;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;
import honeydusk.mixin.CommandBufferInvoker;

// passes over a table on the graphics card, one pixel an entry
public final class LandPasses {
    private static final Map<GpuFormat, RenderPassLayout> TABLES = Map.of(GpuFormat.R32_FLOAT, RenderPassLayout.simple("Honeydusk land depth", GpuFormat.R32_FLOAT),
            GpuFormat.R8_UINT, RenderPassLayout.simple("Honeydusk land in sight", GpuFormat.R8_UINT),
            GpuFormat.R32_UINT, RenderPassLayout.simple("Honeydusk land commands", GpuFormat.R32_UINT));

    private static final Map<RenderPipeline, GpuFormat> INTO = new java.util.LinkedHashMap<>();

    // the block of the shaders that holds the turn of the view
    static final String VIEW = "TerrainUniform";

    private LandPasses() {}

    static RenderPipeline pipeline(String name, GpuFormat into, Map<String, Integer> numbers, BindGroupLayout... inputs) {
        var builder = RenderPipeline.builder().withLocation(Identifier.fromNamespaceAndPath("honeydusk", "land/" + name)).withVertexShader("core/screentriangle")
                .withFragmentShader(Identifier.fromNamespaceAndPath("honeydusk", "land/" + name.split("_")[0]))
                .withColorTargetState(ColorTargetState.DEFAULT).withCull(false).withPrimitiveTopology(PrimitiveTopology.TRIANGLES);
        for (var input : inputs) builder.withBindGroupLayout(input);
        numbers.forEach(builder::withShaderDefine);
        var made = builder.build();
        INTO.put(made, into);
        return made;
    }

    public static Stream<PipelineCache.Key> early(List<RenderPipeline> pipelines) {
        return pipelines.stream().map(pipeline -> new PipelineCache.Key(pipeline, TABLES.get(INTO.get(pipeline)).subpass(0)));
    }

    static RenderPass open(CommandEncoder encoder, RenderPipeline pipeline, GpuTextureView into, int width, int height) {
        var descriptor = RenderPassDescriptor.builder(TABLES.get(into.texture().getFormat()));
        descriptor.withAttachment(into);
        var pass = encoder.createRenderPass(descriptor.build(new RenderPass.RenderArea(0, 0, width, height)));
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
        return pass;
    }

    // pictures a pass reads, each by its name
    static BindGroupLayout pictures(String... names) {
        var layout = BindGroupLayout.builder();
        for (var name : names) layout.withUniform(name, UniformType.COMBINED_IMAGE_SAMPLER);
        return layout.build();
    }

    static GpuTexture texture(String name, GpuFormat format, int width, int height) {
        return RenderSystem.getDevice().createTexture(() -> "Honeydusk land " + name,
                GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_SRC, format, width, height, 1, 1);
    }

    static void copy(CommandEncoder encoder, GpuTexture from, GpuBuffer into, int width, int height) {
        encoder.copyTextureToBuffer(from, into, 0L, 0, 0, 0, width, height);
    }

    // what follows goes into a command buffer of its own
    static void cut(CommandEncoder encoder) {
        if (encoder instanceof FrontendCommandEncoder front && (Object) front.backend() instanceof CommandBufferInvoker vulkan) vulkan.honeydusk$endCommandBuffer();
    }
}
