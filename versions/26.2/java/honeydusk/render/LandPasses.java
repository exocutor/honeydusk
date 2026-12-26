package honeydusk.render;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderPassDescriptor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import honeydusk.mixin.CommandBufferInvoker;
import honeydusk.mixin.CommandEncoderAccess;

// passes over a table on the graphics card, one pixel an entry
public final class LandPasses {
    // the block of the shaders that holds the turn of the view
    static final String VIEW = "DynamicTransforms";

    private LandPasses() {}

    static RenderPipeline pipeline(String name, GpuFormat into, Map<String, Integer> numbers, BindGroupLayout... inputs) {
        var builder = RenderPipeline.builder().withLocation(Identifier.fromNamespaceAndPath("honeydusk", "land/" + name)).withVertexShader("core/screenquad")
                .withFragmentShader(Identifier.fromNamespaceAndPath("honeydusk", "land/" + name.split("_")[0])).withShaderDefine("BOUND_BY_ITSELF")
                .withColorTargetState(new ColorTargetState(Optional.empty(), into, ColorTargetState.WRITE_ALL)).withCull(false)
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES);
        for (var input : inputs) builder.withBindGroupLayout(input);
        numbers.forEach(builder::withShaderDefine);
        return builder.build();
    }

    static RenderPass open(CommandEncoder encoder, RenderPipeline pipeline, GpuTextureView into, int width, int height) {
        var pass = encoder.createRenderPass(RenderPassDescriptor.create(() -> "Honeydusk land").withColorAttachment(into)
                .withRenderArea(new RenderPass.RenderArea(0, 0, width, height)));
        pass.setPipeline(pipeline);
        return pass;
    }

    // pictures a pass reads, each by its name
    static BindGroupLayout pictures(String... names) {
        var layout = BindGroupLayout.builder();
        for (var name : names) layout.withSampler(name);
        return layout.build();
    }

    static GpuTexture texture(String name, GpuFormat format, int width, int height) {
        return RenderSystem.getDevice().createTexture(() -> "Honeydusk land " + name,
                GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_SRC, format, width, height, 1, 1);
    }

    static void copy(CommandEncoder encoder, GpuTexture from, GpuBuffer into, int width, int height) {
        encoder.copyTextureToBuffer(from, into, 0L, () -> {}, 0, 0, 0, width, height);
    }

    // what follows goes into a command buffer of its own
    static void cut(CommandEncoder encoder) {
        if ((Object) ((CommandEncoderAccess) encoder).honeydusk$backend() instanceof CommandBufferInvoker vulkan) vulkan.honeydusk$endCommandBuffer();
    }
}
