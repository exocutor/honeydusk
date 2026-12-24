package honeydusk.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.frontend.FrontendCommandEncoder;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import honeydusk.mixin.CommandBufferInvoker;

// passes over a table on the graphics card, one pixel an entry
public final class LandPasses {
    private LandPasses() {}

    static RenderPipeline pipeline(String name, GpuFormat into, Map<String, Integer> numbers, BindGroupLayout... inputs) {
        var builder = RenderPipeline.builder().withLocation(Identifier.fromNamespaceAndPath("honeydusk", "land/" + name)).withVertexShader("core/screenquad")
                .withFragmentShader(Identifier.fromNamespaceAndPath("honeydusk", "land/" + name.split("_")[0]))
                .withColorTargetState(new ColorTargetState(Optional.empty(), into, ColorTargetState.WRITE_ALL)).withCull(false)
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES);
        for (var input : inputs) builder.withBindGroupLayout(input);
        numbers.forEach(builder::withShaderDefine);
        return builder.build();
    }

    static RenderPass open(CommandEncoder encoder, RenderPipeline pipeline, GpuTextureView into, int width, int height) {
        var pass = encoder.createRenderPass(RenderPassDescriptor.builder(() -> "Honeydusk land").withColorAttachment(into)
                .withRenderArea(new RenderPass.RenderArea(0, 0, width, height)).build());
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
        return pass;
    }

    static void copy(CommandEncoder encoder, GpuTexture from, GpuBuffer into, int width, int height) {
        encoder.copyTextureToBuffer(from, into, 0L, () -> {}, 0, 0, 0, width, height);
    }

    // what follows goes into a command buffer of its own
    static void cut(CommandEncoder encoder) {
        if (encoder instanceof FrontendCommandEncoder front && (Object) front.backend() instanceof CommandBufferInvoker vulkan) vulkan.honeydusk$endCommandBuffer();
    }
}
